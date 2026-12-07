package com.totallyfreegames.neonracers

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo
import kotlin.math.min
import kotlin.math.sin

/** Neon Racers' launcher card: the bubble car zooming down a winding neon road, past stars. */
object NeonRacersGame : GameInfo {
    override val title = "Neon Racers"
    override val tagline = "Race the clock, upgrade your ride"
    override val accent = Pal.ORANGE
    override val activity: Class<out Activity> = NeonRacersActivity::class.java

    private val art = VehicleArt()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val roadArt = Road()

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        c.save()
        c.clipRect(a)
        val w = a.width(); val h = a.height()
        val hz = a.top + h * 0.42f
        fill.color = 0xFF1A0E40.toInt()
        c.drawRect(a.left, a.top, a.right, hz, fill)
        fill.color = 0xFF0C1232.toInt()
        c.drawRect(a.left, hz, a.right, a.bottom, fill)
        // skyline
        for (i in 0 until 9) {
            val bx = a.left + w * (i / 9f)
            val bh = h * (0.06f + hash01(i, 4) * 0.14f)
            fill.color = 0xFF2A1660.toInt()
            c.drawRect(bx + 2f, hz - bh, bx + w / 9f - 2f, hz, fill)
        }
        // a road that sways left and right
        val bend = sin(t * 0.9f) * w * 0.18f
        val n = 24
        for (i in n - 1 downTo 0) {
            val f0 = i / n.toFloat(); val f1 = (i + 1) / n.toFloat()
            // perspective: y goes from the bottom (f=0) to the horizon (f=1)
            val p0 = 1f / (1f + f0 * 6f); val p1 = 1f / (1f + f1 * 6f)
            val y0 = hz + (a.bottom - hz) * p0; val y1 = hz + (a.bottom - hz) * p1
            val c0 = a.centerX() + bend * f0 * f0; val c1 = a.centerX() + bend * f1 * f1
            val w0 = w * 0.55f * p0; val w1 = w * 0.55f * p1
            val alt = ((i + (t * 12f).toInt()) / 2) % 2 == 0
            fill.color = if (alt) 0xFF1C1C44.toInt() else 0xFF22224E.toInt()
            path.reset(); path.moveTo(c0 - w0, y0); path.lineTo(c0 + w0, y0); path.lineTo(c1 + w1, y1); path.lineTo(c1 - w1, y1); path.close()
            c.drawPath(path, fill)
            line.strokeWidth = 3f * p0 + 1f
            line.color = Pal.PINK; c.drawLine(c0 - w0, y0, c1 - w1, y1, line)
            line.color = Pal.CYAN; c.drawLine(c0 + w0, y0, c1 + w1, y1, line)
            if (alt) {
                line.color = 0xCCFFFFFF.toInt(); line.strokeWidth = 2f * p0 + 0.5f
                c.drawLine(c0, y0, c1, y1, line)
            }
        }
        // a star coming up the road
        val sf = 1f - ((t * 0.7f) % 1f)
        val sp = 1f / (1f + sf * 6f)
        val sy = hz + (a.bottom - hz) * sp
        val sx = a.centerX() + bend * sf * sf + w * 0.2f * sp
        if (sf > 0.12f) roadArt.star(c, sx, sy - h * 0.12f * sp, min(w, h) * 0.22f * sp, t)
        val s = min(w * 0.38f, h * 0.55f)
        art.draw(c, Vehicles.BUBBLE, a.centerX(), a.bottom - h * 0.06f, s, Paints.COLORS[0], 0, -sin(t * 0.9f + 0.6f) * 0.7f, t)
        c.restore()
    }
}
