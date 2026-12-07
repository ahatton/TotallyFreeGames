package com.totallyfreegames.neonwhiskers

import android.graphics.Color
import kotlin.math.sqrt

/** Tuning constants. Lengths are fractions of the screen height (H) unless they say W. */
object Cfg {
    /** One metre of distance, in H. */
    const val METRE = 0.25f
    const val KITTEN_GOAL_M = 500f
    /** Speed reaches the difficulty's cap after this many seconds. */
    const val RAMP_TIME = 180f
    const val SCENE_TIME = 45f
    const val SCENE_FADE = 3f

    const val GROUND_Y = 0.84f
    const val CAT_X_W = 0.24f
    const val CAT_SIZE = 0.17f

    // Jump physics (H, seconds). A tap gives HOP_H; holding lowers gravity for HOLD_MAX seconds (~0.36 H max).
    const val G = 5.8f
    const val HOP_H = 0.22f
    const val HOLD_G = 0.45f
    const val HOLD_MAX = 0.18f
    const val SUPER_JUMP = 1.3f
    val JUMP_V: Float = sqrt(2f * G * HOP_H)

    const val JUMP_BUFFER = 0.12f
    const val INVULN = 1.5f
    const val DIZZY = 0.8f
    const val BUMP_SLOW = 0.55f

    const val POWER_TIME = 8f
    const val SHIELD_TIME = 10f
    const val MAGNET_W = 0.06f
    const val MAGNET_POWER_W = 0.4f
    const val POWER_EVERY_MIN = 18f
    const val POWER_EVERY_MAX = 28f
}

class Difficulty(
    val name: String,
    val sub: String,
    /** 0 = no hearts: the run can't be lost and ends at the nap bed. */
    val hearts: Int,
    /** Start / max speed in screen widths per second. */
    val startSpeed: Float,
    val maxSpeed: Float,
    /** Extra seconds of running between obstacles after a full jump, plus a random extra up to gapRandom. */
    val gapMargin: Float,
    val gapRandom: Float,
    val tallChance: Float,
    val doubleChance: Float,
    val dogFromM: Float,
    val tallFromM: Float,
    val doublesFromM: Float,
    /** Seconds between heart pickups; 0 = none. */
    val heartEvery: Float,
    /** Hitboxes as a fraction of the art. */
    val hitScale: Float,
) {
    val canLose get() = hearts > 0

    companion object {
        const val KITTEN = 0
        val LEVELS = arrayOf(
            Difficulty("Kitten", "Can't lose", 0, 0.35f, 0.5f, 1.1f, 1.2f, 0.08f, 0f, 50f, 200f, 1e9f, 0f, 0.6f),
            Difficulty("Cat", "3 hearts", 3, 0.5f, 0.8f, 0.7f, 0.9f, 0.25f, 0.12f, 50f, 120f, 250f, 35f, 0.7f),
            Difficulty("Tiger", "Fast!", 3, 0.6f, 1.0f, 0.45f, 0.7f, 0.4f, 0.25f, 30f, 60f, 100f, 60f, 0.75f),
        )
    }
}

object Pal {
    val NAVY = Color.rgb(10, 15, 36)
    val CYAN = 0xFF3CF0FF.toInt()
    val PINK = 0xFFFF5FD2.toInt()
    val FISH = 0xFFFFA43D.toInt()
    val GOLD = 0xFFFFD84A.toInt()
    val HEART = 0xFFFF4F7A.toInt()
    val LILAC = 0xFFB98CFF.toInt()
    val MINT = 0xFF5CFFB0.toInt()
}

/** The cat's glow colours. Index RAINBOW shifts hue over time. */
object Looks {
    val NAMES = arrayOf("Pink", "Peach", "Lemon", "Mint", "Sky", "Lilac", "Snow", "Orange", "Aqua", "Rainbow")
    val COLORS = intArrayOf(
        0xFFFF5FD2.toInt(), 0xFFFF9A7A.toInt(), 0xFFFFE45C.toInt(), 0xFF5CFFB0.toInt(), 0xFF5CB8FF.toInt(),
        0xFFB98CFF.toInt(), 0xFFF0F0FF.toInt(), 0xFFFF9A2E.toInt(), 0xFF3CF0FF.toInt(), 0xFFFF5FD2.toInt()
    )
    const val RAINBOW = 9
    private val hsv = FloatArray(3)

    fun glow(i: Int, t: Float): Int {
        if (i != RAINBOW) return COLORS[i.coerceIn(0, COLORS.size - 1)]
        hsv[0] = (t * 70f) % 360f; hsv[1] = 0.62f; hsv[2] = 1f
        return Color.HSVToColor(hsv)
    }
}

/** Hats: names and lifetime-fish cost (0 = free). Drawing lives in HatArt. */
object Hats {
    val NAMES = arrayOf(
        "None", "Bow", "Party hat", "Shades", "Flowers", "Crown", "Wizard hat", "Pirate hat", "Space helmet", "Unicorn horn"
    )
    val COSTS = intArrayOf(0, 0, 0, 0, 25, 75, 150, 300, 500, 800)
    val COUNT = NAMES.size

    fun unlocked(i: Int, fishTotal: Int) = fishTotal >= COSTS[i]

    /** The next locked hat, or -1. */
    fun next(fishTotal: Int): Int {
        for (i in 0 until COUNT) if (fishTotal < COSTS[i]) return i
        return -1
    }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
    (lerp(Color.alpha(a).toFloat(), Color.alpha(b).toFloat(), t)).toInt(),
    (lerp(Color.red(a).toFloat(), Color.red(b).toFloat(), t)).toInt(),
    (lerp(Color.green(a).toFloat(), Color.green(b).toFloat(), t)).toInt(),
    (lerp(Color.blue(a).toFloat(), Color.blue(b).toFloat(), t)).toInt()
)

fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

/** Cheap deterministic hash to 0..1 for procedural scenery. */
fun hash01(i: Int, salt: Int = 0): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFFFF) / 16777215f
}
