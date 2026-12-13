package com.totallyfreegames.glowmirrors

import android.app.Activity
import android.graphics.Canvas
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo

/**
 * Glow Mirrors' launcher card: a little board where one mirror turns, step by step, until the
 * beam bounces into the sleeping crystal and wakes it up.
 */
object GlowMirrorsGame : GameInfo {
    override val title = "Glow Mirrors"
    override val tagline = "Bounce the light"
    override val accent = Palette.CYAN
    override val activity: Class<out Activity> = GlowMirrorsActivity::class.java

    private val level by lazy {
        Level.parse(0, 0, """
            .. .. .. cw ..
            >w .. .. m- ..
            .. .. .. .. ..
        """)
    }
    private const val MIRROR = 8 // cell (3,1)
    private val art = BoardArt()
    private val look = BoardArt.Look()
    private val tracer by lazy { Tracer(level) }
    private val rot by lazy { level.startRot() }
    private val ang = FloatArray(15)
    private val litAge = FloatArray(15) { -1f }
    private val area = RectF()
    private val box = RectF()

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        // positions -, \, |, / one second each, then hold on / (lit) for 2.5 s
        val loop = 5.5f
        val lt = t % loop
        val step = minOf(3, lt.toInt())
        val turn = if (step == 0) 1f else ((lt - step) / Game.TURN_TIME).coerceIn(0f, 1f)
        ang[MIRROR] = if (step == 0) 90f else 90f + (step - 1 + turn) * 45f
        // like the game, the beam moves once the mirror has finished turning
        rot[MIRROR] = (2 + step - (if (turn < 1f) 1 else 0)) % 4
        tracer.trace(rot)
        val crystal = 3
        litAge[crystal] = if (tracer.lit[crystal]) lt - 3f else -1f

        box.set(a)
        box.inset(a.width() * 0.04f, a.height() * 0.06f)
        BoardArt.fit(area, box, level.w, level.h)
        look.t = t
        look.litAge = litAge
        art.draw(c, area, level, ang, tracer, look)
    }
}
