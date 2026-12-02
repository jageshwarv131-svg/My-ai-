package com.example.nexora.engine

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BatterySnapshot(
    val levelPercent: Int,
    val isCharging: Boolean,
    val chargeSource: String
)

data class NetworkSnapshot(
    val isConnected: Boolean,
    val transportLabel: String,
    val bluetoothSummary: String
)

enum class SystemSettingsPage {
    MAIN,
    WIFI,
    BLUETOOTH,
    DISPLAY,
    SOUND
}

class PhoneInfoManager(private val context: Context) {

    fun getBatteryStatus(): BatterySnapshot {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val levelFromIntent = intent?.let {
            val lvl = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (lvl >= 0 && scale > 0) (lvl * 100) / scale else -1
        } ?: -1

        val capacity = if (levelFromIntent in 0..100) {
            levelFromIntent
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: -1
        }

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> if (isCharging) "Charging" else "Battery"
        }

        return BatterySnapshot(
            levelPercent = capacity,
            isCharging = isCharging,
            chargeSource = source
        )
    }

    fun getNetworkStatus(): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = if (activeNetwork != null) cm.getNetworkCapabilities(activeNetwork) else null

        val isConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        val btSummary = readBluetoothStateSafe()
        return NetworkSnapshot(
            isConnected = isConnected,
            transportLabel = transport,
            bluetoothSummary = btSummary
        )
    }

    private fun readBluetoothStateSafe(): String {
        val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasPerm) return "Permission not granted"
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter ?: return "Unavailable"
        return if (adapter.isEnabled) "On" else "Off"
    }

    fun getFormattedDateTime(isHindi: Boolean): String {
        val now = Date()
        return if (isHindi) {
            val locale = Locale("hi", "IN")
            val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
            val timeFmt = SimpleDateFormat("h:mm a", locale)
            "आज ${dateFmt.format(now)} है और समय ${timeFmt.format(now)} है।"
        } else {
            val locale = Locale.getDefault()
            val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", locale)
            val timeFmt = SimpleDateFormat("h:mm a", locale)
            "Today is ${dateFmt.format(now)}, and the time is ${timeFmt.format(now)}."
        }
    }

    fun openSettingsPage(page: SystemSettingsPage): Result<String> {
        val action = when (page) {
            SystemSettingsPage.MAIN -> Settings.ACTION_SETTINGS
            SystemSettingsPage.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SystemSettingsPage.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SystemSettingsPage.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SystemSettingsPage.SOUND -> Settings.ACTION_SOUND_SETTINGS
        }
        return runCatching {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            when (page) {
                SystemSettingsPage.MAIN -> "System Settings"
                SystemSettingsPage.WIFI -> "Wi-Fi Settings"
                SystemSettingsPage.BLUETOOTH -> "Bluetooth Settings"
                SystemSettingsPage.DISPLAY -> "Display Settings"
                SystemSettingsPage.SOUND -> "Sound Settings"
            }
        }
    }

    fun openDialer(phoneNumber: String): Result<String> {
        val cleaned = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("No valid phone number found."))
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            cleaned
        }
    }

    fun openCamera(): Result<String> {
        return runCatching {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Camera"
        }
    }

    fun searchYouTube(query: String): Result<String> {
        val q = query.trim()
        if (q.isBlank()) {
            return Result.failure(IllegalArgumentException("Please say what to search on YouTube."))
        }
        return runCatching {
            val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            q
        }
    }

    fun searchWeb(query: String): Result<String> {
        val q = query.trim()
        if (q.isBlank()) {
            return Result.failure(IllegalArgumentException("Please say what to search."))
        }
        return runCatching {
            val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            q
        }
    }

    fun setTimer(seconds: Int, label: String = "Nexora Timer"): Result<Int> {
        if (seconds <= 0) {
            return Result.failure(IllegalArgumentException("Timer duration must be greater than zero."))
        }
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            seconds
        }
    }

    fun setAlarm(hour24: Int, minute: Int, label: String = "Nexora Alarm"): Result<Pair<Int, Int>> {
        if (hour24 !in 0..23 || minute !in 0..59) {
            return Result.failure(IllegalArgumentException("Invalid alarm time $hour24:$minute."))
        }
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour24)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            hour24 to minute
        }
    }
}
