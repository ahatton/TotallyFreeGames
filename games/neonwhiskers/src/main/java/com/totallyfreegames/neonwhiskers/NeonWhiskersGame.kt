package com.totallyfreegames.neonwhiskers

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo
import kotlin.math.min

/** Neon Whiskers' launcher card: the cat hopping over a puddle and a plant, snapping up fish. */
object NeonWhiskersGame : GameInfo {
    override val title = "Neon Whiskers"
    override val tagline = "Jump, dash and snack on fish"
    override val accent = Pal.LILAC
    override val activity: Class<out Activity> = NeonWhiskersActivity::class.java

    private val cat = CatCritter()
    private val art = WorldArt()
    private val pose = Pose()
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 3f }

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        c.save()
        c.clipRect(a)
        val s = min(a.width(), a.height())
        val gy = a.top + a.height() * 0.82f
        ground.color = Pal.CYAN
        ground.setShadowLayer(s * 0.03f, 0f, 0f, Pal.CYAN)
        c.drawLine(a.left, gy, a.right, gy, ground)

        // obstacles slide left once per period; the cat jumps over each one
        val period = 1.7f
        val f = (t % period) / period
        val catX = a.left + a.width() * 0.28f
        val startX = a.right + a.width() * 0.1f
        val travel = a.width() * 1.3f
        val ox = startX - f * travel
        val kind = (t / period).toInt() % 2
        if (kind == 0) art.puddle(c, ox, gy, s * 0.3f, s * 0.06f, 0xFF3CC8FF.toInt(), t)
        else art.plant(c, ox, gy, s * 0.13f, s * 0.2f, 0xFF5CFFB0.toInt(), Pal.PINK)

        // jump timed so the cat is at the top as the obstacle passes
        val fCross = (startX - catX) / travel
        val air = 0.3f
        val j = (f - (fCross - air / 2f)) / air
        val jumping = j in 0f..1f
        val lift = if (jumping) 4f * j * (1f - j) * s * 0.38f else 0f

        // fish arc over the obstacle
        for (i in 0 until 3) {
            val fx = ox + (i - 1) * s * 0.18f
            val fy = gy - s * 0.2f - (if (i == 1) s * 0.22f else s * 0.14f)
            val eaten = fx < catX + s * 0.05f
            if (!eaten) art.fish(c, fx, fy, s * 0.12f, i == 1 && kind == 1)
        }

        pose.set(if (jumping) Pose.JUMP else Pose.RUN, if (jumping) Pose.EYES_HAPPY else Pose.EYES_OPEN)
        pose.phase = t * 14f
        pose.t = t
        if (jumping && j < 0.5f) { pose.sx = 0.94f; pose.sy = 1.08f }
        cat.draw(c, catX, gy - lift, s * 0.38f, pose, Looks.glow(0, t), 2)
        c.restore()
    }
}
