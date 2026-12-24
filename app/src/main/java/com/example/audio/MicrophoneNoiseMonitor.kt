package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Monitors real device microphone amplitude using AudioRecord.
 * Detects shouts, speaking loudly, or sudden noise spikes so Carrie can hear Luisa.
 */
class MicrophoneNoiseMonitor(
    private val context: Context,
    private val onLevelChanged: (normalizedLevel: Float, isDangerSpike: Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile var sensitivity: Float = 0.62f // higher = easier to trigger
    @Volatile var enabled: Boolean = true

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start() {
        if (!enabled || !hasPermission() || job?.isActive == true) return
        job = scope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull() ?: return@launch

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder.release() }
                return@launch
            }

            val buf = ShortArray(1024)
            var smoothed = 0f

            try {
                recorder.startRecording()
                while (isActive && enabled) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        var peak = 0
                        for (i in 0 until read) {
                            val v = buf[i].toInt()
                            sumSq += (v * v).toDouble()
                            val a = abs(v)
                            if (a > peak) peak = a
                        }
                        val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                        val db = 20.0 * log10(rms / 32768.0) // roughly -90..0 dBFS
                        // Map -52dB (quiet) .. -8dB (loud speech/scream) into 0..1
                        val rawLevel = ((db + 52.0) / 44.0).toFloat().coerceIn(0f, 1f)
                        val peakBoost = (peak / 28000f).coerceIn(0f, 1f) * 0.25f
                        val combined = (rawLevel + peakBoost).coerceIn(0f, 1f)
                        smoothed = if (combined > smoothed) {
                            smoothed * 0.45f + combined * 0.55f
                        } else {
                            smoothed * 0.80f + combined * 0.20f
                        }

                        // Higher sensitivity lowers trigger threshold
                        val triggerThreshold = (0.94f - sensitivity * 0.48f).coerceIn(0.40f, 0.88f)
                        onLevelChanged(smoothed, smoothed >= triggerThreshold)
                    }
                }
            } catch (_: Exception) {
                // Gracefully exit if audio hardware unavailable in headless/emulator environment
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                onLevelChanged(0f, false)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        onLevelChanged(0f, false)
    }
}
