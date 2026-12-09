package com.totallyfreegames.neonlinks

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Sound ids. Notes 0..8 are each colour's note; ticks 9..17 are quiet versions of them. */
object Sfx {
    const val NOTE0 = 0
    const val TICK0 = 9
    const val BONK = 18
    const val WHOOSH = 19
    const val SPARKLE = 20
    const val CLICK = 21
    const val HINT = 22
    const val COUNT = 23
}

/** All sound is synthesised at start-up: no audio files are shipped. */
class Audio(private val ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    ).build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    @Volatile var enabled = true
    @Volatile private var released = false

    init {
        Thread({ generate() }, "links-audio").start()
    }

    private fun generate() {
        val sounds = ArrayList<ShortArray>()
        for (i in 0 until 9) sounds.add(Synth.note(Synth.SCALE[i]))
        for (i in 0 until 9) sounds.add(Synth.tick(Synth.SCALE[i]))
        sounds.add(Synth.bonk()); sounds.add(Synth.whoosh()); sounds.add(Synth.sparkle())
        sounds.add(Synth.click()); sounds.add(Synth.hint())
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            if (released) return
            val f = File(ctx.cacheDir, "links_sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds
    }

    fun play(id: Int, vol: Float = 1f) {
        if (!enabled || released) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, 1f)
    }

    fun release() {
        released = true
        pool.release()
    }

    private fun writeWav(f: File, pcm: ShortArray) {
        val dataLen = pcm.size * 2
        val bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()); bb.putInt(36 + dataLen); bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray()); bb.putInt(16); bb.putShort(1); bb.putShort(1)
        bb.putInt(Synth.SR); bb.putInt(Synth.SR * 2); bb.putShort(2); bb.putShort(16)
        bb.put("data".toByteArray()); bb.putInt(dataLen)
        for (s in pcm) bb.putShort(s)
        FileOutputStream(f).use { it.write(bb.array()) }
    }
}

object Synth {
    const val SR = 22050
    /** C major pentatonic, so any mix of colours sounds nice together. */
    val SCALE = intArrayOf(60, 62, 64, 67, 69, 72, 74, 76, 79)
    private val rng = java.util.Random(5)

    private fun buf(sec: Float) = FloatArray((sec * SR).toInt())
    private fun midi(m: Int) = 440f * 2f.pow((m - 69) / 12f)

    private fun toPcm(b: FloatArray, gain: Float): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun sine(b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, vol: Float, decay: Float, attack: Float = 0.004f) {
        val s0 = (start * SR).toInt()
        val n = (dur * SR).toInt()
        var ph = 0.0
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx >= b.size) break
            val t = i.toFloat() / SR
            val f = f0 + (f1 - f0) * i / n
            ph += f / SR
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += sin(2.0 * PI * ph).toFloat() * env * vol
        }
    }

    /** A soft bell: the colour's note with a little shimmer on top. */
    fun note(m: Int): ShortArray {
        val b = buf(0.9f)
        val f = midi(m)
        sine(b, 0f, 0.9f, f, f, 1f, 4f)
        sine(b, 0f, 0.6f, f * 2f, f * 2f, 0.35f, 7f)
        sine(b, 0f, 0.3f, f * 3f, f * 3f, 0.12f, 12f)
        return toPcm(b, 0.6f)
    }

    fun tick(m: Int): ShortArray {
        val b = buf(0.06f)
        val f = midi(m + 12)
        sine(b, 0f, 0.06f, f, f, 1f, 60f, 0.002f)
        return toPcm(b, 0.3f)
    }

    fun bonk(): ShortArray {
        val b = buf(0.14f)
        sine(b, 0f, 0.14f, 180f, 110f, 1f, 25f)
        return toPcm(b, 0.45f)
    }

    fun whoosh(): ShortArray {
        val b = buf(0.25f)
        var y = 0f
        for (i in b.indices) {
            val u = i.toFloat() / b.size
            y += (rng.nextFloat() * 2f - 1f - y) * (0.05f + 0.25f * u)
            b[i] = y * sin(PI * u).toFloat()
        }
        return toPcm(b, 0.35f)
    }

    fun sparkle(): ShortArray {
        val b = buf(0.8f)
        val notes = intArrayOf(84, 88, 91, 96, 100)
        for ((i, m) in notes.withIndex()) sine(b, i * 0.07f, 0.5f, midi(m), midi(m), 0.6f, 8f)
        return toPcm(b, 0.45f)
    }

    fun click(): ShortArray {
        val b = buf(0.05f)
        sine(b, 0f, 0.05f, 900f, 600f, 1f, 70f, 0.001f)
        return toPcm(b, 0.35f)
    }

    fun hint(): ShortArray {
        val b = buf(0.5f)
        sine(b, 0f, 0.5f, midi(72), midi(84), 0.8f, 5f)
        sine(b, 0.05f, 0.45f, midi(79), midi(91), 0.4f, 6f)
        return toPcm(b, 0.45f)
    }
}
