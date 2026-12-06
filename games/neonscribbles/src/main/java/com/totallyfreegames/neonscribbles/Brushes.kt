package com.totallyfreegames.neonscribbles

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Draws [Op]s: pen and magic strokes, stamps and fills. Used for the page, live strokes and previews. */
object Brushes {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val spanPaint = Paint().apply { style = Paint.Style.FILL }
    private val starFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val starInk = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val hsv = FloatArray(3)

    /** A 5-point star of radius 1 centred on 0,0. */
    val unitStar: Path = Path().apply {
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 1f else 0.45f
            val a = (-90 + i * 36) * Math.PI / 180
            val x = (cos(a) * r).toFloat()
            val y = (sin(a) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** Crayon grain: an alpha-only noise tile; the paint colour shows through it. */
    private val grain: BitmapShader by lazy {
        val n = 64
        val rnd = java.util.Random(7)
        val bytes = ByteArray(n * n)
        for (i in bytes.indices) {
            val a = if (rnd.nextFloat() < 0.18f) rnd.nextInt(60) else 150 + rnd.nextInt(106)
            bytes[i] = a.toByte()
        }
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8)
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(2f, 2f) })
        }
    }

    /** Draws [op]. [t] > 0 animates sparkle stars (live strokes and previews). */
    fun draw(c: Canvas, op: Op, t: Float = 0f) {
        when (op) {
            is StrokeOp -> {
                stroke(c, op, t)
                if (!op.mirrorX.isNaN()) {
                    c.save()
                    c.scale(-1f, 1f, op.mirrorX, 0f)
                    stroke(c, op, t)
                    c.restore()
                }
            }
            is StampOp -> Stamps.draw(c, op.kind, op.x, op.y, op.size, op.color)
            is FillOp -> {
                spanPaint.color = op.color
                val s = op.spans
                var i = 0
                while (i < s.size) {
                    val y = s[i].toFloat()
                    c.drawRect(s[i + 1].toFloat(), y, (s[i + 2] + 1).toFloat(), y + 1f, spanPaint)
                    i += 3
                }
            }
        }
    }

    private fun stroke(c: Canvas, op: StrokeOp, t: Float) {
        if (op.n < 2) return
        line.shader = null
        val w = op.width
        if (op.brush == Brush.RAINBOW) {
            rainbow(c, op)
            return
        }
        buildPath(op)
        when (op.brush) {
            Brush.CRAYON -> {
                line.color = op.color
                line.strokeWidth = w
                line.shader = grain
                c.drawPath(path, line)
                line.shader = null
            }
            Brush.NEON -> {
                line.color = op.color
                line.alpha = 45
                line.strokeWidth = w * 2.6f
                c.drawPath(path, line)
                line.alpha = 90
                line.strokeWidth = w * 1.7f
                c.drawPath(path, line)
                line.color = op.color
                line.strokeWidth = w
                c.drawPath(path, line)
                line.color = Ink.lighter(op.color, 0.6f)
                line.strokeWidth = w * 0.38f
                c.drawPath(path, line)
            }
            Brush.RUBBER -> {
                line.color = Color.WHITE
                line.strokeWidth = w
                c.drawPath(path, line)
            }
            Brush.SPARKLE -> {
                line.color = op.color
                line.strokeWidth = w
                c.drawPath(path, line)
                stars(c, op, t)
            }
            else -> {
                line.color = op.color
                line.strokeWidth = w
                c.drawPath(path, line)
            }
        }
    }

    private fun buildPath(op: StrokeOp) {
        path.rewind()
        val p = op.pts
        val n = op.n
        path.moveTo(p[0], p[1])
        if (n == 2) {
            path.lineTo(p[0] + 0.01f, p[1])
            return
        }
        if (n == 4) {
            path.lineTo(p[2], p[3])
            return
        }
        var i = 2
        while (i < n - 2) {
            path.quadTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2f, (p[i + 1] + p[i + 3]) / 2f)
            i += 2
        }
        path.lineTo(p[n - 2], p[n - 1])
    }

    private fun rainbow(c: Canvas, op: StrokeOp) {
        line.strokeWidth = op.width
        hsv[1] = 0.9f
        hsv[2] = 1f
        val p = op.pts
        if (op.n == 2) {
            hsv[0] = 0f
            line.color = Color.HSVToColor(hsv)
            c.drawPoint(p[0], p[1], line)
            return
        }
        var dist = 0f
        var i = 2
        while (i < op.n) {
            val x0 = p[i - 2]
            val y0 = p[i - 1]
            val x1 = p[i]
            val y1 = p[i + 1]
            dist += hypot(x1 - x0, y1 - y0)
            hsv[0] = (dist / (op.width * 4f) * 30f) % 360f
            line.color = Color.HSVToColor(hsv)
            c.drawLine(x0, y0, x1, y1, line)
            i += 2
        }
    }

    private fun stars(c: Canvas, op: StrokeOp, t: Float) {
        val s = op.stars
        var j = 0
        while (j < op.sn) {
            var size = s[j + 2]
            if (t > 0f) size *= 1f + 0.25f * sin(t * 9f + j)
            val col = Ink.SPARKS[s[j + 4].toInt() % Ink.SPARKS.size]
            starFill.color = col
            starInk.color = Ink.darker(col, 0.7f)
            starInk.strokeWidth = 0.12f
            c.save()
            c.translate(s[j], s[j + 1])
            c.rotate(s[j + 3])
            c.scale(size, size)
            c.drawPath(unitStar, starFill)
            c.drawPath(unitStar, starInk)
            c.restore()
            j += 5
        }
    }
}
