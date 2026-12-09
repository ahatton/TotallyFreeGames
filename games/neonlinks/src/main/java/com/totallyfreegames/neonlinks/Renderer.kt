package com.totallyfreegames.neonlinks

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.totallyfreegames.neonlinks.BoardArt.Companion.withAlpha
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
    private val tmp = RectF()
    private val star = Path()
    private val joined = BooleanArray(9)
    private val age = FloatArray(9)

    /** Panel colour for the current theme: its background, a little lighter. */
    private var surface = Color.rgb(14, 20, 48)
    private fun surface(alpha: Int) = withAlpha(surface, alpha)

    fun draw(c: Canvas, g: Game) {
        val th = Themes.ALL[g.theme]
        surface = BoardArt.blend(th.bg, Color.WHITE, 0.05f)
        c.drawColor(th.bg)
        drawDots(c, g, th)
        when (g.screen) {
            Game.Screen.PACKS -> drawPacks(c, g)
            Game.Screen.LEVELS -> drawLevels(c, g)
            Game.Screen.THEMES -> drawThemes(c, g)
            Game.Screen.PLAY -> drawPlay(c, g)
        }
        if (g.confirmReset) drawConfirm(c, g)
    }

    private fun drawDots(c: Canvas, g: Game, th: Theme) {
        fill.color = withAlpha(th.grid, 0x90)
        val step = 28f * dp
        var y = step / 2f
        while (y < g.h) {
            var x = step / 2f
            while (x < g.w) { c.drawCircle(x, y, 1.3f * dp, fill); x += step }
            y += step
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
        val r = min(tmp.height() * 0.3f, 22f * dp)
        fill.color = surface(alphaFill)
        c.drawRoundRect(tmp, r, r, fill)
        line.color = color; line.strokeWidth = 2.5f * dp
        line.setShadowLayer(9f * dp, 0f, 0f, color)
        c.drawRoundRect(tmp, r, r, line)
        line.clearShadowLayer()
    }

    private fun button(c: Canvas, g: Game, b: Btn, color: Int, size: Float = 22f * dp, labelText: String = b.label) {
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
            fill.color = Themes.YELLOW
            fill.setShadowLayer(r * 0.5f, 0f, 0f, Themes.YELLOW)
            c.drawPath(star, fill)
            fill.clearShadowLayer()
        } else {
            line.color = Color.argb(110, 255, 255, 255); line.strokeWidth = maxOf(1.5f * dp, r * 0.12f)
            c.drawPath(star, line)
        }
    }

    private fun soundIcon(c: Canvas, g: Game) {
        val b = g.soundBtn
        val col = if (g.soundOn) Themes.CYAN else Color.argb(120, 255, 255, 255)
        val cx = b.r.centerX(); val cy = b.r.centerY(); val r = b.r.width() / 2f
        fill.color = surface(160)
        c.drawCircle(cx, cy, r, fill)
        line.color = col; line.strokeWidth = 2.5f * dp
        c.drawCircle(cx, cy, r, line)
        // speaker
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

    // ---------------- pack picker ----------------

    private fun drawPacks(c: Canvas, g: Game) {
        button(c, g, g.gamesBtn, Themes.CYAN, 20f * dp)
        soundIcon(c, g)
        val cols = g.colours()
        val titleY = g.gamesBtn.r.bottom + 70f * dp
        glowText(c, "Neon Links", g.w / 2f, titleY, 48f * dp, Themes.PINK)
        label(c, "Join the matching colours", g.w / 2f, titleY + 34f * dp, 17f * dp, Color.argb(200, 255, 255, 255))

        for ((i, b) in g.packBtns.withIndex()) {
            val accent = cols[i]
            panel(c, g, b, accent)
            val n = Puzzle.SIZES[i]
            // little grid icon
            val gs = min(b.r.width(), b.r.height()) * 0.42f
            val gx = b.r.centerX() - gs / 2f
            val gy = b.r.top + b.r.height() * 0.1f
            line.color = withAlpha(accent, 0x90); line.strokeWidth = 1.5f * dp
            for (k in 0..n) {
                c.drawLine(gx + gs * k / n, gy, gx + gs * k / n, gy + gs, line)
                c.drawLine(gx, gy + gs * k / n, gx + gs, gy + gs * k / n, line)
            }
            fill.color = accent
            c.drawCircle(gx + gs * 0.5f / n, gy + gs * 0.5f / n, gs * 0.3f / n, fill)
            c.drawCircle(gx + gs * (n - 0.5f) / n, gy + gs * (n - 0.5f) / n, gs * 0.3f / n, fill)
            val ty = gy + gs + 36f * dp
            label(c, "${n}x$n", b.r.centerX(), ty, 30f * dp)
            if (i == 0) {
                text.textAlign = Paint.Align.LEFT
                label(c, "Easy", b.r.left + 16f * dp, b.r.top + 30f * dp, 17f * dp, accent)
                text.textAlign = Paint.Align.CENTER
            }
            val sy = b.r.bottom - 22f * dp
            starShape(c, b.r.centerX() - 34f * dp, sy - 6f * dp, 10f * dp, true)
            label(c, "${g.packStars(i)}/${Puzzle.LEVELS * 2}", b.r.centerX() + 14f * dp, sy, 18f * dp)
        }
        button(c, g, g.themesBtn, Themes.YELLOW, 24f * dp)
        text.textSize = 14f * dp; text.color = Color.argb(150, 255, 255, 255)
        c.drawText(g.resetBtn.label, g.resetBtn.r.centerX(), g.resetBtn.r.centerY() + 5f * dp, text)
    }

    // ---------------- level picker ----------------

    private fun drawLevels(c: Canvas, g: Game) {
        button(c, g, g.backBtn, Themes.CYAN, 20f * dp)
        soundIcon(c, g)
        val n = Puzzle.SIZES[g.pack]
        val accent = g.colours()[g.pack]
        glowText(c, "${n}x$n", g.w / 2f, g.backBtn.r.centerY() + 14f * dp, 40f * dp, accent)
        for ((i, b) in g.levelBtns.withIndex()) {
            val open = i < g.unlocked[g.pack]
            if (open) {
                val st = g.stars[g.pack][i]
                panel(c, g, b, if (st > 0) accent else Color.argb(200, 255, 255, 255))
                label(c, "${i + 1}", b.r.centerX(), b.r.centerY() + 2f * dp, 28f * dp)
                val sr = b.r.width() * 0.1f
                starShape(c, b.r.centerX() - sr * 1.2f, b.r.bottom - sr * 1.7f, sr, st >= 1)
                starShape(c, b.r.centerX() + sr * 1.2f, b.r.bottom - sr * 1.7f, sr, st >= 2)
            } else {
                val r = 16f * dp
                fill.color = surface(120)
                c.drawRoundRect(b.r, r, r, fill)
                line.color = Color.argb(60, 255, 255, 255); line.strokeWidth = 2f * dp
                c.drawRoundRect(b.r, r, r, line)
                padlock(c, b.r.centerX(), b.r.centerY(), b.r.width() * 0.22f)
            }
        }
    }

    private fun padlock(c: Canvas, x: Float, y: Float, s: Float) {
        line.color = Color.argb(110, 255, 255, 255); line.strokeWidth = s * 0.16f
        tmp.set(x - s * 0.45f, y - s * 0.95f, x + s * 0.45f, y - s * 0.05f)
        c.drawArc(tmp, 180f, 180f, false, line)
        fill.color = Color.argb(110, 255, 255, 255)
        tmp.set(x - s * 0.65f, y - s * 0.45f, x + s * 0.65f, y + s * 0.6f)
        c.drawRoundRect(tmp, s * 0.15f, s * 0.15f, fill)
    }

    // ---------------- colours (themes) ----------------

    private fun drawThemes(c: Canvas, g: Game) {
        button(c, g, g.backBtn, Themes.CYAN, 20f * dp)
        glowText(c, "Colours", g.w / 2f, g.backBtn.r.centerY() + 14f * dp, 40f * dp, Themes.YELLOW)
        for ((i, b) in g.themeBtns.withIndex()) {
            val th = Themes.ALL[i]
            val sel = i == g.theme
            tmp.set(b.r)
            val r = 22f * dp
            fill.color = th.bg
            c.drawRoundRect(tmp, r, r, fill)
            val edge = if (sel) th.colours[0] else Color.argb(90, 255, 255, 255)
            line.color = edge; line.strokeWidth = (if (sel) 4f else 2f) * dp
            if (sel) line.setShadowLayer(12f * dp, 0f, 0f, edge)
            c.drawRoundRect(tmp, r, r, line)
            line.clearShadowLayer()
            text.textAlign = Paint.Align.LEFT
            label(c, th.name, b.r.left + 22f * dp, b.r.top + 40f * dp, 24f * dp)
            text.textAlign = Paint.Align.CENTER
            val dots = th.colours.size
            val span = b.r.width() - 44f * dp
            val dr = min(span / dots * 0.36f, 14f * dp)
            for (k in 0 until dots) {
                val x = b.r.left + 22f * dp + span * (k + 0.5f) / dots
                val y = b.r.bottom - 32f * dp
                fill.color = withAlpha(th.colours[k], 0x50)
                c.drawCircle(x, y, dr * 1.5f, fill)
                fill.color = th.colours[k]
                c.drawCircle(x, y, dr, fill)
            }
            if (sel) {
                line.color = th.colours[0]; line.strokeWidth = 4f * dp
                val cx = b.r.right - 34f * dp; val cy = b.r.top + 32f * dp
                c.drawLine(cx - 10f * dp, cy, cx - 3f * dp, cy + 8f * dp, line)
                c.drawLine(cx - 3f * dp, cy + 8f * dp, cx + 11f * dp, cy - 9f * dp, line)
            }
        }
    }

    // ---------------- play ----------------

    private fun drawPlay(c: Canvas, g: Game) {
        val b = g.board ?: return
        val th = Themes.ALL[g.theme]
        val n = b.n
        soundIcon(c, g)
        val topY = g.soundBtn.r.centerY()
        glowText(c, "${n}x$n · Level ${g.level + 1}", g.w / 2f, topY + 12f * dp, 28f * dp, th.colours[g.pack])
        val total = n * n
        val pct = (b.filledCells() * 100) / total
        label(c, "Pairs ${b.joinedCount()}/${b.puzzle.colours}     Filled $pct%",
            g.w / 2f, topY + 52f * dp, 17f * dp, Color.argb(200, 255, 255, 255))

        for (col in 0 until b.puzzle.colours) {
            joined[col] = b.isJoined(col)
            age[col] = g.t - g.joinTime[col]
        }
        val since = g.t - g.solvedAt
        val flash = if (g.solvedAt >= 0f && since < 0.5f) 1f - since / 0.5f else 0f
        val shimmer = if (g.solvedAt >= 0f && since < 1.2f) since / 1.2f else -1f
        art.draw(
            c, g.boardRect, n, b.puzzle.node, b.paths, b.owner, th, g.t, joined, age,
            b.active, g.fingerX, g.fingerY, flash * 0.6f, shimmer
        )

        // bottom bar
        drawBarButton(c, g, g.playBackBtn, Themes.CYAN, 0)
        drawBarButton(c, g, g.undoBtn, Themes.GREEN, 1)
        drawBarButton(c, g, g.restartBtn, Themes.PINK, 2)
        drawBarButton(c, g, g.hintBtn, Themes.YELLOW, 3)

        if (g.solvedAt >= 0f && since > Game.SOLVED_BOX_DELAY) drawSolved(c, g, since - Game.SOLVED_BOX_DELAY)
        drawParticles(c, g)
    }

    private fun drawBarButton(c: Canvas, g: Game, b: Btn, color: Int, icon: Int) {
        panel(c, g, b, color)
        val cx = b.r.centerX(); val cy = b.r.top + b.r.height() * 0.4f
        val s = b.r.height() * 0.2f
        line.color = color; line.strokeWidth = 3.5f * dp
        fill.color = color
        when (icon) {
            0 -> { // back chevron
                c.drawLine(cx + s * 0.4f, cy - s, cx - s * 0.5f, cy, line)
                c.drawLine(cx - s * 0.5f, cy, cx + s * 0.4f, cy + s, line)
            }
            1 -> { // undo: hook arrow
                tmp.set(cx - s * 0.6f, cy - s * 0.7f, cx + s * 1f, cy + s * 0.9f)
                c.drawArc(tmp, -90f, 230f, false, line)
                c.drawLine(cx + s * 0.2f, cy - s * 0.7f, cx - s * 0.8f, cy - s * 0.7f, line)
                c.drawLine(cx - s * 0.8f, cy - s * 0.7f, cx - s * 0.35f, cy - s * 1.15f, line)
                c.drawLine(cx - s * 0.8f, cy - s * 0.7f, cx - s * 0.35f, cy - s * 0.25f, line)
            }
            2 -> { // restart: circle arrow
                tmp.set(cx - s, cy - s, cx + s, cy + s)
                c.drawArc(tmp, -60f, 300f, false, line)
                val ax = cx + s * cos(Math.toRadians(-60.0)).toFloat()
                val ay = cy + s * sin(Math.toRadians(-60.0)).toFloat()
                c.drawLine(ax, ay, ax - s * 0.6f, ay - s * 0.05f, line)
                c.drawLine(ax, ay, ax + s * 0.05f, ay + s * 0.6f, line)
            }
            else -> { // hint: light bulb
                c.drawCircle(cx, cy - s * 0.25f, s * 0.75f, line)
                c.drawLine(cx - s * 0.35f, cy + s * 0.75f, cx + s * 0.35f, cy + s * 0.75f, line)
                c.drawLine(cx - s * 0.25f, cy + s * 1.05f, cx + s * 0.25f, cy + s * 1.05f, line)
            }
        }
        label(c, b.label, cx, b.r.bottom - 14f * dp, 17f * dp)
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
        fill.color = Color.argb((150 * k).toInt(), 4, 6, 20)
        c.drawRect(0f, 0f, g.w, g.h, fill)
        val cx = g.w / 2f
        val boxTop = g.h * 0.5f - 190f * dp
        tmp.set(cx - 180f * dp, boxTop, cx + 180f * dp, g.levelsBtn.r.bottom + 24f * dp)
        fill.color = surface((235 * k).toInt())
        c.drawRoundRect(tmp, 28f * dp, 28f * dp, fill)
        val accent = g.colours()[g.pack]
        line.color = accent; line.strokeWidth = 3f * dp
        line.setShadowLayer(14f * dp, 0f, 0f, accent)
        c.drawRoundRect(tmp, 28f * dp, 28f * dp, line)
        line.clearShadowLayer()

        glowText(c, if (g.solvedStars == 2) "Perfect!" else "Solved!", cx, boxTop + 62f * dp, 42f * dp, Themes.PINK)
        // stars pop in one after the other
        for (i in 0 until 2) {
            val st = t - 0.2f - i * 0.25f
            val on = i < g.solvedStars && st > 0f
            var sc = 1f
            if (on && st < 0.3f) sc = 0.4f + 1.0f * (st / 0.3f) - 0.4f * (st / 0.3f) * (st / 0.3f)
            starShape(c, cx + (i - 0.5f) * 90f * dp, boxTop + 130f * dp, 34f * dp * sc, on)
        }
        if (g.solvedStars == 1) {
            label(c, "Fill every square for a bonus star", cx, boxTop + 196f * dp, 15f * dp, Color.argb(210, 255, 255, 255))
        }
        val last = g.level + 1 >= Puzzle.LEVELS
        button(c, g, g.nextBtn, Themes.GREEN, 26f * dp, if (last) "All done!" else "Next level")
        if (g.solvedStars == 1) button(c, g, g.keepBtn, Themes.YELLOW, 19f * dp)
        else button(c, g, g.replayBtn, Themes.YELLOW, 19f * dp)
        button(c, g, g.levelsBtn, Themes.CYAN, 19f * dp)
    }

    // ---------------- reset box ----------------

    private fun drawConfirm(c: Canvas, g: Game) {
        fill.color = Color.argb(190, 4, 6, 20)
        c.drawRect(0f, 0f, g.w, g.h, fill)
        val cx = g.w / 2f
        tmp.set(cx - 175f * dp, g.h / 2f - 130f * dp, cx + 175f * dp, g.h / 2f + 112f * dp)
        fill.color = surface(255)
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, fill)
        line.color = Themes.PINK; line.strokeWidth = 3f * dp
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, line)
        label(c, "Reset progress?", cx, g.h / 2f - 74f * dp, 28f * dp)
        label(c, "All stars and open levels", cx, g.h / 2f - 34f * dp, 17f * dp, Color.argb(210, 255, 255, 255))
        label(c, "will be cleared.", cx, g.h / 2f - 10f * dp, 17f * dp, Color.argb(210, 255, 255, 255))
        button(c, g, g.noBtn, Themes.GREEN, 18f * dp)
        button(c, g, g.yesBtn, Themes.PINK, 18f * dp)
    }
}
