package com.totallyfreegames.neonnoodle

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A snake whose body follows the exact path its head travelled.
 * The head path is stored as a ring buffer of points; segments are laid out along it at fixed spacing.
 */
class Snake(
    val isPlayer: Boolean,
    val name: String,
    val rim: Int,
    val accent: Int,
    startMass: Float,
    x0: Float,
    y0: Float,
    angle0: Float
) {
    var mass = startMass
    var x = x0
    var y = y0
    var angle = angle0
    var targetAngle = angle0
    var alive = true
    var grace = Cfg.GRACE
    var biteCd = 0f
    var boostTimer = 0f
    var boostCd = 0f
    var padTimer = 0f
    var brain: Brain? = null
    /** Speed multiplier (difficulty can slow NPCs down). */
    var speedMult = 1f

    var segCount = 0
    var radius = 0f
    var spacing = 0f
    var segX = FloatArray(64)
    var segY = FloatArray(64)

    private var cap = 1024
    private var px = FloatArray(cap)
    private var py = FloatArray(cap)
    private var head = -1
    private var count = 0

    init {
        recalc()
        val back = segCount * spacing + 40f
        val steps = (back / PATH_STEP).toInt() + 2
        for (i in steps downTo 1) {
            push(x0 - cos(angle0) * i * PATH_STEP, y0 - sin(angle0) * i * PATH_STEP)
        }
        layout()
    }

    val boosting get() = boostTimer > 0f || padTimer > 0f
    val boostReady get() = boostTimer <= 0f && boostCd <= 0f

    fun recalc() {
        val old = segCount
        segCount = segsForMass(mass)
        radius = radiusForMass(mass)
        spacing = radius * 0.6f
        if (segX.size < segCount) {
            val n = max(segCount, segX.size * 2)
            segX = segX.copyOf(n)
            segY = segY.copyOf(n)
        }
        // New tail segments start on the current tail until the next layout pass,
        // so they never render or collide at stale/zero positions.
        if (old in 1 until segCount) {
            for (i in old until segCount) {
                segX[i] = segX[old - 1]
                segY[i] = segY[old - 1]
            }
        }
    }

    fun tryBoost(): Boolean {
        if (!boostReady) return false
        boostTimer = Cfg.BOOST_DURATION
        return true
    }

    fun update(dt: Float) {
        if (grace > 0f) grace -= dt
        if (biteCd > 0f) biteCd -= dt
        if (boostTimer > 0f) {
            boostTimer -= dt
            if (boostTimer <= 0f) boostCd = Cfg.BOOST_COOLDOWN
        } else if (boostCd > 0f) {
            boostCd -= dt
        }
        if (padTimer > 0f) padTimer -= dt

        val turnRate = 3.8f / (1f + (radius - 8f) / 40f) * (if (boosting) 0.85f else 1f)
        val diff = wrapAngle(targetAngle - angle)
        val mt = turnRate * dt
        angle = wrapAngle(angle + clampf(diff, -mt, mt))

        val sp = Cfg.BASE_SPEED * speedMult * (if (boosting) Cfg.BOOST_MULT else 1f)
        x += cos(angle) * sp * dt
        y += sin(angle) * sp * dt
        if (dist2(x, y, px[head], py[head]) >= PATH_STEP * PATH_STEP) push(x, y)
        layout()
    }

    private fun push(nx: Float, ny: Float) {
        if (count == cap) grow()
        head = (head + 1) % cap
        px[head] = nx
        py[head] = ny
        count++
    }

    private fun grow() {
        val ncap = cap * 2
        val nx = FloatArray(ncap)
        val ny = FloatArray(ncap)
        // copy oldest -> newest into 0..count-1
        var idx = (head - count + 1 + cap) % cap
        for (i in 0 until count) {
            nx[i] = px[idx]
            ny[i] = py[idx]
            idx = (idx + 1) % cap
        }
        px = nx
        py = ny
        cap = ncap
        head = count - 1
    }

    private fun layout() {
        segX[0] = x
        segY[0] = y
        var prevX = x
        var prevY = y
        var need = spacing
        var i = 1
        var idx = head
        var used = 0
        while (used < count && i < segCount) {
            val qx = px[idx]
            val qy = py[idx]
            var dx = qx - prevX
            var dy = qy - prevY
            var d = sqrt(dx * dx + dy * dy)
            while (d >= need && i < segCount) {
                val t = need / d
                prevX += dx * t
                prevY += dy * t
                segX[i] = prevX
                segY[i] = prevY
                i++
                dx = qx - prevX
                dy = qy - prevY
                d -= need
                need = spacing
            }
            need -= d
            prevX = qx
            prevY = qy
            idx = if (idx == 0) cap - 1 else idx - 1
            used++
        }
        while (i < segCount) {
            segX[i] = prevX
            segY[i] = prevY
            i++
        }
        val keep = used + 8
        if (count > keep) count = keep
    }

    companion object {
        const val PATH_STEP = 4f
        fun segsForMass(m: Float): Int = max(2, (1.78f * m.pow(0.75f)).roundToInt())
        fun massForSegs(n: Int): Float = (n / 1.78f).pow(4f / 3f)
        fun radiusForMass(m: Float): Float = 8f + min(24f, 1.5f * sqrt(m))
    }
}
