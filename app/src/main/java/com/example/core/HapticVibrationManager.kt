package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Tactile Vibrator Manager for MengiCall.
 * Guarantees mandatory, unmistakable tactile vibration whenever a call is answered
 * and whenever a call is hung up, rejected, or disconnected remotely — using Android
 * communication vibration attributes so OEM in-call policies never suppress call feedback.
 */
object HapticVibrationManager {

    private val vibrationEnabled = AtomicBoolean(true)
    private val lastCallAnswerPulseAtMs = AtomicLong(0L)
    private val lastCallEndPulseAtMs = AtomicLong(0L)
    private const val CALL_PULSE_DEBOUNCE_MS = 450L

    fun setEnabled(enabled: Boolean) {
        vibrationEnabled.set(enabled)
    }

    fun isEnabled(): Boolean = vibrationEnabled.get()

    @Suppress("DEPRECATION")
    private fun getVibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** Crisp mechanical key tap for dialpad numbers and primary buttons. */
    fun vibrateDialKey(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateOneShot(context, durationMs = 20L, amplitude = 110, isMandatoryCallEvent = false)
    }

    /** Subtle glide pulse when sliding between Recent, Contacts, and Favorites. */
    fun vibrateTabSlide(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateOneShot(context, durationMs = 14L, amplitude = 85, isMandatoryCallEvent = false)
    }

    /**
     * MANDATORY confirmation pulse whenever an incoming or outgoing call is answered/connected.
     * Preempts incoming ring vibration cleanly without async-cancel race conditions.
     */
    fun vibrateCallAnswered(context: Context) {
        val now = SystemClock.elapsedRealtime()
        val prev = lastCallAnswerPulseAtMs.get()
        if (now - prev < CALL_PULSE_DEBOUNCE_MS) return
        if (!lastCallAnswerPulseAtMs.compareAndSet(prev, now)) return

        vibrateOneShot(
            context = context,
            durationMs = 115L,
            amplitude = 255,
            isMandatoryCallEvent = true
        )
    }

    /**
     * MANDATORY distinct double-pulse vibration whenever a call is hung up, rejected,
     * or disconnected by the other party / network.
     */
    fun vibrateCallEnded(context: Context) {
        val now = SystemClock.elapsedRealtime()
        val prev = lastCallEndPulseAtMs.get()
        if (now - prev < CALL_PULSE_DEBOUNCE_MS) return
        if (!lastCallEndPulseAtMs.compareAndSet(prev, now)) return

        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 120L, 80L, 165L),
            amplitudes = intArrayOf(0, 255, 0, 255),
            repeat = -1,
            isMandatoryCallEvent = true,
            isRingtone = false
        )
    }

    /** Rhythmic repeating vibration while an incoming call is ringing. */
    fun startIncomingCallVibration(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 420L, 260L, 420L, 950L),
            amplitudes = intArrayOf(0, 220, 0, 255, 0),
            repeat = 0,
            isMandatoryCallEvent = true,
            isRingtone = true
        )
    }

    /** Short notification buzz for incoming encrypted messages or pop-up alert. */
    fun vibrateNotificationPop(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 60L, 60L, 80L),
            amplitudes = intArrayOf(0, 170, 0, 210),
            repeat = -1,
            isMandatoryCallEvent = false,
            isRingtone = false
        )
    }

    fun stopVibration(context: Context) {
        try {
            getVibrator(context)?.cancel()
        } catch (_: Throwable) {
            // Safe ignore
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateOneShot(
        context: Context,
        durationMs: Long,
        amplitude: Int,
        isMandatoryCallEvent: Boolean
    ) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val safeAmplitude = if (vibrator.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
                val effect = VibrationEffect.createOneShot(durationMs, safeAmplitude)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val usage = if (isMandatoryCallEvent) {
                        VibrationAttributes.USAGE_COMMUNICATION_REQUEST
                    } else {
                        VibrationAttributes.USAGE_TOUCH
                    }
                    val attrs = VibrationAttributes.Builder().setUsage(usage).build()
                    vibrator.vibrate(effect, attrs)
                } else if (isMandatoryCallEvent) {
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    vibrator.vibrate(effect, audioAttrs)
                } else {
                    vibrator.vibrate(effect)
                }
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
            // Safe ignore on emulators/devices without vibrator hardware
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateWaveform(
        context: Context,
        timings: LongArray,
        amplitudes: IntArray,
        repeat: Int,
        isMandatoryCallEvent: Boolean,
        isRingtone: Boolean
    ) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, repeat)
                } else {
                    VibrationEffect.createWaveform(timings, repeat)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val usage = when {
                        isRingtone -> VibrationAttributes.USAGE_RINGTONE
                        isMandatoryCallEvent -> VibrationAttributes.USAGE_COMMUNICATION_REQUEST
                        else -> VibrationAttributes.USAGE_NOTIFICATION
                    }
                    val attrs = VibrationAttributes.Builder().setUsage(usage).build()
                    vibrator.vibrate(effect, attrs)
                } else if (isMandatoryCallEvent) {
                    val audioUsage = if (isRingtone) {
                        AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                    } else {
                        AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING
                    }
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(audioUsage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    vibrator.vibrate(effect, audioAttrs)
                } else {
                    vibrator.vibrate(effect)
                }
            } else {
                vibrator.vibrate(timings, repeat)
            }
        } catch (_: Throwable) {
            // Safe ignore
        }
    }
}
