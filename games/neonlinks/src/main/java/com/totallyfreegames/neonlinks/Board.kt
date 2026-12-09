package com.totallyfreegames.neonlinks

/**
 * The player's lines on a [Puzzle]. Each colour has one path that starts at one of its nodes;
 * it is joined when it ends on the other node. Lines can't cross or share a square.
 */
class Board(val puzzle: Puzzle) {
    val n = puzzle.n
    val paths = Array(puzzle.colours) { ArrayList<Int>() }
    /** Colour of the line on each cell, or -1. Kept in step with [paths]. */
    val owner = IntArray(n * n) { -1 }

    /** Colour being drawn right now, or -1. */
    var active = -1
        private set
    private val undo = ArrayList<Array<IntArray>>()
    private var strokeStart: Array<IntArray>? = null
    /** Cell the finger went down on, and whether it has since moved to another cell. */
    private var downCell = -1
    private var moved = false

    /** Things that happened during the last call, for sound and effects. */
    var joinedNow = -1
    var blockedNow = false
    var stepsNow = 0

    fun isJoined(c: Int): Boolean {
        val p = paths[c]
        if (p.size < 2) return false
        val a = puzzle.nodeA(c); val b = puzzle.nodeB(c)
        return (p.first() == a && p.last() == b) || (p.first() == b && p.last() == a)
    }

    fun joinedCount() = (0 until puzzle.colours).count { isJoined(it) }
    fun solved() = joinedCount() == puzzle.colours
    /** Squares covered by a line (a node on its own doesn't count). */
    fun filledCells() = owner.count { it >= 0 }
    fun allFilled() = owner.all { it >= 0 }

    // ---- touch ----

    /** Finger down on [cell]. Returns true if a line is now being drawn. */
    fun touchDown(cell: Int): Boolean {
        clearEvents()
        strokeStart = snapshot()
        downCell = cell
        moved = false
        val nc = puzzle.node[cell]
        if (nc >= 0) {
            setPath(nc, listOf(cell))
            active = nc
            return true
        }
        val oc = owner[cell]
        if (oc >= 0) {
            val p = paths[oc]
            val i = p.indexOf(cell)
            setPath(oc, p.subList(0, i + 1).toList())
            active = oc
            return true
        }
        strokeStart = null
        return false
    }

    /** Finger moved over [target]: grow the active line toward it one square at a time. */
    fun touchMove(target: Int) {
        clearEvents()
        val c = active
        if (c < 0) return
        if (target != downCell) moved = true
        val p = paths[c]
        val back = p.indexOf(target)
        if (back >= 0) {
            if (back < p.size - 1) setPath(c, p.subList(0, back + 1).toList())
            return
        }
        var guard = 0
        while (guard++ < n * 4) {
            val head = p.last()
            if (head == target) return
            if (isJoined(c)) return
            val hx = head % n; val hy = head / n
            val tx = target % n; val ty = target / n
            val dx = tx - hx; val dy = ty - hy
            val stepX = if (dx != 0) head + Integer.signum(dx) else -1
            val stepY = if (dy != 0) head + Integer.signum(dy) * n else -1
            val first = if (Math.abs(dx) >= Math.abs(dy)) stepX else stepY
            val second = if (first == stepX) stepY else stepX
            if (first >= 0 && tryStep(c, first)) continue
            if (second >= 0 && tryStep(c, second)) continue
            blockedNow = true
            return
        }
    }

    private fun tryStep(c: Int, cell: Int): Boolean {
        val p = paths[c]
        if (cell in p) return false
        val nc = puzzle.node[cell]
        if (nc >= 0 && nc != c) return false
        if (owner[cell] >= 0 && owner[cell] != c) return false
        p.add(cell); owner[cell] = c
        stepsNow++
        if (nc == c) joinedNow = c
        return true
    }

    /** Finger lifted: the stroke becomes one undo step if anything changed. */
    fun touchUp() {
        val start = strokeStart
        // a tap (no drag) on a node or line leaves it as it was, so a stray touch can't wipe a line
        if (start != null && !moved) restore(start)
        else if (start != null && !same(start, snapshot())) pushUndo(start)
        strokeStart = null
        active = -1
        // a line of just its own node is no line at all
        for (c in paths.indices) if (paths[c].size == 1) setPath(c, emptyList())
    }

    // ---- helpers ----

    fun canUndo() = undo.isNotEmpty()

    fun undo(): Boolean {
        if (undo.isEmpty()) return false
        restore(undo.removeAt(undo.size - 1))
        return true
    }

    fun restart(): Boolean {
        if (paths.all { it.isEmpty() }) return false
        pushUndo(snapshot())
        for (c in paths.indices) setPath(c, emptyList())
        return true
    }

    /** Draws one pair's answer, clearing lines in its way. Returns that colour, or -1. */
    fun hint(): Int {
        val sol = puzzle.solution
        val c = (sol.indices).firstOrNull { !matchesSolution(it) } ?: return -1
        pushUndo(snapshot())
        val cells = sol[c].toSet()
        for (o in paths.indices) if (o != c && paths[o].any { it in cells }) {
            // cut the other line back to just before it enters the answer's squares
            val p = paths[o]
            val i = p.indexOfFirst { it in cells }
            setPath(o, if (i <= 1) emptyList() else p.subList(0, i).toList())
        }
        setPath(c, sol[c].toList())
        return c
    }

    private fun matchesSolution(c: Int): Boolean {
        val s = puzzle.solution[c]
        val p = paths[c]
        if (p.size != s.size) return false
        return p.indices.all { p[it] == s[it] } || p.indices.all { p[it] == s[s.size - 1 - it] }
    }

    private fun setPath(c: Int, cells: List<Int>) {
        for (cell in paths[c]) if (owner[cell] == c) owner[cell] = -1
        paths[c].clear()
        paths[c].addAll(cells)
        for (cell in cells) owner[cell] = c
    }

    private fun pushUndo(s: Array<IntArray>) {
        undo.add(s)
        if (undo.size > 200) undo.removeAt(0)
    }

    private fun clearEvents() { joinedNow = -1; blockedNow = false; stepsNow = 0 }

    private fun snapshot() = Array(paths.size) { paths[it].toIntArray() }

    private fun restore(s: Array<IntArray>) {
        for (c in paths.indices) setPath(c, emptyList())
        for (c in paths.indices) setPath(c, s[c].toList())
    }

    private fun same(a: Array<IntArray>, b: Array<IntArray>) = a.indices.all { a[it].contentEquals(b[it]) }

    // ---- saving ----

    /** A saved line must start on its own node, step between neighbours, avoid used squares and other nodes, and end at its partner if it reaches it. */
    private fun validPath(c: Int, cells: List<Int>): Boolean {
        if (cells.isEmpty()) return true
        if (puzzle.node[cells[0]] != c) return false
        val seen = HashSet<Int>()
        for ((i, cell) in cells.withIndex()) {
            if (cell !in owner.indices || owner[cell] >= 0 || !seen.add(cell)) return false
            if (i > 0 && !Puzzle.adjacent(n, cells[i - 1], cell)) return false
            val nc = puzzle.node[cell]
            if (i > 0 && nc >= 0 && (nc != c || i != cells.size - 1)) return false
        }
        return true
    }

    /** "1,2,3;4,5;;" — one list of cells per colour. */
    fun encode(): String = paths.joinToString(";") { it.joinToString(",") }

    fun decode(s: String) {
        val parts = s.split(";")
        if (parts.size != paths.size) return
        for (c in paths.indices) {
            val cells = if (parts[c].isEmpty()) emptyList() else parts[c].split(",").mapNotNull { it.toIntOrNull() }
            if (!validPath(c, cells)) continue
            setPath(c, cells)
        }
    }
}
