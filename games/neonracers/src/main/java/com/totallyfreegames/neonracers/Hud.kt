package com.totallyfreegames.neonracers

import android.graphics.RectF
import kotlin.math.min

class Btn(val id: Int, var label: String = "", var sub: String = "") {
    val r = RectF()
}

/** Screen-space layout of every screen's buttons, and hit tests. Drawing lives in Renderer. */
class Hud {
    var w = 1f; var h = 1f; var dp = 1f; var insetL = 0f; var insetR = 0f
    var left = 0f; var right = 0f; var top = 0f

    // Title
    val games = Btn(B_GAMES, "‹  Games")
    val sound = Btn(B_SOUND)
    val music = Btn(B_MUSIC)
    val play = Btn(B_PLAY, "Play")
    val garage = Btn(B_GARAGE, "Garage")
    val reset = Btn(B_RESET, "Reset progress")
    val confirmBtns = arrayOf(Btn(B_KEEP, "No, keep it"), Btn(B_DO_RESET, "Yes, reset"))

    // Map
    val mapBack = Btn(B_BACK, "‹  Home")
    val worlds = Array(Worlds.COUNT) { Btn(B_WORLD0 + it) }
    val races = Array(Worlds.RACES) { Btn(B_RACE0 + it) }
    val helper = Btn(B_HELPER, "Helper")
    val mapGarage = Btn(B_GARAGE, "Garage")

    // Garage
    val done = Btn(B_BACK, "‹  Done")
    val prev = Btn(B_PREV, "‹")
    val next = Btn(B_NEXT, "›")
    val drivers = Array(Drivers.COUNT) { Btn(B_DRIVER0 + it) }
    val upgrades = Array(3) { Btn(B_UP0 + it) }
    val swatches = Array(Paints.COUNT) { Btn(B_PAINT0 + it) }
    val buy = Btn(B_BUY, "Buy")
    val carArea = RectF()
    var garageCarX = 0f; var garageCarY = 0f; var garageCarW = 0f
    val statRows = Array(3) { RectF() }
    var paintLabelY = 0f

    // Race
    val pause = RectF()
    val turbo = RectF()
    val horn = RectF()

    // Pause
    val pauseBtns = arrayOf(Btn(B_RESUME, "Resume"), Btn(B_RESTART, "Restart"), Btn(B_MAP, "Map"),
        Btn(B_SOUND), Btn(B_MUSIC))

    // Results
    val resNext = Btn(B_NEXT_RACE, "Next race")
    val resAgain = Btn(B_RESTART, "Again")
    val resGarage = Btn(B_GARAGE, "Garage")
    val resMap = Btn(B_MAP, "Map")
    val resultPanel = RectF()

    fun layout(w: Float, h: Float, dp: Float, insetL: Float, insetR: Float) {
        this.w = w; this.h = h; this.dp = dp; this.insetL = insetL; this.insetR = insetR
        left = insetL + 20f * dp
        right = w - insetR - 20f * dp
        top = 16f * dp

        // --- Title: buttons on the right, car driving in the middle
        games.r.set(left, top, left + 130f * dp, top + 46f * dp)
        val tb = 50f * dp
        music.r.set(right - tb, top, right, top + tb)
        sound.r.set(right - tb * 2 - 12f * dp, top, right - tb - 12f * dp, top + tb)
        val colW = min(w * 0.26f, 300f * dp)
        val colX = right - colW / 2f - 10f * dp
        val playH = min(h * 0.18f, 86f * dp)
        play.r.set(colX - colW / 2, h * 0.34f, colX + colW / 2, h * 0.34f + playH)
        val gH = min(h * 0.13f, 62f * dp)
        garage.r.set(colX - colW / 2, play.r.bottom + h * 0.05f, colX + colW / 2, play.r.bottom + h * 0.05f + gH)
        reset.r.set(left, h - 52f * dp, left + 170f * dp, h - 12f * dp)
        val cw = min(240f * dp, w * 0.26f)
        val ch = min(60f * dp, h * 0.12f)
        val cy = h * 0.66f
        confirmBtns[0].r.set(w / 2 - 12f * dp - cw, cy, w / 2 - 12f * dp, cy + ch)
        confirmBtns[1].r.set(w / 2 + 12f * dp, cy, w / 2 + 12f * dp + cw, cy + ch)

        // --- Map
        mapBack.r.set(left, top, left + 130f * dp, top + 46f * dp)
        val gap = 14f * dp
        val tileW = (right - left - gap * 3) / 4f
        val tileTop = top + 62f * dp
        val tileH = min(tileW * 0.72f, h * 0.36f)
        for (i in 0 until Worlds.COUNT) {
            val x0 = left + i * (tileW + gap)
            worlds[i].r.set(x0, tileTop, x0 + tileW, tileTop + tileH)
        }
        val bub = min(h * 0.2f, 96f * dp)
        val rowY = tileTop + tileH + h * 0.06f
        val bubGap = bub * 0.7f
        val rowW = bub * 4 + bubGap * 3
        for (i in 0 until Worlds.RACES) {
            val x0 = w / 2 - rowW / 2 + i * (bub + bubGap)
            races[i].r.set(x0, rowY, x0 + bub, rowY + bub)
        }
        val bh = min(56f * dp, h * 0.12f)
        helper.r.set(left, h - bh - 14f * dp, left + 210f * dp, h - 14f * dp)
        mapGarage.r.set(right - 190f * dp, h - bh - 14f * dp, right, h - 14f * dp)

        // --- Garage: car on the left, upgrades and paint on the right
        done.r.set(left, top, left + 130f * dp, top + 46f * dp)
        val split = w * 0.5f
        carArea.set(left, top + 50f * dp, split, h - 80f * dp)
        garageCarX = (left + split) / 2f
        garageCarW = min((split - left) * 0.52f, h * 0.5f)
        garageCarY = h * 0.66f
        val arrow = 64f * dp
        prev.r.set(left + 4f * dp, garageCarY - garageCarW * 0.35f - arrow / 2, left + 4f * dp + arrow, garageCarY - garageCarW * 0.35f + arrow / 2)
        next.r.set(split - 4f * dp - arrow, prev.r.top, split - 4f * dp, prev.r.bottom)
        val dsz = min(52f * dp, (split - left) / 7.5f)
        val dGap = dsz * 0.3f
        val dRow = dsz * Drivers.COUNT + dGap * (Drivers.COUNT - 1)
        for (i in 0 until Drivers.COUNT) {
            val x0 = garageCarX - dRow / 2 + i * (dsz + dGap)
            drivers[i].r.set(x0, h - dsz - 14f * dp, x0 + dsz, h - 14f * dp)
        }
        val px0 = split + 16f * dp
        val rowH = min(h * 0.13f, 58f * dp)
        val plusW = min(120f * dp, (right - px0) * 0.3f)
        var y = top + 62f * dp
        for (i in 0 until 3) {
            statRows[i].set(px0, y, right, y + rowH)
            upgrades[i].r.set(right - plusW, y + 4f * dp, right, y + rowH - 4f * dp)
            y += rowH + 10f * dp
        }
        buy.r.set(px0 + (right - px0) * 0.15f, y + 6f * dp, right - (right - px0) * 0.15f, y + 6f * dp + rowH * 1.1f)
        paintLabelY = y + 22f * dp
        val sw = min((right - px0 - 9 * 8f * dp) / 10f, 48f * dp)
        val swY = paintLabelY + 12f * dp
        for (i in 0 until Paints.COUNT) {
            val x0 = px0 + i * (sw + 8f * dp)
            swatches[i].r.set(x0, swY, x0 + sw, swY + sw)
        }

        // --- Race HUD
        val ps = 52f * dp
        pause.set(right - ps, top, right, top + ps)
        val tr = min(h * 0.26f, 120f * dp)
        turbo.set(right - tr, h - tr - 18f * dp, right, h - 18f * dp)
        // horn top-left, under the star count, away from the steering thumbs
        val hr = min(h * 0.15f, 66f * dp)
        horn.set(left, top + 52f * dp, left + hr, top + 52f * dp + hr)

        // --- Pause
        val bw = min(320f * dp, w * 0.4f)
        val pbh = min(52f * dp, h * 0.1f)
        val bg = 10f * dp
        val total = pauseBtns.size * pbh + (pauseBtns.size - 1) * bg
        var py = h / 2 - total / 2 + 24f * dp
        for (b in pauseBtns) {
            b.r.set(w / 2 - bw / 2, py, w / 2 + bw / 2, py + pbh)
            py += pbh + bg
        }

        // --- Results
        val pw = min(w * 0.7f, 760f * dp)
        resultPanel.set(w / 2 - pw / 2, h * 0.08f, w / 2 + pw / 2, h * 0.94f)
        layoutResults(true)
    }

    /** Results buttons in a row, centred; "Next race" only when there is one. */
    fun layoutResults(hasNext: Boolean) {
        val pw = resultPanel.width()
        val rbH = min(58f * dp, h * 0.12f)
        val rbGap = 12f * dp
        val rbW = (pw - 40f * dp - rbGap * 3) / 4f
        val rbY = resultPanel.bottom - rbH - 18f * dp
        val order = if (hasNext) arrayOf(resNext, resAgain, resGarage, resMap) else arrayOf(resAgain, resGarage, resMap)
        val rowW = order.size * rbW + (order.size - 1) * rbGap
        val rx0 = resultPanel.centerX() - rowW / 2f
        for (i in order.indices) order[i].r.set(rx0 + i * (rbW + rbGap), rbY, rx0 + i * (rbW + rbGap) + rbW, rbY + rbH)
    }

    fun inRect(r: RectF, x: Float, y: Float, m: Float = 8f * dp) =
        x > r.left - m && x < r.right + m && y > r.top - m && y < r.bottom + m

    fun hit(btns: Array<Btn>, x: Float, y: Float): Int {
        val m = 4f * dp
        for (b in btns) if (x > b.r.left - m && x < b.r.right + m && y > b.r.top - m && y < b.r.bottom + m) return b.id
        return -1
    }

    companion object {
        const val B_GAMES = 1
        const val B_SOUND = 2
        const val B_MUSIC = 3
        const val B_PLAY = 4
        const val B_GARAGE = 5
        const val B_RESET = 6
        const val B_KEEP = 7
        const val B_DO_RESET = 8
        const val B_BACK = 9
        const val B_HELPER = 10
        const val B_PREV = 11
        const val B_NEXT = 12
        const val B_BUY = 13
        const val B_RESUME = 14
        const val B_RESTART = 15
        const val B_MAP = 16
        const val B_NEXT_RACE = 17
        const val B_WORLD0 = 20 // 20..23
        const val B_RACE0 = 30 // 30..33
        const val B_DRIVER0 = 40 // 40..45
        const val B_UP0 = 50 // 50..52
        const val B_PAINT0 = 60 // 60..69
    }
}
