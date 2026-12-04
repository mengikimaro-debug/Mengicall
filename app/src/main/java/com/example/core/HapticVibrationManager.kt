package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Tactile Vibrator Manager for MengiCall.
 *
 * Reliability guarantees:
 * 1. Incoming call ringing NEVER uses an unmonitored hardware infinite loop (`repeat = 0`),
 *    which on Android 13+ can remain stuck under `USAGE_RINGTONE` priority until the app process dies.
 *    Instead, ringing runs a guarded coroutine loop of finite (`repeat = -1`) bursts with an
 *    automatic hard timeout and live ringing-state check.
 * 2. Answering, rejecting, missing, or disconnecting a call ALWAYS cancels incoming ringing
 *    vibration immediately before firing the mandatory crisp answer/end tactile confirmation.
 */
object HapticVibrationManager {

    private val vibrationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val vibrationEnabled = AtomicBoolean(true)
    private val isIncomingRingingActive = AtomicBoolean(false)
    private val lastCallAnswerPulseAtMs = AtomicLong(0L)
    private val lastCallEndPulseAtMs = AtomicLong(0L)

    @Volatile
    private var incomingRingJob: Job? = null

    private const val CALL_PULSE_DEBOUNCE_MS = 450L
    private const val MAX_RING_VIBRATION_MS = 60_000L
    private const val POST_CANCEL_SETTLE_MS = 45L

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
     * Immediately stops any active incoming ring vibration first so Android 13+ USAGE_RINGTONE
     * priority never blocks the answer pulse or leaves the vibrator stuck.
     */
    fun vibrateCallAnswered(context: Context) {
        val appContext = context.applicationContext
        val wasRinging = stopIncomingCallVibration(appContext)

        val now = SystemClock.elapsedRealtime()
        val prev = lastCallAnswerPulseAtMs.get()
        if (now - prev < CALL_PULSE_DEBOUNCE_MS) return
        if (!lastCallAnswerPulseAtMs.compareAndSet(prev, now)) return

        if (wasRinging) {
            vibrationScope.launch {
                delay(POST_CANCEL_SETTLE_MS)
                if (!isIncomingRingingActive.get()) {
                    vibrateOneShot(
                        context = appContext,
                        durationMs = 115L,
                        amplitude = 255,
                        isMandatoryCallEvent = true
                    )
                }
            }
        } else {
            vibrateOneShot(
                context = appContext,
                durationMs = 115L,
                amplitude = 255,
                isMandatoryCallEvent = true
            )
        }
    }

    /**
     * MANDATORY distinct finite double-pulse vibration whenever a call is hung up, rejected,
     * missed, or disconnected by the other party / network.
     * ALWAYS cancels incoming ringtone vibration immediately before pulsing.
     */
    fun vibrateCallEnded(context: Context) {
        val appContext = context.applicationContext
        val wasRinging = stopIncomingCallVibration(appContext)

        val now = SystemClock.elapsedRealtime()
        val prev = lastCallEndPulseAtMs.get()
        if (now - prev < CALL_PULSE_DEBOUNCE_MS) return
        if (!lastCallEndPulseAtMs.compareAndSet(prev, now)) return

        if (wasRinging) {
            vibrationScope.launch {
                delay(POST_CANCEL_SETTLE_MS)
                if (!isIncomingRingingActive.get()) {
                    vibrateWaveform(
                        context = appContext,
                        timings = longArrayOf(0L, 120L, 80L, 165L),
                        amplitudes = intArrayOf(0, 255, 0, 255),
                        repeat = -1,
                        isMandatoryCallEvent = true,
                        isRingtone = false
                    )
                }
            }
        } else {
            vibrateWaveform(
                context = appContext,
                timings = longArrayOf(0L, 120L, 80L, 165L),
                amplitudes = intArrayOf(0, 255, 0, 255),
                repeat = -1,
                isMandatoryCallEvent = true,
                isRingtone = false
            )
        }
    }

    /**
     * Guarded rhythmic vibration while an incoming call is actively ringing.
     * Emits finite (`repeat = -1`) bursts only while [shouldContinue] returns true and
     * automatically terminates after [MAX_RING_VIBRATION_MS], making infinite stuck vibration impossible.
     */
    fun startIncomingCallVibration(
        context: Context,
        shouldContinue: () -> Boolean = { true }
    ) {
        if (!vibrationEnabled.get()) return
        val appContext = context.applicationContext
        val ringerMode = runCatching {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
            am?.ringerMode ?: android.media.AudioManager.RINGER_MODE_NORMAL
        }.getOrDefault(android.media.AudioManager.RINGER_MODE_NORMAL)
        if (ringerMode == android.media.AudioManager.RINGER_MODE_SILENT) return
        stopIncomingCallVibration(appContext)

        isIncomingRingingActive.set(true)
        val startedAt = SystemClock.elapsedRealtime()
        val job = vibrationScope.launch {
            try {
                while (
                    isActive &&
                    isIncomingRingingActive.get() &&
                    vibrationEnabled.get() &&
                    shouldContinue() &&
                    (SystemClock.elapsedRealtime() - startedAt) < MAX_RING_VIBRATION_MS
                ) {
                    // Finite single ringing cadence (never repeat = 0)
                    vibrateWaveform(
                        context = appContext,
                        timings = longArrayOf(0L, 400L, 240L, 400L),
                        amplitudes = intArrayOf(0, 220, 0, 255),
                        repeat = -1,
                        isMandatoryCallEvent = true,
                        isRingtone = true
                    )
                    delay(2050L)
                }
            } finally {
                if (isIncomingRingingActive.compareAndSet(true, false)) {
                    cancelVibratorHardware(appContext)
                }
            }
        }
        incomingRingJob = job
    }

    /**
     * Immediately halts any ongoing incoming-call ringing loop and cancels the hardware vibrator.
     * Returns true if ringing vibration was active when cancelled.
     */
    fun stopIncomingCallVibration(context: Context): Boolean {
        val wasRinging = isIncomingRingingActive.getAndSet(false)
        incomingRingJob?.cancel()
        incomingRingJob = null
        if (wasRinging) {
            cancelVibratorHardware(context.applicationContext)
        }
        return wasRinging
    }

    /** Short notification buzz for incoming alerts. */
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

    /** Hard stop for all app-driven vibrations (ringing + hardware vibrator cancel). */
    fun stopVibration(context: Context) {
        isIncomingRingingActive.set(false)
        incomingRingJob?.cancel()
        incomingRingJob = null
        cancelVibratorHardware(context.applicationContext)
    }

    private fun cancelVibratorHardware(context: Context) {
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
