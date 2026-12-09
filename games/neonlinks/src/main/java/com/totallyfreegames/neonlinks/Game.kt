package com.totallyfreegames.neonlinks

import android.content.SharedPreferences
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A tappable rectangle. */
class Btn(val id: Int, val label: String = "") {
    val r = RectF()
    fun hit(x: Float, y: Float, pad: Float = 0f) =
        x >= r.left - pad && x <= r.right + pad && y >= r.top - pad && y <= r.bottom + pad
}

class Particle {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var life = 0f; var max = 1f; var size = 0f; var color = 0
    var confetti = false; var spin = 0f
}

/**
 * Screens, progress, saving and all input. The game loop and the UI thread both call it
 * inside `synchronized(game)`.
 */
class Game(private val prefs: SharedPreferences, private val audio: Audio) {
    companion object {
        /** Seconds the finished board shows before the solved box comes up. */
        const val SOLVED_BOX_DELAY = 1.5f
    }

    enum class Screen { PACKS, LEVELS, PLAY, THEMES }

    var onExit: () -> Unit = {}

    // ---- screen size ----
    var w = 1f; var h = 1f; var dp = 1f
    var safeTop = 0f; var safeBottom = 0f

    var screen = Screen.PACKS
    var t = 0f

    // ---- progress ----
    /** stars[pack][level], 0..2. */
    val stars = Array(Puzzle.SIZES.size) { IntArray(Puzzle.LEVELS) }
    /** How many levels of each pack are open (at least 1). */
    val unlocked = IntArray(Puzzle.SIZES.size) { 1 }
    var theme = 0
    var soundOn = true

    // ---- current level ----
    var pack = 0
    var level = 0
    var board: Board? = null
    /** Time each colour was last joined, for the happy bounce. */
    var joinTime = FloatArray(9) { -10f }
    var flashT = -10f
    /** When the level was solved (-1 = not solved). The overlay shows a moment later. */
    var solvedAt = -1f
    var solvedStars = 0
    /** After "Fill every square": joining every pair no longer ends the level; filling every square does. */
    var fillMode = false
    var hintUsedT = -10f
    var hintColour = -1

    var confirmReset = false

    // finger
    var fingerDown = false
    var fingerX = 0f; var fingerY = 0f
    private var fingerId = -1
    private var drawing = false
    var pressed: Btn? = null
    var pressedT = 0f

    val particles = ArrayList<Particle>()
    private val pool = ArrayList<Particle>()
    private val pending = ArrayList<Pair<Float, Int>>()
    private val rnd = java.util.Random()

    // ---- layout ----
    val boardRect = RectF()
    var cell = 1f

    val gamesBtn = Btn(1, "Games")
    val soundBtn = Btn(2)
    val themesBtn = Btn(3, "Colours")
    val resetBtn = Btn(4, "Reset progress")
    val packBtns = Array(Puzzle.SIZES.size) { Btn(10 + it) }
    val backBtn = Btn(20, "Back")
    val levelBtns = Array(Puzzle.LEVELS) { Btn(30 + it) }
    val undoBtn = Btn(70, "Undo")
    val restartBtn = Btn(71, "Restart")
    val hintBtn = Btn(72, "Hint")
    val playBackBtn = Btn(73, "Back")
    val nextBtn = Btn(80, "Next level")
    val keepBtn = Btn(81, "Fill every square")
    val levelsBtn = Btn(82, "Levels")
    val replayBtn = Btn(83, "Play again")
    val themeBtns = Array(Themes.ALL.size) { Btn(90 + it) }
    val noBtn = Btn(100, "No, keep it")
    val yesBtn = Btn(101, "Yes, reset")

    init { load() }

    fun colours() = Themes.ALL[theme].colours

    // ================= saving =================

    private fun load() {
        for (p in Puzzle.SIZES.indices) {
            val s = prefs.getString("stars_${Puzzle.SIZES[p]}", "") ?: ""
            for (i in 0 until Puzzle.LEVELS) stars[p][i] = (s.getOrNull(i)?.digitToIntOrNull() ?: 0).coerceIn(0, 2)
            unlocked[p] = prefs.getInt("open_${Puzzle.SIZES[p]}", 1).coerceIn(1, Puzzle.LEVELS)
        }
        theme = prefs.getInt("theme", 0).coerceIn(0, Themes.ALL.size - 1)
        soundOn = prefs.getBoolean("sound", true)
        audio.enabled = soundOn
    }

    private fun saveProgress(p: Int) {
        prefs.edit()
            .putString("stars_${Puzzle.SIZES[p]}", stars[p].joinToString(""))
            .putInt("open_${Puzzle.SIZES[p]}", unlocked[p])
            .apply()
    }

    /** Remembers the half-done board so coming back to this level resumes it. */
    private fun saveBoard() {
        val b = board ?: return
        if (solvedAt >= 0f) return
        prefs.edit().putString("current", "${Puzzle.SIZES[pack]},$level|${b.encode()}").apply()
    }

    fun onAppPause() {
        if (drawing) { board?.touchUp(); drawing = false }
        fingerDown = false
        if (screen == Screen.PLAY) saveBoard()
    }

    fun resetProgress() {
        for (p in Puzzle.SIZES.indices) {
            stars[p].fill(0); unlocked[p] = 1
            saveProgress(p)
        }
        prefs.edit().remove("current").apply()
    }

    // ================= flow =================

    private fun openLevel(p: Int, l: Int) {
        pack = p; level = l
        val pz = Puzzle.generate(Puzzle.SIZES[p], l)
        val b = Board(pz)
        val cur = prefs.getString("current", "") ?: ""
        val head = "${Puzzle.SIZES[p]},$l|"
        if (cur.startsWith(head)) b.decode(cur.substring(head.length))
        board = b
        solvedAt = -1f
        // a saved board that is already solved was left while going for the bonus star
        fillMode = b.solved()
        joinTime.fill(-10f)
        hintColour = -1
        particles.clear()
        pending.clear()
        screen = Screen.PLAY
        layoutBoard()
    }

    private fun leaveLevel() {
        saveBoard()
        screen = Screen.LEVELS
        particles.clear()
        pending.clear()
    }

    private fun solved() {
        val b = board ?: return
        val got = if (b.allFilled()) 2 else 1
        solvedStars = got
        solvedAt = t
        flashT = t
        if (got > stars[pack][level]) stars[pack][level] = got
        if (level + 1 < Puzzle.LEVELS && unlocked[pack] < level + 2) unlocked[pack] = level + 2
        saveProgress(pack)
        prefs.edit().remove("current").apply()
        // chord built from the level's colours, rising
        for (c in 0 until b.puzzle.colours) pending.add(Pair(t + 0.08f * c, Sfx.NOTE0 + c))
        if (got == 2) pending.add(Pair(t + 0.08f * b.puzzle.colours + 0.15f, Sfx.SPARKLE))
        for (i in 0 until 6) fireworkAt(t + 0.25f + i * 0.3f)
    }

    // ================= update =================

    fun update(dt: Float) {
        t += dt
        if (pending.isNotEmpty()) {
            val it = pending.iterator()
            while (it.hasNext()) {
                val (at, id) = it.next()
                if (t >= at) {
                    if (id < 0) burst() else audio.play(id, if (id >= Sfx.NOTE0 && id < Sfx.TICK0) 0.8f else 1f)
                    it.remove()
                }
            }
        }
        val g = 900f * dp
        val itp = particles.iterator()
        while (itp.hasNext()) {
            val p = itp.next()
            p.life += dt
            if (p.life >= p.max) { itp.remove(); pool.add(p); continue }
            if (p.confetti) {
                p.vy += g * 0.25f * dt
                p.vx *= 1f - 1.5f * dt
                p.vy = min(p.vy, 160f * dp)
                p.spin += dt * 6f
            } else {
                p.vy += g * 0.2f * dt
                p.vx *= 1f - 2.2f * dt; p.vy *= 1f - 2.2f * dt
            }
            p.x += p.vx * dt; p.y += p.vy * dt
        }
    }

    private fun fireworkAt(at: Float) { pending.add(Pair(at, -1)) }

    private fun newParticle(): Particle = if (pool.isEmpty()) Particle() else pool.removeAt(pool.size - 1)

    private fun burst() {
        val b = board ?: return
        val cx = boardRect.left + boardRect.width() * (0.15f + rnd.nextFloat() * 0.7f)
        val cy = boardRect.top + boardRect.height() * (0.1f + rnd.nextFloat() * 0.6f)
        val col = colours()[rnd.nextInt(b.puzzle.colours)]
        val n = 36
        for (i in 0 until n) {
            val p = newParticle()
            val a = (i.toFloat() / n) * 6.2832f + rnd.nextFloat() * 0.2f
            val sp = (180f + rnd.nextFloat() * 220f) * dp
            p.x = cx; p.y = cy; p.vx = cos(a) * sp; p.vy = sin(a) * sp
            p.life = 0f; p.max = 0.9f + rnd.nextFloat() * 0.5f
            p.size = (2.5f + rnd.nextFloat() * 2f) * dp
            p.color = col; p.confetti = false
            particles.add(p)
        }
        for (i in 0 until 18) {
            val p = newParticle()
            p.x = rnd.nextFloat() * w; p.y = -10f * dp - rnd.nextFloat() * 60f * dp
            p.vx = (rnd.nextFloat() - 0.5f) * 120f * dp; p.vy = (40f + rnd.nextFloat() * 80f) * dp
            p.life = 0f; p.max = 3.5f
            p.size = (5f + rnd.nextFloat() * 4f) * dp
            p.color = colours()[rnd.nextInt(b.puzzle.colours)]
            p.confetti = true; p.spin = rnd.nextFloat() * 6f
            particles.add(p)
        }
    }

    // ================= layout =================

    fun setScreen(width: Int, height: Int, density: Float, top: Float, bottom: Float) {
        w = width.toFloat(); h = height.toFloat(); dp = density
        safeTop = top; safeBottom = bottom
        layout()
    }

    private fun layout() {
        val m = 16f * dp
        val top = safeTop + 12f * dp
        val bottomY = h - safeBottom - 16f * dp
        // pack screen
        gamesBtn.r.set(m, top, m + 120f * dp, top + 56f * dp)
        soundBtn.r.set(w - m - 56f * dp, top, w - m, top + 56f * dp)
        val gridTop = top + 196f * dp
        val gap = 14f * dp
        val tileW = (w - 2 * m - gap) / 2f
        val tileH = min(tileW * 1.05f, (bottomY - 150f * dp - gridTop - 2 * gap) / 3f)
        for (i in packBtns.indices) {
            val col = i % 2; val row = i / 2
            val x = m + col * (tileW + gap); val y = gridTop + row * (tileH + gap)
            packBtns[i].r.set(x, y, x + tileW, y + tileH)
        }
        val themesTop = gridTop + 3 * tileH + 2 * gap + 24f * dp
        themesBtn.r.set(w / 2f - 120f * dp, themesTop, w / 2f + 120f * dp, themesTop + 64f * dp)
        resetBtn.r.set(w - m - 150f * dp, bottomY - 40f * dp, w - m, bottomY)

        // level screen
        backBtn.r.set(m, top, m + 120f * dp, top + 56f * dp)
        val cols = 5
        val lg = 10f * dp
        val lw = (w - 2 * m - (cols - 1) * lg) / cols
        val rows = Puzzle.LEVELS / cols
        val lh = min(lw * 1.1f, (bottomY - (top + 110f * dp) - (rows - 1) * lg) / rows)
        val lTop = top + 110f * dp
        for (i in levelBtns.indices) {
            val x = m + (i % cols) * (lw + lg); val y = lTop + (i / cols) * (lh + lg)
            levelBtns[i].r.set(x, y, x + lw, y + lh)
        }

        // play screen bottom bar
        val barH = 92f * dp
        val bw = (w - 2 * m - 3 * 10f * dp) / 4f
        val btns = arrayOf(playBackBtn, undoBtn, restartBtn, hintBtn)
        for ((i, b) in btns.withIndex()) {
            val x = m + i * (bw + 10f * dp)
            b.r.set(x, bottomY - barH, x + bw, bottomY)
        }

        // solved overlay
        val cx = w / 2f
        val oy = h * 0.5f
        nextBtn.r.set(cx - 150f * dp, oy + 30f * dp, cx + 150f * dp, oy + 106f * dp)
        keepBtn.r.set(cx - 150f * dp, oy + 122f * dp, cx + 150f * dp, oy + 182f * dp)
        replayBtn.r.set(keepBtn.r)
        levelsBtn.r.set(cx - 150f * dp, oy + 198f * dp, cx + 150f * dp, oy + 258f * dp)

        // themes
        val thTop = top + 110f * dp
        val thH = 110f * dp
        for (i in themeBtns.indices) {
            val y = thTop + i * (thH + 16f * dp)
            themeBtns[i].r.set(m, y, w - m, y + thH)
        }

        // reset box
        noBtn.r.set(cx - 150f * dp, h / 2f + 20f * dp, cx - 8f * dp, h / 2f + 90f * dp)
        yesBtn.r.set(cx + 8f * dp, h / 2f + 20f * dp, cx + 150f * dp, h / 2f + 90f * dp)

        layoutBoard()
    }

    private fun layoutBoard() {
        val b = board ?: return
        val m = 12f * dp
        val top = safeTop + 150f * dp
        val bottom = playBackBtn.r.top - 20f * dp
        val side = min(w - 2 * m, bottom - top)
        val left = (w - side) / 2f
        val y = top + (bottom - top - side) / 2f
        boardRect.set(left, y, left + side, y + side)
        cell = side / b.n
    }

    private fun cellAt(x: Float, y: Float, clamp: Boolean): Int {
        val b = board ?: return -1
        var cx = ((x - boardRect.left) / cell).toInt()
        var cy = ((y - boardRect.top) / cell).toInt()
        if (x < boardRect.left) cx = -1
        if (y < boardRect.top) cy = -1
        if (clamp) {
            cx = cx.coerceIn(0, b.n - 1); cy = cy.coerceIn(0, b.n - 1)
        } else if (cx !in 0 until b.n || cy !in 0 until b.n) return -1
        return cy * b.n + cx
    }

    // ================= input =================

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (fingerId != -1) return
        fingerId = id
        fingerDown = true
        fingerX = x; fingerY = y
        if (confirmReset) {
            when {
                noBtn.hit(x, y) -> { press(noBtn); confirmReset = false }
                yesBtn.hit(x, y) -> { press(yesBtn); resetProgress(); confirmReset = false }
            }
            return
        }
        when (screen) {
            Screen.PACKS -> downPacks(x, y)
            Screen.LEVELS -> downLevels(x, y)
            Screen.THEMES -> downThemes(x, y)
            Screen.PLAY -> downPlay(x, y)
        }
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (id != fingerId) return
        fingerX = x; fingerY = y
        if (!drawing) return
        val b = board ?: return
        val cellIdx = cellAt(x, y, true)
        b.touchMove(cellIdx)
        afterBoardEvent(b)
    }

    fun pointerUp(id: Int) {
        if (id != fingerId) return
        fingerId = -1
        fingerDown = false
        if (drawing) {
            drawing = false
            board?.touchUp()
            saveBoard()
        }
    }

    fun cancelPointers() { pointerUp(fingerId) }

    private fun press(b: Btn) {
        pressed = b; pressedT = t
        audio.play(Sfx.CLICK, 0.6f)
    }

    private fun afterBoardEvent(b: Board) {
        if (b.stepsNow > 0 && b.active >= 0) audio.play(Sfx.TICK0 + b.active, 0.35f)
        if (b.blockedNow && t - lastBonk > 0.35f) { audio.play(Sfx.BONK, 0.5f); lastBonk = t }
        if (b.joinedNow >= 0) {
            joinTime[b.joinedNow] = t
            audio.play(Sfx.NOTE0 + b.joinedNow)
            if (isFinished(b)) {
                b.touchUp()
                drawing = false
                solved()
            }
        }
    }
    private var lastBonk = -10f

    private fun isFinished(b: Board) = b.solved() && (!fillMode || b.allFilled())

    private fun downPacks(x: Float, y: Float) {
        when {
            gamesBtn.hit(x, y, 8f * dp) -> { press(gamesBtn); onExit() }
            soundBtn.hit(x, y, 8f * dp) -> toggleSound()
            themesBtn.hit(x, y) -> { press(themesBtn); screen = Screen.THEMES }
            resetBtn.hit(x, y, 6f * dp) -> { press(resetBtn); confirmReset = true }
            else -> for ((i, b) in packBtns.withIndex()) if (b.hit(x, y)) {
                press(b); pack = i; screen = Screen.LEVELS; return
            }
        }
    }

    private fun downLevels(x: Float, y: Float) {
        if (backBtn.hit(x, y, 8f * dp)) { press(backBtn); screen = Screen.PACKS; return }
        if (soundBtn.hit(x, y, 8f * dp)) { toggleSound(); return }
        for ((i, b) in levelBtns.withIndex()) if (b.hit(x, y)) {
            if (i < unlocked[pack]) { press(b); openLevel(pack, i) } else audio.play(Sfx.BONK, 0.5f)
            return
        }
    }

    private fun downThemes(x: Float, y: Float) {
        if (backBtn.hit(x, y, 8f * dp)) { press(backBtn); screen = Screen.PACKS; return }
        for ((i, b) in themeBtns.withIndex()) if (b.hit(x, y)) {
            press(b); theme = i
            prefs.edit().putInt("theme", i).apply()
            for (c in 0 until 5) pending.add(Pair(t + 0.07f * c, Sfx.NOTE0 + c))
            return
        }
    }

    private fun downPlay(x: Float, y: Float) {
        val b = board ?: return
        if (soundBtn.hit(x, y, 8f * dp)) { toggleSound(); return }
        if (solvedAt >= 0f) {
            if (t - solvedAt < SOLVED_BOX_DELAY + 0.25f) return
            when {
                nextBtn.hit(x, y) && level + 1 < Puzzle.LEVELS -> { press(nextBtn); openLevel(pack, level + 1) }
                nextBtn.hit(x, y) -> { press(nextBtn); screen = Screen.LEVELS }
                keepBtn.hit(x, y) && solvedStars == 1 -> {
                    // keep the lines and let the player reroute them to cover every square
                    press(keepBtn); solvedAt = -1f; fillMode = true; particles.clear(); pending.clear()
                }
                replayBtn.hit(x, y) -> { press(replayBtn); prefs.edit().remove("current").apply(); openLevel(pack, level) }
                levelsBtn.hit(x, y) -> { press(levelsBtn); screen = Screen.LEVELS; particles.clear(); pending.clear() }
            }
            return
        }
        when {
            playBackBtn.hit(x, y) -> { press(playBackBtn); leaveLevel() }
            undoBtn.hit(x, y) -> { press(undoBtn); if (b.undo()) { audio.play(Sfx.WHOOSH, 0.6f); saveBoard() } }
            restartBtn.hit(x, y) -> { press(restartBtn); if (b.restart()) { audio.play(Sfx.WHOOSH); saveBoard() } }
            hintBtn.hit(x, y) -> {
                press(hintBtn)
                val c = b.hint()
                if (c >= 0) {
                    hintColour = c; hintUsedT = t
                    audio.play(Sfx.HINT)
                    joinTime[c] = t
                    if (isFinished(b)) solved() else saveBoard()
                }
            }
            else -> {
                // forgiving touch: just outside the board still picks the nearest edge square
                val pad = cell * 0.4f
                if (x < boardRect.left - pad || x > boardRect.right + pad || y < boardRect.top - pad || y > boardRect.bottom + pad) return
                if (b.touchDown(cellAt(x, y, true))) {
                    drawing = true
                    audio.play(Sfx.TICK0 + b.active, 0.5f)
                }
            }
        }
    }

    private fun toggleSound() {
        soundOn = !soundOn
        audio.enabled = soundOn
        prefs.edit().putBoolean("sound", soundOn).apply()
        if (soundOn) audio.play(Sfx.CLICK)
    }

    /** Back key. Returns false to let the Activity close (back to the game picker). */
    fun onBack(): Boolean {
        if (confirmReset) { confirmReset = false; return true }
        return when (screen) {
            Screen.PACKS -> false
            Screen.LEVELS, Screen.THEMES -> { screen = Screen.PACKS; true }
            Screen.PLAY -> {
                if (drawing) { board?.touchUp(); drawing = false }
                leaveLevel(); true
            }
        }
    }

    fun packStars(p: Int) = stars[p].sum()
    fun packSolved(p: Int) = stars[p].count { it > 0 }
}
