package com.example.nexora.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.nexora.NexoraApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

data class WakeWordServiceState(
    val isRunning: Boolean = false,
    val wakePhrase: String = "Hey Nexora",
    val statusText: String = "Inactive",
    val lastDetectedText: String = ""
)

class WakeWordForegroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var speechRecognizer: SpeechRecognizer? = null
    private var isStopping = false
    private var currentWakePhrase = "Hey Nexora"
    private var currentLocaleTag = "en-IN"
    private var preferOnDevice = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_WAKE_WORD) {
            stopWakeWordService()
            return START_NOT_STICKY
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission || !SpeechRecognizer.isRecognitionAvailable(this)) {
            _state.value = _state.value.copy(
                isRunning = false,
                statusText = if (!hasMicPermission) {
                    "Microphone permission required for wake word"
                } else {
                    "Speech recognition provider unavailable on device"
                }
            )
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            val app = applicationContext as? NexoraApplication
            val prefs = app?.container?.repository?.preferences?.first()
            if (prefs != null) {
                currentWakePhrase = prefs.wakeWordPhrase.ifBlank { "Hey Nexora" }
                currentLocaleTag = prefs.languageMode.speechLocaleTag
                preferOnDevice = prefs.preferOnDeviceSpeech
            }
            startForegroundWithNotification()
            _state.value = WakeWordServiceState(
                isRunning = true,
                wakePhrase = currentWakePhrase,
                statusText = "Listening for \"$currentWakePhrase\""
            )
            startListeningCycle()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        isStopping = true
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        serviceScope.cancel()
        _state.value = _state.value.copy(
            isRunning = false,
            statusText = "Stopped"
        )
        super.onDestroy()
    }

    private fun stopWakeWordService() {
        isStopping = true
        serviceScope.launch {
            val app = applicationContext as? NexoraApplication
            app?.container?.repository?.setWakeWordEnabled(false)
            stopSelf()
        }
    }

    private fun startForegroundWithNotification() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, WakeWordForegroundService::class.java).apply {
                action = ACTION_STOP_WAKE_WORD
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("NEXORA VOICE AI — Wake Word Active")
            .setContentText("Say \"$currentWakePhrase\" or tap Stop Listening")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop Listening",
                stopIntent
            )
            .build()

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_wake_word),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_wake_word_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun startListeningCycle() {
        if (isStopping) return
        destroyRecognizer()

        val recognizer = createBestRecognizer() ?: run {
            _state.value = _state.value.copy(
                isRunning = false,
                statusText = "Recognition service unavailable"
            )
            stopSelf()
            return
        }
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(statusText = "Listening for \"$currentWakePhrase\"")
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (isStopping) return
                val delayMs = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 1200L
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 2000L
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        stopWakeWordService()
                        return
                    }
                    else -> 2800L
                }
                scheduleRestart(delayMs)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val heard = matches.firstOrNull()?.trim().orEmpty()
                if (heard.isNotBlank()) {
                    handleHeardPhrase(heard)
                }
                scheduleRestart(900L)
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLocaleTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { recognizer.startListening(intent) }.onFailure {
            scheduleRestart(2500L)
        }
    }

    private fun handleHeardPhrase(heard: String) {
        val normalizedHeard = heard.lowercase(Locale.ROOT)
        val normalizedWake = currentWakePhrase.lowercase(Locale.ROOT).trim()
        val aliases = listOf(normalizedWake, "hey nexora", "nexora", "हे नेक्सोरा", "नेक्सोरा")

        val matchedAlias = aliases.firstOrNull { it.isNotBlank() && normalizedHeard.contains(it) }
        if (matchedAlias != null) {
            val trailingCommand = normalizedHeard
                .substringAfter(matchedAlias)
                .trim()
                .trimStart(',', '.', ' ')
            _state.value = _state.value.copy(
                lastDetectedText = heard,
                statusText = "Wake phrase detected"
            )
            serviceScope.launch {
                _wakeEvents.emit(trailingCommand)
            }
        }
    }

    private fun createBestRecognizer(): SpeechRecognizer? {
        return if (preferOnDevice &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else if (SpeechRecognizer.isRecognitionAvailable(this)) {
            SpeechRecognizer.createSpeechRecognizer(this)
        } else {
            null
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isStopping) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startListeningCycle() }, delayMs)
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    companion object {
        const val CHANNEL_ID = "nexora_wake_word_channel"
        const val NOTIFICATION_ID = 7001
        const val ACTION_STOP_WAKE_WORD = "com.example.nexora.ACTION_STOP_WAKE_WORD"

        private val _state = MutableStateFlow(WakeWordServiceState())
        val state: StateFlow<WakeWordServiceState> = _state.asStateFlow()

        private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val wakeEvents: SharedFlow<String> = _wakeEvents.asSharedFlow()

        fun start(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordForegroundService::class.java))
        }
    }
}
