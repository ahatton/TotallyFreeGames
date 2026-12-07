package com.totallyfreegames.neonwhiskers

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

object Sfx {
    const val JUMP = 0
    const val LAND = 1
    const val FISH = 2
    const val GOLD = 3
    const val BUMP = 4
    const val HEART_LOST = 5
    const val HEART_GET = 6
    const val POWER = 7
    const val POP = 8
    const val MEW = 9
    const val UNLOCK = 10
    const val CLICK = 11
    const val WOOF = 12
    const val LULLABY = 13
    const val COUNT = 14
}

/** All sound is synthesised at start-up: no audio files are shipped. */
class Audio(private val ctx: Context) {
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(attrs).build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    /** Sound effects on/off. */
    @Volatile var enabled = true
    /** Music on/off (separate from effects). */
    @Volatile var musicOn = true
    @Volatile private var musicWanted = false
    @Volatile private var released = false

    init {
        Thread({ generate() }, "whiskers-audio").start()
    }

    private fun generate() {
        val sounds = arrayOf(
            Synth.jump(), Synth.land(), Synth.fish(), Synth.gold(), Synth.bump(), Synth.heartLost(),
            Synth.heartGet(), Synth.power(), Synth.pop(), Synth.mew(), Synth.unlock(), Synth.click(),
            Synth.woof(), Synth.lullaby()
        )
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            if (released) return
            val f = File(ctx.cacheDir, "whiskers_sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds
        musicLoop(Synth.music())
    }

    /** Streams the generated loop on this background thread; pauses when not wanted. */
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
        track.setVolume(0.4f)
        var pos = 0
        try {
            while (!released) {
                if (!(musicWanted && musicOn)) {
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
        if (!enabled) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, rate.coerceIn(0.5f, 2f))
    }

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

    private fun toPcm(b: FloatArray, gain: Float): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun tone(
        b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, wave: Int, vol: Float,
        decay: Float, lp: Float = 1f, attack: Float = 0.004f, vibrato: Float = 0f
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
            if (vibrato > 0f) f *= 1f + vibrato * sin(2.0 * PI * 6.0 * t).toFloat()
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

    private fun noise(
        b: FloatArray, start: Float, dur: Float, vol: Float, decay: Float,
        lp0: Float, lp1: Float, highpass: Boolean = false, attack: Float = 0.003f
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
            if (highpass) { v = raw - prev; prev = raw }
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += v * env * vol
        }
    }

    private fun midi(m: Int): Float = 440f * 2f.pow((m - 69) / 12f)

    fun jump(): ShortArray {
        val b = buf(0.18f)
        tone(b, 0f, 0.18f, 380f, 900f, SQUARE, 0.5f, 9f, lp = 0.4f)
        tone(b, 0f, 0.18f, 760f, 1800f, SINE, 0.25f, 12f)
        return toPcm(b, 0.6f)
    }

    fun land(): ShortArray {
        val b = buf(0.08f)
        noise(b, 0f, 0.08f, 0.8f, 40f, 0.15f, 0.05f)
        tone(b, 0f, 0.07f, 160f, 90f, SINE, 0.6f, 40f)
        return toPcm(b, 0.5f)
    }

    fun fish(): ShortArray {
        val b = buf(0.14f)
        tone(b, 0f, 0.06f, 1320f, 1320f, SINE, 0.8f, 30f)
        tone(b, 0.05f, 0.09f, 1980f, 1980f, SINE, 0.7f, 26f)
        return toPcm(b, 0.6f)
    }

    fun gold(): ShortArray {
        val b = buf(0.5f)
        val notes = intArrayOf(84, 88, 91, 96)
        for (i in notes.indices) tone(b, i * 0.06f, 0.3f, midi(notes[i]), midi(notes[i]), TRI, 0.6f, 9f)
        return toPcm(b, 0.65f)
    }

    fun bump(): ShortArray {
        val b = buf(0.35f)
        tone(b, 0f, 0.18f, 300f, 140f, SINE, 1f, 14f)
        tone(b, 0.12f, 0.22f, 520f, 360f, TRI, 0.5f, 10f, vibrato = 0.04f) // "oops"
        return toPcm(b, 0.7f)
    }

    fun heartLost(): ShortArray {
        val b = buf(0.4f)
        tone(b, 0f, 0.18f, midi(76), midi(76), TRI, 0.6f, 10f)
        tone(b, 0.16f, 0.24f, midi(72), midi(71), TRI, 0.6f, 8f)
        return toPcm(b, 0.55f)
    }

    fun heartGet(): ShortArray {
        val b = buf(0.4f)
        tone(b, 0f, 0.15f, midi(72), midi(72), TRI, 0.6f, 12f)
        tone(b, 0.1f, 0.15f, midi(76), midi(76), TRI, 0.6f, 12f)
        tone(b, 0.2f, 0.2f, midi(79), midi(79), TRI, 0.6f, 10f)
        return toPcm(b, 0.6f)
    }

    fun power(): ShortArray {
        val b = buf(0.45f)
        tone(b, 0f, 0.45f, 400f, 1600f, SQUARE, 0.35f, 4f, lp = 0.3f)
        tone(b, 0f, 0.45f, 800f, 3200f, SINE, 0.2f, 5f)
        noise(b, 0f, 0.4f, 0.15f, 6f, 1f, 1f, highpass = true)
        return toPcm(b, 0.6f)
    }

    fun pop(): ShortArray {
        val b = buf(0.12f)
        tone(b, 0f, 0.05f, 900f, 300f, SINE, 1f, 40f)
        noise(b, 0f, 0.1f, 0.6f, 40f, 1f, 1f, highpass = true)
        return toPcm(b, 0.7f)
    }

    fun mew(): ShortArray {
        val b = buf(0.4f)
        tone(b, 0f, 0.13f, 620f, 1050f, TRI, 0.8f, 2f, lp = 0.5f, attack = 0.03f, vibrato = 0.02f)
        tone(b, 0.12f, 0.26f, 1050f, 640f, TRI, 0.8f, 6f, lp = 0.5f, attack = 0.005f, vibrato = 0.03f)
        tone(b, 0f, 0.13f, 1240f, 2100f, SINE, 0.15f, 3f, attack = 0.03f)
        tone(b, 0.12f, 0.26f, 2100f, 1280f, SINE, 0.15f, 6f)
        return toPcm(b, 0.55f)
    }

    fun woof(): ShortArray {
        val b = buf(0.22f)
        tone(b, 0f, 0.2f, 320f, 170f, SAW, 0.7f, 14f, lp = 0.18f, attack = 0.01f)
        noise(b, 0f, 0.12f, 0.3f, 30f, 0.2f, 0.1f)
        return toPcm(b, 0.5f)
    }

    fun unlock(): ShortArray {
        val b = buf(1.0f)
        val notes = intArrayOf(72, 76, 79, 84)
        for (i in notes.indices) tone(b, i * 0.1f, 0.2f, midi(notes[i]), midi(notes[i]), SQUARE, 0.35f, 8f, lp = 0.4f)
        for (n in intArrayOf(72, 76, 79, 84)) tone(b, 0.42f, 0.55f, midi(n), midi(n), TRI, 0.3f, 4f)
        return toPcm(b, 0.65f)
    }

    fun click(): ShortArray {
        val b = buf(0.05f); tone(b, 0f, 0.05f, 1100f, 900f, SINE, 0.6f, 50f); return toPcm(b, 0.45f)
    }

    /** A slow music-box tune for nap time. */
    fun lullaby(): ShortArray {
        val notes = intArrayOf(79, 76, 72, 76, 74, 71, 67, 72)
        val step = 0.36f
        val b = buf(step * notes.size + 1.2f)
        for (i in notes.indices) {
            tone(b, i * step, 1.1f, midi(notes[i]), midi(notes[i]), SINE, 0.6f, 3.5f)
            tone(b, i * step, 0.6f, midi(notes[i] + 12), midi(notes[i] + 12), SINE, 0.12f, 6f)
        }
        tone(b, notes.size * step, 1.2f, midi(60), midi(60), TRI, 0.3f, 2.5f)
        return toPcm(b, 0.5f)
    }

    /** A bouncy 16-bar chiptune loop in C major: C - G - Am - F, with a seeded melody. */
    fun music(): ShortArray {
        val bpm = 126f
        val beat = 60f / bpm
        val beats = 64
        val b = buf(beat * beats)
        val roots = intArrayOf(48, 43, 45, 41)
        val chords = arrayOf(intArrayOf(72, 76, 79), intArrayOf(71, 74, 79), intArrayOf(72, 76, 81), intArrayOf(72, 77, 81))
        val scale = intArrayOf(72, 74, 76, 79, 81, 84) // pentatonic
        val mr = java.util.Random(2026)
        // two 4-bar phrases, each used twice (A A' B A) so it sounds like a tune
        val phraseA = IntArray(32) { -1 }
        val phraseB = IntArray(32) { -1 }
        for (ph in arrayOf(phraseA, phraseB)) {
            var idx = 2
            for (s in 0 until 32) {
                if (s % 2 == 1 && mr.nextFloat() < 0.45f) continue
                idx = (idx + mr.nextInt(3) - 1).coerceIn(0, scale.size - 1)
                ph[s] = scale[idx]
            }
            ph[31] = -1; ph[30] = -1; ph[28] = 72
        }
        for (beatI in 0 until beats) {
            val t = beatI * beat
            val ci = (beatI / 4) % 4
            tone(b, t, 0.16f, 130f, 50f, SINE, 0.7f, 20f) // kick
            if (beatI % 2 == 1) noise(b, t, 0.1f, 0.22f, 30f, 0.6f, 0.6f)
            for (e in 0 until 2) {
                val te = t + e * beat / 2f
                noise(b, te + beat / 4f, 0.03f, 0.1f, 80f, 1f, 1f, highpass = true)
                val bn = roots[ci] + (if (e == 1) 7 else 0)
                tone(b, te, beat / 2f * 0.8f, midi(bn), midi(bn), TRI, 0.35f, 6f)
                // chord stabs on off-beats
                if (e == 1) for (n in chords[ci]) tone(b, te, beat * 0.3f, midi(n - 12), midi(n - 12), SQUARE, 0.04f, 14f, lp = 0.3f)
            }
            // melody in eighths
            val section = beatI / 16
            val phrase = if (section == 2) phraseB else phraseA
            for (e in 0 until 2) {
                val s = (beatI % 16) * 2 + e
                val n = phrase[s]
                if (n < 0) continue
                val nn = if (section == 1 && s % 4 == 0) n + 12 else n
                tone(b, t + e * beat / 2f, beat / 2f * 0.9f, midi(nn), midi(nn), SQUARE, 0.12f, 7f, lp = 0.45f)
            }
        }
        return toPcm(b, 0.8f)
    }
}
