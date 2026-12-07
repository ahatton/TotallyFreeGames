package com.totallyfreegames.neonwhiskers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.floor
import kotlin.math.sin

/**
 * The parallax backgrounds: Night city, Park, Beach and Space, all drawn in code.
 * Each scene also picks the colours of the ground and the obstacles.
 */
class Scenery {
    class Scene(
        val name: String, val skyTop: Int, val skyBottom: Int, val ground: Int,
        val puddle: Int, val plant: Int, val dog: Int, val flower: Int
    )

    val scenes = arrayOf(
        Scene("Night city", Color.rgb(8, 10, 32), Color.rgb(34, 18, 70), Pal.CYAN,
            0xFF3CC8FF.toInt(), 0xFF5CFFB0.toInt(), 0xFFFF9A7A.toInt(), Pal.PINK),
        Scene("Park", Color.rgb(6, 20, 30), Color.rgb(14, 46, 50), 0xFF7CFF6B.toInt(),
            0xFF4FA8FF.toInt(), 0xFF8CFF5C.toInt(), 0xFFFFC46B.toInt(), 0xFFFFE45C.toInt()),
        Scene("Beach", Color.rgb(12, 14, 44), Color.rgb(60, 26, 70), 0xFFFFC46B.toInt(),
            0xFF2EE6D6.toInt(), 0xFFFFB13D.toInt(), 0xFFFF8C9E.toInt(), 0xFFFF5FD2.toInt()),
        Scene("Space", Color.rgb(3, 3, 14), Color.rgb(22, 10, 48), Pal.LILAC,
            0xFFB85CFF.toInt(), 0xFF5CFFE4.toInt(), 0xFFFFB0F0.toInt(), Pal.GOLD),
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val sky = Paint()
    private val path = Path()
    private val rect = RectF()
    private val skyShaders = arrayOfNulls<Shader>(scenes.size)
    private var shaderH = -1f

    /** Which scene index and how far into the cross-fade to the next one (0..1) at [t] seconds. */
    fun sceneAt(t: Float, out: FloatArray) {
        val n = floor(t / Cfg.SCENE_TIME).toInt()
        val into = t - n * Cfg.SCENE_TIME
        out[0] = (n % scenes.size).toFloat()
        out[1] = ((into - (Cfg.SCENE_TIME - Cfg.SCENE_FADE)) / Cfg.SCENE_FADE).coerceIn(0f, 1f)
    }

    /** Draws scene [i] filling the screen. [scroll] is the world scroll in px; [gy] the ground line. */
    fun draw(c: Canvas, i: Int, w: Float, h: Float, gy: Float, scroll: Float, t: Float, dp: Float) {
        val s = scenes[i]
        if (shaderH != h) { shaderH = h; skyShaders.fill(null) }
        val sh = skyShaders[i] ?: LinearGradient(0f, 0f, 0f, gy, s.skyTop, s.skyBottom, Shader.TileMode.CLAMP)
            .also { skyShaders[i] = it }
        sky.shader = sh
        c.drawRect(0f, 0f, w, h, sky)
        when (i) {
            0 -> city(c, w, h, gy, scroll, t, dp)
            1 -> park(c, w, h, gy, scroll, t, dp)
            2 -> beach(c, w, h, gy, scroll, t, dp)
            else -> space(c, w, h, gy, scroll, t, dp)
        }
        ground(c, s, w, h, gy, scroll, dp)
    }

    private fun stars(c: Canvas, w: Float, gy: Float, scroll: Float, t: Float, dp: Float, n: Int, par: Float) {
        for (k in 0 until n) {
            val x = ((hash01(k, 3) * w * 1.5f - scroll * par) % (w * 1.5f) + w * 1.5f) % (w * 1.5f)
            val y = hash01(k, 5) * gy * 0.7f
            val tw = 0.5f + 0.5f * sin(t * (1f + hash01(k, 7) * 3f) + k)
            fill.color = Color.argb((60 + 150 * tw).toInt(), 255, 255, 255)
            c.drawCircle(x, y, (1f + hash01(k, 9) * 1.6f) * dp, fill)
        }
    }

    private fun glow(col: Int, width: Float, blur: Float) {
        line.color = col; line.strokeWidth = width; line.setShadowLayer(blur, 0f, 0f, col)
    }

    private fun city(c: Canvas, w: Float, h: Float, gy: Float, scroll: Float, t: Float, dp: Float) {
        stars(c, w, gy, scroll, t, dp, 30, 0.02f)
        fill.color = Color.argb(40, 255, 245, 220)
        c.drawCircle(w * 0.1f, h * 0.34f, h * 0.08f, fill)
        fill.color = Color.argb(230, 255, 245, 220)
        c.drawCircle(w * 0.1f, h * 0.34f, h * 0.05f, fill)
        // far buildings
        val step = w * 0.11f
        val off = scroll * 0.12f
        val first = floor(off / step).toInt()
        for (k in first..first + (w / step).toInt() + 1) {
            val bx = k * step - off
            val bw = step * (0.65f + hash01(k, 1) * 0.3f)
            val bh = h * (0.18f + hash01(k, 2) * 0.3f)
            rect.set(bx, gy - bh, bx + bw, gy)
            fill.color = Color.rgb(18, 14, 46)
            c.drawRect(rect, fill)
            line.clearShadowLayer()
            line.color = alpha(if (hash01(k, 4) < 0.5f) Pal.CYAN else Pal.PINK, 110); line.strokeWidth = 1.5f * dp
            c.drawRect(rect, line)
            val ws = bw / 5f
            var wy = gy - bh + ws
            var row = 0
            while (wy < gy - ws * 1.5f) {
                for (col in 0 until 3) {
                    val lit = hash01(k * 31 + row * 7 + col, 6)
                    if (lit < 0.45f) continue
                    fill.color = if (lit > 0.85f) alpha(Pal.PINK, 150) else Color.argb(130, 255, 220, 120)
                    c.drawRect(bx + ws * (0.6f + col * 1.4f), wy, bx + ws * (1.3f + col * 1.4f), wy + ws * 0.7f, fill)
                }
                wy += ws * 1.3f; row++
            }
        }
        // street lamps
        val ls = w * 0.45f
        val loff = scroll * 0.5f
        val lf = floor(loff / ls).toInt()
        for (k in lf..lf + (w / ls).toInt() + 1) {
            val lx = k * ls - loff + ls * 0.3f
            line.clearShadowLayer()
            line.color = Color.rgb(60, 60, 100); line.strokeWidth = 4f * dp
            c.drawLine(lx, gy, lx, gy - h * 0.32f, line)
            c.drawLine(lx, gy - h * 0.32f, lx + h * 0.05f, gy - h * 0.32f, line)
            fill.color = Color.argb(50, 255, 220, 140)
            c.drawCircle(lx + h * 0.05f, gy - h * 0.3f, h * 0.06f, fill)
            fill.color = Color.rgb(255, 230, 160)
            c.drawCircle(lx + h * 0.05f, gy - h * 0.3f, h * 0.014f, fill)
        }
    }

    private fun park(c: Canvas, w: Float, h: Float, gy: Float, scroll: Float, t: Float, dp: Float) {
        stars(c, w, gy, scroll, t, dp, 20, 0.02f)
        fill.color = Color.argb(220, 255, 250, 230)
        c.drawCircle(w * 0.18f, h * 0.18f, h * 0.05f, fill)
        // rolling hills (two layers)
        for (layer in 0..1) {
            val par = if (layer == 0) 0.08f else 0.2f
            val base = gy - h * (if (layer == 0) 0.25f else 0.12f)
            val amp = h * (if (layer == 0) 0.08f else 0.05f)
            path.reset()
            path.moveTo(0f, gy)
            var x = 0f
            while (x <= w + 20f * dp) {
                val wx = (x + scroll * par) / w
                val y = base - amp * (sin(wx * 4.1f + layer) * 0.6f + sin(wx * 9.3f + 2f * layer) * 0.4f)
                path.lineTo(x, y)
                x += 16f * dp
            }
            path.lineTo(w + 20f * dp, gy)
            path.close()
            fill.color = if (layer == 0) Color.rgb(10, 36, 40) else Color.rgb(12, 48, 44)
            c.drawPath(path, fill)
            line.clearShadowLayer()
            line.color = alpha(0xFF7CFF6B.toInt(), if (layer == 0) 60 else 110); line.strokeWidth = 2f * dp
            c.drawPath(path, line)
        }
        // round trees
        val ts = w * 0.32f
        val toff = scroll * 0.35f
        val tf = floor(toff / ts).toInt()
        for (k in tf..tf + (w / ts).toInt() + 1) {
            val tx = k * ts - toff + hash01(k, 11) * ts * 0.5f
            val th = h * (0.2f + hash01(k, 12) * 0.1f)
            line.clearShadowLayer()
            line.color = Color.rgb(70, 50, 60); line.strokeWidth = 6f * dp
            c.drawLine(tx, gy, tx, gy - th, line)
            fill.color = Color.rgb(16, 60, 48)
            c.drawCircle(tx, gy - th, h * 0.08f, fill)
            line.color = alpha(0xFF8CFF5C.toInt(), 140); line.strokeWidth = 2.5f * dp
            c.drawCircle(tx, gy - th, h * 0.08f, line)
        }
        // fireflies
        for (k in 0 until 14) {
            val fx = ((hash01(k, 21) * w * 1.3f - scroll * 0.3f + sin(t * 0.7f + k) * 20f * dp) % (w * 1.3f) + w * 1.3f) % (w * 1.3f)
            val fy = gy - h * (0.05f + hash01(k, 22) * 0.4f) + sin(t * 1.3f + k * 2f) * 10f * dp
            val a = 0.5f + 0.5f * sin(t * 3f + k * 1.7f)
            fill.color = Color.argb((a * 220).toInt(), 230, 255, 120)
            c.drawCircle(fx, fy, 2.5f * dp, fill)
            fill.color = Color.argb((a * 50).toInt(), 230, 255, 120)
            c.drawCircle(fx, fy, 8f * dp, fill)
        }
    }

    private fun beach(c: Canvas, w: Float, h: Float, gy: Float, scroll: Float, t: Float, dp: Float) {
        stars(c, w, gy, scroll, t, dp, 30, 0.02f)
        val mx = w * 0.72f; val my = h * 0.22f
        fill.color = Color.argb(40, 255, 220, 200); c.drawCircle(mx, my, h * 0.14f, fill)
        fill.color = Color.rgb(255, 225, 210); c.drawCircle(mx, my, h * 0.09f, fill)
        // sea
        val seaTop = gy - h * 0.3f
        fill.color = Color.rgb(16, 30, 70)
        c.drawRect(0f, seaTop, w, gy, fill)
        // moon reflection
        for (k in 0 until 6) {
            val y = seaTop + (k + 0.5f) * (gy - seaTop) / 7f
            val half = h * (0.07f - k * 0.008f) * (0.8f + 0.2f * sin(t * 2f + k))
            line.clearShadowLayer(); line.color = Color.argb(120, 255, 225, 210); line.strokeWidth = 3f * dp
            c.drawLine(mx - half, y, mx + half, y, line)
        }
        // waves
        for (k in 0..2) {
            val y0 = seaTop + (k + 0.3f) * (gy - seaTop) / 3.2f
            path.reset()
            var x = 0f
            val par = 0.15f + k * 0.1f
            while (x <= w + 10f * dp) {
                val y = y0 + sin((x + scroll * par) / (40f * dp) + t * 1.5f + k) * 3f * dp
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 10f * dp
            }
            line.color = alpha(0xFF2EE6D6.toInt(), 90 + k * 40); line.strokeWidth = 2f * dp
            c.drawPath(path, line)
        }
        // palm trees
        val ps = w * 0.55f
        val poff = scroll * 0.45f
        val pf = floor(poff / ps).toInt()
        for (k in pf..pf + (w / ps).toInt() + 1) {
            val px = k * ps - poff + hash01(k, 31) * ps * 0.4f
            val top = gy - h * 0.38f
            path.reset()
            path.moveTo(px, gy)
            path.quadTo(px + h * 0.02f, gy - h * 0.2f, px + h * 0.07f, top)
            line.color = Color.rgb(110, 70, 60); line.strokeWidth = 7f * dp
            c.drawPath(path, line)
            glow(0xFF5CFFB0.toInt(), 4f * dp, 6f * dp)
            for (f in 0 until 5) {
                val a = -2.8f + f * 0.62f
                val ex = px + h * 0.07f + kotlin.math.cos(a) * h * 0.12f
                val ey = top + sin(a) * h * 0.05f + h * 0.05f
                path.reset()
                path.moveTo(px + h * 0.07f, top)
                path.quadTo((px + h * 0.07f + ex) / 2f, top - h * 0.05f, ex, ey)
                c.drawPath(path, line)
            }
            line.clearShadowLayer()
        }
    }

    private fun space(c: Canvas, w: Float, h: Float, gy: Float, scroll: Float, t: Float, dp: Float) {
        stars(c, w, gy, scroll, t, dp, 90, 0.04f)
        // planets
        val ps = w * 0.8f
        val off = scroll * 0.1f
        val pf = floor(off / ps).toInt()
        val cols = intArrayOf(0xFFFF9A7A.toInt(), 0xFF5CB8FF.toInt(), 0xFFB98CFF.toInt(), 0xFF5CFFB0.toInt())
        for (k in pf..pf + (w / ps).toInt() + 1) {
            val px = k * ps - off + hash01(k, 41) * ps * 0.5f
            val py = h * (0.15f + hash01(k, 42) * 0.3f)
            val pr = h * (0.05f + hash01(k, 43) * 0.07f)
            val col = cols[(hash01(k, 44) * cols.size).toInt().coerceIn(0, cols.size - 1)]
            fill.color = alpha(col, 40); c.drawCircle(px, py, pr * 1.4f, fill)
            fill.color = mix(col, Pal.NAVY, 0.5f); c.drawCircle(px, py, pr, fill)
            glow(col, 2.5f * dp, 8f * dp)
            c.drawCircle(px, py, pr, line)
            if (hash01(k, 45) < 0.6f) {
                rect.set(px - pr * 1.7f, py - pr * 0.35f, px + pr * 1.7f, py + pr * 0.35f)
                c.save(); c.rotate(-15f, px, py)
                c.drawOval(rect, line)
                c.restore()
            }
            line.clearShadowLayer()
        }
        // shooting star every so often
        val ss = (t % 7f) / 0.8f
        if (ss < 1f) {
            val sx = w * (0.9f - ss * 0.5f); val sy = h * (0.1f + ss * 0.2f)
            line.color = Color.argb(((1f - ss) * 255).toInt(), 255, 255, 255); line.strokeWidth = 2f * dp
            c.drawLine(sx, sy, sx + w * 0.06f, sy - h * 0.03f, line)
        }
    }

    private fun ground(c: Canvas, s: Scene, w: Float, h: Float, gy: Float, scroll: Float, dp: Float) {
        fill.color = mix(s.skyTop, Color.BLACK, 0.3f)
        c.drawRect(0f, gy, w, h, fill)
        glow(s.ground, 3f * dp, 10f * dp)
        c.drawLine(0f, gy, w, gy, line)
        line.clearShadowLayer()
        line.color = alpha(s.ground, 90); line.strokeWidth = 3f * dp
        val step = w * 0.08f
        val off = scroll % step
        var x = -off
        val dy = gy + (h - gy) * 0.45f
        while (x < w) {
            c.drawLine(x, dy, x + step * 0.4f, dy, line)
            x += step
        }
    }
}
