package com.totallyfreegames.neonwhiskers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** How the runner is posed this frame. Filled in by the game (or a preview) and read by a [Critter]. */
class Pose {
    var kind = RUN
    /** Running cycle phase in radians. */
    var phase = 0f
    /** Squash/stretch around the feet. */
    var sx = 1f
    var sy = 1f
    var eyes = EYES_OPEN
    /** Seconds, for tail sway, breathing, dizzy spin. */
    var t = 0f
    /** Rotation in degrees around the feet (bump wobble). */
    var tilt = 0f

    fun set(kind: Int, eyes: Int = EYES_OPEN) { this.kind = kind; this.eyes = eyes; sx = 1f; sy = 1f; tilt = 0f }

    companion object {
        const val RUN = 0
        const val JUMP = 1
        const val STAND = 2
        const val SIT = 3
        const val SLEEP = 4

        const val EYES_OPEN = 0
        const val EYES_BLINK = 1
        const val EYES_HAPPY = 2
        const val EYES_DIZZY = 3
        const val EYES_CLOSED = 4
        const val EYES_YAWN = 5
    }
}

/**
 * A runner the player can be. The cat is the only one for now; later critters (bunny, puppy...) implement
 * this too and get a picker tab, without touching the game rules.
 *
 * [x] is the body centre, [feetY] where the feet touch, [size] about the body length. Draws the hat too,
 * because only the critter knows where its head is.
 */
interface Critter {
    val name: String
    fun draw(c: Canvas, x: Float, feetY: Float, size: Float, pose: Pose, glow: Int, hat: Int)
}

/** The soft glow plush cat (style C): pastel filled body, glowing outline and halo, big shiny eyes. */
class CatCritter : Critter {
    override val name = "Cat"
    private val hats = HatArt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val oval = RectF()
    private var haloColor = 0

    override fun draw(c: Canvas, x: Float, feetY: Float, size: Float, pose: Pose, glow: Int, hat: Int) {
        val u = size / 100f
        val body = mix(glow, Color.WHITE, 0.55f)
        val outline = glow
        c.save()
        c.rotate(pose.tilt, x, feetY)
        c.scale(pose.sx, pose.sy, x, feetY)

        // soft halo behind everything
        // built once per colour at radius 1 and scaled, so different sizes share it
        if (haloColor != glow || halo.shader == null) {
            haloColor = glow
            halo.shader = RadialGradient(0f, 0f, 1f, alpha(glow, 110), alpha(glow, 0), Shader.TileMode.CLAMP)
        }
        c.save()
        c.translate(x + 5f * u, feetY - 42f * u)
        c.scale(85f * u, 85f * u)
        c.drawCircle(0f, 0f, 1f, halo)
        c.restore()

        line.color = outline
        line.setShadowLayer(7f * u, 0f, 0f, outline)
        fill.color = body

        when (pose.kind) {
            Pose.SLEEP -> drawSleeping(c, x, feetY, u, pose, body, outline, hat)
            Pose.SIT -> drawSitting(c, x, feetY, u, pose, body, outline, hat)
            else -> drawRunning(c, x, feetY, u, pose, body, outline, hat)
        }
        c.restore()
    }

    private fun limb(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, u: Float, body: Int, outline: Int) {
        line.color = outline; line.strokeWidth = 12f * u
        c.drawLine(x0, y0, x1, y1, line)
        line.color = body; line.strokeWidth = 7f * u
        line.clearShadowLayer()
        c.drawLine(x0, y0, x1, y1, line)
        line.setShadowLayer(7f * u, 0f, 0f, outline)
    }

    private fun drawRunning(c: Canvas, x: Float, feetY: Float, u: Float, p: Pose, body: Int, outline: Int, hat: Int) {
        val running = p.kind == Pose.RUN
        val bob = if (running) abs(sin(p.phase)) * 4f * u else 0f
        val by = feetY - 30f * u - bob
        val swing = if (running) sin(p.phase * 2f) * 9f * u else 0f
        val hipY = by + 12f * u

        // tail
        val sway = sin(p.t * 3f) * 6f * u
        path.reset()
        path.moveTo(x - 36f * u, by - 4f * u)
        path.cubicTo(x - 62f * u, by - 8f * u, x - 66f * u + sway, by - 36f * u, x - 50f * u + sway, by - 46f * u)
        line.style = Paint.Style.STROKE
        line.color = outline; line.strokeWidth = 12f * u
        c.drawPath(path, line)
        line.clearShadowLayer(); line.color = body; line.strokeWidth = 7f * u
        c.drawPath(path, line)
        line.setShadowLayer(7f * u, 0f, 0f, outline)

        // legs: back pair behind the body
        if (p.kind == Pose.JUMP) {
            limb(c, x - 24f * u, hipY, x - 40f * u, feetY - 8f * u, u, body, outline)
            limb(c, x + 20f * u, hipY, x + 36f * u, feetY - 10f * u, u, body, outline)
            limb(c, x - 14f * u, hipY, x - 30f * u, feetY - 4f * u, u, body, outline)
            limb(c, x + 28f * u, hipY, x + 44f * u, feetY - 6f * u, u, body, outline)
        } else {
            limb(c, x - 26f * u, hipY, x - 26f * u + swing, feetY, u, body, outline)
            limb(c, x + 18f * u, hipY, x + 18f * u - swing, feetY, u, body, outline)
            limb(c, x - 12f * u, hipY, x - 12f * u - swing, feetY, u, body, outline)
            limb(c, x + 30f * u, hipY, x + 30f * u + swing, feetY, u, body, outline)
        }

        // body
        oval.set(x - 42f * u, by - 21f * u, x + 38f * u, by + 19f * u)
        c.drawOval(oval, fill)
        line.strokeWidth = 4.5f * u; line.color = outline
        c.drawOval(oval, line)

        // head
        val hx = x + 36f * u
        val hy = by - 22f * u - (if (running) sin(p.phase * 2f + 0.6f) * 1.5f * u else 0f)
        drawHead(c, hx, hy, 24f * u, u, p, body, outline, hat, 0f)
    }

    private fun drawSitting(c: Canvas, x: Float, feetY: Float, u: Float, p: Pose, body: Int, outline: Int, hat: Int) {
        // tail curled on the ground
        path.reset()
        path.moveTo(x - 14f * u, feetY - 6f * u)
        path.cubicTo(x - 50f * u, feetY - 2f * u, x - 54f * u, feetY - 24f * u, x - 40f * u, feetY - 30f * u)
        line.color = outline; line.strokeWidth = 12f * u
        c.drawPath(path, line)
        line.clearShadowLayer(); line.color = body; line.strokeWidth = 7f * u
        c.drawPath(path, line)
        line.setShadowLayer(7f * u, 0f, 0f, outline)

        oval.set(x - 26f * u, feetY - 64f * u, x + 24f * u, feetY)
        c.drawOval(oval, fill)
        line.strokeWidth = 4.5f * u; line.color = outline
        c.drawOval(oval, line)
        limb(c, x + 2f * u, feetY - 30f * u, x + 4f * u, feetY - 2f * u, u, body, outline)
        limb(c, x + 14f * u, feetY - 30f * u, x + 16f * u, feetY - 2f * u, u, body, outline)
        drawHead(c, x + 6f * u, feetY - 78f * u, 25f * u, u, p, body, outline, hat, 0f)
    }

    private fun drawSleeping(c: Canvas, x: Float, feetY: Float, u: Float, p: Pose, body: Int, outline: Int, hat: Int) {
        val breathe = 1f + sin(p.t * 2.2f) * 0.03f
        oval.set(x - 44f * u, feetY - 44f * u * breathe, x + 40f * u, feetY)
        c.drawOval(oval, fill)
        line.strokeWidth = 4.5f * u; line.color = outline
        c.drawOval(oval, line)
        // tail wrapped around the front
        path.reset()
        path.moveTo(x - 40f * u, feetY - 12f * u)
        path.cubicTo(x - 30f * u, feetY + 4f * u, x + 20f * u, feetY + 4f * u, x + 40f * u, feetY - 8f * u)
        line.color = outline; line.strokeWidth = 12f * u
        c.drawPath(path, line)
        line.clearShadowLayer(); line.color = body; line.strokeWidth = 7f * u
        c.drawPath(path, line)
        line.setShadowLayer(7f * u, 0f, 0f, outline)
        drawHead(c, x + 26f * u, feetY - 30f * u, 23f * u, u, p, body, outline, hat, 12f)
    }

    /** Head centred at (hx, hy) with radius r, tilted [rot] degrees. */
    private fun drawHead(
        c: Canvas, hx: Float, hy: Float, r: Float, u: Float, p: Pose, body: Int, outline: Int, hat: Int, rot: Float
    ) {
        c.save()
        c.rotate(rot, hx, hy)
        // ears
        line.strokeWidth = 4.5f * u; line.color = outline
        for (side in 0..1) {
            val s = if (side == 0) -1f else 1f
            path.reset()
            path.moveTo(hx + s * 0.88f * r, hy - 0.3f * r)
            path.lineTo(hx + s * 0.72f * r, hy - 1.38f * r)
            path.lineTo(hx + s * 0.08f * r, hy - 0.86f * r)
            path.close()
            c.drawPath(path, fill)
            c.drawPath(path, line)
            ink.color = Color.argb(150, 255, 120, 190)
            path.reset()
            path.moveTo(hx + s * 0.7f * r, hy - 0.55f * r)
            path.lineTo(hx + s * 0.66f * r, hy - 1.08f * r)
            path.lineTo(hx + s * 0.3f * r, hy - 0.8f * r)
            path.close()
            c.drawPath(path, ink)
        }
        c.drawCircle(hx, hy, r, fill)
        c.drawCircle(hx, hy, r, line)

        val ex = hx + 0.12f * r
        val ey = hy - 0.05f * r
        val sep = 0.4f * r
        // blush
        ink.color = Color.argb(110, 255, 110, 180)
        for (s in -1..1 step 2) {
            oval.set(ex + s * 0.62f * r - 0.2f * r, ey + 0.28f * r - 0.11f * r, ex + s * 0.62f * r + 0.2f * r, ey + 0.28f * r + 0.11f * r)
            c.drawOval(oval, ink)
        }
        drawEyes(c, ex, ey, sep, r, u, p)

        // nose and mouth
        ink.color = Color.rgb(255, 110, 170)
        path.reset()
        path.moveTo(ex - 0.09f * r, ey + 0.27f * r)
        path.lineTo(ex + 0.09f * r, ey + 0.27f * r)
        path.lineTo(ex, ey + 0.38f * r)
        path.close()
        c.drawPath(path, ink)
        val dark = Color.rgb(60, 30, 70)
        line.clearShadowLayer()
        line.color = dark; line.strokeWidth = 2.2f * u
        if (p.eyes == Pose.EYES_YAWN) {
            ink.color = Color.rgb(120, 40, 80)
            c.drawCircle(ex, ey + 0.55f * r, 0.15f * r, ink)
        } else {
            oval.set(ex - 0.2f * r, ey + 0.3f * r, ex, ey + 0.5f * r)
            c.drawArc(oval, 0f, 180f, false, line)
            oval.set(ex, ey + 0.3f * r, ex + 0.2f * r, ey + 0.5f * r)
            c.drawArc(oval, 0f, 180f, false, line)
        }
        // whiskers
        line.color = Color.argb(200, 255, 255, 255); line.strokeWidth = 1.6f * u
        for (s in -1..1 step 2) {
            c.drawLine(ex + s * 0.45f * r, ey + 0.38f * r, ex + s * 1.15f * r, ey + 0.26f * r, line)
            c.drawLine(ex + s * 0.45f * r, ey + 0.46f * r, ex + s * 1.12f * r, ey + 0.52f * r, line)
        }
        line.setShadowLayer(7f * u, 0f, 0f, outline)
        line.color = outline

        hats.draw(c, hat, hx, hy, r, outline, p.t)
        c.restore()
    }

    private fun drawEyes(c: Canvas, ex: Float, ey: Float, sep: Float, r: Float, u: Float, p: Pose) {
        val dark = Color.rgb(28, 16, 48)
        line.clearShadowLayer()
        line.color = dark; line.strokeWidth = 3f * u
        for (s in -1..1 step 2) {
            val cx = ex + s * sep
            when (p.eyes) {
                Pose.EYES_OPEN -> {
                    ink.color = dark
                    oval.set(cx - 0.17f * r, ey - 0.23f * r, cx + 0.17f * r, ey + 0.2f * r)
                    c.drawOval(oval, ink)
                    ink.color = Color.WHITE
                    c.drawCircle(cx + 0.06f * r, ey - 0.1f * r, 0.07f * r, ink)
                    c.drawCircle(cx - 0.06f * r, ey + 0.07f * r, 0.035f * r, ink)
                }
                Pose.EYES_BLINK, Pose.EYES_CLOSED, Pose.EYES_YAWN -> {
                    oval.set(cx - 0.16f * r, ey - 0.12f * r, cx + 0.16f * r, ey + 0.12f * r)
                    c.drawArc(oval, 10f, 160f, false, line)
                }
                Pose.EYES_HAPPY -> {
                    oval.set(cx - 0.16f * r, ey - 0.08f * r, cx + 0.16f * r, ey + 0.2f * r)
                    c.drawArc(oval, 190f, 160f, false, line)
                }
                Pose.EYES_DIZZY -> {
                    // little spirals
                    val a0 = p.t * 9f * s
                    path.reset()
                    for (k in 0..14) {
                        val a = a0 + k * 0.7f
                        val rr = 0.02f * r + k * 0.012f * r
                        val px = cx + cos(a) * rr
                        val py = ey + sin(a) * rr
                        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    line.strokeWidth = 2.2f * u
                    c.drawPath(path, line)
                    line.strokeWidth = 3f * u
                }
            }
        }
        line.setShadowLayer(7f * u, 0f, 0f, line.color)
    }
}

/** Hats, drawn relative to a head centred at (hx, hy) with radius r. */
class HatArt {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val oval = RectF()

    fun draw(c: Canvas, hat: Int, hx: Float, hy: Float, r: Float, glow: Int, t: Float) {
        s.strokeWidth = r * 0.07f
        s.setShadowLayer(r * 0.18f, 0f, 0f, Color.argb(160, 255, 255, 255))
        when (hat) {
            1 -> bow(c, hx - 0.5f * r, hy - 0.95f * r, r)
            2 -> partyHat(c, hx, hy, r)
            3 -> shades(c, hx, hy, r)
            4 -> flowers(c, hx, hy, r)
            5 -> crown(c, hx, hy, r)
            6 -> wizard(c, hx, hy, r, t)
            7 -> pirate(c, hx, hy, r)
            8 -> helmet(c, hx, hy, r)
            9 -> horn(c, hx, hy, r, t)
        }
        s.clearShadowLayer()
    }

    private fun bow(c: Canvas, x: Float, y: Float, r: Float) {
        p.color = 0xFFFF4FA0.toInt(); s.color = 0xFFFFB3DA.toInt()
        for (d in -1..1 step 2) {
            path.reset()
            path.moveTo(x, y)
            path.lineTo(x + d * 0.42f * r, y - 0.26f * r)
            path.lineTo(x + d * 0.42f * r, y + 0.26f * r)
            path.close()
            c.drawPath(path, p); c.drawPath(path, s)
        }
        c.drawCircle(x, y, 0.11f * r, p); c.drawCircle(x, y, 0.11f * r, s)
    }

    private fun partyHat(c: Canvas, hx: Float, hy: Float, r: Float) {
        val bx0 = hx - 0.42f * r; val bx1 = hx + 0.38f * r; val by = hy - 0.82f * r
        val ax = hx - 0.12f * r; val ay = hy - 2.0f * r
        path.reset(); path.moveTo(bx0, by); path.lineTo(ax, ay); path.lineTo(bx1, by); path.close()
        p.color = 0xFF3CF0FF.toInt(); c.drawPath(path, p)
        c.save(); c.clipPath(path)
        p.color = 0xFFFFE45C.toInt()
        for (k in 0..3) {
            val yy = by - k * 0.32f * r - 0.1f * r
            c.drawRect(hx - r, yy - 0.08f * r, hx + r, yy + 0.04f * r, p)
        }
        c.restore()
        s.color = Color.WHITE; c.drawPath(path, s)
        p.color = 0xFFFF5FD2.toInt(); c.drawCircle(ax, ay, 0.15f * r, p)
    }

    private fun shades(c: Canvas, hx: Float, hy: Float, r: Float) {
        val ex = hx + 0.12f * r; val ey = hy - 0.05f * r
        p.color = Color.rgb(20, 10, 40); s.color = 0xFF3CF0FF.toInt()
        for (d in -1..1 step 2) {
            oval.set(ex + d * 0.4f * r - 0.3f * r, ey - 0.2f * r, ex + d * 0.4f * r + 0.3f * r, ey + 0.22f * r)
            c.drawRoundRect(oval, 0.12f * r, 0.12f * r, p)
            c.drawRoundRect(oval, 0.12f * r, 0.12f * r, s)
        }
        c.drawLine(ex - 0.1f * r, ey - 0.08f * r, ex + 0.1f * r, ey - 0.08f * r, s)
        s.color = Color.argb(220, 255, 255, 255)
        c.drawLine(ex - 0.6f * r, ey - 0.08f * r, ex - 0.48f * r, ey + 0.04f * r, s)
        c.drawLine(ex + 0.2f * r, ey - 0.08f * r, ex + 0.32f * r, ey + 0.04f * r, s)
    }

    private fun flower(c: Canvas, x: Float, y: Float, rr: Float, col: Int) {
        p.color = col
        for (k in 0 until 5) {
            val a = k * 1.2566f
            c.drawCircle(x + cos(a) * rr * 0.6f, y + sin(a) * rr * 0.6f, rr * 0.5f, p)
        }
        p.color = 0xFFFFE45C.toInt(); c.drawCircle(x, y, rr * 0.4f, p)
    }

    private fun flowers(c: Canvas, hx: Float, hy: Float, r: Float) {
        val cols = intArrayOf(0xFFFF5FD2.toInt(), 0xFFFFFFFF.toInt(), 0xFF5CB8FF.toInt(), 0xFFFF9A7A.toInt(), 0xFFB98CFF.toInt())
        s.color = 0xFF5CFFB0.toInt()
        oval.set(hx - 0.85f * r, hy - 1.05f * r, hx + 0.85f * r, hy - 0.45f * r)
        c.drawArc(oval, 200f, 140f, false, s)
        for (k in 0 until 5) {
            val a = Math.toRadians((205.0 + k * 32.5)).toFloat()
            flower(c, hx + cos(a) * 0.85f * r, hy - 0.75f * r + sin(a) * 0.3f * r, 0.2f * r, cols[k])
        }
    }

    private fun crown(c: Canvas, hx: Float, hy: Float, r: Float) {
        val x0 = hx - 0.55f * r; val x1 = hx + 0.55f * r; val yb = hy - 0.8f * r; val yt = hy - 1.45f * r
        path.reset()
        path.moveTo(x0, yb); path.lineTo(x0, yt)
        path.lineTo(hx - 0.27f * r, yb - 0.32f * r); path.lineTo(hx, yt - 0.1f * r)
        path.lineTo(hx + 0.27f * r, yb - 0.32f * r); path.lineTo(x1, yt); path.lineTo(x1, yb); path.close()
        p.color = 0xFFFFD84A.toInt(); c.drawPath(path, p)
        s.color = 0xFFFFF4B0.toInt(); c.drawPath(path, s)
        p.color = 0xFFFF4F7A.toInt(); c.drawCircle(hx, yb - 0.14f * r, 0.09f * r, p)
        p.color = 0xFF3CF0FF.toInt()
        c.drawCircle(hx - 0.32f * r, yb - 0.12f * r, 0.07f * r, p)
        c.drawCircle(hx + 0.32f * r, yb - 0.12f * r, 0.07f * r, p)
    }

    private fun wizard(c: Canvas, hx: Float, hy: Float, r: Float, t: Float) {
        val by = hy - 0.8f * r
        path.reset()
        path.moveTo(hx - 0.5f * r, by)
        path.quadTo(hx - 0.1f * r, hy - 1.7f * r, hx + 0.35f * r + sin(t * 2f) * 0.05f * r, hy - 2.3f * r)
        path.quadTo(hx + 0.1f * r, hy - 1.5f * r, hx + 0.5f * r, by)
        path.close()
        p.color = 0xFF7A4BFF.toInt(); c.drawPath(path, p)
        s.color = 0xFFC9B0FF.toInt(); c.drawPath(path, s)
        oval.set(hx - 0.85f * r, by - 0.14f * r, hx + 0.85f * r, by + 0.14f * r)
        c.drawOval(oval, p); c.drawOval(oval, s)
        p.color = 0xFFFFE45C.toInt()
        star(c, hx - 0.05f * r, hy - 1.25f * r, 0.13f * r)
        star(c, hx + 0.18f * r, hy - 1.65f * r, 0.09f * r)
    }

    private fun star(c: Canvas, x: Float, y: Float, rr: Float) {
        path.reset()
        for (k in 0 until 10) {
            val a = -Math.PI / 2 + k * Math.PI / 5
            val rad = if (k % 2 == 0) rr else rr * 0.45f
            val px = x + cos(a).toFloat() * rad
            val py = y + sin(a).toFloat() * rad
            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, p)
    }

    private fun pirate(c: Canvas, hx: Float, hy: Float, r: Float) {
        val by = hy - 0.72f * r
        path.reset()
        path.moveTo(hx - 0.95f * r, by - 0.25f * r)
        path.quadTo(hx, by + 0.15f * r, hx + 0.95f * r, by - 0.25f * r)
        path.quadTo(hx + 0.6f * r, hy - 1.55f * r, hx, hy - 1.5f * r)
        path.quadTo(hx - 0.6f * r, hy - 1.55f * r, hx - 0.95f * r, by - 0.25f * r)
        path.close()
        p.color = Color.rgb(24, 18, 40); c.drawPath(path, p)
        s.color = 0xFFFFD84A.toInt(); c.drawPath(path, s)
        p.color = Color.WHITE
        val sy = hy - 1.12f * r
        c.drawCircle(hx, sy, 0.15f * r, p)
        s.color = Color.WHITE; s.strokeWidth = r * 0.06f
        c.drawLine(hx - 0.22f * r, sy + 0.08f * r, hx + 0.22f * r, sy + 0.3f * r, s)
        c.drawLine(hx + 0.22f * r, sy + 0.08f * r, hx - 0.22f * r, sy + 0.3f * r, s)
        p.color = Color.rgb(24, 18, 40)
        c.drawCircle(hx - 0.05f * r, sy - 0.02f * r, 0.035f * r, p)
        c.drawCircle(hx + 0.05f * r, sy - 0.02f * r, 0.035f * r, p)
    }

    private fun helmet(c: Canvas, hx: Float, hy: Float, r: Float) {
        p.color = Color.argb(55, 170, 230, 255)
        c.drawCircle(hx, hy - 0.2f * r, 1.55f * r, p)
        s.color = Color.argb(230, 220, 240, 255); s.strokeWidth = r * 0.09f
        c.drawCircle(hx, hy - 0.2f * r, 1.55f * r, s)
        s.color = Color.argb(200, 255, 255, 255)
        oval.set(hx - 1.25f * r, hy - 1.5f * r, hx + 1.25f * r, hy + 1.1f * r)
        c.drawArc(oval, 205f, 50f, false, s)
        p.color = Color.rgb(200, 210, 235)
        oval.set(hx - 1.2f * r, hy + 0.95f * r, hx + 1.2f * r, hy + 1.3f * r)
        c.drawRoundRect(oval, 0.15f * r, 0.15f * r, p)
        p.color = 0xFFFF4F7A.toInt(); c.drawCircle(hx + 0.8f * r, hy + 1.12f * r, 0.08f * r, p)
        s.strokeWidth = r * 0.07f
    }

    private fun horn(c: Canvas, hx: Float, hy: Float, r: Float, t: Float) {
        val bx = hx + 0.05f * r; val by = hy - 0.85f * r
        path.reset()
        path.moveTo(bx - 0.2f * r, by); path.lineTo(bx + 0.12f * r, by - 1.05f * r); path.lineTo(bx + 0.22f * r, by); path.close()
        val hsv = floatArrayOf((t * 80f) % 360f, 0.35f, 1f)
        p.color = Color.HSVToColor(hsv); c.drawPath(path, p)
        s.color = 0xFFFFD84A.toInt(); c.drawPath(path, s)
        for (k in 1..3) {
            val f = k / 4f
            val y = by - f * 1.05f * r
            val half = (1f - f) * 0.21f * r
            c.drawLine(bx + 0.01f * r + f * 0.11f * r - half, y + 0.06f * r, bx + 0.01f * r + f * 0.11f * r + half, y - 0.06f * r, s)
        }
    }
}
