package com.totallyfreegames.neonnoodle

import android.graphics.RectF

class Btn(val id: Int) {
    val r = RectF()
    var label = ""
}

/** Screen-space layout of HUD controls and menu buttons (drawing lives in Renderer). */
class Hud {
    var w = 1f
    var h = 1f
    var dp = 1f
    var insetL = 0f
    var insetR = 0f

    var boostX = 0f
    var boostY = 0f
    var boostR = 0f
    var stickR = 60f
    val pauseRect = RectF()

    val titleBtns = arrayOf(Btn(B_DIFF), Btn(B_STEER), Btn(B_SOUND))
    val pauseBtns = arrayOf(Btn(B_RESUME), Btn(B_RESTART), Btn(B_DIFF), Btn(B_STEER), Btn(B_SOUND), Btn(B_MENU))
    val deadBtns = arrayOf(Btn(B_AGAIN), Btn(B_MENU))
    /** Top-left "back to the game picker" button on the title screen. */
    val gamesBtn = Btn(B_GAMES)
    /** Top-right "Customise" button on the title screen. */
    val customBtn = Btn(B_CUSTOM)
    private val all = arrayOf(titleBtns, pauseBtns, deadBtns, arrayOf(gamesBtn, customBtn))

    init {
        setLabel(B_RESUME, "Resume")
        setLabel(B_RESTART, "Restart")
        setLabel(B_MENU, "Main menu")
        setLabel(B_AGAIN, "Play again")
        setLabel(B_GAMES, "‹  Games")
        setLabel(B_CUSTOM, "Customise snake")
    }

    fun setLabel(id: Int, label: String) {
        for (arr in all) for (b in arr) if (b.id == id) b.label = label
    }

    fun layout(w: Float, h: Float, dp: Float, insetL: Float, insetR: Float) {
        this.w = w; this.h = h; this.dp = dp; this.insetL = insetL; this.insetR = insetR
        boostR = 56f * dp
        boostX = w - insetR - 100f * dp
        boostY = h - 96f * dp
        stickR = 60f * dp
        val ps = 48f * dp
        pauseRect.set(w - insetR - 20f * dp - ps, 18f * dp, w - insetR - 20f * dp, 18f * dp + ps)

        // Title: bottom row of three buttons
        val tw = 230f * dp
        val th = 46f * dp
        val gap = 18f * dp
        val ty = h - 30f * dp - th
        val rowW = 3 * 210f * dp + 2 * gap
        var tx = w / 2 - rowW / 2
        for (b in titleBtns) {
            b.r.set(tx, ty, tx + 210f * dp, ty + th)
            tx += 210f * dp + gap
        }

        gamesBtn.r.set(insetL + 20f * dp, 18f * dp, insetL + 20f * dp + 130f * dp, 18f * dp + 44f * dp)
        customBtn.r.set(w - insetR - 20f * dp - 200f * dp, 18f * dp, w - insetR - 20f * dp, 18f * dp + 44f * dp)

        // Pause: centred column
        val bw = 280f * dp
        val bh = 38f * dp
        val bg = 8f * dp
        val total = pauseBtns.size * bh + (pauseBtns.size - 1) * bg
        var y = h / 2 - total / 2 + 26f * dp
        for (b in pauseBtns) {
            b.r.set(w / 2 - bw / 2, y, w / 2 + bw / 2, y + bh)
            y += bh + bg
        }

        // Dead: row of two
        val dy = h * 0.74f
        deadBtns[0].r.set(w / 2 - gap / 2 - tw, dy, w / 2 - gap / 2, dy + th)
        deadBtns[1].r.set(w / 2 + gap / 2, dy, w / 2 + gap / 2 + tw, dy + th)
    }

    /** Top of the pause menu column, for the "Paused" heading. */
    val pauseTop: Float get() = pauseBtns[0].r.top

    fun inBoost(x: Float, y: Float): Boolean {
        val r = boostR * 1.3f
        return dist2(x, y, boostX, boostY) < r * r
    }

    fun inPause(x: Float, y: Float): Boolean {
        val m = 12f * dp
        return x > pauseRect.left - m && x < pauseRect.right + m && y > pauseRect.top - m && y < pauseRect.bottom + m
    }

    fun hit(btns: Array<Btn>, x: Float, y: Float): Int {
        for (b in btns) if (b.r.contains(x, y)) return b.id
        return -1
    }

    companion object {
        const val B_SOUND = 1
        const val B_STEER = 2
        const val B_RESUME = 3
        const val B_RESTART = 4
        const val B_MENU = 5
        const val B_AGAIN = 6
        const val B_DIFF = 7
        const val B_GAMES = 8
        const val B_CUSTOM = 9
    }
}
