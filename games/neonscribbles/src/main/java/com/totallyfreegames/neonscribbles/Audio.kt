package com.totallyfreegames.neonscribbles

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
import kotlin.math.sin

object Sfx {
    const val SCRIBBLE = 0
    const val POP = 1
    const val SPLASH = 2
    const val BOING = 3
    const val SWISH = 4
    const val CHIME = 5
    const val CLICK = 6
    const val COUNT = 7
}

/** Sound effects, synthesised at start-up: no audio files are shipped. No music. */
class Audio(private val ctx: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    @Volatile var enabled = true

    init {
        Thread({ generate() }, "scribbles-audio").start()
    }

    private fun generate() {
        val sounds = arrayOf(
            Synth.scribble(), Synth.pop(), Synth.splash(), Synth.boing(),
            Synth.swish(), Synth.chime(), Synth.click()
        )
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            val f = File(ctx.cacheDir, "scribbles_sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds
    }

    fun play(id: Int, vol: Float = 1f, rate: Float = 1f) {
        if (!enabled) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun release() = pool.release()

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

private object Synth {
    const val SR = 22050
    private val rng = java.util.Random(99)

    private fun buf(sec: Float) = FloatArray((sec * SR).toInt())

    private fun toPcm(b: FloatArray, gain: Float): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    /** Sine tone sliding from [f0] to [f1], with an exponential decay and optional wobble. */
    private fun tone(
        b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, vol: Float, decay: Float,
        wobble: Float = 0f, wobbleHz: Float = 0f, attack: Float = 0.005f
    ) {
        val s0 = (start * SR).toInt()
        val n = (dur * SR).toInt()
        var ph = 0.0
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx >= b.size) break
            val t = i.toFloat() / SR
            val u = i.toFloat() / n
            var f = f0 + (f1 - f0) * u
            if (wobble > 0f) f *= 1f + wobble * sin(2 * PI * wobbleHz * t).toFloat() * exp(-t * 4f)
            ph += f / SR
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += sin(2 * PI * ph).toFloat() * env * vol
        }
    }

    /** Filtered noise; [lp0]..[lp1] is the low-pass amount over time (1 = bright, 0.02 = dull). */
    private fun noise(
        b: FloatArray, start: Float, dur: Float, vol: Float, decay: Float, lp0: Float, lp1: Float,
        highpass: Boolean = false, attack: Float = 0.004f
    ) {
        val s0 = (start * SR).toInt()
        val n = (dur * SR).toInt()
        var y = 0f
        var prev = 0f
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx >= b.size) break
            val t = i.toFloat() / SR
            val u = i.toFloat() / n
            val raw = rng.nextFloat() * 2f - 1f
            y += (raw - y) * (lp0 + (lp1 - lp0) * u)
            var v = y
            if (highpass) {
                v = y - prev
                prev = y
            }
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += v * env * vol
        }
    }

    fun scribble(): ShortArray {
        val b = buf(0.08f)
        noise(b, 0f, 0.08f, 1f, 25f, 0.35f, 0.2f, attack = 0.012f)
        return toPcm(b, 0.35f)
    }

    fun pop(): ShortArray {
        val b = buf(0.14f)
        tone(b, 0f, 0.1f, 320f, 950f, 1f, 22f)
        tone(b, 0.05f, 0.09f, 900f, 1300f, 0.4f, 30f)
        return toPcm(b, 0.7f)
    }

    fun splash(): ShortArray {
        val b = buf(0.55f)
        noise(b, 0f, 0.5f, 1f, 7f, 0.6f, 0.04f)
        for (k in 0 until 6) {
            val st = 0.05f + k * 0.07f
            val f = 500f + rng.nextInt(500)
            tone(b, st, 0.07f, f, f * 1.8f, 0.45f, 30f)
        }
        return toPcm(b, 0.7f)
    }

    fun boing(): ShortArray {
        val b = buf(0.45f)
        tone(b, 0f, 0.45f, 260f, 140f, 1f, 6f, wobble = 0.18f, wobbleHz = 14f)
        return toPcm(b, 0.7f)
    }

    fun swish(): ShortArray {
        val b = buf(0.12f)
        noise(b, 0f, 0.12f, 1f, 18f, 0.9f, 0.9f, highpass = true, attack = 0.03f)
        return toPcm(b, 0.3f)
    }

    fun chime(): ShortArray {
        val b = buf(1.0f)
        val notes = floatArrayOf(1047f, 1319f, 1568f, 2093f)
        for (i in notes.indices) {
            tone(b, i * 0.08f, 0.9f - i * 0.08f, notes[i], notes[i], 0.6f, 5f)
            tone(b, i * 0.08f, 0.5f, notes[i] * 2f, notes[i] * 2f, 0.15f, 9f)
        }
        return toPcm(b, 0.7f)
    }

    fun click(): ShortArray {
        val b = buf(0.04f)
        tone(b, 0f, 0.04f, 1100f, 1100f, 0.6f, 60f)
        return toPcm(b, 0.45f)
    }
}
