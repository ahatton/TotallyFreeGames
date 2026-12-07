package com.totallyfreegames.neonracers

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Events the race reports so the game can play sounds. */
interface RaceEvents {
    fun onBeep(go: Boolean)
    fun onStar(streak: Int)
    fun onCone()
    fun onPad()
    fun onRamp()
    fun onLand()
    fun onTurbo()
    fun onTurboReady()
    fun onBumpy()
    fun onFinish()
}

class Particle {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f; var life = 0f; var max = 1f; var color = 0; var size = 1f
    var spin = 0f
}

/** One race in progress: the car's position, speed and the things it hits. Screen-free. */
class Race(
    val track: Track,
    val vehicle: Int,
    /** Effective speed / turbo / grip stats (base + upgrades). */
    speedStat: Int, turboStat: Int, gripStat: Int,
    val helper: Boolean,
    private val ev: RaceEvents,
) {
    enum class Phase { COUNTDOWN, RACING, FINISHED }

    var phase = Phase.COUNTDOWN; private set
    var countdown = Cfg.COUNTDOWN; private set
    /** Camera z. The car is PLAYER_Z ahead of it. */
    var position = Cfg.START_SEG * Cfg.SEG - Cfg.PLAYER_Z; private set
    var speed = 0f; private set
    var x = 0f; private set
    private var latV = 0f
    /** Height above the road (ramp hops). */
    var carH = 0f; private set
    private var carVy = 0f
    var time = 0f; private set
    var finishedFor = 0f; private set
    var stars = 0; private set
    var meter = 0; private set
    var turboT = 0f; private set
    var padT = 0f; private set
    var bumpT = 0f; private set
    var landT = 0f; private set
    var steer = 0
    /** Sideways scroll of the sky, in screen widths. */
    var skyX = 0f; private set
    private var lastSeg = Cfg.START_SEG
    private var streak = 0
    private var streakT = 0f
    private var bumpyT = 0f
    private var beeped = 3

    val top = Track.topSpeed(speedStat)
    private val turboTime = Cfg.TURBO_BASE + Cfg.TURBO_PER * turboStat
    private val push = Cfg.CENTRIFUGAL * (1f - Cfg.GRIP_PER * gripStat) * (if (helper) Cfg.HELPER_PUSH else 1f)

    val playerZ: Float get() = position + Cfg.PLAYER_Z
    val seg: Int get() = (playerZ / Cfg.SEG).toInt().coerceIn(0, track.n - 1)
    /** 0..1 along the race. */
    val progress: Float get() = ((playerZ - Cfg.START_SEG * Cfg.SEG) / track.length).coerceIn(0f, 1f)
    val speedPct: Float get() = (speed / top).coerceIn(0f, 2f)
    val offroad: Boolean get() = abs(x) > 1.05f && carH <= 0f
    val turboReady: Boolean get() = meter >= Cfg.STARS_PER_TURBO
    val boosting: Boolean get() = turboT > 0f || padT > 0f
    val turboFrac: Float get() = turboT / turboTime

    /** Road height under the car. */
    fun roadY(): Float {
        val z = playerZ
        val i = (z / Cfg.SEG).toInt().coerceIn(0, track.n - 1)
        val f = (z / Cfg.SEG) - floor(z / Cfg.SEG)
        return lerp(track.y[i], track.y[i + 1], f)
    }

    fun pressTurbo(): Boolean {
        if (phase != Phase.RACING || !turboReady) return false
        meter = 0
        turboT = turboTime
        ev.onTurbo()
        return true
    }

    fun update(dt: Float) {
        when (phase) {
            Phase.COUNTDOWN -> {
                countdown -= dt
                val n = kotlin.math.ceil(countdown).toInt()
                if (n < beeped && n > 0) { beeped = n; ev.onBeep(false) }
                if (countdown <= 0f) { phase = Phase.RACING; ev.onBeep(true) }
                return
            }
            Phase.RACING -> time += dt
            Phase.FINISHED -> finishedFor += dt
        }

        // --- speed
        var limit = top
        if (offroad) limit *= Cfg.OFFROAD_TOP
        var boost = 1f
        if (turboT > 0f) boost = max(boost, Cfg.TURBO_BOOST)
        if (padT > 0f) boost = max(boost, Cfg.PAD_BOOST)
        limit *= boost
        if (phase == Phase.FINISHED) limit = top * 0.15f
        val accel = top / Cfg.ACCEL_TIME * (if (boost > 1f) 3f else 1f)
        speed = if (speed < limit) min(limit, speed + accel * dt)
        else max(limit, speed - top * (if (phase == Phase.FINISHED) 0.5f else 0.9f) * dt)
        turboT = max(0f, turboT - dt)
        padT = max(0f, padT - dt)
        bumpT = max(0f, bumpT - dt)
        landT = max(0f, landT - dt)
        streakT -= dt
        if (streakT < 0f) streak = 0

        val prevZ = playerZ
        position += speed * dt
        val segNow = seg
        val sp = (speed / top).coerceIn(0f, 1.4f)
        val c = track.curve[segNow]
        skyX += c * sp * dt * 0.012f

        // --- steering, bend push and the helper
        val st = if (phase == Phase.FINISHED) 0 else steer
        val target = st * Cfg.STEER * (0.45f + 0.55f * min(1f, sp))
        latV += (target - latV) * min(1f, dt * 9f)
        x += latV * dt
        x -= dt * sp * sp * c * push
        if ((helper && st == 0) || phase == Phase.FINISHED) {
            val k = Cfg.HELPER_PULL + Cfg.HELPER_EDGE_PULL * max(0f, abs(x) - 0.55f)
            x -= x * min(1f, k * dt)
        }
        x = x.coerceIn(-Cfg.X_LIMIT, Cfg.X_LIMIT)

        // --- hop
        if (carH > 0f || carVy > 0f) {
            carVy -= Cfg.HOP_G * dt
            carH += carVy * dt
            if (carH <= 0f) { carH = 0f; carVy = 0f; landT = 0.25f; ev.onLand() }
        }

        if (offroad && sp > 0.2f) {
            bumpyT -= dt
            if (bumpyT <= 0f) { bumpyT = 0.22f; ev.onBumpy() }
        }

        // --- things in the segments we just drove through
        if (phase == Phase.RACING) {
            for (s in lastSeg + 1..segNow) collide(s)
            lastSeg = max(lastSeg, segNow)
        }
        updateThings(dt)

        if (phase == Phase.RACING && prevZ < track.finishSeg * Cfg.SEG && playerZ >= track.finishSeg * Cfg.SEG) {
            // exact finish time, interpolated within the step
            val over = (playerZ - track.finishSeg * Cfg.SEG) / max(1f, speed)
            time -= over
            phase = Phase.FINISHED
            ev.onFinish()
        }
    }

    private fun collide(s: Int) {
        val list = track.things[s] ?: return
        for (t in list) {
            if (t.gone || t.hitT >= 0f) continue
            if (helper && t.easySkip) continue
            if (abs(t.x - x) > t.half + Cfg.CAR_HALF) continue
            when (t.kind) {
                Thing.STAR -> {
                    val reach = if (t.air) carH > 120f else carH < 260f
                    if (!reach) continue
                    t.gone = true
                    stars++
                    streak++; streakT = 1.2f
                    val wasReady = turboReady
                    meter = min(Cfg.STARS_PER_TURBO, meter + 1)
                    ev.onStar(streak)
                    if (!wasReady && turboReady) ev.onTurboReady()
                }
                Thing.CONE -> {
                    if (carH > 200f) continue
                    t.hitT = 0f
                    t.flyDir = if (t.x >= x) 1f else -1f
                    if (turboT <= 0f) speed *= Cfg.CONE_SLOW
                    bumpT = 0.45f
                    ev.onCone()
                }
                Thing.PAD -> {
                    if (carH > 0f) continue
                    padT = Cfg.PAD_TIME
                    ev.onPad()
                }
                Thing.RAMP -> {
                    if (carH > 0f) continue
                    carVy = Cfg.HOP_V * (0.7f + 0.3f * min(1f, speed / top))
                    carH = 1f
                    ev.onRamp()
                }
            }
        }
    }

    private fun updateThings(dt: Float) {
        val s0 = max(0, seg - 4)
        val s1 = min(track.n - 1, seg + 10)
        for (s in s0..s1) {
            val list = track.things[s] ?: continue
            for (t in list) if (t.hitT >= 0f) {
                t.hitT += dt
                if (t.hitT > 1.2f) t.gone = true
            }
        }
    }

    /** Whether a thing is shown (helper mode hides every other cone). */
    fun shows(t: Thing) = !t.gone && !(helper && t.easySkip)
}
