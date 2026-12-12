package com.totallyfreegames.neonplop

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo
import kotlin.math.min
import kotlin.math.sin

/** Neon Plop's launcher card: a neon poop arcs across the bathroom into the toilet. PLOP! */
object NeonPlopGame : GameInfo {
    override val title = "Neon Plop"
    override val tagline = "Fling the poop in the loo!"
    override val accent = PoopArt.ORANGE
    override val activity: Class<out Activity> = NeonPlopActivity::class.java

    private val art = PoopArt()
    private val world = World(Level(950f), false)
    private val cfg = PalConfig()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        c.save()
        c.clipRect(a)
        // show the part of the bathroom from x = 230 to 1170, floor near the bottom
        val vx0 = 230f; val vx1 = 1170f
        val vy0 = 250f; val vy1 = 690f
        val s = min(a.width() / (vx1 - vx0), a.height() / (vy1 - vy0))
        val ox = a.centerX() - (vx0 + vx1) / 2f * s
        val oy = a.bottom - vy1 * s
        line.color = PoopArt.CYAN
        line.strokeWidth = 2.5f
        line.setShadowLayer(6f, 0f, 0f, PoopArt.CYAN)
        val fy = oy + World.FLOOR * s
        c.drawLine(a.left, fy, a.right, fy, line)
        line.clearShadowLayer()

        c.translate(ox, oy)
        c.scale(s, s)
        // 1.3 s flight, then 1.2 s of plop
        val loop = 2.5f
        val p = t % loop
        val flight = 1.3f
        val sx = 330f; val sy = 560f
        val ex = world.tx; val ey = world.rimY + 10f
        val splash = if (p > flight) (1f - (p - flight) / 1.2f) else 0f
        art.toilet(c, world, PoopArt.CYAN, t, splash, 0f)
        if (p < flight) {
            val f = p / flight
            val x = sx + (ex - sx) * f
            val y = sy + (ey - sy) * f - sin(f * Math.PI.toFloat()) * 260f
            art.poop(c, x, y, 40f, cfg, t, PoopArt.FACE_SCARED, 1f, if (f < 0.5f) -1f else 1f, tilt = 20f * (0.5f - f) * -2f)
        } else {
            val age = p - flight
            val pop = if (age < 0.2f) 0.5f + age / 0.2f * 0.7f else 1.2f - min(0.2f, (age - 0.2f))
            text.textSize = 110f * pop
            text.color = PoopArt.YELLOW
            text.setShadowLayer(30f, 0f, 0f, PoopArt.YELLOW)
            c.drawText("PLOP!", ex, world.rimY - 120f, text)
            text.clearShadowLayer()
        }
        c.restore()
    }
}
