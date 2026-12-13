package com.totallyfreegames.glowmirrors

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random

/**
 * A design helper, not a check: lays out random beam paths (laser → mirrors → crystal, with
 * filters, splitters and portals as asked), scrambles the mirrors, keeps candidates the solver
 * likes, and writes them to build/level-candidates.txt for picking into LevelData.kt.
 * Only runs when GEN_LEVELS=1 is set in the environment.
 */
class LevelBuilderTest {
    class Cfg(
        val w: Int, val h: Int, val lasers: Int, val turns: IntRange,
        val parLo: Int, val parHi: Int,
        val colours: Boolean = false, val filters: Float = 0f, val whiteCrystal: Float = 0f,
        val splitters: Int = 0, val splitTurnable: Float = 0.5f, val portals: Int = 0,
        val passMirrors: Float = 0f, val walls: Int = 0, val fixed: Float = 0f,
        val decoys: Int = 0, val maxTurnables: Int = 8,
    )

    private class Builder(val c: Cfg, val rnd: Random) {
        val w = c.w; val h = c.h
        val tok = Array(w * h) { ".." }
        val reserved = BooleanArray(w * h)
        val piece = BooleanArray(w * h)
        val target = IntArray(w * h) { -1 }
        var splitLeft = c.splitters
        var portalLeft = c.portals
        var portalId = 1
        var turnables = 0
        var filterUsed = false

        fun inb(x: Int, y: Int) = x in 0 until w && y in 0 until h
        fun free(i: Int) = !reserved[i]

        fun col(ch: Int) = "wrgbyp"[ch]

        /** Beam leaves cell (x,y) going d. Returns false if it couldn't be laid out. */
        fun walk(x0: Int, y0: Int, d: Int, colour: Int, turns: Int, depth: Int = 0): Boolean {
            if (depth > 12) return false
            var col = colour
            var x = x0; var y = y0
            val steps = 1 + rnd.nextInt(4)
            for (s in 1..steps) {
                x += Dir.DX[d]; y += Dir.DY[d]
                if (!inb(x, y)) return false
                val i = y * w + x
                if (piece[i]) return false
                if (s < steps) {
                    // something on the straight bit?
                    if (free(i) && !filterUsed && c.filters > 0f && rnd.nextFloat() < c.filters * 0.5f) {
                        filterUsed = true
                        var nc: Int
                        do { nc = 1 + rnd.nextInt(5) } while (nc == col)
                        tok[i] = "t${col(nc)}"; piece[i] = true; reserved[i] = true; col = nc
                        continue
                    }
                    if (free(i) && c.passMirrors > 0f && rnd.nextFloat() < c.passMirrors * 0.4f && turnables < c.maxTurnables) {
                        val t = if (d == 1 || d == 3) 2 else 0
                        tok[i] = "m?"; target[i] = t; piece[i] = true; reserved[i] = true; turnables++
                        continue
                    }
                    if (free(i) && portalLeft > 0 && rnd.nextFloat() < 0.35f) {
                        // jump to a free square somewhere else and carry on the same way
                        for (tries in 0 until 30) {
                            val q = rnd.nextInt(w * h)
                            val qx = q % w; val qy = q / w
                            if (!free(q) || q == i || (qx == x || qy == y)) continue
                            val nx = qx + Dir.DX[d]; val ny = qy + Dir.DY[d]
                            if (!inb(nx, ny)) continue
                            tok[i] = "p$portalId"; tok[q] = "p$portalId"
                            piece[i] = true; piece[q] = true; reserved[i] = true; reserved[q] = true
                            portalId++; portalLeft--
                            return walk(qx, qy, d, col, turns, depth + 1)
                        }
                    }
                    reserved[i] = true
                    continue
                }
                if (!free(i)) return false
                reserved[i] = true; piece[i] = true
                if (turns == 0) {
                    val cc = if (c.colours && rnd.nextFloat() < c.whiteCrystal) 0 else col
                    tok[i] = "c${col(cc)}"
                    return true
                }
                val nd = if (rnd.nextBoolean()) (d + 1) % 4 else (d + 3) % 4
                val slant = if (Dir.SLASH[d] == nd) 1 else 3
                val ch = if (slant == 1) '/' else '\\'
                if (splitLeft > 0 && rnd.nextFloat() < 0.5f) {
                    splitLeft--
                    val turn = rnd.nextFloat() < c.splitTurnable && turnables < c.maxTurnables
                    tok[i] = if (turn) "s?" else "S$ch"
                    if (turn) { target[i] = slant; turnables++ }
                    val t1 = maxOf(0, turns - 1 - rnd.nextInt(2))
                    return walk(x, y, nd, col, turns - 1, depth + 1) && walk(x, y, d, col, t1, depth + 1)
                }
                val fixed = rnd.nextFloat() < c.fixed || turnables >= c.maxTurnables
                tok[i] = if (fixed) "f$ch" else "m?"
                if (!fixed) { target[i] = slant; turnables++ }
                return walk(x, y, nd, col, turns - 1, depth + 1)
            }
            return false
        }

        fun build(): String? {
            for (l in 0 until c.lasers) {
                var ok = false
                for (tries in 0 until 40) {
                    // lasers sit on the edge of the board, aiming in
                    val d = rnd.nextInt(4)
                    val along = if (d == 0 || d == 2) rnd.nextInt(w) else rnd.nextInt(h)
                    val x = when (d) { 1 -> 0; 3 -> w - 1; else -> along }
                    val y = when (d) { 2 -> 0; 0 -> h - 1; else -> along }
                    val i = y * w + x
                    if (!free(i)) continue
                    val colour = if (c.colours) 1 + rnd.nextInt(5) else 0
                    val saveTok = tok.copyOf(); val saveRes = reserved.copyOf(); val savePiece = piece.copyOf()
                    val saveTarget = target.copyOf(); val saveTurn = turnables; val saveSplit = splitLeft
                    filterUsed = false
                    val savePortal = portalLeft; val savePid = portalId
                    reserved[i] = true; piece[i] = true
                    tok[i] = "${"^>v<"[d]}${col(colour)}"
                    val turns = c.turns.first + rnd.nextInt(c.turns.last - c.turns.first + 1)
                    if (walk(x, y, d, colour, turns)) { ok = true; break }
                    // undo and try again
                    saveTok.copyInto(tok); saveRes.copyInto(reserved); savePiece.copyInto(piece)
                    saveTarget.copyInto(target); turnables = saveTurn; splitLeft = saveSplit
                    portalLeft = savePortal; portalId = savePid
                }
                if (!ok) return null
            }
            if (splitLeft > 0 && c.splitters > 0 && splitLeft == c.splitters) return null
            if (portalLeft == c.portals && c.portals > 0) return null
            // extras on empty squares
            fun emptySpot(): Int {
                for (t in 0 until 50) { val i = rnd.nextInt(w * h); if (free(i)) return i }
                return -1
            }
            for (k in 0 until c.walls) { val i = emptySpot(); if (i >= 0) { tok[i] = "##"; reserved[i] = true } }
            for (k in 0 until c.decoys) {
                if (turnables >= c.maxTurnables) break
                val i = emptySpot(); if (i < 0) continue
                tok[i] = "m?"; target[i] = rnd.nextInt(4); reserved[i] = true; turnables++
            }
            // scramble starting positions
            for (i in tok.indices) {
                if (tok[i] == "m?") {
                    var s: Int
                    do { s = rnd.nextInt(4) } while (s == target[i])
                    tok[i] = "m" + "|/-\\"[s]
                } else if (tok[i] == "s?") {
                    tok[i] = "s" + (if (target[i] == 1) '\\' else '/')
                }
            }
            return (0 until h).joinToString("\n") { y -> (0 until w).joinToString(" ") { x -> tok[y * w + x] } }
        }
    }

    private fun candidate(c: Cfg, seed: Long): Pair<String, Solver.Result>? {
        val map = Builder(c, Random(seed)).build() ?: return null
        val lv = Level.parse(0, 0, map)
        if (lv.crystals.isEmpty()) return null
        var combos = 1L
        for (t in lv.turnables) combos *= if (lv.cells[t]!!.kind == Kind.SPLITTER) 2 else 4
        if (combos > 65_536) return null
        if (Tracer(lv).trace(lv.startRot(), false)) return null
        val r = Solver.solve(lv)
        if (r.par < c.parLo || r.par > c.parHi) return null
        if (r.solutions.size > 300) return null
        // no crystal should already be lit at the start
        val tr = Tracer(lv); tr.trace(lv.startRot(), false)
        if (lv.crystals.any { tr.lit[it] }) return null
        return Pair(map, r)
    }

    private fun lerpI(a: Int, b: Int, f: Float) = a + Math.round((b - a) * f)

    /** Level k (0-based, of [count]) in a pack, with settings eased from [a] to [b]. */
    private fun pick(name: String, out: StringBuilder, count: Int, seed0: Long, cfg: (Float) -> Cfg) {
        out.append("// ---- $name ----\n")
        for (k in 0 until count) {
            val f = if (count == 1) 0f else k.toFloat() / (count - 1)
            val c = cfg(f)
            var seed = seed0 + k * 100_000L
            var found: Pair<String, Solver.Result>? = null
            while (found == null) { found = candidate(c, seed); seed++ }
            out.append("// ${c.w}x${c.h} par ${found.second.par} solutions ${found.second.solutions.size} seed ${seed - 1}\n")
            out.append("\"\"\"\n").append(found.first).append("\n\"\"\",\n")
        }
    }

    @Test
    fun buildCandidates() {
        assumeTrue(System.getenv("GEN_LEVELS") == "1")
        val out = StringBuilder()
        pick("basics", out, 9, 1_000) { f ->
            Cfg(lerpI(6, 8, f), lerpI(4, 5, f), lasers = if (f < 0.4f) 1 else 2, turns = 2..3,
                parLo = lerpI(4, 7, f), parHi = lerpI(6, 11, f),
                walls = lerpI(1, 4, f), fixed = if (f > 0.3f) 0.25f else 0f, decoys = if (f > 0.5f) 1 else 0, passMirrors = if (f > 0.6f) 0.5f else 0f)
        }
        pick("colours", out, 13, 2_000) { f ->
            Cfg(lerpI(6, 9, f), lerpI(4, 5, f), lasers = lerpI(2, 3, f), turns = 1..3,
                parLo = lerpI(3, 8, f), parHi = lerpI(6, 13, f), colours = true,
                filters = if (f < 0.15f) 0f else 0.8f, whiteCrystal = 0.2f,
                walls = lerpI(1, 4, f), fixed = 0.2f, decoys = if (f > 0.5f) 1 else 0, passMirrors = 0.4f)
        }
        pick("splitters", out, 14, 3_000) { f ->
            Cfg(lerpI(6, 9, f), lerpI(4, 6, f), lasers = if (f < 0.5f) 1 else 2, turns = 2..3,
                parLo = lerpI(3, 8, f), parHi = lerpI(6, 13, f), colours = f > 0.5f, filters = if (f > 0.7f) 0.5f else 0f,
                splitters = if (f < 0.4f) 1 else 2, splitTurnable = 0.5f,
                walls = lerpI(1, 4, f), fixed = 0.2f, decoys = if (f > 0.4f) 1 else 0, passMirrors = 0.3f)
        }
        pick("portals", out, 14, 4_000) { f ->
            Cfg(lerpI(6, 9, f), lerpI(4, 6, f), lasers = if (f < 0.5f) 1 else 2, turns = 2..3,
                parLo = lerpI(3, 8, f), parHi = lerpI(6, 13, f), colours = f > 0.4f, filters = if (f > 0.6f) 0.5f else 0f,
                portals = if (f < 0.5f) 1 else 2,
                walls = lerpI(1, 4, f), fixed = 0.2f, decoys = if (f > 0.4f) 1 else 0, passMirrors = 0.3f)
        }
        pick("mix", out, 15, 5_000) { f ->
            Cfg(lerpI(8, 10, f), lerpI(5, 6, f), lasers = lerpI(2, 3, f), turns = 2..3,
                parLo = lerpI(6, 10, f), parHi = lerpI(10, 16, f), colours = true, filters = 0.6f, whiteCrystal = 0.15f,
                splitters = 1, portals = 1, walls = lerpI(2, 5, f), fixed = 0.25f, decoys = 1, passMirrors = 0.4f)
        }
        val f = File("build/level-candidates.txt")
        f.writeText(out.toString())
        println("wrote ${f.absolutePath}")
    }
}
