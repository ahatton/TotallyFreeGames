package com.totallyfreegames.neonscribbles

import android.graphics.Color

/** The 12 paint colours on the bar, plus colour helpers. */
object Ink {
    val COLORS = intArrayOf(
        0xFFFF2D2D.toInt(), // red
        0xFFFF8C1A.toInt(), // orange
        0xFFFFDD1A.toInt(), // yellow
        0xFF2ECC40.toInt(), // green
        0xFF19D3FF.toInt(), // cyan
        0xFF2F6BFF.toInt(), // blue
        0xFF9B3DFF.toInt(), // purple
        0xFFFF5CC8.toInt(), // pink
        0xFF8B5A2B.toInt(), // brown
        0xFF1A1A1A.toInt(), // black
        0xFF9A9A9A.toInt(), // grey
        0xFFFFFFFF.toInt(), // white
    )
    const val DEFAULT = 5

    /** Bright colours for sparkle-brush stars. */
    val SPARKS = intArrayOf(
        0xFFFFD84D.toInt(), 0xFFFF5CC8.toInt(), 0xFF19D3FF.toInt(), 0xFF9B3DFF.toInt(), 0xFF3DFF7A.toInt()
    )

    fun darker(c: Int, f: Float = 0.6f): Int =
        Color.argb(Color.alpha(c), (Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

    /** Mixes [c] toward white by [f] (0..1). */
    fun lighter(c: Int, f: Float = 0.5f): Int = Color.argb(
        Color.alpha(c),
        (Color.red(c) + (255 - Color.red(c)) * f).toInt(),
        (Color.green(c) + (255 - Color.green(c)) * f).toInt(),
        (Color.blue(c) + (255 - Color.blue(c)) * f).toInt()
    )
}

object Tool {
    const val PEN = 0
    const val MAGIC = 1
    const val FILL = 2
    const val STAMP = 3
    const val RUBBER = 4
    const val COUNT = 5

    /** Number of pop-out choices a tool has (0 = no pop-out). */
    fun choices(tool: Int) = when (tool) {
        PEN -> PenType.COUNT
        MAGIC -> MagicType.COUNT
        STAMP -> Stamps.COUNT
        else -> 0
    }
}

object PenType {
    const val PENCIL = 0
    const val MARKER = 1
    const val CRAYON = 2
    const val NEON = 3
    const val COUNT = 4
}

object MagicType {
    const val RAINBOW = 0
    const val SPARKLE = 1
    const val MIRROR = 2
    const val COUNT = 3
}

/** How a stroke is painted. Pen types share their numbers with [PenType]. */
object Brush {
    const val PENCIL = 0
    const val MARKER = 1
    const val CRAYON = 2
    const val NEON = 3
    const val RAINBOW = 4
    const val SPARKLE = 5
    const val RUBBER = 6

    /** Stroke width relative to the chosen size. */
    val WIDTH = floatArrayOf(0.45f, 1f, 1.3f, 0.9f, 1f, 0.7f, 1.8f)
}

object Sizes {
    /** Small / medium / big brush width, in dp. */
    val BRUSH_DP = floatArrayOf(7f, 16f, 32f)
    /** Small / medium / big stamp radius, in dp. */
    val STAMP_DP = floatArrayOf(26f, 46f, 74f)
}

/**
 * One undoable thing on the page. Ops are replayable: undo redraws the last checkpoint and
 * replays the remaining ops, so everything needed to redraw lives in the op (points, stars, spans).
 * Coordinates are page pixels.
 */
sealed class Op

class StrokeOp(
    val brush: Int,
    val color: Int,
    val width: Float,
    /** Mirror line for the Mirror magic brush, or NaN for none. */
    val mirrorX: Float = Float.NaN,
) : Op() {
    var pts = FloatArray(128)
    /** Number of floats used in [pts] (2 per point). */
    var n = 0
    /** Sparkle stars: x, y, size, rotation (degrees), colour index into [Ink.SPARKS]. */
    var stars = FloatArray(0)
    var sn = 0

    fun add(x: Float, y: Float) {
        if (n + 2 > pts.size) pts = pts.copyOf(pts.size * 2)
        pts[n++] = x
        pts[n++] = y
    }

    fun addStar(x: Float, y: Float, size: Float, rot: Float, colorIndex: Int) {
        if (sn + 5 > stars.size) stars = stars.copyOf(maxOf(40, stars.size * 2))
        stars[sn++] = x
        stars[sn++] = y
        stars[sn++] = size
        stars[sn++] = rot
        stars[sn++] = colorIndex.toFloat()
    }
}

class StampOp(val kind: Int, val x: Float, val y: Float, val size: Float, val color: Int) : Op()

/** A bucket fill, kept as horizontal spans: y, x0, x1 (inclusive) triples. */
class FillOp(val color: Int, val spans: IntArray) : Op()
