package com.cnw.infiniteswords

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Small procedural arcade-RPG sound synthesizer.
 * Effects are generated off the UI thread; no external audio files or network are needed.
 */
object GameAudio {
    private const val SAMPLE_RATE = 22050
    private val executor = Executors.newFixedThreadPool(2) { task ->
        Thread(task, "infinite-swords-audio").apply { isDaemon = true }
    }
    @Volatile private var released = false

    private data class Voice(
        val start: Double,
        val duration: Double,
        val fromHz: Double,
        val toHz: Double,
        val gain: Double,
        val harmonics: Double = 0.22,
        val noise: Double = 0.0
    )

    fun play(kind: String) {
        if (released) return
        val voices = when (kind) {
            "move" -> listOf(
                Voice(0.0, .105, 620.0, 310.0, .34, .12),
                Voice(.008, .075, 1240.0, 620.0, .10, .05)
            )
            "merge" -> listOf(
                Voice(0.0, .18, 523.25, 659.25, .27),
                Voice(.075, .22, 659.25, 783.99, .25),
                Voice(.15, .28, 783.99, 1046.5, .28),
                Voice(.15, .25, 1568.0, 1318.5, .07, .08)
            )
            "buy" -> listOf(
                Voice(0.0, .17, 659.25, 784.0, .23),
                Voice(.09, .20, 987.77, 1174.66, .22),
                Voice(.18, .25, 1318.51, 1567.98, .19, .10)
            )
            "hit" -> listOf(
                Voice(0.0, .20, 155.0, 58.0, .48, .55, .42),
                Voice(0.0, .11, 92.0, 48.0, .20, .10, .18)
            )
            "critical" -> listOf(
                Voice(0.0, .36, 180.0, 720.0, .30, .32, .18),
                Voice(.08, .42, 660.0, 1320.0, .22, .16),
                Voice(.22, .34, 990.0, 1760.0, .16, .10)
            )
            "victory" -> listOf(
                Voice(0.0, .22, 523.25, 523.25, .24),
                Voice(.14, .22, 659.25, 659.25, .24),
                Voice(.28, .22, 783.99, 783.99, .25),
                Voice(.42, .43, 1046.5, 1318.51, .28),
                Voice(.42, .40, 1568.0, 1568.0, .08, .08)
            )
            else -> return
        }
        executor.execute {
            if (released) return@execute
            try {
                val samples = synthesize(voices)
                val format = AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                try {
                    track.setVolume(0.72f)
                    track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    if (!released) {
                        track.play()
                        val durationMs = samples.size * 1000L / SAMPLE_RATE
                        Thread.sleep(durationMs + 35L)
                    }
                } finally {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                    track.release()
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (_: Exception) {
                // Audio is optional: a device audio failure must never affect gameplay.
            }
        }
    }

    private fun synthesize(voices: List<Voice>): ShortArray {
        val duration = voices.maxOf { it.start + it.duration } + .025
        val count = (duration * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val mix = DoubleArray(count)
        val random = Random(731)
        for (voice in voices) {
            val start = (voice.start * SAMPLE_RATE).toInt()
            val length = (voice.duration * SAMPLE_RATE).toInt().coerceAtLeast(1)
            var phase = 0.0
            for (local in 0 until length) {
                val index = start + local
                if (index >= count) break
                val t = local.toDouble() / SAMPLE_RATE
                val progress = t / voice.duration
                val frequency = voice.fromHz + (voice.toHz - voice.fromHz) * progress
                phase += 2.0 * PI * frequency / SAMPLE_RATE
                val attack = min(1.0, t / .009)
                val release = min(1.0, (voice.duration - t) / .045).coerceAtLeast(0.0)
                val envelope = attack * release * exp(-t * (if (voice.duration < .16) 3.0 else 1.5))
                val fundamental = sin(phase)
                val harmonic = sin(phase * 2.01) * voice.harmonics
                val airy = if (voice.noise > 0.0) (random.nextDouble() * 2.0 - 1.0) * voice.noise else 0.0
                mix[index] += (fundamental + harmonic + airy) * envelope * voice.gain
            }
        }
        val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(.0001)
        val scale = min(1.0, .88 / peak)
        return ShortArray(count) { index ->
            (mix[index] * scale * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun release() {
        released = true
        executor.shutdownNow()
    }
}
