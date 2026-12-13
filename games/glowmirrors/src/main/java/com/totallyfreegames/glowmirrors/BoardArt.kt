package com.totallyfreegames.glowmirrors

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.totallyfreegames.glowmirrors.Palette.blend
import com.totallyfreegames.glowmirrors.Palette.withAlpha
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a board in the "thin laser" look: thin bright beams with a soft halo and flowing
 * specks, glassy mirror lines (turnable ones in a faint ring), and diamond crystal creatures.
 * Used by the play screen and the launcher card preview.
 */
class BoardArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()
    private var dash: DashPathEffect? = null
    private var dashFor = -1f

    /** Per-frame inputs that aren't the board itself. */
    class Look {
        var theme = Palette.THEMES[0]
        var beam = Palette.BEAMS[0]
        var t = 0f
        /** Seconds since each crystal cell lit up (large = long ago), or -1 if not lit. */
        var litAge: FloatArray? = null
        /** Seconds since each cell was poked (crystal tapped, fixed piece tapped). */
        var pokeAge: FloatArray? = null
        var hintCell = -1
        var hintAge = 0f
        /** 0..1 while the solved celebration plays, else -1. */
        var cheer = -1f
    }

    /**
     * Draws [lv] into [area] (already sized to the board's shape). [angle] is each cell's drawn
     * mirror angle in degrees (0 = `|`, 45 = `/`); [tr] holds the last trace.
     */
    fun draw(c: Canvas, area: RectF, lv: Level, angle: FloatArray, tr: Tracer, look: Look) {
        val cs = area.width() / lv.w
        val th = look.theme
        val t = look.t

        // board panel and grid
        fill.color = blend(th.bg, Color.WHITE, 0.035f)
        c.drawRoundRect(area, cs * 0.18f, cs * 0.18f, fill)
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = th.grid; stroke.strokeWidth = max(1f, cs * 0.02f)
        for (k in 1 until lv.w) { val x = area.left + k * cs; c.drawLine(x, area.top, x, area.bottom, stroke) }
        for (k in 1 until lv.h) { val y = area.top + k * cs; c.drawLine(area.left, y, area.right, y, stroke) }
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = withAlpha(th.grid, 0xFF); stroke.strokeWidth = max(1.5f, cs * 0.03f)
        c.drawRoundRect(area, cs * 0.18f, cs * 0.18f, stroke)

        // things under the beams
        for (i in lv.cells.indices) {
            val p = lv.cells[i] ?: continue
            val cx = area.left + (i % lv.w + 0.5f) * cs
            val cy = area.top + (i / lv.w + 0.5f) * cs
            when (p.kind) {
                Kind.WALL -> wall(c, cx, cy, cs, th)
                Kind.FILTER -> filter(c, cx, cy, cs, Palette.PUZZLE[p.colour], t)
                Kind.PORTAL -> portal(c, cx, cy, cs, Palette.PORTAL[(p.pair - 1).coerceAtLeast(0) % Palette.PORTAL.size], t)
                else -> {}
            }
        }

        beams(c, area, cs, tr, look)

        // pieces on top
        for (i in lv.cells.indices) {
            val p = lv.cells[i] ?: continue
            val cx = area.left + (i % lv.w + 0.5f) * cs
            val cy = area.top + (i / lv.w + 0.5f) * cs
            val poke = look.pokeAge?.get(i) ?: 99f
            when (p.kind) {
                Kind.MIRROR, Kind.SPLITTER -> mirror(c, cx, cy, cs, angle[i], p, poke)
                Kind.LASER -> laser(c, cx, cy, cs, p, look)
                Kind.CRYSTAL -> crystal(c, cx, cy, cs, p, tr.lit[i], tr.wrong[i], look.litAge?.get(i) ?: -1f, poke, look, i)
                else -> {}
            }
        }

        // hint: a pulsing ring and a turn arrow
        if (look.hintCell >= 0 && look.hintAge < 6f) {
            val i = look.hintCell
            val cx = area.left + (i % lv.w + 0.5f) * cs
            val cy = area.top + (i / lv.w + 0.5f) * cs
            val fade = if (look.hintAge > 5f) 6f - look.hintAge else 1f
            val pulse = 0.5f + 0.5f * sin(look.hintAge * 7f)
            stroke.color = withAlpha(Palette.YELLOW, (200 * fade).toInt())
            stroke.strokeWidth = cs * (0.05f + 0.03f * pulse)
            c.drawCircle(cx, cy, cs * (0.46f + 0.04f * pulse), stroke)
            // clockwise arrow round the top right
            rect.set(cx - cs * 0.62f, cy - cs * 0.62f, cx + cs * 0.62f, cy + cs * 0.62f)
            stroke.strokeWidth = cs * 0.05f
            c.drawArc(rect, -100f, 70f, false, stroke)
            val a = Math.toRadians(-30.0)
            val ax = cx + (cos(a) * cs * 0.62f).toFloat(); val ay = cy + (sin(a) * cs * 0.62f).toFloat()
            c.drawLine(ax, ay, ax - cs * 0.14f, ay - cs * 0.05f, stroke)
            c.drawLine(ax, ay, ax + cs * 0.02f, ay - cs * 0.15f, stroke)
        }
    }

    private fun wall(c: Canvas, cx: Float, cy: Float, cs: Float, th: Theme) {
        val r = cs * 0.44f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        fill.color = th.wall
        c.drawRoundRect(rect, cs * 0.1f, cs * 0.1f, fill)
        fill.color = blend(th.wall, Color.WHITE, 0.12f)
        rect.set(cx - r, cy - r, cx + r, cy - r + cs * 0.12f)
        c.drawRoundRect(rect, cs * 0.06f, cs * 0.06f, fill)
        // brick lines, so walls don't look like empty tiles
        stroke.color = blend(th.wall, Color.BLACK, 0.35f); stroke.strokeWidth = cs * 0.025f
        stroke.strokeCap = Paint.Cap.BUTT
        val y1 = cy - r * 0.2f; val y2 = cy + r * 0.4f
        c.drawLine(cx - r, y1, cx + r, y1, stroke)
        c.drawLine(cx - r, y2, cx + r, y2, stroke)
        c.drawLine(cx - r * 0.2f, cy - r + cs * 0.1f, cx - r * 0.2f, y1, stroke)
        c.drawLine(cx + r * 0.45f, y1, cx + r * 0.45f, y2, stroke)
        c.drawLine(cx - r * 0.5f, y1, cx - r * 0.5f, y2, stroke)
        c.drawLine(cx + r * 0.1f, y2, cx + r * 0.1f, cy + r, stroke)
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = blend(th.wall, Color.WHITE, 0.2f); stroke.strokeWidth = cs * 0.025f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        c.drawRoundRect(rect, cs * 0.1f, cs * 0.1f, stroke)
    }

    private fun filter(c: Canvas, cx: Float, cy: Float, cs: Float, col: Int, t: Float) {
        val r = cs * 0.36f
        rect.set(cx - r, cy - r, cx + r, cy + r)
        fill.color = withAlpha(col, 0x48)
        c.drawRoundRect(rect, cs * 0.08f, cs * 0.08f, fill)
        stroke.color = withAlpha(col, 0xD0); stroke.strokeWidth = cs * 0.035f
        c.drawRoundRect(rect, cs * 0.08f, cs * 0.08f, stroke)
        // a little shine sliding across
        val s = ((t * 0.4f) % 1.6f) - 0.3f
        if (s in 0f..1f) {
            stroke.color = withAlpha(Color.WHITE, (120 * sin(s * Math.PI).toFloat()).toInt())
            stroke.strokeWidth = cs * 0.04f
            val x = cx - r + 2 * r * s
            c.drawLine(x - r * 0.2f, cy + r * 0.7f, x + r * 0.2f, cy - r * 0.7f, stroke)
        }
    }

    private fun portal(c: Canvas, cx: Float, cy: Float, cs: Float, col: Int, t: Float) {
        fill.color = withAlpha(col, 0x30)
        c.drawCircle(cx, cy, cs * 0.4f, fill)
        stroke.color = col
        for (k in 0 until 3) {
            val r = cs * (0.38f - k * 0.1f)
            rect.set(cx - r, cy - r, cx + r, cy + r)
            stroke.strokeWidth = cs * 0.035f
            val start = (t * (90f + k * 50f) * (if (k % 2 == 0) 1f else -1f)) % 360f
            stroke.color = withAlpha(col, 255 - k * 60)
            c.drawArc(rect, start, 200f, false, stroke)
        }
        fill.color = withAlpha(Color.WHITE, 0xC0)
        c.drawCircle(cx, cy, cs * 0.05f, fill)
    }

    private fun beams(c: Canvas, area: RectF, cs: Float, tr: Tracer, look: Look) {
        val half = cs / 2f
        val t = look.t
        val segs = tr.segs
        val cheer = look.cheer
        val sparkle = look.beam.mode == 2
        // three passes so halos never cover another beam's core
        for (pass in 0 until 3) {
            for (k in 0 until tr.segCount) {
                val o = k * 5
                val x0 = area.left + segs[o] * half; val y0 = area.top + segs[o + 1] * half
                val x1 = area.left + segs[o + 2] * half; val y1 = area.top + segs[o + 3] * half
                val col = Palette.beam(segs[o + 4], look.beam, t)
                when (pass) {
                    0 -> {
                        stroke.color = withAlpha(col, if (cheer >= 0f) 0x70 else 0x40)
                        stroke.strokeWidth = cs * 0.24f
                        c.drawLine(x0, y0, x1, y1, stroke)
                    }
                    1 -> {
                        stroke.color = withAlpha(col, 0xC0)
                        stroke.strokeWidth = cs * 0.09f
                        c.drawLine(x0, y0, x1, y1, stroke)
                        stroke.color = blend(col, Color.WHITE, 0.75f)
                        stroke.strokeWidth = cs * 0.035f
                        c.drawLine(x0, y0, x1, y1, stroke)
                    }
                    else -> {
                        // specks flowing along the beam
                        val len = hypot(x1 - x0, y1 - y0)
                        if (len < 1f) continue
                        val gap = cs * 0.55f
                        val off = (t * cs * 1.6f) % gap
                        var d = off
                        while (d < len) {
                            val f = d / len
                            val x = x0 + (x1 - x0) * f; val y = y0 + (y1 - y0) * f
                            if (sparkle) {
                                val tw = 0.5f + 0.5f * sin(t * 9f + x * 0.05f + y * 0.07f)
                                fill.color = withAlpha(Color.WHITE, (90 + 165 * tw).toInt())
                                starDot(c, x, y, cs * (0.05f + 0.06f * tw))
                            } else {
                                fill.color = withAlpha(Color.WHITE, 0xD0)
                                c.drawCircle(x, y, cs * 0.035f, fill)
                            }
                            d += gap
                        }
                    }
                }
            }
        }
        // sparks where a beam hits a mirror face-on: white, so they show on any beam colour
        for (k in 0 until tr.sparkCount) {
            val x = area.left + tr.sparks[k * 2] * half
            val y = area.top + tr.sparks[k * 2 + 1] * half
            val fl = 0.6f + 0.4f * sin(t * 25f + k)
            fill.color = withAlpha(Color.WHITE, (200 * fl).toInt())
            c.drawCircle(x, y, cs * 0.05f, fill)
            stroke.color = withAlpha(Color.WHITE, (235 * fl).toInt())
            stroke.strokeWidth = cs * 0.035f
            for (r in 0 until 6) {
                val a = r * 1.047f + t * 3f
                val l = cs * (0.1f + 0.08f * fl)
                c.drawLine(x, y, x + cos(a) * l, y + sin(a) * l, stroke)
            }
        }
    }

    private fun starDot(c: Canvas, x: Float, y: Float, r: Float) {
        path.reset()
        path.moveTo(x, y - r); path.lineTo(x + r * 0.3f, y - r * 0.3f); path.lineTo(x + r, y)
        path.lineTo(x + r * 0.3f, y + r * 0.3f); path.lineTo(x, y + r); path.lineTo(x - r * 0.3f, y + r * 0.3f)
        path.lineTo(x - r, y); path.lineTo(x - r * 0.3f, y - r * 0.3f); path.close()
        c.drawPath(path, fill)
    }

    private fun mirror(c: Canvas, cx: Float, cy: Float, cs: Float, deg: Float, p: Piece, poke: Float) {
        if (p.turnable) {
            stroke.color = withAlpha(Palette.MIRROR, 0x48); stroke.strokeWidth = cs * 0.025f
            c.drawCircle(cx, cy, cs * 0.44f, stroke)
            fill.color = withAlpha(Palette.MIRROR, 0x10)
            c.drawCircle(cx, cy, cs * 0.44f, fill)
        }
        // a fixed piece that was tapped shakes a little
        val shake = if (poke < 0.3f) sin(poke * 60f) * (0.3f - poke) * 20f else 0f
        c.save()
        c.rotate(deg + shake, cx, cy)
        val l = cs * 0.4f
        val split = p.kind == Kind.SPLITTER
        val base = if (p.turnable) Palette.MIRROR else blend(Palette.MIRROR, Color.GRAY, 0.45f)
        stroke.color = withAlpha(base, 0x50); stroke.strokeWidth = cs * 0.16f
        c.drawLine(cx, cy - l, cx, cy + l, stroke)
        if (split) {
            if (dashFor != cs) { dash = DashPathEffect(floatArrayOf(cs * 0.11f, cs * 0.06f), 0f); dashFor = cs }
            stroke.pathEffect = dash
        }
        stroke.color = withAlpha(base, 0xF0); stroke.strokeWidth = cs * (if (split) 0.09f else 0.07f)
        c.drawLine(cx, cy - l, cx, cy + l, stroke)
        stroke.pathEffect = null
        stroke.color = withAlpha(Color.WHITE, if (split) 0xB0 else 0xE0); stroke.strokeWidth = cs * 0.025f
        c.drawLine(cx - cs * 0.012f, cy - l * 0.9f, cx - cs * 0.012f, cy + l * 0.9f, stroke)
        if (!p.turnable) {
            // fixed: little bolts at the ends
            fill.color = blend(Palette.MIRROR, Color.DKGRAY, 0.5f)
            c.drawCircle(cx, cy - l, cs * 0.045f, fill)
            c.drawCircle(cx, cy + l, cs * 0.045f, fill)
        }
        c.restore()
    }

    private fun laser(c: Canvas, cx: Float, cy: Float, cs: Float, p: Piece, look: Look) {
        val col = Palette.beam(p.colour, look.beam, look.t)
        c.save()
        c.rotate(p.dir * 90f - 90f, cx, cy) // drawn pointing right
        val r = cs * 0.3f
        rect.set(cx - r, cy - r, cx + r * 0.6f, cy + r)
        fill.color = withAlpha(col, 0x40)
        c.drawRoundRect(rect.left - cs * 0.06f, rect.top - cs * 0.06f, rect.right + cs * 0.06f, rect.bottom + cs * 0.06f, cs * 0.14f, cs * 0.14f, fill)
        fill.color = blend(col, Color.BLACK, 0.55f)
        c.drawRoundRect(rect, cs * 0.1f, cs * 0.1f, fill)
        stroke.color = col; stroke.strokeWidth = cs * 0.04f
        c.drawRoundRect(rect, cs * 0.1f, cs * 0.1f, stroke)
        // nozzle
        fill.color = col
        rect.set(cx + r * 0.6f, cy - r * 0.35f, cx + r * 1.45f, cy + r * 0.35f)
        c.drawRoundRect(rect, cs * 0.04f, cs * 0.04f, fill)
        // glowing core
        val pulse = 0.7f + 0.3f * sin(look.t * 4f)
        fill.color = withAlpha(Color.WHITE, (230 * pulse).toInt())
        c.drawCircle(cx - r * 0.2f, cy, r * 0.32f, fill)
        c.restore()
    }

    private fun crystal(
        c: Canvas, cx0: Float, cy0: Float, cs: Float, p: Piece, lit: Boolean, wrong: Boolean,
        litAge: Float, poke: Float, look: Look, cell: Int,
    ) {
        val t = look.t
        // white crystals glow in the beam colour (plain white on boards with puzzle colours)
        val col = Palette.beam(p.colour, look.beam, t)
        var cx = cx0; var cy = cy0
        var sx = 1f; var sy = 1f
        if (lit && litAge >= 0f && litAge < 0.6f) {
            // happy bounce when it wakes up
            val k = exp(-litAge * 6f) * sin(litAge * 22f)
            sy = 1f + 0.18f * k; sx = 1f - 0.12f * k
            cy -= cs * 0.08f * abs(k)
        }
        if (look.cheer >= 0f && lit) {
            cy -= cs * 0.1f * abs(sin(look.cheer * 14f + cell))
        }
        if (poke < 0.5f) {
            val k = exp(-poke * 7f) * sin(poke * 30f)
            sy *= 1f + 0.15f * k; sx *= 1f - 0.1f * k
        }
        if (wrong) cx += sin(t * 18f) * cs * 0.025f
        val rw = cs * 0.3f * sx; val rh = cs * 0.4f * sy

        path.reset()
        path.moveTo(cx, cy - rh); path.lineTo(cx + rw, cy); path.lineTo(cx, cy + rh); path.lineTo(cx - rw, cy); path.close()
        if (lit) {
            fill.color = withAlpha(col, 0x50)
            c.drawCircle(cx, cy, cs * 0.46f, fill)
            fill.color = col
            c.drawPath(path, fill)
            // facets
            stroke.color = withAlpha(Color.WHITE, 0x90); stroke.strokeWidth = cs * 0.02f
            c.drawLine(cx - rw * 0.5f, cy - rh * 0.5f, cx, cy - rh * 0.2f, stroke)
            c.drawLine(cx, cy - rh * 0.2f, cx + rw * 0.5f, cy - rh * 0.5f, stroke)
        } else {
            fill.color = withAlpha(col, 0x22)
            c.drawPath(path, fill)
            stroke.color = withAlpha(col, 0x90); stroke.strokeWidth = cs * 0.035f
            c.drawPath(path, stroke)
        }

        // face
        val ink = if (lit) blend(col, Color.BLACK, 0.8f) else withAlpha(col, 0xC0)
        val ey = cy + rh * 0.05f
        val ex = rw * 0.32f
        stroke.color = ink; stroke.strokeWidth = cs * 0.03f
        fill.color = ink
        when {
            lit -> {
                c.drawCircle(cx - ex, ey, cs * 0.032f, fill)
                c.drawCircle(cx + ex, ey, cs * 0.032f, fill)
                rect.set(cx - rw * 0.28f, ey + rh * 0.05f, cx + rw * 0.28f, ey + rh * 0.38f)
                c.drawArc(rect, 10f, 160f, false, stroke)
            }
            wrong -> {
                // puzzled: one eye big, one small, wiggly mouth
                c.drawCircle(cx - ex, ey, cs * 0.035f, fill)
                c.drawCircle(cx + ex, ey, cs * 0.02f, fill)
                c.drawLine(cx + ex - cs * 0.04f, ey - rh * 0.22f, cx + ex + cs * 0.04f, ey - rh * 0.3f, stroke)
                val my = ey + rh * 0.3f
                path.reset()
                path.moveTo(cx - rw * 0.2f, my)
                path.quadTo(cx - rw * 0.1f, my - rh * 0.08f, cx, my)
                path.quadTo(cx + rw * 0.1f, my + rh * 0.08f, cx + rw * 0.2f, my)
                c.drawPath(path, stroke)
            }
            else -> {
                // asleep: closed eyes, little "z"s now and then
                rect.set(cx - ex - cs * 0.04f, ey - cs * 0.03f, cx - ex + cs * 0.04f, ey + cs * 0.03f)
                c.drawArc(rect, 20f, 140f, false, stroke)
                rect.set(cx + ex - cs * 0.04f, ey - cs * 0.03f, cx + ex + cs * 0.04f, ey + cs * 0.03f)
                c.drawArc(rect, 20f, 140f, false, stroke)
                val zt = (t * 0.5f + cell * 0.37f) % 3f
                if (zt < 1.4f) {
                    val a = if (zt < 0.3f) zt / 0.3f else if (zt > 1.1f) (1.4f - zt) / 0.3f else 1f
                    val zx = cx + rw * 0.8f + zt * cs * 0.1f
                    val zy = cy - rh * 0.6f - zt * cs * 0.18f
                    val zs = cs * 0.07f
                    stroke.color = withAlpha(col, (170 * a).toInt()); stroke.strokeWidth = cs * 0.022f
                    c.drawLine(zx - zs, zy - zs, zx + zs, zy - zs, stroke)
                    c.drawLine(zx + zs, zy - zs, zx - zs, zy + zs, stroke)
                    c.drawLine(zx - zs, zy + zs, zx + zs, zy + zs, stroke)
                }
            }
        }
    }

    companion object {
        /** Fits a board of [w]x[h] squares into [box], centred. */
        fun fit(out: RectF, box: RectF, w: Int, h: Int) {
            val cs = min(box.width() / w, box.height() / h)
            val bw = cs * w; val bh = cs * h
            out.set(box.centerX() - bw / 2f, box.centerY() - bh / 2f, box.centerX() + bw / 2f, box.centerY() + bh / 2f)
        }
    }
}
