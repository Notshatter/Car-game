package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight real-time procedural audio synthesizer:
 * - RPM-mapped engine note with cylinder harmonics & turbo whine
 * - Filtered noise tire screech during drifting
 * - Nitro jet roar
 * - Collision thuds, gearshift pops, countdown beeps, finish chime
 * - Subtle ambient synth pulse when music volume > 0
 */
class AudioEngine {
    private val sampleRate = 22050
    @Volatile private var running = false
    private var thread: Thread? = null

    @Volatile var rpmFraction: Float = 0.14f
    @Volatile var cylinders: Int = 6
    @Volatile var driftIntensity: Float = 0f
    @Volatile var nitroActive: Boolean = false
    @Volatile var throttle: Float = 0f
    @Volatile var soundVolume: Float = 0.8f
    @Volatile var musicVolume: Float = 0.45f
    @Volatile var isPlayingMode: Boolean = false

    @Volatile private var pendingBeepHz: Float = 0f
    @Volatile private var pendingBeepSamples: Int = 0
    @Volatile private var pendingThudSamples: Int = 0
    @Volatile private var pendingShiftPopSamples: Int = 0

    fun start() {
        if (running) return
        running = true
        thread = Thread({ runAudioLoop() }, "StreetLegendsAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.join(250)
        thread = null
    }

    fun triggerBeep(hz: Float, durationMs: Int = 180) {
        pendingBeepHz = hz
        pendingBeepSamples = (sampleRate * durationMs) / 1000
    }

    fun triggerCollision() {
        pendingThudSamples = sampleRate / 5
    }

    fun triggerShiftPop() {
        pendingShiftPopSamples = sampleRate / 14
    }

    private fun runAudioLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(1024)

        val track = try {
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
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            return
        }

        val chunk = ShortArray(512)
        var enginePhase = 0.0
        var subPhase = 0.0
        var turboPhase = 0.0
        var beepPhase = 0.0
        var musicSample = 0L
        var noiseLp = 0f

        try {
            track.play()
            while (running) {
                val sVol = soundVolume.coerceIn(0f, 1f)
                val mVol = musicVolume.coerceIn(0f, 1f)
                val baseHz = (52.0 + rpmFraction * (185.0 + cylinders * 11.0))
                val cylHarmonic = (cylinders * 0.5).coerceIn(2.0, 6.0)

                for (i in chunk.indices) {
                    var mix = 0f

                    if (isPlayingMode && sVol > 0.01f) {
                        enginePhase += (2.0 * PI * baseHz) / sampleRate
                        subPhase += (2.0 * PI * baseHz * 0.5) / sampleRate
                        turboPhase += (2.0 * PI * (1200.0 + rpmFraction * 2600.0)) / sampleRate

                        val fundamental = sin(enginePhase).toFloat()
                        val overtone = sin(enginePhase * 2.0).toFloat() * 0.45f
                        val rasp = sin(subPhase * cylHarmonic).toFloat() * (0.18f + throttle * 0.20f)
                        val turbo = sin(turboPhase).toFloat() * (rpmFraction * throttle * 0.06f)
                        val engineSig = (fundamental * 0.55f + overtone + rasp + turbo) * (0.20f + throttle * 0.18f)
                        mix += engineSig * sVol

                        // Tire screech noise
                        if (driftIntensity > 0.05f) {
                            val raw = Random.nextFloat() * 2f - 1f
                            noiseLp += (raw - noiseLp) * 0.35f
                            val screechTone = sin(enginePhase * 11.5).toFloat() * 0.35f
                            mix += (noiseLp * 0.30f + screechTone * 0.16f) * driftIntensity * sVol
                        }

                        // Nitro whoosh
                        if (nitroActive) {
                            val raw = Random.nextFloat() * 2f - 1f
                            noiseLp += (raw - noiseLp) * 0.18f
                            mix += noiseLp * 0.28f * sVol
                        }
                    }

                    // Shift exhaust pop
                    if (pendingShiftPopSamples > 0) {
                        pendingShiftPopSamples--
                        val raw = Random.nextFloat() * 2f - 1f
                        mix += raw * 0.28f * sVol * (pendingShiftPopSamples.toFloat() / (sampleRate / 14f))
                    }

                    // Collision thud
                    if (pendingThudSamples > 0) {
                        pendingThudSamples--
                        val env = pendingThudSamples.toFloat() / (sampleRate / 5f)
                        val thud = sin(pendingThudSamples * 0.045).toFloat() + (Random.nextFloat() - 0.5f) * 0.6f
                        mix += thud * 0.45f * env * sVol
                    }

                    // Countdown / finish beep
                    if (pendingBeepSamples > 0) {
                        pendingBeepSamples--
                        beepPhase += (2.0 * PI * pendingBeepHz) / sampleRate
                        mix += sin(beepPhase).toFloat() * 0.26f * sVol
                    }

                    // Subtle synthwave ambient pulse music
                    if (mVol > 0.02f) {
                        val t = musicSample.toDouble() / sampleRate
                        val beatPos = (t * 2.0) % 1.0
                        val barIdx = ((t * 0.5).toInt()) % 4
                        val bassHz = when (barIdx) {
                            0 -> 65.41 // C2
                            1 -> 58.27 // Bb1
                            2 -> 51.91 // Ab1
                            else -> 49.00 // G1
                        }
                        val kick = if (beatPos < 0.14) sin(2.0 * PI * (55.0 + (0.14 - beatPos) * 420.0) * beatPos).toFloat() * (1f - (beatPos / 0.14f).toFloat()) else 0f
                        val pad = (sin(2.0 * PI * bassHz * t) * 0.45 + sin(2.0 * PI * bassHz * 1.5 * t) * 0.25).toFloat()
                        val arpStep = ((t * 8.0).toInt()) % 4
                        val arpMul = when (arpStep) {
                            0 -> 4.0; 1 -> 5.0; 2 -> 6.0; else -> 5.0
                        }
                        val arp = sin(2.0 * PI * bassHz * arpMul * t).toFloat() * 0.10f * (1f - ((t * 8.0) % 1.0).toFloat())
                        mix += (kick * 0.28f + pad * 0.16f + arp) * mVol * 0.45f
                        musicSample++
                    }

                    chunk[i] = (mix.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
                }
                track.write(chunk, 0, chunk.size)
            }
        } catch (_: Throwable) {
            // Audio device unavailable on headless environment
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }
}
