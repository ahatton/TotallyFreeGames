package com.totallyfreegames.neonnoodle

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Pre-rendered glow sprites so the game loop only blits bitmaps. */
class Sprites {
    val seg: Array<Bitmap> = Array(Palette.count) { makeSeg(Palette.COLORS[it]) }
    val orb: Array<Bitmap> = Array(Palette.count) { makeOrb(Palette.COLORS[it]) }
    val boostOrb: Bitmap = makeBoostOrb()

    companion object {
        /** Segment sprite: circle of radius SEG_R centred in a SEG_SIZE bitmap. */
        const val SEG_SIZE = 96
        const val SEG_R = 30f
        const val ORB_SIZE = 64

        fun darken(c: Int, f: Float): Int =
            Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

        fun makeSeg(color: Int): Bitmap {
            val b = Bitmap.createBitmap(SEG_SIZE, SEG_SIZE, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val m = SEG_SIZE / 2f
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f
                this.color = color
                alpha = 190
                maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
            }
            c.drawCircle(m, m, SEG_R + 1f, glow)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = darken(color, 0.10f) }
            c.drawCircle(m, m, SEG_R, fill)
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5f
                this.color = color
            }
            c.drawCircle(m, m, SEG_R - 2f, rim)
            val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                this.color = Color.WHITE
                alpha = 110
                strokeCap = Paint.Cap.ROUND
            }
            c.drawArc(RectF(m - 20f, m - 20f, m + 20f, m + 20f), 200f, 70f, false, hl)
            return b
        }

        fun makeOrb(color: Int): Bitmap {
            val b = Bitmap.createBitmap(ORB_SIZE, ORB_SIZE, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val m = ORB_SIZE / 2f
            val transparent = color and 0x00FFFFFF
            val mid = (color and 0x00FFFFFF) or 0x70000000
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    m, m, m,
                    intArrayOf(Color.WHITE, color, mid, transparent),
                    floatArrayOf(0f, 0.25f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            c.drawCircle(m, m, m, p)
            return b
        }

        private fun makeBoostOrb(): Bitmap {
            val b = makeOrb(Palette.COLORS[Palette.CYAN])
            val c = Canvas(b)
            val s = ORB_SIZE / 64f
            val bolt = Path().apply {
                moveTo(35f * s, 14f * s); lineTo(22f * s, 35f * s); lineTo(31f * s, 35f * s)
                lineTo(28f * s, 50f * s); lineTo(42f * s, 28f * s); lineTo(33f * s, 28f * s); close()
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 40, 60) }
            c.drawPath(bolt, p)
            return b
        }
    }
}

class Renderer(private val density: Float) {
    companion object {
        /** Player head radius as a multiple of body radius (NPCs use 1.15). */
        const val PLAYER_HEAD = 1.4f
    }

    private val sprites = Sprites()
    val skinSprites = SkinSprites()
    val face = FaceArt()
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val tmp = RectF()
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 120, 200, 255)
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.2f
    }
    private var dots = FloatArray(16000)

    private val padFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 61, 216, 255) }
    private val padGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 14f; color = Color.argb(40, 61, 216, 255)
    }
    private val padEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(200, 61, 216, 255)
    }
    private val chevPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = Color.rgb(61, 216, 255)
    }
    private val chevron = Path().apply {
        moveTo(-12f, -22f); lineTo(10f, 0f); lineTo(-12f, 22f)
    }
    private val padRect = RectF(-Pads.HL, -Pads.HW, Pads.HL, Pads.HW)
    private val padBuf = FloatArray(6)


    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 255, 255, 255)
        textSize = 11f * density
        textAlign = Paint.Align.CENTER
    }
    private val sizePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 16f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
        strokeJoin = Paint.Join.ROUND
        color = Color.rgb(4, 6, 14)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val SIZE_BIGGER = Color.rgb(255, 70, 90)
    private val SIZE_SMALLER = Color.rgb(80, 255, 150)
    private val SIZE_SAME = Color.rgb(255, 215, 70)
    private val hudText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(8f * density, 0f, 0f, Palette.COLORS[0])
    }
    private val hudSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 255, 255, 255)
        textSize = 14f * density
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 64f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
    }
    private val centerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f * density
        textAlign = Paint.Align.CENTER
    }
    private val dimPaint = Paint().apply { color = Color.argb(150, 3, 5, 14) }
    private val btnFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 8, 16, 34) }
    private val btnEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * density; color = Palette.COLORS[Palette.CYAN]
        setShadowLayer(6f * density, 0f, 0f, Palette.COLORS[Palette.CYAN])
    }
    private val btnText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 17f * density; textAlign = Paint.Align.CENTER
    }
    private val boostFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boostRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4f * density; strokeCap = Paint.Cap.ROUND
        color = Palette.COLORS[Palette.CYAN]
    }
    private val boostBolt = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bolt = Path().apply {
        // unit bolt roughly within [-0.5, 0.5]
        moveTo(0.08f, -0.5f); lineTo(-0.28f, 0.06f); lineTo(-0.02f, 0.06f)
        lineTo(-0.1f, 0.5f); lineTo(0.28f, -0.1f); lineTo(0.02f, -0.1f); close()
    }
    private val scaledBolt = Path()
    private val boltMatrix = android.graphics.Matrix()
    private val stickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * density; color = Color.argb(110, 255, 255, 255)
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255) }

    fun draw(c: Canvas, g: Game) {
        val w = c.width.toFloat()
        val h = c.height.toFloat()
        c.drawColor(Color.rgb(7, 11, 26))
        val scale = h / g.viewH
        val halfW = w / 2f / scale
        val halfH = h / 2f / scale
        val left = g.camX - halfW
        val right = g.camX + halfW
        val top = g.camY - halfH
        val bottom = g.camY + halfH

        c.save()
        c.translate(w / 2f, h / 2f)
        c.scale(scale, scale)
        c.translate(-g.camX, -g.camY)
        drawDots(c, left, top, right, bottom)
        drawPads(c, g, left, top, right, bottom)
        drawFood(c, g, left, top, right, bottom)
        face.drawTrail(c, g.trail)
        for (s in g.snakes) if (s.alive && s !== g.player) drawSnake(c, s, g.time, null, left, top, right, bottom)
        g.player?.let { if (it.alive) drawSnake(c, it, g.time, g.skin, left, top, right, bottom) }
        drawParticles(c, g)
        c.restore()

        if (g.state == Game.State.CUSTOMIZE) {
            g.custom.draw(c, this, g)
            return
        }
        if (g.state != Game.State.TITLE) drawNames(c, g, scale, w, h)
        drawHud(c, g, w, h)
    }

    private fun drawDots(c: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        var sp = 50f
        while ((right - left) / sp * (bottom - top) / sp > 6000f) sp *= 2f
        val x0 = floor(left / sp) * sp
        val y0 = floor(top / sp) * sp
        var n = 0
        var y = y0
        while (y <= bottom + sp) {
            var x = x0
            while (x <= right + sp) {
                if (n + 2 > dots.size) dots = dots.copyOf(dots.size * 2)
                dots[n++] = x
                dots[n++] = y
                x += sp
            }
            y += sp
        }
        dotPaint.strokeWidth = 3.2f * (sp / 50f)
        c.drawPoints(dots, 0, n, dotPaint)
    }

    private fun drawPads(c: Canvas, g: Game, left: Float, top: Float, right: Float, bottom: Float) {
        val cx0 = floor(left / Pads.CHUNK).toInt()
        val cx1 = floor(right / Pads.CHUNK).toInt()
        val cy0 = floor(top / Pads.CHUNK).toInt()
        val cy1 = floor(bottom / Pads.CHUNK).toInt()
        for (cy in cy0..cy1) for (cx in cx0..cx1) {
            val n = Pads.padsInChunk(cx, cy, padBuf)
            for (j in 0 until n) {
                val px = padBuf[j * 3]
                val py = padBuf[j * 3 + 1]
                if (px < left - 120f || px > right + 120f || py < top - 120f || py > bottom + 120f) continue
                c.save()
                c.translate(px, py)
                c.rotate(Math.toDegrees(padBuf[j * 3 + 2].toDouble()).toFloat())
                c.drawRoundRect(padRect, 14f, 14f, padFill)
                c.drawRoundRect(padRect, 14f, 14f, padGlow)
                c.drawRoundRect(padRect, 14f, 14f, padEdge)
                for (k in 0 until 3) {
                    val phase = ((g.time * 2.5f - k * 0.33f) % 1f + 1f) % 1f
                    chevPaint.alpha = (70 + 185 * phase).toInt()
                    c.save()
                    c.translate(-45f + k * 40f, 0f)
                    c.drawPath(chevron, chevPaint)
                    c.restore()
                }
                c.restore()
            }
        }
    }

    private fun drawFood(c: Canvas, g: Game, left: Float, top: Float, right: Float, bottom: Float) {
        val f = g.food
        val t = g.time
        for (i in 0 until f.max) {
            if (!f.alive[i]) continue
            val x = f.x[i]
            val y = f.y[i]
            if (x < left - 40f || x > right + 40f || y < top - 40f || y > bottom + 40f) continue
            val type = f.type[i]
            val pulse = when (type) {
                FoodPool.BIG -> 1f + 0.25f * sin(t * 4f + f.phase[i])
                FoodPool.BOOST -> 1f + 0.15f * sin(t * 6f + f.phase[i])
                else -> 1f + 0.12f * sin(t * 3f + f.phase[i])
            }
            val half = f.r[i] * 2.6f * pulse
            tmp.set(x - half, y - half, x + half, y + half)
            bmpPaint.alpha = if (type == FoodPool.PELLET && f.age[i] > Cfg.PELLET_LIFE - 5f)
                (255 * max(0f, (Cfg.PELLET_LIFE - f.age[i]) / 5f)).toInt() else 255
            c.drawBitmap(if (type == FoodPool.BOOST) sprites.boostOrb else sprites.orb[f.color[i]], null, tmp, bmpPaint)
        }
        bmpPaint.alpha = 255
    }

    /**
     * Draws a snake in world coordinates. When [skin] is given (the player), the body uses the
     * player's colours/pattern and the head gets their eyes and hat; otherwise NPC colours.
     */
    fun drawSnake(
        c: Canvas, s: Snake, time: Float, skin: SkinConfig?,
        left: Float, top: Float, right: Float, bottom: Float
    ) {
        val r = s.radius
        val margin = r * 2.5f + (if (skin != null) r * 2f else 0f)
        val alpha = if (s.grace > 0f && sin(time * 30f) < 0f) 110 else 255
        val n = s.segCount
        if (skin != null) skinSprites.ensure(skin)
        // The player's head is drawn bigger so their hat and eyes are easy to see.
        val headScale = if (skin != null) PLAYER_HEAD else 1.15f

        if (s.boosting) {
            bmpPaint.alpha = (alpha * 0.45f).toInt()
            val gh = r * 2.4f
            var k = n - 1
            while (k >= 0) {
                val x = s.segX[k]; val y = s.segY[k]
                if (x > left - margin && x < right + margin && y > top - margin && y < bottom + margin) {
                    tmp.set(x - gh, y - gh, x + gh, y + gh)
                    c.drawBitmap(if (skin != null) skinSprites.glow else sprites.orb[s.rim], null, tmp, bmpPaint)
                }
                k -= 2
            }
        }

        bmpPaint.alpha = alpha
        val segScale = Sprites.SEG_SIZE / 2f / Sprites.SEG_R
        for (k in n - 1 downTo 0) {
            val x = s.segX[k]; val y = s.segY[k]
            if (x < left - margin || x > right + margin || y < top - margin || y > bottom + margin) continue
            val rr = if (k == 0) r * headScale else r
            val half = rr * segScale
            tmp.set(x - half, y - half, x + half, y + half)
            val bmp = if (skin != null) skinSprites.seg[SkinPattern.slot(skin.pattern, k, time)]
            else if (k % 3 == 0) sprites.seg[s.accent] else sprites.seg[s.rim]
            c.drawBitmap(bmp, null, tmp, bmpPaint)
        }
        bmpPaint.alpha = 255

        val hx = s.x; val hy = s.y
        if (hx < left - margin || hx > right + margin || hy < top - margin || hy > bottom + margin) return
        if (skin != null) {
            face.drawFace(c, hx, hy, s.angle, s.targetAngle, r * headScale, skin.eyes, skin.hat, skin.mainColor, time, alpha)
        } else {
            face.drawFace(c, hx, hy, s.angle, s.targetAngle, r * 1.15f, SkinOpt.E_NORMAL, SkinOpt.H_NONE, Color.WHITE, time)
        }
    }

    private fun drawParticles(c: Canvas, g: Game) {
        val p = g.particles
        for (i in 0 until p.n) {
            val k = p.life[i] / p.maxLife[i]
            val half = p.size[i] * (0.5f + 0.5f * k) * 2f
            tmp.set(p.x[i] - half, p.y[i] - half, p.x[i] + half, p.y[i] + half)
            bmpPaint.alpha = (255 * k).toInt()
            c.drawBitmap(sprites.orb[p.color[i]], null, tmp, bmpPaint)
        }
        bmpPaint.alpha = 255
    }

    private fun drawNames(c: Canvas, g: Game, scale: Float, w: Float, h: Float) {
        val p = g.player
        val pm = if (p != null && p.alive) p.mass else -1f
        for (s in g.snakes) {
            if (!s.alive || s.isPlayer) continue
            val sx = (s.x - g.camX) * scale + w / 2f
            val sy = (s.y - g.camY) * scale + h / 2f - s.radius * 1.6f * scale - 6f * density
            if (sx < -100f || sx > w + 100f || sy < -60f || sy > h + 40f) continue
            outlinePaint.textSize = namePaint.textSize
            c.drawText(s.name, sx, sy, outlinePaint)
            c.drawText(s.name, sx, sy, namePaint)
            // Length, colour-coded against the player: red = bigger (danger), green = smaller (bite it),
            // yellow = about the same (head-on bounce, body hit kills you).
            sizePaint.color = when {
                pm < 0f -> Color.argb(200, 255, 255, 255)
                kotlin.math.abs(s.mass - pm) <= 0.5f + 0.02f * max(s.mass, pm) -> SIZE_SAME
                s.mass > pm -> SIZE_BIGGER
                else -> SIZE_SMALLER
            }
            val label = s.mass.toInt().toString()
            val ly = sy - namePaint.textSize - 3f * density
            outlinePaint.textSize = sizePaint.textSize
            c.drawText(label, sx, ly, outlinePaint)
            c.drawText(label, sx, ly, sizePaint)
        }
    }

    fun drawButton(c: Canvas, b: Btn) {
        val rad = b.r.height() / 2f
        c.drawRoundRect(b.r, rad, rad, btnFill)
        c.drawRoundRect(b.r, rad, rad, btnEdge)
        c.drawText(b.label, b.r.centerX(), b.r.centerY() + btnText.textSize * 0.35f, btnText)
    }

    fun drawGlowTitle(c: Canvas, text: String, x: Float, y: Float, color: Int, size: Float) {
        titlePaint.textSize = size
        titlePaint.setShadowLayer(18f * density, 0f, 0f, color)
        titlePaint.color = color
        c.drawText(text, x, y, titlePaint)
        titlePaint.setShadowLayer(4f * density, 0f, 0f, color)
        titlePaint.color = Color.WHITE
        c.drawText(text, x, y, titlePaint)
    }

    private fun drawHud(c: Canvas, g: Game, w: Float, h: Float) {
        val hud = g.hud
        val d = density
        val st = g.state

        if (st == Game.State.PLAYING || st == Game.State.PAUSED || st == Game.State.DEAD) {
            val x = hud.insetL + 22f * d
            c.drawText("Length ${g.score}", x, 40f * d, hudText)
            c.drawText("Best ${max(g.best, g.score)}", x, 62f * d, hudSmall)
        }

        if (st == Game.State.PLAYING) {
            drawBoostButton(c, g)
            // pause button
            val pr = hud.pauseRect
            c.drawRoundRect(pr, 10f * d, 10f * d, btnFill)
            c.drawRoundRect(pr, 10f * d, 10f * d, btnEdge)
            val bw = pr.width() * 0.13f
            val bh = pr.height() * 0.42f
            tmp.set(pr.centerX() - bw * 2f, pr.centerY() - bh / 2, pr.centerX() - bw, pr.centerY() + bh / 2)
            c.drawRect(tmp, btnText)
            tmp.set(pr.centerX() + bw, pr.centerY() - bh / 2, pr.centerX() + bw * 2f, pr.centerY() + bh / 2)
            c.drawRect(tmp, btnText)

            if (g.steerActive) {
                c.drawCircle(g.stickOX, g.stickOY, hud.stickR, stickPaint)
                c.drawCircle(g.stickX, g.stickY, 22f * d, knobPaint)
            }
        }

        when (st) {
            Game.State.TITLE -> {
                c.drawRect(0f, 0f, w, h, dimPaint)
                drawGlowTitle(c, "NEON NOODLE", w / 2f, h * 0.38f, Palette.COLORS[0], 64f * d)
                val blink = (sin(g.time * 3f) + 1f) / 2f
                centerText.alpha = (120 + 135 * blink).toInt()
                c.drawText("Tap anywhere to play", w / 2f, h * 0.38f + 48f * d, centerText)
                centerText.alpha = 200
                if (g.best > 0) c.drawText("Best length ${g.best}", w / 2f, h * 0.38f + 82f * d, centerText)
                centerText.alpha = 255
                for (b in hud.titleBtns) drawButton(c, b)
                drawButton(c, hud.gamesBtn)
                drawButton(c, hud.customBtn)
                btnText.textSize = 14f * d
                drawButton(c, hud.resetBtn)
                btnText.textSize = 17f * d
                if (g.resetMsgT > 0f) {
                    centerText.alpha = (min(1f, g.resetMsgT) * 255).toInt()
                    c.drawText("Progress reset", w / 2f, h * 0.38f + 82f * d, centerText)
                    centerText.alpha = 255
                }
                if (g.confirmReset) drawConfirmReset(c, g, w, h)
            }
            Game.State.PAUSED -> {
                c.drawRect(0f, 0f, w, h, dimPaint)
                drawGlowTitle(c, "PAUSED", w / 2f, hud.pauseTop - 18f * d, Palette.COLORS[Palette.CYAN], 40f * d)
                for (b in hud.pauseBtns) drawButton(c, b)
            }
            Game.State.DEAD -> {
                if (g.deadTimer > 1.0f) {
                    val a = min(1f, (g.deadTimer - 1f) * 3f)
                    dimPaint.alpha = (150 * a).toInt()
                    c.drawRect(0f, 0f, w, h, dimPaint)
                    dimPaint.alpha = 150
                    drawGlowTitle(c, "GAME OVER", w / 2f, h * 0.32f, Palette.COLORS[6], 54f * d)
                    c.drawText("Length ${g.lastScore}", w / 2f, h * 0.32f + 46f * d, centerText)
                    if (g.newBest) {
                        drawGlowTitle(c, "NEW BEST!", w / 2f, h * 0.32f + 92f * d, Palette.COLORS[3], 30f * d)
                    } else {
                        c.drawText("Best ${g.best}", w / 2f, h * 0.32f + 78f * d, centerText)
                    }
                    for (b in hud.deadBtns) drawButton(c, b)
                }
            }
            Game.State.PLAYING, Game.State.CUSTOMIZE -> {}
        }
    }

    /** The are-you-sure box for resetting progress. */
    private fun drawConfirmReset(c: Canvas, g: Game, w: Float, h: Float) {
        val d = density
        dimPaint.alpha = 245
        c.drawRect(0f, 0f, w, h, dimPaint)
        dimPaint.alpha = 150
        drawGlowTitle(c, "RESET PROGRESS?", w / 2f, h * 0.3f, resetRed, 44f * d)
        centerText.alpha = 220
        c.drawText("Your best length will go back to 0.", w / 2f, h * 0.3f + 48f * d, centerText)
        c.drawText("This can't be undone.", w / 2f, h * 0.3f + 78f * d, centerText)
        centerText.alpha = 255
        drawButton(c, g.hud.confirmBtns[0])
        btnEdge.color = resetRed; btnEdge.setShadowLayer(6f * d, 0f, 0f, resetRed)
        drawButton(c, g.hud.confirmBtns[1])
        val cyan = Palette.COLORS[Palette.CYAN]
        btnEdge.color = cyan; btnEdge.setShadowLayer(6f * d, 0f, 0f, cyan)
    }

    private fun drawBoostButton(c: Canvas, g: Game) {
        val hud = g.hud
        val p = g.player ?: return
        val cx = hud.boostX
        val cy = hud.boostY
        val r = hud.boostR
        val cyan = Palette.COLORS[Palette.CYAN]
        when {
            p.boosting -> {
                boostFill.color = cyan; boostFill.alpha = 220
                boostFill.setShadowLayer(18f * density, 0f, 0f, cyan)
                c.drawCircle(cx, cy, r, boostFill)
                boostFill.clearShadowLayer()
                boostBolt.color = Color.rgb(5, 30, 45)
            }
            p.boostReady -> {
                val pulse = (sin(g.time * 5f) + 1f) / 2f
                boostFill.color = cyan; boostFill.alpha = (90 + 60 * pulse).toInt()
                c.drawCircle(cx, cy, r, boostFill)
                boostRing.alpha = 255
                c.drawCircle(cx, cy, r, boostRing)
                boostBolt.color = Color.WHITE
            }
            else -> {
                boostFill.color = Color.rgb(8, 16, 34); boostFill.alpha = 210
                c.drawCircle(cx, cy, r, boostFill)
                boostRing.alpha = 60
                c.drawCircle(cx, cy, r, boostRing)
                val frac = 1f - clampf(p.boostCd / Cfg.BOOST_COOLDOWN, 0f, 1f)
                boostRing.alpha = 255
                tmp.set(cx - r, cy - r, cx + r, cy + r)
                c.drawArc(tmp, -90f, 360f * frac, false, boostRing)
                boostBolt.color = Color.argb(110, 255, 255, 255)
            }
        }
        boltMatrix.reset()
        boltMatrix.setScale(r * 1.1f, r * 1.1f)
        boltMatrix.postTranslate(cx, cy)
        bolt.transform(boltMatrix, scaledBolt)
        c.drawPath(scaledBolt, boostBolt)
    }

    private val resetRed = Color.rgb(255, 79, 122)
}
