package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Plays a loud looping Android Ringtone (RingtoneManager.TYPE_RINGTONE) paired with
 * a repeating Vibrator waveform whenever a new customer booking arrives on the
 * Service Partner Dashboard, continuing until the partner taps Accept or Reject.
 */
class IncomingBookingAlertController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var ringtone: Ringtone? = null
    private var loopWatchJob: Job? = null
    private var isAlerting = false

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun startLoopingAlert() {
        if (isAlerting) return
        isAlerting = true

        startRingtone()
        startVibration()

        // Fallback watchdog ensures continuous looping on all API levels and emulator audio drivers
        loopWatchJob?.cancel()
        loopWatchJob = scope.launch {
            while (isActive && isAlerting) {
                delay(1_200L)
                runCatching {
                    val active = ringtone
                    if (isAlerting && active != null && !active.isPlaying) {
                        active.play()
                    }
                }
            }
        }
    }

    fun stopAlert() {
        isAlerting = false
        loopWatchJob?.cancel()
        loopWatchJob = null

        runCatching {
            ringtone?.stop()
        }
        ringtone = null

        runCatching {
            vibrator?.cancel()
        }
    }

    private fun startRingtone() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: return

            val player = RingtoneManager.getRingtone(appContext, uri) ?: return
            player.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                player.isLooping = true
                player.volume = 1.0f
            }

            ringtone?.stop()
            ringtone = player
            player.play()
        }
    }

    private fun startVibration() {
        runCatching {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            // Repeating urgent call-style vibration: buzz 600ms, pause 300ms, buzz 600ms, pause 800ms
            val timings = longArrayOf(0L, 600L, 300L, 600L, 800L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitudes = intArrayOf(0, 255, 0, 255, 0)
                val effect = if (vib.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, 0)
                } else {
                    VibrationEffect.createWaveform(timings, 0)
                }
                vib.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(timings, 0)
            }
        }
    }
}
