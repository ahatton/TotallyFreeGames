package com.totallyfreegames.neonlinks

import java.util.Random

/**
 * One level: an [n]x[n] grid with [colours] pairs of nodes. Cells are numbered `y * n + x`.
 * [solution] holds a full-fill answer, one path per colour from node A to node B.
 */
class Puzzle(val n: Int, val solution: Array<IntArray>) {
    val colours get() = solution.size
    /** Colour of the node on each cell, or -1. */
    val node = IntArray(n * n) { -1 }

    init {
        for (c in solution.indices) {
            node[solution[c].first()] = c
            node[solution[c].last()] = c
        }
    }

    fun nodeA(c: Int) = solution[c].first()
    fun nodeB(c: Int) = solution[c].last()

    companion object {
        const val LEVELS = 30
        val SIZES = intArrayOf(4, 5, 6, 7, 8, 9)
        private val COLOURS_MIN = intArrayOf(2, 3, 4, 5, 6, 7)
        private val COLOURS_MAX = intArrayOf(3, 4, 5, 6, 7, 9)

        /** How many colours level [level] (0-based) of the [n]x[n] pack has: more as the pack goes on. */
        fun colourCount(n: Int, level: Int): Int {
            val i = SIZES.indexOf(n)
            val lo = COLOURS_MIN[i]
            val hi = COLOURS_MAX[i]
            return (lo + level * (hi - lo + 1) / LEVELS).coerceAtMost(hi)
        }

        /** Always gives the same puzzle for the same [n] and [level] (0-based). */
        fun generate(n: Int, level: Int): Puzzle {
            val k = colourCount(n, level)
            var attempt = 0
            while (true) {
                val rnd = Random(n * 100_003L + level * 7_919L + attempt * 1_000_003L + 42L)
                val paths = tile(n, k, level, rnd)
                if (paths != null && good(n, paths, attempt)) return Puzzle(n, paths)
                attempt++
            }
        }

        /** Splits a random path through every cell into [k] pieces, then reshapes them by trading end cells. */
        private fun tile(n: Int, k: Int, level: Int, rnd: Random): Array<IntArray>? {
            val ham = hamiltonian(n, rnd)
            val total = n * n
            if (k * 3 > total) return null
            // piece lengths: each at least 3, the rest spread at random
            val len = IntArray(k) { 3 }
            repeat(total - 3 * k) { len[rnd.nextInt(k)]++ }
            val pieces = ArrayList<ArrayDeque<Int>>()
            var p = 0
            for (l in len) {
                val d = ArrayDeque<Int>()
                for (j in 0 until l) d.addLast(ham[p++])
                pieces.add(d)
            }
            val owner = IntArray(total)
            for ((i, d) in pieces.withIndex()) for (cell in d) owner[cell] = i

            // Trade end cells between pieces whose ends touch. Keeps every cell covered.
            val trades = total * (20 + level)
            repeat(trades) {
                val a = rnd.nextInt(k)
                val da = pieces[a]
                if (da.size <= 3) return@repeat
                val atFront = rnd.nextBoolean()
                val e = if (atFront) da.first() else da.last()
                val nb = neighbours(n, e)
                val q = nb[rnd.nextInt(nb.size)]
                val b = owner[q]
                if (b == a) return@repeat
                val db = pieces[b]
                if (db.first() == q) {
                    if (atFront) da.removeFirst() else da.removeLast()
                    db.addFirst(e); owner[e] = b
                } else if (db.last() == q) {
                    if (atFront) da.removeFirst() else da.removeLast()
                    db.addLast(e); owner[e] = b
                }
            }
            // shuffle which piece gets which colour, so colours aren't in board order
            val order = (0 until k).toMutableList()
            for (i in order.indices.reversed()) {
                val j = rnd.nextInt(i + 1)
                val t = order[i]; order[i] = order[j]; order[j] = t
            }
            return Array(k) { c -> pieces[order[c]].toIntArray() }
        }

        /** Rejects boards that look too easy: a pair's two nodes side by side, or a very short line. */
        private fun good(n: Int, paths: Array<IntArray>, attempt: Int): Boolean {
            if (attempt > 40) return true
            for (p in paths) {
                val a = p.first(); val b = p.last()
                val dist = Math.abs(a % n - b % n) + Math.abs(a / n - b / n)
                if (n > 4 && dist <= 1) return false
                if (n > 5 && p.size < 4) return false
            }
            return true
        }

        /** A random path through every cell: a zig-zag shuffled with "backbite" moves. */
        private fun hamiltonian(n: Int, rnd: Random): IntArray {
            val total = n * n
            val path = IntArray(total)
            var i = 0
            for (y in 0 until n) for (x in 0 until n) {
                path[i++] = y * n + if (y % 2 == 0) x else n - 1 - x
            }
            val pos = IntArray(total)
            for (j in 0 until total) pos[path[j]] = j
            fun reverse(from: Int, to: Int) {
                var l = from; var r = to
                while (l < r) {
                    val t = path[l]; path[l] = path[r]; path[r] = t
                    pos[path[l]] = l; pos[path[r]] = r
                    l++; r--
                }
            }
            repeat(total * 60) {
                if (rnd.nextBoolean()) {
                    val nb = neighbours(n, path[0])
                    val j = pos[nb[rnd.nextInt(nb.size)]]
                    if (j > 1) reverse(0, j - 1)
                } else {
                    val last = total - 1
                    val nb = neighbours(n, path[last])
                    val j = pos[nb[rnd.nextInt(nb.size)]]
                    if (j < last - 1) reverse(j + 1, last)
                }
            }
            return path
        }

        fun neighbours(n: Int, cell: Int): IntArray {
            val x = cell % n; val y = cell / n
            val out = IntArray(4); var m = 0
            if (x > 0) out[m++] = cell - 1
            if (x < n - 1) out[m++] = cell + 1
            if (y > 0) out[m++] = cell - n
            if (y < n - 1) out[m++] = cell + n
            return out.copyOf(m)
        }

        fun adjacent(n: Int, a: Int, b: Int): Boolean {
            val dx = Math.abs(a % n - b % n); val dy = Math.abs(a / n - b / n)
            return dx + dy == 1
        }
    }
}
