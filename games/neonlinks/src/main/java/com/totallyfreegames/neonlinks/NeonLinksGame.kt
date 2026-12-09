package com.totallyfreegames.neonlinks

import android.app.Activity
import android.graphics.Canvas
import android.graphics.RectF
import com.totallyfreegames.core.GameInfo
import kotlin.math.min

/** Neon Links' launcher card: a little board whose lines draw themselves in, one pair at a time. */
object NeonLinksGame : GameInfo {
    override val title = "Neon Links"
    override val tagline = "Join the matching colours"
    override val accent = Themes.PINK
    override val activity: Class<out Activity> = NeonLinksActivity::class.java

    private val art = BoardArt()
    private val puzzle by lazy { Puzzle.generate(5, 12) }
    private val paths by lazy { Array(puzzle.colours) { ArrayList<Int>() } }
    private val owner by lazy { IntArray(puzzle.n * puzzle.n) }
    private val joined = BooleanArray(9)
    private val age = FloatArray(9)
    private val area = RectF()

    override fun drawPreview(c: Canvas, a: RectF, t: Float) {
        val p = puzzle
        val side = min(a.width(), a.height()) * 0.9f
        area.set(a.centerX() - side / 2f, a.centerY() - side / 2f, a.centerX() + side / 2f, a.centerY() + side / 2f)

        // each pair takes 0.7 s to draw, then the board holds for 1.6 s and starts again
        val per = 0.7f
        val loop = p.colours * per + 1.6f
        val lt = t % loop
        owner.fill(-1)
        var activeCol = -1
        for (col in 0 until p.colours) {
            val sol = p.solution[col]
            val f = ((lt - col * per) / per).coerceIn(0f, 1f)
            val count = if (f <= 0f) 0 else (1 + (f * (sol.size - 1)).toInt()).coerceAtMost(sol.size)
            paths[col].clear()
            for (k in 0 until count) { paths[col].add(sol[k]); owner[sol[k]] = col }
            joined[col] = count == sol.size
            age[col] = lt - (col + 1) * per
            if (f > 0f && f < 1f) activeCol = col
        }
        val doneAt = p.colours * per
        val since = lt - doneAt
        val flash = if (since in 0f..0.4f) (1f - since / 0.4f) * 0.5f else 0f
        val shimmer = if (since in 0f..1.2f) since / 1.2f else -1f
        art.draw(c, area, p.n, p.node, paths, owner, Themes.ALL[0], t, joined, age, activeCol, area.centerX(), area.centerY(), flash, shimmer)
    }
}
