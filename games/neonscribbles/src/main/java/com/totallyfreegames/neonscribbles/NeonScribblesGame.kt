package com.totallyfreegames.neonscribbles

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo
import kotlin.math.min
import kotlin.math.sin

/** Neon Scribbles' launcher card: a glowing squiggle draws itself, then a star stamp pops in. */
object NeonScribblesGame : GameInfo {
    override val title = "Neon Scribbles"
    override val tagline = "Draw, colour in and stamp"
    override val accent = 0xFFFF5CC8.toInt()
    override val activity: Class<out Activity> = NeonScribblesActivity::class.java

    private val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val squiggle = Path()
    private val seg = Path()
    private val pm = PathMeasure()
    private val page = RectF()
    private val hsv = floatArrayOf(0f, 0.85f, 1f)

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        page.set(a.left + a.width() * 0.1f, a.top + a.height() * 0.12f, a.right - a.width() * 0.1f, a.bottom - a.height() * 0.12f)
        val rad = min(page.width(), page.height()) * 0.08f
        c.drawRoundRect(page, rad, rad, paper)

        val cycle = 4f
        val u = (t % cycle) / cycle
        val progress = min(1f, u / 0.65f)
        squiggle.rewind()
        val n = 40
        for (i in 0..n) {
            val f = i / n.toFloat()
            val x = page.left + page.width() * (0.1f + 0.62f * f)
            val y = page.centerY() + page.height() * (0.22f * sin(f * 9.5f) + 0.12f * (f - 0.5f))
            if (i == 0) squiggle.moveTo(x, y) else squiggle.lineTo(x, y)
        }
        pm.setPath(squiggle, false)
        seg.rewind()
        pm.getSegment(0f, pm.length * progress, seg, true)
        hsv[0] = (t * 60f) % 360f
        val col = Color.HSVToColor(hsv)
        val w = page.height() * 0.07f
        line.color = col
        line.alpha = 70
        line.strokeWidth = w * 2.4f
        c.drawPath(seg, line)
        line.alpha = 255
        line.strokeWidth = w
        c.drawPath(seg, line)

        if (u > 0.65f) {
            val k = ((u - 0.65f) / 0.08f).coerceAtMost(1f)
            val scale = if (k < 1f) k * 1.2f else 1f
            Stamps.draw(c, Stamps.STAR, page.right - page.width() * 0.15f, page.top + page.height() * 0.3f, page.height() * 0.17f * scale, 0xFFFFD84D.toInt())
        }
    }
}
