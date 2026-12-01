package com.example.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.File

data class RecordingResult(
    val filePath: String,
    val durationSec: Long,
    val fileSizeBytes: Long
)

/**
 * High-quality AAC/M4A call audio recorder and playback controller stored in app-private vault directory.
 */
class CallAudioRecorder(private val context: Context) {

    private var mediaRecorder: MediaRecorder? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentFile: File? = null
    private var recordingStartMs: Long = 0L

    var isRecording: Boolean = false
        private set

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startRecording(callerLabel: String, highQuality: Boolean = true): Boolean {
        if (isRecording || !hasRecordPermission()) return false
        val recordingsDir = File(context.filesDir, "mengicall_recordings").apply { mkdirs() }
        val sanitized = callerLabel.replace(Regex("[^a-zA-Z0-9_]"), "_").take(24).ifBlank { "call" }
        val outFile = File(recordingsDir, "MC_${sanitized}_${System.currentTimeMillis()}.m4a")

        val sourcesToTry = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )

        for (source in sourcesToTry) {
            try {
                val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(context)
                } else {
                    @Suppress("DEPRECATION")
                    MediaRecorder()
                }
                recorder.apply {
                    setAudioSource(source)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioSamplingRate(if (highQuality) 44100 else 22050)
                    setAudioEncodingBitRate(if (highQuality) 128000 else 64000)
                    setOutputFile(outFile.absolutePath)
                    prepare()
                    start()
                }
                mediaRecorder = recorder
                currentFile = outFile
                recordingStartMs = System.currentTimeMillis()
                isRecording = true
                return true
            } catch (_: Throwable) {
                releaseRecorderQuietly()
            }
        }
        return false
    }

    fun stopRecording(): RecordingResult? {
        if (!isRecording) return null
        val file = currentFile
        val elapsedSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(1L)
        try {
            mediaRecorder?.stop()
        } catch (_: Throwable) {
            // Stop can throw if recording was too short
        } finally {
            releaseRecorderQuietly()
            isRecording = false
            currentFile = null
        }

        if (file != null && file.exists() && file.length() > 0L) {
            return RecordingResult(
                filePath = file.absolutePath,
                durationSec = elapsedSec,
                fileSizeBytes = file.length()
            )
        }
        return null
    }

    fun playRecording(filePath: String, onCompletion: () -> Unit): Boolean {
        stopPlayback()
        val file = File(filePath)
        if (!file.exists()) return false
        return try {
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onCompletion()
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (_: Throwable) {
            stopPlayback()
            false
        }
    }

    fun stopPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
            // Ignore
        }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {
            // Ignore
        }
        mediaPlayer = null
    }

    fun deleteRecordingFile(filePath: String) {
        try {
            File(filePath).delete()
        } catch (_: Throwable) {
            // Ignore
        }
    }

    private fun releaseRecorderQuietly() {
        try {
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (_: Throwable) {
            // Ignore
        }
        mediaRecorder = null
    }
}
