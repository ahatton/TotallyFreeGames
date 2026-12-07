package com.totallyfreegames.neonwhiskers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import kotlin.math.min
import kotlin.math.sin

/** Draws every screen. Reads the game's state; never changes it. */
class Renderer(private val dp: Float) {
    private val scenery = Scenery()
    private val art = WorldArt()
    private val tilePose = Pose()
    private val sceneBuf = FloatArray(2)

    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textAlign = Paint.Align.CENTER; color = Color.WHITE }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Color.argb(210, 255, 255, 255) }
    private val dim = Paint().apply { color = Color.argb(165, 4, 6, 18) }
    private val path = Path()
    private val rect = RectF()
    private var rainbowShader: SweepGradient? = null

    fun draw(c: Canvas, g: Game) {
        val w = g.W; val h = g.H; val gy = g.groundY
        val running = g.state == Game.State.PLAYING || g.state == Game.State.PAUSED ||
            g.state == Game.State.ENDING || g.state == Game.State.RESULTS
        val scroll = if (running) g.camX else g.idleScroll
        val sceneT = if (running) g.runTime else g.time * 0.5f
        drawBackground(c, g, w, h, gy, scroll, sceneT)

        when (g.state) {
            Game.State.TITLE -> drawTitle(c, g)
            Game.State.DRESSUP -> drawDressUp(c, g)
            else -> {
                drawWorld(c, g, gy, sceneT)
                drawCat(c, g)
                drawParticles(c, g)
                if (g.state == Game.State.ENDING || g.state == Game.State.RESULTS) drawSleepZ(c, g)
                if (g.state != Game.State.RESULTS) drawHud(c, g)
                if (g.state == Game.State.PAUSED) drawPause(c, g)
                if (g.state == Game.State.RESULTS) drawResults(c, g)
            }
        }
    }

    private fun drawBackground(c: Canvas, g: Game, w: Float, h: Float, gy: Float, scroll: Float, t: Float) {
        scenery.sceneAt(t, sceneBuf)
        val i = sceneBuf[0].toInt()
        val fade = sceneBuf[1]
        scenery.draw(c, i, w, h, gy, scroll, g.time, dp)
        if (fade > 0f) {
            c.saveLayerAlpha(0f, 0f, w, h, (fade * 255).toInt())
            scenery.draw(c, (i + 1) % scenery.scenes.size, w, h, gy, scroll, g.time, dp)
            c.restore()
        }
    }

    private fun currentScene(g: Game): Scenery.Scene {
        scenery.sceneAt(g.runTime, sceneBuf)
        val i = sceneBuf[0].toInt()
        return scenery.scenes[if (sceneBuf[1] > 0.5f) (i + 1) % scenery.scenes.size else i]
    }

    // ---------------------------------------------------------------- world

    private fun drawWorld(c: Canvas, g: Game, gy: Float, t: Float) {
        val s = currentScene(g)
        val cam = g.camX
        val right = g.W
        g.world.bed?.let { b ->
            val x = b.x - cam
            if (x > -b.w && x < right + b.w) art.bed(c, x, gy, b.w, b.h)
        }
        for (o in g.world.obstacles) {
            val x = o.x - cam
            if (x < -o.w || x > right + o.w) continue
            when (o.kind) {
                Thing.PUDDLE -> art.puddle(c, x, gy, o.w, o.h, s.puddle, g.time + o.t)
                Thing.PLANT, Thing.TALL_PLANT -> art.plant(c, x, gy, o.w, o.h, s.plant, s.flower)
                Thing.DOG -> art.dog(c, x, gy, o.w, o.h, s.dog, o.awake > 0f, g.time + o.t, dp)
            }
        }
        for (th in g.world.treats) {
            if (th.hit) continue
            val x = th.x - cam
            if (x < -th.w || x > right + th.w) continue
            val y = gy - th.y + sin(g.time * 3f + th.t) * 3f * dp
            when (th.kind) {
                Thing.FISH -> art.fish(c, x, y, th.w, false, sin(g.time * 5f + th.t) * 8f)
                Thing.GOLD_FISH -> art.fish(c, x, y, th.w * 1.15f, true, sin(g.time * 5f + th.t) * 8f)
                Thing.HEART -> art.heart(c, x, y, th.w * 0.8f * (1f + 0.08f * sin(g.time * 6f)), Pal.HEART)
                else -> art.power(c, th.kind, x, y, th.w * 0.5f, g.time)
            }
        }
    }

    private fun drawCat(c: Canvas, g: Game) {
        val x = g.catScreenX
        val feet = g.groundY - g.catY
        val size = g.catSize
        // blink while invulnerable after a bump
        val blink = g.state == Game.State.PLAYING && g.invuln > 0f && g.power != Thing.SHIELD &&
            ((g.invuln * 10f).toInt() % 2 == 1)
        if (blink) c.saveLayerAlpha(0f, 0f, g.W, g.H, 110)
        if (g.power == Thing.SUPER) {
            fill.color = alpha(Pal.GOLD, (70 + 40 * sin(g.time * 10f)).toInt())
            rect.set(x - size * 0.45f, g.groundY - size * 0.05f, x + size * 0.55f, g.groundY + size * 0.05f)
            c.drawOval(rect, fill)
        }
        g.critter.draw(c, x, feet, size, g.pose, g.glow(), g.hat)
        if (blink) c.restore()
        if (g.power == Thing.SHIELD) art.shieldBubble(c, x + size * 0.06f, feet - size * 0.42f, size * 0.72f, g.time)
    }

    private fun drawParticles(c: Canvas, g: Game) {
        for (p in g.particles.items) {
            if (p.life <= 0f) continue
            val a = (255 * (p.life / p.max)).toInt()
            val x = p.x - g.camX
            fill.color = alpha(p.color, a)
            when (p.shape) {
                1 -> art.star(c, x, p.y, p.size * 1.6f, alpha(p.color, a))
                2 -> art.heart(c, x, p.y, p.size * 2f, alpha(p.color, a), glow = false)
                else -> c.drawCircle(x, p.y, p.size, fill)
            }
        }
    }

    /** Floating "z"s above the sleeping cat. */
    private fun drawSleepZ(c: Canvas, g: Game) {
        val sleeping = g.pose.kind == Pose.SLEEP || (g.pose.kind == Pose.SIT && g.pose.eyes == Pose.EYES_CLOSED)
        if (!sleeping) return
        val x = g.catScreenX + g.catSize * 0.3f
        val y = g.groundY - g.catY - g.catSize * (if (g.pose.kind == Pose.SLEEP) 0.6f else 1.0f)
        for (k in 0..2) {
            val f = (g.time * 0.4f + k / 3f) % 1f
            text.textSize = (16f + 14f * f) * dp
            text.alpha = ((1f - f) * 255).toInt()
            text.setShadowLayer(8f * dp, 0f, 0f, Pal.LILAC)
            c.drawText("z", x + f * g.catSize * 0.6f, y - f * g.catSize * 0.9f, text)
        }
        text.alpha = 255
        text.clearShadowLayer()
        if (g.napped) {
            // twinkling stars around the bed
            for (k in 0 until 6) {
                val a = 0.5f + 0.5f * sin(g.time * 3f + k * 1.3f)
                art.star(c, g.catScreenX + (hash01(k, 61) - 0.5f) * g.catSize * 2.4f,
                    g.groundY - g.catSize * (0.4f + hash01(k, 62) * 1.0f), (4f + 4f * a) * dp, alpha(Pal.GOLD, (a * 230).toInt()))
            }
        }
    }

    // ---------------------------------------------------------------- HUD

    private fun glowText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER) {
        text.textAlign = align
        text.textSize = size
        text.color = Color.WHITE
        text.setShadowLayer(size * 0.35f, 0f, 0f, color)
        c.drawText(s, x, y, text)
        text.setShadowLayer(size * 0.1f, 0f, 0f, color)
        c.drawText(s, x, y, text)
        text.clearShadowLayer()
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawHud(c: Canvas, g: Game) {
        val top = 16f * dp
        val left = g.hud.insetL + 24f * dp
        if (g.diff.canLose) {
            val hs = 34f * dp
            for (i in 0 until g.diff.hearts) {
                val hx = left + hs * 0.6f + i * hs * 1.15f
                val full = i < g.hearts
                val pulse = if (full && g.hurtFlash > 0f && i == g.hearts) 1.3f else 1f
                art.heart(c, hx, top + hs * 0.55f, hs * pulse, if (full) Pal.HEART else Color.argb(60, 255, 80, 120), full)
            }
        } else {
            // nap-bed progress bar
            val bx0 = left + 10f * dp
            val bx1 = left + g.W * 0.28f
            val by = top + 24f * dp
            line.clearShadowLayer()
            line.color = Color.argb(70, 255, 255, 255); line.strokeWidth = 10f * dp
            c.drawLine(bx0, by, bx1, by, line)
            val f = (g.camX / g.goalCam).coerceIn(0f, 1f)
            line.color = Pal.LILAC; line.setShadowLayer(8f * dp, 0f, 0f, Pal.LILAC)
            c.drawLine(bx0, by, bx0 + (bx1 - bx0) * f, by, line)
            line.clearShadowLayer()
            // bed icon at the end
            art.bed(c, bx1 + 22f * dp, by + 8f * dp, 34f * dp, 10f * dp)
            // cat face at progress
            val cx = bx0 + (bx1 - bx0) * f
            fill.color = mix(g.glow(), Color.WHITE, 0.5f)
            path.reset()
            path.moveTo(cx - 11f * dp, by - 4f * dp); path.lineTo(cx - 9f * dp, by - 17f * dp); path.lineTo(cx - 2f * dp, by - 9f * dp)
            path.moveTo(cx + 11f * dp, by - 4f * dp); path.lineTo(cx + 9f * dp, by - 17f * dp); path.lineTo(cx + 2f * dp, by - 9f * dp)
            c.drawPath(path, fill)
            c.drawCircle(cx, by, 11f * dp, fill)
            fill.color = Color.rgb(28, 16, 48)
            c.drawCircle(cx - 4f * dp, by - 1f * dp, 2f * dp, fill)
            c.drawCircle(cx + 4f * dp, by - 1f * dp, 2f * dp, fill)
        }

        // fish count + distance (hidden under the pause menu, whose heading sits there)
        if (g.state != Game.State.PAUSED) {
            val fx = g.W / 2f
            art.fish(c, fx - 44f * dp, top + 22f * dp, 40f * dp, false)
            glowText(c, "${g.fish}", fx - 16f * dp, top + 34f * dp, 32f * dp, Pal.FISH, Paint.Align.LEFT)
            small.textSize = 14f * dp
            c.drawText("${g.metres.toInt()} m", fx, top + 58f * dp, small)
        }

        // pause button
        val p = g.hud.pause
        fill.color = Color.argb(70, 20, 30, 60)
        c.drawRoundRect(p, 12f * dp, 12f * dp, fill)
        line.color = Pal.CYAN; line.strokeWidth = 2f * dp; line.setShadowLayer(6f * dp, 0f, 0f, Pal.CYAN)
        c.drawRoundRect(p, 12f * dp, 12f * dp, line)
        line.clearShadowLayer()
        fill.color = Color.WHITE
        val bw = p.width() * 0.14f
        c.drawRoundRect(p.centerX() - bw * 1.8f, p.top + p.height() * 0.28f, p.centerX() - bw * 0.8f, p.bottom - p.height() * 0.28f, 3f * dp, 3f * dp, fill)
        c.drawRoundRect(p.centerX() + bw * 0.8f, p.top + p.height() * 0.28f, p.centerX() + bw * 1.8f, p.bottom - p.height() * 0.28f, 3f * dp, 3f * dp, fill)

        // power-up timer ring
        if (g.power != 0) {
            val r = p.height() * 0.5f
            val px = p.left - r - 18f * dp
            val py = p.centerY()
            fill.color = Color.argb(70, 20, 30, 60)
            c.drawCircle(px, py, r, fill)
            art.power(c, g.power, px, py, r, g.time, bubble = false)
            line.color = Pal.CYAN; line.strokeWidth = 4f * dp
            rect.set(px - r, py - r, px + r, py + r)
            c.drawArc(rect, -90f, 360f * (g.powerT / g.powerMax).coerceIn(0f, 1f), false, line)
        }
    }

    // ---------------------------------------------------------------- buttons

    private fun button(c: Canvas, b: Btn, color: Int, filled: Boolean = false, size: Float = 20f * dp) {
        val r = min(b.r.height() * 0.5f, 22f * dp)
        fill.color = if (filled) color else Color.argb(200, 12, 16, 40)
        c.drawRoundRect(b.r, r, r, fill)
        line.color = color; line.strokeWidth = 2.5f * dp; line.setShadowLayer(10f * dp, 0f, 0f, color)
        c.drawRoundRect(b.r, r, r, line)
        line.clearShadowLayer()
        text.textSize = size
        text.color = if (filled) Color.rgb(30, 10, 40) else Color.WHITE
        if (b.sub.isEmpty()) {
            c.drawText(b.label, b.r.centerX(), b.r.centerY() + size * 0.36f, text)
        } else {
            c.drawText(b.label, b.r.centerX(), b.r.centerY() + size * 0.05f, text)
            small.textSize = size * 0.62f
            small.color = if (filled) Color.argb(220, 30, 10, 40) else Color.argb(200, 255, 255, 255)
            c.drawText(b.sub, b.r.centerX(), b.r.centerY() + size * 0.85f, small)
            small.color = Color.argb(210, 255, 255, 255)
        }
        text.color = Color.WHITE
    }

    private fun iconButton(c: Canvas, b: Btn, on: Boolean, music: Boolean) {
        val cx = b.r.centerX(); val cy = b.r.centerY(); val r = b.r.width() / 2f
        fill.color = Color.argb(150, 12, 16, 40)
        c.drawCircle(cx, cy, r, fill)
        val col = if (on) Pal.CYAN else Color.argb(120, 255, 255, 255)
        line.color = col; line.strokeWidth = 2.5f * dp; line.setShadowLayer(8f * dp, 0f, 0f, col)
        c.drawCircle(cx, cy, r, line)
        line.clearShadowLayer()
        fill.color = Color.WHITE
        if (music) {
            // a quaver
            c.drawCircle(cx - r * 0.18f, cy + r * 0.28f, r * 0.17f, fill)
            line.color = Color.WHITE; line.strokeWidth = 3f * dp
            c.drawLine(cx - r * 0.03f, cy + r * 0.28f, cx - r * 0.03f, cy - r * 0.38f, line)
            c.drawLine(cx - r * 0.03f, cy - r * 0.38f, cx + r * 0.3f, cy - r * 0.18f, line)
        } else {
            path.reset()
            path.moveTo(cx - r * 0.42f, cy - r * 0.15f); path.lineTo(cx - r * 0.2f, cy - r * 0.15f)
            path.lineTo(cx + r * 0.08f, cy - r * 0.4f); path.lineTo(cx + r * 0.08f, cy + r * 0.4f)
            path.lineTo(cx - r * 0.2f, cy + r * 0.15f); path.lineTo(cx - r * 0.42f, cy + r * 0.15f); path.close()
            c.drawPath(path, fill)
            if (on) {
                line.color = Color.WHITE; line.strokeWidth = 2.5f * dp
                rect.set(cx - r * 0.1f, cy - r * 0.3f, cx + r * 0.38f, cy + r * 0.3f)
                c.drawArc(rect, -50f, 100f, false, line)
            }
        }
        if (!on) {
            line.color = Pal.HEART; line.strokeWidth = 3.5f * dp
            c.drawLine(cx - r * 0.5f, cy - r * 0.5f, cx + r * 0.5f, cy + r * 0.5f, line)
        }
    }

    // ---------------------------------------------------------------- screens

    private fun drawTitle(c: Canvas, g: Game) {
        val hud = g.hud
        button(c, hud.games, Pal.CYAN, size = 18f * dp)
        iconButton(c, hud.sound, g.soundOn, false)
        iconButton(c, hud.music, g.musicOn, true)

        val bob = sin(g.time * 2f) * 4f * dp
        glowText(c, "Neon Whiskers", g.W / 2f, g.H * 0.17f + bob, min(56f * dp, g.H * 0.11f), Pal.PINK)

        // the cat runs in place on the ground
        g.critter.draw(c, hud.titleCatX, g.groundY, hud.titleCatSize, g.pose, g.glow(), g.hat)

        // best score and lifetime fish, above the cat
        small.textSize = 16f * dp
        c.drawText("Best (${g.diff.name})", hud.titleCatX, g.H * 0.3f, small)
        glowText(c, "${g.best()}", hud.titleCatX, g.H * 0.3f + 34f * dp, 30f * dp, Pal.GOLD)
        art.fish(c, hud.titleCatX - 34f * dp, g.H * 0.3f + 58f * dp, 26f * dp, false)
        small.textAlign = Paint.Align.LEFT
        c.drawText("${g.fishTotal} fish", hud.titleCatX - 16f * dp, g.H * 0.3f + 64f * dp, small)
        small.textAlign = Paint.Align.CENTER

        // difficulty pills
        small.textSize = 15f * dp
        val pillTop = hud.diffs[0].r.top
        c.drawText("How tricky?", (hud.diffs[0].r.left + hud.diffs[2].r.right) / 2f, pillTop - 10f * dp, small)
        val pillCols = intArrayOf(Pal.MINT, Pal.CYAN, 0xFFFF9A2E.toInt())
        for (i in 0 until 3) button(c, hud.diffs[i], pillCols[i], filled = i == g.difficulty, size = 20f * dp)

        // play
        val pulse = 1f + 0.03f * sin(g.time * 4f)
        c.save()
        c.scale(pulse, pulse, hud.play.r.centerX(), hud.play.r.centerY())
        button(c, hud.play, Pal.PINK, filled = true, size = 34f * dp)
        c.restore()
        button(c, hud.dress, Pal.LILAC, size = 20f * dp)
        button(c, hud.reset, Color.argb(150, 200, 200, 230), size = 15f * dp)

        if (g.resetMsgT > 0f) {
            text.alpha = (min(1f, g.resetMsgT) * 255).toInt()
            glowText(c, "Progress reset", hud.titleCatX, g.H * 0.22f, 22f * dp, Pal.MINT)
            text.alpha = 255
        }
        if (g.confirmReset) drawConfirmReset(c, g)
    }

    /** The are-you-sure box for resetting progress. */
    private fun drawConfirmReset(c: Canvas, g: Game) {
        dim.alpha = 245
        c.drawRect(0f, 0f, g.W, g.H, dim)
        dim.alpha = 165
        val cx = g.W / 2f
        glowText(c, "Reset all progress?", cx, g.H * 0.27f, min(44f * dp, g.H * 0.09f), Pal.HEART)
        small.textSize = 19f * dp
        c.drawText("Best scores and fish go back to 0,", cx, g.H * 0.41f, small)
        c.drawText("and the hats you earned lock again.", cx, g.H * 0.41f + 28f * dp, small)
        c.drawText("This can't be undone.", cx, g.H * 0.41f + 62f * dp, small)
        button(c, g.hud.confirmBtns[0], Pal.MINT, filled = true, size = 22f * dp)
        button(c, g.hud.confirmBtns[1], Pal.HEART, size = 22f * dp)
    }

    private fun drawPause(c: Canvas, g: Game) {
        c.drawRect(0f, 0f, g.W, g.H, dim)
        val hud = g.hud
        glowText(c, "Paused", g.W / 2f, hud.pauseBtns[0].r.top - 22f * dp, 40f * dp, Pal.CYAN)
        for (b in hud.pauseBtns) {
            when (b.id) {
                Hud.B_SOUND -> b.label = if (g.soundOn) "Sound: On" else "Sound: Off"
                Hud.B_MUSIC -> b.label = if (g.musicOn) "Music: On" else "Music: Off"
            }
            val col = when (b.id) { Hud.B_RESUME -> Pal.PINK; Hud.B_HOME -> Pal.LILAC; else -> Pal.CYAN }
            button(c, b, col, filled = b.id == Hud.B_RESUME, size = 20f * dp)
        }
    }

    private fun drawResults(c: Canvas, g: Game) {
        val a = min(1f, g.resultsT / 0.5f)
        dim.alpha = (165 * a).toInt()
        c.drawRect(0f, 0f, g.W, g.H, dim)
        dim.alpha = 165
        val cx = g.W * 0.62f
        val title = if (g.napped) "Nap time!" else "Out of hearts!"
        glowText(c, title, cx, g.H * 0.18f, min(52f * dp, g.H * 0.1f), if (g.napped) Pal.LILAC else Pal.PINK)

        // stats row
        val y = g.H * 0.36f
        val col = g.W * 0.16f
        art.fish(c, cx - col - 34f * dp, y - 10f * dp, 40f * dp, false)
        glowText(c, "${g.lastFish}", cx - col + 8f * dp, y, 34f * dp, Pal.FISH)
        glowText(c, "${g.lastMetres} m", cx, y, 34f * dp, Pal.CYAN)
        glowText(c, "${g.lastScore}", cx + col, y, 34f * dp, Pal.GOLD)
        small.textSize = 14f * dp
        c.drawText("fish", cx - col, y + 24f * dp, small)
        c.drawText("distance", cx, y + 24f * dp, small)
        c.drawText("score", cx + col, y + 24f * dp, small)

        if (g.newBest) {
            val s = 1f + 0.06f * sin(g.time * 6f)
            c.save(); c.scale(s, s, cx, g.H * 0.5f)
            glowText(c, "NEW BEST!", cx, g.H * 0.52f, 30f * dp, Pal.GOLD)
            c.restore()
        } else {
            small.textSize = 18f * dp
            c.drawText("Best: ${g.best()}", cx, g.H * 0.51f, small)
        }

        // hats
        small.textSize = 18f * dp
        if (g.unlockedHat >= 0) {
            glowText(c, "New hat: ${Hats.NAMES[g.unlockedHat]}!", cx, g.H * 0.63f, 24f * dp, Pal.MINT)
            tilePose.set(Pose.STAND, Pose.EYES_HAPPY); tilePose.t = g.time
            val s = g.H * 0.13f
            g.critter.draw(c, cx + g.W * 0.27f, g.H * 0.68f, s, tilePose, g.glow(), g.unlockedHat)
        } else {
            val next = Hats.next(g.fishTotal)
            if (next >= 0) {
                val need = Hats.COSTS[next] - g.fishTotal
                c.drawText("$need more fish for the ${Hats.NAMES[next]}!", cx, g.H * 0.65f, small)
            } else {
                c.drawText("${g.fishTotal} fish in total. Every hat is yours!", cx, g.H * 0.65f, small)
            }
        }

        if (g.resultsT > 0.8f) {
            button(c, g.hud.resultBtns[0], Pal.PINK, filled = true, size = 24f * dp)
            button(c, g.hud.resultBtns[1], Pal.LILAC, size = 24f * dp)
        }
    }

    private fun drawDressUp(c: Canvas, g: Game) {
        c.drawRect(0f, 0f, g.W, g.H, dim)
        val hud = g.hud
        button(c, hud.done, Pal.CYAN, size = 18f * dp)
        glowText(c, "Dress up", g.W / 2f, 52f * dp, 38f * dp, Pal.LILAC)
        // fish total, top right
        val rx = g.W - hud.insetR - 24f * dp
        small.textSize = 18f * dp; small.textAlign = Paint.Align.RIGHT
        c.drawText("${g.fishTotal} fish", rx, 46f * dp, small)
        small.textAlign = Paint.Align.CENTER
        art.fish(c, rx - 90f * dp, 40f * dp, 30f * dp, false)

        // pedestal + cat
        fill.color = alpha(g.glow(), 50)
        rect.set(hud.dressCatX - hud.dressCatSize * 0.8f, hud.dressCatFeet - 10f * dp, hud.dressCatX + hud.dressCatSize * 0.8f, hud.dressCatFeet + 14f * dp)
        c.drawOval(rect, fill)
        g.critter.draw(c, hud.dressCatX, hud.dressCatFeet, hud.dressCatSize, g.pose, g.glow(), g.hat)
        small.textSize = 17f * dp
        val label = Looks.NAMES[g.colour] + (if (g.hat > 0) " + " + Hats.NAMES[g.hat] else "")
        c.drawText(label, hud.dressCatX, hud.dressCatFeet + 42f * dp, small)

        // tabs
        for ((i, b) in hud.tabs.withIndex()) button(c, b, Pal.LILAC, filled = g.dressTab == i, size = 20f * dp)

        // grid
        for (i in 0 until 10) {
            val r = hud.swatches[i].r
            val selected = if (g.dressTab == 0) g.colour == i else g.hat == i
            fill.color = Color.argb(150, 12, 16, 40)
            c.drawRoundRect(r, 16f * dp, 16f * dp, fill)
            if (g.dressTab == 0) {
                val cr = r.width() * 0.32f
                if (i == Looks.RAINBOW) {
                    val sh = rainbowShader ?: SweepGradient(0f, 0f, intArrayOf(
                        0xFFFF5F5F.toInt(), 0xFFFFE45C.toInt(), 0xFF5CFFB0.toInt(), 0xFF5CB8FF.toInt(),
                        0xFFB98CFF.toInt(), 0xFFFF5FD2.toInt(), 0xFFFF5F5F.toInt()), null).also { rainbowShader = it }
                    c.save(); c.translate(r.centerX(), r.centerY()); c.rotate(g.time * 60f)
                    fill.shader = sh; fill.color = Color.WHITE
                    c.drawCircle(0f, 0f, cr, fill)
                    fill.shader = null
                    c.restore()
                } else {
                    fill.color = mix(Looks.COLORS[i], Color.WHITE, 0.4f)
                    c.drawCircle(r.centerX(), r.centerY(), cr, fill)
                    line.color = Looks.COLORS[i]; line.strokeWidth = 3f * dp
                    line.setShadowLayer(10f * dp, 0f, 0f, Looks.COLORS[i])
                    c.drawCircle(r.centerX(), r.centerY(), cr, line)
                    line.clearShadowLayer()
                }
            } else {
                tilePose.set(Pose.STAND, Pose.EYES_OPEN); tilePose.t = g.time
                val s = r.width() * 0.62f
                g.critter.draw(c, r.centerX() - s * 0.02f, r.bottom - r.height() * 0.1f, s, tilePose, g.glow(), i)
                if (!Hats.unlocked(i, g.fishTotal)) {
                    fill.color = Color.argb(170, 6, 8, 22)
                    c.drawRoundRect(r, 16f * dp, 16f * dp, fill)
                    padlock(c, r.centerX(), r.centerY() - r.height() * 0.08f, r.width() * 0.16f)
                    art.fish(c, r.centerX() - 22f * dp, r.bottom - r.height() * 0.16f, 22f * dp, false)
                    small.textSize = 15f * dp; small.textAlign = Paint.Align.LEFT
                    c.drawText("${Hats.COSTS[i]}", r.centerX() - 8f * dp, r.bottom - r.height() * 0.16f + 5f * dp, small)
                    small.textAlign = Paint.Align.CENTER
                }
            }
            val col = if (selected) Color.WHITE else Color.argb(70, 200, 180, 255)
            line.color = col; line.strokeWidth = (if (selected) 4f else 2f) * dp
            if (selected) line.setShadowLayer(10f * dp, 0f, 0f, g.glow())
            c.drawRoundRect(r, 16f * dp, 16f * dp, line)
            line.clearShadowLayer()
        }

        if (g.lockedT > 0f && g.lockedIdx >= 0) {
            val need = Hats.COSTS[g.lockedIdx] - g.fishTotal
            small.textSize = 18f * dp
            small.alpha = (min(1f, g.lockedT) * 255).toInt()
            c.drawText("Collect $need more fish for the ${Hats.NAMES[g.lockedIdx]}!",
                hud.dressCatX, g.H * 0.2f, small)
            small.alpha = 210
        }
    }

    private fun padlock(c: Canvas, x: Float, y: Float, s: Float) {
        line.color = Color.WHITE; line.strokeWidth = s * 0.25f
        rect.set(x - s * 0.6f, y - s * 1.3f, x + s * 0.6f, y)
        c.drawArc(rect, 180f, 180f, false, line)
        fill.color = Pal.GOLD
        rect.set(x - s, y - s * 0.6f, x + s, y + s * 0.9f)
        c.drawRoundRect(rect, s * 0.25f, s * 0.25f, fill)
        fill.color = Color.rgb(60, 40, 20)
        c.drawCircle(x, y + s * 0.1f, s * 0.18f, fill)
    }
}
