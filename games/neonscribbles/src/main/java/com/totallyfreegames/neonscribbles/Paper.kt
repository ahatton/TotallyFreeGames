package com.totallyfreegames.neonscribbles

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import kotlin.math.abs

/**
 * The picture: an opaque white drawing layer the kid paints on, plus an optional colouring-page
 * outline layer that is always drawn on top (so it never gets painted over or rubbed out).
 *
 * Undo keeps the last [MAX_UNDO] ops; older ones are baked into [checkpoint].
 */
class Paper {
    var w = 0
        private set
    var h = 0
        private set
    lateinit var drawing: Bitmap
        private set
    private lateinit var drawCanvas: Canvas
    private lateinit var checkpoint: Bitmap
    private lateinit var checkCanvas: Canvas
    /** Colouring-page outlines (transparent elsewhere), or null for a blank page. */
    var outline: Bitmap? = null
        private set
    private var walls: BooleanArray? = null
    /** -1 = blank page, else an index into [Pages]. */
    var page = -1
        private set
    private val ops = ArrayList<Op>()
    private var checkpointDirty = false
    private var pixels = IntArray(0)

    val ready get() = w > 0
    /** Whether the kid has drawn anything on this page. */
    val hasContent get() = ops.isNotEmpty() || checkpointDirty

    fun setSize(nw: Int, nh: Int) {
        if (nw <= 0 || nh <= 0 || (nw == w && nh == h)) return
        val old = if (ready) drawing else null
        val keep = hasContent
        drawing = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888)
        drawCanvas = Canvas(drawing)
        checkpoint = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888)
        checkCanvas = Canvas(checkpoint)
        drawing.eraseColor(Color.WHITE)
        if (old != null && keep) {
            drawCanvas.drawBitmap(old, Rect(0, 0, old.width, old.height), Rect(0, 0, nw, nh), null)
        }
        checkCanvas.drawBitmap(drawing, 0f, 0f, null)
        checkpointDirty = keep
        ops.clear()
        w = nw
        h = nh
        buildOutline()
    }

    /** Switches to page [p] (-1 = blank) and clears the drawing. */
    fun setPage(p: Int) {
        page = p
        buildOutline()
        clear()
    }

    fun clear() {
        if (!ready) return
        drawing.eraseColor(Color.WHITE)
        checkpoint.eraseColor(Color.WHITE)
        ops.clear()
        checkpointDirty = false
    }

    fun commit(op: Op) {
        Brushes.draw(drawCanvas, op)
        ops.add(op)
        if (ops.size > MAX_UNDO) {
            Brushes.draw(checkCanvas, ops.removeAt(0))
            checkpointDirty = true
        }
    }

    /** Undoes the last op. Returns false if there is nothing to undo. */
    fun undo(): Boolean {
        if (ops.isEmpty()) return false
        ops.removeAt(ops.size - 1)
        drawCanvas.drawBitmap(checkpoint, 0f, 0f, null)
        for (op in ops) Brushes.draw(drawCanvas, op)
        return true
    }

    /** Works out a bucket fill at [x],[y]; null if there is nothing to fill. */
    fun fill(x: Int, y: Int, color: Int): FillOp? {
        if (x !in 0 until w || y !in 0 until h) return null
        if (pixels.size != w * h) pixels = IntArray(w * h)
        drawing.getPixels(pixels, 0, w, 0, 0, w, h)
        val spans = Flood.spans(pixels, walls, w, h, x, y, color) ?: return null
        return FillOp(color, spans)
    }

    /** The finished picture (drawing + outlines) for saving. */
    fun composite(): Bitmap {
        val out = drawing.copy(Bitmap.Config.ARGB_8888, true)
        outline?.let { Canvas(out).drawBitmap(it, 0f, 0f, null) }
        return out
    }

    private fun buildOutline() {
        if (!ready) return
        if (page < 0) {
            outline = null
            walls = null
            return
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Pages.draw(Canvas(bmp), page, w.toFloat(), h.toFloat())
        outline = bmp
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        walls = BooleanArray(w * h) { (px[it] ushr 24) > 40 }
    }

    companion object {
        const val MAX_UNDO = 30
    }
}

/** Scanline flood fill that returns the filled area as spans. */
object Flood {
    /** How different (sum of RGB differences) a pixel can be and still count as the same area. */
    private const val TOLERANCE = 100

    private var mask = BooleanArray(0)
    private var tmp = BooleanArray(0)
    private var stack = IntArray(4096)
    private var sp = 0

    fun spans(px: IntArray, walls: BooleanArray?, w: Int, h: Int, sx: Int, sy: Int, color: Int): IntArray? {
        val n = w * h
        val start = sy * w + sx
        if (walls != null && walls[start]) return null
        val seed = px[start]
        if (near(seed, color, 12)) return null
        if (mask.size < n) {
            mask = BooleanArray(n)
            tmp = BooleanArray(n)
        } else {
            java.util.Arrays.fill(mask, 0, n, false)
        }
        val m = mask
        sp = 0
        push(sx, sy)
        while (sp > 0) {
            val y = stack[--sp]
            val x = stack[--sp]
            val row = y * w
            if (!ok(px, walls, m, row + x, seed)) continue
            var l = x
            while (l > 0 && ok(px, walls, m, row + l - 1, seed)) l--
            var r = x
            while (r < w - 1 && ok(px, walls, m, row + r + 1, seed)) r++
            for (i in l..r) m[row + i] = true
            for (ny in intArrayOf(y - 1, y + 1)) {
                if (ny < 0 || ny >= h) continue
                val nrow = ny * w
                var i = l
                while (i <= r) {
                    if (ok(px, walls, m, nrow + i, seed)) {
                        push(i, ny)
                        while (i <= r && ok(px, walls, m, nrow + i, seed)) i++
                    } else {
                        i++
                    }
                }
            }
        }
        // Grow by 2 px so the fill tucks under anti-aliased edges instead of leaving a pale halo.
        dilate(w, h)
        dilate(w, h)
        return collect(w, h)
    }

    private fun ok(px: IntArray, walls: BooleanArray?, m: BooleanArray, i: Int, seed: Int): Boolean =
        !m[i] && (walls == null || !walls[i]) && near(px[i], seed, TOLERANCE)

    private fun near(a: Int, b: Int, tol: Int): Boolean =
        abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
            abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) +
            abs((a and 0xFF) - (b and 0xFF)) <= tol

    private fun push(x: Int, y: Int) {
        if (sp + 2 > stack.size) stack = stack.copyOf(stack.size * 2)
        stack[sp++] = x
        stack[sp++] = y
    }

    private fun dilate(w: Int, h: Int) {
        val m = mask
        val t = tmp
        System.arraycopy(m, 0, t, 0, w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val i = row + x
                if (m[i]) continue
                if ((x > 0 && m[i - 1]) || (x < w - 1 && m[i + 1]) || (y > 0 && m[i - w]) || (y < h - 1 && m[i + w])) {
                    t[i] = true
                }
            }
        }
        mask = t
        tmp = m
    }

    private fun collect(w: Int, h: Int): IntArray {
        var out = IntArray(3 * 512)
        var n = 0
        val m = mask
        for (y in 0 until h) {
            val row = y * w
            var x = 0
            while (x < w) {
                if (m[row + x]) {
                    val x0 = x
                    while (x < w && m[row + x]) x++
                    if (n + 3 > out.size) out = out.copyOf(out.size * 2)
                    out[n++] = y
                    out[n++] = x0
                    out[n++] = x - 1
                } else {
                    x++
                }
            }
        }
        return out.copyOf(n)
    }
}
