package com.totallyfreegames.glowmirrors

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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Sound ids. NOTE0 + colour is that crystal colour's note. */
object Sfx {
    const val NOTE0 = 0
    const val TINK = 6
    const val BONK = 7
    const val WHOOSH = 8
    const val SPARKLE = 9
    const val CLICK = 10
    const val HINT = 11
    const val PUZZLED = 12
    const val COUNT = 13
}

/** All sound is synthesised at start-up: no audio files are shipped. Music streams on its own thread. */
class Audio(private val ctx: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    ).build()
    @Volatile private var ids = IntArray(Sfx.COUNT)
    @Volatile var enabled = true
    @Volatile private var musicWanted = false
    @Volatile private var released = false

    init {
        Thread({ generate() }, "mirrors-audio").start()
    }

    private fun generate() {
        val sounds = ArrayList<ShortArray>()
        for (m in Synth.COLOUR_NOTES) sounds.add(Synth.note(m))
        sounds.add(Synth.tink()); sounds.add(Synth.bonk()); sounds.add(Synth.whoosh())
        sounds.add(Synth.sparkle()); sounds.add(Synth.click()); sounds.add(Synth.hint()); sounds.add(Synth.puzzled())
        val newIds = IntArray(Sfx.COUNT)
        for (i in sounds.indices) {
            if (released) return
            val f = File(ctx.cacheDir, "mirrors_sfx$i.wav")
            writeWav(f, sounds[i])
            newIds[i] = pool.load(f.path, 1)
        }
        ids = newIds
        if (!released) musicLoop(Synth.music())
    }

    /** Streams the music loop forever on this thread; pauses when not wanted. */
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
        track.setVolume(0.35f)
        var pos = 0
        try {
            while (!released) {
                if (!(musicWanted && enabled)) {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.pause()
                    Thread.sleep(60)
                    continue
                }
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
                val n = min(2048, m.size - pos)
                track.write(m, pos, n)
                pos += n
                if (pos >= m.size) pos = 0
            }
        } catch (_: Exception) {
        } finally {
            track.release()
        }
    }

    fun play(id: Int, vol: Float = 1f) {
        if (!enabled || released) return
        val s = ids[id]
        if (s != 0) pool.play(s, vol, vol, 1, 0, 1f)
    }

    fun setMusic(on: Boolean) { musicWanted = on }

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
    /** One note per crystal colour (white, red, green, blue, yellow, purple), from C major pentatonic. */
    val COLOUR_NOTES = intArrayOf(84, 72, 74, 76, 79, 81)
    private val rng = java.util.Random(7)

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

    /** A glassy bell for a crystal waking up. */
    fun note(m: Int): ShortArray {
        val b = buf(1.1f)
        val f = midi(m)
        sine(b, 0f, 1.1f, f, f, 1f, 3.5f)
        sine(b, 0f, 0.7f, f * 2f, f * 2f, 0.3f, 6f)
        sine(b, 0f, 0.4f, f * 4.01f, f * 4.01f, 0.12f, 10f)
        return toPcm(b, 0.6f)
    }

    fun tink(): ShortArray {
        val b = buf(0.18f)
        sine(b, 0f, 0.18f, 2400f, 2300f, 1f, 30f, 0.001f)
        sine(b, 0f, 0.12f, 3600f, 3500f, 0.4f, 40f, 0.001f)
        return toPcm(b, 0.3f)
    }

    fun bonk(): ShortArray {
        val b = buf(0.14f)
        sine(b, 0f, 0.14f, 180f, 110f, 1f, 25f)
        return toPcm(b, 0.45f)
    }

    fun puzzled(): ShortArray {
        val b = buf(0.45f)
        // a wobbly "hmm?" going up
        val n = b.size
        var ph = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / SR
            val f = 330f + 120f * (t / 0.45f) + 25f * sin(t * 40f)
            ph += f / SR
            val env = min(1f, t / 0.03f) * min(1f, (0.45f - t) / 0.1f)
            b[i] = sin(2.0 * PI * ph).toFloat() * env
        }
        return toPcm(b, 0.3f)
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

    /**
     * A calm 16-second loop: soft pad chords (C, Am, F, G) that swell in and out, with a few
     * quiet bell notes on top. Each chord fades to silence before the next, so it loops cleanly.
     */
    fun music(): ShortArray {
        val len = 16f
        val b = buf(len)
        val chords = arrayOf(intArrayOf(48, 55, 64, 67), intArrayOf(45, 52, 60, 64), intArrayOf(41, 53, 60, 65), intArrayOf(43, 55, 62, 67))
        for ((ci, ch) in chords.withIndex()) {
            val s0 = (ci * 4f * SR).toInt()
            val n = (4f * SR).toInt()
            for (m in ch) {
                val f = midi(m)
                var ph = 0.0; var ph2 = 0.0
                for (i in 0 until n) {
                    val t = i.toFloat() / SR
                    val env = min(1f, t / 1.2f) * min(1f, (4f - t) / 1.4f)
                    ph += f / SR; ph2 += f * 1.003f / SR
                    b[s0 + i] += (sin(2.0 * PI * ph).toFloat() + 0.6f * sin(2.0 * PI * ph2).toFloat()) * env * env * 0.22f
                }
            }
        }
        // gentle bells, two bars of a simple pattern
        val bells = intArrayOf(76, 79, 84, 79, 72, 76, 81, 76, 77, 81, 84, 81, 74, 79, 83, 79)
        for ((k, m) in bells.withIndex()) {
            if (k * 1f + 0.5f + 1.2f > len) continue // keep the loop point silent
            sine(b, k * 1f + 0.5f, 1.2f, midi(m), midi(m), 0.12f, 3f, 0.01f)
        }
        return toPcm(b, 0.5f)
    }
}
