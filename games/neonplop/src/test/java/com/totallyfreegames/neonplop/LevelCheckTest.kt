package com.totallyfreegames.neonplop

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Plays every level by brute force (lots of aim angles and powers, at a few moments of the
 * moving things' cycle) and checks that each one can be flushed, and that all its corn can be
 * reached by some shot (corn may take several poops). Prints a table for tuning.
 * Run: ./gradlew :games:neonplop:testDebugUnitTest -i
 */
class LevelCheckTest {
    private class Result(var sample: String = "", var flush: Int = 0, var flushAllCorn: Int = 0, var shots: Int = 0, val cornHit: BooleanArray = BooleanArray(8))

    private fun moving(l: Level) = l.lid || l.slide > 0f || l.props.any { it is Prop.Fan || it is Prop.Towel }

    private fun play(l: Level, easy: Boolean, phase: Float, r: Result) {
        var a = -20.0
        while (a <= 150.0) {
            var p = 0.12f
            while (p <= 1.001f) {
                val w = World(l, easy)
                if (phase > 0f) w.tick(phase)
                val rad = a * PI / 180.0
                w.launch((cos(rad) * World.VMAX * p).toFloat(), (-sin(rad) * World.VMAX * p).toFloat())
                var res = World.FLYING
                while (res == World.FLYING) res = w.step(1f / 60f)
                r.shots++
                for (k in w.cornGot.indices) if (w.cornGot[k]) r.cornHit[k] = true
                if (res == World.PLOP) {
                    r.flush++
                    // remember the middle-most power of a working shot, to try on the phone
                    if (r.sample.isEmpty() || (p in 0.45f..0.7f && !r.sample.contains("*"))) r.sample = "angle=%.0f power=%.2f%s".format(a, p, if (p in 0.45f..0.7f) "*" else "")
                    if (w.cornGot.all { it }) r.flushAllCorn++
                }
                p += 0.03f
            }
            a += 2.0
        }
    }

    @Test
    fun everyLevelCanBeWon() {
        val problems = ArrayList<String>()
        println("level  mode    phases-ok  flush%   flush+corn%")
        Levels.ALL.forEachIndexed { i, l ->
            for (easy in listOf(false, true)) {
                val phases = if (moving(l)) listOf(0f, 0.7f, 1.4f, 2.1f, 2.8f, 3.5f) else listOf(0f)
                val total = Result()
                var okPhases = 0
                var cornPhases = 0
                for (ph in phases) {
                    val r = Result()
                    play(l, easy, ph, r)
                    if (r.flush > 0) okPhases++
                    if (r.flushAllCorn > 0) cornPhases++
                    for (k in l.corn.indices) if (r.cornHit[k]) total.cornHit[k] = true
                    if (total.sample.isEmpty()) total.sample = r.sample
                    total.flush += r.flush; total.flushAllCorn += r.flushAllCorn; total.shots += r.shots
                }
                val mode = if (easy) "easy  " else "normal"
                println(
                    "%-6s %s  %d/%d %d/%d    %5.2f%%   %5.2f%%".format(
                        l.name, mode, okPhases, phases.size, cornPhases, phases.size,
                        100f * total.flush / total.shots, 100f * total.flushAllCorn / total.shots,
                    ) + "   e.g. " + total.sample
                )
                if (total.flush == 0) problems.add("${l.name} $mode: can't be flushed")
                for (k in l.corn.indices) if (!total.cornHit[k]) problems.add("${l.name} $mode: corn $k can't be reached")
            }
        }
        problems.forEach { println("PROBLEM: $it") }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
