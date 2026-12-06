package com.totallyfreegames.neonnoodle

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
    const val EAT = 0
    const val BIG = 1
    const val POWER = 2
    const val BITE = 3
    const val BITTEN = 4
    const val DEATH = 5
    const val BOOST = 6
    const val READY = 7
    const val PAD = 8
    const val CLICK = 9
    const val COUNT = 10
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
    private val lock = Any()
    @Volatile private var musicWanted = false
    @Volatile private var released = false

    init {
        Thread({ generate() }, "audio-gen").start()
    }

    private fun generate() {
        val sounds = arrayOf(
            Synth.eat(), Synth.big(), Synth.power(), Synth.bite(), Synth.bitten(),
            Synth.death(), Synth.boost(), Synth.ready(), Synth.pad(), Synth.click()
        )
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            val f = File(ctx.cacheDir, "sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds

        musicLoop(Synth.music())
    }

    /** Streams the generated loop forever on this background thread; pauses when not wanted. */
    private fun musicLoop(m: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            Synth.SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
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
        track.setVolume(0.45f)
        var pos = 0
        try {
            while (true) {
                if (released) break
                val play = musicWanted && enabled
                if (!play) {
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
        if (s != 0) pool.play(s, vol, vol, 1, 0, rate)
    }

    fun setMusicActive(active: Boolean) {
        musicWanted = active
    }

    fun release() {
        synchronized(lock) { released = true }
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
    private val rng = java.util.Random(1234)

    private fun buf(sec: Float) = FloatArray((sec * SR).toInt())

    private fun toPcm(b: FloatArray, gain: Float): ShortArray {
        var peak = 0.0001f
        for (v in b) peak = max(peak, abs(v))
        val k = gain / peak * 32767f
        return ShortArray(b.size) { (b[it] * k).toInt().coerceIn(-32767, 32767).toShort() }
    }

    private fun tone(
        b: FloatArray, start: Float, dur: Float, f0: Float, f1: Float, wave: Int, vol: Float,
        decay: Float, lp: Float = 1f, attack: Float = 0.004f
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
            val f = f0 + (f1 - f0) * u
            ph += f / SR
            ph -= floor(ph)
            val p = ph.toFloat()
            var v = when (wave) {
                SINE -> sin(2.0 * PI * p).toFloat()
                SQUARE -> if (p < 0.5f) 0.7f else -0.7f
                SAW -> 2f * p - 1f
                else -> 4f * abs(p - 0.5f) - 1f
            }
            if (lp < 1f) {
                y += (v - y) * lp
                v = y
            }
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
            val lp = lp0 + (lp1 - lp0) * u
            y += (raw - y) * lp
            var v = y
            if (highpass) {
                v = raw - prev
                prev = raw
            }
            var env = exp(-t * decay)
            if (t < attack) env *= t / attack
            val rem = (n - i).toFloat() / SR
            if (rem < 0.01f) env *= rem / 0.01f
            b[idx] += v * env * vol
        }
    }

    fun eat(): ShortArray {
        val b = buf(0.08f); tone(b, 0f, 0.08f, 900f, 1500f, SINE, 1f, 35f); return toPcm(b, 0.7f)
    }

    fun big(): ShortArray {
        val b = buf(0.32f)
        tone(b, 0f, 0.12f, 880f, 880f, TRI, 0.8f, 18f)
        tone(b, 0.08f, 0.24f, 1320f, 1320f, TRI, 0.8f, 12f)
        return toPcm(b, 0.7f)
    }

    fun power(): ShortArray {
        val b = buf(0.3f)
        tone(b, 0f, 0.12f, 660f, 660f, SQUARE, 0.4f, 18f)
        tone(b, 0.06f, 0.12f, 990f, 990f, SQUARE, 0.4f, 18f)
        tone(b, 0.12f, 0.18f, 1320f, 1320f, SQUARE, 0.4f, 14f)
        return toPcm(b, 0.7f)
    }

    fun bite(): ShortArray {
        val b = buf(0.2f)
        noise(b, 0f, 0.16f, 1f, 30f, 0.6f, 0.2f)
        tone(b, 0f, 0.18f, 180f, 60f, SINE, 1f, 22f)
        return toPcm(b, 0.9f)
    }

    fun bitten(): ShortArray {
        val b = buf(0.4f)
        tone(b, 0f, 0.38f, 500f, 110f, SAW, 0.7f, 6f, lp = 0.3f)
        noise(b, 0f, 0.12f, 0.6f, 30f, 0.5f, 0.2f)
        return toPcm(b, 0.85f)
    }

    fun death(): ShortArray {
        val b = buf(1.0f)
        noise(b, 0f, 0.95f, 0.8f, 4f, 0.5f, 0.03f)
        tone(b, 0f, 0.9f, 300f, 40f, SAW, 0.6f, 3.5f, lp = 0.25f)
        return toPcm(b, 0.9f)
    }

    fun boost(): ShortArray {
        val b = buf(0.5f)
        noise(b, 0f, 0.5f, 0.9f, 3f, 0.03f, 0.35f, attack = 0.05f)
        tone(b, 0f, 0.45f, 200f, 600f, SINE, 0.3f, 4f, attack = 0.03f)
        return toPcm(b, 0.7f)
    }

    fun ready(): ShortArray {
        val b = buf(0.2f)
        tone(b, 0f, 0.18f, 1320f, 1320f, SINE, 0.6f, 16f)
        tone(b, 0f, 0.18f, 1980f, 1980f, SINE, 0.3f, 16f)
        return toPcm(b, 0.6f)
    }

    fun pad(): ShortArray {
        val b = buf(0.32f)
        noise(b, 0f, 0.32f, 0.8f, 7f, 0.05f, 0.5f, attack = 0.03f)
        return toPcm(b, 0.6f)
    }

    fun click(): ShortArray {
        val b = buf(0.04f); tone(b, 0f, 0.04f, 1000f, 1000f, SINE, 0.6f, 60f); return toPcm(b, 0.5f)
    }

    private fun midi(m: Int): Float = 440f * 2f.pow((m - 69) / 12f)

    /** A 16-bar synthwave-ish loop in A minor: Am - F - C - G. */
    fun music(): ShortArray {
        val bpm = 112f
        val beat = 60f / bpm
        val beats = 64
        val b = buf(beat * beats)
        val roots = intArrayOf(45, 41, 48, 43)                 // A2 F2 C3 G2
        val chords = arrayOf(
            intArrayOf(69, 72, 76), intArrayOf(65, 69, 72),
            intArrayOf(67, 72, 76), intArrayOf(67, 71, 74)
        )
        val arpPattern = intArrayOf(0, 1, 2, 1, 0, 2, 1, 2)
        for (beatI in 0 until beats) {
            val t = beatI * beat
            val ci = (beatI / 8) % 4
            val section = beatI / 32 // second half adds an octave-up arp
            // kick
            tone(b, t, 0.2f, 120f, 40f, SINE, 0.9f, 16f)
            // snare on 2 and 4
            if (beatI % 2 == 1) {
                noise(b, t, 0.16f, 0.35f, 20f, 0.5f, 0.5f)
                tone(b, t, 0.1f, 200f, 180f, TRI, 0.2f, 30f)
            }
            for (e in 0 until 2) {
                val te = t + e * beat / 2f
                // hat on off-beats
                if (e == 1) noise(b, te, 0.04f, 0.18f, 60f, 1f, 1f, highpass = true)
                // bass eighths
                val bassNote = roots[ci] + (if ((beatI * 2 + e) % 4 == 2) 12 else 0)
                tone(b, te, beat / 2f * 0.85f, midi(bassNote), midi(bassNote), SAW, 0.32f, 5f, lp = 0.12f)
            }
            for (s in 0 until 4) {
                val ts = t + s * beat / 4f
                val step = (beatI * 4 + s) % arpPattern.size
                val note = chords[ci][arpPattern[step]] + (if (section == 1 && s % 2 == 1) 12 else 0)
                tone(b, ts, beat / 4f * 0.9f, midi(note), midi(note), SQUARE, 0.09f, 12f, lp = 0.35f)
            }
            // soft pad, one per chord
            if (beatI % 8 == 0) {
                for (n in chords[ci]) tone(b, t, beat * 8f, midi(n - 12), midi(n - 12), TRI, 0.06f, 0.25f, attack = 0.4f)
            }
        }
        return toPcm(b, 0.8f)
    }
}
