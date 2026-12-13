package com.totallyfreegames.glowmirrors

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Solves every level by trying every mirror position, and checks each one:
 * can be solved, isn't already solved at the start, and is small enough for the phone to solve
 * quickly (the game solves each level when it opens, for par and hints). Prints a table.
 * Run: ./gradlew :games:glowmirrors:testDebugUnitTest -i
 */
class LevelCheckTest {
    @Test
    fun everyLevelWorks() {
        val problems = ArrayList<String>()
        for (p in Levels.MAPS.indices) {
            assertTrue("pack ${p + 1} needs ${Levels.PER_PACK} levels", Levels.MAPS[p].size == Levels.PER_PACK)
            for (i in Levels.MAPS[p].indices) {
                val lv = Levels.get(p, i)
                val r = Solver.solve(lv)
                val startSolved = Tracer(lv).trace(lv.startRot(), record = false)
                println(
                    "%d-%02d  %2dx%d  turn %d  combos %6d  solutions %4d  par %2d".format(
                        p + 1, i + 1, lv.w, lv.h, lv.turnables.size, r.combos, r.solutions.size, r.par
                    )
                )
                val name = "${p + 1}-${i + 1}"
                if (r.par < 0) problems.add("$name can't be solved")
                if (startSolved) problems.add("$name is solved at the start")
                if (r.combos > 70_000) problems.add("$name has too many combinations (${r.combos})")
                if (lv.w > 10 || lv.h > 6) problems.add("$name is bigger than 10x6")
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
