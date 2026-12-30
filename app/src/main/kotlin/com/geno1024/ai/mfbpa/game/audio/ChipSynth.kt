package com.geno1024.ai.mfbpa.game.audio

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-JVM chiptune PCM synthesizer (16-bit mono). No Android imports so it can
 * be unit-tested on the JVM. All synthesis is done with plain arrays and loops
 * (no per-sample object allocation) to keep init fast on device.
 */
object ChipSynth {
    const val SAMPLE_RATE = 22050

    enum class Wave { SQUARE_50, SQUARE_25, SQUARE_12, TRIANGLE, SAW, NOISE }

    data class Note(
        val freqHz: Float,
        val durationMs: Int,
        val wave: Wave = Wave.SQUARE_50,
        val volume: Float = 0.6f,
        val attackMs: Int = 4,
        val decayMs: Int = 20,
        val releaseMs: Int = 18,
        val dutySlide: Float = 0f,
    )

    fun toWavBytes(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataSize = pcm.size * 2
        val totalSize = 36 + dataSize
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        // RIFF header
        buf.put('R'.code.toByte())
        buf.put('I'.code.toByte())
        buf.put('F'.code.toByte())
        buf.put('F'.code.toByte())
        buf.putInt(totalSize) // chunk size
        buf.put('W'.code.toByte())
        buf.put('A'.code.toByte())
        buf.put('V'.code.toByte())
        buf.put('E'.code.toByte())
        // fmt chunk
        buf.put('f'.code.toByte())
        buf.put('m'.code.toByte())
        buf.put('t'.code.toByte())
        buf.put(' '.code.toByte())
        buf.putInt(16) // PCM fmt chunk size
        buf.putShort(1) // PCM format
        buf.putShort(1) // mono
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2) // byte rate
        buf.putShort(2) // block align
        buf.putShort(16) // bits per sample
        // data chunk
        buf.put('d'.code.toByte())
        buf.put('a'.code.toByte())
        buf.put('t'.code.toByte())
        buf.put('a'.code.toByte())
        buf.putInt(dataSize)
        for (s in pcm) buf.putShort(s)
        return buf.array()
    }

    fun synthNotes(notes: List<Note>, sampleRate: Int = SAMPLE_RATE, tailSilenceMs: Int = 30): ShortArray {
        var totalSamples = 0
        for (n in notes) totalSamples += msToSamples(n.durationMs, sampleRate)
        totalSamples += msToSamples(tailSilenceMs, sampleRate)
        val out = ShortArray(max(1, totalSamples))
        var cursor = 0
        for (n in notes) {
            val len = msToSamples(n.durationMs, sampleRate)
            if (len <= 0) continue
            renderNote(out, cursor, len, n, sampleRate)
            cursor += len
            if (cursor >= out.size) break
        }
        // small fade-out at tail to avoid click
        fadeOut(out, min(out.size, msToSamples(12, sampleRate)))
        normalize(out, 0.82f)
        return out
    }

    fun mixTracks(tracks: List<ShortArray>, gain: Float = 0.85f): ShortArray {
        val len = tracks.maxOfOrNull { it.size } ?: 0
        val out = ShortArray(len)
        if (len == 0) return out
        val mix = FloatArray(len)
        for (t in tracks) {
            for (i in t.indices) mix[i] += t[i] / 32768f
        }
        var peak = 0.0001f
        for (i in 0 until len) {
            val a = abs(mix[i])
            if (a > peak) peak = a
        }
        val scale = if (peak > gain) gain / peak else 1f
        for (i in 0 until len) {
            val v = (mix[i] * scale * 32767f).roundToInt()
            out[i] = v.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun concat(parts: List<ShortArray>): ShortArray {
        val total = parts.sumOf { it.size }
        val out = ShortArray(total)
        var pos = 0
        for (p in parts) {
            System.arraycopy(p, 0, out, pos, p.size)
            pos += p.size
        }
        return out
    }

    fun silence(ms: Int, sampleRate: Int = SAMPLE_RATE): ShortArray = ShortArray(msToSamples(ms, sampleRate))

    private fun msToSamples(ms: Int, sampleRate: Int): Int = max(0, (ms.toLong() * sampleRate / 1000L).toInt())

    private fun renderNote(out: ShortArray, offset: Int, len: Int, n: Note, sampleRate: Int) {
        val attack = min(len, msToSamples(n.attackMs, sampleRate))
        val decay = min(len - attack, msToSamples(n.decayMs, sampleRate))
        val release = min(len, msToSamples(n.releaseMs, sampleRate))
        val sustainLevel = 0.72f
        val vol = n.volume.coerceIn(0f, 1f)
        val freq = n.freqHz
        val noise = if (n.wave == Wave.NOISE) Random((freq.toInt() * 31 + len).toLong()) else null
        var phase = 0.0
        val twoPi = 2.0 * PI
        val phaseInc = if (freq <= 0f) 0.0 else twoPi * freq / sampleRate
        for (i in 0 until len) {
            val idx = offset + i
            if (idx >= out.size) break
            val env = envelope(i, len, attack, decay, release, sustainLevel)
            val sample = when (n.wave) {
                Wave.SQUARE_50 -> if (sin(phase) >= 0.0) 1f else -1f
                Wave.SQUARE_25 -> squareDuty(phase, 0.25)
                Wave.SQUARE_12 -> squareDuty(phase, 0.125)
                Wave.TRIANGLE -> triangle(phase)
                Wave.SAW -> saw(phase)
                Wave.NOISE -> (noise!!.nextFloat() * 2f - 1f)
            }
            val v = sample * env * vol
            val cur = out[idx].toInt()
            val mixed = (cur + (v * 32767f).roundToInt()).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[idx] = mixed.toShort()
            phase += phaseInc
            if (phase > twoPi) phase -= twoPi * floor(phase / twoPi)
        }
    }

    private fun squareDuty(phase: Double, duty: Double): Float {
        val p = (phase / (2.0 * PI)) % 1.0
        return if (p < duty) 1f else -1f
    }

    private fun triangle(phase: Double): Float {
        val p = (phase / (2.0 * PI)) % 1.0
        return (if (p < 0.5) (4.0 * p - 1.0) else (3.0 - 4.0 * p)).toFloat()
    }

    private fun saw(phase: Double): Float {
        val p = (phase / (2.0 * PI)) % 1.0
        return (2.0 * p - 1.0).toFloat()
    }

    private fun envelope(i: Int, len: Int, attack: Int, decay: Int, release: Int, sustainLevel: Float): Float {
        if (len <= 0) return 0f
        val a = if (attack <= 0) 1f else (i.toFloat() / attack).coerceIn(0f, 1f)
        var e = a
        if (i >= attack) {
            val di = i - attack
            e = if (decay <= 0) sustainLevel else {
                val t = (di.toFloat() / decay).coerceIn(0f, 1f)
                1f + (sustainLevel - 1f) * t
            }
            if (di > decay) e = sustainLevel
        }
        val fromEnd = len - 1 - i
        if (release > 0 && fromEnd < release) {
            val r = (fromEnd.toFloat() / release).coerceIn(0f, 1f)
            e = min(e, e * r + (1f - r) * 0f)
            e *= r
        }
        // avoid hard zero at very start causing nothing? no, attack handles
        return e.coerceIn(0f, 1f)
    }

    private fun fadeOut(out: ShortArray, samples: Int) {
        if (samples <= 0) return
        val start = out.size - samples
        for (i in 0 until samples) {
            val idx = start + i
            if (idx < 0 || idx >= out.size) continue
            val t = 1f - (i.toFloat() / samples)
            out[idx] = (out[idx] * t).toInt().toShort()
        }
    }

    private fun normalize(out: ShortArray, targetPeak: Float) {
        var peak = 0
        for (s in out) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
        }
        if (peak == 0) return
        val target = (targetPeak * 32767f).toInt().coerceIn(1, 32767)
        if (peak <= target) return
        val scale = target.toFloat() / peak.toFloat()
        for (i in out.indices) {
            out[i] = (out[i] * scale).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    // --- Utility for SFX/BGM composition ---

    fun tone(freq: Float, ms: Int, wave: Wave = Wave.SQUARE_50, vol: Float = 0.6f, attack: Int = 4, decay: Int = 20, release: Int = 18): Note =
        Note(freqHz = freq, durationMs = ms, wave = wave, volume = vol, attackMs = attack, decayMs = decay, releaseMs = release)

    fun rest(ms: Int): Note = Note(0f, ms, Wave.SQUARE_50, 0f, 0, 0, 0)

    fun seq(vararg notes: Note): List<Note> = notes.toList()

    fun repeatNotes(notes: List<Note>, times: Int): List<Note> {
        val out = ArrayList<Note>(notes.size * max(0, times))
        repeat(times) { out.addAll(notes) }
        return out
    }

    /** Convenience to render a single note or sequence to PCM. */
    fun render(vararg notes: Note): ShortArray = synthNotes(notes.toList())

    fun render(notes: List<Note>, tailSilenceMs: Int = 30): ShortArray = synthNotes(notes, tailSilenceMs = tailSilenceMs)

    /** Apply a linear fade-in (samples). */
    fun fadeIn(pcm: ShortArray, samples: Int) {
        val n = min(samples, pcm.size)
        for (i in 0 until n) {
            val t = i.toFloat() / max(1, n)
            pcm[i] = (pcm[i] * t).toInt().toShort()
        }
    }

    /** Ensure loop boundary is smooth by fading end to near start level. */
    fun smoothLoop(pcm: ShortArray, fadeSamples: Int = 220) {
        val n = min(fadeSamples, pcm.size / 4)
        if (n <= 1) return
        // fade end out
        for (i in 0 until n) {
            val idx = pcm.size - n + i
            val t = 1f - i.toFloat() / n
            pcm[idx] = (pcm[idx] * t).toInt().toShort()
        }
        // fade start in slightly
        for (i in 0 until n) {
            val t = i.toFloat() / n
            pcm[i] = (pcm[i] * t).toInt().toShort()
        }
    }
}
