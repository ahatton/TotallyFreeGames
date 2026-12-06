package com.totallyfreegames.neonnoodle

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class FoodPool(val max: Int) {
    val x = FloatArray(max)
    val y = FloatArray(max)
    val value = FloatArray(max)
    val r = FloatArray(max)
    val color = IntArray(max)
    val type = IntArray(max)
    val alive = BooleanArray(max)
    val phase = FloatArray(max)
    val age = FloatArray(max)
    private val free = IntArray(max)
    private var freeTop = 0
    var aliveCount = 0
        private set

    init {
        clear()
    }

    fun clear() {
        for (i in 0 until max) {
            free[i] = max - 1 - i
            alive[i] = false
        }
        freeTop = max
        aliveCount = 0
    }

    fun spawn(fx: Float, fy: Float, t: Int, v: Float, c: Int): Int {
        if (freeTop == 0) return -1
        val i = free[--freeTop]
        x[i] = fx
        y[i] = fy
        type[i] = t
        value[i] = v
        color[i] = c
        phase[i] = rnd(0f, TWO_PI)
        age[i] = 0f
        r[i] = when (t) {
            SMALL -> 5f
            BIG -> 10f
            BOOST -> 9f
            else -> 4f + sqrt(v) * 2.2f
        }
        alive[i] = true
        aliveCount++
        return i
    }

    fun kill(i: Int) {
        if (!alive[i]) return
        alive[i] = false
        free[freeTop++] = i
        aliveCount--
    }

    companion object {
        const val SMALL = 0
        const val BIG = 1
        const val PELLET = 2
        const val BOOST = 3
    }
}

class Particles(val max: Int) {
    val x = FloatArray(max)
    val y = FloatArray(max)
    val vx = FloatArray(max)
    val vy = FloatArray(max)
    val life = FloatArray(max)
    val maxLife = FloatArray(max)
    val size = FloatArray(max)
    val color = IntArray(max)
    var n = 0
        private set

    fun clear() {
        n = 0
    }

    fun burst(px: Float, py: Float, c: Int, count: Int, speed: Float, sz: Float, lifeSec: Float) {
        for (j in 0 until count) {
            if (n >= max) return
            val a = rnd(0f, TWO_PI)
            val s = speed * rnd(0.3f, 1f)
            x[n] = px
            y[n] = py
            vx[n] = cos(a) * s
            vy[n] = sin(a) * s
            val l = lifeSec * rnd(0.6f, 1f)
            life[n] = l
            maxLife[n] = l
            size[n] = sz * rnd(0.6f, 1.2f)
            color[n] = c
            n++
        }
    }

    fun update(dt: Float) {
        val drag = 1f - clampf(2.5f * dt, 0f, 1f)
        var i = 0
        while (i < n) {
            life[i] -= dt
            if (life[i] <= 0f) {
                val last = n - 1
                x[i] = x[last]; y[i] = y[last]; vx[i] = vx[last]; vy[i] = vy[last]
                life[i] = life[last]; maxLife[i] = maxLife[last]; size[i] = size[last]; color[i] = color[last]
                n--
                continue
            }
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            vx[i] *= drag
            vy[i] *= drag
            i++
        }
    }
}
