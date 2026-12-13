package com.totallyfreegames.glowmirrors

/**
 * The puzzle rules, in plain Kotlin (no Android), so the unit test can run the solver.
 *
 * Directions: 0 up, 1 right, 2 down, 3 left.
 * Colours: 0 white, 1 red, 2 green, 3 blue, 4 yellow, 5 purple.
 * Mirror positions (45° clockwise per tap): 0 `|`, 1 `/`, 2 `—`, 3 `\`. Splitters are only ever 1 or 3.
 */
object Dir {
    val DX = intArrayOf(0, 1, 0, -1)
    val DY = intArrayOf(-1, 0, 1, 0)
    /** Bounce off `/`: right→up, up→right, left→down, down→left. */
    val SLASH = intArrayOf(1, 0, 3, 2)
    /** Bounce off `\`: right→down, down→right, up→left, left→up. */
    val BACK = intArrayOf(3, 2, 1, 0)
}

const val COLOURS = 6

enum class Kind { WALL, LASER, MIRROR, SPLITTER, CRYSTAL, FILTER, PORTAL }

/**
 * One square's piece. [dir] is a laser's direction, [colour] a laser/crystal/filter colour,
 * [pair] a portal's pair number, [start] a mirror or splitter's starting position.
 */
class Piece(
    val kind: Kind,
    val dir: Int = 0,
    val colour: Int = 0,
    val pair: Int = 0,
    val turnable: Boolean = false,
    val start: Int = 0,
)

class Level(val pack: Int, val index: Int, val w: Int, val h: Int, val cells: Array<Piece?>) {
    /** Cells holding a mirror or splitter the player can turn, in reading order. */
    val turnables: IntArray = cells.indices.filter { cells[it]?.turnable == true }.toIntArray()
    val crystals: IntArray = cells.indices.filter { cells[it]?.kind == Kind.CRYSTAL }.toIntArray()
    val lasers: IntArray = cells.indices.filter { cells[it]?.kind == Kind.LASER }.toIntArray()
    /** For a portal cell, the cell of its partner; -1 elsewhere. */
    val partner = IntArray(cells.size) { -1 }

    init {
        for (i in cells.indices) {
            val p = cells[i] ?: continue
            if (p.kind != Kind.PORTAL) continue
            for (j in cells.indices) {
                val q = cells[j]
                if (j != i && q != null && q.kind == Kind.PORTAL && q.pair == p.pair) partner[i] = j
            }
        }
    }

    /**
     * True if any laser, crystal or filter has a colour. On such boards white beams are always
     * drawn white, so a chosen beam colour can't be mistaken for a puzzle colour.
     */
    val colourful: Boolean = cells.any { it != null && it.colour != 0 &&
        (it.kind == Kind.LASER || it.kind == Kind.CRYSTAL || it.kind == Kind.FILTER) }

    /** Every cell's starting position (mirrors and splitters; 0 elsewhere). */
    fun startRot() = IntArray(cells.size) { cells[it]?.start ?: 0 }

    /** The position a turnable piece goes to after one tap. */
    fun next(cell: Int, r: Int) = if (cells[cell]?.kind == Kind.SPLITTER) (if (r == 1) 3 else 1) else (r + 1) % 4
    fun prev(cell: Int, r: Int) = if (cells[cell]?.kind == Kind.SPLITTER) (if (r == 1) 3 else 1) else (r + 3) % 4

    /** Taps needed to turn a piece from position [a] to [b]. */
    fun taps(cell: Int, a: Int, b: Int) =
        if (cells[cell]?.kind == Kind.SPLITTER) (if (a == b) 0 else 1) else (b - a + 4) % 4

    companion object {
        /**
         * Reads a level map: rows of space-separated two-character tokens.
         * `..` empty, `##` wall, `>w` `<r` `^g` `vb` laser (direction + colour letter),
         * `m/` turnable mirror (position `|` `/` `-` `\`), `f/` fixed mirror,
         * `s/` turnable splitter, `S/` fixed splitter, `cw` crystal, `tr` colour filter, `p1` portal pair.
         * Colour letters: w r g b y p.
         */
        fun parse(pack: Int, index: Int, map: String): Level {
            val rows = map.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
                .map { it.split(Regex("\\s+")) }
            val h = rows.size
            val w = rows[0].size
            require(rows.all { it.size == w }) { "level ${pack + 1}-${index + 1}: rows differ in length" }
            val cells = arrayOfNulls<Piece>(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                cells[y * w + x] = token(rows[y][x], pack, index)
            }
            return Level(pack, index, w, h, cells)
        }

        private fun colourOf(ch: Char) = "wrgbyp".indexOf(ch).also { require(it >= 0) { "bad colour $ch" } }
        private fun posOf(ch: Char) = "|/-\\".indexOf(ch).also { require(it >= 0) { "bad mirror position $ch" } }

        private fun token(t: String, pack: Int, index: Int): Piece? {
            require(t.length == 2) { "level ${pack + 1}-${index + 1}: bad token '$t'" }
            val a = t[0]; val b = t[1]
            return when (a) {
                '.' -> null
                '#' -> Piece(Kind.WALL)
                '^' -> Piece(Kind.LASER, dir = 0, colour = colourOf(b))
                '>' -> Piece(Kind.LASER, dir = 1, colour = colourOf(b))
                'v' -> Piece(Kind.LASER, dir = 2, colour = colourOf(b))
                '<' -> Piece(Kind.LASER, dir = 3, colour = colourOf(b))
                'm' -> Piece(Kind.MIRROR, turnable = true, start = posOf(b))
                'f' -> Piece(Kind.MIRROR, turnable = false, start = posOf(b))
                's' -> Piece(Kind.SPLITTER, turnable = true, start = posOf(b).also { require(it == 1 || it == 3) })
                'S' -> Piece(Kind.SPLITTER, turnable = false, start = posOf(b).also { require(it == 1 || it == 3) })
                'c' -> Piece(Kind.CRYSTAL, colour = colourOf(b))
                't' -> Piece(Kind.FILTER, colour = colourOf(b))
                'p' -> Piece(Kind.PORTAL, pair = b.digitToInt())
                else -> error("level ${pack + 1}-${index + 1}: bad token '$t'")
            }
        }
    }
}

/**
 * Follows every beam on a board. Points are in half-cell units: a cell's centre is
 * (2x+1, 2y+1) and its edges are the even numbers in between.
 */
class Tracer(private val lv: Level) {
    val lit = BooleanArray(lv.cells.size)
    /** Crystals hit only by a beam of the wrong colour. */
    val wrong = BooleanArray(lv.cells.size)
    private val seen = BooleanArray(lv.cells.size * 4 * COLOURS)

    /** Beam segments: x0, y0, x1, y1, colour (5 ints each). */
    var segs = IntArray(5 * 64); private set
    var segCount = 0; private set
    /** Where a beam stopped against a face-on mirror: x, y (2 ints each, half-cell units). */
    var sparks = IntArray(2 * 16); private set
    var sparkCount = 0; private set

    private var stack = IntArray(6 * 32)
    private var record = false

    /** Traces the board with mirrors at [rot]. Returns true if every crystal is lit. */
    fun trace(rot: IntArray, record: Boolean = true): Boolean {
        this.record = record
        lit.fill(false); wrong.fill(false); seen.fill(false)
        segCount = 0; sparkCount = 0
        var sp = 0
        val w = lv.w; val h = lv.h
        val dx = Dir.DX; val dy = Dir.DY
        for (li in lv.lasers) {
            val p = lv.cells[li]!!
            val x = li % w; val y = li / w
            sp = push(sp, 2 * x + 1, 2 * y + 1, x + dx[p.dir], y + dy[p.dir], p.dir, p.colour)
        }
        while (sp > 0) {
            sp -= 6
            var sx = stack[sp]; var sy = stack[sp + 1]
            var x = stack[sp + 2]; var y = stack[sp + 3]
            var d = stack[sp + 4]; var col = stack[sp + 5]
            while (true) {
                if (x < 0 || y < 0 || x >= w || y >= h) {
                    seg(sx, sy, 2 * x + 1 - dx[d], 2 * y + 1 - dy[d], col); break
                }
                val i = y * w + x
                val cx = 2 * x + 1; val cy = 2 * y + 1
                val key = (i * 4 + d) * COLOURS + col
                if (seen[key]) { seg(sx, sy, cx, cy, col); break }
                seen[key] = true
                val p = lv.cells[i]
                if (p != null) {
                    var stop = false
                    when (p.kind) {
                        Kind.WALL, Kind.LASER -> { seg(sx, sy, cx - dx[d], cy - dy[d], col); stop = true }
                        Kind.CRYSTAL -> {
                            seg(sx, sy, cx, cy, col)
                            if (p.colour == 0 || p.colour == col) lit[i] = true else wrong[i] = true
                            stop = true
                        }
                        Kind.FILTER -> if (col != p.colour) {
                            seg(sx, sy, cx, cy, col); sx = cx; sy = cy; col = p.colour
                        }
                        Kind.PORTAL -> {
                            val q = lv.partner[i]
                            if (q >= 0) {
                                seg(sx, sy, cx, cy, col)
                                x = q % w; y = q / w
                                sx = 2 * x + 1; sy = 2 * y + 1
                            }
                        }
                        Kind.MIRROR -> when (rot[i]) {
                            1, 3 -> {
                                seg(sx, sy, cx, cy, col)
                                d = if (rot[i] == 1) Dir.SLASH[d] else Dir.BACK[d]
                                sx = cx; sy = cy
                            }
                            0 -> if (d == 1 || d == 3) { seg(sx, sy, cx, cy, col); spark(cx, cy); stop = true }
                            else -> if (d == 0 || d == 2) { seg(sx, sy, cx, cy, col); spark(cx, cy); stop = true }
                        }
                        Kind.SPLITTER -> {
                            seg(sx, sy, cx, cy, col)
                            val nd = if (rot[i] == 1) Dir.SLASH[d] else Dir.BACK[d]
                            sp = push(sp, cx, cy, x + dx[nd], y + dy[nd], nd, col)
                            sx = cx; sy = cy
                        }
                    }
                    if (stop) break
                }
                x += dx[d]; y += dy[d]
            }
        }
        for (c in lv.crystals) if (!lit[c]) return false
        return true
    }

    private fun push(sp: Int, sx: Int, sy: Int, x: Int, y: Int, d: Int, col: Int): Int {
        if (sp + 6 > stack.size) stack = stack.copyOf(stack.size * 2)
        stack[sp] = sx; stack[sp + 1] = sy; stack[sp + 2] = x; stack[sp + 3] = y
        stack[sp + 4] = d; stack[sp + 5] = col
        return sp + 6
    }

    private fun seg(x0: Int, y0: Int, x1: Int, y1: Int, col: Int) {
        if (!record || (x0 == x1 && y0 == y1)) return
        if (segCount * 5 + 5 > segs.size) segs = segs.copyOf(segs.size * 2)
        val k = segCount * 5
        segs[k] = x0; segs[k + 1] = y0; segs[k + 2] = x1; segs[k + 3] = y1; segs[k + 4] = col
        segCount++
    }

    private fun spark(x: Int, y: Int) {
        if (!record) return
        if (sparkCount * 2 + 2 > sparks.size) sparks = sparks.copyOf(sparks.size * 2)
        sparks[sparkCount * 2] = x; sparks[sparkCount * 2 + 1] = y
        sparkCount++
    }
}

/** Tries every position of every turnable piece and keeps the ones that light every crystal. */
object Solver {
    /** [solutions] are positions for [Level.turnables], in order; [par] is the fewest taps from the start. */
    class Result(val solutions: List<IntArray>, val par: Int, val combos: Int)

    private const val MAX_KEEP = 4000

    fun solve(lv: Level): Result {
        val tr = Tracer(lv)
        val rot = lv.startRot()
        val turn = lv.turnables
        val n = turn.size
        val opts = Array(n) { if (lv.cells[turn[it]]!!.kind == Kind.SPLITTER) intArrayOf(1, 3) else intArrayOf(0, 1, 2, 3) }
        val idx = IntArray(n)
        val sols = ArrayList<IntArray>()
        var par = Int.MAX_VALUE
        var combos = 0
        while (true) {
            for (k in 0 until n) rot[turn[k]] = opts[k][idx[k]]
            combos++
            if (tr.trace(rot, record = false)) {
                val s = IntArray(n) { rot[turn[it]] }
                var cost = 0
                for (k in 0 until n) cost += lv.taps(turn[k], lv.cells[turn[k]]!!.start, s[k])
                if (cost < par) par = cost
                if (sols.size < MAX_KEEP) sols.add(s)
            }
            var k = 0
            while (k < n) {
                idx[k]++
                if (idx[k] < opts[k].size) break
                idx[k] = 0; k++
            }
            if (k == n) break
        }
        return Result(sols, if (sols.isEmpty()) -1 else par, combos)
    }

    /** The solution needing fewest taps from [rot]; returns its index in [r.solutions] or -1. */
    fun nearest(lv: Level, r: Result, rot: IntArray): Int {
        var best = -1; var bestCost = Int.MAX_VALUE
        for ((si, s) in r.solutions.withIndex()) {
            var cost = 0
            for (k in s.indices) cost += lv.taps(lv.turnables[k], rot[lv.turnables[k]], s[k])
            if (cost < bestCost) { bestCost = cost; best = si }
        }
        return best
    }

    /** Stars for solving in [taps] when the fewest possible is [par]. */
    fun stars(taps: Int, par: Int): Int = when {
        taps <= par -> 3
        taps <= par + maxOf(2, par / 2) -> 2
        else -> 1
    }
}
