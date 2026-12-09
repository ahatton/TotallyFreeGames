package com.totallyfreegames.neonlinks

/** Colour themes. Each has 9 line colours (one per pair, in order) that stay easy to tell apart. */
class Theme(val name: String, val bg: Int, val grid: Int, val colours: IntArray)

object Themes {
    private fun c(v: Long) = v.toInt()

    val ALL = arrayOf(
        Theme(
            "Neon", c(0xFF0A0F24), c(0xFF22305E), intArrayOf(
                c(0xFFFF3DF0), c(0xFF3DFF8A), c(0xFF3DD8FF), c(0xFFFFE03D), c(0xFFFF8A2A),
                c(0xFFA86BFF), c(0xFFFF3D4F), c(0xFF4F6BFF), c(0xFFF2F4FF)
            )
        ),
        Theme(
            "Candy", c(0xFF1E0F2E), c(0xFF3E2860), intArrayOf(
                c(0xFFFF8AD8), c(0xFF9CFFB8), c(0xFF8AE2FF), c(0xFFFFF08A), c(0xFFFF9440),
                c(0xFFC9A3FF), c(0xFFFF3D5A), c(0xFF7A9CFF), c(0xFFFFFFFF)
            )
        ),
        Theme(
            "Ocean", c(0xFF06142E), c(0xFF183A66), intArrayOf(
                c(0xFF2EE6FF), c(0xFFFF7A5C), c(0xFFF2D28A), c(0xFF3DFFB8), c(0xFF3D7BFF),
                c(0xFFB98CFF), c(0xFFFF4FA0), c(0xFFFFC23D), c(0xFFFFFFFF)
            )
        ),
        Theme(
            "Jungle", c(0xFF08200F), c(0xFF1E4A28), intArrayOf(
                c(0xFF7CFF3D), c(0xFFFF6FD0), c(0xFFFFE03D), c(0xFF3DFFD8), c(0xFFFF8A2A),
                c(0xFFA86BFF), c(0xFFFF3D3D), c(0xFFD9A85A), c(0xFFFFFFFF)
            )
        ),
    )

    const val CYAN = 0xFF3DD8FF.toInt()
    const val PINK = 0xFFFF3DF0.toInt()
    const val YELLOW = 0xFFFFE03D.toInt()
    const val GREEN = 0xFF3DFF8A.toInt()
}
