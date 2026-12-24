package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural real-time horror audio engine using AudioTrack synthesis.
 * Generates layered school atmosphere, flickering hum, heartbeat tension,
 * footsteps, water drips, door creaks, monster growls, school bells, and jump scares.
 */
class HorrorAudioEngine(context: Context) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var droneJob: Job? = null
    private var droneTrack: AudioTrack? = null

    @Volatile var atmosphereVolume: Float = 0.75f
    @Volatile var monsterVolume: Float = 0.85f
    @Volatile var threatLevel: Float = 0f // 0..1 proximity/danger
    @Volatile var isPlayingGame: Boolean = false
    @Volatile var isCrouching: Boolean = false

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun startAmbient() {
        if (droneJob?.isActive == true) return
        droneJob = scope.launch {
            val bufferSamples = 2048
            val minBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(bufferSamples * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            droneTrack = track
            val pcm = ShortArray(bufferSamples)
            var t = 0.0
            var nextHeart = 1.0
            var heartPhase = 99.0
            var nextDrip = 2.8
            var dripPhase = 99.0
            var nextCarrieStep = 1.8
            var stepPhase = 99.0
            val dt = 1.0 / sampleRate

            try {
                track.play()
                while (isActive) {
                    val atmVol = atmosphereVolume.coerceIn(0f, 1f)
                    val monVol = monsterVolume.coerceIn(0f, 1f)
                    val threat = if (isPlayingGame) threatLevel.coerceIn(0f, 1f) else 0.1f

                    for (i in 0 until bufferSamples) {
                        // Deep eerie school room drone + fluorescent 60Hz hum
                        val sub = sin(2.0 * PI * 44.0 * t) * 0.18 +
                            sin(2.0 * PI * 65.4 * t + sin(t * 0.4) * 0.5) * 0.10
                        val fluorescent = sin(2.0 * PI * 120.0 * t) * 0.025 *
                            (0.6 + 0.4 * sin(t * 3.1))
                        val airyNoise = (Random.nextDouble() * 2.0 - 1.0) * 0.03 * (0.6 + threat * 1.4)
                        val tensionHarmonic = sin(2.0 * PI * (185.0 + threat * 38.0) * t) *
                            (threat * threat * 0.11)

                        var sample = (sub + fluorescent + airyNoise + tensionHarmonic) * atmVol

                        // Bathroom water drip when calm
                        nextDrip -= dt
                        if (nextDrip <= 0.0) {
                            nextDrip = 2.4 + Random.nextDouble() * 3.6
                            dripPhase = 0.0
                        }
                        if (dripPhase < 0.09) {
                            val freq = 820.0 + dripPhase * 3200.0
                            sample += sin(2.0 * PI * freq * dripPhase) * exp(-dripPhase * 52.0) * 0.14 * atmVol
                            dripPhase += dt
                        }

                        // Heartbeat scales dynamically with Carrie proximity
                        if (isPlayingGame && threat > 0.12f) {
                            nextHeart -= dt
                            if (nextHeart <= 0.0) {
                                nextHeart = (1.15 - threat * 0.68).coerceAtLeast(0.42)
                                heartPhase = 0.0
                            }
                            if (heartPhase < 0.35) {
                                val lub = if (heartPhase < 0.12) {
                                    sin(2.0 * PI * 52.0 * heartPhase) * exp(-heartPhase * 28.0)
                                } else if (heartPhase in 0.16..0.28) {
                                    val p2 = heartPhase - 0.16
                                    sin(2.0 * PI * 44.0 * p2) * exp(-p2 * 30.0) * 0.72
                                } else 0.0
                                sample += lub * (0.18 + threat * 0.42) * monVol
                                heartPhase += dt
                            }
                        }

                        // Distant heavy footsteps of Carrie
                        if (isPlayingGame && threat > 0.25f) {
                            nextCarrieStep -= dt
                            if (nextCarrieStep <= 0.0) {
                                nextCarrieStep = (1.35 - threat * 0.72).coerceAtLeast(0.48)
                                stepPhase = 0.0
                            }
                            if (stepPhase < 0.16) {
                                val thud = sin(2.0 * PI * 76.0 * stepPhase) * exp(-stepPhase * 26.0)
                                val scrape = (Random.nextDouble() * 2.0 - 1.0) * exp(-stepPhase * 35.0) * 0.25
                                sample += (thud + scrape) * (threat - 0.2f) * 0.48 * monVol
                                stepPhase += dt
                            }
                        }

                        val clamped = (sample * 0.72).coerceIn(-0.98, 0.98)
                        pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
                        t += dt
                    }
                    track.write(pcm, 0, bufferSamples)
                }
            } catch (_: Exception) {
                // Audio stopped or released
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                droneTrack = null
            }
        }
    }

    fun stopAmbient() {
        droneJob?.cancel()
        droneJob = null
    }

    fun playFootstep(sprinting: Boolean) {
        val vol = (if (isCrouching) 0.06f else if (sprinting) 0.24f else 0.13f) * atmosphereVolume
        playOneShot(durationMs = 95) { p, _ ->
            val env = exp(-p * 32.0)
            val thump = sin(2.0 * PI * (if (sprinting) 115.0 else 92.0) * p)
            val grit = (Random.nextDouble() * 2.0 - 1.0) * 0.35
            (thump + grit) * env * vol
        }
    }

    fun playDoorCreak() {
        val vol = 0.28f * atmosphereVolume
        playOneShot(durationMs = 340) { p, _ ->
            val env = sin(p / 0.34 * PI).coerceAtLeast(0.0)
            val wobble = 260.0 + sin(p * 35.0) * 65.0 + p * 180.0
            (sin(2.0 * PI * wobble * p) * 0.6 + sin(2.0 * PI * wobble * 1.98 * p) * 0.25) * env * vol
        }
    }

    fun playSchoolBell() {
        val vol = 0.34f * atmosphereVolume
        playOneShot(durationMs = 900) { p, _ ->
            val ring = if ((p * 22.0).toInt() % 2 == 0) 1.0 else 0.65
            val env = exp(-p * 2.2) * ring
            (sin(2.0 * PI * 740.0 * p) * 0.55 +
                sin(2.0 * PI * 1480.0 * p) * 0.30 +
                sin(2.0 * PI * 2210.0 * p) * 0.18) * env * vol
        }
    }

    fun playKeyPickup() {
        val vol = 0.32f * atmosphereVolume
        playOneShot(durationMs = 460) { p, _ ->
            val env = exp(-p * 5.2)
            val f = if (p < 0.16) 1180.0 else 1560.0
            (sin(2.0 * PI * f * p) * 0.65 + sin(2.0 * PI * f * 1.5 * p) * 0.25) * env * vol
        }
    }

    fun playPhoneBeep() {
        val vol = 0.20f * atmosphereVolume
        playOneShot(durationMs = 150) { p, _ ->
            val env = exp(-p * 18.0)
            val f = if (p < 0.07) 880.0 else 1175.0
            sin(2.0 * PI * f * p) * env * vol
        }
    }

    fun playCarrieWhisperSting() {
        val vol = 0.42f * monsterVolume
        vibratePulse(140)
        playOneShot(durationMs = 520) { p, _ ->
            val env = sin((p / 0.52) * PI).coerceAtLeast(0.0)
            val scrape = sin(2.0 * PI * (190.0 + sin(p * 19.0) * 55.0) * p)
            val hiss = (Random.nextDouble() * 2.0 - 1.0) * 0.45
            (scrape * 0.65 + hiss) * env * vol
        }
    }

    fun playJumpScare() {
        val vol = 0.85f * monsterVolume
        vibratePattern()
        playOneShot(durationMs = 1150) { p, _ ->
            val env = (1.0 - p / 1.15).coerceIn(0.0, 1.0)
            val harsh1 = sin(2.0 * PI * (310.0 + sin(p * 42.0) * 140.0) * p)
            val harsh2 = sin(2.0 * PI * (615.0 + cosLike(p * 31.0) * 230.0) * p)
            val screamNoise = (Random.nextDouble() * 2.0 - 1.0) * 0.8
            val distorted = ((harsh1 * 0.6 + harsh2 * 0.55 + screamNoise) * 1.45).coerceIn(-1.0, 1.0)
            distorted * env * vol
        }
    }

    private fun cosLike(x: Double): Double = sin(x + PI / 2.0)

    private fun playOneShot(durationMs: Int, generator: (Double, Int) -> Double) {
        scope.launch {
            val totalSamples = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val p = i.toDouble() / sampleRate
                val v = generator(p, i).coerceIn(-0.98, 0.98)
                pcm[i] = (v * Short.MAX_VALUE).toInt().toShort()
            }
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(totalSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(pcm, 0, totalSamples)
                track.play()
                delay(durationMs.toLong() + 60L)
            } catch (_: Exception) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun vibratePulse(ms: Long) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(ms)
            }
        }
    }

    private fun vibratePattern() {
        runCatching {
            val timings = longArrayOf(0, 180, 60, 260, 50, 320)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(timings, -1)
            }
        }
    }

    fun release() {
        stopAmbient()
    }
}
