package com.totallyfreegames.neonscribbles

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Draws a whole frame: the page, live stroke, top strip, bottom bar, pop-outs and dialogs. */
class Chrome(private val dp: Float) {
    private val navy = 0xFF0B1026.toInt()
    private val btnBg = 0xFF151C40.toInt()
    private val btnBgOn = 0xFF2A3478.toInt()
    private val cyan = 0xFF19D3FF.toInt()
    private val pink = 0xFFFF5CC8.toInt()
    private val green = 0xFF3DFF7A.toInt()
    private val yellow = 0xFFFFD84D.toInt()
    private val purple = 0xFFB06BFF.toInt()
    private val orange = 0xFFFF9A3D.toInt()
    private val toolColors = intArrayOf(cyan, pink, green, yellow, orange)
    private val topColors = intArrayOf(yellow, green, cyan, pink, purple)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x55667799
        pathEffect = DashPathEffect(floatArrayOf(14f, 12f), 0f)
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val r = RectF()
    private val tile = RectF()

    private var thumbs = arrayOfNulls<Bitmap>(Pages.COUNT)
    private var thumbW = 0

    fun draw(c: Canvas, s: Scribbles) {
        val L = s.layout
        c.drawColor(navy)
        drawPage(c, s, L)
        drawTop(c, s, L)
        drawBar(c, s, L)
        if (s.popout >= 0) drawPopout(c, s, L)
        if (s.pickerOpen) drawPicker(c, s, L)
        if (s.confirmAction != null) drawConfirm(c, L)
        if (s.saveAnim > 0f) drawSaved(c, s, L)
    }

    // ---- page ----

    private fun drawPage(c: Canvas, s: Scribbles, L: Layout) {
        val cr = L.canvas
        val p = s.paper
        // glowing frame
        ring.color = cyan
        ring.strokeWidth = 3f * dp
        ring.setShadowLayer(10f * dp, 0f, 0f, cyan)
        c.drawRoundRect(cr, 14f * dp, 14f * dp, ring)
        ring.clearShadowLayer()
        if (!p.ready) return
        c.save()
        c.clipPath(L.canvasClip)
        c.translate(cr.left, cr.top)
        c.drawBitmap(p.drawing, 0f, 0f, null)
        if (s.tool == Tool.MAGIC && s.magic == MagicType.MIRROR) {
            dash.strokeWidth = 3f * dp
            c.drawLine(p.w / 2f, 0f, p.w / 2f, p.h.toFloat(), dash)
        }
        s.stroke?.let { Brushes.draw(c, it, s.time + 0.01f) }
        s.pendingStamp?.let {
            val t = s.stampT / Scribbles.STAMP_POP
            val k = if (t < 0.65f) 1.2f * (t / 0.65f) else 1.2f - 0.2f * ((t - 0.65f) / 0.35f)
            if (k > 0.02f) Stamps.draw(c, it.kind, it.x, it.y, it.size * k, it.color)
        }
        p.outline?.let { c.drawBitmap(it, 0f, 0f, null) }
        c.restore()
    }

    // ---- buttons ----

    private fun button(c: Canvas, b: RectF, color: Int, on: Boolean, pressed: Boolean = false, round: Boolean = false) {
        val rad = if (round) b.width() / 2f else b.height() * 0.26f
        fill.color = if (on || pressed) btnBgOn else btnBg
        c.drawRoundRect(b, rad, rad, fill)
        ring.color = color
        ring.alpha = if (on) 255 else 170
        ring.strokeWidth = (if (on) 4f else 2.2f) * dp
        ring.setShadowLayer((if (on) 12f else 5f) * dp, 0f, 0f, color)
        c.drawRoundRect(b, rad, rad, ring)
        ring.clearShadowLayer()
        ring.alpha = 255
    }

    private fun drawTop(c: Canvas, s: Scribbles, L: Layout) {
        // Games pill: back arrow + label
        val g = L.games
        button(c, g, cyan, false, s.pressed == Id.GAMES)
        val u = g.height()
        line.color = cyan
        line.strokeWidth = 4f * dp
        path.rewind()
        path.moveTo(g.left + u * 0.48f, g.centerY() - u * 0.2f)
        path.lineTo(g.left + u * 0.28f, g.centerY())
        path.lineTo(g.left + u * 0.48f, g.centerY() + u * 0.2f)
        c.drawPath(path, line)
        text.textSize = 19f * dp
        text.textAlign = Paint.Align.LEFT
        c.drawText("Games", g.left + u * 0.62f, g.centerY() + 7f * dp, text)
        // title, if it fits
        text.textSize = 26f * dp
        val title = "Neon Scribbles"
        if (L.titleX + text.measureText(title) < L.top[0].left - 20f * dp) {
            text.color = pink
            text.setShadowLayer(10f * dp, 0f, 0f, pink)
            c.drawText(title, L.titleX, g.centerY() + 9f * dp, text)
            text.clearShadowLayer()
            text.color = Color.WHITE
        }
        text.textAlign = Paint.Align.CENTER

        for (i in 0 until 5) {
            val b = L.top[i]
            val col = topColors[i]
            button(c, b, col, false, s.pressed == Id.UNDO + i, round = true)
            when (i) {
                0 -> Icons.undo(c, b, col, line, path)
                1 -> Icons.newPage(c, b, col, line, fill, path)
                2 -> Icons.pages(c, b, col, line, fill, path)
                3 -> Icons.save(c, b, col, line, path, s.saving)
                4 -> Icons.sound(c, b, col, line, fill, path, s.soundOn)
            }
        }
    }

    private fun drawBar(c: Canvas, s: Scribbles, L: Layout) {
        for (i in 0 until Tool.COUNT) {
            val b = L.tools[i]
            val on = s.tool == i
            button(c, b, toolColors[i], on)
            when (i) {
                Tool.PEN -> Icons.pencil(c, b, s.color, fill, path)
                Tool.MAGIC -> Icons.wand(c, b, line, fill, s.magic)
                Tool.FILL -> Icons.bucket(c, b, s.color, line, fill, path)
                Tool.STAMP -> Stamps.draw(c, s.stamp, b.centerX(), b.centerY(), b.width() * 0.3f, s.color)
                Tool.RUBBER -> Icons.rubber(c, b, fill, path)
            }
            if (Tool.choices(i) > 0) {
                // little "more" triangle in the top-right corner
                fill.color = toolColors[i]
                path.rewind()
                val x = b.right - b.width() * 0.14f
                val y = b.top + b.height() * 0.16f
                val t = b.width() * 0.07f
                path.moveTo(x - t, y + t * 0.6f)
                path.lineTo(x + t, y + t * 0.6f)
                path.lineTo(x, y - t * 0.6f)
                path.close()
                c.drawPath(path, fill)
            }
        }
        val radii = floatArrayOf(0.09f, 0.17f, 0.27f)
        for (i in 0 until 3) {
            val b = L.sizes[i]
            button(c, b, Color.WHITE, s.size == i)
            val rad = b.height() * radii[i]
            fill.color = s.color
            c.drawCircle(b.centerX(), b.centerY(), rad, fill)
            ring.color = 0x88FFFFFF.toInt()
            ring.strokeWidth = 1.5f * dp
            c.drawCircle(b.centerX(), b.centerY(), rad, ring)
        }
        for (i in Ink.COLORS.indices) {
            val b = L.colors[i]
            val on = s.colorIndex == i
            val rad = b.width() / 2f * (if (on) 1.12f else 1f)
            if (on) {
                ring.color = Color.WHITE
                ring.strokeWidth = 4f * dp
                ring.setShadowLayer(10f * dp, 0f, 0f, Color.WHITE)
                c.drawCircle(b.centerX(), b.centerY(), rad + 3f * dp, ring)
                ring.clearShadowLayer()
            }
            fill.color = Ink.COLORS[i]
            c.drawCircle(b.centerX(), b.centerY(), rad, fill)
            ring.color = 0x66FFFFFF
            ring.strokeWidth = 1.5f * dp
            c.drawCircle(b.centerX(), b.centerY(), rad, ring)
        }
    }

    // ---- pop-out ----

    private fun drawPopout(c: Canvas, s: Scribbles, L: Layout) {
        val col = toolColors[s.popout]
        val pr = L.popout
        fill.color = 0xF0101633.toInt()
        c.drawRoundRect(pr, 18f * dp, 18f * dp, fill)
        ring.color = col
        ring.strokeWidth = 3f * dp
        ring.setShadowLayer(12f * dp, 0f, 0f, col)
        c.drawRoundRect(pr, 18f * dp, 18f * dp, ring)
        ring.clearShadowLayer()
        val selected = when (s.popout) {
            Tool.PEN -> s.pen
            Tool.MAGIC -> s.magic
            else -> s.stamp
        }
        for (i in 0 until L.choiceCount) {
            val b = L.choices[i]
            fill.color = Color.WHITE
            c.drawRoundRect(b, 12f * dp, 12f * dp, fill)
            if (i == selected || s.pressed == Id.CHOICE + i) {
                ring.color = col
                ring.strokeWidth = 4f * dp
                ring.setShadowLayer(10f * dp, 0f, 0f, col)
                c.drawRoundRect(b, 12f * dp, 12f * dp, ring)
                ring.clearShadowLayer()
            }
            c.save()
            c.clipRect(b)
            when (s.popout) {
                Tool.PEN -> Brushes.draw(c, sample(b, i, s.color, Float.NaN))
                Tool.MAGIC -> when (i) {
                    MagicType.RAINBOW -> Brushes.draw(c, sample(b, Brush.RAINBOW, s.color, Float.NaN))
                    MagicType.SPARKLE -> Brushes.draw(c, sample(b, Brush.SPARKLE, s.color, Float.NaN), s.time + 0.01f)
                    else -> {
                        dash.strokeWidth = 2f * dp
                        c.drawLine(b.centerX(), b.top + 6f * dp, b.centerX(), b.bottom - 6f * dp, dash)
                        Brushes.draw(c, sample(b, s.pen, s.color, b.centerX()))
                    }
                }
                Tool.STAMP -> Stamps.draw(c, i, b.centerX(), b.centerY(), b.width() * 0.33f, s.color)
            }
            c.restore()
        }
    }

    /** A squiggle for a brush preview tile; mirror samples only draw the left half. */
    private fun sample(b: RectF, brush: Int, color: Int, mirrorX: Float): StrokeOp {
        val base = b.height() * 0.11f
        val op = StrokeOp(brush, color, base * Brush.WIDTH[brush], mirrorX)
        val n = 24
        val x0 = b.left + b.width() * 0.18f
        val span = if (mirrorX.isNaN()) b.width() * 0.64f else b.width() * 0.26f
        for (i in 0..n) {
            val u = i / n.toFloat()
            val y = b.centerY() + sin(u * Math.PI * 2).toFloat() * b.height() * 0.2f
            op.add(x0 + span * u, y)
        }
        if (brush == Brush.SPARKLE) {
            for (j in 0 until 3) {
                val u = 0.2f + j * 0.3f
                op.addStar(x0 + span * u, b.centerY() - b.height() * 0.22f + j % 2 * b.height() * 0.4f, b.height() * 0.09f, j * 20f, j)
            }
        }
        return op
    }

    // ---- page picker ----

    private fun drawPicker(c: Canvas, s: Scribbles, L: Layout) {
        c.drawColor(0xC0050818.toInt())
        val pr = L.picker
        fill.color = 0xF5101633.toInt()
        c.drawRoundRect(pr, 22f * dp, 22f * dp, fill)
        ring.color = cyan
        ring.strokeWidth = 3f * dp
        ring.setShadowLayer(12f * dp, 0f, 0f, cyan)
        c.drawRoundRect(pr, 22f * dp, 22f * dp, ring)
        ring.clearShadowLayer()
        ensureThumbs(L.pages[0])
        for (i in L.pages.indices) {
            val b = L.pages[i]
            fill.color = Color.WHITE
            c.drawRoundRect(b, 10f * dp, 10f * dp, fill)
            if (i > 0) thumbs[i - 1]?.let { c.drawBitmap(it, null, b, bmpPaint) }
            else {
                text.textSize = 20f * dp
                text.color = 0xFF8899BB.toInt()
                c.drawText("Blank", b.centerX(), b.centerY() + 7f * dp, text)
                text.color = Color.WHITE
            }
            val current = s.paper.page == i - 1
            if (current || s.pressed == Id.PAGE + i) {
                ring.color = pink
                ring.strokeWidth = 4f * dp
                ring.setShadowLayer(10f * dp, 0f, 0f, pink)
                c.drawRoundRect(b, 10f * dp, 10f * dp, ring)
                ring.clearShadowLayer()
            }
        }
        val cb = L.pickerClose
        button(c, cb, pink, false, s.pressed == Id.PICKER_CLOSE, round = true)
        Icons.cross(c, cb, pink, line)
    }

    private fun ensureThumbs(b: RectF) {
        val tw = b.width().toInt()
        val th = b.height().toInt()
        if (tw <= 0 || th <= 0 || (tw == thumbW && thumbs[0] != null)) return
        thumbW = tw
        for (i in 0 until Pages.COUNT) {
            val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
            Pages.draw(Canvas(bmp), i, tw.toFloat(), th.toFloat(), lineScale = 1.6f)
            thumbs[i] = bmp
        }
    }

    // ---- confirm ----

    private fun drawConfirm(c: Canvas, L: Layout) {
        c.drawColor(0xB0050818.toInt())
        val b = L.confirm
        fill.color = 0xF5101633.toInt()
        c.drawRoundRect(b, 22f * dp, 22f * dp, fill)
        ring.color = yellow
        ring.strokeWidth = 3f * dp
        ring.setShadowLayer(12f * dp, 0f, 0f, yellow)
        c.drawRoundRect(b, 22f * dp, 22f * dp, ring)
        ring.clearShadowLayer()
        text.textSize = 34f * dp
        text.setShadowLayer(8f * dp, 0f, 0f, yellow)
        c.drawText("Start again?", b.centerX(), b.top + 58f * dp, text)
        text.clearShadowLayer()
        button(c, L.no, 0xFFFF4D4D.toInt(), true, round = true)
        Icons.cross(c, L.no, 0xFFFF4D4D.toInt(), line)
        button(c, L.yes, green, true, round = true)
        Icons.tick(c, L.yes, green, line, path)
    }

    // ---- saved ----

    private fun drawSaved(c: Canvas, s: Scribbles, L: Layout) {
        val left = s.saveAnim
        val age = Scribbles.SAVE_ANIM - left
        val a = min(1f, left / 0.4f)
        val col = if (s.saveOk) green else orange
        val cr = L.canvas
        ring.color = col
        ring.alpha = (255 * a).toInt()
        ring.strokeWidth = (6f + 4f * sin(age * 12f)) * dp
        ring.setShadowLayer(18f * dp, 0f, 0f, col)
        c.drawRoundRect(cr, 14f * dp, 14f * dp, ring)
        ring.clearShadowLayer()
        ring.alpha = 255
        if (s.saveOk) {
            for (i in 0 until 12) {
                val ang = i * Math.PI / 6 + age
                val dist = (60f + age * 260f) * dp
                val x = cr.centerX() + (cos(ang) * dist).toFloat()
                val y = cr.centerY() + (sin(ang) * dist * 0.6f).toFloat()
                Stamps.draw(c, Stamps.STAR, x, y, 14f * dp * a, Ink.SPARKS[i % Ink.SPARKS.size])
            }
        }
        val pop = min(1f, age / 0.25f)
        text.textSize = 64f * dp * (0.6f + 0.4f * pop)
        text.alpha = (255 * a).toInt()
        text.color = col
        text.alpha = (255 * a).toInt()
        text.setShadowLayer(16f * dp, 0f, 0f, col)
        c.drawText(if (s.saveOk) "Saved!" else "Oops! Not saved", cr.centerX(), cr.centerY() + 22f * dp, text)
        text.clearShadowLayer()
        text.color = Color.WHITE
    }
}
