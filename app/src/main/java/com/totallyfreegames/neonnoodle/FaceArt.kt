package com.totallyfreegames.neonnoodle

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws snake faces (eyes + hats) and trail shapes as vector paths.
 * Faces are drawn in a local frame: origin at the head centre, +x = direction of travel,
 * +y = the snake's right side, 1 unit = head radius.
 */
class FaceArt {
    companion object {
        const val HAT_SCALE = 1.35f
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val tmp = RectF()

    private val crown = Path().apply {
        moveTo(-0.6f, -0.55f); lineTo(-0.6f, 0.55f); lineTo(0.05f, 0.55f); lineTo(-0.2f, 0.28f)
        lineTo(0.12f, 0f); lineTo(-0.2f, -0.28f); lineTo(0.05f, -0.55f); close()
    }
    private val partyHat = Path().apply { moveTo(-0.25f, -0.42f); lineTo(-1.35f, 0f); lineTo(-0.25f, 0.42f); close() }
    private val catEar = Path().apply { moveTo(0.0f, 0.45f); lineTo(-0.6f, 0.38f); lineTo(-0.42f, 1.02f); close() }
    private val catInner = Path().apply { moveTo(-0.1f, 0.52f); lineTo(-0.48f, 0.47f); lineTo(-0.38f, 0.86f); close() }
    private val horn = Path().apply {
        moveTo(0.15f, 0.5f); quadTo(0.25f, 1.05f, 0.7f, 1.18f); quadTo(0.38f, 0.82f, -0.2f, 0.62f); close()
    }
    private val uniHorn = Path().apply { moveTo(0.62f, -0.17f); lineTo(1.7f, 0f); lineTo(0.62f, 0.17f); close() }
    private val bowWing = Path().apply { moveTo(-0.62f, 0f); lineTo(-0.95f, 0.58f); lineTo(-0.3f, 0.58f); close() }
    val heart = Path().apply {
        moveTo(0f, 0.4f)
        cubicTo(-0.95f, -0.2f, -0.4f, -0.9f, 0f, -0.35f)
        cubicTo(0.4f, -0.9f, 0.95f, -0.2f, 0f, 0.4f); close()
    }
    val star = Path().apply {
        for (i in 0 until 10) {
            val a = -PI_F / 2f + i * PI_F / 5f
            val r = if (i % 2 == 0) 0.55f else 0.23f
            if (i == 0) moveTo(cos(a) * r, sin(a) * r) else lineTo(cos(a) * r, sin(a) * r)
        }
        close()
    }
    val sparkle = Path().apply {
        moveTo(0f, -0.55f); lineTo(0.12f, -0.12f); lineTo(0.55f, 0f); lineTo(0.12f, 0.12f)
        lineTo(0f, 0.55f); lineTo(-0.12f, 0.12f); lineTo(-0.55f, 0f); lineTo(-0.12f, -0.12f); close()
    }

    /** Draws eyes and hat on a head at (hx, hy) with radius hr. [main] tints cat ears and brows. */
    fun drawFace(
        c: Canvas, hx: Float, hy: Float, angle: Float, look: Float, hr: Float,
        eyes: Int, hat: Int, main: Int, t: Float, alpha: Int = 255
    ) {
        current = c
        c.save()
        c.translate(hx, hy)
        c.rotate(Math.toDegrees(angle.toDouble()).toFloat())
        c.scale(hr, hr)
        // Hats are drawn bigger than life so they read at small sizes, and pushed back off the eyes.
        val back = when (hat) {
            SkinOpt.H_CROWN -> -0.45f
            SkinOpt.H_PARTY -> -0.15f
            SkinOpt.H_BOW -> -0.2f
            SkinOpt.H_CAT -> -0.2f
            else -> 0f
        }
        c.save()
        c.translate(back, 0f)
        c.scale(HAT_SCALE, HAT_SCALE)
        when (hat) {
            SkinOpt.H_CROWN -> drawCrown(alpha)
            SkinOpt.H_PARTY -> drawParty(alpha)
            SkinOpt.H_CAT -> drawCat(main, alpha)
            SkinOpt.H_HORNS -> drawHorns(alpha)
            SkinOpt.H_BOW -> drawBow(alpha)
        }
        c.restore()
        val shades = hat == SkinOpt.H_SHADES
        if (!shades) drawEyes(c, eyes, wrapAngle(look - angle), main, t, alpha) else drawShades(alpha)
        c.save()
        c.scale(HAT_SCALE, HAT_SCALE)
        when (hat) {
            SkinOpt.H_UNICORN -> drawUnicorn(alpha)
            SkinOpt.H_HALO -> drawHalo(t, alpha)
        }
        c.restore()
        c.restore()
    }

    /** Canvas being drawn on, so the hat helpers below can use `with(current)`. */
    private lateinit var current: Canvas

    private fun Paint.col(color: Int, alpha: Int): Paint {
        this.color = color
        this.alpha = (Color.alpha(color) * alpha) / 255
        return this
    }

    private fun drawEyes(c: Canvas, style: Int, rel: Float, main: Int, t: Float, a: Int) {
        val lx = cos(rel) * 0.13f
        val ly = sin(rel) * 0.13f
        for (side in 0..1) {
            val sg = (side * 2 - 1).toFloat()
            when (style) {
                SkinOpt.E_GOOGLY -> {
                    c.drawCircle(0.4f, sg * 0.34f, 0.43f, fill.col(Color.WHITE, a))
                    val wx = cos(t * 9f + side) * 0.05f
                    val wy = sin(t * 11f + side) * 0.05f
                    c.drawCircle(0.4f + lx * 1.3f + wx, sg * 0.34f + ly * 1.3f + wy, 0.2f, fill.col(Color.BLACK, a))
                }
                SkinOpt.E_HAPPY -> {
                    stroke.strokeWidth = 0.13f
                    stroke.col(Color.WHITE, a)
                    val ey = sg * 0.3f
                    c.drawLine(0.28f, ey - 0.2f, 0.5f, ey, stroke)
                    c.drawLine(0.5f, ey, 0.28f, ey + 0.2f, stroke)
                }
                else -> {
                    c.drawCircle(0.42f, sg * 0.3f, 0.33f, fill.col(Color.WHITE, a))
                    c.drawCircle(0.42f + lx, sg * 0.3f + ly, 0.17f, fill.col(Color.BLACK, a))
                    if (style == SkinOpt.E_ANGRY) {
                        // dark slanted eyelid cutting across the front-inner part of each eye
                        stroke.strokeWidth = 0.2f
                        stroke.col(0xFF05060C.toInt(), a)
                        c.drawLine(0.72f, sg * 0.12f, 0.5f, sg * 0.66f, stroke)
                    }
                }
            }
        }
    }

    private fun drawCrown(a: Int) = with(current) {
        drawPath(crown, fill.col(0xFFFFD23D.toInt(), a))
        stroke.strokeWidth = 0.06f
        drawPath(crown, stroke.col(0xFFFFF4B0.toInt(), a))
        drawCircle(-0.38f, 0f, 0.11f, fill.col(0xFFFF3D5A.toInt(), a))
        drawCircle(-0.38f, 0.34f, 0.08f, fill.col(0xFF3DD8FF.toInt(), a))
        drawCircle(-0.38f, -0.34f, 0.08f, fill.col(0xFF3DD8FF.toInt(), a))
    }

    private fun drawParty(a: Int) = with(current) {
        drawPath(partyHat, fill.col(0xFFFF3DF0.toInt(), a))
        stroke.strokeWidth = 0.09f
        stroke.col(0xFFFFD23D.toInt(), a)
        for (x in floatArrayOf(-0.5f, -0.8f, -1.08f)) {
            val hw = 0.42f * (x + 1.35f) / 1.1f
            drawLine(x + 0.08f, -hw, x - 0.08f, hw, stroke)
        }
        drawCircle(-1.38f, 0f, 0.16f, fill.col(0xFFFFD23D.toInt(), a))
    }

    private fun drawCat(main: Int, a: Int) = with(current) {
        for (side in 0..1) {
            save()
            if (side == 0) scale(1f, -1f)
            drawPath(catEar, fill.col(main, a))
            drawPath(catInner, fill.col(0xFFFF8AD8.toInt(), a))
            restore()
        }
    }

    private fun drawHorns(a: Int) = with(current) {
        for (side in 0..1) {
            save()
            if (side == 0) scale(1f, -1f)
            drawPath(horn, fill.col(0xFFFFF1D0.toInt(), a))
            stroke.strokeWidth = 0.05f
            drawPath(horn, stroke.col(0xFFFF8A3D.toInt(), a))
            restore()
        }
    }

    private fun drawBow(a: Int) = with(current) {
        for (side in 0..1) {
            save()
            if (side == 0) scale(1f, -1f)
            drawPath(bowWing, fill.col(0xFFFF5FA8.toInt(), a))
            restore()
        }
        drawCircle(-0.62f, 0f, 0.15f, fill.col(0xFFFF3D7A.toInt(), a))
    }

    private fun drawUnicorn(a: Int) = with(current) {
        drawPath(uniHorn, fill.col(0xFFFFF3B0.toInt(), a))
        stroke.strokeWidth = 0.07f
        stroke.col(0xFFFF8AD8.toInt(), a)
        for (x in floatArrayOf(0.85f, 1.1f, 1.35f)) {
            val hw = 0.17f * (1.7f - x) / 1.08f
            drawLine(x, -hw, x + 0.09f, hw, stroke)
        }
    }

    private fun drawHalo(t: Float, a: Int) = with(current) {
        val pulse = 0.75f + 0.25f * sin(t * 3f)
        stroke.strokeWidth = 0.35f
        drawCircle(-0.05f, 0f, 1.3f, stroke.col(0xFFFFD23D.toInt(), (a * 0.25f * pulse).toInt()))
        stroke.strokeWidth = 0.1f
        drawCircle(-0.05f, 0f, 1.3f, stroke.col(0xFFFFE680.toInt(), (a * pulse).toInt()))
    }

    private fun drawShades(a: Int) = with(current) {
        for (side in 0..1) {
            val sg = (side * 2 - 1).toFloat()
            tmp.set(0.12f, sg * 0.34f - 0.32f, 0.76f, sg * 0.34f + 0.32f)
            drawRoundRect(tmp, 0.14f, 0.14f, fill.col(0xFF05060C.toInt(), a))
            stroke.strokeWidth = 0.09f
            drawRoundRect(tmp, 0.14f, 0.14f, stroke.col(0xFF3DD8FF.toInt(), a))
            stroke.strokeWidth = 0.08f
            drawLine(0.6f, sg * 0.34f - 0.18f, 0.44f, sg * 0.34f - 0.02f, stroke.col(Color.WHITE, (a * 0.8f).toInt()))
        }
        stroke.strokeWidth = 0.1f
        drawLine(0.46f, -0.04f, 0.46f, 0.04f, stroke.col(0xFF3DD8FF.toInt(), a))
    }

    /** One trail shape centred at (x, y), [size] across, in [color] at [alpha]. */
    fun drawShape(c: Canvas, x: Float, y: Float, size: Float, rotDeg: Float, shapeId: Int, color: Int, alpha: Int) {
        c.save()
        c.translate(x, y)
        c.rotate(rotDeg)
        c.scale(size, size)
        when (shapeId) {
            SkinOpt.T_HEARTS -> c.drawPath(heart, fill.col(color, alpha))
            SkinOpt.T_STARS -> c.drawPath(star, fill.col(color, alpha))
            SkinOpt.T_BUBBLES -> {
                val light = SkinPattern.lerpColor(color, Color.WHITE, 0.45f)
                c.drawCircle(0f, 0f, 0.45f, fill.col(light, alpha / 4))
                stroke.strokeWidth = 0.14f
                c.drawCircle(0f, 0f, 0.45f, stroke.col(light, alpha))
                c.drawCircle(-0.16f, -0.16f, 0.11f, fill.col(Color.WHITE, alpha))
            }
            else -> {
                c.drawPath(sparkle, fill.col(color, alpha))
                c.drawCircle(0f, 0f, 0.1f, fill.col(Color.WHITE, alpha))
            }
        }
        c.restore()
    }

    fun drawTrail(c: Canvas, p: TrailPool) {
        for (i in 0 until p.n) {
            val k = p.life[i] / p.maxLife[i]
            drawShape(c, p.x[i], p.y[i], p.size[i] * (0.6f + 0.4f * k), p.rot[i], p.shape[i], p.color[i], (255 * k).toInt())
        }
    }
}
