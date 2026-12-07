package com.totallyfreegames.neonwhiskers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin

/** Vector drawing for everything in the world except the cat and the scenery. */
class WorldArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val oval = RectF()

    private fun glowLine(color: Int, width: Float, blur: Float) {
        line.color = color; line.strokeWidth = width
        line.setShadowLayer(blur, 0f, 0f, color)
    }

    /** A fish centred at (x, y), [len] long, facing left (swimming towards the cat). */
    fun fish(c: Canvas, x: Float, y: Float, len: Float, gold: Boolean, wiggle: Float = 0f) {
        val col = if (gold) Pal.GOLD else Pal.FISH
        val body = mix(col, Color.WHITE, 0.35f)
        c.save()
        c.rotate(wiggle, x, y)
        path.reset()
        val tx = x + len * 0.28f
        path.moveTo(tx, y)
        path.lineTo(x + len * 0.5f, y - len * 0.22f)
        path.lineTo(x + len * 0.5f, y + len * 0.22f)
        path.close()
        fill.color = body
        c.drawPath(path, fill)
        glowLine(col, len * 0.05f, len * 0.15f)
        c.drawPath(path, line)
        oval.set(x - len * 0.5f, y - len * 0.22f, x + len * 0.32f, y + len * 0.22f)
        c.drawOval(oval, fill)
        c.drawOval(oval, line)
        line.clearShadowLayer()
        fill.color = Color.rgb(40, 20, 40)
        c.drawCircle(x - len * 0.28f, y - len * 0.04f, len * 0.055f, fill)
        line.color = alpha(col, 200); line.strokeWidth = len * 0.035f
        oval.set(x - len * 0.12f, y - len * 0.15f, x + len * 0.06f, y + len * 0.15f)
        c.drawArc(oval, -60f, 120f, false, line)
        if (gold) {
            fill.color = Color.WHITE
            star(c, x + len * 0.05f, y - len * 0.35f, len * 0.09f)
        }
        c.restore()
    }

    fun heart(c: Canvas, x: Float, y: Float, s: Float, color: Int, filled: Boolean = true, glow: Boolean = true) {
        path.reset()
        path.moveTo(x, y + s * 0.42f)
        path.cubicTo(x - s * 0.62f, y, x - s * 0.5f, y - s * 0.52f, x, y - s * 0.2f)
        path.cubicTo(x + s * 0.5f, y - s * 0.52f, x + s * 0.62f, y, x, y + s * 0.42f)
        path.close()
        if (filled) { fill.color = color; c.drawPath(path, fill) }
        glowLine(if (filled) mix(color, Color.WHITE, 0.4f) else alpha(color, 160), s * 0.08f, if (glow) s * 0.25f else 0.01f)
        c.drawPath(path, line)
        line.clearShadowLayer()
    }

    fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int = 0) {
        if (color != 0) fill.color = color
        path.reset()
        for (k in 0 until 10) {
            val a = -Math.PI / 2 + k * Math.PI / 5
            val rad = if (k % 2 == 0) r else r * 0.45f
            val px = x + cos(a).toFloat() * rad
            val py = y + sin(a).toFloat() * rad
            if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        c.drawPath(path, fill)
    }

    /** A power-up bubble (or just its icon when [bubble] is false). */
    fun power(c: Canvas, kind: Int, x: Float, y: Float, r: Float, t: Float, bubble: Boolean = true) {
        if (bubble) {
            fill.color = Color.argb(50, 120, 240, 255)
            c.drawCircle(x, y, r, fill)
            glowLine(Pal.CYAN, r * 0.08f, r * 0.3f)
            c.drawCircle(x, y, r, line)
            line.clearShadowLayer()
            line.color = Color.argb(200, 255, 255, 255); line.strokeWidth = r * 0.07f
            oval.set(x - r * 0.7f, y - r * 0.7f, x + r * 0.7f, y + r * 0.7f)
            c.drawArc(oval, 200f, 50f, false, line)
        }
        val s = r * 0.55f
        when (kind) {
            Thing.MAGNET -> {
                glowLine(Pal.HEART, s * 0.42f, s * 0.2f)
                line.strokeCap = Paint.Cap.BUTT
                oval.set(x - s * 0.6f, y - s * 0.7f, x + s * 0.6f, y + s * 0.5f)
                c.drawArc(oval, 0f, 180f, false, line)
                c.drawLine(x - s * 0.6f, y - 0.1f * s, x - s * 0.6f, y - s * 0.75f, line)
                c.drawLine(x + s * 0.6f, y - 0.1f * s, x + s * 0.6f, y - s * 0.75f, line)
                line.color = Color.WHITE; line.clearShadowLayer()
                c.drawLine(x - s * 0.6f, y - s * 0.55f, x - s * 0.6f, y - s * 0.8f, line)
                c.drawLine(x + s * 0.6f, y - s * 0.55f, x + s * 0.6f, y - s * 0.8f, line)
                line.strokeCap = Paint.Cap.ROUND
            }
            Thing.SHIELD -> {
                path.reset()
                path.moveTo(x, y - s * 0.85f)
                path.lineTo(x + s * 0.7f, y - s * 0.55f)
                path.quadTo(x + s * 0.65f, y + s * 0.45f, x, y + s * 0.85f)
                path.quadTo(x - s * 0.65f, y + s * 0.45f, x - s * 0.7f, y - s * 0.55f)
                path.close()
                fill.color = alpha(Pal.CYAN, 120)
                c.drawPath(path, fill)
                glowLine(Pal.CYAN, s * 0.14f, s * 0.2f)
                c.drawPath(path, line)
                line.clearShadowLayer()
            }
            Thing.SUPER -> {
                fill.color = Pal.GOLD
                path.reset()
                path.moveTo(x, y - s * 0.9f)
                path.lineTo(x + s * 0.7f, y - s * 0.1f)
                path.lineTo(x + s * 0.28f, y - s * 0.1f)
                path.lineTo(x + s * 0.28f, y + s * 0.8f)
                path.lineTo(x - s * 0.28f, y + s * 0.8f)
                path.lineTo(x - s * 0.28f, y - s * 0.1f)
                path.lineTo(x - s * 0.7f, y - s * 0.1f)
                path.close()
                c.drawPath(path, fill)
                glowLine(Color.WHITE, s * 0.08f, s * 0.2f)
                c.drawPath(path, line)
                line.clearShadowLayer()
            }
        }
    }

    // ---------------------------------------------------------------- obstacles

    fun puddle(c: Canvas, x: Float, gy: Float, w: Float, h: Float, col: Int, t: Float) {
        oval.set(x - w / 2, gy - h * 0.5f, x + w / 2, gy + h * 0.6f)
        fill.color = alpha(col, 90)
        c.drawOval(oval, fill)
        glowLine(col, h * 0.18f, h * 0.6f)
        c.drawOval(oval, line)
        line.clearShadowLayer()
        for (k in 0..1) {
            val f = (t * 0.7f + k * 0.5f) % 1f
            line.color = alpha(Color.WHITE, ((1f - f) * 170).toInt()); line.strokeWidth = h * 0.08f
            val rw = w * (0.15f + 0.3f * f); val rh = h * (0.15f + 0.3f * f)
            val cx = x + (if (k == 0) -0.12f else 0.15f) * w
            oval.set(cx - rw, gy - rh, cx + rw, gy + rh * 0.8f)
            c.drawOval(oval, line)
        }
    }

    fun plant(c: Canvas, x: Float, gy: Float, w: Float, h: Float, col: Int, flower: Int) {
        val thick = w * 0.42f
        val armY1 = gy - h * 0.42f
        val armY2 = gy - h * 0.6f
        path.reset()
        path.moveTo(x, gy)
        path.lineTo(x, gy - h + thick / 2)
        path.moveTo(x, armY1); path.lineTo(x - w * 0.36f, armY1); path.lineTo(x - w * 0.36f, armY1 - h * 0.2f)
        path.moveTo(x, armY2); path.lineTo(x + w * 0.36f, armY2); path.lineTo(x + w * 0.36f, armY2 - h * 0.16f)
        glowLine(col, thick + w * 0.12f, w * 0.25f)
        c.drawPath(path, line)
        line.clearShadowLayer()
        line.color = mix(col, Pal.NAVY, 0.55f); line.strokeWidth = thick
        c.drawPath(path, line)
        // prickles
        fill.color = alpha(Color.WHITE, 200)
        var yy = gy - h * 0.15f
        while (yy > gy - h + thick) {
            c.drawCircle(x - thick * 0.22f, yy, w * 0.03f, fill)
            c.drawCircle(x + thick * 0.22f, yy - h * 0.06f, w * 0.03f, fill)
            yy -= h * 0.14f
        }
        // a little flower on top
        fill.color = flower
        val fy = gy - h + thick * 0.3f
        for (k in 0 until 5) {
            val a = k * 1.2566f
            c.drawCircle(x + cos(a) * w * 0.12f, fy + sin(a) * w * 0.12f, w * 0.1f, fill)
        }
        fill.color = Pal.GOLD
        c.drawCircle(x, fy, w * 0.08f, fill)
    }

    fun dog(c: Canvas, x: Float, gy: Float, w: Float, h: Float, col: Int, awake: Boolean, t: Float, dp: Float) {
        val bodyCol = mix(col, Pal.NAVY, 0.45f)
        // tail
        glowLine(col, h * 0.12f, h * 0.2f)
        c.drawLine(x - w * 0.4f, gy - h * 0.3f, x - w * 0.52f, gy - h * (if (awake) 0.7f + 0.1f * sin(t * 25f) else 0.45f), line)
        // body
        oval.set(x - w * 0.48f, gy - h * 0.8f, x + w * 0.25f, gy)
        fill.color = bodyCol
        c.drawOval(oval, fill)
        glowLine(col, h * 0.06f, h * 0.2f)
        c.drawOval(oval, line)
        // head
        val hx = x + w * 0.28f
        val hy = gy - h * 0.42f
        val hr = h * 0.42f
        c.drawCircle(hx, hy, hr, fill)
        c.drawCircle(hx, hy, hr, line)
        // snout
        oval.set(hx + hr * 0.3f, hy, hx + hr * 1.15f, hy + hr * 0.65f)
        c.drawOval(oval, fill); c.drawOval(oval, line)
        line.clearShadowLayer()
        fill.color = Color.rgb(30, 20, 30)
        c.drawCircle(hx + hr * 1.08f, hy + hr * 0.25f, hr * 0.14f, fill)
        // floppy ear
        fill.color = mix(col, Pal.NAVY, 0.2f)
        oval.set(hx - hr * 0.75f, hy - hr * 0.7f, hx - hr * 0.05f, hy + hr * 0.4f)
        c.save(); c.rotate(-25f, hx - hr * 0.4f, hy - hr * 0.1f); c.drawOval(oval, fill); c.restore()
        // eyes
        line.color = Color.rgb(30, 20, 30); line.strokeWidth = hr * 0.12f
        if (awake) {
            fill.color = Color.rgb(30, 20, 30)
            c.drawCircle(hx + hr * 0.35f, hy - hr * 0.2f, hr * 0.13f, fill)
        } else {
            oval.set(hx + hr * 0.15f, hy - hr * 0.35f, hx + hr * 0.55f, hy - hr * 0.05f)
            c.drawArc(oval, 10f, 160f, false, line)
        }
        // Zzz or woof
        text.color = Color.WHITE
        if (awake) {
            text.textSize = 16f * dp
            text.setShadowLayer(6f * dp, 0f, 0f, col)
            c.drawText("woof!", hx + hr * 0.4f, hy - hr * 1.5f, text)
        } else {
            for (k in 0..2) {
                val f = (t * 0.45f + k / 3f) % 1f
                text.textSize = (10f + 8f * f) * dp
                text.alpha = ((1f - f) * 230).toInt()
                text.setShadowLayer(5f * dp, 0f, 0f, Pal.CYAN)
                c.drawText("z", hx + hr * 0.2f + f * hr * 1.2f, hy - hr * 1.0f - f * hr * 2.2f, text)
            }
            text.alpha = 255
        }
        text.clearShadowLayer()
    }

    fun bed(c: Canvas, x: Float, gy: Float, w: Float, h: Float) {
        oval.set(x - w / 2, gy - h, x + w / 2, gy + h * 0.2f)
        fill.color = mix(Pal.LILAC, Pal.NAVY, 0.55f)
        c.drawRoundRect(oval, h * 0.6f, h * 0.6f, fill)
        glowLine(Pal.LILAC, h * 0.14f, h * 0.6f)
        c.drawRoundRect(oval, h * 0.6f, h * 0.6f, line)
        line.clearShadowLayer()
        // little pillow at the head end
        oval.set(x + w * 0.12f, gy - h * 1.35f, x + w * 0.46f, gy - h * 0.7f)
        fill.color = mix(Pal.PINK, Color.WHITE, 0.5f)
        c.drawOval(oval, fill)
        // stars on the cushion
        fill.color = alpha(Pal.GOLD, 200)
        star(c, x - w * 0.25f, gy - h * 0.4f, h * 0.18f)
        star(c, x + w * 0.02f, gy - h * 0.35f, h * 0.14f)
    }

    fun shieldBubble(c: Canvas, x: Float, y: Float, r: Float, t: Float) {
        fill.color = Color.argb(40, 120, 240, 255)
        c.drawCircle(x, y, r, fill)
        glowLine(alpha(Pal.CYAN, (180 + 60 * sin(t * 6f)).toInt()), r * 0.04f, r * 0.15f)
        c.drawCircle(x, y, r, line)
        line.clearShadowLayer()
        line.color = Color.argb(160, 255, 255, 255); line.strokeWidth = r * 0.04f
        oval.set(x - r * 0.75f, y - r * 0.75f, x + r * 0.75f, y + r * 0.75f)
        c.drawArc(oval, 200f, 45f, false, line)
    }
}
