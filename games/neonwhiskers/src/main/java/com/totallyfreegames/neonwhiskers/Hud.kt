package com.totallyfreegames.neonwhiskers

import android.graphics.RectF
import kotlin.math.min

class Btn(val id: Int, var label: String = "", var sub: String = "") {
    val r = RectF()
}

/** Screen-space layout of buttons on every screen and their hit tests (drawing lives in Renderer). */
class Hud {
    var w = 1f; var h = 1f; var dp = 1f; var insetL = 0f; var insetR = 0f

    // Title
    val games = Btn(B_GAMES, "‹  Games")
    val sound = Btn(B_SOUND)
    val music = Btn(B_MUSIC)
    val diffs = Array(3) { Btn(B_DIFF0 + it, Difficulty.LEVELS[it].name, Difficulty.LEVELS[it].sub) }
    val play = Btn(B_PLAY, "Play")
    val dress = Btn(B_DRESS, "Dress up")
    /** Small "Reset progress" button on the title screen; it opens an are-you-sure box. */
    val reset = Btn(B_RESET, "Reset progress")
    val confirmBtns = arrayOf(Btn(B_KEEP, "No, keep it"), Btn(B_DO_RESET, "Yes, reset"))
    var titleCatX = 0f; var titleCatFeet = 0f; var titleCatSize = 0f

    // In game
    val pause = RectF()

    // Pause menu
    val pauseBtns = arrayOf(Btn(B_RESUME, "Resume"), Btn(B_RESTART, "Restart"), Btn(B_HOME, "Home"),
        Btn(B_SOUND), Btn(B_MUSIC))

    // Results
    val resultBtns = arrayOf(Btn(B_AGAIN, "Play again"), Btn(B_HOME, "Home"))

    // Dress up
    val done = Btn(B_DONE, "‹  Done")
    val tabs = arrayOf(Btn(B_TAB_COLOURS, "Colours"), Btn(B_TAB_HATS, "Hats"))
    val swatches = Array(10) { Btn(B_SWATCH0 + it) }
    var dressCatX = 0f; var dressCatFeet = 0f; var dressCatSize = 0f

    fun layout(w: Float, h: Float, dp: Float, insetL: Float, insetR: Float) {
        this.w = w; this.h = h; this.dp = dp; this.insetL = insetL; this.insetR = insetR
        val left = insetL + 20f * dp
        val right = w - insetR - 20f * dp
        val top = 16f * dp

        // --- Title: cat on the left, choices on the right
        games.r.set(left, top, left + 130f * dp, top + 46f * dp)
        val tb = 50f * dp
        music.r.set(right - tb, top, right, top + tb)
        sound.r.set(right - tb * 2 - 12f * dp, top, right - tb - 12f * dp, top + tb)
        titleCatX = w * 0.28f
        titleCatFeet = h * 0.74f
        titleCatSize = min(h * 0.32f, w * 0.18f)

        val colX = w * 0.68f
        val colW = min(w * 0.5f, 520f * dp)
        val pillGap = 12f * dp
        val pillW = (colW - pillGap * 2) / 3f
        val pillTop = h * 0.33f
        val pillH = min(h * 0.16f, 78f * dp)
        for (i in 0 until 3) {
            val x0 = colX - colW / 2 + i * (pillW + pillGap)
            diffs[i].r.set(x0, pillTop, x0 + pillW, pillTop + pillH)
        }
        val playTop = pillTop + pillH + h * 0.05f
        val playH = min(h * 0.17f, 84f * dp)
        play.r.set(colX - colW / 2, playTop, colX + colW / 2, playTop + playH)
        val dressTop = playTop + playH + h * 0.04f
        val dressH = min(h * 0.12f, 60f * dp)
        dress.r.set(colX - colW * 0.3f, dressTop, colX + colW * 0.3f, dressTop + dressH)

        // reset: bottom-left, on the dark strip under the ground line
        reset.r.set(left, h - 52f * dp, left + 170f * dp, h - 12f * dp)
        // are-you-sure box: two buttons side by side
        val cw = min(240f * dp, w * 0.26f)
        val ch = min(60f * dp, h * 0.12f)
        val cy = h * 0.66f
        confirmBtns[0].r.set(w / 2 - 12f * dp - cw, cy, w / 2 - 12f * dp, cy + ch)
        confirmBtns[1].r.set(w / 2 + 12f * dp, cy, w / 2 + 12f * dp + cw, cy + ch)

        // --- In game
        val ps = 52f * dp
        pause.set(right - ps, top, right, top + ps)

        // --- Pause: centred column
        val bw = min(320f * dp, w * 0.4f)
        val bh = min(52f * dp, h * 0.1f)
        val bg = 10f * dp
        val total = pauseBtns.size * bh + (pauseBtns.size - 1) * bg
        var y = h / 2 - total / 2 + 24f * dp
        for (b in pauseBtns) {
            b.r.set(w / 2 - bw / 2, y, w / 2 + bw / 2, y + bh)
            y += bh + bg
        }

        // --- Results: two big buttons
        val rw = min(260f * dp, w * 0.3f)
        val rh = min(64f * dp, h * 0.13f)
        val ry = h * 0.8f
        val rcx = w * 0.62f
        resultBtns[0].r.set(rcx - 10f * dp - rw, ry, rcx - 10f * dp, ry + rh)
        resultBtns[1].r.set(rcx + 10f * dp, ry, rcx + 10f * dp + rw, ry + rh)

        // --- Dress up: cat on the left, tabs + a 5x2 grid on the right
        done.r.set(left, top, left + 130f * dp, top + 46f * dp)
        dressCatX = w * 0.25f
        dressCatFeet = h * 0.78f
        dressCatSize = min(h * 0.38f, w * 0.2f)
        val gx0 = w * 0.46f
        val gx1 = right
        val tabW = (gx1 - gx0 - 12f * dp) / 2f
        val tabTop = h * 0.2f
        val tabH = min(56f * dp, h * 0.11f)
        tabs[0].r.set(gx0, tabTop, gx0 + tabW, tabTop + tabH)
        tabs[1].r.set(gx1 - tabW, tabTop, gx1, tabTop + tabH)
        val gridTop = tabTop + tabH + h * 0.05f
        val gap = 12f * dp
        val cell = min((gx1 - gx0 - gap * 4) / 5f, (h - gridTop - 20f * dp - gap) / 2f)
        val gridW = cell * 5 + gap * 4
        val gxs = (gx0 + gx1) / 2f - gridW / 2f
        for (i in 0 until 10) {
            val cx = gxs + (i % 5) * (cell + gap)
            val cy = gridTop + (i / 5) * (cell + gap)
            swatches[i].r.set(cx, cy, cx + cell, cy + cell)
        }
    }

    fun inPause(x: Float, y: Float): Boolean {
        val m = 16f * dp
        return x > pause.left - m && x < pause.right + m && y > pause.top - m && y < pause.bottom + m
    }

    fun hit(btns: Array<Btn>, x: Float, y: Float): Int {
        val m = 4f * dp
        for (b in btns) if (x > b.r.left - m && x < b.r.right + m && y > b.r.top - m && y < b.r.bottom + m) return b.id
        return -1
    }

    companion object {
        const val B_GAMES = 1
        const val B_SOUND = 2
        const val B_MUSIC = 3
        const val B_DIFF0 = 10 // 10..12
        const val B_PLAY = 20
        const val B_DRESS = 21
        const val B_RESET = 22
        const val B_KEEP = 23
        const val B_DO_RESET = 24
        const val B_RESUME = 30
        const val B_RESTART = 31
        const val B_HOME = 32
        const val B_AGAIN = 33
        const val B_DONE = 40
        const val B_TAB_COLOURS = 41
        const val B_TAB_HATS = 42
        const val B_SWATCH0 = 50 // 50..59
    }
}
