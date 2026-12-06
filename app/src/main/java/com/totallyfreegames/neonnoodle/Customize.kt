package com.totallyfreegames.neonnoodle

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * "Customise your snake" screen: live preview on the left, tabbed pickers on the right
 * (ready-made skins, colours, pattern, face = hat + eyes, trail). Changes save immediately.
 */
class CustomizeScreen(
    private val skin: SkinConfig,
    private val prefs: SharedPreferences,
    private val audio: Audio
) {
    private class Tile(val kind: Int, val value: Int) {
        val r = RectF()
    }

    private class Label(val text: String, val x: Float, val y: Float)

    private val tabNames = arrayOf("Skins", "Colours", "Pattern", "Face", "Trail")
    private var tab = 0
    private val tabRects = Array(tabNames.size) { RectF() }
    private val tiles = ArrayList<Tile>()
    private val labels = ArrayList<Label>()
    val done = Btn(0).apply { label = "Done" }
    private val preview = RectF()
    private var panelL = 0f
    private var panelR = 0f
    private var contentTop = 0f
    private var contentBottom = 0f
    private var dp = 1f

    // Live preview snake (in its own little world centred on 0,0)
    private var snake = newPreviewSnake()
    private val trail = TrailPool(240)
    private val emitter = TrailEmitter()
    private var t = 0f

    private val dim = Paint().apply { color = Color.argb(232, 4, 6, 16) }
    private val panelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(5, 8, 20) }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tileFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 16, 34) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 255, 255, 255); typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 120, 200, 255); strokeCap = Paint.Cap.ROUND
    }
    private val beadFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beadRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val cyan = 0xFF3DD8FF.toInt()

    private fun newPreviewSnake(): Snake =
        Snake(true, "", 0, 1, 45f, -200f, 0f, 0f).also { it.grace = 0f }

    fun open() {
        snake = newPreviewSnake()
        trail.clear()
        t = 0f
    }

    fun update(dt: Float) {
        t += dt
        val tt = t + 0.5f
        val px = 210f * sin(tt * 0.85f)
        val py = 105f * sin(tt * 1.7f)
        snake.targetAngle = atan2(py - snake.y, px - snake.x)
        snake.update(dt)
        emitter.update(trail, snake, skin, t, dt)
    }

    // ------------------------------------------------------------ layout

    fun layout(w: Float, h: Float, dp: Float, insetL: Float, insetR: Float) {
        this.dp = dp
        val m = 16f * dp
        val left = insetL + m
        val previewR = left + max(240f * dp, (w - insetL - insetR) * 0.38f)
        preview.set(left, 60f * dp, previewR, h - 78f * dp)
        done.r.set(left, h - 66f * dp, previewR, h - 18f * dp)
        panelL = previewR + m * 1.5f
        panelR = w - insetR - m
        val gap = 8f * dp
        val tw = (panelR - panelL - gap * (tabNames.size - 1)) / tabNames.size
        for (i in tabNames.indices) {
            val x = panelL + i * (tw + gap)
            tabRects[i].set(x, 14f * dp, x + tw, 54f * dp)
        }
        contentTop = 68f * dp
        contentBottom = h - 16f * dp
        buildTiles()
    }

    private fun grid(kind: Int, count: Int, cols: Int, top: Float, availH: Float, maxH: Float): Float {
        val gap = 10f * dp
        val rows = ceil(count / cols.toFloat()).toInt()
        val tw = (panelR - panelL - gap * (cols - 1)) / cols
        val th = min(maxH, (availH - gap * (rows - 1)) / rows)
        for (i in 0 until count) {
            val x = panelL + (i % cols) * (tw + gap)
            val y = top + (i / cols) * (th + gap)
            tiles.add(Tile(kind, i).also { it.r.set(x, y, x + tw, y + th) })
        }
        return top + rows * th + (rows - 1) * gap
    }

    private fun swatches(kind: Int, top: Float): Float {
        val cols = 7
        val gap = 10f * dp
        val s = min(44f * dp, (panelR - panelL - gap * (cols - 1)) / cols)
        val rowW = cols * s + (cols - 1) * gap
        val x0 = panelL + (panelR - panelL - rowW) / 2f
        for (i in SkinColors.COLORS.indices) {
            val x = x0 + (i % cols) * (s + gap)
            val y = top + (i / cols) * (s + gap)
            tiles.add(Tile(kind, i).also { it.r.set(x, y, x + s, y + s) })
        }
        return top + 2 * s + gap
    }

    private fun buildTiles() {
        tiles.clear()
        labels.clear()
        val avail = contentBottom - contentTop
        val lh = 22f * dp
        when (tab) {
            0 -> grid(K_PRESET, Presets.ALL.size, 4, contentTop, avail, 110f * dp)
            1 -> {
                labels.add(Label("Main colour", panelL, contentTop + 14f * dp))
                val y = swatches(K_MAIN, contentTop + lh)
                labels.add(Label("Second colour", panelL, y + 30f * dp))
                swatches(K_SECOND, y + 16f * dp + lh)
            }
            2 -> grid(K_PATTERN, SkinOpt.PATTERNS.size, 4, contentTop, avail, 120f * dp)
            3 -> {
                labels.add(Label("Hat", panelL, contentTop + 14f * dp))
                val y = grid(K_HAT, SkinOpt.HATS.size, 5, contentTop + lh, avail * 0.62f - lh, 84f * dp)
                labels.add(Label("Eyes", panelL, y + 30f * dp))
                grid(K_EYES, SkinOpt.EYES.size, 4, y + 16f * dp + lh, contentBottom - (y + 16f * dp + lh), 84f * dp)
            }
            else -> grid(K_TRAIL, SkinOpt.TRAILS.size, 3, contentTop, avail, 110f * dp)
        }
    }

    // ------------------------------------------------------------ input

    /** Returns true when the player tapped Done. */
    fun tap(x: Float, y: Float): Boolean {
        if (done.r.contains(x, y)) {
            audio.play(Sfx.CLICK)
            return true
        }
        for (i in tabRects.indices) {
            if (tabRects[i].contains(x, y)) {
                if (tab != i) {
                    tab = i
                    buildTiles()
                    audio.play(Sfx.CLICK)
                }
                return false
            }
        }
        for (tl in tiles) {
            if (!tl.r.contains(x, y)) continue
            when (tl.kind) {
                K_PRESET -> skin.apply(Presets.ALL[tl.value])
                K_MAIN -> skin.main = tl.value
                K_SECOND -> skin.second = tl.value
                K_PATTERN -> skin.pattern = tl.value
                K_HAT -> skin.hat = tl.value
                K_EYES -> skin.eyes = tl.value
                K_TRAIL -> skin.trail = tl.value
            }
            skin.save(prefs)
            audio.play(Sfx.POWER, 0.5f)
            return false
        }
        return false
    }

    private fun selected(tl: Tile): Boolean = when (tl.kind) {
        K_PRESET -> skin.matches(Presets.ALL[tl.value])
        K_MAIN -> skin.main == tl.value
        K_SECOND -> skin.second == tl.value
        K_PATTERN -> skin.pattern == tl.value
        K_HAT -> skin.hat == tl.value
        K_EYES -> skin.eyes == tl.value
        else -> skin.trail == tl.value
    }

    // ------------------------------------------------------------ drawing

    fun draw(c: Canvas, r: Renderer, g: Game) {
        c.drawRect(0f, 0f, g.screenW, g.screenH, dim)
        r.drawGlowTitle(c, "CUSTOMISE", preview.centerX(), 44f * dp, 0xFF3DFF9E.toInt(), 28f * dp)

        // preview
        val rad = 16f * dp
        c.drawRoundRect(preview, rad, rad, panelFill)
        c.save()
        c.clipRect(preview)
        val sc = min(preview.width() / 540f, preview.height() / 320f)
        c.translate(preview.centerX(), preview.centerY())
        c.scale(sc, sc)
        dotPaint.strokeWidth = 3f
        var yy = -400f
        while (yy <= 400f) {
            var xx = -700f
            while (xx <= 700f) {
                c.drawPoint(xx, yy, dotPaint); xx += 50f
            }
            yy += 50f
        }
        r.face.drawTrail(c, trail)
        r.drawSnake(c, snake, t, skin, -1e5f, -1e5f, 1e5f, 1e5f)
        c.restore()
        edge.strokeWidth = 2f * dp
        edge.color = cyan
        edge.alpha = 120
        c.drawRoundRect(preview, rad, rad, edge)
        r.drawButton(c, done)

        // tabs
        text.textSize = 15f * dp
        for (i in tabNames.indices) {
            val tr = tabRects[i]
            val sel = i == tab
            tileFill.color = if (sel) Color.argb(90, 61, 216, 255) else Color.rgb(10, 16, 34)
            c.drawRoundRect(tr, tr.height() / 2f, tr.height() / 2f, tileFill)
            edge.color = cyan
            edge.alpha = if (sel) 255 else 70
            c.drawRoundRect(tr, tr.height() / 2f, tr.height() / 2f, edge)
            c.drawText(tabNames[i], tr.centerX(), tr.centerY() + text.textSize * 0.35f, text)
        }
        tileFill.color = Color.rgb(10, 16, 34)

        labelPaint.textSize = 14f * dp
        for (l in labels) c.drawText(l.text, l.x, l.y, labelPaint)

        for (tl in tiles) drawTile(c, r, tl)
    }

    private fun drawTile(c: Canvas, r: Renderer, tl: Tile) {
        val rr = tl.r
        val sel = selected(tl)
        if (tl.kind == K_MAIN || tl.kind == K_SECOND) {
            val col = SkinColors.COLORS[tl.value]
            val rad = rr.width() / 2f
            beadFill.color = Sprites.darken(col, 0.12f)
            c.drawCircle(rr.centerX(), rr.centerY(), rad * 0.8f, beadFill)
            beadRim.color = col
            beadRim.strokeWidth = rad * 0.22f
            beadRim.setShadowLayer(rad * 0.4f, 0f, 0f, col)
            c.drawCircle(rr.centerX(), rr.centerY(), rad * 0.72f, beadRim)
            beadRim.clearShadowLayer()
            if (sel) {
                edge.color = Color.WHITE; edge.alpha = 255; edge.strokeWidth = 2.5f * dp
                c.drawCircle(rr.centerX(), rr.centerY(), rad, edge)
            }
            return
        }

        val rad = 12f * dp
        c.drawRoundRect(rr, rad, rad, tileFill)
        edge.strokeWidth = if (sel) 3f * dp else 1.5f * dp
        edge.color = if (sel) cyan else Color.WHITE
        edge.alpha = if (sel) 255 else 45
        if (sel) edge.setShadowLayer(8f * dp, 0f, 0f, cyan)
        c.drawRoundRect(rr, rad, rad, edge)
        edge.clearShadowLayer()

        val name: String
        val artTop = rr.top + 6f * dp
        val artBottom = rr.bottom - 22f * dp
        val artCy = (artTop + artBottom) / 2f
        val artH = artBottom - artTop
        when (tl.kind) {
            K_PRESET -> {
                val p = Presets.ALL[tl.value]
                name = p.name
                miniSnake(c, r, rr.centerX(), artCy, min(rr.width() * 0.8f, artH * 2.6f),
                    SkinColors.COLORS[p.main], SkinColors.COLORS[p.second], p.pattern, p.hat, p.eyes)
            }
            K_PATTERN -> {
                name = SkinOpt.PATTERNS[tl.value]
                miniSnake(c, r, rr.centerX(), artCy, min(rr.width() * 0.85f, artH * 2.8f),
                    skin.mainColor, skin.secondColor, tl.value, SkinOpt.H_NONE, skin.eyes)
            }
            K_HAT, K_EYES -> {
                val hat = if (tl.kind == K_HAT) tl.value else SkinOpt.H_NONE
                val eyes = if (tl.kind == K_EYES) tl.value else SkinOpt.E_NORMAL
                name = if (tl.kind == K_HAT) SkinOpt.HATS[tl.value] else SkinOpt.EYES[tl.value]
                val hr = min(artH * 0.36f, rr.width() * 0.2f)
                val hx = rr.centerX() - (if (hat == SkinOpt.H_UNICORN) hr * 0.5f else 0f) +
                    (if (hat == SkinOpt.H_PARTY || hat == SkinOpt.H_BOW) hr * 0.4f else 0f)
                bead(c, hx, artCy, hr, skin.mainColor)
                r.face.drawFace(c, hx, artCy, 0f, 0f, hr, eyes, hat, skin.mainColor, t)
            }
            else -> {
                name = SkinOpt.TRAILS[tl.value]
                if (tl.value != SkinOpt.T_NONE) {
                    val s = min(artH * 0.45f, rr.width() * 0.2f)
                    for (j in 0 until 3) {
                        val col = if (j == 1) skin.secondColor else skin.mainColor
                        val bob = sin(t * 3f + j) * s * 0.1f
                        r.face.drawShape(c, rr.centerX() + (j - 1) * s * 1.2f, artCy + bob, s, j * 20f - 20f, tl.value, col, 255)
                    }
                }
            }
        }
        text.textSize = 12.5f * dp
        c.drawText(name, rr.centerX(), rr.bottom - 8f * dp, text)
    }

    private fun bead(c: Canvas, x: Float, y: Float, rad: Float, col: Int) {
        beadFill.color = Sprites.darken(col, 0.12f)
        c.drawCircle(x, y, rad, beadFill)
        beadRim.color = col
        beadRim.strokeWidth = rad * 0.18f
        beadRim.setShadowLayer(rad * 0.35f, 0f, 0f, col)
        c.drawCircle(x, y, rad * 0.92f, beadRim)
        beadRim.clearShadowLayer()
    }

    /** A short wiggly snake facing right, centred at (cx, cy), [width] long. */
    private fun miniSnake(
        c: Canvas, r: Renderer, cx: Float, cy: Float, width: Float,
        main: Int, second: Int, pattern: Int, hat: Int, eyes: Int
    ) {
        val n = 5
        val rad = width / (n * 1.25f + 1.8f)
        val step = rad * 1.25f
        val headX = cx + width / 2f - rad * 1.3f - (if (hat == SkinOpt.H_UNICORN) rad * 0.6f else 0f)
        for (k in n - 1 downTo 0) {
            val x = headX - k * step
            val y = cy + sin(k * 0.9f - t * 4f) * rad * 0.45f
            val col = SkinPattern.slotColor(main, second, SkinPattern.slot(pattern, k, t))
            bead(c, x, y, if (k == 0) rad * 1.15f else rad, col)
            if (k == 0) r.face.drawFace(c, x, y, 0f, 0f, rad * 1.15f, eyes, hat, main, t)
        }
    }

    companion object {
        private const val K_PRESET = 0
        private const val K_MAIN = 1
        private const val K_SECOND = 2
        private const val K_PATTERN = 3
        private const val K_HAT = 4
        private const val K_EYES = 5
        private const val K_TRAIL = 6
    }
}
