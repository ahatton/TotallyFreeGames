package com.totallyfreegames.neonlinks

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Draws a board in the chosen look ("tinted trail"): squares a line passes through get a soft
 * tint, a neon line runs through their centres, and nodes are glowing dots with faces.
 * Used by the play screen and by the launcher card preview.
 */
class BoardArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    /**
     * @param paths each colour's cells in order; [owner] is the colour on each cell or -1.
     * @param joined whether each colour is joined; [joinAge] seconds since it was joined (bounce).
     * @param active colour being drawn, its node's eyes look at ([lookX], [lookY]).
     * @param flash 0..1 white flash over the whole board when solved.
     */
    fun draw(
        c: Canvas, area: RectF, n: Int, node: IntArray, paths: Array<out List<Int>>, owner: IntArray,
        theme: Theme, t: Float, joined: BooleanArray, joinAge: FloatArray,
        active: Int = -1, lookX: Float = 0f, lookY: Float = 0f, flash: Float = 0f, shimmer: Float = -1f
    ) {
        val cs = area.width() / n
        val cols = theme.colours

        // board panel
        fill.color = blend(theme.bg, Color.WHITE, 0.04f)
        c.drawRoundRect(area, cs * 0.18f, cs * 0.18f, fill)

        // tints
        for (i in owner.indices) {
            val o = owner[i]
            if (o < 0) continue
            val x = area.left + (i % n) * cs; val y = area.top + (i / n) * cs
            fill.color = withAlpha(cols[o], if (o == active) 0x48 else 0x36)
            c.drawRect(x, y, x + cs, y + cs, fill)
        }

        // grid
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = theme.grid
        stroke.strokeWidth = maxOf(1f, cs * 0.025f)
        for (k in 0..n) {
            val x = area.left + k * cs
            c.drawLine(x, area.top, x, area.bottom, stroke)
            val y = area.top + k * cs
            c.drawLine(area.left, y, area.right, y, stroke)
        }
        stroke.strokeCap = Paint.Cap.ROUND

        // lines: soft halo, bright core, thin white shine
        for (col in paths.indices) {
            val p = paths[col]
            if (p.size < 2) continue
            path.reset()
            for ((k, cell) in p.withIndex()) {
                val x = area.left + (cell % n + 0.5f) * cs
                val y = area.top + (cell / n + 0.5f) * cs
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val base = cols[col]
            stroke.color = withAlpha(base, 0x50)
            stroke.strokeWidth = cs * 0.46f
            c.drawPath(path, stroke)
            stroke.color = if (col == active) blend(base, Color.WHITE, 0.25f) else blend(base, Color.WHITE, 0.12f)
            stroke.strokeWidth = cs * 0.27f
            c.drawPath(path, stroke)
            stroke.color = withAlpha(Color.WHITE, 0x70)
            stroke.strokeWidth = cs * 0.07f
            c.drawPath(path, stroke)
        }

        // shimmer: a bright dot running along every line after solving
        if (shimmer in 0f..1f) {
            for (col in paths.indices) {
                val p = paths[col]
                if (p.size < 2) continue
                val f = shimmer * (p.size - 1)
                val k = f.toInt().coerceAtMost(p.size - 2)
                val u = f - k
                val ax = (p[k] % n + 0.5f); val ay = (p[k] / n + 0.5f)
                val bx = (p[k + 1] % n + 0.5f); val by = (p[k + 1] / n + 0.5f)
                val x = area.left + (ax + (bx - ax) * u) * cs
                val y = area.top + (ay + (by - ay) * u) * cs
                fill.color = withAlpha(Color.WHITE, 0x60)
                c.drawCircle(x, y, cs * 0.28f, fill)
                fill.color = Color.WHITE
                c.drawCircle(x, y, cs * 0.14f, fill)
            }
        }

        // nodes
        for (i in node.indices) {
            val col = node[i]
            if (col < 0) continue
            val cx = area.left + (i % n + 0.5f) * cs
            val cy = area.top + (i / n + 0.5f) * cs
            val age = joinAge[col]
            var scale = 1f
            if (age in 0f..0.6f) scale += 0.25f * sin(age / 0.6f * Math.PI.toFloat()) * (1f - age / 0.6f)
            if (col == active) scale += 0.06f * sin(t * 9f)
            drawNode(c, cx, cy, cs, cols[col], scale, joined[col], col, t, col == active, lookX, lookY)
        }

        if (flash > 0f) {
            fill.color = withAlpha(Color.WHITE, (flash * 150).toInt().coerceIn(0, 255))
            c.drawRoundRect(area, cs * 0.18f, cs * 0.18f, fill)
        }
    }

    private fun drawNode(
        c: Canvas, cx: Float, cy: Float, cs: Float, color: Int, scale: Float, happy: Boolean,
        seed: Int, t: Float, looking: Boolean, lookX: Float, lookY: Float
    ) {
        val r = cs * 0.31f * scale
        fill.color = withAlpha(color, 0x55)
        c.drawCircle(cx, cy, r * 1.25f, fill)
        fill.color = withAlpha(color, 0x30)
        c.drawCircle(cx, cy, r * 1.5f, fill)
        fill.color = blend(color, Color.WHITE, 0.2f)
        c.drawCircle(cx, cy, r, fill)
        // little shine
        fill.color = withAlpha(Color.WHITE, 0x80)
        c.drawCircle(cx - r * 0.42f, cy - r * 0.45f, r * 0.18f, fill)

        val face = Color.rgb(16, 20, 44)
        // eyes look toward the finger while this colour is being drawn
        var ex = 0f; var ey = 0f
        if (looking) {
            val dx = lookX - cx; val dy = lookY - cy
            val d = hypot(dx, dy)
            if (d > 1f) { ex = dx / d * r * 0.12f; ey = dy / d * r * 0.12f }
        }
        // blink now and then (each colour on its own timer)
        val phase = (t + seed * 1.37f) % (3.2f + seed * 0.41f)
        val blink = phase < 0.12f
        val eyeY = cy - r * 0.15f
        val eyeDx = r * 0.36f
        if (blink) {
            stroke.color = face; stroke.strokeWidth = r * 0.12f
            c.drawLine(cx - eyeDx - r * 0.12f, eyeY, cx - eyeDx + r * 0.12f, eyeY, stroke)
            c.drawLine(cx + eyeDx - r * 0.12f, eyeY, cx + eyeDx + r * 0.12f, eyeY, stroke)
        } else {
            fill.color = face
            c.drawCircle(cx - eyeDx + ex, eyeY + ey, r * 0.15f, fill)
            c.drawCircle(cx + eyeDx + ex, eyeY + ey, r * 0.15f, fill)
        }
        stroke.color = face
        stroke.strokeWidth = r * 0.12f
        val my = cy + r * 0.32f
        if (happy) {
            rect.set(cx - r * 0.38f, my - r * 0.38f, cx + r * 0.38f, my + r * 0.2f)
            c.drawArc(rect, 20f, 140f, false, stroke)
        } else {
            c.drawLine(cx - r * 0.2f, my, cx + r * 0.2f, my, stroke)
        }
    }

    companion object {
        fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)

        fun blend(a: Int, b: Int, f: Float): Int {
            val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt()
            val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt()
            val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt()
            return Color.argb(Color.alpha(a), r, g, bl)
        }
    }
}
