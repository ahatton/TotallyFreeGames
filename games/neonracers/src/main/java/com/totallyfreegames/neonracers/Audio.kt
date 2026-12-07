package com.totallyfreegames.neonracers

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
    const val CLICK = 0
    const val STAR = 1
    const val BOING = 2
    const val PAD = 3
    const val TURBO = 4
    const val WHEE = 5
    const val LAND = 6
    const val BEEP = 7
    const val GO = 8
    const val FANFARE = 9
    const val COIN = 10
    const val UNLOCK = 11
    const val BUMPY = 12
    const val READY = 13
    const val HORN0 = 14 // 14..19, one per vehicle
    const val ENGINE = 20
    const val COUNT = 21
}

/** All sound is synthesised at start-up: no audio files are shipped. */
class Audio(private val ctx: Context) {
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attrs).build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    @Volatile var enabled = true
        set(v) { field = v; if (!v) engineOff() }
    @Volatile var musicOn = true
    @Volatile private var musicWanted = false
    @Volatile private var released = false
    private var engineStream = 0
    private var engineRate = 1f
    private var engineVol = 0f

    init {
        Thread({ generate() }, "racers-audio").start()
    }

    private fun generate() {
        val sounds = arrayOf(
            Synth.click(), Synth.star(), Synth.boing(), Synth.pad(), Synth.turbo(), Synth.whee(), Synth.land(),
            Synth.beep(), Synth.go(), Synth.fanfare(), Synth.coin(), Synth.unlock(), Synth.bumpy(), Synth.ready(),
            Synth.hornBeep(), Synth.hornBell(), Synth.hornIceCream(), Synth.hornHonk(), Synth.hornNeigh(), Synth.hornPew(),
            Synth.engine()
        )
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            if (released) return
            val f = File(ctx.cacheDir, "racers_sfx$i.wav")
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
        track.setVolume(0.32f)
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
        if (!enabled || released) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    /** Engine hum: [speed] 0..1.4 sets pitch. Call every frame while racing; [engineOff] to stop. */
    fun engine(speed: Float, vol: Float) {
        if (!enabled || released) return
        val s = ids[Sfx.ENGINE]
        if (s == 0) return
        if (engineStream == 0) {
            engineStream = pool.play(s, vol, vol, 0, -1, 0.6f)
            engineRate = 0.6f; engineVol = vol
        }
        val rate = (0.6f + speed * 0.9f).coerceIn(0.5f, 2f)
        if (abs(rate - engineRate) > 0.02f) { pool.setRate(engineStream, rate); engineRate = rate }
        if (abs(vol - engineVol) > 0.03f) { pool.setVolume(engineStream, vol, vol); engineVol = vol }
    }

    fun engineOff() {
        if (engineStream != 0 && !released) pool.stop(engineStream)
        engineStream = 0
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
    private val rng = java.util.Random(55)

    private fun buf(sec: Float) = FloatArray((sec * SR).toInt())

    private fun toPcm(b: FloatArray, gain: Float, fade: Boolean = true): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun tone(
        b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, wave: Int, vol: Float,
        decay: Float, lp: Float = 1f, attack: Float = 0.004f, vibrato: Float = 0f, vibHz: Float = 6f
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

    fun click(): ShortArray { val b = buf(0.05f); tone(b, 0f, 0.05f, 1100f, 900f, SINE, 0.6f, 50f); return toPcm(b, 0.45f) }

    fun star(): ShortArray {
        val b = buf(0.16f)
        tone(b, 0f, 0.07f, midi(88), midi(88), SQUARE, 0.4f, 25f, lp = 0.5f)
        tone(b, 0.05f, 0.11f, midi(95), midi(95), SINE, 0.7f, 22f)
        return toPcm(b, 0.55f)
    }

    fun boing(): ShortArray {
        val b = buf(0.4f)
        tone(b, 0f, 0.4f, 180f, 520f, SINE, 1f, 7f, vibrato = 0.18f, vibHz = 18f)
        noise(b, 0f, 0.06f, 0.4f, 40f, 0.3f, 0.1f)
        return toPcm(b, 0.6f)
    }

    fun pad(): ShortArray {
        val b = buf(0.45f)
        noise(b, 0f, 0.45f, 0.6f, 5f, 0.05f, 0.6f, attack = 0.08f)
        tone(b, 0f, 0.4f, 300f, 1200f, SINE, 0.4f, 5f)
        return toPcm(b, 0.55f)
    }

    fun turbo(): ShortArray {
        val b = buf(0.9f)
        tone(b, 0f, 0.9f, 90f, 260f, SAW, 0.6f, 2f, lp = 0.15f)
        noise(b, 0f, 0.9f, 0.5f, 2.5f, 0.1f, 0.5f, attack = 0.05f)
        tone(b, 0f, 0.5f, 600f, 1800f, SINE, 0.2f, 4f)
        return toPcm(b, 0.65f)
    }

    fun whee(): ShortArray {
        val b = buf(0.6f)
        tone(b, 0f, 0.6f, 500f, 1300f, TRI, 0.8f, 2f, lp = 0.5f, attack = 0.03f, vibrato = 0.04f)
        tone(b, 0f, 0.6f, 1000f, 2600f, SINE, 0.15f, 3f)
        return toPcm(b, 0.55f)
    }

    fun land(): ShortArray {
        val b = buf(0.12f)
        noise(b, 0f, 0.1f, 0.8f, 30f, 0.15f, 0.05f)
        tone(b, 0f, 0.1f, 140f, 70f, SINE, 0.7f, 30f)
        return toPcm(b, 0.55f)
    }

    fun beep(): ShortArray { val b = buf(0.22f); tone(b, 0f, 0.22f, midi(72), midi(72), SQUARE, 0.6f, 6f, lp = 0.5f); return toPcm(b, 0.55f) }

    fun go(): ShortArray {
        val b = buf(0.6f)
        tone(b, 0f, 0.6f, midi(84), midi(84), SQUARE, 0.5f, 4f, lp = 0.5f)
        tone(b, 0f, 0.6f, midi(79), midi(79), TRI, 0.4f, 4f)
        return toPcm(b, 0.6f)
    }

    fun fanfare(): ShortArray {
        val b = buf(1.6f)
        val notes = intArrayOf(67, 72, 76, 79, 76, 79, 84)
        val times = floatArrayOf(0f, 0.12f, 0.24f, 0.36f, 0.6f, 0.72f, 0.84f)
        for (i in notes.indices) {
            val d = if (i == notes.size - 1) 0.75f else 0.16f
            tone(b, times[i], d, midi(notes[i]), midi(notes[i]), SQUARE, 0.35f, if (i == notes.size - 1) 2.5f else 8f, lp = 0.45f)
            tone(b, times[i], d, midi(notes[i] - 12), midi(notes[i] - 12), TRI, 0.3f, 4f)
        }
        return toPcm(b, 0.65f)
    }

    fun coin(): ShortArray {
        val b = buf(0.12f)
        tone(b, 0f, 0.04f, midi(83), midi(83), SQUARE, 0.4f, 20f, lp = 0.6f)
        tone(b, 0.04f, 0.08f, midi(88), midi(88), SQUARE, 0.4f, 20f, lp = 0.6f)
        return toPcm(b, 0.4f)
    }

    fun unlock(): ShortArray {
        val b = buf(1.0f)
        val notes = intArrayOf(72, 76, 79, 84)
        for (i in notes.indices) tone(b, i * 0.1f, 0.2f, midi(notes[i]), midi(notes[i]), SQUARE, 0.35f, 8f, lp = 0.4f)
        for (n in intArrayOf(72, 76, 79, 84)) tone(b, 0.42f, 0.55f, midi(n), midi(n), TRI, 0.3f, 4f)
        return toPcm(b, 0.65f)
    }

    fun bumpy(): ShortArray {
        val b = buf(0.12f)
        noise(b, 0f, 0.12f, 0.8f, 20f, 0.08f, 0.04f)
        tone(b, 0f, 0.1f, 80f, 60f, SINE, 0.5f, 20f)
        return toPcm(b, 0.35f)
    }

    fun ready(): ShortArray {
        val b = buf(0.4f)
        for (i in 0 until 3) tone(b, i * 0.08f, 0.2f, midi(84 + i * 4), midi(84 + i * 4), SINE, 0.6f, 10f)
        return toPcm(b, 0.5f)
    }

    // ---- horns, one per vehicle

    fun hornBeep(): ShortArray {
        val b = buf(0.45f)
        for (s in floatArrayOf(0f, 0.22f)) {
            tone(b, s, 0.16f, 520f, 520f, SQUARE, 0.5f, 3f, lp = 0.35f)
            tone(b, s, 0.16f, 655f, 655f, SQUARE, 0.4f, 3f, lp = 0.35f)
        }
        return toPcm(b, 0.6f)
    }

    fun hornBell(): ShortArray {
        val b = buf(0.8f)
        for (s in floatArrayOf(0f, 0.18f)) {
            tone(b, s, 0.6f, 2100f, 2100f, SINE, 0.6f, 6f)
            tone(b, s, 0.6f, 2100f * 2.76f, 2100f * 2.76f, SINE, 0.15f, 10f)
            tone(b, s, 0.6f, 1400f, 1400f, SINE, 0.2f, 8f)
        }
        return toPcm(b, 0.5f)
    }

    fun hornIceCream(): ShortArray {
        val notes = intArrayOf(79, 76, 79, 81, 79, 76, 72, 74, 76)
        val step = 0.14f
        val b = buf(step * notes.size + 0.3f)
        for (i in notes.indices) {
            tone(b, i * step, 0.3f, midi(notes[i]), midi(notes[i]), SINE, 0.6f, 6f)
            tone(b, i * step, 0.2f, midi(notes[i] + 12), midi(notes[i] + 12), SINE, 0.15f, 10f)
        }
        return toPcm(b, 0.5f)
    }

    fun hornHonk(): ShortArray {
        val b = buf(0.7f)
        tone(b, 0f, 0.65f, 110f, 104f, SAW, 0.7f, 1f, lp = 0.12f, attack = 0.02f)
        tone(b, 0f, 0.65f, 165f, 158f, SAW, 0.5f, 1f, lp = 0.12f, attack = 0.02f)
        return toPcm(b, 0.7f)
    }

    fun hornNeigh(): ShortArray {
        val b = buf(1.0f)
        tone(b, 0f, 0.55f, 1300f, 700f, TRI, 0.7f, 2f, lp = 0.5f, attack = 0.03f, vibrato = 0.08f, vibHz = 14f)
        for (i in 0 until 5) tone(b, 0.45f + i * 0.08f, 0.3f, midi(88 + i * 3), midi(88 + i * 3), SINE, 0.3f, 8f)
        return toPcm(b, 0.55f)
    }

    fun hornPew(): ShortArray {
        val b = buf(0.45f)
        for (s in floatArrayOf(0f, 0.2f)) tone(b, s, 0.17f, 1800f, 300f, SQUARE, 0.45f, 8f, lp = 0.5f)
        return toPcm(b, 0.5f)
    }

    /** A seamless 0.5 s engine loop (all partials fit a whole number of cycles). */
    fun engine(): ShortArray {
        val len = 0.5f
        val n = (len * SR).toInt()
        val b = FloatArray(n)
        val fs = floatArrayOf(80f, 160f, 240f, 40f)
        val vs = floatArrayOf(0.6f, 0.3f, 0.12f, 0.35f)
        var y = 0f
        // run the low-pass twice so the loop point matches
        for (pass in 0..1) for (i in 0 until n) {
            val t = i.toFloat() / SR
            var v = 0f
            for (j in fs.indices) {
                val p = (fs[j] * t) % 1f
                v += (2f * p - 1f) * vs[j]
            }
            // putt-putt wobble at 8 Hz
            v *= 0.8f + 0.2f * sin(2.0 * PI * 8.0 * t).toFloat()
            y += (v - y) * 0.12f
            if (pass == 1) b[i] = y
        }
        return toPcm(b, 0.5f)
    }

    /** A bouncy 16-bar chiptune loop in F major: F - C - Dm - Bb, with a seeded melody. */
    fun music(): ShortArray {
        val bpm = 132f
        val beat = 60f / bpm
        val beats = 64
        val b = buf(beat * beats)
        val roots = intArrayOf(41, 48, 50, 46)
        val chords = arrayOf(intArrayOf(77, 81, 84), intArrayOf(76, 79, 84), intArrayOf(77, 81, 86), intArrayOf(77, 82, 86))
        val scale = intArrayOf(77, 79, 81, 84, 86, 89)
        val mr = java.util.Random(3141)
        val phraseA = IntArray(32) { -1 }
        val phraseB = IntArray(32) { -1 }
        for (ph in arrayOf(phraseA, phraseB)) {
            var idx = 2
            for (s in 0 until 32) {
                if (s % 2 == 1 && mr.nextFloat() < 0.5f) continue
                idx = (idx + mr.nextInt(3) - 1).coerceIn(0, scale.size - 1)
                ph[s] = scale[idx]
            }
            ph[31] = -1; ph[30] = -1; ph[28] = 77
        }
        for (beatI in 0 until beats) {
            val t = beatI * beat
            val ci = (beatI / 4) % 4
            tone(b, t, 0.16f, 130f, 50f, SINE, 0.7f, 20f)
            if (beatI % 2 == 1) noise(b, t, 0.1f, 0.22f, 30f, 0.6f, 0.6f)
            for (e in 0 until 2) {
                val te = t + e * beat / 2f
                noise(b, te + beat / 4f, 0.03f, 0.1f, 80f, 1f, 1f, highpass = true)
                val bn = roots[ci] + (if (e == 1) 12 else 0)
                tone(b, te, beat / 2f * 0.8f, midi(bn), midi(bn), TRI, 0.35f, 6f)
                if (e == 1) for (nn in chords[ci]) tone(b, te, beat * 0.3f, midi(nn - 12), midi(nn - 12), SQUARE, 0.04f, 14f, lp = 0.3f)
            }
            val section = beatI / 16
            val phrase = if (section == 2) phraseB else phraseA
            for (e in 0 until 2) {
                val s = (beatI % 16) * 2 + e
                val nn = phrase[s]
                if (nn < 0) continue
                val note = if (section == 3 && s % 4 == 0) nn + 12 else nn
                tone(b, t + e * beat / 2f, beat / 2f * 0.9f, midi(note), midi(note), SQUARE, 0.12f, 7f, lp = 0.45f)
            }
        }
        return toPcm(b, 0.8f)
    }
}
