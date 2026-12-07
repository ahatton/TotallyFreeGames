package com.totallyfreegames.neonracers

import android.graphics.Color
import kotlin.math.PI
import kotlin.math.tan

/**
 * Tuning constants. The road is pseudo-3D: world z runs along the road in units, a segment is
 * [SEG] units long, and the road's half-width is [ROAD_W]. Lateral positions (car x, cones...)
 * are in road half-widths: -1 is the left edge, +1 the right edge.
 */
object Cfg {
    const val SEG = 200f
    const val ROAD_W = 1000f
    const val CAM_H = 1000f
    private const val FOV = 100.0
    val DEPTH: Float = (1.0 / tan(FOV / 2.0 * PI / 180.0)).toFloat()
    /** Distance from the camera to the car. */
    val PLAYER_Z: Float = CAM_H * DEPTH
    const val DRAW_DIST = 160
    /** Edge and lane-dash pattern length, in segments. */
    const val RUMBLE = 3
    /** Where the flat road's horizon sits, as a fraction of screen height. */
    const val HORIZON = 0.46f

    /** The segment the car starts on, and run-off after the finish. */
    const val START_SEG = 8
    const val RUNOFF = 260

    /** Half the car's width in road half-widths (for hits). */
    const val CAR_HALF = 0.17f
    /** Lanes are at these x positions. */
    val LANES = floatArrayOf(-0.6f, 0f, 0.6f)

    // Speed. Top speed (segments per second) = TOP_BASE + TOP_PER * speed stat.
    const val TOP_BASE = 20f
    const val TOP_PER = 2.2f
    /** Seconds to reach top speed from a standstill. */
    const val ACCEL_TIME = 2.8f
    const val OFFROAD_TOP = 0.5f
    const val CONE_SLOW = 0.75f
    const val TURBO_BOOST = 1.4f
    const val PAD_BOOST = 1.35f
    const val PAD_TIME = 1.1f
    /** Turbo seconds = TURBO_BASE + TURBO_PER * turbo stat. */
    const val TURBO_BASE = 1.4f
    const val TURBO_PER = 0.3f
    const val STARS_PER_TURBO = 8

    // Steering (road half-widths per second) and bend push.
    const val STEER = 1.4f
    /** Bend push = curve x speed% x CENTRIFUGAL x (1 - GRIP_PER x grip stat). */
    const val CENTRIFUGAL = 0.4f
    const val GRIP_PER = 0.07f
    /** Helper mode: bends push this much less, and the car is pulled to the middle when you let go. */
    const val HELPER_PUSH = 0.35f
    const val HELPER_PULL = 1.2f
    const val HELPER_EDGE_PULL = 4f
    const val X_LIMIT = 1.35f

    // Ramp hop (world units, seconds).
    const val HOP_G = 4000f
    const val HOP_V = 1270f

    const val COUNTDOWN = 3f
    const val FINISH_ROLL = 2.6f
}

/** Each race's coins: COIN_FINISH + COIN_PER_MEDAL x stars + COIN_PER_STAR x road stars. */
object Coins {
    const val FINISH = 20
    const val PER_MEDAL = 15
    const val PER_STAR = 2
    val UPGRADE = intArrayOf(40, 80, 120, 180, 250)
    const val MAX_LEVEL = 5
}

class Vehicle(
    val name: String,
    val cost: Int,
    /** Base speed / turbo / grip, out of 5. */
    val speed: Int,
    val turbo: Int,
    val grip: Int,
    /** Default paint (index into [Paints]). */
    val paint: Int,
)

object Vehicles {
    const val BUBBLE = 0
    const val SCOOTER = 1
    const val VAN = 2
    const val MONSTER = 3
    const val UNICORN = 4
    const val ROCKET = 5
    val ALL = arrayOf(
        Vehicle("Bubble Car", 0, 2, 2, 3, 0),
        Vehicle("Scooter", 150, 2, 3, 2, 4),
        Vehicle("Ice-Cream Van", 300, 2, 2, 4, 6),
        Vehicle("Monster Truck", 500, 3, 2, 4, 3),
        Vehicle("Unicorn Cart", 800, 3, 4, 3, 9),
        Vehicle("Rocket Car", 1200, 4, 4, 2, 7),
    )
    val COUNT = ALL.size
}

object Drivers {
    val NAMES = arrayOf("Cat", "Bunny", "Puppy", "Panda", "Fox", "Frog")
    val COUNT = NAMES.size
}

/** Paint glow colours. Index RAINBOW shifts hue over time. */
object Paints {
    val NAMES = arrayOf("Pink", "Peach", "Lemon", "Mint", "Sky", "Lilac", "Snow", "Orange", "Aqua", "Rainbow")
    val COLORS = intArrayOf(
        0xFFFF7AD9.toInt(), 0xFFFFA58A.toInt(), 0xFFFFE45C.toInt(), 0xFF6CFFB8.toInt(), 0xFF6CC0FF.toInt(),
        0xFFC09CFF.toInt(), 0xFFF0F0FF.toInt(), 0xFFFF9A2E.toInt(), 0xFF3CF0FF.toInt(), 0xFFFF7AD9.toInt()
    )
    const val RAINBOW = 9
    val COUNT = COLORS.size
    private val hsv = FloatArray(3)

    fun glow(i: Int, t: Float): Int {
        if (i != RAINBOW) return COLORS[i.coerceIn(0, COLORS.size - 1)]
        hsv[0] = (t * 70f) % 360f; hsv[1] = 0.55f; hsv[2] = 1f
        return Color.HSVToColor(hsv)
    }
}

class WorldDef(
    val name: String,
    /** Total stars needed to open it. */
    val starsToOpen: Int,
    /** Accent for its tile and road edges. */
    val accent: Int,
    val accent2: Int,
)

object Worlds {
    const val CITY = 0
    const val CANDY = 1
    const val BEACH = 2
    const val SPACE = 3
    const val RACES = 4
    val ALL = arrayOf(
        WorldDef("Neon City", 0, 0xFFFF5FD2.toInt(), 0xFF3CF0FF.toInt()),
        WorldDef("Candy Land", 6, 0xFFFF8AD0.toInt(), 0xFFFFFFFF.toInt()),
        WorldDef("Beach Jungle", 16, 0xFFFFA43D.toInt(), 0xFFFFE45C.toInt()),
        WorldDef("Rainbow Space", 28, 0xFFB98CFF.toInt(), 0xFF5CFFB0.toInt()),
    )
    val COUNT = ALL.size
    val TOTAL_RACES = COUNT * RACES
}

object Pal {
    val NAVY = Color.rgb(10, 15, 36)
    val CYAN = 0xFF3CF0FF.toInt()
    val PINK = 0xFFFF5FD2.toInt()
    val GOLD = 0xFFFFD84A.toInt()
    val SILVER = 0xFFD8E4FF.toInt()
    val BRONZE = 0xFFFF9A5C.toInt()
    val LILAC = 0xFFB98CFF.toInt()
    val MINT = 0xFF5CFFB0.toInt()
    val ORANGE = 0xFFFFA43D.toInt()
    val RED = 0xFFFF4F6A.toInt()
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
    (lerp(Color.alpha(a).toFloat(), Color.alpha(b).toFloat(), t)).toInt(),
    (lerp(Color.red(a).toFloat(), Color.red(b).toFloat(), t)).toInt(),
    (lerp(Color.green(a).toFloat(), Color.green(b).toFloat(), t)).toInt(),
    (lerp(Color.blue(a).toFloat(), Color.blue(b).toFloat(), t)).toInt()
)

fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

/** Cheap deterministic hash to 0..1 for scenery. */
fun hash01(i: Int, salt: Int = 0): Float {
    var x = i * 374761393 + salt * 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFFFF) / 16777215f
}

fun easeIn(a: Float, b: Float, t: Float) = a + (b - a) * t * t
fun easeInOut(a: Float, b: Float, t: Float) = a + (b - a) * ((-kotlin.math.cos(t * PI.toFloat()) / 2f) + 0.5f)

/** "12.3" style seconds. */
fun fmtTime(s: Float): String {
    val tenths = (s * 10f).toInt().coerceAtLeast(0)
    return "${tenths / 10}.${tenths % 10}"
}
