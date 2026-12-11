package com.example.audio

import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin procedural 8-bit chiptune & arcade sound synthesizer.
 * Produces 22,050 Hz 16-bit mono PCM buffers and WAV payloads offline.
 */
object ChiptuneSynthesizer {
    const val SAMPLE_RATE = 22050

    private fun midiToHz(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    private fun squareWave(phase: Double, duty: Double = 0.5): Double {
        val frac = phase - phase.toLong()
        return if (frac < duty) 1.0 else -1.0
    }

    private fun triangleWave(phase: Double): Double {
        val frac = phase - phase.toLong()
        return 1.0 - 4.0 * kotlin.math.abs(frac - 0.5)
    }

    private fun sineWave(phase: Double): Double = sin(2.0 * PI * phase)

    /**
     * Generates a cheerful, relaxing looping chiptune menu track (~7.68s, seamless bar loop).
     */
    fun generateMenuMusicPcm(): ShortArray {
        val bpm = 125.0
        val stepSeconds = 60.0 / bpm / 2.0 // Eighth-note steps (0.24s)
        // 32 steps = 4 bars of 4/4 -> 7.68 seconds
        val leadNotes = intArrayOf(
            72, 76, 79, 76, 84, 79, 76, 72,
            74, 77, 81, 77, 83, 79, 74, 71,
            72, 76, 79, 84, 83, 79, 76, 74,
            77, 81, 84, 81, 79, 76, 74, -1,
        )
        val bassNotes = intArrayOf(
            48, -1, 55, -1, 48, -1, 55, -1,
            50, -1, 55, -1, 43, -1, 55, -1,
            45, -1, 52, -1, 48, -1, 55, -1,
            53, -1, 57, -1, 55, -1, 43, -1,
        )
        return renderPattern(
            leadNotes = leadNotes,
            bassNotes = bassNotes,
            stepSeconds = stepSeconds,
            leadGain = 0.16,
            bassGain = 0.22,
            leadDuty = 0.25,
            softAttack = true,
        )
    }

    /**
     * Generates an upbeat, bouncy arcade gameplay music track (~6.4s, seamless bar loop).
     */
    fun generateGameplayMusicPcm(): ShortArray {
        val bpm = 150.0
        val stepSeconds = 60.0 / bpm / 2.0 // 0.20s per eighth note
        // 32 steps = 6.4 seconds
        val leadNotes = intArrayOf(
            77, 81, 84, 81, 86, 84, 81, 77,
            79, 83, 86, 83, 84, 81, 79, -1,
            76, 79, 84, 79, 88, 86, 84, 81,
            82, 86, 89, 86, 84, 81, 79, 77,
        )
        val bassNotes = intArrayOf(
            41, 53, 41, 53, 45, 57, 45, 57,
            43, 55, 43, 55, 48, 60, 48, 55,
            48, 60, 48, 60, 45, 57, 45, 57,
            46, 58, 46, 58, 48, 60, 48, 43,
        )
        return renderPattern(
            leadNotes = leadNotes,
            bassNotes = bassNotes,
            stepSeconds = stepSeconds,
            leadGain = 0.18,
            bassGain = 0.24,
            leadDuty = 0.5,
            softAttack = false,
        )
    }

    private fun renderPattern(
        leadNotes: IntArray,
        bassNotes: IntArray,
        stepSeconds: Double,
        leadGain: Double,
        bassGain: Double,
        leadDuty: Double,
        softAttack: Boolean,
    ): ShortArray {
        val samplesPerStep = (SAMPLE_RATE * stepSeconds).toInt()
        val totalSamples = samplesPerStep * leadNotes.size
        val out = ShortArray(totalSamples)
        var leadPhase = 0.0
        var bassPhase = 0.0
        var arpPhase = 0.0

        for (step in leadNotes.indices) {
            val leadMidi = leadNotes[step]
            val bassMidi = bassNotes[step]
            val leadHz = if (leadMidi > 0) midiToHz(leadMidi) else 0.0
            val bassHz = if (bassMidi > 0) midiToHz(bassMidi) else 0.0
            val arpHz = if (bassMidi > 0) midiToHz(bassMidi + 19) else 0.0

            for (i in 0 until samplesPerStep) {
                val t = i.toDouble() / samplesPerStep
                val attackEnd = if (softAttack) 0.08 else 0.04
                val env = when {
                    t < attackEnd -> t / attackEnd
                    t > 0.78 -> (1.0 - t) / 0.22
                    else -> 1.0 - 0.28 * t
                }.coerceIn(0.0, 1.0)

                val bassEnv = when {
                    t < 0.03 -> t / 0.03
                    else -> (1.0 - 0.55 * t)
                }.coerceIn(0.0, 1.0)

                var mix = 0.0
                if (leadHz > 0.0) {
                    leadPhase += leadHz / SAMPLE_RATE
                    val wave = if (softAttack) {
                        0.6 * sineWave(leadPhase) + 0.4 * squareWave(leadPhase, leadDuty)
                    } else {
                        squareWave(leadPhase, leadDuty)
                    }
                    mix += wave * leadGain * env
                }
                if (bassHz > 0.0) {
                    bassPhase += bassHz / SAMPLE_RATE
                    mix += triangleWave(bassPhase) * bassGain * bassEnv
                }
                if (arpHz > 0.0 && i % 2 == 0 || arpHz > 0.0) {
                    arpPhase += arpHz / SAMPLE_RATE
                    mix += triangleWave(arpPhase) * 0.05 * bassEnv
                }

                val clamped = (mix * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[step * samplesPerStep + i] = clamped.toShort()
            }
        }
        return out
    }

    fun generateFlapWav(): ByteArray {
        val durationSec = 0.095
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = 260.0 + 420.0 * t
            phase += freq / SAMPLE_RATE
            val env = (1.0 - t) * if (t < 0.1) t / 0.1 else 1.0
            val sample = (0.7 * triangleWave(phase) + 0.3 * sineWave(phase * 1.5)) * env * 0.68
            samples[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return encodeWav(samples)
    }

    fun generateScoreWav(): ByteArray {
        val durationSec = 0.21
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        val split = (count * 0.36).toInt()
        for (i in 0 until count) {
            val freq = if (i < split) midiToHz(83) else midiToHz(88) // B5 -> E6
            phase += freq / SAMPLE_RATE
            val localT = if (i < split) i.toDouble() / split else (i - split).toDouble() / (count - split)
            val env = (1.0 - localT * 0.85) * if (localT < 0.05) localT / 0.05 else 1.0
            val sample = (0.65 * squareWave(phase, 0.25) + 0.35 * sineWave(phase)) * env * 0.48
            samples[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return encodeWav(samples)
    }

    fun generateCrashWav(): ByteArray {
        val durationSec = 0.28
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        val rng = Random(42)
        var lowPhase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = 160.0 * (1.0 - 0.72 * t)
            lowPhase += freq / SAMPLE_RATE
            val env = (1.0 - t) * (1.0 - t)
            val noise = rng.nextDouble(-1.0, 1.0)
            val thud = squareWave(lowPhase, 0.5)
            val sample = (0.55 * noise + 0.45 * thud) * env * 0.72
            samples[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return encodeWav(samples)
    }

    fun generateGameOverWav(): ByteArray {
        val notes = intArrayOf(72, 71, 69, 64) // C5 -> B4 -> A4 -> E4
        val noteDurSec = 0.16
        val samplesPerNote = (SAMPLE_RATE * noteDurSec).toInt()
        val samples = ShortArray(samplesPerNote * notes.size)
        var phase = 0.0
        for (n in notes.indices) {
            val freq = midiToHz(notes[n])
            for (i in 0 until samplesPerNote) {
                val t = i.toDouble() / samplesPerNote
                phase += freq / SAMPLE_RATE
                val decay = if (n == notes.lastIndex) (1.0 - t * 0.92) else (1.0 - t * 0.65)
                val attack = if (t < 0.05) t / 0.05 else 1.0
                val wave = 0.6 * triangleWave(phase) + 0.4 * squareWave(phase, 0.25)
                val sample = wave * decay * attack * 0.55
                samples[n * samplesPerNote + i] =
                    (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        return encodeWav(samples)
    }

    fun generateClickWav(): ByteArray {
        val durationSec = 0.042
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = 760.0 - 260.0 * t
            phase += freq / SAMPLE_RATE
            val env = (1.0 - t) * (1.0 - t)
            val sample = sineWave(phase) * env * 0.52
            samples[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return encodeWav(samples)
    }

    fun generateCountdownTickWav(isGo: Boolean): ByteArray {
        val durationSec = if (isGo) 0.18 else 0.085
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        val freq = if (isGo) midiToHz(84) else midiToHz(72)
        for (i in 0 until count) {
            val t = i.toDouble() / count
            phase += freq / SAMPLE_RATE
            val env = (1.0 - t * 0.85) * if (t < 0.06) t / 0.06 else 1.0
            val sample = (0.65 * squareWave(phase, 0.25) + 0.35 * sineWave(phase)) * env * 0.48
            samples[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return encodeWav(samples)
    }

    /**
     * Generates a sparkling celebratory 5-note chiptune fanfare when a new bird skin unlocks.
     */
    fun generateSkinUnlockWav(): ByteArray {
        val notes = intArrayOf(72, 76, 79, 84, 88) // C5 -> E5 -> G5 -> C6 -> E6
        val noteDurations = doubleArrayOf(0.085, 0.085, 0.085, 0.095, 0.26)
        val totalSamples = noteDurations.sumOf { (SAMPLE_RATE * it).toInt() }
        val samples = ShortArray(totalSamples)
        var cursor = 0
        var phase = 0.0
        var shimmerPhase = 0.0

        for (n in notes.indices) {
            val count = (SAMPLE_RATE * noteDurations[n]).toInt()
            val freq = midiToHz(notes[n])
            val harmonyFreq = midiToHz(notes[n] + 7)
            for (i in 0 until count) {
                val t = i.toDouble() / count
                phase += freq / SAMPLE_RATE
                shimmerPhase += harmonyFreq / SAMPLE_RATE
                val attack = if (t < 0.06) t / 0.06 else 1.0
                val decay = if (n == notes.lastIndex) (1.0 - t * 0.88) else (1.0 - t * 0.35)
                val lead = 0.60 * squareWave(phase, 0.25) + 0.25 * sineWave(phase)
                val shimmer = 0.15 * triangleWave(shimmerPhase)
                val sample = (lead + shimmer) * attack * decay * 0.56
                if (cursor < samples.size) {
                    samples[cursor++] = (sample * Short.MAX_VALUE)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
            }
        }
        return encodeWav(samples)
    }

    fun encodeWav(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 44 + dataSize
        val out = ByteArrayOutputStream(totalSize)

        fun writeString(s: String) {
            out.write(s.toByteArray(Charsets.US_ASCII))
        }

        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }

        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        writeString("RIFF")
        writeIntLE(36 + dataSize)
        writeString("WAVE")
        writeString("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // PCM format
        writeShortLE(1) // Mono
        writeIntLE(SAMPLE_RATE)
        writeIntLE(SAMPLE_RATE * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeString("data")
        writeIntLE(dataSize)

        for (s in samples) {
            val v = s.toInt()
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        return out.toByteArray()
    }
}
