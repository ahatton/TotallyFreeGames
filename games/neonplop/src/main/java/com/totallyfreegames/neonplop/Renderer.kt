package com.totallyfreegames.neonplop

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.totallyfreegames.neonplop.PoopArt.Companion.withAlpha
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Draws every screen. Reads [Game] state only. */
class Renderer(private val dp: Float) {
    private val art = PoopArt()
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textAlign = Paint.Align.CENTER }
    private val tmp = RectF()
    private val path = Path()
    private val surface = Color.rgb(20, 26, 58)
    /** A still world used to draw the toilet on the title screen. */
    private val decor = World(Level(1300f), false)
    private val previewCfg = PalConfig()

    fun draw(c: Canvas, g: Game) {
        c.drawColor(PoopArt.NAVY)
        when (g.screen) {
            Game.Screen.TITLE -> drawTitle(c, g)
            Game.Screen.MAP -> drawMap(c, g)
            Game.Screen.PLAY -> drawPlay(c, g)
            Game.Screen.PAL -> drawPal(c, g)
        }
        if (g.screen != Game.Screen.PAL) drawParticles(c, g, ui = true)
        if (g.confirmReset) drawConfirm(c, g)
    }

    // ================= shared bits =================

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

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE, align: Paint.Align = Paint.Align.CENTER) {
        text.textSize = size; text.color = color; text.textAlign = align
        c.drawText(s, x, y, text)
        text.textAlign = Paint.Align.CENTER
    }

    /** Fits [s] into [maxW] by shrinking the text. */
    private fun fitSize(s: String, size: Float, maxW: Float): Float {
        text.textSize = size
        val tw = text.measureText(s)
        return if (tw > maxW) size * maxW / tw else size
    }

    private fun panel(c: Canvas, g: Game, b: Btn, color: Int, alphaFill: Int = 220, glow: Boolean = true) {
        val pressed = g.pressed === b && g.t - g.pressedT < 0.2f
        tmp.set(b.r)
        if (pressed) tmp.inset(3f * dp, 3f * dp)
        val r = min(tmp.height() * 0.3f, 22f * dp)
        fill.color = withAlpha(surface, alphaFill)
        c.drawRoundRect(tmp, r, r, fill)
        line.color = color
        line.strokeWidth = 3f * dp
        if (glow) line.setShadowLayer(10f * dp, 0f, 0f, color)
        c.drawRoundRect(tmp, r, r, line)
        line.clearShadowLayer()
    }

    private fun button(c: Canvas, g: Game, b: Btn, color: Int, s: String = b.label, size: Float = 26f * dp) {
        panel(c, g, b, color)
        val fs = fitSize(s, size, b.r.width() - 20f * dp)
        label(c, s, b.r.centerX(), b.r.centerY() + fs * 0.36f, fs)
    }

    private fun soundIcon(c: Canvas, g: Game, b: Btn, on: Boolean) {
        panel(c, g, b, PoopArt.CYAN)
        val cx = b.r.centerX() - 6f * dp
        val cy = b.r.centerY()
        val s = b.r.height() * 0.18f
        path.reset()
        path.moveTo(cx - s * 1.4f, cy - s * 0.6f)
        path.lineTo(cx - s * 0.5f, cy - s * 0.6f)
        path.lineTo(cx + s * 0.6f, cy - s * 1.5f)
        path.lineTo(cx + s * 0.6f, cy + s * 1.5f)
        path.lineTo(cx - s * 0.5f, cy + s * 0.6f)
        path.lineTo(cx - s * 1.4f, cy + s * 0.6f)
        path.close()
        fill.color = Color.WHITE
        c.drawPath(path, fill)
        line.color = Color.WHITE; line.strokeWidth = 3f * dp
        if (on) {
            tmp.set(cx - s * 0.2f, cy - s * 1.3f, cx + s * 2.2f, cy + s * 1.3f)
            c.drawArc(tmp, -45f, 90f, false, line)
        } else {
            line.color = 0xFFFF5A6A.toInt()
            c.drawLine(cx + s * 1.2f, cy - s * 0.8f, cx + s * 2.6f, cy + s * 0.8f, line)
            c.drawLine(cx + s * 2.6f, cy - s * 0.8f, cx + s * 1.2f, cy + s * 0.8f, line)
        }
    }

    private fun lock(c: Canvas, cx: Float, cy: Float, s: Float, color: Int = Color.WHITE) {
        line.color = color; line.strokeWidth = s * 0.18f
        tmp.set(cx - s * 0.35f, cy - s * 0.85f, cx + s * 0.35f, cy - s * 0.05f)
        c.drawArc(tmp, 180f, 180f, false, line)
        c.drawLine(cx - s * 0.35f, cy - s * 0.45f, cx - s * 0.35f, cy, line)
        c.drawLine(cx + s * 0.35f, cy - s * 0.45f, cx + s * 0.35f, cy, line)
        fill.color = color
        tmp.set(cx - s * 0.55f, cy - s * 0.1f, cx + s * 0.55f, cy + s * 0.6f)
        c.drawRoundRect(tmp, s * 0.12f, s * 0.12f, fill)
    }

    /** Wall tiles and floor, in screen space, in the room's colour. */
    private fun room(c: Canvas, g: Game, color: Int) {
        val floorY = g.offY + World.FLOOR * g.scale
        val step = 64f * g.scale
        line.strokeWidth = 1.5f * dp
        line.color = withAlpha(color, 26)
        var x = g.offX % step
        while (x < g.w) { c.drawLine(x, 0f, x, floorY, line); x += step }
        var y = floorY - step
        while (y > 0f) { c.drawLine(0f, y, g.w, y, line); y -= step }
        fill.color = 0xFF070A1A.toInt()
        c.drawRect(0f, floorY, g.w, g.h, fill)
        line.color = withAlpha(color, 40)
        x = g.offX % (step * 1.5f)
        while (x < g.w) { c.drawLine(x, floorY, x - step * 0.6f, g.h, line); x += step * 1.5f }
        line.color = color
        line.strokeWidth = 4f * dp
        line.setShadowLayer(12f * dp, 0f, 0f, color)
        c.drawLine(0f, floorY, g.w, floorY, line)
        line.clearShadowLayer()
    }

    private fun drawStarIcons(c: Canvas, cx: Float, cy: Float, s: Float, n: Int, gap: Float) {
        for (k in 0 until 3) {
            art.star(c, cx + (k - 1) * gap, cy, s, PoopArt.YELLOW, k < n)
        }
    }

    // ================= title =================

    private fun drawTitle(c: Canvas, g: Game) {
        room(c, g, PoopArt.CYAN)
        c.save()
        c.translate(g.offX, g.offY)
        c.scale(g.scale, g.scale)
        art.toilet(c, decor, PoopArt.CYAN, g.t, 0f, 0f)
        val p = (g.t % 1.6f) / 1.6f
        val hop = if (p < 0.45f) sin(p / 0.45f * PI.toFloat()) else 0f
        val land = if (p in 0.45f..0.6f) sin((p - 0.45f) / 0.15f * PI.toFloat()) * 0.25f else 0f
        val r = 46f
        art.poop(
            c, 280f, World.FLOOR - r - hop * 140f, r, g.pal, g.t,
            if (hop > 0.1f) PoopArt.FACE_AIM else PoopArt.FACE_HAPPY, 1f, 0f,
            sx = 1f + land, sy = 1f - land, spin = g.t * 20f,
        )
        art.stink(c, 340f, World.FLOOR - 100f - hop * 140f, 2f, 150, g.t)
        c.restore()

        glowText(c, "Neon Plop", g.w / 2f, g.h * 0.24f, 84f * dp, PoopArt.ORANGE)
        label(c, "Fling the poop in the loo!", g.w / 2f, g.h * 0.24f + 44f * dp, 22f * dp, withAlpha(Color.WHITE, 200))
        label(c, "★ ${g.totalStars()} / ${Levels.COUNT * 3}", g.soundBtn.r.left - 24f * dp, g.soundBtn.r.centerY() + 10f * dp, 28f * dp, PoopArt.YELLOW, Paint.Align.RIGHT)

        button(c, g, g.gamesBtn, PoopArt.CYAN, size = 22f * dp)
        soundIcon(c, g, g.soundBtn, g.soundOn)
        button(c, g, g.playBtn, PoopArt.ORANGE, size = 44f * dp)
        button(c, g, g.palBtn, PoopArt.MAGENTA, size = 28f * dp)
        button(c, g, g.modeBtn, if (g.easy) PoopArt.GREEN else PoopArt.YELLOW, if (g.easy) "Easy" else "Normal", 28f * dp)
        panel(c, g, g.resetBtn, withAlpha(Color.WHITE, 90), glow = false)
        label(c, g.resetBtn.label, g.resetBtn.r.centerX(), g.resetBtn.r.centerY() + 6f * dp, 16f * dp, withAlpha(Color.WHITE, 170))
    }

    private fun drawConfirm(c: Canvas, g: Game) {
        fill.color = withAlpha(Color.BLACK, 190)
        c.drawRect(0f, 0f, g.w, g.h, fill)
        tmp.set(g.w / 2f - 300f * dp, g.h * 0.2f, g.w / 2f + 300f * dp, g.h * 0.58f + 100f * dp)
        fill.color = surface
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, fill)
        line.color = PoopArt.ORANGE; line.strokeWidth = 3f * dp
        c.drawRoundRect(tmp, 24f * dp, 24f * dp, line)
        glowText(c, "Reset progress?", g.w / 2f, g.h * 0.2f + 64f * dp, 38f * dp, PoopArt.ORANGE)
        label(c, "This clears all your stars and unlocks.", g.w / 2f, g.h * 0.2f + 110f * dp, 20f * dp)
        button(c, g, g.noBtn, PoopArt.GREEN)
        button(c, g, g.yesBtn, 0xFFFF5A6A.toInt())
    }

    // ================= level map =================

    private fun drawMap(c: Canvas, g: Game) {
        val col = PoopArt.ROOM_COLOURS[g.mapRoom]
        room(c, g, col)
        button(c, g, g.backBtn, PoopArt.CYAN, size = 22f * dp)
        label(c, "★ ${g.totalStars()}", g.w - g.safeR - 24f * dp, 60f * dp, 34f * dp, PoopArt.YELLOW, Paint.Align.RIGHT)
        for (i in 0 until Levels.ROOMS) {
            val b = g.roomBtns[i]
            val rc = PoopArt.ROOM_COLOURS[i]
            val open = g.roomOpen(i)
            panel(c, g, b, if (i == g.mapRoom) rc else withAlpha(rc, 110), if (i == g.mapRoom) 240 else 160, glow = i == g.mapRoom)
            val name = Levels.ROOM_NAMES[i]
            if (open) {
                val fs = fitSize(name, 22f * dp, b.r.width() - 16f * dp)
                label(c, name, b.r.centerX(), b.r.centerY() + fs * 0.36f, fs, if (i == g.mapRoom) Color.WHITE else withAlpha(Color.WHITE, 170))
            } else {
                lock(c, b.r.centerX() - 34f * dp, b.r.centerY() + 2f * dp, 22f * dp, withAlpha(Color.WHITE, 170))
                label(c, "★ ${Levels.ROOM_NEED[i]}", b.r.centerX() + 18f * dp, b.r.centerY() + 8f * dp, 22f * dp, PoopArt.YELLOW)
            }
        }
        drawMapMsg(c, g)
        val roomOpen = g.roomOpen(g.mapRoom)
        glowText(c, Levels.ROOM_NAMES[g.mapRoom], g.w / 2f, g.h * 0.3f, 46f * dp, col)
        if (!roomOpen) {
            label(c, "Collect ★ ${Levels.ROOM_NEED[g.mapRoom]} to open this room", g.w / 2f, g.h * 0.3f + 44f * dp, 22f * dp)
        }
        for (li in 0 until Levels.PER_ROOM) {
            val b = g.levelBtns[li]
            val idx = g.mapRoom * Levels.PER_ROOM + li
            val open = g.levelOpen(idx)
            val pressed = g.pressed === b && g.t - g.pressedT < 0.2f
            val cx = b.r.centerX(); val cy = b.r.centerY()
            val rad = b.r.width() / 2f - if (pressed) 4f * dp else 0f
            fill.color = withAlpha(surface, 230)
            c.drawCircle(cx, cy, rad, fill)
            line.color = if (open) col else withAlpha(col, 70)
            line.strokeWidth = 4f * dp
            if (open) line.setShadowLayer(14f * dp, 0f, 0f, col)
            c.drawCircle(cx, cy, rad, line)
            line.clearShadowLayer()
            if (open) {
                label(c, "${li + 1}", cx, cy + 16f * dp, 46f * dp)
                drawStarIcons(c, cx, cy + rad + 26f * dp, 14f * dp, g.stars[idx], 34f * dp)
            } else {
                lock(c, cx, cy + 6f * dp, 30f * dp, withAlpha(Color.WHITE, 120))
            }
        }
    }

    /** The "why is it locked" hint under the level buttons; fades out after 2 s. */
    private fun drawMapMsg(c: Canvas, g: Game) {
        val age = g.t - g.mapMsgT
        if (age !in 0f..2f || g.mapMsg.isEmpty()) return
        val a = if (age > 1.5f) (2f - age) / 0.5f else 1f
        val fs = fitSize(g.mapMsg, 28f * dp, g.w * 0.8f)
        glowText(c, g.mapMsg, g.w / 2f, g.levelBtns[0].r.bottom + 68f * dp, fs, withAlpha(PoopArt.PINK, (255 * a).toInt()))
    }

    // ================= play =================

    private fun drawPlay(c: Canvas, g: Game) {
        val wd = g.world ?: return
        val lvl = g.level()
        val room = Levels.room(g.levelIdx)
        val col = PoopArt.ROOM_COLOURS[room]
        room(c, g, col)

        c.save()
        c.translate(g.offX, g.offY)
        c.scale(g.scale, g.scale)

        // props
        wd.props.forEachIndexed { i, p ->
            val wob = if (i < g.propWobble.size) g.propWobble[i] * sin(g.t * 22f) else 0f
            when (p) {
                is Prop.Duck -> art.duck(c, p.x, p.y, 1f, wob, p.shelf)
                is Prop.Curtain -> art.curtain(c, p, col, wob, g.t)
                is Prop.Sponge -> art.sponge(c, p, if (i < g.propWobble.size) g.propWobble[i] else 0f)
                is Prop.Sink -> art.sink(c, p, col)
                is Prop.Tub -> art.tub(c, p, col)
                is Prop.Shelf -> art.shelf(c, p.x1, p.x2, p.y, col)
                is Prop.Fan -> art.fan(c, p, wd.propAngle[i], col)
                is Prop.Towel -> art.towel(c, p, wd.propAngle[i], col)
            }
        }

        // poop position and look
        val r = World.R
        var px = lvl.padX; var py = lvl.padY
        var face = PoopArt.FACE_HAPPY
        var lookX = 1f; var lookY = 0f
        var sx = 1f + g.squash; var sy = 1f - g.squash
        var tilt = 0f
        var visible = true
        when (g.phase) {
            Game.Phase.DROP_IN -> {
                val f = (g.phaseT / 0.45f).coerceIn(0f, 1f)
                py = lvl.padY - (1f - f * f) * 260f
            }
            Game.Phase.ON_PAD -> { lookX = wd.tx - px; lookY = wd.rimY - py }
            Game.Phase.AIM -> {
                val len = sqrt(g.pullX * g.pullX + g.pullY * g.pullY)
                val k = (len / Game.MAX_PULL).coerceAtMost(1f)
                if (len > 0.01f) {
                    px -= g.pullX / len * k * 45f; py -= g.pullY / len * k * 45f
                    lookX = g.pullX; lookY = g.pullY
                }
                face = PoopArt.FACE_AIM
                sx = 1f + k * 0.12f; sy = 1f - k * 0.12f
            }
            Game.Phase.FLYING -> {
                px = wd.poop.x; py = wd.poop.y
                lookX = wd.poop.vx; lookY = wd.poop.vy
                face = if (g.t - g.lastBounceT < 0.6f) PoopArt.FACE_DIZZY else PoopArt.FACE_SCARED
                tilt = (wd.poop.vx * 0.015f).coerceIn(-25f, 25f)
            }
            Game.Phase.PLOP -> visible = false
            Game.Phase.SPLAT -> {
                val f = g.phaseT
                px = g.splatX; py = g.splatY
                face = PoopArt.FACE_OOPS
                if (f > 0.8f) { val k = 1f - (f - 0.8f) / 0.4f; sx *= k.coerceAtLeast(0.01f); sy *= k.coerceAtLeast(0.01f) }
                if (wd.poop.x < -20f || wd.poop.x > World.W + 20f || wd.poop.y > World.H + 20f) visible = false
            }
        }

        val showPoopOnPad = g.phase == Game.Phase.ON_PAD || g.phase == Game.Phase.AIM || g.phase == Game.Phase.DROP_IN
        val bandX = if (showPoopOnPad) px else lvl.padX
        val bandY = if (showPoopOnPad) py else lvl.padY
        art.pad(c, lvl.padX, lvl.padY, col, bandX, bandY, r, front = false)

        // the toilet, with the poop sinking into it on a plop
        val swirl = if (g.phase == Game.Phase.PLOP && g.phaseT > 0.7f) (g.phaseT - 0.7f) else 0f
        art.toilet(c, wd, if (room == 3) PoopArt.GOLD else PoopArt.CYAN, g.t, g.toiletSplash, swirl)
        if (g.phase == Game.Phase.PLOP && g.phaseT < 1.4f) {
            val f = (g.phaseT / 0.6f).coerceAtMost(1f)
            val x = g.plopX + (wd.tx - g.plopX) * f
            val y = wd.rimY - r * 0.5f + f * r * 2.4f
            c.save()
            c.clipRect(-1000f, -1000f, World.W + 1000f, wd.rimY + 2f)
            art.poop(c, x, y, r, g.pal, g.t, PoopArt.FACE_GRIN, 0f, 1f, tilt = sin(g.phaseT * 20f) * 8f, spin = g.spin)
            c.restore()
            line.color = if (room == 3) PoopArt.GOLD else PoopArt.CYAN
            line.strokeWidth = 6f
            tmp.set(wd.tx - wd.hw, wd.rimY - 15f, wd.tx + wd.hw, wd.rimY + 15f)
            c.drawArc(tmp, 0f, 180f, false, line)
        }

        // corn
        lvl.corn.forEachIndexed { i, (cx, cy) -> art.corn(c, cx, cy, g.t, wd.cornGot[i]) }

        // aim guide
        if (g.phase == Game.Phase.AIM && g.guideN > 0) {
            for (i in 0 until g.guideN) {
                val a = 1f - i.toFloat() / g.guideN * 0.75f
                fill.color = withAlpha(Color.WHITE, (230 * a).toInt())
                fill.setShadowLayer(6f, 0f, 0f, withAlpha(col, 200))
                c.drawCircle(g.guide[i * 2], g.guide[i * 2 + 1], 6f - i * 2.5f / g.guideN, fill)
            }
            fill.clearShadowLayer()
        }

        if (visible) {
            art.poop(c, px, py, r, g.pal, g.t, face, lookX, lookY, sx, sy, tilt, g.spin)
            if (g.pal.trail == Pal.T_STINK && g.phase != Game.Phase.FLYING) {
                art.stink(c, px + 22f, py - 34f, 1f, 130, g.t)
            }
        }
        art.pad(c, lvl.padX, lvl.padY, col, bandX, bandY, r, front = true)

        drawParticles(c, g, ui = false)

        // PLOP! / Oops!
        val age = g.t - g.bigTextT
        if (age in 0f..1.5f) {
            val pop = if (age < 0.25f) 0.4f + age / 0.25f * 0.8f else if (age < 0.4f) 1.2f - (age - 0.25f) / 0.15f * 0.2f else 1f
            val a = if (age > 1.1f) (1.5f - age) / 0.4f else 1f
            c.save()
            c.scale(pop, pop, g.bigTextX, g.bigTextY)
            val big = g.bigText == "PLOP!"
            glowText(c, g.bigText, g.bigTextX, g.bigTextY - (1f - a) * 30f, if (big) 110f else 70f, withAlpha(if (big) PoopArt.YELLOW else PoopArt.PINK, (255 * a).toInt()))
            c.restore()
        }
        c.restore()

        if (!g.showResult && !g.outOfPoops && !g.paused) drawHud(c, g, wd, col)
        if (g.paused) drawPause(c, g)
        if (g.showResult) drawResult(c, g)
        if (g.outOfPoops) drawOut(c, g)
    }

    private fun drawHud(c: Canvas, g: Game, wd: World, col: Int) {
        val x0 = g.safeL + 22f * dp
        val y0 = 44f * dp
        val r = 18f * dp
        var x = x0 + r
        if (g.easy) {
            art.poop(c, x, y0, r, g.pal, g.t, PoopArt.FACE_HAPPY)
            label(c, "∞", x + r + 24f * dp, y0 + 14f * dp, 40f * dp, Color.WHITE)
            x += r * 2f + 70f * dp
        } else {
            val left = Game.POOPS_NORMAL - g.poopsUsed
            for (k in 0 until Game.POOPS_NORMAL) {
                if (k < left) art.poop(c, x, y0, r, g.pal, g.t, PoopArt.FACE_HAPPY)
                else { fill.color = withAlpha(Color.WHITE, 40); c.drawCircle(x, y0 + r * 0.2f, r * 0.7f, fill) }
                x += r * 2.6f
            }
            x += 20f * dp
        }
        val lvl = g.level()
        if (lvl.corn.isNotEmpty()) {
            c.save()
            c.translate(x, y0)
            c.scale(dp * 0.9f, dp * 0.9f)
            art.corn(c, 0f, 0f, 0f, false)
            c.restore()
            val got = wd.cornGot.count { it }
            label(c, "$got/${lvl.corn.size}", x + 22f * dp, y0 + 12f * dp, 30f * dp, if (got == lvl.corn.size) PoopArt.YELLOW else Color.WHITE, Paint.Align.LEFT)
        }
        glowText(c, "Level ${lvl.name}", g.w / 2f, y0 + 12f * dp, 32f * dp, col)
        panel(c, g, g.pauseBtn, PoopArt.CYAN)
        fill.color = Color.WHITE
        val pb = g.pauseBtn.r
        val bw = pb.width() * 0.13f
        c.drawRoundRect(pb.centerX() - bw * 1.8f, pb.top + pb.height() * 0.28f, pb.centerX() - bw * 0.6f, pb.bottom - pb.height() * 0.28f, 3f * dp, 3f * dp, fill)
        c.drawRoundRect(pb.centerX() + bw * 0.6f, pb.top + pb.height() * 0.28f, pb.centerX() + bw * 1.8f, pb.bottom - pb.height() * 0.28f, 3f * dp, 3f * dp, fill)

        // first-level hint
        if (g.levelIdx == 0 && g.stars[0] == 0 && g.poopsUsed == 0 && g.phase == Game.Phase.ON_PAD && !g.paused) {
            val a = (130 + 120 * sin(g.t * 4f)).toInt()
            label(c, "Pull back and let go!", g.w / 2f, g.h * 0.3f, 34f * dp, withAlpha(Color.WHITE, a))
        }
    }

    private fun dim(c: Canvas, g: Game, a: Int = 170) {
        fill.color = withAlpha(Color.BLACK, a)
        c.drawRect(0f, 0f, g.w, g.h, fill)
    }

    private fun drawPause(c: Canvas, g: Game) {
        dim(c, g)
        glowText(c, "Paused", g.w / 2f, g.h * 0.2f, 56f * dp, PoopArt.CYAN)
        button(c, g, g.resumeBtn, PoopArt.GREEN)
        button(c, g, g.retryBtn, PoopArt.ORANGE)
        button(c, g, g.levelsBtn, PoopArt.CYAN)
        button(c, g, g.pModeBtn, if (g.easy) PoopArt.GREEN else PoopArt.YELLOW, if (g.easy) "Mode: Easy" else "Mode: Normal")
        button(c, g, g.pSoundBtn, PoopArt.MAGENTA, if (g.soundOn) "Sound: On" else "Sound: Off")
    }

    private fun drawResult(c: Canvas, g: Game) {
        val age = g.t - g.resultT
        dim(c, g, (min(1f, age / 0.3f) * 160).toInt())
        glowText(c, "Flushed!", g.w / 2f, g.h * 0.2f, 64f * dp, PoopArt.YELLOW)
        val s = 44f * dp
        for (k in 0 until 3) {
            val at = 0.35f + k * 0.4f
            val cx = g.w / 2f + (k - 1) * s * 2.6f
            val cy = g.h * 0.4f - if (k == 1) 16f * dp else 0f
            val got = k < g.resultStars && age >= at
            val pop = if (got) { val f = ((age - at) / 0.3f).coerceAtMost(1f); 1f + sin(f * PI.toFloat()) * 0.4f } else 1f
            art.star(c, cx, cy, s * pop, PoopArt.YELLOW, got, 0f)
        }
        // what each star is for
        val ly = g.h * 0.4f + s + 30f * dp
        val notes = arrayOf("Flushed", "First poop", if (g.level().corn.isEmpty()) "Bonus" else "All corn")
        for (k in 0 until 3) {
            label(c, notes[k], g.w / 2f + (k - 1) * s * 2.6f, ly, 18f * dp, withAlpha(Color.WHITE, 190))
        }
        if (age > 0.45f + g.resultStars * 0.4f) {
            g.unlockMsgs.forEachIndexed { i, m ->
                val fs = fitSize(m, 24f * dp, g.w * 0.8f)
                glowText(c, m, g.w / 2f, ly + 44f * dp + i * 34f * dp, fs, PoopArt.MAGENTA)
            }
        }
        button(c, g, g.resLevelsBtn, PoopArt.CYAN)
        button(c, g, g.resRetryBtn, PoopArt.ORANGE)
        if (g.nextBtn.label.isNotEmpty()) button(c, g, g.nextBtn, PoopArt.GREEN)
    }

    private fun drawOut(c: Canvas, g: Game) {
        dim(c, g)
        glowText(c, "Out of poops!", g.w / 2f, g.h * 0.3f, 60f * dp, PoopArt.PINK)
        label(c, "Have another go!", g.w / 2f, g.h * 0.3f + 56f * dp, 26f * dp)
        art.poop(c, g.w / 2f, g.h * 0.55f, 40f * dp, g.pal, g.t, PoopArt.FACE_OOPS)
        button(c, g, g.resLevelsBtn, PoopArt.CYAN)
        button(c, g, g.resRetryBtn, PoopArt.ORANGE)
    }

    // ================= particles =================

    private fun drawParticles(c: Canvas, g: Game, ui: Boolean) {
        for (p in g.particles) {
            if (p.ui != ui) continue
            val f = (p.life / p.max).coerceIn(0f, 1f)
            val a = (255 * min(1f, f * 2f)).toInt()
            when (p.kind) {
                Particle.STINK -> art.stink(c, p.x, p.y, if (ui) dp * 0.8f else 1f, (200 * f).toInt(), g.t)
                Particle.SPARK -> {
                    line.color = withAlpha(p.color, a)
                    line.strokeWidth = p.size * 0.25f
                    val s = p.size * (0.5f + f * 0.5f)
                    c.drawLine(p.x - s, p.y, p.x + s, p.y, line)
                    c.drawLine(p.x, p.y - s, p.x, p.y + s, line)
                }
                Particle.BUBBLE -> {
                    line.color = withAlpha(p.color, a)
                    line.strokeWidth = max(1.5f, p.size * 0.18f)
                    c.drawCircle(p.x, p.y, p.size, line)
                }
                Particle.HEART -> art.heart(c, p.x, p.y, p.size * (0.6f + 0.4f * f), withAlpha(p.color, a))
                Particle.PUFF -> {
                    fill.color = withAlpha(p.color, (90 * f).toInt())
                    c.drawCircle(p.x, p.y, p.size * (1.8f - f * 0.8f), fill)
                }
                Particle.CONFETTI -> {
                    fill.color = withAlpha(p.color, a)
                    c.save()
                    c.rotate(p.life * 400f + p.x, p.x, p.y)
                    c.drawRect(p.x - p.size, p.y - p.size * 0.4f, p.x + p.size, p.y + p.size * 0.4f, fill)
                    c.restore()
                }
                else -> {
                    fill.color = withAlpha(p.color, a)
                    c.drawCircle(p.x, p.y, p.size * (0.4f + 0.6f * f), fill)
                }
            }
        }
    }

    // ================= Poop Pal =================

    private fun drawPal(c: Canvas, g: Game) {
        room(c, g, PoopArt.MAGENTA)
        button(c, g, g.backBtn, PoopArt.CYAN, size = 22f * dp)
        val (px, py) = g.palPreviewPos()
        val r = g.h * 0.15f
        val wig = g.t - g.palWiggleT
        val w = if (wig < 0.6f) sin(wig * 30f) * (0.6f - wig) * 0.4f else 0f
        val hop = g.palHop()
        // stage spotlight
        val floorY = g.h * 0.63f + r
        fill.color = withAlpha(PoopArt.MAGENTA, 50)
        tmp.set(px - r * 1.8f, floorY - r * 0.2f, px + r * 1.8f, floorY + r * 0.3f)
        c.drawOval(tmp, fill)
        drawParticles(c, g, ui = true) // trail behind the preview poop
        val face = if (wig < 0.8f) PoopArt.FACE_GRIN else if (hop > 0.1f) PoopArt.FACE_AIM else PoopArt.FACE_HAPPY
        art.poop(c, px, py, r, g.pal, g.t, face, sin(g.t), 0.3f, 1f + w, 1f - w, tilt = w * 30f, spin = g.t * 18f)
        glowText(c, "Poop Pal", px, g.backBtn.r.bottom + 56f * dp, 44f * dp, PoopArt.MAGENTA)

        // tabs
        for (i in g.tabBtns.indices) {
            val b = g.tabBtns[i]
            val sel = i == g.palTab
            panel(c, g, b, if (sel) PoopArt.MAGENTA else withAlpha(PoopArt.MAGENTA, 100), if (sel) 240 else 160, glow = sel)
            val fs = fitSize(b.label, 22f * dp, b.r.width() - 10f * dp)
            label(c, b.label, b.r.centerX(), b.r.centerY() + fs * 0.36f, fs, if (sel) Color.WHITE else withAlpha(Color.WHITE, 170))
        }
        // items
        val items = Pal.ITEMS[g.palTab]
        val total = g.totalStars()
        for (i in items.indices) {
            val b = g.itemBtns[i]
            val item = items[i]
            val locked = item.cost > total
            val sel = g.pal.pick[g.palTab] == i
            var shake = 0f
            if (i == g.lockShakeIdx && g.t - g.lockShakeT < 0.4f) shake = sin((g.t - g.lockShakeT) * 60f) * 8f * dp
            c.save()
            c.translate(shake, 0f)
            panel(c, g, b, if (sel) PoopArt.YELLOW else withAlpha(PoopArt.CYAN, 140), 230, glow = sel)
            val cx = b.r.centerX()
            val cy = b.r.top + b.r.height() * 0.44f
            val rr = b.r.height() * 0.2f
            drawItemPreview(c, g, g.palTab, i, cx, cy, rr)
            val fs = fitSize(item.name, 18f * dp, b.r.width() - 10f * dp)
            label(c, item.name, cx, b.r.bottom - 12f * dp, fs, if (locked) withAlpha(Color.WHITE, 120) else Color.WHITE)
            if (locked) {
                fill.color = withAlpha(Color.BLACK, 150)
                tmp.set(b.r); tmp.inset(3f * dp, 3f * dp)
                c.drawRoundRect(tmp, 18f * dp, 18f * dp, fill)
                lock(c, cx, cy - b.r.height() * 0.06f, b.r.height() * 0.18f)
                label(c, "★ ${item.cost}", cx, cy + b.r.height() * 0.26f, 22f * dp, PoopArt.YELLOW)
            }
            c.restore()
        }
    }

    private fun drawItemPreview(c: Canvas, g: Game, tab: Int, i: Int, cx: Float, cy: Float, r: Float) {
        System.arraycopy(g.pal.pick, 0, previewCfg.pick, 0, previewCfg.pick.size)
        previewCfg.pick[tab] = i
        when (tab) {
            Pal.FART -> {
                // a little speaker blowing green puffs
                art.poop(c, cx - r * 0.5f, cy + r * 0.2f, r * 0.8f, previewCfg, g.t, PoopArt.FACE_GRIN)
                fill.color = withAlpha(PoopArt.GREEN, if (i == Pal.F_SILENT) 70 else 140)
                val n = if (i == Pal.F_SILENT) 1 else 3
                for (k in 0 until n) {
                    val f = ((g.t * 0.8f + k / 3f) % 1f)
                    c.drawCircle(cx + r * (0.5f + f * 1.1f), cy + r * (0.6f - f * 0.6f), r * (0.15f + f * 0.3f), fill)
                }
            }
            Pal.TRAIL -> {
                art.poop(c, cx + r * 0.6f, cy - r * 0.2f, r * 0.75f, previewCfg, g.t, PoopArt.FACE_SCARED, 1f, -0.5f)
                for (k in 0 until 4) {
                    // the trail streams out behind (left of and below) the little poop
                    val tx = cx - r * (0.45f + k * 0.5f)
                    val ty = cy + r * (0.15f + k * 0.28f)
                    val s = r * 0.18f
                    when (i) {
                        Pal.T_STINK -> art.stink(c, tx, ty + r * 0.2f, r / 40f, 200, g.t + k)
                        Pal.T_SPARKLES -> {
                            line.color = if (k % 2 == 0) Color.WHITE else PoopArt.YELLOW; line.strokeWidth = s * 0.35f
                            c.drawLine(tx - s, ty, tx + s, ty, line); c.drawLine(tx, ty - s, tx, ty + s, line)
                        }
                        Pal.T_BUBBLES -> { line.color = 0xFF9EE7FF.toInt(); line.strokeWidth = 2f * dp; c.drawCircle(tx, ty, s, line) }
                        Pal.T_HEARTS -> art.heart(c, tx, ty, s, PoopArt.PINK)
                        else -> { fill.color = PoopArt.hue(k * 70f + g.t * 200f); c.drawCircle(tx, ty, s * 0.9f, fill) }
                    }
                }
            }
            Pal.HAT -> art.poop(c, cx, cy + r * 0.35f, r * 0.85f, previewCfg, g.t, PoopArt.FACE_HAPPY, spin = g.t * 18f)
            else -> art.poop(c, cx, cy + r * 0.1f, r, previewCfg, g.t, PoopArt.FACE_HAPPY)
        }
    }
}
