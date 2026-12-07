package com.totallyfreegames.neonracers

import java.util.Random
import kotlin.math.abs
import kotlin.math.sign

/** Something on the road: a cone, a star, a boost pad or a ramp. */
class Thing(val seg: Int, val x: Float, val kind: Int, val air: Boolean = false, val easySkip: Boolean = false) {
    var gone = false

    /** Half-width in road half-widths, for hits. */
    val half: Float get() = when (kind) {
        CONE -> 0.1f
        STAR -> 0.22f // generous: easy to catch
        PAD -> 0.22f
        else -> 0.3f
    }

    companion object {
        const val CONE = 0
        const val STAR = 1
        const val PAD = 2
        const val RAMP = 3
    }
}

/**
 * One race's road: a list of segments, each with a curve and a height, and the things on it.
 * Built from a fixed seed per race, so a race is the same every time it's played.
 */
class Track(val world: Int, val race: Int) {
    private val curves = ArrayList<Float>()
    private val heights = ArrayList<Float>()
    lateinit var curve: FloatArray; private set
    /** Height at the start of each segment; size = segments + 1. */
    lateinit var y: FloatArray; private set
    var finishSeg = 0; private set
    val n: Int get() = curve.size
    lateinit var things: Array<ArrayList<Thing>?>; private set
    var starCount = 0; private set

    /** Race length in world units (start line to finish line). */
    val length: Float get() = (finishSeg - Cfg.START_SEG) * Cfg.SEG

    init { build() }

    private fun add(c: Float, h: Float) { curves.add(c); heights.add(h) }
    private fun lastY() = if (heights.isEmpty()) 0f else heights[heights.size - 1]

    /** A section: curve eases in, holds, eases out; height eases from the last height by [dy]. */
    private fun section(enter: Int, hold: Int, leave: Int, curve: Float, dy: Float) {
        val y0 = lastY()
        val y1 = y0 + dy
        val total = (enter + hold + leave).toFloat()
        for (i in 0 until enter) add(easeIn(0f, curve, i / enter.toFloat()), easeInOut(y0, y1, i / total))
        for (i in 0 until hold) add(curve, easeInOut(y0, y1, (enter + i) / total))
        for (i in 0 until leave) add(easeInOut(curve, 0f, i / leave.toFloat()), easeInOut(y0, y1, (enter + hold + i) / total))
    }

    private fun build() {
        val r = Random(9173L + world * 131L + race * 17L)
        // ~45 s for race 1 up to ~75 s for race 4, at the Bubble Car's speed
        val bubbleTop = topSpeed(Vehicles.ALL[0].speed) / Cfg.SEG // segments per second
        val targetSecs = 44f + race * 10f + world * 1.5f
        val target = (targetSecs * bubbleTop * 0.95f).toInt()
        val maxCurve = when (race) { 0 -> 1; 1 -> 2; else -> 3 }
        val hillAmt = when (world) { Worlds.CITY -> 0.6f; Worlds.CANDY -> 1.2f; Worlds.BEACH -> 0.9f; else -> 1.6f }
        val curveAmt = floatArrayOf(0f, 1.5f, 2.5f, 3.5f)

        section(0, 40, 0, 0f, 0f) // start straight
        while (curves.size < target) {
            val k = r.nextInt(10)
            val lvl = 1 + r.nextInt(maxCurve)
            val dir = if (r.nextBoolean()) 1f else -1f
            val hill = if (r.nextFloat() < 0.35f * hillAmt) (r.nextFloat() * 2f - 1f) * 900f * hillAmt else 0f
            val len = 30 + r.nextInt(40)
            when {
                k < 2 -> section(10, len, 10, 0f, hill)
                k < 7 -> section(20, len, 20, dir * curveAmt[lvl], hill)
                k < 9 -> { // S-bend
                    val c = curveAmt[minOf(lvl, 2)]
                    section(15, len / 2 + 10, 15, dir * c, hill / 2f)
                    section(15, len / 2 + 10, 15, -dir * c, -hill / 2f)
                }
                else -> section(15, len, 15, dir * curveAmt[1], 0f)
            }
        }
        // ease back to the ground before the finish so the finish line is level
        section(30, 20, 30, 0f, -lastY())
        section(0, 40, 0, 0f, 0f)
        finishSeg = curves.size
        section(0, Cfg.RUNOFF, 0, 0f, 0f)

        curve = FloatArray(curves.size) { curves[it] }
        y = FloatArray(curves.size + 1) { heights[minOf(it, heights.size - 1)] }
        things = arrayOfNulls(curves.size)
        place(r)
    }

    private fun put(t: Thing) {
        val list = things[t.seg] ?: ArrayList<Thing>(2).also { things[t.seg] = it }
        list.add(t)
        if (t.kind == Thing.STAR) starCount++
    }

    /** The good line through a bend: toward its inside. */
    private fun lineX(seg: Int): Float {
        var c = 0f
        for (i in seg until minOf(seg + 20, n)) c += curve[i]
        return if (abs(c) < 6f) 0f else (sign(c) * 0.45f)
    }

    /** The first segment from [s] (looking up to 80 ahead) that starts [len] gentle segments, or -1. */
    private fun straightFrom(s: Int, len: Int, last: Int): Int {
        var i = s
        while (i < minOf(s + 80, last - len)) {
            var ok = true
            for (j in i until i + len) if (abs(curve[j]) >= 1f) { ok = false; break }
            if (ok) return i
            i++
        }
        return -1
    }

    private fun place(r: Random) {
        val first = Cfg.START_SEG + 30
        val last = finishSeg - 25
        val coneGap = when (race) { 0 -> 55; 1 -> 45; 2 -> 40; else -> 34 }
        var s = first
        var coneN = 0
        var kindN = 0
        while (s < last) {
            val k = kindN++ % 6
            when {
                // a line of stars along the good line
                k == 0 || k == 3 -> {
                    var x = lineX(s)
                    if (x == 0f) x = Cfg.LANES[r.nextInt(3)]
                    for (i in 0 until 5) if (s + i * 4 < last) put(Thing(s + i * 4, x, Thing.STAR))
                    s += 24
                }
                // a boost pad on a lane, on the next straight bit
                k == 1 && straightFrom(s, 4, last) >= 0 -> {
                    s = straightFrom(s, 4, last)
                    put(Thing(s, Cfg.LANES[r.nextInt(3)], Thing.PAD))
                    s += 12
                }
                // a ramp in the middle with stars in the air after it, on the next straight bit
                k == 4 && race >= 1 && straightFrom(s, 18, last) >= 0 -> {
                    s = straightFrom(s, 18, last)
                    put(Thing(s, 0f, Thing.RAMP))
                    for (i in 0 until 3) put(Thing(s + 5 + i * 4, 0f, Thing.STAR, air = true))
                    s += 22
                }
                // cones: one, or two leaving a lane free
                else -> {
                    val free = r.nextInt(3)
                    val two = race >= 2 && r.nextFloat() < 0.4f
                    for (l in 0 until 3) {
                        if (l == free) continue
                        if (!two && l != (free + 1) % 3) continue
                        put(Thing(s, Cfg.LANES[l] + (r.nextFloat() - 0.5f) * 0.15f, Thing.CONE, easySkip = coneN++ % 2 == 1))
                    }
                    s += 6
                }
            }
            s += coneGap / 3 + r.nextInt(coneGap / 2)
        }
    }

    companion object {
        /** Top speed in world units per second for a speed stat. */
        fun topSpeed(stat: Int) = (Cfg.TOP_BASE + Cfg.TOP_PER * stat) * Cfg.SEG

        /**
         * Silver and gold target times. "Perfect" is what the Bubble Car with no upgrades can do by
         * catching every star (turbos) and every boost pad; gold needs a bit more than that, so it
         * takes an upgrade or two. Silver is a little slower than perfect.
         */
        fun targets(track: Track, out: FloatArray) {
            val bubble = Vehicles.ALL[0]
            val top = topSpeed(bubble.speed)
            val turboSecs = Cfg.TURBO_BASE + Cfg.TURBO_PER * bubble.turbo
            val turboSave = turboSecs * (Cfg.TURBO_BOOST - 1f)
            val padSave = Cfg.PAD_TIME * (Cfg.PAD_BOOST - 1f)
            var pads = 0
            for (l in track.things) l?.forEach { if (it.kind == Thing.PAD) pads++ }
            val perfect = track.length / top + Cfg.ACCEL_TIME * 0.5f -
                (track.starCount / Cfg.STARS_PER_TURBO) * turboSave - pads * padSave
            out[0] = perfect * 1.06f // silver
            out[1] = perfect * 0.96f // gold
        }
    }
}
