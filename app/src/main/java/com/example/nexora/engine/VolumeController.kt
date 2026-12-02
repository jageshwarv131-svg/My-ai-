package com.example.nexora.engine

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

data class VolumeStatus(
    val current: Int,
    val max: Int,
    val percent: Int
)

class VolumeController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun getMediaVolumeStatus(): VolumeStatus {
        val am = audioManager ?: return VolumeStatus(0, 15, 0)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val pct = ((current.toFloat() / max.toFloat()) * 100f).roundToInt()
        return VolumeStatus(current, max, pct)
    }

    fun volumeUp(): Result<VolumeStatus> {
        val am = audioManager
            ?: return Result.failure(IllegalStateException("AudioManager unavailable."))
        return runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_RAISE,
                AudioManager.FLAG_SHOW_UI
            )
            getMediaVolumeStatus()
        }
    }

    fun volumeDown(): Result<VolumeStatus> {
        val am = audioManager
            ?: return Result.failure(IllegalStateException("AudioManager unavailable."))
        return runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                AudioManager.ADJUST_LOWER,
                AudioManager.FLAG_SHOW_UI
            )
            getMediaVolumeStatus()
        }
    }

    fun setMute(mute: Boolean): Result<VolumeStatus> {
        val am = audioManager
            ?: return Result.failure(IllegalStateException("AudioManager unavailable."))
        return runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                AudioManager.FLAG_SHOW_UI
            )
            getMediaVolumeStatus()
        }
    }

    fun setVolumePercent(percent: Int): Result<VolumeStatus> {
        val am = audioManager
            ?: return Result.failure(IllegalStateException("AudioManager unavailable."))
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        return runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            getMediaVolumeStatus()
        }
    }
}
