package com.totallyfreegames.neonplop

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Surface kinds: how bouncy, how much grip on a hard hit, and how fast sliding along it stops. */
enum class Mat(val bounce: Float, val impactGrip: Float, val slide: Float) {
    FLOOR(0.3f, 0.35f, 5f),
    SOLID(0.5f, 0.15f, 2f),
    PORCELAIN(0.45f, 0.1f, 1f),
    DUCK(0.85f, 0.05f, 0.5f),
    CURTAIN(0.75f, 0.1f, 1f),
    SPONGE(0.1f, 0.7f, 12f),
    FAN(0.7f, 0.1f, 1f),
    TOWEL(0.35f, 0.4f, 4f),
}

/** A collision shape: a line from a to b with rounded ends of radius [r] (a circle when a == b). */
class Cap(val mat: Mat, val r: Float, val owner: Int) {
    var ax = 0f; var ay = 0f; var bx = 0f; var by = 0f
    var pax = 0f; var pay = 0f; var pbx = 0f; var pby = 0f
    private var placed = false

    /** Moves the shape, remembering where it was so collisions know how fast it moves. */
    fun set(ax: Float, ay: Float, bx: Float, by: Float) {
        if (placed) { pax = this.ax; pay = this.ay; pbx = this.bx; pby = this.by }
        else { pax = ax; pay = ay; pbx = bx; pby = by; placed = true }
        this.ax = ax; this.ay = ay; this.bx = bx; this.by = by
    }
}

/** The flying poop (or a ghost copy of it for the aim guide). */
class Body {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var restT = 0f
    var flightT = 0f
    var bounces = 0
    var touching = false
}

/**
 * The physics of one level: moving props, the toilet and the poop. Pure Kotlin so the
 * level checker test can play it. Not thread-safe; [Game] calls it inside `synchronized`.
 */
class World(val level: Level, val easy: Boolean) {
    companion object {
        const val W = 1600f
        const val H = 720f
        const val FLOOR = 650f
        /** Poop collision radius. */
        const val R = 31f
        const val GRAVITY = 1400f
        /** Launch speed at full pull. */
        const val VMAX = 1450f
        const val SUBSTEPS = 4
        const val CORN_R = 22f
        const val MAX_FLIGHT = 7f

        const val FLYING = 0
        const val PLOP = 1
        const val MISS = 2

        const val OWNER_FLOOR = -2
        const val OWNER_TOILET = -1

        /** Lid timing: open, closing, closed, opening (seconds). */
        const val LID_OPEN = 2.2f
        const val LID_MOVE = 0.4f
        const val LID_SHUT = 1.4f
    }

    interface Listener {
        fun bounce(mat: Mat, speed: Float, owner: Int)
        fun corn(i: Int)
    }

    var listener: Listener? = null
    /** Moving things run slower on Easy. */
    private val speedK = if (easy) 0.7f else 1f
    /** Level clock for moving things. */
    var t = 0f
        private set

    // ---- toilet ----
    val hw = 72f * (if (easy) 1.6f else 1f)
    val rimY = FLOOR - 130f
    var tx = level.toiletX
        private set
    /** Lid direction: -PI/2 = standing up (open), -PI = lying flat over the bowl (closed). */
    var lidAngle = (-PI / 2).toFloat()
        private set
    /** Length of the shut lid: it covers the whole opening. */
    val lidLen get() = hw * 2f
    /** The lid as it is now: an open lid is shorter so it tucks away behind the cistern. */
    var lidCurLen = 140f
        private set
    val cisternW = 55f
    val cisternTop get() = rimY - 150f
    val footHalf = 34f

    val caps = ArrayList<Cap>()
    private val floorCap = Cap(Mat.FLOOR, 0f, OWNER_FLOOR)
    private val lipL = Cap(Mat.PORCELAIN, 9f, OWNER_TOILET)
    private val wallL = Cap(Mat.PORCELAIN, 9f, OWNER_TOILET)
    private val front = Cap(Mat.PORCELAIN, 8f, OWNER_TOILET)
    private val top = Cap(Mat.PORCELAIN, 8f, OWNER_TOILET)
    private val back = Cap(Mat.PORCELAIN, 8f, OWNER_TOILET)
    private val lidCap = Cap(Mat.PORCELAIN, 8f, OWNER_TOILET)

    // ---- props ----
    val props = level.props
    private val propCaps = Array(props.size) { ArrayList<Cap>() }
    /** Current spin of each fan / swing of each towel (radians), for drawing. */
    val propAngle = FloatArray(props.size)

    // ---- poop ----
    val poop = Body()
    val cornGot = BooleanArray(level.corn.size)
    private val ghost = Body()

    init {
        caps.add(floorCap)
        caps.add(lipL); caps.add(wallL); caps.add(front); caps.add(top); caps.add(back); caps.add(lidCap)
        props.forEachIndexed { i, p ->
            val list = propCaps[i]
            when (p) {
                is Prop.Duck -> {
                    list.add(Cap(Mat.DUCK, 34f, i))
                    if (p.shelf) list.add(Cap(Mat.SOLID, 7f, i))
                }
                is Prop.Curtain -> list.add(Cap(Mat.CURTAIN, 10f, i))
                is Prop.Sponge -> list.add(Cap(Mat.SPONGE, 20f, i))
                is Prop.Sink -> { list.add(Cap(Mat.SOLID, 14f, i)); list.add(Cap(Mat.PORCELAIN, 22f, i)) }
                is Prop.Tub -> { list.add(Cap(Mat.PORCELAIN, 14f, i)); list.add(Cap(Mat.PORCELAIN, 14f, i)) }
                is Prop.Shelf -> list.add(Cap(Mat.SOLID, 9f, i))
                is Prop.Fan -> {
                    list.add(Cap(Mat.SOLID, 6f, i)) // stand
                    list.add(Cap(Mat.FAN, 14f, i)) // hub
                    repeat(3) { list.add(Cap(Mat.FAN, 9f, i)) }
                }
                is Prop.Towel -> list.add(Cap(Mat.TOWEL, 22f, i))
            }
            caps.addAll(list)
        }
        floorCap.set(-2000f, FLOOR, W + 2000f, FLOOR)
        pose()
        pose() // twice, so every shape starts still
        resetPoop()
    }

    fun resetPoop() {
        poop.x = level.padX; poop.y = level.padY
        poop.vx = 0f; poop.vy = 0f
        poop.restT = 0f; poop.flightT = 0f; poop.bounces = 0
    }

    fun launch(vx: Float, vy: Float) {
        poop.vx = vx; poop.vy = vy
        poop.flightT = 0f; poop.restT = 0f; poop.bounces = 0
    }

    /** Runs moving things on (when no poop is flying). */
    fun tick(dt: Float) {
        t += dt * speedK
        pose()
    }

    /** Lid openness 0 (shut) .. 1 (open). */
    fun lidOpen(): Float {
        if (!level.lid) return 1f
        val cycle = LID_OPEN + LID_MOVE + LID_SHUT + LID_MOVE
        val p = t % cycle
        return when {
            p < LID_OPEN -> 1f
            p < LID_OPEN + LID_MOVE -> 1f - (p - LID_OPEN) / LID_MOVE
            p < LID_OPEN + LID_MOVE + LID_SHUT -> 0f
            else -> (p - LID_OPEN - LID_MOVE - LID_SHUT) / LID_MOVE
        }
    }

    private fun pose() {
        // keep the whole toilet on screen, even with Easy's wider bowl
        val base = kotlin.math.min(level.toiletX, W - 20f - hw - cisternW - level.slide)
        tx = base + if (level.slide > 0f) level.slide * sin(t * level.slideSpeed) else 0f
        // toilet: left lip and bowl wall, the cistern on the right
        val l = tx - hw
        val r = tx + hw
        lipL.set(l, rimY, l, rimY)
        wallL.set(l, rimY, tx - footHalf, FLOOR - 30f)
        front.set(r, rimY, r, cisternTop)
        top.set(r, cisternTop, r + cisternW, cisternTop)
        back.set(r + cisternW, cisternTop, r + cisternW, FLOOR)
        val open = lidOpen()
        // open: leaning back against the cistern; shut: flat over the bowl
        lidAngle = (-PI * 0.42 - (1f - open) * PI * 0.58).toFloat()
        val hx = r - 4f
        val hy = rimY - 8f
        val shortLen = kotlin.math.min(lidLen, 140f)
        lidCurLen = shortLen + (lidLen - shortLen) * (1f - open)
        lidCap.set(hx, hy, hx + cos(lidAngle) * lidCurLen, hy + sin(lidAngle) * lidCurLen)

        props.forEachIndexed { i, p ->
            val list = propCaps[i]
            when (p) {
                is Prop.Duck -> {
                    list[0].set(p.x, p.y, p.x, p.y)
                    if (p.shelf) list[1].set(p.x - 45f, p.y + 41f, p.x + 45f, p.y + 41f)
                }
                is Prop.Curtain -> list[0].set(p.x, p.top, p.x, p.bottom)
                is Prop.Sponge -> list[0].set(p.x - p.w / 2f, p.y, p.x + p.w / 2f, p.y)
                is Prop.Sink -> {
                    list[0].set(p.x, FLOOR, p.x, FLOOR - 170f)
                    list[1].set(p.x - 75f, FLOOR - 185f, p.x + 75f, FLOOR - 185f)
                }
                is Prop.Tub -> {
                    list[0].set(p.x1, FLOOR - 150f, p.x1 + 30f, FLOOR)
                    list[1].set(p.x2, FLOOR - 150f, p.x2 - 30f, FLOOR)
                }
                is Prop.Shelf -> list[0].set(p.x1, p.y, p.x2, p.y)
                is Prop.Fan -> {
                    val a = t * p.speed
                    propAngle[i] = a
                    list[0].set(p.x, p.y, p.x, FLOOR)
                    list[1].set(p.x, p.y, p.x, p.y)
                    for (k in 0 until 3) {
                        val ang = a + k * (2f * PI.toFloat() / 3f)
                        list[2 + k].set(p.x, p.y, p.x + cos(ang) * p.len, p.y + sin(ang) * p.len)
                    }
                }
                is Prop.Towel -> {
                    val a = p.swing * sin(t * p.speed)
                    propAngle[i] = a
                    list[0].set(p.x, p.y, p.x + sin(a) * p.len, p.y + cos(a) * p.len)
                }
            }
        }
    }

    /** Advances the flying poop by [dt]; returns [FLYING], [PLOP] or [MISS]. */
    fun step(dt: Float): Int {
        val sdt = dt / SUBSTEPS
        for (s in 0 until SUBSTEPS) {
            t += sdt * speedK
            pose()
            val res = stepBody(poop, sdt, frozen = false, events = true)
            if (res != FLYING) return res
        }
        return FLYING
    }

    private fun stepBody(b: Body, dt: Float, frozen: Boolean, events: Boolean): Int {
        b.flightT += dt
        b.vy += GRAVITY * dt
        val drag = 1f - 0.1f * dt
        b.vx *= drag; b.vy *= drag
        val prevY = b.y
        // Easy: a gentle pull into the bowl when the poop is coming down close to it
        if (easy && b.vy > 0f && lidOpen() > 0.9f && b.y > rimY - 150f && b.y < rimY &&
            kotlin.math.abs(b.x - tx) < hw + R * 1.5f
        ) {
            b.vx += (tx - b.x) * 8f * dt
        }
        b.x += b.vx * dt
        b.y += b.vy * dt

        b.touching = false
        // a fully open lid leans out of the way against the wall, so only a moving or shut lid is solid
        val lidSolid = lidOpen() < 0.999f
        for (c in caps) if (c !== lidCap || lidSolid) collide(b, c, dt, frozen, events)

        // into the bowl?
        if (prevY <= rimY && b.y > rimY && b.x > tx - hw + 4f && b.x < tx + hw - 4f && lidOpen() > 0.5f) return PLOP

        if (events) {
            for (i in level.corn.indices) {
                if (cornGot[i]) continue
                val (cx, cy) = level.corn[i]
                val dx = b.x - cx; val dy = b.y - cy
                if (dx * dx + dy * dy < (R + CORN_R) * (R + CORN_R)) {
                    cornGot[i] = true
                    listener?.corn(i)
                }
            }
        }

        if (b.touching && b.vx * b.vx + b.vy * b.vy < 35f * 35f) b.restT += dt else b.restT = 0f
        if (b.restT > 0.4f) return MISS
        if (b.flightT > MAX_FLIGHT) return MISS
        if (b.x < -100f || b.x > W + 100f || b.y > H + 100f) return MISS
        return FLYING
    }

    private fun collide(b: Body, c: Cap, dt: Float, frozen: Boolean, events: Boolean) {
        val dx = c.bx - c.ax
        val dy = c.by - c.ay
        val len2 = dx * dx + dy * dy
        var u = if (len2 > 0f) ((b.x - c.ax) * dx + (b.y - c.ay) * dy) / len2 else 0f
        u = u.coerceIn(0f, 1f)
        val cx = c.ax + dx * u
        val cy = c.ay + dy * u
        var nx = b.x - cx
        var ny = b.y - cy
        val d2 = nx * nx + ny * ny
        val minD = R + c.r
        if (d2 >= minD * minD) return
        val d = sqrt(d2)
        if (d < 0.001f) { nx = 0f; ny = -1f } else { nx /= d; ny /= d }
        b.x = cx + nx * minD
        b.y = cy + ny * minD
        b.touching = true

        // how fast the touched point of the shape is moving
        var cvx = 0f; var cvy = 0f
        if (!frozen && dt > 0f) {
            cvx = ((c.ax - c.pax) * (1f - u) + (c.bx - c.pbx) * u) / dt
            cvy = ((c.ay - c.pay) * (1f - u) + (c.by - c.pby) * u) / dt
        }
        val rvx = b.vx - cvx
        val rvy = b.vy - cvy
        val vn = rvx * nx + rvy * ny
        if (vn >= 0f) return
        var tvx = rvx - vn * nx
        var tvy = rvy - vn * ny
        val hard = -vn > 60f
        val grip = if (hard) c.mat.impactGrip else (c.mat.slide * dt).coerceAtMost(1f)
        tvx *= 1f - grip; tvy *= 1f - grip
        val bounce = if (hard) c.mat.bounce else 0f
        b.vx = tvx - vn * bounce * nx + cvx
        b.vy = tvy - vn * bounce * ny + cvy
        if (hard) {
            b.bounces++
            if (events) listener?.bounce(c.mat, -vn, c.owner)
        }
    }

    /**
     * Plays a ghost poop launched at (vx, vy) through the level as it is now (moving things frozen)
     * and writes up to [maxPts] (x, y) dots into [out], one every [every] substeps. Stops after
     * [maxBounces] bounces or [maxTime] seconds. Returns the number of dots.
     */
    fun predict(vx: Float, vy: Float, out: FloatArray, maxPts: Int, every: Int, maxBounces: Int, maxTime: Float): Int {
        val g = ghost
        g.x = poop.x; g.y = poop.y; g.vx = vx; g.vy = vy
        g.flightT = 0f; g.restT = 0f; g.bounces = 0
        val sdt = 1f / 60f / SUBSTEPS
        var n = 0
        var k = 0
        while (n < maxPts && g.flightT < maxTime) {
            val res = stepBody(g, sdt, frozen = true, events = false)
            if (++k % every == 0) { out[n * 2] = g.x; out[n * 2 + 1] = g.y; n++ }
            if (res != FLYING || g.bounces > maxBounces) {
                if (n < maxPts) { out[n * 2] = g.x; out[n * 2 + 1] = g.y; n++ }
                break
            }
        }
        return n
    }
}
