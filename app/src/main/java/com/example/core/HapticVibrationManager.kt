package com.example.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tactile Vibrator Manager for MengiCall.
 * Provides crisp haptics across the app, rhythmic vibration on incoming calls,
 * confirmation pulse on answer, and distinct double-pulse vibration on call hang-up.
 */
object HapticVibrationManager {

    private val vibrationEnabled = AtomicBoolean(true)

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
        vibrateOneShot(context, durationMs = 20L, amplitude = 110)
    }

    /** Subtle glide pulse when sliding between Recent, Contacts, and Favorites. */
    fun vibrateTabSlide(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateOneShot(context, durationMs = 14L, amplitude = 85)
    }

    /** Confirmation pulse when user answers an incoming call. */
    fun vibrateCallAnswered(context: Context) {
        if (!vibrationEnabled.get()) return
        stopVibration(context)
        vibrateOneShot(context, durationMs = 70L, amplitude = 190)
    }

    /** Distinct double-pulse vibration when hanging up or rejecting a call. */
    fun vibrateCallEnded(context: Context) {
        if (!vibrationEnabled.get()) return
        stopVibration(context)
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 95L, 75L, 145L),
            amplitudes = intArrayOf(0, 210, 0, 240),
            repeat = -1
        )
    }

    /** Rhythmic repeating vibration while an incoming call is ringing. */
    fun startIncomingCallVibration(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 420L, 260L, 420L, 950L),
            amplitudes = intArrayOf(0, 220, 0, 255, 0),
            repeat = 0
        )
    }

    /** Short notification buzz for incoming encrypted messages or pop-up alert. */
    fun vibrateNotificationPop(context: Context) {
        if (!vibrationEnabled.get()) return
        vibrateWaveform(
            context = context,
            timings = longArrayOf(0L, 60L, 60L, 80L),
            amplitudes = intArrayOf(0, 170, 0, 210),
            repeat = -1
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
    private fun vibrateOneShot(context: Context, durationMs: Long, amplitude: Int) {
        try {
            val vibrator = getVibrator(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val safeAmplitude = if (vibrator.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, safeAmplitude))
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
        repeat: Int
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
                vibrator.vibrate(effect)
            } else {
                vibrator.vibrate(timings, repeat)
            }
        } catch (_: Throwable) {
            // Safe ignore
        }
    }
}
