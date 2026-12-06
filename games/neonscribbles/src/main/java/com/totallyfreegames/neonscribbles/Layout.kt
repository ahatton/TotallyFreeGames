package com.totallyfreegames.neonscribbles

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.ceil
import kotlin.math.min

/** Button ids returned by hit tests. */
object Id {
    const val NONE = -1
    const val GAMES = 0
    const val UNDO = 1
    const val NEW = 2
    const val PAGES = 3
    const val SAVE = 4
    const val SOUND = 5
    const val YES = 6
    const val NO = 7
    const val PICKER_CLOSE = 8
    const val TOOL = 100
    const val SIZE = 200
    const val COLOR = 300
    const val CHOICE = 400
    /** PAGE + 0 = blank, PAGE + 1 + i = colouring page i. */
    const val PAGE = 500
}

/**
 * Where everything is on screen (landscape): a top strip with Games and the page buttons, the
 * canvas in the middle, and one bottom bar with tools, sizes and colours. Also lays out the
 * pop-out panel, the page picker and the confirm box.
 */
class Layout {
    var w = 0f
    var h = 0f
    var dp = 1f
    var k = 1f
        private set

    val canvas = RectF()
    val canvasClip = Path()
    val games = RectF()
    /** Undo, New, Pages, Save, Sound. */
    val top = Array(5) { RectF() }
    val tools = Array(Tool.COUNT) { RectF() }
    val sizes = Array(3) { RectF() }
    val colors = Array(Ink.COLORS.size) { RectF() }
    val titleX get() = games.right + 16f * dp

    val popout = RectF()
    val choices = Array(Stamps.COUNT) { RectF() }
    var choiceCount = 0
        private set

    val picker = RectF()
    val pages = Array(Pages.COUNT + 1) { RectF() }
    val pickerClose = RectF()

    val confirm = RectF()
    val yes = RectF()
    val no = RectF()

    fun compute(w: Float, h: Float, dp: Float, insetL: Float, insetR: Float) {
        this.w = w
        this.h = h
        this.dp = dp
        val left = insetL + 12f * dp
        val right = w - insetR - 12f * dp
        val topH = 60f * dp
        val barH = 96f * dp

        canvas.set(left, topH, right, h - barH)
        canvasClip.rewind()
        canvasClip.addRoundRect(canvas, 14f * dp, 14f * dp, Path.Direction.CW)

        games.set(left, 9f * dp, left + 118f * dp, topH - 9f * dp)
        val tb = 48f * dp
        val tgap = 14f * dp
        for (i in 0 until 5) {
            val r = right - (4 - i) * (tb + tgap)
            top[i].set(r - tb, (topH - tb) / 2f, r, (topH + tb) / 2f)
        }

        // Bottom bar: 5 tools | 3 sizes | 2 rows of 6 colours. Scaled down if the screen is narrow.
        val toolS = 74f
        val toolGap = 8f
        val sizeS = 58f
        val sizeGap = 6f
        val groupGap = 26f
        val pitch = 43f
        val needed = 5 * toolS + 4 * toolGap + groupGap + 3 * sizeS + 2 * sizeGap + groupGap + 6 * pitch
        k = min(1f, (right - left) / (needed * dp))
        val u = dp * k
        var x = left + ((right - left) - needed * u) / 2f
        val cy = h - barH / 2f + 2f * dp
        for (i in 0 until Tool.COUNT) {
            tools[i].set(x, cy - toolS * u / 2f, x + toolS * u, cy + toolS * u / 2f)
            x += (toolS + toolGap) * u
        }
        x += (groupGap - toolGap) * u
        for (i in 0 until 3) {
            sizes[i].set(x, cy - sizeS * u / 2f, x + sizeS * u, cy + sizeS * u / 2f)
            x += (sizeS + sizeGap) * u
        }
        x += (groupGap - sizeGap) * u
        val sw = 37f * u
        for (i in colors.indices) {
            val col = i % 6
            val row = i / 6
            val cx = x + (col + 0.5f) * pitch * u
            val ccy = cy + (row - 0.5f) * pitch * u
            colors[i].set(cx - sw / 2f, ccy - sw / 2f, cx + sw / 2f, ccy + sw / 2f)
        }

        // Page picker: 4 x 3 grid of thumbnails.
        picker.set(insetL + 40f * dp, 18f * dp, w - insetR - 40f * dp, h - 18f * dp)
        val cols = 4
        val rows = 3
        val pad = 18f * dp
        val cellW = (picker.width() - 2 * pad) / cols
        val cellH = (picker.height() - 2 * pad) / rows
        for (i in pages.indices) {
            val c = i % cols
            val r = i / cols
            val cl = picker.left + pad + c * cellW
            val ct = picker.top + pad + r * cellH
            var tw = cellW - 14f * dp
            var th = tw * 640f / 1000f
            if (th > cellH - 14f * dp) {
                th = cellH - 14f * dp
                tw = th * 1000f / 640f
            }
            val ccx = cl + cellW / 2f
            val ccy = ct + cellH / 2f
            pages[i].set(ccx - tw / 2f, ccy - th / 2f, ccx + tw / 2f, ccy + th / 2f)
        }
        // The close button sits in the empty 12th cell.
        val lastL = picker.left + pad + 3 * cellW
        val lastT = picker.top + pad + 2 * cellH
        val cr = min(cellW, cellH) * 0.28f
        pickerClose.set(lastL + cellW / 2f - cr, lastT + cellH / 2f - cr, lastL + cellW / 2f + cr, lastT + cellH / 2f + cr)

        // Confirm box.
        val cw = min(440f * dp, w * 0.6f)
        val ch = min(250f * dp, h * 0.7f)
        confirm.set((w - cw) / 2f, (h - ch) / 2f, (w + cw) / 2f, (h + ch) / 2f)
        val br = min(48f * dp, ch * 0.22f)
        val by = confirm.bottom - br - 26f * dp
        no.set(confirm.left + cw * 0.3f - br, by - br, confirm.left + cw * 0.3f + br, by + br)
        yes.set(confirm.left + cw * 0.7f - br, by - br, confirm.left + cw * 0.7f + br, by + br)
    }

    /** Places the pop-out panel for [tool] above its button. */
    fun layoutPopout(tool: Int) {
        val n = Tool.choices(tool)
        choiceCount = n
        if (n == 0) return
        val cols = min(n, 6)
        val rows = ceil(n / cols.toFloat()).toInt()
        val cell = 86f * dp * k
        val pad = 12f * dp
        val pw = cols * cell + 2 * pad
        val ph = rows * cell + 2 * pad
        val b = tools[tool]
        val l = (b.centerX() - pw / 2f).coerceIn(8f * dp, w - pw - 8f * dp)
        val bottom = b.top - 10f * dp
        popout.set(l, bottom - ph, l + pw, bottom)
        val inset = 5f * dp
        for (i in 0 until n) {
            val cx = l + pad + (i % cols) * cell
            val cy = popout.top + pad + (i / cols) * cell
            choices[i].set(cx + inset, cy + inset, cx + cell - inset, cy + cell - inset)
        }
    }

    /** Top strip and bottom bar buttons. */
    fun hitChrome(x: Float, y: Float): Int {
        if (grow(games, x, y)) return Id.GAMES
        for (i in top.indices) if (grow(top[i], x, y)) return Id.UNDO + i
        for (i in tools.indices) if (grow(tools[i], x, y, 3f)) return Id.TOOL + i
        for (i in sizes.indices) if (grow(sizes[i], x, y, 3f)) return Id.SIZE + i
        for (i in colors.indices) if (grow(colors[i], x, y, 3f)) return Id.COLOR + i
        return Id.NONE
    }

    fun hitChoice(x: Float, y: Float): Int {
        for (i in 0 until choiceCount) if (grow(choices[i], x, y, 4f)) return Id.CHOICE + i
        return Id.NONE
    }

    fun inPopout(x: Float, y: Float) = popout.contains(x, y)

    fun hitPicker(x: Float, y: Float): Int {
        if (!picker.contains(x, y)) return Id.PICKER_CLOSE
        for (i in pages.indices) if (pages[i].contains(x, y)) return Id.PAGE + i
        if (grow(pickerClose, x, y)) return Id.PICKER_CLOSE
        return Id.NONE
    }

    fun hitConfirm(x: Float, y: Float): Int {
        if (grow(yes, x, y)) return Id.YES
        if (grow(no, x, y)) return Id.NO
        return Id.NONE
    }

    /** Hit test with a little slack ([slackDp] dp) around small buttons for small fingers. */
    private fun grow(r: RectF, x: Float, y: Float, slackDp: Float = 8f): Boolean {
        val s = slackDp * dp
        return x >= r.left - s && x <= r.right + s && y >= r.top - s && y <= r.bottom + s
    }
}
