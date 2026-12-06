package com.totallyfreegames.launcher

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.totallyfreegames.neonnoodle.NeonNoodleActivity
import kotlin.math.min
import kotlin.math.sin

/** One playable game shown on the launcher. */
class GameEntry(
    val title: String,
    val tagline: String,
    val accent: Int,
    val activity: Class<out Activity>,
    /** Draws an animated preview into [area]; [t] is seconds since the launcher opened. */
    val preview: (Canvas, RectF, Float) -> Unit
)

/**
 * Every game in the app. To add a game: put its code in its own package
 * (e.g. com.totallyfreegames.mygame), give it an Activity, register the Activity in
 * AndroidManifest.xml, and add an entry here.
 */
object GameCatalog {
    val games: List<GameEntry> = listOf(
        GameEntry(
            title = "Neon Noodle",
            tagline = "Eat, grow, and bite other snakes",
            accent = 0xFF3DFF9E.toInt(),
            activity = NeonNoodleActivity::class.java,
            preview = ::drawNeonNoodlePreview
        )
    )

    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val segFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(4, 20, 12) }
    private val segRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbColors = intArrayOf(
        0xFFFF3DF0.toInt(), 0xFFFFD23D.toInt(), 0xFF3DD8FF.toInt(), 0xFFFF7A3D.toInt(), 0xFFB06BFF.toInt()
    )

    private fun drawNeonNoodlePreview(c: Canvas, a: RectF, t: Float) {
        val s = min(a.width(), a.height())
        // orbs
        for (i in 0 until 9) {
            val ox = a.left + a.width() * ((i * 0.37f + 0.1f) % 1f)
            val oy = a.top + a.height() * ((i * 0.61f + 0.15f) % 1f)
            val pulse = 1f + 0.25f * sin(t * 3f + i)
            orbPaint.color = orbColors[i % orbColors.size]
            orbPaint.alpha = 60
            c.drawCircle(ox, oy, s * 0.035f * pulse * 2f, orbPaint)
            orbPaint.alpha = 255
            c.drawCircle(ox, oy, s * 0.018f * pulse, orbPaint)
        }
        // snake
        val r = s * 0.06f
        segRim.strokeWidth = r * 0.3f
        val n = 16
        var hx = 0f
        var hy = 0f
        var px = 0f
        var py = 0f
        for (k in n - 1 downTo 0) {
            val u = t * 1.6f - k * 0.18f
            val x = a.centerX() + a.width() * 0.32f * sin(u * 0.7f)
            val y = a.centerY() + a.height() * 0.28f * sin(u * 1.4f)
            segRim.color = if (k % 3 == 0) 0xFFB6FF3D.toInt() else 0xFF3DFF9E.toInt()
            segRim.setShadowLayer(r * 0.6f, 0f, 0f, segRim.color)
            val rr = if (k == 0) r * 1.15f else r
            c.drawCircle(x, y, rr, segFill)
            c.drawCircle(x, y, rr, segRim)
            if (k == 1) { px = x; py = y }
            if (k == 0) { hx = x; hy = y }
        }
        val ang = kotlin.math.atan2(hy - py, hx - px)
        for (side in 0..1) {
            val ea = ang + (side * 2 - 1) * 0.6f
            val ex = hx + kotlin.math.cos(ea) * r * 0.55f
            val ey = hy + kotlin.math.sin(ea) * r * 0.55f
            eyePaint.color = Color.WHITE
            c.drawCircle(ex, ey, r * 0.36f, eyePaint)
            eyePaint.color = Color.BLACK
            c.drawCircle(ex + kotlin.math.cos(ang) * r * 0.14f, ey + kotlin.math.sin(ang) * r * 0.14f, r * 0.18f, eyePaint)
        }
    }
}
