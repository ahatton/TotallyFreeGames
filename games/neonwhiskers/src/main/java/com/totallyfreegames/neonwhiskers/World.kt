package com.totallyfreegames.neonwhiskers

import java.util.Random
import kotlin.math.max

/**
 * Something in the world. x is the world x of its centre; y is the height of its centre (fish, pickups)
 * or 0 for things on the ground. w/h are the art size in px.
 */
class Thing(var kind: Int) {
    var x = 0f
    var y = 0f
    var w = 0f
    var h = 0f
    var t = 0f
    /** Dogs: seconds left awake. Fish: being pulled by the magnet. */
    var awake = 0f
    var hit = false

    companion object {
        const val PUDDLE = 0
        const val DOG = 1
        const val PLANT = 2
        const val TALL_PLANT = 3
        const val BED = 4

        const val FISH = 10
        const val GOLD_FISH = 11
        const val HEART = 12
        const val MAGNET = 13
        const val SHIELD = 14
        const val SUPER = 15
    }
}

class Particle {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var life = 0f; var max = 1f; var color = 0; var size = 0f
    /** 0 = sparkle dot, 1 = star, 2 = heart. */
    var shape = 0
}

class Particles(n: Int) {
    val items = Array(n) { Particle() }
    private val rng = Random()

    fun burst(x: Float, y: Float, count: Int, color: Int, speed: Float, size: Float, shape: Int = 0) {
        var made = 0
        for (p in items) {
            if (p.life > 0f) continue
            val a = rng.nextFloat() * 6.2832f
            val v = speed * (0.4f + rng.nextFloat() * 0.6f)
            p.x = x; p.y = y; p.vx = kotlin.math.cos(a) * v; p.vy = kotlin.math.sin(a) * v
            p.max = 0.5f + rng.nextFloat() * 0.4f; p.life = p.max
            p.color = color; p.size = size * (0.6f + rng.nextFloat() * 0.6f); p.shape = shape
            if (++made >= count) return
        }
    }

    /** Positions here are screen space; [scroll] px/s moves them left with the world. */
    fun update(dt: Float, scroll: Float) {
        for (p in items) {
            if (p.life <= 0f) continue
            p.life -= dt
            p.x += (p.vx - scroll) * dt
            p.y += p.vy * dt
            p.vy += 300f * dt
        }
    }

    fun clear() { for (p in items) p.life = 0f }
}

/**
 * The obstacles, fish and pickups of one run, and the spawner that keeps them coming.
 * Every obstacle is checked against a full jump at the current speed, so nothing unjumpable appears.
 */
class World {
    val obstacles = ArrayList<Thing>()
    val treats = ArrayList<Thing>()
    var bed: Thing? = null
    private val rng = Random()

    private var nextX = 0f
    private var powerTimer = 0f
    private var heartTimer = 0f

    // Screen metrics, set by the game.
    var H = 1f
    var W = 1f
    var catSize = 1f

    fun reset(startX: Float, diff: Difficulty) {
        obstacles.clear(); treats.clear(); bed = null
        nextX = startX + W * 1.1f
        powerTimer = rand(Cfg.POWER_EVERY_MIN, Cfg.POWER_EVERY_MAX)
        heartTimer = diff.heartEvery
        // a friendly line of fish to start
        for (i in 0 until 5) addTreat(Thing.FISH, startX + W * (0.55f + i * 0.08f), catSize * 0.35f)
    }

    fun tick(dt: Float) {
        powerTimer -= dt
        if (heartTimer > 0f) heartTimer -= dt
    }

    private fun rand(a: Float, b: Float) = a + rng.nextFloat() * (b - a)

    fun addTreat(kind: Int, x: Float, y: Float): Thing {
        val th = Thing(kind)
        th.x = x; th.y = y
        th.w = catSize * (if (kind == Thing.FISH || kind == Thing.GOLD_FISH) 0.32f else 0.42f)
        th.h = th.w
        th.t = rng.nextFloat() * 6f
        treats.add(th)
        return th
    }

    /** Art size of an obstacle kind, in px. */
    private fun sizeOf(kind: Int, out: FloatArray) {
        when (kind) {
            Thing.PUDDLE -> { out[0] = 0.16f * H; out[1] = 0.035f * H }
            Thing.DOG -> { out[0] = 0.2f * H; out[1] = 0.11f * H }
            Thing.PLANT -> { out[0] = 0.075f * H; out[1] = 0.12f * H }
            Thing.TALL_PLANT -> { out[0] = 0.085f * H; out[1] = 0.2f * H }
        }
    }

    private val sz = FloatArray(2)

    /**
     * How long a full (held) jump keeps the cat's feet above [h] px, in seconds.
     * Simulated with the same physics as the game.
     */
    fun timeAbove(h: Float): Float {
        val g = Cfg.G * H
        var v = Cfg.JUMP_V * H
        var y = 0f
        var t = 0f
        var above = 0f
        val dt = 1f / 240f
        while (t < 3f) {
            val gg = if (t < Cfg.HOLD_MAX && v > 0f) g * Cfg.HOLD_G else g
            v -= gg * dt
            y += v * dt
            t += dt
            if (y < 0f) break
            if (y >= h) above += dt
        }
        return above
    }

    /** Total airtime of a full jump, seconds. */
    val fullAir: Float get() = timeAbove(0.0001f)

    private fun clearable(w: Float, h: Float, speed: Float, diff: Difficulty, catHitW: Float): Boolean {
        val need = w * diff.hitScale + catHitW
        return speed * timeAbove(h * diff.hitScale) > need * 1.15f
    }

    /**
     * Spawn ahead of [viewRight] (world x). [distM] is the run distance in metres, [speed] px/s.
     * In Kitten, obstacles stop before [goalX] and the bed is placed there.
     */
    fun spawn(viewRight: Float, distM: Float, speed: Float, diff: Difficulty, catHitW: Float, hearts: Int,
              goalX: Float) {
        while (nextX < viewRight + W * 0.5f) {
            val air = fullAir
            if (!diff.canLose && nextX > goalX - W * 1.2f) {
                // run-up to the nap bed: fish only, then the bed
                if (bed == null) {
                    var x = nextX
                    while (x < goalX - W * 0.5f) {
                        addTreat(Thing.FISH, x, catSize * 0.35f); x += W * 0.09f
                    }
                    val b = Thing(Thing.BED)
                    b.x = goalX; b.w = catSize * 1.25f; b.h = 0.05f * H
                    bed = b
                }
                nextX = Float.MAX_VALUE / 4f
                return
            }
            var kind = pickKind(distM, diff)
            sizeOf(kind, sz)
            if (!clearable(sz[0], sz[1], speed, diff, catHitW)) {
                kind = if (kind == Thing.TALL_PLANT) Thing.PLANT else Thing.PUDDLE
                sizeOf(kind, sz)
            }
            val ob = Thing(kind)
            ob.w = sz[0]; ob.h = sz[1]
            ob.x = nextX + ob.w / 2f
            ob.t = rng.nextFloat() * 10f
            obstacles.add(ob)
            var groupRight = ob.x + ob.w / 2f

            // a double: a second small plant close behind, if one jump can still clear both
            if (kind == Thing.PLANT && distM >= diff.doublesFromM && rng.nextFloat() < diff.doubleChance) {
                val gap = 0.05f * H
                val total = ob.w * 2f + gap
                if (clearable(total, ob.h, speed, diff, catHitW)) {
                    val ob2 = Thing(Thing.PLANT)
                    ob2.w = ob.w; ob2.h = ob.h; ob2.x = ob.x + ob.w + gap; ob2.t = ob.t + 1f
                    obstacles.add(ob2)
                    groupRight = ob2.x + ob2.w / 2f
                }
            }

            val groupCentre = (nextX + groupRight) / 2f
            val gapPx = speed * (air + diff.gapMargin + rng.nextFloat() * diff.gapRandom)

            if (rng.nextFloat() < 0.6f) {
                // arc of fish showing the jump; the middle one may be a pickup
                val arcW = speed * air * 0.85f
                val peak = catSize * 0.35f + 0.9f * Cfg.HOP_H * H * (if (kind == Thing.TALL_PLANT) 1.4f else 1f)
                for (i in 0 until 5) {
                    val f = i / 4f
                    val x = groupCentre + (f - 0.5f) * arcW
                    val y = catSize * 0.35f + (peak - catSize * 0.35f) * 4f * f * (1f - f)
                    var k = Thing.FISH
                    if (i == 2) {
                        k = when {
                            powerTimer <= 0f -> {
                                powerTimer = rand(Cfg.POWER_EVERY_MIN, Cfg.POWER_EVERY_MAX)
                                Thing.MAGNET + rng.nextInt(3)
                            }
                            diff.heartEvery > 0f && heartTimer <= 0f && hearts < diff.hearts -> {
                                heartTimer = diff.heartEvery; Thing.HEART
                            }
                            rng.nextFloat() < 0.12f -> Thing.GOLD_FISH
                            else -> Thing.FISH
                        }
                    }
                    addTreat(k, x, y)
                }
            } else {
                // a line of fish on the ground in the gap
                val n = 3 + rng.nextInt(3)
                val start = groupRight + gapPx * 0.3f
                val step = max(W * 0.06f, (gapPx * 0.4f) / n)
                for (i in 0 until n) {
                    val gold = i == n / 2 && rng.nextFloat() < 0.08f
                    addTreat(if (gold) Thing.GOLD_FISH else Thing.FISH, start + i * step, catSize * 0.35f)
                }
            }
            nextX = groupRight + gapPx
        }
    }

    private fun pickKind(distM: Float, diff: Difficulty): Int {
        val r = rng.nextFloat()
        if (distM >= diff.tallFromM && r < diff.tallChance) return Thing.TALL_PLANT
        val dogs = distM >= diff.dogFromM
        val r2 = rng.nextFloat()
        return when {
            dogs && r2 < 0.33f -> Thing.DOG
            r2 < 0.66f -> Thing.PLANT
            else -> Thing.PUDDLE
        }
    }

    /** Drop things that have scrolled off the left. */
    fun cull(viewLeft: Float) {
        obstacles.removeAll { it.x + it.w < viewLeft }
        treats.removeAll { it.x + it.w < viewLeft || it.hit }
    }
}
