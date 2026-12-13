package com.totallyfreegames.glowmirrors

import android.content.SharedPreferences
import android.graphics.RectF
import kotlin.math.abs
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
        /** Seconds the celebrating board shows before the solved box comes up. */
        const val SOLVED_BOX_DELAY = 1.5f
        /** How long a mirror takes to turn; the beams update when it finishes. */
        const val TURN_TIME = 0.15f
        const val PACKS = 5
    }

    enum class Screen { PACKS, LEVELS, PLAY, STYLE }

    var onExit: () -> Unit = {}

    // ---- screen size ----
    var w = 1f; var h = 1f; var dp = 1f
    var safeL = 0f; var safeR = 0f

    var screen = Screen.PACKS
    var t = 0f

    // ---- progress and settings ----
    /** stars[pack][level], 0..3. */
    val stars = Array(PACKS) { IntArray(Levels.PER_PACK) }
    /** How many levels of each pack are open (at least 1). */
    val unlocked = IntArray(PACKS) { 1 }
    var theme = 0
    var beam = 0
    var soundOn = true

    // ---- current level ----
    var pack = 0
    var level = 0
    var lv: Level? = null
    var solve: Solver.Result? = null
    var tracer: Tracer? = null
    var rot = IntArray(0)
    /** Drawn mirror angle per cell (degrees) and where it's turning to. */
    var ang = FloatArray(0)
    private var tgt = FloatArray(0)
    var taps = 0
    private val undo = ArrayList<Int>()
    private var dirty = false
    private var retraceAt = 0f
    /** When each crystal lit up (-1 = not lit), and when each cell was last poked. */
    var litAt = FloatArray(0)
    var pokeAt = FloatArray(0)
    private var wasLit = BooleanArray(0)
    private var wasWrong = BooleanArray(0)
    /** When the level was solved (-1 = not solved). The box shows a moment later. */
    var solvedAt = -1f
    var solvedStars = 0
    var hintCell = -1
    var hintAt = -10f
    private var hintTarget = -1

    var confirmReset = false

    var pressed: Btn? = null
    var pressedT = 0f
    private var fingerId = -1

    val particles = ArrayList<Particle>()
    private val pool = ArrayList<Particle>()
    /** Sounds (id >= 0) or firework bursts (-1) waiting for their time. */
    private val pending = ArrayList<Pair<Float, Int>>()
    private val rnd = java.util.Random()
    private val solveCache = HashMap<Int, Solver.Result>()

    // ---- layout ----
    val boardBox = RectF()
    val boardRect = RectF()
    var cell = 1f
    val solvedBox = RectF()

    val gamesBtn = Btn(1, "Games")
    val soundBtn = Btn(2)
    val styleBtn = Btn(3, "Style")
    val resetBtn = Btn(4, "Reset progress")
    val packBtns = Array(PACKS) { Btn(10 + it) }
    val backBtn = Btn(20, "Back")
    val levelBtns = Array(Levels.PER_PACK) { Btn(30 + it) }
    val playBackBtn = Btn(60, "Back")
    val undoBtn = Btn(61, "Undo")
    val restartBtn = Btn(62, "Restart")
    val hintBtn = Btn(63, "Hint")
    val playSoundBtn = Btn(64)
    val nextBtn = Btn(70, "Next level")
    val againBtn = Btn(71, "Try again")
    val levelsBtn = Btn(72, "Levels")
    val beamBtns = Array(Palette.BEAMS.size) { Btn(80 + it) }
    val themeBtns = Array(Palette.THEMES.size) { Btn(90 + it) }
    val noBtn = Btn(100, "No, keep it")
    val yesBtn = Btn(101, "Yes, reset")

    init { load() }

    // ================= saving =================

    private fun load() {
        for (p in 0 until PACKS) {
            val s = prefs.getString("stars_$p", "") ?: ""
            for (i in 0 until Levels.PER_PACK) stars[p][i] = (s.getOrNull(i)?.digitToIntOrNull() ?: 0).coerceIn(0, 3)
            unlocked[p] = prefs.getInt("open_$p", 1).coerceIn(1, Levels.PER_PACK)
        }
        soundOn = prefs.getBoolean("sound", true)
        audio.enabled = soundOn
        // the chosen style stays chosen even after a reset locks it again
        theme = prefs.getInt("theme", 0).coerceIn(0, Palette.THEMES.size - 1)
        beam = prefs.getInt("beam", 0).coerceIn(0, Palette.BEAMS.size - 1)
    }

    private fun saveProgress(p: Int) {
        prefs.edit()
            .putString("stars_$p", stars[p].joinToString(""))
            .putInt("open_$p", unlocked[p])
            .apply()
    }

    /** Remembers the mirror positions, taps and undo list so coming back resumes the level. */
    private fun saveBoard() {
        val l = lv ?: return
        if (solvedAt >= 0f) return
        val rots = l.turnables.joinToString("") { rot[it].toString() }
        prefs.edit().putString("current", "$pack,$level|$taps|$rots|${undo.joinToString(",")}").apply()
    }

    private fun restoreBoard(l: Level) {
        val cur = prefs.getString("current", "") ?: ""
        val parts = cur.split("|")
        if (parts.size != 4 || parts[0] != "$pack,$level") return
        val rots = parts[2]
        if (rots.length != l.turnables.size) return
        val saved = IntArray(rots.length) { rots[it].digitToIntOrNull() ?: -1 }
        for ((k, c) in l.turnables.withIndex()) {
            val r = saved[k]
            val ok = if (l.cells[c]!!.kind == Kind.SPLITTER) r == 1 || r == 3 else r in 0..3
            if (!ok) return
        }
        for ((k, c) in l.turnables.withIndex()) rot[c] = saved[k]
        taps = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
        undo.clear()
        if (parts[3].isNotEmpty()) for (s in parts[3].split(",")) {
            val c = s.toIntOrNull() ?: continue
            if (c in l.cells.indices && l.cells[c]?.turnable == true) undo.add(c)
        }
    }

    fun onAppPause() {
        if (screen == Screen.PLAY) saveBoard()
        audio.setMusic(false)
    }

    fun resetProgress() {
        for (p in 0 until PACKS) {
            stars[p].fill(0); unlocked[p] = 1
            saveProgress(p)
        }
        prefs.edit().remove("current").apply()
    }

    fun totalStars() = stars.sumOf { it.sum() }
    fun packStars(p: Int) = stars[p].sum()

    // ================= flow =================

    fun par(): Int = solve?.par ?: 0

    /** The beam style to draw: the chosen one, or plain white on boards that use puzzle colours. */
    fun beamStyle(): BeamStyle = if (lv?.colourful == true) Palette.BEAMS[0] else Palette.BEAMS[beam]

    private fun openLevel(p: Int, l: Int) {
        pack = p; level = l
        val L = Levels.get(p, l)
        lv = L
        solve = solveCache.getOrPut(p * 100 + l) { Solver.solve(L) }
        tracer = Tracer(L)
        val n = L.cells.size
        rot = L.startRot()
        taps = 0; undo.clear()
        restoreBoard(L)
        ang = FloatArray(n) { angleOf(L, it, rot[it]) }
        tgt = ang.copyOf()
        litAt = FloatArray(n) { -1f }
        pokeAt = FloatArray(n) { -10f }
        val tr = tracer!!
        tr.trace(rot)
        wasLit = tr.lit.copyOf(); wasWrong = tr.wrong.copyOf()
        for (i in 0 until n) if (tr.lit[i]) litAt[i] = t - 10f
        dirty = false
        solvedAt = -1f
        hintCell = -1
        particles.clear(); pending.clear()
        screen = Screen.PLAY
        layoutBoard()
    }

    private fun angleOf(l: Level, cell: Int, r: Int) =
        if (l.cells[cell]?.kind == Kind.MIRROR || l.cells[cell]?.kind == Kind.SPLITTER) r * 45f else 0f

    private fun leaveLevel() {
        saveBoard()
        screen = Screen.LEVELS
        particles.clear(); pending.clear()
    }

    /** Traces the beams again; plays a note for each crystal that just lit up. */
    private fun retrace() {
        val l = lv ?: return
        val tr = tracer ?: return
        val done = tr.trace(rot)
        var k = 0
        var puzzled = false
        for (c in l.crystals) {
            if (tr.lit[c] && !wasLit[c]) {
                litAt[c] = t
                pending.add(Pair(t + 0.07f * k, Sfx.NOTE0 + l.cells[c]!!.colour)); k++
            }
            if (!tr.lit[c]) litAt[c] = -1f
            if (tr.wrong[c] && !wasWrong[c]) puzzled = true
        }
        if (puzzled) audio.play(Sfx.PUZZLED, 0.7f)
        tr.lit.copyInto(wasLit); tr.wrong.copyInto(wasWrong)
        if (done && solvedAt < 0f) solved()
    }

    private fun solved() {
        val l = lv ?: return
        val got = Solver.stars(taps, par())
        solvedStars = got
        solvedAt = t
        if (got > stars[pack][level]) stars[pack][level] = got
        if (level + 1 < Levels.PER_PACK && unlocked[pack] < level + 2) unlocked[pack] = level + 2
        saveProgress(pack)
        prefs.edit().remove("current").apply()
        hintCell = -1
        // a little tune from the crystals' notes, then a chord
        val notes = l.crystals.map { l.cells[it]!!.colour }
        var at = t + 0.35f
        for (c in notes) { pending.add(Pair(at, Sfx.NOTE0 + c)); at += 0.16f }
        for (c in notes.distinct()) pending.add(Pair(at + 0.1f, Sfx.NOTE0 + c))
        if (got == 3) pending.add(Pair(at + 0.4f, Sfx.SPARKLE))
        for (i in 0 until 5) pending.add(Pair(t + 0.3f + i * 0.3f, -1))
    }

    private fun tapCell(cell: Int) {
        val l = lv ?: return
        val p = l.cells[cell] ?: return
        if (p.turnable) {
            rot[cell] = l.next(cell, rot[cell])
            tgt[cell] += if (p.kind == Kind.SPLITTER) 90f else 45f
            taps++
            undo.add(cell)
            dirty = true; retraceAt = t + TURN_TIME
            audio.play(Sfx.TINK, 0.8f)
            if (cell == hintCell && rot[cell] == hintTarget) hintCell = -1
            saveBoard()
        } else {
            pokeAt[cell] = t
            when (p.kind) {
                Kind.CRYSTAL -> audio.play(Sfx.NOTE0 + p.colour, 0.6f)
                Kind.MIRROR, Kind.SPLITTER, Kind.LASER -> audio.play(Sfx.BONK, 0.5f)
                else -> {}
            }
        }
    }

    private fun undoTap() {
        val l = lv ?: return
        if (undo.isEmpty()) { audio.play(Sfx.BONK, 0.4f); return }
        val cell = undo.removeAt(undo.size - 1)
        rot[cell] = l.prev(cell, rot[cell])
        tgt[cell] -= if (l.cells[cell]!!.kind == Kind.SPLITTER) 90f else 45f
        taps = (taps - 1).coerceAtLeast(0)
        dirty = true; retraceAt = t + TURN_TIME
        audio.play(Sfx.WHOOSH, 0.6f)
        saveBoard()
    }

    private fun restart() {
        val l = lv ?: return
        val start = l.startRot()
        for (c in l.turnables) {
            rot[c] = start[c]
            // turn back the short way round to the start position
            val period = if (l.cells[c]!!.kind == Kind.SPLITTER) 180f else 360f
            val want = start[c] * 45f
            var diff = (tgt[c] - want) % period
            if (diff < 0f) diff += period
            if (diff > period / 2f) diff -= period
            tgt[c] -= diff
        }
        taps = 0; undo.clear()
        hintCell = -1
        dirty = true; retraceAt = t + TURN_TIME
        audio.play(Sfx.WHOOSH)
        saveBoard()
    }

    private fun hint() {
        val l = lv ?: return
        val s = solve ?: return
        val tr = tracer ?: return
        val idx = Solver.nearest(l, s, rot)
        if (idx < 0) return
        val sol = s.solutions[idx]
        // prefer a wrong mirror that a beam already reaches
        var pick = -1; var pickTarget = -1
        for ((k, c) in l.turnables.withIndex()) {
            if (rot[c] == sol[k]) continue
            if (pick < 0) { pick = c; pickTarget = sol[k] }
            if (beamTouches(l, tr, c)) { pick = c; pickTarget = sol[k]; break }
        }
        if (pick < 0) return
        hintCell = pick; hintTarget = pickTarget; hintAt = t
        audio.play(Sfx.HINT)
    }

    private fun beamTouches(l: Level, tr: Tracer, cell: Int): Boolean {
        val cx = 2 * (cell % l.w) + 1; val cy = 2 * (cell / l.w) + 1
        for (k in 0 until tr.segCount) {
            val o = k * 5
            val x0 = tr.segs[o]; val y0 = tr.segs[o + 1]; val x1 = tr.segs[o + 2]; val y1 = tr.segs[o + 3]
            if (x0 == x1 && x0 == cx && cy in min(y0, y1)..maxOf(y0, y1)) return true
            if (y0 == y1 && y0 == cy && cx in min(x0, x1)..maxOf(x0, x1)) return true
        }
        return false
    }

    // ================= update =================

    fun update(dt: Float) {
        t += dt
        audio.setMusic(screen == Screen.PLAY)
        // mirrors turn smoothly towards where they're going; several quick taps turn faster
        var settled = true
        for (i in ang.indices) {
            val d = tgt[i] - ang[i]
            if (d == 0f) continue
            val step = maxOf(45f, abs(d)) / TURN_TIME * dt
            if (abs(d) <= step) ang[i] = tgt[i] else { ang[i] += step * Math.signum(d); settled = false }
        }
        // the beams move once every mirror has finished turning
        if (dirty && t >= retraceAt && settled) { dirty = false; retrace() }
        if (pending.isNotEmpty()) {
            val it = pending.iterator()
            while (it.hasNext()) {
                val (at, id) = it.next()
                if (t >= at) {
                    if (id < 0) burst() else audio.play(id, if (id < Sfx.TINK) 0.8f else 1f)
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

    private fun newParticle(): Particle = if (pool.isEmpty()) Particle() else pool.removeAt(pool.size - 1)

    private fun burst() {
        val l = lv ?: return
        val cx = boardRect.left + boardRect.width() * (0.15f + rnd.nextFloat() * 0.7f)
        val cy = boardRect.top + boardRect.height() * (0.1f + rnd.nextFloat() * 0.6f)
        val colours = l.crystals.map { Palette.beam(l.cells[it]!!.colour, beamStyle(), t) }
        val col = colours[rnd.nextInt(colours.size)]
        val n = 36
        for (i in 0 until n) {
            val p = newParticle()
            val a = (i.toFloat() / n) * 6.2832f + rnd.nextFloat() * 0.2f
            val sp = (160f + rnd.nextFloat() * 200f) * dp
            p.x = cx; p.y = cy; p.vx = cos(a) * sp; p.vy = sin(a) * sp
            p.life = 0f; p.max = 0.9f + rnd.nextFloat() * 0.5f
            p.size = (2.5f + rnd.nextFloat() * 2f) * dp
            p.color = col; p.confetti = false
            particles.add(p)
        }
        for (i in 0 until 16) {
            val p = newParticle()
            p.x = rnd.nextFloat() * w; p.y = -10f * dp - rnd.nextFloat() * 60f * dp
            p.vx = (rnd.nextFloat() - 0.5f) * 120f * dp; p.vy = (40f + rnd.nextFloat() * 80f) * dp
            p.life = 0f; p.max = 3f
            p.size = (5f + rnd.nextFloat() * 4f) * dp
            p.color = Palette.PUZZLE[1 + rnd.nextInt(5)]
            p.confetti = true; p.spin = rnd.nextFloat() * 6f
            particles.add(p)
        }
    }

    // ================= layout =================

    fun setScreen(width: Int, height: Int, density: Float, left: Float, right: Float) {
        w = width.toFloat(); h = height.toFloat(); dp = density
        safeL = left; safeR = right
        layout()
    }

    private fun layout() {
        val m = 14f * dp
        val L = safeL + m; val R = w - safeR - m
        val T = 10f * dp; val B = h - 10f * dp
        val cx = w / 2f

        // pack picker
        gamesBtn.r.set(L, T, L + 120f * dp, T + 52f * dp)
        soundBtn.r.set(R - 52f * dp, T, R, T + 52f * dp)
        val gap = 12f * dp
        val tileTop = T + 82f * dp
        val tileBottom = B - 66f * dp
        val tileW = (R - L - 4 * gap) / PACKS
        for (i in packBtns.indices) {
            val x = L + i * (tileW + gap)
            packBtns[i].r.set(x, tileTop, x + tileW, tileBottom)
        }
        styleBtn.r.set(cx - 110f * dp, B - 54f * dp, cx + 110f * dp, B)
        resetBtn.r.set(R - 150f * dp, B - 36f * dp, R, B)

        // level picker: 5 x 3
        backBtn.r.set(L, T, L + 120f * dp, T + 52f * dp)
        val lTop = T + 68f * dp
        val lh = (B - lTop - 2 * gap) / 3f
        val lw = min((R - L - 4 * gap) / 5f, lh * 1.7f)
        val lLeft = cx - (5 * lw + 4 * gap) / 2f
        for (i in levelBtns.indices) {
            val x = lLeft + (i % 5) * (lw + gap); val y = lTop + (i / 5) * (lh + gap)
            levelBtns[i].r.set(x, y, x + lw, y + lh)
        }

        // style screen
        val bTop = T + 96f * dp
        val bw = (R - L - 5 * gap) / 6f
        for (i in beamBtns.indices) {
            val x = L + i * (bw + gap)
            beamBtns[i].r.set(x, bTop, x + bw, bTop + 92f * dp)
        }
        val thTop = bTop + 92f * dp + 44f * dp
        val tw = (R - L - 3 * gap) / 4f
        for (i in themeBtns.indices) {
            val x = L + i * (tw + gap)
            themeBtns[i].r.set(x, thTop, x + tw, B)
        }

        // play screen: buttons down the right side
        val colW = 108f * dp
        val colX = R - colW
        val bh = (B - T - 3 * 10f * dp) / 4f
        for ((i, b) in arrayOf(playBackBtn, undoBtn, restartBtn, hintBtn).withIndex()) {
            val y = T + i * (bh + 10f * dp)
            b.r.set(colX, y, R, y + bh)
        }
        playSoundBtn.r.set(L, T, L + 44f * dp, T + 44f * dp)
        boardBox.set(L, T + 52f * dp, colX - 14f * dp, B)

        // solved box
        val bx = min(270f * dp, (w - safeL - safeR) / 2f - 10f * dp)
        val by = min(160f * dp, h / 2f - 8f * dp)
        solvedBox.set(cx - bx, h / 2f - by, cx + bx, h / 2f + by)
        val rowTop = solvedBox.bottom - 84f * dp
        val bwid = (solvedBox.width() - 4 * 14f * dp) / 3f
        val row = arrayOf(levelsBtn, againBtn, nextBtn)
        for ((i, b) in row.withIndex()) {
            val x = solvedBox.left + 14f * dp + i * (bwid + 14f * dp)
            b.r.set(x, rowTop, x + bwid, solvedBox.bottom - 18f * dp)
        }

        // reset box
        noBtn.r.set(cx - 160f * dp, h / 2f + 30f * dp, cx - 8f * dp, h / 2f + 96f * dp)
        yesBtn.r.set(cx + 8f * dp, h / 2f + 30f * dp, cx + 160f * dp, h / 2f + 96f * dp)

        layoutBoard()
    }

    private fun layoutBoard() {
        val l = lv ?: return
        BoardArt.fit(boardRect, boardBox, l.w, l.h)
        cell = boardRect.width() / l.w
    }

    // ================= input =================

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (fingerId != -1) return
        fingerId = id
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
            Screen.STYLE -> downStyle(x, y)
            Screen.PLAY -> downPlay(x, y)
        }
    }

    fun pointerUp(id: Int) { if (id == fingerId) fingerId = -1 }

    fun cancelPointers() { fingerId = -1 }

    private fun press(b: Btn) {
        pressed = b; pressedT = t
        audio.play(Sfx.CLICK, 0.6f)
    }

    private fun downPacks(x: Float, y: Float) {
        when {
            gamesBtn.hit(x, y, 8f * dp) -> { press(gamesBtn); onExit() }
            soundBtn.hit(x, y, 8f * dp) -> toggleSound()
            styleBtn.hit(x, y) -> { press(styleBtn); screen = Screen.STYLE }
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

    private fun downStyle(x: Float, y: Float) {
        if (backBtn.hit(x, y, 8f * dp)) { press(backBtn); screen = Screen.PACKS; return }
        val have = totalStars()
        for ((i, b) in beamBtns.withIndex()) if (b.hit(x, y)) {
            if (Palette.BEAMS[i].cost > have && i != beam) { audio.play(Sfx.BONK, 0.5f); return }
            press(b); beam = i
            prefs.edit().putInt("beam", i).apply()
            audio.play(Sfx.SPARKLE, 0.6f)
            return
        }
        for ((i, b) in themeBtns.withIndex()) if (b.hit(x, y)) {
            if (Palette.THEMES[i].cost > have && i != theme) { audio.play(Sfx.BONK, 0.5f); return }
            press(b); theme = i
            prefs.edit().putInt("theme", i).apply()
            for (c in 1..5) pending.add(Pair(t + 0.07f * c, Sfx.NOTE0 + c))
            return
        }
    }

    private fun downPlay(x: Float, y: Float) {
        val l = lv ?: return
        if (playSoundBtn.hit(x, y, 8f * dp)) { toggleSound(); return }
        if (solvedAt >= 0f) {
            if (t - solvedAt < SOLVED_BOX_DELAY + 0.25f) return
            when {
                nextBtn.hit(x, y) && level + 1 < Levels.PER_PACK -> { press(nextBtn); openLevel(pack, level + 1) }
                nextBtn.hit(x, y) -> { press(nextBtn); screen = Screen.LEVELS; particles.clear(); pending.clear() }
                againBtn.hit(x, y) -> { press(againBtn); prefs.edit().remove("current").apply(); openLevel(pack, level) }
                levelsBtn.hit(x, y) -> { press(levelsBtn); screen = Screen.LEVELS; particles.clear(); pending.clear() }
            }
            return
        }
        when {
            playBackBtn.hit(x, y) -> { press(playBackBtn); leaveLevel() }
            undoBtn.hit(x, y) -> { press(undoBtn); undoTap() }
            restartBtn.hit(x, y) -> { press(restartBtn); restart() }
            hintBtn.hit(x, y) -> { press(hintBtn); hint() }
            else -> {
                if (x < boardRect.left || x >= boardRect.right || y < boardRect.top || y >= boardRect.bottom) return
                val cx = ((x - boardRect.left) / cell).toInt().coerceIn(0, l.w - 1)
                val cy = ((y - boardRect.top) / cell).toInt().coerceIn(0, l.h - 1)
                tapCell(cy * l.w + cx)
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
            Screen.LEVELS, Screen.STYLE -> { screen = Screen.PACKS; true }
            Screen.PLAY -> { leaveLevel(); true }
        }
    }
}
