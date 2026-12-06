package com.totallyfreegames.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Neon game picker: a title and a grid of animated game cards. Lives inside a ScrollView. */
@SuppressLint("ViewConstructor")
class LauncherView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val start = System.nanoTime()
    var insetTop = 0f
    var insetSide = 0f

    private val cardW = 280f * d
    private val cardH = 230f * d
    private val gap = 22f * d
    private val headerH = 150f * d
    private val cards = ArrayList<RectF>()
    private val comingSoon = RectF()

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 120, 200, 255); strokeCap = Paint.Cap.ROUND; strokeWidth = 3f * d
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; textSize = 40f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); letterSpacing = 0.08f
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; textSize = 16f * d; color = Color.argb(190, 255, 255, 255)
    }
    private val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(9, 15, 32) }
    private val previewFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(5, 8, 20) }
    private val cardEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f * d }
    private val cardTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 20f * d; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val cardTag = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 255, 255, 255); textSize = 13f * d }
    private val soonEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f * d; color = Color.argb(90, 255, 255, 255)
        pathEffect = DashPathEffect(floatArrayOf(10f * d, 8f * d), 0f)
    }
    private val soonText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; textSize = 15f * d; color = Color.argb(120, 255, 255, 255)
    }
    private val tmp = RectF()

    private var downX = 0f
    private var downY = 0f
    private var pressed = -1

    private fun columns(w: Int): Int = max(1, ((w - 2 * insetSide - 2 * gap + gap) / (cardW + gap)).toInt())

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val minH = MeasureSpec.getSize(heightMeasureSpec)
        val cols = columns(w)
        val total = GameCatalog.games.size + 1
        val rows = (total + cols - 1) / cols
        val h = insetTop + headerH + rows * (cardH + gap) + gap
        setMeasuredDimension(w, max(h.toInt(), minH))
    }

    private fun layoutCards() {
        val cols = columns(width)
        val total = GameCatalog.games.size + 1
        val usedCols = min(cols, total)
        val rowW = usedCols * cardW + (usedCols - 1) * gap
        val x0 = (width - rowW) / 2f
        cards.clear()
        for (i in 0 until total) {
            val cx = x0 + (i % cols) * (cardW + gap)
            val cy = insetTop + headerH + (i / cols) * (cardH + gap)
            val r = RectF(cx, cy, cx + cardW, cy + cardH)
            if (i < GameCatalog.games.size) cards.add(r) else comingSoon.set(r)
        }
    }

    override fun onDraw(c: Canvas) {
        val t = (System.nanoTime() - start) / 1e9f
        c.drawColor(Color.rgb(7, 11, 26))
        val sp = 50f * d
        var y = 0f
        while (y < height) {
            var x = 0f
            while (x < width) {
                c.drawPoint(x, y, dotPaint); x += sp
            }
            y += sp
        }

        val green = 0xFF3DFF9E.toInt()
        titlePaint.color = green
        titlePaint.setShadowLayer(16f * d, 0f, 0f, green)
        titlePaint.textSize = 40f * d
        val tw = titlePaint.measureText("TOTALLY FREE GAMES")
        if (tw > width * 0.88f) titlePaint.textSize *= width * 0.88f / tw
        val ty = insetTop + 70f * d
        c.drawText("TOTALLY FREE GAMES", width / 2f, ty, titlePaint)
        titlePaint.color = Color.WHITE
        titlePaint.setShadowLayer(3f * d, 0f, 0f, green)
        c.drawText("TOTALLY FREE GAMES", width / 2f, ty, titlePaint)
        c.drawText("Pick a game", width / 2f, ty + 36f * d, subPaint)

        layoutCards()
        val rad = 18f * d
        for ((i, r) in cards.withIndex()) {
            val g = GameCatalog.games[i]
            val scale = if (pressed == i) 0.97f else 1f
            c.save()
            c.scale(scale, scale, r.centerX(), r.centerY())
            c.drawRoundRect(r, rad, rad, cardFill)
            tmp.set(r.left + 12f * d, r.top + 12f * d, r.right - 12f * d, r.bottom - 72f * d)
            c.drawRoundRect(tmp, 12f * d, 12f * d, previewFill)
            c.save()
            c.clipRect(tmp)
            g.drawPreview(c, tmp, t)
            c.restore()
            cardEdge.color = g.accent
            cardEdge.setShadowLayer(10f * d, 0f, 0f, g.accent)
            c.drawRoundRect(r, rad, rad, cardEdge)
            c.drawText(g.title, r.left + 18f * d, r.bottom - 40f * d, cardTitle)
            c.drawText(g.tagline, r.left + 18f * d, r.bottom - 18f * d, cardTag)
            c.restore()
        }
        c.drawRoundRect(comingSoon, rad, rad, soonEdge)
        c.drawText("More games coming soon", comingSoon.centerX(), comingSoon.centerY(), soonText)

        postInvalidateOnAnimation()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y
                pressed = cards.indexOfFirst { it.contains(e.x, e.y) }
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(e.x - downX) > 16f * d || abs(e.y - downY) > 16f * d) pressed = -1
            }
            MotionEvent.ACTION_UP -> {
                val i = pressed
                pressed = -1
                if (i >= 0 && cards[i].contains(e.x, e.y)) {
                    context.startActivity(Intent(context, GameCatalog.games[i].activity))
                }
            }
            MotionEvent.ACTION_CANCEL -> pressed = -1
        }
        return true
    }
}
