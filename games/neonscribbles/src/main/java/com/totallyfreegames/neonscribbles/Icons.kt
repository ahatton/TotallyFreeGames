package com.totallyfreegames.neonscribbles

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Button icons, drawn in code inside a button's rect. */
object Icons {
    private val r = RectF()

    fun pencil(c: Canvas, b: RectF, tip: Int, fill: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        c.save()
        c.rotate(45f, cx, cy)
        // body
        fill.color = 0xFFFFC94D.toInt()
        r.set(cx - 0.11f * u, cy - 0.3f * u, cx + 0.11f * u, cy + 0.12f * u)
        c.drawRect(r, fill)
        fill.color = 0xFFE0A830.toInt()
        r.set(cx - 0.11f * u, cy - 0.3f * u, cx - 0.04f * u, cy + 0.12f * u)
        c.drawRect(r, fill)
        // rubber end
        fill.color = 0xFFFF8FB8.toInt()
        r.set(cx - 0.11f * u, cy - 0.38f * u, cx + 0.11f * u, cy - 0.3f * u)
        c.drawRoundRect(r, 0.03f * u, 0.03f * u, fill)
        // wood
        fill.color = 0xFFF2D2A0.toInt()
        path.rewind()
        path.moveTo(cx - 0.11f * u, cy + 0.12f * u)
        path.lineTo(cx + 0.11f * u, cy + 0.12f * u)
        path.lineTo(cx, cy + 0.36f * u)
        path.close()
        c.drawPath(path, fill)
        // coloured tip
        fill.color = tip
        path.rewind()
        path.moveTo(cx - 0.045f * u, cy + 0.26f * u)
        path.lineTo(cx + 0.045f * u, cy + 0.26f * u)
        path.lineTo(cx, cy + 0.36f * u)
        path.close()
        c.drawPath(path, fill)
        c.restore()
    }

    fun wand(c: Canvas, b: RectF, line: Paint, fill: Paint, magic: Int) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        line.color = Color.WHITE
        line.strokeWidth = 0.07f * u
        c.drawLine(cx - 0.28f * u, cy + 0.28f * u, cx + 0.05f * u, cy - 0.05f * u, line)
        val starCol = when (magic) {
            MagicType.RAINBOW -> 0xFFFF5CC8.toInt()
            MagicType.SPARKLE -> 0xFFFFD84D.toInt()
            else -> 0xFF19D3FF.toInt()
        }
        Stamps.draw(c, Stamps.STAR, cx + 0.12f * u, cy - 0.12f * u, 0.2f * u, starCol)
        fill.color = 0xFFFFD84D.toInt()
        c.drawCircle(cx + 0.3f * u, cy + 0.12f * u, 0.035f * u, fill)
        c.drawCircle(cx - 0.12f * u, cy - 0.3f * u, 0.03f * u, fill)
    }

    fun bucket(c: Canvas, b: RectF, paint: Int, line: Paint, fill: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        // handle
        line.color = 0xFFB8C6E6.toInt()
        line.strokeWidth = 0.04f * u
        r.set(cx - 0.22f * u, cy - 0.38f * u, cx + 0.16f * u, cy - 0.02f * u)
        c.drawArc(r, 180f, 180f, false, line)
        // pail
        fill.color = 0xFF8FA3C8.toInt()
        path.rewind()
        path.moveTo(cx - 0.27f * u, cy - 0.18f * u)
        path.lineTo(cx + 0.21f * u, cy - 0.18f * u)
        path.lineTo(cx + 0.14f * u, cy + 0.3f * u)
        path.lineTo(cx - 0.2f * u, cy + 0.3f * u)
        path.close()
        c.drawPath(path, fill)
        // paint in the pail and dripping over the edge
        fill.color = paint
        r.set(cx - 0.27f * u, cy - 0.24f * u, cx + 0.21f * u, cy - 0.12f * u)
        c.drawOval(r, fill)
        path.rewind()
        path.moveTo(cx + 0.12f * u, cy - 0.18f * u)
        path.quadTo(cx + 0.3f * u, cy - 0.2f * u, cx + 0.3f * u, cy + 0.08f * u)
        path.quadTo(cx + 0.33f * u, cy + 0.16f * u, cx + 0.27f * u, cy + 0.16f * u)
        path.quadTo(cx + 0.22f * u, cy + 0.16f * u, cx + 0.24f * u, cy + 0.05f * u)
        path.quadTo(cx + 0.22f * u, cy - 0.08f * u, cx + 0.12f * u, cy - 0.12f * u)
        path.close()
        c.drawPath(path, fill)
    }

    fun rubber(c: Canvas, b: RectF, fill: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        c.save()
        c.rotate(-30f, cx, cy)
        fill.color = 0xFFFF8FB8.toInt()
        r.set(cx - 0.3f * u, cy - 0.15f * u, cx + 0.05f * u, cy + 0.15f * u)
        c.drawRoundRect(r, 0.05f * u, 0.05f * u, fill)
        fill.color = 0xFF4D7CFF.toInt()
        r.set(cx, cy - 0.15f * u, cx + 0.3f * u, cy + 0.15f * u)
        c.drawRoundRect(r, 0.05f * u, 0.05f * u, fill)
        c.restore()
    }

    fun undo(c: Canvas, b: RectF, col: Int, line: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        line.color = col
        line.strokeWidth = 0.09f * u
        path.rewind()
        path.moveTo(cx + 0.2f * u, cy + 0.24f * u)
        path.quadTo(cx + 0.3f * u, cy - 0.2f * u, cx - 0.18f * u, cy - 0.12f * u)
        c.drawPath(path, line)
        path.rewind()
        path.moveTo(cx - 0.04f * u, cy - 0.28f * u)
        path.lineTo(cx - 0.2f * u, cy - 0.12f * u)
        path.lineTo(cx - 0.04f * u, cy + 0.03f * u)
        c.drawPath(path, line)
    }

    fun newPage(c: Canvas, b: RectF, col: Int, line: Paint, fill: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        fill.color = Color.WHITE
        path.rewind()
        path.moveTo(cx - 0.2f * u, cy - 0.27f * u)
        path.lineTo(cx + 0.08f * u, cy - 0.27f * u)
        path.lineTo(cx + 0.2f * u, cy - 0.15f * u)
        path.lineTo(cx + 0.2f * u, cy + 0.27f * u)
        path.lineTo(cx - 0.2f * u, cy + 0.27f * u)
        path.close()
        c.drawPath(path, fill)
        line.color = col
        line.strokeWidth = 0.08f * u
        c.drawLine(cx, cy - 0.08f * u, cx, cy + 0.16f * u, line)
        c.drawLine(cx - 0.12f * u, cy + 0.04f * u, cx + 0.12f * u, cy + 0.04f * u, line)
    }

    fun pages(c: Canvas, b: RectF, col: Int, line: Paint, fill: Paint, path: Path) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        fill.color = Color.WHITE
        r.set(cx - 0.27f * u, cy - 0.2f * u, cx + 0.27f * u, cy + 0.2f * u)
        c.drawRoundRect(r, 0.04f * u, 0.04f * u, fill)
        line.color = 0xFF111111.toInt()
        line.strokeWidth = 0.035f * u
        path.rewind()
        path.moveTo(cx - 0.23f * u, cy + 0.15f * u)
        path.lineTo(cx - 0.08f * u, cy - 0.04f * u)
        path.lineTo(cx + 0.02f * u, cy + 0.07f * u)
        path.lineTo(cx + 0.1f * u, cy - 0.01f * u)
        path.lineTo(cx + 0.23f * u, cy + 0.15f * u)
        c.drawPath(path, line)
        fill.color = col
        c.drawCircle(cx + 0.14f * u, cy - 0.1f * u, 0.05f * u, fill)
    }

    fun save(c: Canvas, b: RectF, col: Int, line: Paint, path: Path, busy: Boolean) {
        val u = b.width()
        val cx = b.centerX()
        val cy = b.centerY()
        line.color = if (busy) 0xFF667799.toInt() else col
        line.strokeWidth = 0.08f * u
        c.drawLine(cx, cy - 0.26f * u, cx, cy + 0.06f * u, line)
        path.rewind()
        path.moveTo(cx - 0.13f * u, cy - 0.07f * u)
        path.lineTo(cx, cy + 0.07f * u)
        path.lineTo(cx + 0.13f * u, cy - 0.07f * u)
        c.drawPath(path, line)
        path.rewind()
        path.moveTo(cx - 0.25f * u, cy + 0.04f * u)
        path.lineTo(cx - 0.25f * u, cy + 0.24f * u)
        path.lineTo(cx + 0.25f * u, cy + 0.24f * u)
        path.lineTo(cx + 0.25f * u, cy + 0.04f * u)
        c.drawPath(path, line)
    }

    fun sound(c: Canvas, b: RectF, col: Int, line: Paint, fill: Paint, path: Path, on: Boolean) {
        val u = b.width()
        val cx = b.centerX() - 0.06f * u
        val cy = b.centerY()
        fill.color = col
        path.rewind()
        path.moveTo(cx - 0.2f * u, cy - 0.08f * u)
        path.lineTo(cx - 0.08f * u, cy - 0.08f * u)
        path.lineTo(cx + 0.06f * u, cy - 0.2f * u)
        path.lineTo(cx + 0.06f * u, cy + 0.2f * u)
        path.lineTo(cx - 0.08f * u, cy + 0.08f * u)
        path.lineTo(cx - 0.2f * u, cy + 0.08f * u)
        path.close()
        c.drawPath(path, fill)
        line.color = col
        line.strokeWidth = 0.05f * u
        if (on) {
            r.set(cx - 0.02f * u, cy - 0.14f * u, cx + 0.22f * u, cy + 0.14f * u)
            c.drawArc(r, -50f, 100f, false, line)
            r.set(cx - 0.08f * u, cy - 0.25f * u, cx + 0.32f * u, cy + 0.25f * u)
            c.drawArc(r, -50f, 100f, false, line)
        } else {
            c.drawLine(cx + 0.13f * u, cy - 0.1f * u, cx + 0.3f * u, cy + 0.1f * u, line)
            c.drawLine(cx + 0.13f * u, cy + 0.1f * u, cx + 0.3f * u, cy - 0.1f * u, line)
        }
    }

    fun cross(c: Canvas, b: RectF, col: Int, line: Paint) {
        val u = b.width()
        line.color = col
        line.strokeWidth = 0.1f * u
        val d = 0.18f * u
        c.drawLine(b.centerX() - d, b.centerY() - d, b.centerX() + d, b.centerY() + d, line)
        c.drawLine(b.centerX() - d, b.centerY() + d, b.centerX() + d, b.centerY() - d, line)
    }

    fun tick(c: Canvas, b: RectF, col: Int, line: Paint, path: Path) {
        val u = b.width()
        line.color = col
        line.strokeWidth = 0.1f * u
        path.rewind()
        path.moveTo(b.centerX() - 0.22f * u, b.centerY() + 0.01f * u)
        path.lineTo(b.centerX() - 0.06f * u, b.centerY() + 0.17f * u)
        path.lineTo(b.centerX() + 0.24f * u, b.centerY() - 0.16f * u)
        c.drawPath(path, line)
    }
}
