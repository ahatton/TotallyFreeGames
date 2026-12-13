package com.totallyfreegames.glowmirrors

import android.graphics.Color

/** A board theme: background, grid and wall colours. Unlocked at [cost] total stars. */
class Theme(val name: String, val bg: Int, val grid: Int, val wall: Int, val cost: Int, val starry: Boolean = false)

/** What colour white beams are drawn in. [mode] 0 plain, 1 rainbow, 2 sparkle. Unlocked at [cost] stars. */
class BeamStyle(val name: String, val colour: Int, val cost: Int, val mode: Int = 0)

object Palette {
    private fun c(v: Long) = v.toInt()

    const val CYAN = 0xFF3DD8FF.toInt()
    const val PINK = 0xFFFF3DF0.toInt()
    const val YELLOW = 0xFFFFE03D.toInt()
    const val GREEN = 0xFF3DFF8A.toInt()
    const val MIRROR = 0xFFBFF6FF.toInt()

    /** Puzzle colours by index: white, red, green, blue, yellow, purple. Same in every theme. */
    val PUZZLE = intArrayOf(
        c(0xFFD8F6FF), c(0xFFFF3D4F), c(0xFF3DFF8A), c(0xFF4F9BFF), c(0xFFFFE03D), c(0xFFC06BFF)
    )

    /** Portal pair colours. */
    val PORTAL = intArrayOf(c(0xFF3DE8FF), c(0xFFFF9A3D), c(0xFFFF5AD8), c(0xFFB0FF3D))

    val THEMES = arrayOf(
        Theme("Neon", c(0xFF0A0F24), c(0xFF1C2852), c(0xFF2C3566), 0),
        Theme("Deep Space", c(0xFF05040F), c(0xFF1A1838), c(0xFF2A2650), 15, starry = true),
        Theme("Ocean", c(0xFF051830), c(0xFF123C62), c(0xFF1C4A70), 35),
        Theme("Candy", c(0xFF1E0F2E), c(0xFF3E2860), c(0xFF4A3070), 60),
    )

    val BEAMS = arrayOf(
        BeamStyle("White", c(0xFFC8F2FF), 0),
        BeamStyle("Pink", c(0xFFFF5AE0), 10),
        BeamStyle("Green", c(0xFF5AFF9A), 25),
        BeamStyle("Gold", c(0xFFFFD040), 45),
        BeamStyle("Rainbow", c(0xFFFF5AE0), 70, mode = 1),
        BeamStyle("Sparkle", c(0xFFE8F0FF), 100, mode = 2),
    )

    private val hsv = FloatArray(3)

    /** Colour to draw a beam or crystal of puzzle colour [col]; white follows the chosen beam style. */
    fun beam(col: Int, style: BeamStyle, t: Float): Int {
        if (col != 0) return PUZZLE[col]
        if (style.mode == 1) {
            hsv[0] = (t * 60f) % 360f; hsv[1] = 0.65f; hsv[2] = 1f
            return Color.HSVToColor(hsv)
        }
        return style.colour
    }

    fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    fun blend(a: Int, b: Int, f: Float): Int {
        val r = Color.red(a) + (Color.red(b) - Color.red(a)) * f
        val g = Color.green(a) + (Color.green(b) - Color.green(a)) * f
        val bl = Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f
        return Color.argb(Color.alpha(a), r.toInt(), g.toInt(), bl.toInt())
    }
}
