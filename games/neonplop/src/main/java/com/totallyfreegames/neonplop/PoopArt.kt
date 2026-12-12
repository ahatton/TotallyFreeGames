package com.totallyfreegames.neonplop

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Vector art in world units: the poop (with its Poop Pal look), the toilet, props, corn and
 * the launch pad. Neon style A: dark shapes with a bright glowing rim.
 */
class PoopArt {
    companion object {
        const val DARK = 0xFF1A1430.toInt()
        const val NAVY = 0xFF0A0F24.toInt()
        const val CYAN = 0xFF3DD8FF.toInt()
        const val YELLOW = 0xFFFFE03D.toInt()
        const val MAGENTA = 0xFFFF3DF0.toInt()
        const val GOLD = 0xFFFFC83D.toInt()
        const val ORANGE = 0xFFFF8A3D.toInt()
        const val PINK = 0xFFFF6FB5.toInt()
        const val GREEN = 0xFF7CFF3D.toInt()
        const val WHITE = Color.WHITE

        val ROOM_COLOURS = intArrayOf(CYAN, YELLOW, MAGENTA, GOLD)

        // faces
        const val FACE_HAPPY = 0
        const val FACE_AIM = 1
        const val FACE_SCARED = 2
        const val FACE_DIZZY = 3
        const val FACE_GRIN = 4
        const val FACE_OOPS = 5

        fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

        fun blend(a: Int, b: Int, f: Float): Int {
            val g = 1f - f
            return Color.rgb(
                (Color.red(a) * g + Color.red(b) * f).toInt(),
                (Color.green(a) * g + Color.green(b) * f).toInt(),
                (Color.blue(a) * g + Color.blue(b) * f).toInt(),
            )
        }

        private val hsv = FloatArray(3)
        fun hue(h: Float): Int {
            hsv[0] = ((h % 360f) + 360f) % 360f; hsv[1] = 0.75f; hsv[2] = 1f
            return Color.HSVToColor(hsv)
        }
    }

    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val oval = RectF()

    // ================= helpers =================

    private fun glowLine(color: Int, width: Float, glow: Float) {
        line.color = color
        line.strokeWidth = width
        if (glow > 0f) line.setShadowLayer(glow, 0f, 0f, color) else line.clearShadowLayer()
    }

    /** A dark capsule with a glowing outline, from a to b, [r] thick each side. */
    fun capsule(c: Canvas, ax: Float, ay: Float, bx: Float, by: Float, r: Float, color: Int, inner: Int = DARK) {
        glowLine(color, r * 2f + 5f, 10f)
        c.drawLine(ax, ay, bx, by, line)
        line.clearShadowLayer()
        line.color = inner
        line.strokeWidth = (r * 2f - 1f).coerceAtLeast(1f)
        c.drawLine(ax, ay, bx, by, line)
    }

    /** Fills the current [path] dark and outlines it with a neon glow. */
    private fun neonPath(c: Canvas, color: Int, width: Float = 4f, inner: Int = DARK, glow: Float = 10f) {
        fill.color = inner
        c.drawPath(path, fill)
        glowLine(color, width, glow)
        c.drawPath(path, line)
        line.clearShadowLayer()
    }

    private fun neonOval(c: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, color: Int, width: Float, inner: Int = DARK, glow: Float = 10f) {
        oval.set(cx - rx, cy - ry, cx + rx, cy + ry)
        fill.color = inner
        c.drawOval(oval, fill)
        glowLine(color, width, glow)
        c.drawOval(oval, line)
        line.clearShadowLayer()
    }

    private fun starPath(cx: Float, cy: Float, r: Float, rot: Float = 0f) {
        path.reset()
        for (i in 0 until 10) {
            val rr = if (i % 2 == 0) r else r * 0.45f
            val a = rot - PI.toFloat() / 2f + i * PI.toFloat() / 5f
            val x = cx + cos(a) * rr
            val y = cy + sin(a) * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun heartPath(cx: Float, cy: Float, s: Float) {
        path.reset()
        path.moveTo(cx, cy + s * 0.9f)
        path.cubicTo(cx - s * 1.4f, cy - s * 0.1f, cx - s * 0.7f, cy - s * 1.2f, cx, cy - s * 0.4f)
        path.cubicTo(cx + s * 0.7f, cy - s * 1.2f, cx + s * 1.4f, cy - s * 0.1f, cx, cy + s * 0.9f)
        path.close()
    }

    fun star(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, filled: Boolean, rot: Float = 0f) {
        starPath(cx, cy, r, rot)
        if (filled) {
            fill.color = color
            fill.setShadowLayer(r * 0.6f, 0f, 0f, color)
            c.drawPath(path, fill)
            fill.clearShadowLayer()
        } else {
            neonPath(c, withAlpha(color, 140), r * 0.12f, withAlpha(DARK, 200), 0f)
        }
    }

    fun heart(c: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        heartPath(cx, cy, s)
        fill.color = color
        c.drawPath(path, fill)
    }

    /** Rim colour of the poop, per layer (rainbow cycles). */
    fun poopColour(cfg: PalConfig, layer: Int, t: Float): Int = when (cfg.colour) {
        Pal.C_RAINBOW -> hue(t * 140f + layer * 70f)
        else -> Pal.COLOURS[cfg.colour]
    }

    // ================= the poop =================

    /**
     * Draws the poop centred at (x, y) with collision radius [r]. [sx]/[sy] squash it around its
     * bottom, [tilt] leans it (degrees), [lookX]/[lookY] point the pupils.
     */
    fun poop(
        c: Canvas, x: Float, y: Float, r: Float, cfg: PalConfig, t: Float, face: Int,
        lookX: Float = 0f, lookY: Float = 0f, sx: Float = 1f, sy: Float = 1f, tilt: Float = 0f, spin: Float = 0f,
    ) {
        c.save()
        c.translate(x, y + r)
        if (tilt != 0f) c.rotate(tilt)
        c.scale(sx, sy)
        c.translate(0f, -r)

        if (cfg.hat == Pal.H_HALO) drawHalo(c, r, t)

        val glow = r * 0.35f
        val w = r * 0.13f
        // tip curl
        path.reset()
        path.moveTo(-r * 0.25f, -r * 0.62f)
        path.cubicTo(-r * 0.2f, -r * 1.05f, r * 0.35f, -r * 1.2f, r * 0.12f, -r * 0.85f)
        path.cubicTo(r * 0.05f, -r * 0.75f, r * 0.2f, -r * 0.62f, r * 0.25f, -r * 0.6f)
        path.close()
        neonPath(c, poopColour(cfg, 3, t), w, DARK, glow)
        neonOval(c, 0f, -r * 0.42f, r * 0.58f, r * 0.3f, poopColour(cfg, 2, t), w, DARK, glow)
        neonOval(c, 0f, r * 0.02f, r * 0.85f, r * 0.36f, poopColour(cfg, 1, t), w, DARK, glow)
        neonOval(c, 0f, r * 0.55f, r * 1.1f, r * 0.42f, poopColour(cfg, 0, t), w, DARK, glow)
        if (cfg.colour == Pal.C_GOLD) {
            for (k in 0 until 3) {
                val ph = (t * 1.3f + k * 0.33f) % 1f
                val s = sin(ph * PI.toFloat()) * r * 0.16f
                val px = r * (-0.6f + 0.6f * k)
                val py = r * (if (k == 1) -0.5f else 0.35f)
                star(c, px, py, s, WHITE, true)
            }
        }

        drawEyes(c, r, cfg, t, face, lookX, lookY)
        drawMouth(c, r, cfg, face)
        drawExtra(c, r, cfg)
        drawHat(c, r, cfg, t, spin)
        c.restore()
    }

    private fun drawEyes(c: Canvas, r: Float, cfg: PalConfig, t: Float, face: Int, lx: Float, ly: Float) {
        val ey = -r * 0.05f
        val ex = r * 0.32f
        val er = if (cfg.eyes == Pal.E_GOOGLY) r * 0.26f else r * 0.21f
        if (face == FACE_DIZZY) {
            glowLine(WHITE, r * 0.07f, 0f)
            for (side in intArrayOf(-1, 1)) {
                path.reset()
                val cx = side * ex
                for (i in 0..24) {
                    val a = i * 0.55f + t * 10f
                    val rr = er * i / 24f
                    val px = cx + cos(a) * rr
                    val py = ey + sin(a) * rr
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                c.drawPath(path, line)
            }
            return
        }
        if (cfg.extra == Pal.X_SHADES) {
            // the shades cover the eyes
            return
        }
        when (cfg.eyes) {
            Pal.E_HEARTS -> {
                val s = er * (1f + 0.12f * sin(t * 8f))
                heart(c, -ex, ey, s, PINK); heart(c, ex, ey, s, PINK)
                return
            }
            Pal.E_STARRY -> {
                val s = er * 1.25f
                star(c, -ex, ey, s, YELLOW, true, t * 2f); star(c, ex, ey, s, YELLOW, true, -t * 2f)
                return
            }
        }
        val big = face == FACE_SCARED || face == FACE_AIM
        val rr = if (big) er * 1.15f else er
        val len = sqrt(lx * lx + ly * ly).coerceAtLeast(0.001f)
        var px = lx / len * rr * 0.4f
        var py = ly / len * rr * 0.4f
        if (len < 0.01f) { px = 0f; py = 0f }
        for (side in intArrayOf(-1, 1)) {
            val cx = side * ex
            fill.color = WHITE
            c.drawCircle(cx, ey, rr, fill)
            var ox = px; var oy = py
            if (cfg.eyes == Pal.E_GOOGLY) {
                ox += sin(t * 13f + side) * rr * 0.3f
                oy += cos(t * 11f + side * 2f) * rr * 0.3f + rr * 0.15f
            }
            if (cfg.eyes == Pal.E_SLEEPY) oy = rr * 0.35f
            fill.color = NAVY
            c.drawCircle(cx + ox, ey + oy, rr * (if (cfg.eyes == Pal.E_GOOGLY) 0.45f else 0.5f), fill)
            fill.color = WHITE
            c.drawCircle(cx + ox - rr * 0.18f, ey + oy - rr * 0.18f, rr * 0.14f, fill)
            if (cfg.eyes == Pal.E_SLEEPY && face != FACE_SCARED) {
                // heavy eyelid over the top half
                oval.set(cx - rr * 1.05f, ey - rr * 1.05f, cx + rr * 1.05f, ey + rr * 1.05f)
                fill.color = DARK
                c.drawArc(oval, 180f, 180f, true, fill)
                glowLine(poopColour(cfg, 1, t), r * 0.06f, 0f)
                c.drawLine(cx - rr, ey, cx + rr, ey, line)
            }
        }
        if (cfg.eyes == Pal.E_ANGRY || face == FACE_OOPS) {
            glowLine(WHITE, r * 0.08f, 0f)
            val k = if (face == FACE_OOPS) -1f else 1f
            c.drawLine(-ex - rr, ey - rr * (1.5f + 0.4f * k), -ex + rr, ey - rr * (1.5f - 0.4f * k), line)
            c.drawLine(ex + rr, ey - rr * (1.5f + 0.4f * k), ex - rr, ey - rr * (1.5f - 0.4f * k), line)
        }
    }

    private fun drawMouth(c: Canvas, r: Float, cfg: PalConfig, face: Int) {
        val my = r * 0.5f
        glowLine(WHITE, r * 0.08f, 0f)
        when (face) {
            FACE_SCARED -> {
                fill.color = NAVY
                c.drawCircle(0f, my, r * 0.13f, fill)
                c.drawCircle(0f, my, r * 0.13f, line)
            }
            FACE_GRIN, FACE_AIM -> {
                path.reset()
                path.moveTo(-r * 0.38f, my - r * 0.08f)
                path.quadTo(0f, my + r * 0.45f, r * 0.38f, my - r * 0.08f)
                path.close()
                fill.color = 0xFF3A1030.toInt()
                c.drawPath(path, fill)
                c.drawPath(path, line)
                if (face == FACE_GRIN) {
                    fill.color = WHITE
                    oval.set(-r * 0.24f, my - r * 0.08f, r * 0.24f, my + r * 0.04f)
                    c.drawRect(oval, fill)
                }
            }
            FACE_OOPS -> {
                path.reset()
                path.moveTo(-r * 0.3f, my)
                path.quadTo(-r * 0.15f, my - r * 0.12f, 0f, my)
                path.quadTo(r * 0.15f, my + r * 0.12f, r * 0.3f, my)
                c.drawPath(path, line)
            }
            else -> {
                oval.set(-r * 0.3f, my - r * 0.3f, r * 0.3f, my + r * 0.12f)
                c.drawArc(oval, 20f, 140f, false, line)
            }
        }
        if (cfg.extra == Pal.X_TONGUE) {
            fill.color = PINK
            oval.set(-r * 0.13f, my + r * 0.02f, r * 0.13f, my + r * 0.36f)
            c.drawOval(oval, fill)
        }
    }

    private fun drawExtra(c: Canvas, r: Float, cfg: PalConfig) {
        when (cfg.extra) {
            Pal.X_MOUSTACHE -> {
                val y = r * 0.3f
                path.reset()
                path.moveTo(0f, y)
                path.cubicTo(-r * 0.15f, y - r * 0.15f, -r * 0.45f, y - r * 0.1f, -r * 0.55f, y + r * 0.05f)
                path.cubicTo(-r * 0.4f, y + r * 0.02f, -r * 0.2f, y + r * 0.12f, 0f, y + r * 0.06f)
                path.cubicTo(r * 0.2f, y + r * 0.12f, r * 0.4f, y + r * 0.02f, r * 0.55f, y + r * 0.05f)
                path.cubicTo(r * 0.45f, y - r * 0.1f, r * 0.15f, y - r * 0.15f, 0f, y)
                path.close()
                fill.color = 0xFF2A1A10.toInt()
                c.drawPath(path, fill)
                glowLine(0xFFD9A85A.toInt(), r * 0.05f, 0f)
                c.drawPath(path, line)
            }
            Pal.X_SHADES -> {
                val ey = -r * 0.05f
                fill.color = 0xFF05060C.toInt()
                glowLine(CYAN, r * 0.06f, r * 0.15f)
                for (side in intArrayOf(-1, 1)) {
                    oval.set(side * r * 0.32f - r * 0.27f, ey - r * 0.18f, side * r * 0.32f + r * 0.27f, ey + r * 0.2f)
                    c.drawRoundRect(oval, r * 0.1f, r * 0.1f, fill)
                    c.drawRoundRect(oval, r * 0.1f, r * 0.1f, line)
                }
                c.drawLine(-r * 0.06f, ey - r * 0.08f, r * 0.06f, ey - r * 0.08f, line)
                line.clearShadowLayer()
                glowLine(WHITE, r * 0.04f, 0f)
                c.drawLine(-r * 0.5f, ey - r * 0.1f, -r * 0.4f, ey - r * 0.02f, line)
                c.drawLine(r * 0.14f, ey - r * 0.1f, r * 0.24f, ey - r * 0.02f, line)
            }
            Pal.X_BOWTIE -> {
                val y = r * 0.95f
                path.reset()
                path.moveTo(0f, y)
                path.lineTo(-r * 0.32f, y - r * 0.18f); path.lineTo(-r * 0.32f, y + r * 0.18f); path.close()
                path.moveTo(0f, y)
                path.lineTo(r * 0.32f, y - r * 0.18f); path.lineTo(r * 0.32f, y + r * 0.18f); path.close()
                neonPath(c, 0xFFFF3D5A.toInt(), r * 0.06f, 0xFF5A0A1A.toInt(), r * 0.2f)
                fill.color = 0xFFFF3D5A.toInt()
                c.drawCircle(0f, y, r * 0.08f, fill)
            }
        }
    }

    private fun drawHalo(c: Canvas, r: Float, t: Float) {
        val y = -r * 1.45f + sin(t * 3f) * r * 0.06f
        oval.set(-r * 0.45f, y - r * 0.12f, r * 0.45f, y + r * 0.12f)
        glowLine(YELLOW, r * 0.09f, r * 0.4f)
        c.drawOval(oval, line)
        line.clearShadowLayer()
    }

    private fun drawHat(c: Canvas, r: Float, cfg: PalConfig, t: Float, spin: Float) {
        val top = -r * 0.95f
        when (cfg.hat) {
            Pal.H_CROWN -> {
                val w = r * 0.42f
                val h = r * 0.42f
                path.reset()
                path.moveTo(-w, top + h * 0.3f)
                path.lineTo(-w, top - h * 0.5f)
                path.lineTo(-w * 0.5f, top - h * 0.1f)
                path.lineTo(0f, top - h * 0.75f)
                path.lineTo(w * 0.5f, top - h * 0.1f)
                path.lineTo(w, top - h * 0.5f)
                path.lineTo(w, top + h * 0.3f)
                path.close()
                neonPath(c, GOLD, r * 0.08f, 0xFF4A3A08.toInt(), r * 0.3f)
                fill.color = 0xFFFF3D5A.toInt(); c.drawCircle(0f, top, r * 0.07f, fill)
                fill.color = CYAN; c.drawCircle(-w * 0.6f, top + h * 0.05f, r * 0.05f, fill)
                c.drawCircle(w * 0.6f, top + h * 0.05f, r * 0.05f, fill)
            }
            Pal.H_PARTY -> {
                c.save()
                c.rotate(-12f, 0f, top)
                path.reset()
                path.moveTo(-r * 0.35f, top + r * 0.15f)
                path.lineTo(0f, top - r * 0.85f)
                path.lineTo(r * 0.35f, top + r * 0.15f)
                path.close()
                neonPath(c, MAGENTA, r * 0.08f, 0xFF40104A.toInt(), r * 0.3f)
                glowLine(YELLOW, r * 0.07f, 0f)
                c.drawLine(-r * 0.22f, top - r * 0.15f, r * 0.12f, top - r * 0.05f, line)
                c.drawLine(-r * 0.1f, top - r * 0.5f, r * 0.08f, top - r * 0.45f, line)
                fill.color = YELLOW
                c.drawCircle(0f, top - r * 0.9f, r * 0.12f, fill)
                c.restore()
            }
            Pal.H_COWBOY -> {
                val tan = 0xFFD9A85A.toInt()
                path.reset()
                path.moveTo(-r * 0.3f, top + r * 0.05f)
                path.cubicTo(-r * 0.35f, top - r * 0.5f, -r * 0.1f, top - r * 0.45f, 0f, top - r * 0.35f)
                path.cubicTo(r * 0.1f, top - r * 0.45f, r * 0.35f, top - r * 0.5f, r * 0.3f, top + r * 0.05f)
                path.close()
                neonPath(c, tan, r * 0.07f, 0xFF3A2410.toInt(), r * 0.25f)
                path.reset()
                path.moveTo(-r * 0.8f, top - r * 0.12f)
                path.quadTo(0f, top + r * 0.35f, r * 0.8f, top - r * 0.12f)
                path.quadTo(0f, top + r * 0.12f, -r * 0.8f, top - r * 0.12f)
                path.close()
                neonPath(c, tan, r * 0.07f, 0xFF3A2410.toInt(), r * 0.25f)
            }
            Pal.H_PROPELLER -> {
                oval.set(-r * 0.4f, top - r * 0.35f, r * 0.4f, top + r * 0.3f)
                fill.color = 0xFF10204A.toInt()
                c.drawArc(oval, 180f, 180f, true, fill)
                glowLine(CYAN, r * 0.07f, r * 0.25f)
                c.drawArc(oval, 180f, 180f, true, line)
                line.clearShadowLayer()
                glowLine(WHITE, r * 0.06f, 0f)
                c.drawLine(0f, top - r * 0.03f, 0f, top - r * 0.35f, line)
                val s = cos(spin)
                glowLine(YELLOW, r * 0.12f, r * 0.2f)
                c.drawLine(-r * 0.5f * s, top - r * 0.38f, r * 0.5f * s, top - r * 0.38f, line)
                line.clearShadowLayer()
            }
            Pal.H_BOW -> {
                val bx = r * 0.38f
                val by = -r * 0.62f
                path.reset()
                path.moveTo(bx, by)
                path.lineTo(bx - r * 0.3f, by - r * 0.2f); path.lineTo(bx - r * 0.3f, by + r * 0.2f); path.close()
                path.moveTo(bx, by)
                path.lineTo(bx + r * 0.3f, by - r * 0.2f); path.lineTo(bx + r * 0.3f, by + r * 0.2f); path.close()
                neonPath(c, PINK, r * 0.07f, 0xFF5A1036.toInt(), r * 0.25f)
                fill.color = PINK
                c.drawCircle(bx, by, r * 0.09f, fill)
            }
            Pal.H_CHEF -> {
                val band = top + r * 0.05f
                path.reset()
                path.addRect(-r * 0.32f, band - r * 0.25f, r * 0.32f, band + r * 0.08f, Path.Direction.CW)
                neonPath(c, WHITE, r * 0.06f, 0xFF2A2E48.toInt(), r * 0.2f)
                for ((dx, dy, rr) in arrayOf(Triple(-0.25f, -0.45f, 0.24f), Triple(0.25f, -0.45f, 0.24f), Triple(0f, -0.6f, 0.28f))) {
                    neonOval(c, r * dx, band + r * dy, r * rr, r * rr, WHITE, r * 0.06f, 0xFF2A2E48.toInt(), r * 0.2f)
                }
            }
        }
    }

    // ================= the toilet =================

    /**
     * Side view of the toilet facing left: bowl, rim opening, cistern on the right and the lid.
     * [splash] 0..1 makes the water slosh. [swirl] > 0 shows the flush swirl.
     */
    fun toilet(c: Canvas, w: World, color: Int, t: Float, splash: Float, swirl: Float) {
        val tx = w.tx
        val rimY = w.rimY
        val l = tx - w.hw
        val r = tx + w.hw
        val floor = World.FLOOR
        val cw = w.cisternW
        val inner = 0xFF142038.toInt()
        if (w.lidOpen() >= 0.5f) drawLid(c, w, color, inner)
        // cistern
        path.reset()
        path.addRoundRect(r - 2f, w.cisternTop - 8f, r + cw + 8f, rimY + 14f, 10f, 10f, Path.Direction.CW)
        neonPath(c, color, 4f, inner)
        // flush handle
        glowLine(color, 6f, 6f)
        c.drawLine(r + 8f, w.cisternTop + 22f, r - 14f, w.cisternTop + 22f, line)
        line.clearShadowLayer()
        // bowl
        path.reset()
        path.moveTo(l, rimY)
        path.cubicTo(l, rimY + 70f, tx - w.footHalf, floor - 70f, tx - w.footHalf, floor - 30f)
        path.lineTo(tx - w.footHalf - 8f, floor)
        path.lineTo(r + cw + 4f, floor)
        path.lineTo(r + cw + 4f, rimY + 14f)
        path.lineTo(r, rimY)
        path.close()
        neonPath(c, color, 4f, inner)
        // opening seen from a little above, with water
        val ry = 15f
        oval.set(l, rimY - ry, r, rimY + ry)
        fill.color = 0xFF0B3550.toInt()
        c.drawOval(oval, fill)
        if (splash > 0f || swirl > 0f) {
            glowLine(withAlpha(CYAN, 200), 3f, 0f)
            val k = splash.coerceIn(0f, 1f)
            for (i in 0 until 3) {
                val rr = (w.hw - 10f) * (0.3f + 0.25f * i + (1f - k) * 0.2f)
                if (swirl > 0f) {
                    val a0 = swirl * 900f + i * 120f
                    oval.set(tx - rr, rimY - ry * rr / w.hw, tx + rr, rimY + ry * rr / w.hw)
                    c.drawArc(oval, a0, 200f, false, line)
                } else if (k > 0f) {
                    oval.set(tx - rr, rimY - ry * rr / w.hw, tx + rr, rimY + ry * rr / w.hw)
                    line.color = withAlpha(CYAN, (180 * k).toInt())
                    c.drawOval(oval, line)
                }
            }
        }
        oval.set(l, rimY - ry, r, rimY + ry)
        glowLine(color, 6f, 12f)
        c.drawOval(oval, line)
        line.clearShadowLayer()
        // lid, hinged at the back
        if (w.lidOpen() < 0.5f) drawLid(c, w, color, inner)
    }

    /** The lid, hinged at the back. When open it is drawn first so it hides behind the cistern. */
    private fun drawLid(c: Canvas, w: World, color: Int, inner: Int) {
        // an open lid's hinge end sits just inside the cistern so none of it peeks out
        val hx = w.tx + w.hw - 4f + if (w.lidOpen() >= 0.5f) 12f else 0f
        val hy = w.rimY - 8f
        val ex = hx + cos(w.lidAngle) * w.lidCurLen
        val ey = hy + sin(w.lidAngle) * w.lidCurLen
        capsule(c, hx, hy, ex, ey, 7f, color, inner)
    }

    // ================= props =================

    fun duck(c: Canvas, x: Float, y: Float, s: Float, wobble: Float, shelf: Boolean) {
        if (shelf) shelf(c, x - 45f, x + 45f, y + 41f, withAlpha(YELLOW, 200))
        c.save()
        c.rotate(wobble * 18f, x, y + 30f)
        val k = s
        // body
        path.reset()
        path.moveTo(x - 34f * k, y - 2f * k)
        path.cubicTo(x - 40f * k, y + 34f * k, x + 30f * k, y + 38f * k, x + 38f * k, y + 6f * k)
        path.lineTo(x + 44f * k, y - 18f * k)
        path.cubicTo(x + 30f * k, y - 8f * k, x + 10f * k, y - 4f * k, x - 34f * k, y - 2f * k)
        path.close()
        neonPath(c, YELLOW, 4f, 0xFF3A300A.toInt())
        // head
        neonOval(c, x - 16f * k, y - 22f * k, 18f * k, 17f * k, YELLOW, 4f, 0xFF3A300A.toInt())
        // beak
        path.reset()
        path.moveTo(x - 32f * k, y - 26f * k)
        path.quadTo(x - 50f * k, y - 22f * k, x - 32f * k, y - 15f * k)
        path.close()
        neonPath(c, ORANGE, 3f, 0xFF5A2A08.toInt(), 6f)
        fill.color = WHITE
        c.drawCircle(x - 20f * k, y - 27f * k, 4.5f * k, fill)
        fill.color = NAVY
        c.drawCircle(x - 21f * k, y - 27f * k, 2.3f * k, fill)
        // wing
        glowLine(YELLOW, 3f, 0f)
        oval.set(x - 6f * k, y + 2f * k, x + 22f * k, y + 18f * k)
        c.drawArc(oval, 0f, 180f, false, line)
        c.restore()
    }

    fun shelf(c: Canvas, x1: Float, x2: Float, y: Float, color: Int) {
        capsule(c, x1, y, x2, y, 7f, color)
        glowLine(withAlpha(color, 150), 4f, 0f)
        val inset = min(30f, (x2 - x1) * 0.2f)
        c.drawLine(x1 + inset, y + 8f, x1 + inset + 14f, y + 26f, line)
        c.drawLine(x2 - inset, y + 8f, x2 - inset - 14f, y + 26f, line)
    }

    fun curtain(c: Canvas, p: Prop.Curtain, color: Int, wobble: Float, t: Float) {
        glowLine(color, 6f, 10f)
        c.drawLine(p.x - 46f, p.top - 14f, p.x + 46f, p.top - 14f, line)
        line.clearShadowLayer()
        val sway = wobble * 14f
        path.reset()
        path.moveTo(p.x - 18f, p.top - 10f)
        val n = 6
        val h = p.bottom - p.top
        // left edge wavy down, right edge back up
        for (i in 1..n) {
            val yy = p.top - 10f + h * i / n
            val xx = p.x - 18f + sin(i * 1.7f + t * 2f) * 3f + sway * i / n
            path.lineTo(xx, yy)
        }
        for (i in n downTo 0) {
            val yy = p.top - 10f + h * i / n
            val xx = p.x + 18f + sin(i * 1.3f + t * 2f) * 3f + sway * i / n
            path.lineTo(xx, yy)
        }
        path.close()
        neonPath(c, color, 4f, withAlpha(blend(DARK, color, 0.15f), 255))
        glowLine(withAlpha(color, 110), 3f, 0f)
        for (i in -1..1) c.drawLine(p.x + i * 9f, p.top + 4f, p.x + i * 9f + sway, p.bottom - 6f, line)
        fill.color = color
        for (i in -1..1) c.drawCircle(p.x + i * 14f, p.top - 14f, 5f, fill)
    }

    fun sponge(c: Canvas, p: Prop.Sponge, wobble: Float) {
        val squish = 1f - wobble * 0.25f
        val green = 0xFFB8FF5A.toInt()
        path.reset()
        path.addRoundRect(p.x - p.w / 2f - 18f, p.y - 20f * squish, p.x + p.w / 2f + 18f, p.y + 20f, 14f, 14f, Path.Direction.CW)
        neonPath(c, green, 4f, 0xFF283A10.toInt())
        fill.color = withAlpha(green, 120)
        var xx = p.x - p.w / 2f
        var i = 0
        while (xx < p.x + p.w / 2f) {
            c.drawCircle(xx, p.y + if (i % 2 == 0) -6f else 7f, 4f, fill)
            xx += 26f; i++
        }
    }

    fun sink(c: Canvas, p: Prop.Sink, color: Int) {
        val floor = World.FLOOR
        capsule(c, p.x, floor - 15f, p.x, floor - 170f, 13f, color)
        path.reset()
        path.moveTo(p.x - 98f, floor - 205f)
        path.lineTo(p.x + 98f, floor - 205f)
        path.quadTo(p.x + 90f, floor - 160f, p.x, floor - 158f)
        path.quadTo(p.x - 90f, floor - 160f, p.x - 98f, floor - 205f)
        path.close()
        neonPath(c, color, 4f)
        // tap
        glowLine(color, 6f, 8f)
        c.drawLine(p.x + 60f, floor - 205f, p.x + 60f, floor - 232f, line)
        c.drawLine(p.x + 60f, floor - 232f, p.x + 35f, floor - 232f, line)
        line.clearShadowLayer()
    }

    fun tub(c: Canvas, p: Prop.Tub, color: Int) {
        val floor = World.FLOOR
        path.reset()
        path.moveTo(p.x1 - 12f, floor - 150f)
        path.lineTo(p.x2 + 12f, floor - 150f)
        path.lineTo(p.x2 - 30f, floor - 8f)
        path.lineTo(p.x1 + 30f, floor - 8f)
        path.close()
        neonPath(c, color, 4f)
    }

    fun fan(c: Canvas, p: Prop.Fan, angle: Float, color: Int) {
        val floor = World.FLOOR
        capsule(c, p.x, p.y, p.x, floor - 6f, 5f, color)
        neonOval(c, p.x, floor - 6f, 40f, 9f, color, 4f)
        for (k in 0 until 3) {
            val a = angle + k * (2f * PI.toFloat() / 3f)
            val ex = p.x + cos(a) * p.len
            val ey = p.y + sin(a) * p.len
            capsule(c, p.x, p.y, ex, ey, 9f, color, 0xFF2A1040.toInt())
        }
        neonOval(c, p.x, p.y, 16f, 16f, color, 4f)
        fill.color = color
        c.drawCircle(p.x, p.y, 5f, fill)
    }

    fun towel(c: Canvas, p: Prop.Towel, angle: Float, color: Int) {
        glowLine(color, 6f, 8f)
        c.drawLine(p.x - 40f, p.y, p.x + 40f, p.y, line)
        line.clearShadowLayer()
        c.save()
        c.rotate(-angle * 180f / PI.toFloat(), p.x, p.y)
        path.reset()
        path.addRoundRect(p.x - 22f, p.y - 4f, p.x + 22f, p.y + p.len + 22f, 10f, 10f, Path.Direction.CW)
        neonPath(c, color, 4f, 0xFF301030.toInt())
        glowLine(withAlpha(CYAN, 170), 5f, 0f)
        c.drawLine(p.x - 22f, p.y + p.len - 20f, p.x + 22f, p.y + p.len - 20f, line)
        c.drawLine(p.x - 22f, p.y + p.len - 6f, p.x + 22f, p.y + p.len - 6f, line)
        c.restore()
    }

    fun corn(c: Canvas, x: Float, y: Float, t: Float, got: Boolean) {
        if (got) return
        val bob = sin(t * 3f + x) * 5f
        c.save()
        c.rotate(-20f, x, y + bob)
        // leaves
        path.reset()
        path.moveTo(x, y + bob + 22f)
        path.quadTo(x - 22f, y + bob + 4f, x - 12f, y + bob - 12f)
        path.quadTo(x - 6f, y + bob + 8f, x, y + bob + 22f)
        path.moveTo(x, y + bob + 22f)
        path.quadTo(x + 22f, y + bob + 4f, x + 12f, y + bob - 12f)
        path.quadTo(x + 6f, y + bob + 8f, x, y + bob + 22f)
        neonPath(c, GREEN, 3f, 0xFF143A10.toInt(), 6f)
        oval.set(x - 11f, y + bob - 26f, x + 11f, y + bob + 16f)
        fill.color = 0xFF4A3A08.toInt()
        c.drawOval(oval, fill)
        glowLine(GOLD, 4f, 14f)
        c.drawOval(oval, line)
        line.clearShadowLayer()
        fill.color = GOLD
        for (row in 0 until 5) for (col in -1..1) {
            if (row == 0 && col != 0) continue
            c.drawCircle(x + col * 5f, y + bob - 18f + row * 7.5f, 2.3f, fill)
        }
        c.restore()
    }

    /** The slingshot stand. [bx]/[by] is where the band holds the poop. */
    fun pad(c: Canvas, x: Float, y: Float, color: Int, bx: Float, by: Float, r: Float, front: Boolean) {
        val floor = World.FLOOR
        val forkY = y + r + 18f
        val lx = x - r - 16f; val rx = x + r + 16f
        val tipY = y - r * 0.2f
        if (!front) {
            capsule(c, x, floor - 4f, x, forkY, 7f, color)
            capsule(c, x, forkY, lx, tipY, 6f, color)
            neonOval(c, x, floor - 4f, 36f, 8f, color, 4f)
            glowLine(PINK, 5f, 8f)
            c.drawLine(lx, tipY, bx - r * 0.6f, by + r * 0.2f, line)
            line.clearShadowLayer()
        } else {
            glowLine(PINK, 5f, 8f)
            c.drawLine(rx, tipY, bx - r * 0.6f, by + r * 0.2f, line)
            line.clearShadowLayer()
            capsule(c, x, forkY, rx, tipY, 6f, color)
        }
    }

    /** Wobbly green stink lines rising from (x, y). */
    fun stink(c: Canvas, x: Float, y: Float, s: Float, alpha: Int, t: Float) {
        glowLine(withAlpha(GREEN, alpha), 3f * s, 0f)
        path.reset()
        for (i in 0..8) {
            val yy = y - i * 4f * s
            val xx = x + sin(i * 0.9f + t * 6f) * 5f * s
            if (i == 0) path.moveTo(xx, yy) else path.lineTo(xx, yy)
        }
        c.drawPath(path, line)
    }
}
