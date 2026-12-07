package com.totallyfreegames.neonracers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/** Draws every screen. Reads the game's state; never changes it. */
class Renderer(private val dp: Float) {
    private val road = Road()
    private val art = VehicleArt()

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
    private var tileShaders = arrayOfNulls<LinearGradient>(Worlds.COUNT)
    private var tileShaderH = -1f

    fun draw(c: Canvas, g: Game) {
        when (g.state) {
            Game.State.TITLE -> { scene(c, g, g.demo, true); drawTitle(c, g) }
            Game.State.MAP -> { scene(c, g, g.demo, false); c.drawRect(0f, 0f, g.W, g.H, dim); drawMap(c, g) }
            Game.State.GARAGE -> drawGarage(c, g)
            else -> {
                scene(c, g, g.race, true)
                drawConfetti(c, g)
                if (g.state != Game.State.RESULTS) drawRaceHud(c, g)
                if (g.state == Game.State.PAUSED) drawPause(c, g)
                if (g.state == Game.State.RESULTS) drawResults(c, g)
            }
        }
        if (g.confirmReset) drawConfirmReset(c, g)
    }

    // ---------------------------------------------------------------- the road and the car

    private fun scene(c: Canvas, g: Game, r: Race?, showCar: Boolean) {
        val w = g.W; val h = g.H
        if (r == null) { c.drawColor(Pal.NAVY); return }
        road.drawSky(c, r.track.world, w, h, r.skyX, g.time)
        road.drawRoad(c, r, w, h, g.time)
        if (g.state == Game.State.TITLE) { fill.color = Color.argb(90, 4, 6, 18); c.drawRect(0f, 0f, w, h, fill) }
        if (!showCar) return
        val k = road.carScale(w)
        val groundY = road.carScreenY(h)
        // tall vehicles are drawn a bit narrower so they don't hide the road ahead
        val carW = min(Cfg.CAR_HALF * 2f * Cfg.ROAD_W * k * 1.15f, h * 0.42f / art.heightRatio(r.vehicle))
        var by = groundY - r.carH * k
        if (r.offroad) by += sin(g.time * 55f) * 2f * dp
        if (r.carH > 0f) {
            fill.color = Color.argb(110, 0, 0, 10)
            val sw = carW * 0.56f * (1f - min(0.4f, r.carH / 1500f))
            rect.set(w / 2 - sw, groundY - carW * 0.06f, w / 2 + sw, groundY + carW * 0.06f)
            c.drawOval(rect, fill)
        }
        val wob = if (r.bumpT > 0f) sin(g.time * 40f) * r.bumpT * 1.6f else 0f
        if (r.boosting) speedLines(c, g, w, h)
        val finished = r.phase == Race.Phase.FINISHED
        art.draw(
            c, r.vehicle, w / 2f, by, carW, g.glow(r.vehicle), g.driver, g.lean + wob, g.time,
            happy = r.boosting || finished, wave = finished, turbo = r.boosting,
            squash = r.landT * 4f, shadow = r.carH <= 0f,
        )
    }

    private fun speedLines(c: Canvas, g: Game, w: Float, h: Float) {
        line.strokeWidth = 3f * dp
        val cx = w / 2; val cy = h * Cfg.HORIZON
        for (i in 0 until 14) {
            val a = hash01(i, 5) * 6.283f
            val f = ((g.time * 2.5f + hash01(i, 6)) % 1f)
            val r0 = w * (0.25f + f * 0.6f)
            val r1 = r0 + w * 0.08f
            line.color = Color.argb((150 * (1f - f)).toInt(), 255, 255, 255)
            val ca = kotlin.math.cos(a); val sa = sin(a) * 0.6f
            c.drawLine(cx + ca * r0, cy + sa * r0, cx + ca * r1, cy + sa * r1, line)
        }
    }

    private fun drawConfetti(c: Canvas, g: Game) {
        for (p in g.confetti) {
            if (p.kind == 1) {
                val f = p.life / p.max
                road.cone(c, g.race?.track?.world ?: 0, p.x, p.y, p.size * (1f - 0.5f * f), p.color * p.life * 720f, g.time)
                continue
            }
            if (p.kind == 2) {
                road.star(c, p.x, p.y, p.size * (1f - p.life / p.max), p.life * 8f)
                continue
            }
            fill.color = alpha(p.color, (255 * (1f - p.life / p.max)).toInt())
            val sw = p.size * abs(sin(p.spin))
            rect.set(p.x - sw, p.y - p.size * 0.6f, p.x + sw, p.y + p.size * 0.6f)
            c.drawRect(rect, fill)
        }
    }

    // ---------------------------------------------------------------- shared widgets

    private fun glowText(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER) {
        text.textAlign = align
        text.textSize = size
        text.color = Color.WHITE
        text.setShadowLayer(size * 0.35f, 0f, 0f, color)
        c.drawText(s, x, y, text)
        text.clearShadowLayer()
        text.textAlign = Paint.Align.CENTER
    }

    private fun button(c: Canvas, b: Btn, color: Int, filled: Boolean = false, size: Float = 20f * dp, shake: Float = 0f) {
        c.save()
        if (shake > 0f) c.translate(sin(shake * 60f) * 6f * dp * shake, 0f)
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
            c.drawText(b.label, b.r.centerX(), b.r.centerY() + size * 0.02f, text)
            small.textSize = size * 0.62f
            small.color = if (filled) Color.argb(220, 30, 10, 40) else Color.argb(200, 255, 255, 255)
            c.drawText(b.sub, b.r.centerX(), b.r.centerY() + size * 0.82f, small)
            small.color = Color.argb(210, 255, 255, 255)
        }
        text.color = Color.WHITE
        c.restore()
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
            line.color = Color.WHITE; line.strokeWidth = 2.5f * dp
            if (on) {
                rect.set(cx - r * 0.1f, cy - r * 0.3f, cx + r * 0.35f, cy + r * 0.3f)
                c.drawArc(rect, -50f, 100f, false, line)
            } else {
                c.drawLine(cx + r * 0.2f, cy - r * 0.18f, cx + r * 0.48f, cy + r * 0.18f, line)
                c.drawLine(cx + r * 0.48f, cy - r * 0.18f, cx + r * 0.2f, cy + r * 0.18f, line)
            }
        }
    }

    private fun coin(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = Pal.GOLD; fill.setShadowLayer(r * 0.5f, 0f, 0f, Pal.GOLD)
        c.drawCircle(x, y, r, fill); fill.clearShadowLayer()
        line.color = 0xFFC8961E.toInt(); line.strokeWidth = r * 0.16f
        c.drawCircle(x, y, r * 0.62f, line)
    }

    /** A rounded chip with an icon (coin or star) and a number. */
    private fun chip(c: Canvas, x: Float, y: Float, value: String, isCoin: Boolean, align: Paint.Align) {
        val hgt = 40f * dp
        text.textSize = 22f * dp
        val tw = text.measureText(value)
        val wdt = tw + hgt + 24f * dp
        val x0 = when (align) { Paint.Align.LEFT -> x; Paint.Align.RIGHT -> x - wdt; else -> x - wdt / 2 }
        rect.set(x0, y, x0 + wdt, y + hgt)
        fill.color = Color.argb(190, 12, 16, 40)
        c.drawRoundRect(rect, hgt / 2, hgt / 2, fill)
        line.color = alpha(Pal.GOLD, 160); line.strokeWidth = 2f * dp
        c.drawRoundRect(rect, hgt / 2, hgt / 2, line)
        val ix = x0 + hgt * 0.55f; val iy = y + hgt / 2
        if (isCoin) coin(c, ix, iy, hgt * 0.3f) else road.star(c, ix, iy, hgt * 0.75f, 0f)
        text.textAlign = Paint.Align.LEFT
        text.color = Color.WHITE
        c.drawText(value, ix + hgt * 0.5f, iy + 8f * dp, text)
        text.textAlign = Paint.Align.CENTER
    }

    private fun padlock(c: Canvas, x: Float, y: Float, s: Float) {
        line.color = Color.WHITE; line.strokeWidth = s * 0.12f
        rect.set(x - s * 0.28f, y - s * 0.55f, x + s * 0.28f, y)
        c.drawArc(rect, 180f, 180f, false, line)
        fill.color = Color.WHITE
        rect.set(x - s * 0.42f, y - s * 0.25f, x + s * 0.42f, y + s * 0.38f)
        c.drawRoundRect(rect, s * 0.08f, s * 0.08f, fill)
        fill.color = Pal.NAVY
        c.drawCircle(x, y + s * 0.05f, s * 0.08f, fill)
    }

    private fun starRow(c: Canvas, cx: Float, y: Float, size: Float, got: Int, t: Float) {
        for (i in 0 until 3) {
            val x = cx + (i - 1) * size * 1.05f
            if (i < got) road.star(c, x, y, size, t + i)
            else {
                fill.color = Color.argb(70, 255, 255, 255)
                path.reset()
                for (j in 0 until 10) {
                    val a = -Math.PI.toFloat() / 2f + j * Math.PI.toFloat() / 5f
                    val rad = if (j % 2 == 0) size * 0.5f else size * 0.22f
                    val px = x + kotlin.math.cos(a) * rad; val py = y + sin(a) * rad
                    if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close(); c.drawPath(path, fill)
            }
        }
    }

    // ---------------------------------------------------------------- title

    private fun drawTitle(c: Canvas, g: Game) {
        val h = g.hud
        val bounce = sin(g.time * 2.4f) * 3f * dp
        glowText(c, "Neon Racers", g.W / 2, g.H * 0.17f + bounce, min(60f * dp, g.H * 0.13f), Pal.PINK)
        chip(c, g.W / 2 - 8f * dp, g.H * 0.21f, g.coins.toString(), true, Paint.Align.RIGHT)
        chip(c, g.W / 2 + 8f * dp, g.H * 0.21f, "${g.totalStars()}", false, Paint.Align.LEFT)
        button(c, h.games, Pal.LILAC, size = 18f * dp)
        iconButton(c, h.sound, g.soundOn, false)
        iconButton(c, h.music, g.musicOn, true)
        button(c, h.play, Pal.PINK, filled = true, size = 34f * dp)
        button(c, h.garage, Pal.CYAN, size = 24f * dp)
        small.textSize = 15f * dp
        button(c, h.reset, Color.argb(160, 200, 200, 230), size = 15f * dp)
    }

    private fun drawConfirmReset(c: Canvas, g: Game) {
        c.drawRect(0f, 0f, g.W, g.H, dim)
        val bw = min(g.W * 0.62f, 620f * dp)
        rect.set(g.W / 2 - bw / 2, g.H * 0.22f, g.W / 2 + bw / 2, g.H * 0.82f)
        fill.color = Color.rgb(16, 20, 48)
        c.drawRoundRect(rect, 22f * dp, 22f * dp, fill)
        line.color = Pal.PINK; line.strokeWidth = 2.5f * dp
        c.drawRoundRect(rect, 22f * dp, 22f * dp, line)
        glowText(c, "Reset all progress?", g.W / 2, g.H * 0.36f, 30f * dp, Pal.PINK)
        small.textSize = 17f * dp
        c.drawText("Coins, stars, vehicles and upgrades", g.W / 2, g.H * 0.47f, small)
        c.drawText("go back to the start.", g.W / 2, g.H * 0.47f + 24f * dp, small)
        button(c, g.hud.confirmBtns[0], Pal.MINT, filled = true, size = 22f * dp)
        button(c, g.hud.confirmBtns[1], Pal.RED, size = 22f * dp)
    }

    // ---------------------------------------------------------------- map

    private fun drawMap(c: Canvas, g: Game) {
        val h = g.hud
        button(c, h.mapBack, Pal.LILAC, size = 18f * dp)
        glowText(c, "Pick a race", g.W / 2, h.top + 34f * dp, 30f * dp, Pal.CYAN)
        chip(c, h.right, h.top + 3f * dp, g.coins.toString(), true, Paint.Align.RIGHT)
        if (tileShaderH != h.worlds[0].r.height()) {
            tileShaderH = h.worlds[0].r.height()
            for (i in 0 until Worlds.COUNT) {
                val lk = road.looks[i]
                tileShaders[i] = LinearGradient(0f, 0f, 0f, tileShaderH * 0.5f, lk.skyTop, lk.skyBottom, Shader.TileMode.CLAMP)
            }
        }
        for (i in 0 until Worlds.COUNT) tile(c, g, i)

        // races in the chosen world
        val w = g.selWorld
        val def = Worlds.ALL[w]
        for (i in 0 until Worlds.RACES) {
            val b = h.races[i]
            val idx = w * Worlds.RACES + i
            val cx = b.r.centerX(); val cy = b.r.centerY(); val rr = b.r.width() / 2
            val pulse = 1f + 0.03f * sin(g.time * 3f + i)
            fill.color = Color.argb(220, 16, 20, 48)
            c.drawCircle(cx, cy, rr * pulse, fill)
            line.color = def.accent; line.strokeWidth = 3f * dp; line.setShadowLayer(10f * dp, 0f, 0f, def.accent)
            c.drawCircle(cx, cy, rr * pulse, line); line.clearShadowLayer()
            glowText(c, "${i + 1}", cx, cy + rr * 0.32f, rr * 0.9f, def.accent)
            starRow(c, cx, b.r.bottom + 16f * dp, 22f * dp, g.bestStarsOf(idx), g.time)
            val bt = g.bestTimeOf(idx)
            if (bt > 0f) {
                small.textSize = 14f * dp
                c.drawText("Best ${fmtTime(bt)}", cx, b.r.bottom + 46f * dp, small)
            }
        }
        val helpCol = if (g.helper) Pal.MINT else Color.argb(160, 200, 200, 230)
        h.helper.label = if (g.helper) "Helper: on" else "Helper: off"
        h.helper.sub = if (g.helper) "steers for you" else "you steer"
        button(c, h.helper, helpCol, filled = g.helper, size = 20f * dp)
        button(c, h.mapGarage, Pal.CYAN, size = 22f * dp)
    }

    private fun tile(c: Canvas, g: Game, i: Int) {
        val b = g.hud.worlds[i]
        val def = Worlds.ALL[i]
        val lk = road.looks[i]
        val open = g.worldOpen(i)
        c.save()
        if (g.nudgeId == b.id && g.nudgeT < 0.4f) c.translate(sin(g.nudgeT * 60f) * 6f * dp, 0f)
        val r = b.r
        val rad = 18f * dp
        c.save()
        path.reset(); path.addRoundRect(r, rad, rad, Path.Direction.CW)
        c.clipPath(path)
        c.translate(r.left, r.top)
        fill.shader = tileShaders[i]
        c.drawRect(0f, 0f, r.width(), r.height() * 0.5f, fill)
        fill.shader = null
        fill.color = lk.ground1
        c.drawRect(0f, r.height() * 0.5f, r.width(), r.height(), fill)
        // a little road into the distance
        val hz = r.height() * 0.5f
        fill.color = lk.road1
        path.reset(); path.moveTo(r.width() * 0.47f, hz); path.lineTo(r.width() * 0.53f, hz)
        path.lineTo(r.width() * 0.9f, r.height()); path.lineTo(r.width() * 0.1f, r.height()); path.close()
        c.drawPath(path, fill)
        line.strokeWidth = 3f * dp
        line.color = lk.edge1; c.drawLine(r.width() * 0.47f, hz, r.width() * 0.1f, r.height(), line)
        line.color = lk.edge2; c.drawLine(r.width() * 0.53f, hz, r.width() * 0.9f, r.height(), line)
        // world icon in the sky
        when (i) {
            Worlds.CITY -> for (j in 0 until 5) {
                fill.color = 0xFF1A1048.toInt()
                val bh = hz * (0.3f + hash01(j, 2) * 0.5f)
                c.drawRect(r.width() * (0.05f + j * 0.2f), hz - bh, r.width() * (0.18f + j * 0.2f), hz, fill)
            }
            Worlds.CANDY -> { fill.color = 0xFFFF5FD2.toInt(); c.drawCircle(r.width() * 0.2f, hz * 0.55f, hz * 0.22f, fill)
                fill.color = 0xFF7AE8C8.toInt(); c.drawCircle(r.width() * 0.8f, hz * 0.7f, hz * 0.18f, fill) }
            Worlds.BEACH -> { fill.color = 0xFFFFC04A.toInt(); c.drawCircle(r.width() * 0.5f, hz * 0.85f, hz * 0.4f, fill) }
            else -> { fill.color = 0xFFFF9A5C.toInt(); c.drawCircle(r.width() * 0.75f, hz * 0.45f, hz * 0.22f, fill)
                fill.color = Color.WHITE; for (j in 0 until 8) c.drawCircle(r.width() * hash01(j, 9), hz * hash01(j, 8), 1.6f * dp, fill) }
        }
        fill.color = Color.argb(150, 0, 0, 10)
        c.drawRect(0f, r.height() * 0.72f, r.width(), r.height(), fill)
        c.restore()
        text.textSize = min(20f * dp, r.width() * 0.12f)
        c.drawText(def.name, r.centerX(), r.bottom - r.height() * 0.1f, text)
        if (!open) {
            fill.color = Color.argb(170, 4, 6, 18)
            c.drawRoundRect(r, rad, rad, fill)
            padlock(c, r.centerX(), r.centerY() - r.height() * 0.08f, r.height() * 0.28f)
            road.star(c, r.centerX() - 22f * dp, r.centerY() + r.height() * 0.22f, 22f * dp, 0f)
            text.textSize = 18f * dp
            c.drawText("${def.starsToOpen}", r.centerX() + 10f * dp, r.centerY() + r.height() * 0.22f + 7f * dp, text)
        }
        val sel = i == g.selWorld
        line.color = if (sel) def.accent else Color.argb(90, 255, 255, 255)
        line.strokeWidth = (if (sel) 4f else 2f) * dp
        if (sel) line.setShadowLayer(12f * dp, 0f, 0f, def.accent)
        c.drawRoundRect(r, rad, rad, line)
        line.clearShadowLayer()
        c.restore()
    }

    // ---------------------------------------------------------------- garage

    private fun drawGarage(c: Canvas, g: Game) {
        val h = g.hud
        c.drawColor(Pal.NAVY)
        val v = g.garageView
        val def = Vehicles.ALL[v]
        val owned = g.owns(v)
        // floor glow under the car
        val col = g.glow(v)
        fill.color = alpha(col, 40)
        rect.set(h.garageCarX - h.garageCarW * 0.8f, h.garageCarY - h.garageCarW * 0.08f, h.garageCarX + h.garageCarW * 0.8f, h.garageCarY + h.garageCarW * 0.1f)
        c.drawOval(rect, fill)
        line.color = alpha(Pal.CYAN, 80); line.strokeWidth = 2f * dp
        for (j in 0 until 4) {
            val yy = h.garageCarY + h.garageCarW * (0.02f + j * 0.05f)
            c.drawLine(h.garageCarX - h.garageCarW * (0.9f + j * 0.2f), yy, h.garageCarX + h.garageCarW * (0.9f + j * 0.2f), yy, line)
        }
        val avail = h.garageCarY - (h.top + 122f * dp)
        val gw = min(h.garageCarW, avail / art.heightRatio(v))
        art.draw(c, v, h.garageCarX, h.garageCarY, gw, col, g.driver, sin(g.time * 1.2f) * 0.15f, g.time,
            happy = g.hornT < 0.8f, wave = g.hornT < 1.2f)
        if (!owned) {
            fill.color = Color.argb(120, 4, 6, 18)
            c.drawRect(h.carArea, fill)
            padlock(c, h.garageCarX, h.garageCarY - h.garageCarW * 0.4f, h.garageCarW * 0.25f)
        }
        glowText(c, def.name, h.garageCarX, h.top + 78f * dp, 30f * dp, col)
        small.textSize = 15f * dp
        val sub = when {
            !owned -> "Tap to honk"
            v == g.vehicle -> "Driving this one! Tap to honk"
            else -> "Tap to honk"
        }
        c.drawText(sub, h.garageCarX, h.top + 104f * dp, small)
        button(c, h.prev, Pal.CYAN, size = 36f * dp)
        button(c, h.next, Pal.CYAN, size = 36f * dp)
        button(c, h.done, Pal.LILAC, size = 18f * dp)
        chip(c, h.right, h.top + 3f * dp, g.coins.toString(), true, Paint.Align.RIGHT)

        // drivers
        for (i in 0 until Drivers.COUNT) {
            val b = h.drivers[i]
            val sel = i == g.driver
            fill.color = Color.argb(200, 16, 20, 48)
            c.drawCircle(b.r.centerX(), b.r.centerY(), b.r.width() / 2, fill)
            line.color = if (sel) Pal.GOLD else Color.argb(80, 255, 255, 255)
            line.strokeWidth = (if (sel) 3.5f else 2f) * dp
            c.drawCircle(b.r.centerX(), b.r.centerY(), b.r.width() / 2, line)
            art.head(c, i, b.r.centerX(), b.r.centerY() + b.r.height() * 0.1f, b.r.width() * 0.26f, g.time + i, sel && g.hornT < 0.8f, false)
        }

        // stats / upgrades
        val names = arrayOf("Speed", "Turbo", "Grip")
        val cols = intArrayOf(Pal.PINK, Pal.ORANGE, Pal.MINT)
        for (s in 0 until 3) {
            val row = h.statRows[s]
            text.textAlign = Paint.Align.LEFT
            text.textSize = 20f * dp
            c.drawText(names[s], row.left, row.centerY() + 7f * dp, text)
            text.textAlign = Paint.Align.CENTER
            val base = when (s) { 0 -> def.speed; 1 -> def.turbo; else -> def.grip }
            val lvl = g.level(v, s)
            val pipX0 = row.left + 82f * dp
            val pipX1 = if (owned) h.upgrades[s].r.left - 14f * dp else row.right
            val n = base + Coins.MAX_LEVEL
            val pw = (pipX1 - pipX0) / n
            for (j in 0 until n) {
                rect.set(pipX0 + j * pw + 2f * dp, row.centerY() - 9f * dp, pipX0 + (j + 1) * pw - 2f * dp, row.centerY() + 9f * dp)
                fill.color = when {
                    j < base -> cols[s]
                    j < base + lvl -> Pal.GOLD
                    else -> Color.argb(50, 255, 255, 255)
                }
                c.drawRoundRect(rect, 4f * dp, 4f * dp, fill)
            }
            if (owned) {
                val b = h.upgrades[s]
                val shake = if (g.nudgeId == b.id && g.nudgeT < 0.4f) 0.4f - g.nudgeT else 0f
                if (lvl >= Coins.MAX_LEVEL) { b.label = "MAX"; b.sub = "" }
                else { b.label = "+"; b.sub = "${Coins.UPGRADE[lvl]} coins" }
                val afford = lvl < Coins.MAX_LEVEL && g.coins >= Coins.UPGRADE[lvl]
                button(c, b, if (afford) Pal.GOLD else Color.argb(150, 200, 200, 230), filled = afford, size = 22f * dp, shake = shake)
            }
        }
        if (owned) {
            text.textAlign = Paint.Align.LEFT
            text.textSize = 20f * dp
            c.drawText("Paint", h.statRows[0].left, h.paintLabelY, text)
            text.textAlign = Paint.Align.CENTER
            for (i in 0 until Paints.COUNT) {
                val b = h.swatches[i]
                val pc = Paints.glow(i, g.time)
                fill.color = pc
                fill.setShadowLayer(8f * dp, 0f, 0f, pc)
                c.drawRoundRect(b.r, 10f * dp, 10f * dp, fill)
                fill.clearShadowLayer()
                if (g.paintOf(v) == i) {
                    line.color = Color.WHITE; line.strokeWidth = 3.5f * dp
                    rect.set(b.r); rect.inset(-4f * dp, -4f * dp)
                    c.drawRoundRect(rect, 12f * dp, 12f * dp, line)
                }
            }
        } else {
            val b = h.buy
            val afford = g.coins >= def.cost
            b.label = "Buy for ${def.cost}"
            b.sub = if (afford) "coins" else "${def.cost - g.coins} more coins to go"
            val shake = if (g.nudgeId == b.id && g.nudgeT < 0.4f) 0.4f - g.nudgeT else 0f
            button(c, b, if (afford) Pal.GOLD else Color.argb(150, 200, 200, 230), filled = afford, size = 24f * dp, shake = shake)
        }
    }

    // ---------------------------------------------------------------- race HUD

    private fun drawRaceHud(c: Canvas, g: Game) {
        val r = g.race ?: return
        val h = g.hud
        val w = g.W
        // progress bar
        val bx0 = h.left + 150f * dp; val bx1 = h.right - 90f * dp
        val by = h.top + 14f * dp
        fill.color = Color.argb(150, 12, 16, 40)
        rect.set(bx0, by - 6f * dp, bx1, by + 6f * dp); c.drawRoundRect(rect, 6f * dp, 6f * dp, fill)
        val px = lerp(bx0, bx1, r.progress)
        fill.color = Worlds.ALL[r.track.world].accent
        rect.set(bx0, by - 6f * dp, px, by + 6f * dp); c.drawRoundRect(rect, 6f * dp, 6f * dp, fill)
        flag(c, bx1 + 14f * dp, by)
        fill.color = g.glow(r.vehicle); fill.setShadowLayer(8f * dp, 0f, 0f, fill.color)
        c.drawCircle(px, by, 11f * dp, fill); fill.clearShadowLayer()
        art.head(c, g.driver, px, by + 1f * dp, 8f * dp, g.time, false, false)

        // timer and targets
        glowText(c, fmtTime(r.time), w / 2, by + 52f * dp, 36f * dp, Pal.CYAN)
        medal(c, w / 2 - 70f * dp, by + 78f * dp, 2, g.targets[0], r.time > g.targets[0])
        medal(c, w / 2 + 70f * dp, by + 78f * dp, 3, g.targets[1], r.time > g.targets[1])

        // stars collected
        road.star(c, h.left + 22f * dp, by + 4f * dp, 34f * dp, g.time)
        text.textAlign = Paint.Align.LEFT; text.textSize = 26f * dp
        c.drawText("${r.stars}", h.left + 46f * dp, by + 13f * dp, text)
        text.textAlign = Paint.Align.CENTER

        // pause
        val p = h.pause
        fill.color = Color.argb(150, 12, 16, 40)
        c.drawCircle(p.centerX(), p.centerY(), p.width() / 2, fill)
        line.color = Pal.LILAC; line.strokeWidth = 2.5f * dp
        c.drawCircle(p.centerX(), p.centerY(), p.width() / 2, line)
        fill.color = Color.WHITE
        c.drawRect(p.centerX() - 9f * dp, p.centerY() - 10f * dp, p.centerX() - 3f * dp, p.centerY() + 10f * dp, fill)
        c.drawRect(p.centerX() + 3f * dp, p.centerY() - 10f * dp, p.centerX() + 9f * dp, p.centerY() + 10f * dp, fill)

        // steering hints
        val st = r.steer
        drawHint(c, h.left + 70f * dp, g.H * 0.62f, -1, st == -1)
        drawHint(c, h.right - 70f * dp, g.H * 0.62f, 1, st == 1)

        turboButton(c, g, r)
        hornButton(c, g)

        // countdown / GO
        if (r.phase == Race.Phase.COUNTDOWN) {
            val n = kotlin.math.ceil(r.countdown).toInt().coerceAtLeast(1)
            val f = r.countdown - (n - 1)
            glowText(c, "$n", w / 2, g.H * 0.45f, (110f + 50f * f) * dp, Pal.PINK)
        } else if (g.goT < 0.9f) {
            glowText(c, "GO!", w / 2, g.H * 0.45f, (120f + 60f * g.goT) * dp, Pal.MINT)
        }
        if (r.offroad && r.phase == Race.Phase.RACING) {
            small.textSize = 18f * dp
            c.drawText("Back to the road!", w / 2, g.H * 0.36f, small)
        }
    }

    private fun drawHint(c: Canvas, x: Float, y: Float, dir: Int, on: Boolean) {
        val s = 34f * dp
        line.color = alpha(Pal.CYAN, if (on) 230 else 70)
        line.strokeWidth = 8f * dp
        if (on) line.setShadowLayer(12f * dp, 0f, 0f, Pal.CYAN)
        for (k in 0..1) {
            val ox = x + dir * k * s * 0.7f
            c.drawLine(ox - dir * s * 0.3f, y - s, ox + dir * s * 0.3f, y, line)
            c.drawLine(ox + dir * s * 0.3f, y, ox - dir * s * 0.3f, y + s, line)
        }
        line.clearShadowLayer()
    }

    private fun flag(c: Canvas, x: Float, y: Float) {
        line.color = Color.WHITE; line.strokeWidth = 2.5f * dp
        c.drawLine(x - 8f * dp, y + 12f * dp, x - 8f * dp, y - 14f * dp, line)
        val s = 5f * dp
        for (i in 0 until 3) for (j in 0 until 2) {
            fill.color = if ((i + j) % 2 == 0) Color.WHITE else Color.rgb(20, 20, 30)
            c.drawRect(x - 8f * dp + i * s, y - 14f * dp + j * s, x - 8f * dp + (i + 1) * s, y - 14f * dp + (j + 1) * s, fill)
        }
    }

    private fun medal(c: Canvas, x: Float, y: Float, stars: Int, target: Float, passed: Boolean) {
        val a = if (passed) 90 else 255
        val col = if (stars == 3) Pal.GOLD else Pal.SILVER
        rect.set(x - 62f * dp, y - 15f * dp, x + 62f * dp, y + 15f * dp)
        fill.color = Color.argb(if (passed) 80 else 170, 12, 16, 40)
        c.drawRoundRect(rect, 15f * dp, 15f * dp, fill)
        line.color = alpha(col, a); line.strokeWidth = 2f * dp
        c.drawRoundRect(rect, 15f * dp, 15f * dp, line)
        for (i in 0 until stars) {
            fill.color = alpha(col, a)
            starShape(x - 50f * dp + i * 12f * dp, y, 7f * dp)
            c.drawPath(path, fill)
        }
        text.textSize = 16f * dp
        text.color = alpha(Color.WHITE, a)
        text.textAlign = Paint.Align.LEFT
        c.drawText(fmtTime(target), x - 50f * dp + stars * 12f * dp, y + 6f * dp, text)
        text.textAlign = Paint.Align.CENTER
        text.color = Color.WHITE
    }

    private fun starShape(x: Float, y: Float, r: Float) {
        path.reset()
        for (j in 0 until 10) {
            val ang = -Math.PI.toFloat() / 2f + j * Math.PI.toFloat() / 5f
            val rad = if (j % 2 == 0) r else r * 0.45f
            val px = x + kotlin.math.cos(ang) * rad; val py = y + sin(ang) * rad
            if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun turboButton(c: Canvas, g: Game, r: Race) {
        val b = g.hud.turbo
        val cx = b.centerX(); val cy = b.centerY(); val rad = b.width() / 2
        val ready = r.turboReady
        val col = Pal.ORANGE
        var sh = 0f
        if (g.nudgeId == -2 && g.nudgeT < 0.35f) sh = sin(g.nudgeT * 60f) * 5f * dp
        val pulse = if (ready) 1f + 0.05f * sin(g.time * 10f) else 1f
        fill.color = if (ready) alpha(col, 230) else Color.argb(170, 12, 16, 40)
        if (ready) fill.setShadowLayer(22f * dp, 0f, 0f, col)
        c.drawCircle(cx + sh, cy, rad * pulse, fill)
        fill.clearShadowLayer()
        // meter ring
        line.strokeWidth = 7f * dp
        line.color = Color.argb(60, 255, 255, 255)
        rect.set(cx - rad + 5f * dp + sh, cy - rad + 5f * dp, cx + rad - 5f * dp + sh, cy + rad - 5f * dp)
        c.drawArc(rect, 0f, 360f, false, line)
        line.color = Pal.GOLD
        val frac = if (r.turboT > 0f) r.turboFrac else r.meter / Cfg.STARS_PER_TURBO.toFloat()
        c.drawArc(rect, -90f, 360f * frac, false, line)
        // flame icon
        val fs = rad * 0.5f
        val fx = cx + sh; val fy = cy - rad * 0.05f
        path.reset()
        path.moveTo(fx, fy - fs)
        path.cubicTo(fx + fs * 0.9f, fy - fs * 0.2f, fx + fs * 0.7f, fy + fs * 0.7f, fx, fy + fs * 0.75f)
        path.cubicTo(fx - fs * 0.7f, fy + fs * 0.7f, fx - fs * 0.9f, fy - fs * 0.2f, fx, fy - fs)
        path.close()
        fill.color = if (ready) Color.WHITE else Color.argb(140, 255, 200, 120)
        c.drawPath(path, fill)
        fill.color = if (ready) Pal.ORANGE else Color.argb(120, 255, 160, 80)
        c.drawCircle(fx, fy + fs * 0.25f, fs * 0.32f, fill)
        small.textSize = 13f * dp
        val label = when { r.turboT > 0f -> ""; ready -> "TURBO!"; else -> "${r.meter}/${Cfg.STARS_PER_TURBO}" }
        c.drawText(label, fx, cy + rad * 0.72f, small)
    }

    private fun hornButton(c: Canvas, g: Game) {
        val b = g.hud.horn
        val cx = b.centerX(); val cy = b.centerY(); val rad = b.width() / 2
        val on = g.hornT < 0.3f
        fill.color = Color.argb(170, 12, 16, 40)
        c.drawCircle(cx, cy, rad * (if (on) 1.06f else 1f), fill)
        line.color = Pal.LILAC; line.strokeWidth = 2.5f * dp
        c.drawCircle(cx, cy, rad, line)
        // a little horn
        val s = rad * 0.45f
        fill.color = if (on) Pal.GOLD else Color.WHITE
        path.reset()
        path.moveTo(cx - s, cy - s * 0.25f); path.lineTo(cx + s * 0.3f, cy - s * 0.8f)
        path.lineTo(cx + s * 0.3f, cy + s * 0.8f); path.lineTo(cx - s, cy + s * 0.25f); path.close()
        c.drawPath(path, fill)
        c.drawCircle(cx - s, cy, s * 0.3f, fill)
        line.color = fill.color; line.strokeWidth = 2.5f * dp
        for (k in 1..2) {
            rect.set(cx + s * 0.1f, cy - s * 0.4f * k, cx + s * 0.6f * k + s * 0.2f, cy + s * 0.4f * k)
            c.drawArc(rect, -40f, 80f, false, line)
        }
    }

    // ---------------------------------------------------------------- pause and results

    private fun drawPause(c: Canvas, g: Game) {
        c.drawRect(0f, 0f, g.W, g.H, dim)
        glowText(c, "Paused", g.W / 2, g.hud.pauseBtns[0].r.top - 30f * dp, 40f * dp, Pal.CYAN)
        for (b in g.hud.pauseBtns) {
            when (b.id) {
                Hud.B_SOUND -> { b.label = if (g.soundOn) "Sound: on" else "Sound: off"; button(c, b, Pal.LILAC, size = 20f * dp) }
                Hud.B_MUSIC -> { b.label = if (g.musicOn) "Music: on" else "Music: off"; button(c, b, Pal.LILAC, size = 20f * dp) }
                Hud.B_RESUME -> button(c, b, Pal.PINK, filled = true, size = 22f * dp)
                else -> button(c, b, Pal.CYAN, size = 22f * dp)
            }
        }
    }

    private fun drawResults(c: Canvas, g: Game) {
        val h = g.hud
        val t = g.resT
        val p = h.resultPanel
        val inF = min(1f, t / 0.35f)
        c.save()
        c.translate(0f, (1f - inF) * g.H * 0.3f)
        fill.color = Color.argb(225, 14, 18, 46)
        c.drawRoundRect(p, 24f * dp, 24f * dp, fill)
        val acc = Worlds.ALL[g.raceIdx / Worlds.RACES].accent
        line.color = acc; line.strokeWidth = 3f * dp; line.setShadowLayer(14f * dp, 0f, 0f, acc)
        c.drawRoundRect(p, 24f * dp, 24f * dp, line); line.clearShadowLayer()

        val title = if (g.resNewBest) "New best!" else "Finished!"
        glowText(c, title, p.centerX(), p.top + 52f * dp, 38f * dp, if (g.resNewBest) Pal.GOLD else Pal.PINK)
        small.textSize = 16f * dp
        val wname = Worlds.ALL[g.raceIdx / Worlds.RACES].name
        c.drawText("$wname · race ${g.raceIdx % Worlds.RACES + 1}", p.centerX(), p.top + 78f * dp, small)

        // time, stars
        val col1 = p.left + p.width() * 0.3f
        val col2 = p.left + p.width() * 0.7f
        val y0 = p.top + p.height() * 0.38f
        glowText(c, fmtTime(g.resTime), col1, y0 + 10f * dp, 50f * dp, Pal.CYAN)
        c.drawText("Best ${fmtTime(g.bestTimeOf(g.raceIdx))}", col1, y0 + 40f * dp, small)
        val shown = ((t - 0.4f) / 0.35f).toInt().coerceIn(0, g.resStars)
        starRow(c, col2, y0 - 6f * dp, 52f * dp, shown, g.time)
        small.textSize = 14f * dp
        c.drawText(when (g.resStars) { 3 -> "Gold!"; 2 -> "Silver!"; else -> "You finished!" }, col2, y0 + 40f * dp, small)

        // coins counting up
        val cf = ((t - 1.4f) / 0.9f).coerceIn(0f, 1f)
        val cy = p.top + p.height() * 0.6f
        coin(c, p.centerX() - 70f * dp, cy, 16f * dp)
        text.textAlign = Paint.Align.LEFT; text.textSize = 28f * dp
        c.drawText("+${(g.resCoins * cf).toInt()}", p.centerX() - 46f * dp, cy + 10f * dp, text)
        text.textAlign = Paint.Align.CENTER
        small.textSize = 14f * dp
        c.drawText("${g.resRoadStars} stars picked up", p.centerX(), cy + 34f * dp, small)
        if (g.resMsg.isNotEmpty() && t > 2.2f) {
            val pop = 1f + 0.06f * sin(g.time * 6f)
            glowText(c, g.resMsg, p.centerX(), cy + 66f * dp, 22f * dp * pop, Pal.MINT)
        }

        if (t > 1.2f) {
            val hasNext = g.nextRaceIdx() >= 0
            if (hasNext) button(c, h.resNext, Pal.PINK, filled = true, size = 20f * dp)
            button(c, h.resAgain, Pal.CYAN, size = 20f * dp)
            button(c, h.resGarage, Pal.GOLD, size = 20f * dp)
            button(c, h.resMap, Pal.LILAC, size = 20f * dp)
        }
        c.restore()
    }
}
