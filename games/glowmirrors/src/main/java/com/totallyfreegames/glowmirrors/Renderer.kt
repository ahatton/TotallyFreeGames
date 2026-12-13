package com.totallyfreegames.glowmirrors

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.totallyfreegames.glowmirrors.Palette.blend
import com.totallyfreegames.glowmirrors.Palette.withAlpha
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Draws every screen. Reads [Game] state only. */
class Renderer(private val dp: Float) {
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textAlign = Paint.Align.CENTER }
    private val art = BoardArt()
    private val look = BoardArt.Look()
    private val tmp = RectF()
    private val star = Path()
    private val starX = FloatArray(60)
    private val starY = FloatArray(60)
    private var litAge = FloatArray(0)
    private var pokeAge = FloatArray(0)
    private val packColours = intArrayOf(Palette.CYAN, Palette.PINK, Palette.GREEN, Palette.YELLOW, 0xFFC06BFF.toInt())

    private var surface = Color.rgb(14, 20, 48)
    private fun surface(alpha: Int) = withAlpha(surface, alpha)

    init {
        val r = java.util.Random(3)
        for (i in starX.indices) { starX[i] = r.nextFloat(); starY[i] = r.nextFloat() }
    }

    fun draw(c: Canvas, g: Game) {
        val th = Palette.THEMES[g.theme]
        surface = blend(th.bg, Color.WHITE, 0.06f)
        c.drawColor(th.bg)
        if (th.starry) drawStars(c, g)
        when (g.screen) {
            Game.Screen.PACKS -> drawPacks(c, g)
            Game.Screen.LEVELS -> drawLevels(c, g)
            Game.Screen.STYLE -> drawStyle(c, g)
            Game.Screen.PLAY -> drawPlay(c, g)
        }
        if (g.confirmReset) drawConfirm(c, g)
    }

    private fun drawStars(c: Canvas, g: Game) {
        for (i in starX.indices) {
            val tw = 0.5f + 0.5f * sin(g.t * (0.8f + i % 5 * 0.3f) + i)
            fill.color = withAlpha(Color.WHITE, (40 + 120 * tw).toInt())
            c.drawCircle(starX[i] * g.w, starY[i] * g.h, (0.8f + (i % 3) * 0.5f) * dp, fill)
        }
    }

    // ---------------- shared bits ----------------

    private fun glowText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        text.textSize = size
        text.color = color
        text.setShadowLayer(size * 0.35f, 0f, 0f, color)
        c.drawText(s, x, y, text)
        text.color = Color.WHITE
        text.setShadowLayer(size * 0.08f, 0f, 0f, color)
        c.drawText(s, x, y, text)
        text.clearShadowLayer()
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE) {
        text.textSize = size; text.color = color
        c.drawText(s, x, y, text)
    }

    private fun panel(c: Canvas, g: Game, b: Btn, color: Int, alphaFill: Int = 200) {
        val pressed = g.pressed === b && g.t - g.pressedT < 0.15f
        tmp.set(b.r)
        if (pressed) tmp.inset(3f * dp, 3f * dp)
        val r = min(tmp.height() * 0.3f, 20f * dp)
        fill.color = surface(alphaFill)
        c.drawRoundRect(tmp, r, r, fill)
        line.color = color; line.strokeWidth = 2.5f * dp
        line.setShadowLayer(8f * dp, 0f, 0f, color)
        c.drawRoundRect(tmp, r, r, line)
        line.clearShadowLayer()
    }

    private fun button(c: Canvas, g: Game, b: Btn, color: Int, size: Float = 20f * dp, labelText: String = b.label) {
        panel(c, g, b, color)
        label(c, labelText, b.r.centerX(), b.r.centerY() + size * 0.36f, size)
    }

    private fun starShape(c: Canvas, cx: Float, cy: Float, r: Float, on: Boolean) {
        star.reset()
        for (i in 0 until 10) {
            val a = -Math.PI / 2 + i * Math.PI / 5
            val rr = if (i % 2 == 0) r else r * 0.45f
            val x = cx + (cos(a) * rr).toFloat(); val y = cy + (sin(a) * rr).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        if (on) {
            fill.color = Palette.YELLOW
            fill.setShadowLayer(r * 0.5f, 0f, 0f, Palette.YELLOW)
            c.drawPath(star, fill)
            fill.clearShadowLayer()
        } else {
            line.color = Color.argb(110, 255, 255, 255); line.strokeWidth = maxOf(1.5f * dp, r * 0.12f)
            c.drawPath(star, line)
        }
    }

    private fun soundIcon(c: Canvas, g: Game, b: Btn) {
        val col = if (g.soundOn) Palette.CYAN else Color.argb(120, 255, 255, 255)
        val cx = b.r.centerX(); val cy = b.r.centerY(); val r = b.r.width() / 2f
        fill.color = surface(160)
        c.drawCircle(cx, cy, r, fill)
        line.color = col; line.strokeWidth = 2.5f * dp
        c.drawCircle(cx, cy, r, line)
        val s = r * 0.5f
        star.reset()
        star.moveTo(cx - s * 0.9f, cy - s * 0.35f); star.lineTo(cx - s * 0.4f, cy - s * 0.35f)
        star.lineTo(cx + s * 0.15f, cy - s * 0.85f); star.lineTo(cx + s * 0.15f, cy + s * 0.85f)
        star.lineTo(cx - s * 0.4f, cy + s * 0.35f); star.lineTo(cx - s * 0.9f, cy + s * 0.35f); star.close()
        fill.color = col
        c.drawPath(star, fill)
        if (g.soundOn) {
            tmp.set(cx - s * 0.3f, cy - s * 0.6f, cx + s * 0.9f, cy + s * 0.6f)
            c.drawArc(tmp, -50f, 100f, false, line)
        } else {
            c.drawLine(cx + s * 0.4f, cy - s * 0.4f, cx + s * 0.95f, cy + s * 0.4f, line)
            c.drawLine(cx + s * 0.95f, cy - s * 0.4f, cx + s * 0.4f, cy + s * 0.4f, line)
        }
    }

    private fun padlock(c: Canvas, x: Float, y: Float, s: Float) {
        line.color = Color.argb(130, 255, 255, 255); line.strokeWidth = s * 0.16f
        tmp.set(x - s * 0.45f, y - s * 0.95f, x + s * 0.45f, y - s * 0.05f)
        c.drawArc(tmp, 180f, 180f, false, line)
        fill.color = Color.argb(130, 255, 255, 255)
        tmp.set(x - s * 0.65f, y - s * 0.45f, x + s * 0.65f, y + s * 0.6f)
        c.drawRoundRect(tmp, s * 0.15f, s * 0.15f, fill)
    }

    // ---------------- pack picker ----------------

    private fun drawPacks(c: Canvas, g: Game) {
        button(c, g, g.gamesBtn, Palette.CYAN, 19f * dp)
        soundIcon(c, g, g.soundBtn)
        val titleY = g.gamesBtn.r.centerY() + 15f * dp
        glowText(c, "Glow Mirrors", g.w / 2f, titleY, 40f * dp, Palette.CYAN)
        label(c, "Bounce the light into every crystal", g.w / 2f, titleY + 26f * dp, 14f * dp, Color.argb(190, 255, 255, 255))

        for ((i, b) in g.packBtns.withIndex()) {
            val accent = packColours[i]
            panel(c, g, b, accent)
            packIcon(c, i, b.r.centerX(), b.r.top + b.r.height() * 0.38f, min(b.r.width(), b.r.height()) * 0.26f, accent, g.t)
            label(c, Levels.PACK_NAMES[i], b.r.centerX(), b.r.bottom - 44f * dp, 21f * dp)
            val sy = b.r.bottom - 14f * dp
            starShape(c, b.r.centerX() - 30f * dp, sy - 6f * dp, 9f * dp, true)
            label(c, "${g.packStars(i)}/${Levels.PER_PACK * 3}", b.r.centerX() + 12f * dp, sy, 16f * dp)
            if (i == 0) {
                text.textAlign = Paint.Align.LEFT
                label(c, "Easy", b.r.left + 12f * dp, b.r.top + 24f * dp, 14f * dp, accent)
                text.textAlign = Paint.Align.CENTER
            }
        }
        button(c, g, g.styleBtn, Palette.YELLOW, 22f * dp)
        text.textSize = 13f * dp; text.color = Color.argb(150, 255, 255, 255)
        c.drawText(g.resetBtn.label, g.resetBtn.r.centerX(), g.resetBtn.r.centerY() + 5f * dp, text)
    }

    /** A small picture of each pack's new idea. */
    private fun packIcon(c: Canvas, pack: Int, cx: Float, cy: Float, s: Float, accent: Int, t: Float) {
        line.strokeWidth = 3f * dp
        fun beam(x0: Float, y0: Float, x1: Float, y1: Float, col: Int) {
            line.color = withAlpha(col, 0x50); line.strokeWidth = 8f * dp
            c.drawLine(x0, y0, x1, y1, line)
            line.color = blend(col, Color.WHITE, 0.6f); line.strokeWidth = 2.5f * dp
            c.drawLine(x0, y0, x1, y1, line)
        }
        fun mirror(x: Float, y: Float, slash: Boolean) {
            line.color = Palette.MIRROR; line.strokeWidth = 4f * dp
            val d = s * 0.28f
            if (slash) c.drawLine(x - d, y + d, x + d, y - d, line) else c.drawLine(x - d, y - d, x + d, y + d, line)
        }
        fun gem(x: Float, y: Float, col: Int) {
            star.reset()
            val r = s * 0.22f
            star.moveTo(x, y - r * 1.3f); star.lineTo(x + r, y); star.lineTo(x, y + r * 1.3f); star.lineTo(x - r, y); star.close()
            fill.color = col
            c.drawPath(star, fill)
        }
        val white = Palette.PUZZLE[0]
        when (pack) {
            0 -> {
                beam(cx - s, cy + s * 0.5f, cx + s * 0.3f, cy + s * 0.5f, white)
                beam(cx + s * 0.3f, cy + s * 0.5f, cx + s * 0.3f, cy - s * 0.6f, white)
                mirror(cx + s * 0.3f, cy + s * 0.5f, true)
                gem(cx + s * 0.3f, cy - s * 0.75f, white)
            }
            1 -> {
                beam(cx - s, cy, cx - s * 0.1f, cy, Palette.PUZZLE[1])
                beam(cx - s * 0.1f, cy, cx + s * 0.75f, cy, Palette.PUZZLE[3])
                fill.color = withAlpha(Palette.PUZZLE[3], 0x60)
                c.drawRect(cx - s * 0.25f, cy - s * 0.3f, cx + s * 0.05f, cy + s * 0.3f, fill)
                gem(cx + s * 0.85f, cy, Palette.PUZZLE[3])
            }
            2 -> {
                beam(cx - s, cy + s * 0.4f, cx + s * 0.85f, cy + s * 0.4f, white)
                beam(cx, cy + s * 0.4f, cx, cy - s * 0.6f, white)
                line.color = withAlpha(Palette.MIRROR, 0xA0); line.strokeWidth = 3f * dp
                val d = s * 0.28f
                c.drawLine(cx - d, cy + s * 0.4f + d, cx + d, cy + s * 0.4f - d, line)
                gem(cx, cy - s * 0.75f, white)
                gem(cx + s * 0.95f, cy + s * 0.4f, white)
            }
            3 -> {
                val col = Palette.PORTAL[0]
                beam(cx - s, cy - s * 0.35f, cx - s * 0.35f, cy - s * 0.35f, white)
                beam(cx + s * 0.2f, cy + s * 0.4f, cx + s * 0.8f, cy + s * 0.4f, white)
                for ((px, py) in arrayOf(Pair(cx - s * 0.35f, cy - s * 0.35f), Pair(cx + s * 0.2f, cy + s * 0.4f))) {
                    line.color = col; line.strokeWidth = 3f * dp
                    tmp.set(px - s * 0.25f, py - s * 0.25f, px + s * 0.25f, py + s * 0.25f)
                    c.drawArc(tmp, (t * 120f) % 360f, 240f, false, line)
                }
                gem(cx + s * 0.95f, cy + s * 0.4f, white)
            }
            else -> {
                beam(cx - s, cy + s * 0.5f, cx - s * 0.2f, cy + s * 0.5f, Palette.PUZZLE[2])
                beam(cx - s * 0.2f, cy + s * 0.5f, cx - s * 0.2f, cy - s * 0.4f, Palette.PUZZLE[2])
                beam(cx - s * 0.2f, cy - s * 0.4f, cx + s * 0.7f, cy - s * 0.4f, Palette.PUZZLE[4])
                mirror(cx - s * 0.2f, cy + s * 0.5f, true)
                gem(cx + s * 0.85f, cy - s * 0.4f, Palette.PUZZLE[4])
            }
        }
    }

    // ---------------- level picker ----------------

    private fun drawLevels(c: Canvas, g: Game) {
        button(c, g, g.backBtn, Palette.CYAN, 19f * dp)
        soundIcon(c, g, g.soundBtn)
        val accent = packColours[g.pack]
        glowText(c, Levels.PACK_NAMES[g.pack], g.w / 2f, g.backBtn.r.centerY() + 13f * dp, 36f * dp, accent)
        for ((i, b) in g.levelBtns.withIndex()) {
            val open = i < g.unlocked[g.pack]
            if (open) {
                val st = g.stars[g.pack][i]
                panel(c, g, b, if (st > 0) accent else Color.argb(200, 255, 255, 255))
                label(c, "${i + 1}", b.r.centerX(), b.r.centerY() + 2f * dp, 26f * dp)
                val sr = min(b.r.height() * 0.11f, 11f * dp)
                for (k in 0 until 3) starShape(c, b.r.centerX() + (k - 1) * sr * 2.4f, b.r.bottom - sr * 1.6f, sr, st > k)
            } else {
                val r = 16f * dp
                fill.color = surface(120)
                c.drawRoundRect(b.r, r, r, fill)
                line.color = Color.argb(60, 255, 255, 255); line.strokeWidth = 2f * dp
                c.drawRoundRect(b.r, r, r, line)
                padlock(c, b.r.centerX(), b.r.centerY(), b.r.height() * 0.2f)
            }
        }
    }

    // ---------------- style ----------------

    private fun drawStyle(c: Canvas, g: Game) {
        button(c, g, g.backBtn, Palette.CYAN, 19f * dp)
        glowText(c, "Style", g.w / 2f, g.backBtn.r.centerY() + 13f * dp, 36f * dp, Palette.YELLOW)
        val have = g.totalStars()
        text.textAlign = Paint.Align.RIGHT
        starShape(c, g.w - g.safeR - 120f * dp, g.backBtn.r.centerY() - 6f * dp, 11f * dp, true)
        label(c, "$have", g.w - g.safeR - 70f * dp, g.backBtn.r.centerY() + 7f * dp, 20f * dp)
        text.textAlign = Paint.Align.LEFT
        label(c, "Beam colour", g.beamBtns[0].r.left, g.beamBtns[0].r.top - 12f * dp, 17f * dp, Color.argb(210, 255, 255, 255))
        label(c, "Board", g.themeBtns[0].r.left, g.themeBtns[0].r.top - 12f * dp, 17f * dp, Color.argb(210, 255, 255, 255))
        text.textAlign = Paint.Align.CENTER

        for ((i, b) in g.beamBtns.withIndex()) {
            val st = Palette.BEAMS[i]
            val sel = i == g.beam
            val open = st.cost <= have || sel
            val col = Palette.beam(0, st, g.t)
            panel(c, g, b, if (sel) col else Color.argb(90, 255, 255, 255))
            if (open) {
                val y = b.r.top + b.r.height() * 0.4f
                val x0 = b.r.left + 14f * dp; val x1 = b.r.right - 14f * dp
                line.color = withAlpha(col, 0x60); line.strokeWidth = 12f * dp
                c.drawLine(x0, y, x1, y, line)
                line.color = col; line.strokeWidth = 5f * dp
                c.drawLine(x0, y, x1, y, line)
                line.color = blend(col, Color.WHITE, 0.6f); line.strokeWidth = 2f * dp
                c.drawLine(x0, y, x1, y, line)
                if (st.mode == 2) {
                    fill.color = Color.WHITE
                    for (k in 0 until 4) {
                        val tw = 0.5f + 0.5f * sin(g.t * 6f + k * 1.7f)
                        c.drawCircle(x0 + (x1 - x0) * (k + 0.5f) / 4f, y, (1.5f + 2.5f * tw) * dp, fill)
                    }
                }
                label(c, st.name, b.r.centerX(), b.r.bottom - 14f * dp, 15f * dp)
            } else {
                padlock(c, b.r.centerX(), b.r.top + b.r.height() * 0.4f, 16f * dp)
                label(c, "${st.cost} ★", b.r.centerX(), b.r.bottom - 14f * dp, 15f * dp, Palette.YELLOW)
            }
        }
        for ((i, b) in g.themeBtns.withIndex()) {
            val th = Palette.THEMES[i]
            val sel = i == g.theme
            val open = th.cost <= have || sel
            val r = 18f * dp
            fill.color = th.bg
            c.drawRoundRect(b.r, r, r, fill)
            val edge = if (sel) Palette.CYAN else Color.argb(90, 255, 255, 255)
            line.color = edge; line.strokeWidth = (if (sel) 4f else 2f) * dp
            if (sel) line.setShadowLayer(10f * dp, 0f, 0f, edge)
            c.drawRoundRect(b.r, r, r, line)
            line.clearShadowLayer()
            if (open) {
                // a tiny grid with a wall and a mirror
                val gs = min(b.r.width() * 0.5f, b.r.height() * 0.45f)
                val gx = b.r.centerX() - gs / 2f; val gy = b.r.top + 14f * dp
                line.color = th.grid; line.strokeWidth = 1.5f * dp
                for (k in 0..3) {
                    c.drawLine(gx + gs * k / 3f, gy, gx + gs * k / 3f, gy + gs, line)
                    c.drawLine(gx, gy + gs * k / 3f, gx + gs, gy + gs * k / 3f, line)
                }
                fill.color = th.wall
                c.drawRect(gx + 2f, gy + gs * 2f / 3f + 2f, gx + gs / 3f - 2f, gy + gs - 2f, fill)
                if (th.starry) {
                    fill.color = Color.WHITE
                    c.drawCircle(gx + gs * 0.8f, gy + gs * 0.2f, 1.5f * dp, fill)
                    c.drawCircle(gx + gs * 0.15f, gy + gs * 0.3f, 1.2f * dp, fill)
                }
                label(c, th.name, b.r.centerX(), b.r.bottom - 14f * dp, 16f * dp)
            } else {
                padlock(c, b.r.centerX(), b.r.top + b.r.height() * 0.42f, 16f * dp)
                label(c, "${th.cost} ★", b.r.centerX(), b.r.bottom - 14f * dp, 15f * dp, Palette.YELLOW)
            }
        }
    }

    // ---------------- play ----------------

    private fun drawPlay(c: Canvas, g: Game) {
        val l = g.lv ?: return
        val tr = g.tracer ?: return
        soundIcon(c, g, g.playSoundBtn)
        val midX = g.boardBox.centerX()
        val topY = g.playSoundBtn.r.centerY()
        glowText(c, "${Levels.PACK_NAMES[g.pack]} · Level ${g.level + 1}", midX, topY + 9f * dp, 24f * dp, packColours[g.pack])
        text.textAlign = Paint.Align.RIGHT
        val best = g.par()
        label(c, "Taps ${g.taps}", g.boardBox.right, topY - 2f * dp, 16f * dp,
            if (g.taps <= best) Color.WHITE else Color.argb(200, 255, 255, 255))
        label(c, "3 stars: $best", g.boardBox.right, topY + 17f * dp, 13f * dp, Palette.YELLOW)
        text.textAlign = Paint.Align.CENTER

        val n = l.cells.size
        if (litAge.size != n) { litAge = FloatArray(n); pokeAge = FloatArray(n) }
        for (i in 0 until n) {
            litAge[i] = if (g.litAt[i] < 0f) -1f else g.t - g.litAt[i]
            pokeAge[i] = g.t - g.pokeAt[i]
        }
        look.theme = Palette.THEMES[g.theme]
        look.beam = g.beamStyle()
        look.t = g.t
        look.litAge = litAge
        look.pokeAge = pokeAge
        look.hintCell = g.hintCell
        look.hintAge = g.t - g.hintAt
        val since = g.t - g.solvedAt
        look.cheer = if (g.solvedAt >= 0f) min(1f, since / Game.SOLVED_BOX_DELAY) else -1f
        art.draw(c, g.boardRect, l, g.ang, tr, look)

        drawBarButton(c, g, g.playBackBtn, Palette.CYAN, 0)
        drawBarButton(c, g, g.undoBtn, Palette.GREEN, 1)
        drawBarButton(c, g, g.restartBtn, Palette.PINK, 2)
        drawBarButton(c, g, g.hintBtn, Palette.YELLOW, 3)

        if (g.solvedAt >= 0f && since > Game.SOLVED_BOX_DELAY) drawSolved(c, g, since - Game.SOLVED_BOX_DELAY)
        drawParticles(c, g)
    }

    private fun drawBarButton(c: Canvas, g: Game, b: Btn, color: Int, icon: Int) {
        panel(c, g, b, color)
        val cx = b.r.centerX(); val cy = b.r.top + b.r.height() * 0.4f
        val s = min(b.r.height() * 0.2f, 16f * dp)
        line.color = color; line.strokeWidth = 3.5f * dp
        when (icon) {
            0 -> {
                c.drawLine(cx + s * 0.4f, cy - s, cx - s * 0.5f, cy, line)
                c.drawLine(cx - s * 0.5f, cy, cx + s * 0.4f, cy + s, line)
            }
            1 -> {
                tmp.set(cx - s * 0.6f, cy - s * 0.7f, cx + s * 1f, cy + s * 0.9f)
                c.drawArc(tmp, -90f, 230f, false, line)
                c.drawLine(cx + s * 0.2f, cy - s * 0.7f, cx - s * 0.8f, cy - s * 0.7f, line)
                c.drawLine(cx - s * 0.8f, cy - s * 0.7f, cx - s * 0.35f, cy - s * 1.15f, line)
                c.drawLine(cx - s * 0.8f, cy - s * 0.7f, cx - s * 0.35f, cy - s * 0.25f, line)
            }
            2 -> {
                tmp.set(cx - s, cy - s, cx + s, cy + s)
                c.drawArc(tmp, -60f, 300f, false, line)
                val ax = cx + s * cos(Math.toRadians(-60.0)).toFloat()
                val ay = cy + s * sin(Math.toRadians(-60.0)).toFloat()
                c.drawLine(ax, ay, ax - s * 0.6f, ay - s * 0.05f, line)
                c.drawLine(ax, ay, ax + s * 0.05f, ay + s * 0.6f, line)
            }
            else -> {
                c.drawCircle(cx, cy - s * 0.25f, s * 0.75f, line)
                c.drawLine(cx - s * 0.35f, cy + s * 0.75f, cx + s * 0.35f, cy + s * 0.75f, line)
                c.drawLine(cx - s * 0.25f, cy + s * 1.05f, cx + s * 0.25f, cy + s * 1.05f, line)
            }
        }
        label(c, b.label, cx, b.r.bottom - 10f * dp, 15f * dp)
    }

    private fun drawParticles(c: Canvas, g: Game) {
        for (p in g.particles) {
            val f = 1f - p.life / p.max
            val a = (255 * min(1f, f * 2f)).toInt().coerceIn(0, 255)
            fill.color = withAlpha(p.color, a)
            if (p.confetti) {
                c.save()
                c.translate(p.x, p.y)
                c.rotate(p.spin * 57.3f)
                c.scale(1f, cos(p.spin * 1.7f))
                c.drawRect(-p.size, -p.size * 0.5f, p.size, p.size * 0.5f, fill)
                c.restore()
            } else {
                c.drawCircle(p.x, p.y, p.size * (0.5f + f * 0.5f), fill)
            }
        }
    }

    private fun drawSolved(c: Canvas, g: Game, t: Float) {
        val k = min(1f, t / 0.3f)
        fill.color = Color.argb((140 * k).toInt(), 4, 6, 20)
        c.drawRect(0f, 0f, g.w, g.h, fill)
        val box = g.solvedBox
        val cx = box.centerX()
        fill.color = surface((240 * k).toInt())
        c.drawRoundRect(box, 26f * dp, 26f * dp, fill)
        val accent = packColours[g.pack]
        line.color = accent; line.strokeWidth = 3f * dp
        line.setShadowLayer(12f * dp, 0f, 0f, accent)
        c.drawRoundRect(box, 26f * dp, 26f * dp, line)
        line.clearShadowLayer()

        glowText(c, if (g.solvedStars == 3) "Brilliant!" else "Solved!", cx, box.top + 50f * dp, 36f * dp, Palette.CYAN)
        for (i in 0 until 3) {
            val st = t - 0.2f - i * 0.25f
            val on = i < g.solvedStars && st > 0f
            var sc = 1f
            if (on && st < 0.3f) sc = 0.4f + 1.0f * (st / 0.3f) - 0.4f * (st / 0.3f) * (st / 0.3f)
            starShape(c, cx + (i - 1) * 74f * dp, box.top + 104f * dp, 28f * dp * sc, on)
        }
        val note = if (g.solvedStars < 3) "Solve it in ${g.par()} taps for 3 stars" else "You used ${g.taps} ${if (g.taps == 1) "tap" else "taps"}"
        label(c, note, cx, box.top + 160f * dp, 15f * dp, Color.argb(210, 255, 255, 255))
        val last = g.level + 1 >= Levels.PER_PACK
        button(c, g, g.levelsBtn, Palette.CYAN, 18f * dp)
        button(c, g, g.againBtn, Palette.YELLOW, 18f * dp, if (g.solvedStars < 3) "Try again" else "Play again")
        button(c, g, g.nextBtn, Palette.GREEN, 20f * dp, if (last) "All done!" else "Next level")
    }

    // ---------------- reset box ----------------

    private fun drawConfirm(c: Canvas, g: Game) {
        fill.color = Color.argb(190, 4, 6, 20)
        c.drawRect(0f, 0f, g.w, g.h, fill)
        val cx = g.w / 2f
        tmp.set(cx - 180f * dp, g.h / 2f - 120f * dp, cx + 180f * dp, g.h / 2f + 112f * dp)
        fill.color = surface(255)
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, fill)
        line.color = Palette.PINK; line.strokeWidth = 3f * dp
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, line)
        label(c, "Reset progress?", cx, g.h / 2f - 70f * dp, 26f * dp)
        label(c, "All stars and open levels", cx, g.h / 2f - 32f * dp, 16f * dp, Color.argb(210, 255, 255, 255))
        label(c, "will be cleared.", cx, g.h / 2f - 8f * dp, 16f * dp, Color.argb(210, 255, 255, 255))
        button(c, g, g.noBtn, Palette.GREEN, 17f * dp)
        button(c, g, g.yesBtn, Palette.PINK, 17f * dp)
    }
}
