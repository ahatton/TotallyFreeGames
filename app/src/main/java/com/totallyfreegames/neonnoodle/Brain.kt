package com.totallyfreegames.neonnoodle

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class Personality { GRAZER, COWARD, HUNTER, OPPORTUNIST }

/**
 * Deliberately not-very-clever NPC brain: re-decides every 0.3-0.6s, limited sight,
 * imperfect aim, and sometimes fails to notice danger.
 */
class Brain(val pers: Personality) {
    private var timer = rnd(0f, 0.5f)
    private var wander = rnd(0f, TWO_PI)

    fun update(s: Snake, g: Game, dt: Float) {
        timer -= dt
        if (timer > 0f) return
        timer = rnd(g.diff.thinkMin, g.diff.thinkMax)
        think(s, g)
    }

    private fun think(s: Snake, g: Game) {
        val sight = 450f + s.radius * 8f

        // 1. Danger: segments of snakes at least as big as me.
        val threatR = if (pers == Personality.COWARD) 380f + s.radius * 3f else 110f + s.radius * 3f
        var tD = Float.MAX_VALUE
        var tx = 0f
        var ty = 0f
        g.segGrid.query(s.x, s.y, threatR) { id ->
            val b = g.snakes[id ushr 16]
            if (b !== s && b.alive && b.mass >= s.mass - 0.5f) {
                val k = id and 0xFFFF
                if (k < b.segCount) {
                    val d2 = dist2(s.x, s.y, b.segX[k], b.segY[k])
                    if (d2 < tD) {
                        tD = d2; tx = b.segX[k]; ty = b.segY[k]
                    }
                }
            }
        }
        val notices = pers == Personality.COWARD || rnd() > g.diff.missChance
        if (tD < Float.MAX_VALUE && notices) {
            s.targetAngle = atan2(s.y - ty, s.x - tx) + rnd(-0.4f, 0.4f)
            if (pers == Personality.COWARD && tD < 250f * 250f) s.tryBoost()
            return
        }

        // 2. Hunters chase smaller snakes.
        if (pers == Personality.HUNTER) {
            var pD = Float.MAX_VALUE
            var ptx = 0f
            var pty = 0f
            g.segGrid.query(s.x, s.y, sight * g.diff.hunterSight) { id ->
                val b = g.snakes[id ushr 16]
                if (b !== s && b.alive && b.grace <= 0f && b.mass < s.mass * 0.9f) {
                    val k = id and 0xFFFF
                    if (k < b.segCount) {
                        val d2 = dist2(s.x, s.y, b.segX[k], b.segY[k])
                        if (d2 < pD) {
                            pD = d2; ptx = b.segX[k]; pty = b.segY[k]
                        }
                    }
                }
            }
            if (pD < Float.MAX_VALUE) {
                s.targetAngle = atan2(pty - s.y, ptx - s.x) + rnd(-g.diff.hunterAim, g.diff.hunterAim)
                if (pD < 300f * 300f && rnd() < g.diff.hunterBoost) s.tryBoost()
                return
            }
        }

        // 3. Food.
        val pelletW = if (pers == Personality.OPPORTUNIST) 4f else 1.5f
        val ca = cos(s.angle)
        val sa = sin(s.angle)
        var best = 0f
        var fx = 0f
        var fy = 0f
        val food = g.food
        g.foodGrid.query(s.x, s.y, sight) { i ->
            if (food.alive[i]) {
                val dx = food.x[i] - s.x
                val dy = food.y[i] - s.y
                val d = sqrt(dx * dx + dy * dy) + 0.01f
                var v = food.value[i]
                if (food.type[i] == FoodPool.PELLET) v *= pelletW
                val dot = (dx * ca + dy * sa) / d
                val sc = v / (d + 60f) * (1.5f + dot)
                if (sc > best) {
                    best = sc; fx = food.x[i]; fy = food.y[i]
                }
            }
        }
        if (best > 0f) {
            s.targetAngle = atan2(fy - s.y, fx - s.x) + rnd(-0.25f, 0.25f)
            return
        }

        // 4. Wander.
        wander += rnd(-0.8f, 0.8f)
        s.targetAngle = wander
    }
}
