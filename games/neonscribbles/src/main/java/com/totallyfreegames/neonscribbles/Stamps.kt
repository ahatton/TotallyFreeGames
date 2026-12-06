package com.totallyfreegames.neonscribbles

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * The stamps, drawn in code in a unit box (radius about 1) and scaled to size. Most use the chosen
 * colour with a dark outline; the rainbow keeps its own colours.
 */
object Stamps {
    const val STAR = 0
    const val HEART = 1
    const val SMILEY = 2
    const val FLOWER = 3
    const val SUN = 4
    const val CAT = 5
    const val FISH = 6
    const val ROCKET = 7
    const val BUTTERFLY = 8
    const val RAINBOW = 9
    const val DINO = 10
    const val CAR = 11
    const val COUNT = 12

    private const val OUT = 0xFF222233.toInt()
    private const val YELLOW = 0xFFFFD84D.toInt()
    private const val ORANGE = 0xFFFF8C1A.toInt()
    private const val SKY = 0xFFBFEFFF.toInt()
    private const val PINK = 0xFFFF8FB8.toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val band = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val tmp = Path()
    private val rect = RectF()

    fun draw(c: Canvas, kind: Int, x: Float, y: Float, size: Float, color: Int) {
        c.save()
        c.translate(x, y)
        c.scale(size, size)
        ink.color = OUT
        ink.strokeWidth = 0.07f
        when (kind) {
            STAR -> star(c, color)
            HEART -> heart(c, color)
            SMILEY -> smiley(c, color)
            FLOWER -> flower(c, color)
            SUN -> sun(c, color)
            CAT -> cat(c, color)
            FISH -> fish(c, color)
            ROCKET -> rocket(c, color)
            BUTTERFLY -> butterfly(c, color)
            RAINBOW -> rainbow(c)
            DINO -> dino(c, color)
            CAR -> car(c, color)
        }
        c.restore()
    }

    // ---- helpers ----

    private fun shape(c: Canvas, color: Int) {
        fill.color = color
        c.drawPath(path, fill)
        c.drawPath(path, ink)
    }

    private fun circ(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
        c.drawCircle(x, y, r, ink)
    }

    private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        rect.set(l, t, r, b)
        fill.color = color
        c.drawOval(rect, fill)
        c.drawOval(rect, ink)
    }

    private fun dot(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = OUT
        c.drawCircle(x, y, r, fill)
    }

    private fun smile(c: Canvas, cx: Float, cy: Float, r: Float) {
        rect.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rect, 20f, 140f, false, ink)
    }

    private fun poly(p: Path, vararg v: Float) {
        p.moveTo(v[0], v[1])
        var i = 2
        while (i < v.size) {
            p.lineTo(v[i], v[i + 1])
            i += 2
        }
        p.close()
    }

    private fun union(add: Path.() -> Unit) {
        tmp.rewind()
        tmp.add()
        path.op(tmp, Path.Op.UNION)
    }

    // ---- stamps ----

    private fun star(c: Canvas, color: Int) {
        path.rewind()
        path.addPath(Brushes.unitStar)
        shape(c, color)
    }

    private fun heart(c: Canvas, color: Int) {
        path.rewind()
        path.moveTo(0f, 0.85f)
        path.cubicTo(-1.3f, 0f, -0.75f, -1.05f, 0f, -0.45f)
        path.cubicTo(0.75f, -1.05f, 1.3f, 0f, 0f, 0.85f)
        path.close()
        shape(c, color)
    }

    private fun smiley(c: Canvas, color: Int) {
        circ(c, 0f, 0f, 0.95f, color)
        dot(c, -0.33f, -0.25f, 0.12f)
        dot(c, 0.33f, -0.25f, 0.12f)
        smile(c, 0f, 0.02f, 0.52f)
    }

    private fun flower(c: Canvas, color: Int) {
        for (i in 0 until 6) {
            val a = i * Math.PI / 3
            circ(c, (cos(a) * 0.55).toFloat(), (sin(a) * 0.55).toFloat(), 0.4f, color)
        }
        val centre = if (color == Ink.COLORS[2] || color == Ink.COLORS[1]) 0xFFFF5CC8.toInt() else YELLOW
        circ(c, 0f, 0f, 0.38f, centre)
    }

    private fun sun(c: Canvas, color: Int) {
        path.rewind()
        for (i in 0 until 8) {
            val a = i * Math.PI / 4
            val tipX = (cos(a) * 1.0).toFloat()
            val tipY = (sin(a) * 1.0).toFloat()
            val bx1 = (cos(a - 0.22) * 0.6).toFloat()
            val by1 = (sin(a - 0.22) * 0.6).toFloat()
            val bx2 = (cos(a + 0.22) * 0.6).toFloat()
            val by2 = (sin(a + 0.22) * 0.6).toFloat()
            poly(path, bx1, by1, tipX, tipY, bx2, by2)
        }
        shape(c, color)
        circ(c, 0f, 0f, 0.62f, color)
        dot(c, -0.2f, -0.12f, 0.08f)
        dot(c, 0.2f, -0.12f, 0.08f)
        smile(c, 0f, 0.02f, 0.3f)
    }

    private fun cat(c: Canvas, color: Int) {
        path.rewind()
        path.addCircle(0f, 0.1f, 0.78f, Path.Direction.CW)
        union { poly(this, -0.78f, -0.1f, -0.62f, -0.95f, -0.1f, -0.6f) }
        union { poly(this, 0.78f, -0.1f, 0.62f, -0.95f, 0.1f, -0.6f) }
        shape(c, color)
        dot(c, -0.28f, -0.02f, 0.1f)
        dot(c, 0.28f, -0.02f, 0.1f)
        path.rewind()
        poly(path, -0.09f, 0.18f, 0.09f, 0.18f, 0f, 0.29f)
        fill.color = PINK
        c.drawPath(path, fill)
        ink.strokeWidth = 0.04f
        c.drawLine(-0.25f, 0.28f, -0.75f, 0.2f, ink)
        c.drawLine(-0.25f, 0.36f, -0.75f, 0.42f, ink)
        c.drawLine(0.25f, 0.28f, 0.75f, 0.2f, ink)
        c.drawLine(0.25f, 0.36f, 0.75f, 0.42f, ink)
        ink.strokeWidth = 0.07f
    }

    private fun fish(c: Canvas, color: Int) {
        path.rewind()
        rect.set(-0.95f, -0.55f, 0.6f, 0.55f)
        path.addOval(rect, Path.Direction.CW)
        union { poly(this, 0.45f, 0f, 1.0f, -0.55f, 1.0f, 0.55f) }
        shape(c, color)
        circ(c, -0.5f, -0.12f, 0.17f, 0xFFFFFFFF.toInt())
        dot(c, -0.53f, -0.12f, 0.08f)
        path.rewind()
        poly(path, -0.05f, 0.05f, 0.25f, 0.3f, -0.05f, 0.35f)
        shape(c, Ink.darker(color, 0.8f))
        smile(c, -0.72f, 0.05f, 0.14f)
    }

    private fun rocket(c: Canvas, color: Int) {
        // flame
        path.rewind()
        poly(path, -0.25f, 0.5f, 0f, 1.0f, 0.25f, 0.5f)
        shape(c, ORANGE)
        path.rewind()
        poly(path, -0.12f, 0.5f, 0f, 0.78f, 0.12f, 0.5f)
        shape(c, YELLOW)
        // fins
        val finCol = Ink.darker(color, 0.7f)
        path.rewind()
        poly(path, -0.33f, 0.05f, -0.72f, 0.62f, -0.34f, 0.52f)
        shape(c, finCol)
        path.rewind()
        poly(path, 0.33f, 0.05f, 0.72f, 0.62f, 0.34f, 0.52f)
        shape(c, finCol)
        // body
        path.rewind()
        path.moveTo(0f, -1f)
        path.quadTo(0.48f, -0.55f, 0.38f, 0.55f)
        path.lineTo(-0.38f, 0.55f)
        path.quadTo(-0.48f, -0.55f, 0f, -1f)
        path.close()
        shape(c, color)
        circ(c, 0f, -0.25f, 0.2f, SKY)
    }

    private fun butterfly(c: Canvas, color: Int) {
        val light = Ink.lighter(color, 0.4f)
        ink.strokeWidth = 0.05f
        c.drawLine(-0.05f, -0.6f, -0.3f, -0.95f, ink)
        c.drawLine(0.05f, -0.6f, 0.3f, -0.95f, ink)
        ink.strokeWidth = 0.07f
        oval(c, -0.98f, -0.85f, -0.05f, 0.12f, color)
        oval(c, 0.05f, -0.85f, 0.98f, 0.12f, color)
        oval(c, -0.78f, -0.02f, -0.05f, 0.75f, light)
        oval(c, 0.05f, -0.02f, 0.78f, 0.75f, light)
        circ(c, -0.5f, -0.38f, 0.16f, light)
        circ(c, 0.5f, -0.38f, 0.16f, light)
        fill.color = OUT
        rect.set(-0.1f, -0.65f, 0.1f, 0.75f)
        c.drawOval(rect, fill)
    }

    private fun rainbow(c: Canvas) {
        val cols = intArrayOf(
            0xFFFF2D2D.toInt(), ORANGE, YELLOW, 0xFF2ECC40.toInt(), 0xFF2F6BFF.toInt(), 0xFF9B3DFF.toInt()
        )
        band.strokeWidth = 0.13f
        val cy = 0.4f
        for (i in cols.indices) {
            val r = 0.95f - i * 0.12f
            band.color = cols[i]
            rect.set(-r, cy - r, r, cy + r)
            c.drawArc(rect, 180f, 180f, false, band)
        }
        // outline the outer and inner edges
        ink.strokeWidth = 0.04f
        rect.set(-1.02f, cy - 1.02f, 1.02f, cy + 1.02f)
        c.drawArc(rect, 180f, 180f, false, ink)
        rect.set(-0.28f, cy - 0.28f, 0.28f, cy + 0.28f)
        c.drawArc(rect, 180f, 180f, false, ink)
        ink.strokeWidth = 0.07f
        // clouds at the ends
        for (sx in floatArrayOf(-0.65f, 0.65f)) {
            path.rewind()
            path.addCircle(sx - 0.18f, cy + 0.05f, 0.18f, Path.Direction.CW)
            union { addCircle(sx + 0.05f, cy - 0.05f, 0.24f, Path.Direction.CW) }
            union { addCircle(sx + 0.25f, cy + 0.07f, 0.16f, Path.Direction.CW) }
            shape(c, 0xFFFFFFFF.toInt())
        }
    }

    private fun dino(c: Canvas, color: Int) {
        // spikes behind the body
        path.rewind()
        poly(path, -0.45f, -0.15f, -0.33f, -0.48f, -0.18f, -0.22f)
        poly(path, -0.15f, -0.24f, 0f, -0.58f, 0.13f, -0.24f)
        shape(c, Ink.darker(color, 0.75f))
        path.rewind()
        rect.set(-0.65f, -0.3f, 0.45f, 0.45f)
        path.addOval(rect, Path.Direction.CW)
        union { poly(this, -0.55f, 0f, -1.0f, 0.4f, -0.5f, 0.3f) } // tail
        union { poly(this, 0.15f, -0.1f, 0.5f, -0.75f, 0.68f, -0.68f, 0.38f, 0.05f) } // neck
        union {
            rect.set(0.38f, -0.95f, 0.98f, -0.55f)
            addOval(rect, Path.Direction.CW)
        }
        union {
            rect.set(-0.42f, 0.3f, -0.22f, 0.85f)
            addRoundRect(rect, 0.06f, 0.06f, Path.Direction.CW)
        }
        union {
            rect.set(0.08f, 0.3f, 0.28f, 0.85f)
            addRoundRect(rect, 0.06f, 0.06f, Path.Direction.CW)
        }
        shape(c, color)
        dot(c, 0.72f, -0.8f, 0.06f)
        smile(c, 0.82f, -0.82f, 0.12f)
    }

    private fun car(c: Canvas, color: Int) {
        path.rewind()
        rect.set(-0.98f, -0.15f, 0.98f, 0.38f)
        path.addRoundRect(rect, 0.15f, 0.15f, Path.Direction.CW)
        union { poly(this, -0.55f, -0.12f, -0.32f, -0.6f, 0.38f, -0.6f, 0.62f, -0.12f) }
        shape(c, color)
        path.rewind()
        poly(path, -0.42f, -0.15f, -0.27f, -0.48f, -0.04f, -0.48f, -0.04f, -0.15f)
        poly(path, 0.06f, -0.15f, 0.06f, -0.48f, 0.32f, -0.48f, 0.48f, -0.15f)
        shape(c, SKY)
        circ(c, -0.52f, 0.4f, 0.24f, 0xFF333344.toInt())
        circ(c, 0.52f, 0.4f, 0.24f, 0xFF333344.toInt())
        fill.color = 0xFFCCCCDD.toInt()
        c.drawCircle(-0.52f, 0.4f, 0.09f, fill)
        c.drawCircle(0.52f, 0.4f, 0.09f, fill)
        circ(c, 0.88f, 0.02f, 0.07f, YELLOW)
    }
}
