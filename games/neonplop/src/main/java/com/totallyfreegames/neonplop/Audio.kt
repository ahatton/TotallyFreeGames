package com.totallyfreegames.neonplop

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Sound ids. The first six are the farts, in [Pal] fart order. */
object Sfx {
    const val FART0 = 0
    const val BOING = 6
    const val SQUEAK = 7
    const val THUP = 8
    const val PLOP = 9
    const val FLUSH = 10
    const val SPLAT = 11
    const val DING = 12
    const val STAR = 13
    const val TROMBONE = 14
    const val CLICK = 15
    const val STRETCH = 16
    const val UNLOCK = 17
    const val COUNT = 18
}

/** All sound is synthesised at start-up: no audio files are shipped. */
class Audio(private val ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    ).build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    @Volatile var enabled = true
    @Volatile private var musicWanted = false
    @Volatile private var released = false
    private val rnd = java.util.Random()

    init {
        Thread({ generate() }, "plop-audio").start()
    }

    private fun generate() {
        val sounds = arrayOf(
            Synth.fartSqueaky(), Synth.fartTrumpet(), Synth.fartTuba(), Synth.fartRaspberry(), Synth.fartTiny(), Synth.fartSilent(),
            Synth.boing(), Synth.squeak(), Synth.thup(), Synth.plop(), Synth.flush(), Synth.splat(), Synth.ding(),
            Synth.star(), Synth.trombone(), Synth.click(), Synth.stretch(), Synth.unlock(),
        )
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            if (released) return
            val f = File(ctx.cacheDir, "plop_sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds
        musicLoop(Synth.music())
    }

    private fun musicLoop(m: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(Synth.SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(Synth.SR)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(max(minBuf, 8192) * 2)
            .build()
        track.setVolume(0.28f)
        var pos = 0
        try {
            while (!released) {
                if (!(musicWanted && enabled)) {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                    Thread.sleep(60)
                    continue
                }
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
                val n = kotlin.math.min(2048, m.size - pos)
                track.write(m, pos, n)
                pos += n
                if (pos >= m.size) pos = 0
            }
        } catch (_: Exception) {
        } finally {
            track.release()
        }
    }

    fun play(id: Int, vol: Float = 1f, rate: Float = 1f) {
        if (!enabled || released) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    /** A fart, a little different every time. */
    fun fart(kind: Int, vol: Float = 1f) = play(Sfx.FART0 + kind, vol, 0.9f + rnd.nextFloat() * 0.2f)

    fun setMusicActive(active: Boolean) { musicWanted = active }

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
    private const val SINE = 0
    private const val SQUARE = 1
    private const val SAW = 2
    private const val TRI = 3
    private val rng = java.util.Random(77)

    private fun buf(sec: Float) = FloatArray((sec * SR).toInt())
    private fun midi(m: Int): Float = 440f * 2f.pow((m - 69) / 12f)

    private fun toPcm(b: FloatArray, gain: Float): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun tone(
        b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, wave: Int, vol: Float,
        decay: Float, lp: Float = 1f, attack: Float = 0.004f, vibrato: Float = 0f, vibHz: Float = 6f,
    ) {
        val s0 = (start * SR).toInt()
        val n = (dur * SR).toInt()
        var ph = 0.0
        var y = 0f
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx >= b.size) break
            val t = i.toFloat() / SR
            val u = i.toFloat() / n
            var f = f0 + (f1 - f0) * u
            if (vibrato > 0f) f *= 1f + vibrato * sin(2.0 * PI * vibHz * t).toFloat()
            ph += f / SR
            ph -= floor(ph)
            val p = ph.toFloat()
            var v = when (wave) {
                SINE -> sin(2.0 * PI * p).toFloat()
                SQUARE -> if (p < 0.5f) 0.7f else -0.7f
                SAW -> 2f * p - 1f
                else -> 4f * abs(p - 0.5f) - 1f
            }
            if (lp < 1f) { y += (v - y) * lp; v = y }
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += v * env * vol
        }
    }

    private fun noise(b: FloatArray, start: Float, dur: Float, vol: Float, decay: Float, lp0: Float, lp1: Float, attack: Float = 0.003f) {
        val s0 = (start * SR).toInt()
        val n = (dur * SR).toInt()
        var y = 0f
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx >= b.size) break
            val t = i.toFloat() / SR
            val u = i.toFloat() / n
            y += (rng.nextFloat() * 2f - 1f - y) * (lp0 + (lp1 - lp0) * u)
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += y * env * vol
        }
    }

    /**
     * The fart engine: a buzzy tone sliding from [f0] to [f1], chopped by a jittery
     * [flutter] (the "brrrp"), with some breathy [breath] noise and a soft low-pass.
     */
    private fun fart(dur: Float, f0: Float, f1: Float, flutter: Float, breath: Float, lp: Float, seed: Long): ShortArray {
        val r = java.util.Random(seed)
        val b = buf(dur)
        var ph = 0.0
        var fph = 0.0
        var ny = 0f
        var y = 0f
        var jitter = 1f
        for (i in b.indices) {
            val t = i.toFloat() / SR
            val u = t / dur
            if (i % 400 == 0) jitter = 0.8f + r.nextFloat() * 0.45f
            val f = (f0 + (f1 - f0) * u) * (1f + 0.06f * sin(2.0 * PI * 4.5 * t).toFloat()) * jitter
            ph += f / SR; ph -= floor(ph)
            fph += flutter * jitter / SR; fph -= floor(fph)
            val p = ph.toFloat()
            val buzz = if (p < 0.3f) 1f else -0.43f
            val chop = sin(PI * fph).toFloat().let { it * it * it }
            ny += (r.nextFloat() * 2f - 1f - ny) * 0.25f
            val v = (buzz * (1f - breath) + ny * breath * 2f) * (0.35f + 0.65f * chop)
            y += (v - y) * lp
            var env = 1f
            if (t < 0.02f) env = t / 0.02f
            if (u > 0.7f) env *= (1f - u) / 0.3f
            env *= 0.75f + 0.25f * sin(2.0 * PI * 1.7 * t).toFloat()
            b[i] = y * env
        }
        return toPcm(b, 0.8f)
    }

    fun fartSqueaky() = fart(0.45f, 420f, 640f, 34f, 0.15f, 0.35f, 1)
    fun fartTrumpet() = fart(0.7f, 230f, 205f, 28f, 0.1f, 0.3f, 2)
    fun fartTuba() = fart(1.0f, 78f, 55f, 17f, 0.2f, 0.22f, 3)
    fun fartRaspberry() = fart(0.6f, 125f, 105f, 42f, 0.45f, 0.4f, 4)
    fun fartTiny() = fart(0.17f, 520f, 470f, 40f, 0.1f, 0.35f, 5)

    /** Silent but deadly: just a sneaky little hiss. */
    fun fartSilent(): ShortArray {
        val b = buf(0.9f)
        for (i in b.indices) {
            val u = i.toFloat() / b.size
            b[i] = (rng.nextFloat() * 2f - 1f) * sin(PI * u).toFloat()
        }
        var y = 0f
        for (i in b.indices) { y += (b[i] - y) * 0.08f; b[i] = y }
        return toPcm(b, 0.25f)
    }

    fun boing(): ShortArray {
        val b = buf(0.35f)
        tone(b, 0f, 0.35f, 170f, 340f, SINE, 1f, 7f, vibrato = 0.12f, vibHz = 14f)
        tone(b, 0f, 0.2f, 340f, 680f, TRI, 0.3f, 14f)
        return toPcm(b, 0.5f)
    }

    fun squeak(): ShortArray {
        val b = buf(0.22f)
        tone(b, 0f, 0.1f, 1300f, 1900f, SINE, 1f, 3f, vibrato = 0.03f, vibHz = 30f)
        tone(b, 0.09f, 0.13f, 1900f, 1250f, SINE, 0.9f, 8f)
        return toPcm(b, 0.4f)
    }

    fun thup(): ShortArray {
        val b = buf(0.15f)
        noise(b, 0f, 0.15f, 1f, 30f, 0.2f, 0.05f)
        tone(b, 0f, 0.1f, 140f, 80f, SINE, 0.7f, 30f)
        return toPcm(b, 0.45f)
    }

    fun plop(): ShortArray {
        val b = buf(0.9f)
        tone(b, 0f, 0.12f, 700f, 180f, SINE, 1f, 10f)
        noise(b, 0.05f, 0.6f, 0.5f, 6f, 0.5f, 0.08f)
        for (k in 0 until 5) {
            val st = 0.12f + k * 0.08f + rng.nextFloat() * 0.04f
            val f = 900f + rng.nextFloat() * 900f
            tone(b, st, 0.06f, f, f * 1.6f, SINE, 0.25f, 30f)
        }
        return toPcm(b, 0.7f)
    }

    /** A swirly flush: rushing water that rises and falls, with gurgles. */
    fun flush(): ShortArray {
        val dur = 1.8f
        val b = buf(dur)
        var y = 0f
        for (i in b.indices) {
            val t = i.toFloat() / SR
            val u = t / dur
            val cut = 0.05f + 0.25f * (0.5f + 0.5f * sin(2.0 * PI * 3.0 * t).toFloat()) * (1f - u)
            y += (rng.nextFloat() * 2f - 1f - y) * cut
            val env = sin(PI * u.coerceAtMost(1f)).toFloat().pow(0.6f)
            b[i] = y * env
        }
        for (k in 0 until 7) {
            val st = 0.6f + k * 0.15f
            val f = 260f + rng.nextFloat() * 200f
            tone(b, st, 0.1f, f, f * 0.6f, SINE, 0.25f, 18f)
        }
        return toPcm(b, 0.6f)
    }

    fun splat(): ShortArray {
        val b = buf(0.35f)
        noise(b, 0f, 0.35f, 1f, 14f, 0.6f, 0.1f)
        tone(b, 0f, 0.12f, 160f, 60f, SINE, 0.8f, 20f)
        return toPcm(b, 0.55f)
    }

    fun ding(): ShortArray {
        val b = buf(0.6f)
        tone(b, 0f, 0.6f, midi(88), midi(88), SINE, 1f, 6f)
        tone(b, 0.06f, 0.5f, midi(95), midi(95), SINE, 0.6f, 7f)
        return toPcm(b, 0.45f)
    }

    fun star(): ShortArray {
        val b = buf(0.7f)
        val notes = intArrayOf(79, 83, 86, 91)
        for ((i, m) in notes.withIndex()) tone(b, i * 0.06f, 0.5f, midi(m), midi(m), TRI, 0.6f, 6f)
        return toPcm(b, 0.5f)
    }

    /** Sad wah-wah-wah-waaah. */
    fun trombone(): ShortArray {
        val b = buf(2.0f)
        val notes = intArrayOf(58, 57, 56)
        for ((i, m) in notes.withIndex()) tone(b, i * 0.38f, 0.36f, midi(m), midi(m), SAW, 0.6f, 2f, lp = 0.12f, attack = 0.03f)
        tone(b, 1.14f, 0.85f, midi(55), midi(54), SAW, 0.6f, 1.2f, lp = 0.12f, attack = 0.03f, vibrato = 0.02f, vibHz = 5f)
        return toPcm(b, 0.5f)
    }

    fun click(): ShortArray {
        val b = buf(0.05f)
        tone(b, 0f, 0.05f, 900f, 600f, SINE, 1f, 60f, attack = 0.001f)
        return toPcm(b, 0.35f)
    }

    fun stretch(): ShortArray {
        val b = buf(0.35f)
        tone(b, 0f, 0.35f, 200f, 420f, SAW, 0.5f, 3f, lp = 0.08f, vibrato = 0.05f, vibHz = 25f)
        return toPcm(b, 0.25f)
    }

    fun unlock(): ShortArray {
        val b = buf(0.9f)
        val notes = intArrayOf(72, 76, 79, 84, 88)
        for ((i, m) in notes.withIndex()) tone(b, i * 0.08f, 0.5f, midi(m), midi(m), SQUARE, 0.25f, 6f, lp = 0.4f)
        return toPcm(b, 0.45f)
    }

    /**
     * A silly oom-pah loop in G major (G - C - D - G), 112 bpm: a tuba-ish bass on the beat,
     * chord "pahs" in between, and a bouncy seeded tune on a soft clarinet-like square.
     */
    fun music(): ShortArray {
        val bpm = 112f
        val beat = 60f / bpm
        val beats = 64
        val b = buf(beat * beats)
        val roots = intArrayOf(43, 48, 50, 43)
        val fifths = intArrayOf(50, 55, 57, 50)
        val chords = arrayOf(intArrayOf(67, 71, 74), intArrayOf(67, 72, 76), intArrayOf(66, 69, 74), intArrayOf(67, 71, 74))
        val scale = intArrayOf(74, 76, 78, 79, 81, 83, 86)
        val mr = java.util.Random(2718)
        val phrases = Array(2) { IntArray(16) { -1 } }
        for (ph in phrases) {
            var idx = 3
            for (s in 0 until 16) {
                if (s % 4 == 3 && mr.nextFloat() < 0.6f) continue
                idx = (idx + mr.nextInt(5) - 2).coerceIn(0, scale.size - 1)
                ph[s] = scale[idx]
            }
            ph[15] = -1
        }
        for (beatI in 0 until beats) {
            val t = beatI * beat
            val bar = beatI / 4
            val ci = bar % 4
            if (beatI % 2 == 0) {
                val bn = if (beatI % 4 == 0) roots[ci] else fifths[ci] - 12
                tone(b, t, beat * 0.7f, midi(bn), midi(bn), SAW, 0.5f, 4f, lp = 0.08f, attack = 0.015f)
            } else {
                for (nn in chords[ci]) tone(b, t, beat * 0.35f, midi(nn - 12), midi(nn - 12), SQUARE, 0.07f, 10f, lp = 0.3f)
                noise(b, t, 0.05f, 0.08f, 60f, 0.9f, 0.9f)
            }
            // tune: eighth notes, phrase A A B A
            val section = (beatI / 16) % 4
            val phrase = if (section == 2) phrases[1] else phrases[0]
            for (e in 0 until 2) {
                val s = ((beatI % 8) * 2 + e)
                val nn = phrase[s]
                if (nn < 0) continue
                tone(b, t + e * beat / 2f, beat / 2f * 0.8f, midi(nn), midi(nn), SQUARE, 0.13f, 5f, lp = 0.35f, vibrato = 0.01f)
            }
        }
        return toPcm(b, 0.8f)
    }
}
