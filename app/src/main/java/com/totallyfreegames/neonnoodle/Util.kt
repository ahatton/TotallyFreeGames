package com.totallyfreegames.neonnoodle

import kotlin.random.Random

const val PI_F = Math.PI.toFloat()
const val TWO_PI = (Math.PI * 2).toFloat()

/** Tuning values. See SPEC.md section 15. */
object Cfg {
    const val BASE_SPEED = 200f
    const val BOOST_MULT = 2f
    const val BOOST_DURATION = 1.5f
    const val BOOST_COOLDOWN = 6f
    const val BOOST_ORB_REDUCTION = 2f
    const val PAD_BOOST = 1.0f

    const val START_MASS = 10f
    const val MIN_MASS = 3f
    const val DROP_FRACTION = 0.75f
    const val GRACE = 2f
    const val BITE_COOLDOWN = 0.3f

    const val ACTIVE_R = 3200f
    const val FOOD_TARGET = 2800
    const val FOOD_MAX = 4500
    const val PELLET_LIFE = 45f

    const val BASE_VIEW_H = 650f
}

/** Difficulty presets. HARD is the original tuning; VERY EASY is for young kids. */
class Difficulty(
    val label: String,
    val thinkMin: Float, val thinkMax: Float, // seconds between NPC decisions
    val missChance: Float,                    // chance a non-coward fails to notice danger
    val hunterShare: Float,                   // fraction of NPCs that are hunters
    val hunterSight: Float,                   // multiplier on hunter sight range
    val hunterAim: Float,                     // hunter aim error (radians, +/-)
    val hunterBoost: Float,                   // chance a close hunter boosts
    val bigShare: Float,                      // chance an NPC spawns much bigger than you
    val npcCount: Int,
    val protectPlayer: Boolean = false,       // player can't die: bounces off, bites never finish them
    val npcSpeed: Float = 1f,                 // NPC speed multiplier
    val magnet: Float = 1f,                   // player's food-pull range multiplier
    val smallNpcsOnly: Boolean = false        // NPCs always spawn smaller than the player
) {
    companion object {
        /** Index of Normal; the default. */
        const val NORMAL = 2
        val LEVELS = arrayOf(
            Difficulty(
                "Very easy", 0.7f, 1.1f, 0.5f, 0f, 0.5f, 0.6f, 0f, 0f, 12,
                protectPlayer = true, npcSpeed = 0.85f, magnet = 1.7f, smallNpcsOnly = true
            ),
            Difficulty("Easy", 0.55f, 0.9f, 0.45f, 0.08f, 0.6f, 0.5f, 0.15f, 0.08f, 16),
            Difficulty("Normal", 0.4f, 0.7f, 0.35f, 0.14f, 0.8f, 0.3f, 0.35f, 0.14f, 18),
            Difficulty("Hard", 0.3f, 0.6f, 0.3f, 0.2f, 1.0f, 0.2f, 0.6f, 0.2f, 20)
        )
    }
}

fun wrapAngle(a: Float): Float {
    var x = a
    while (x > PI_F) x -= TWO_PI
    while (x < -PI_F) x += TWO_PI
    return x
}

fun dist2(ax: Float, ay: Float, bx: Float, by: Float): Float {
    val dx = ax - bx
    val dy = ay - by
    return dx * dx + dy * dy
}

fun rnd(): Float = Random.nextFloat()
fun rnd(a: Float, b: Float): Float = a + (b - a) * Random.nextFloat()
fun rndInt(n: Int): Int = Random.nextInt(n)
fun clampf(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v

fun hash2(a: Int, b: Int): Int {
    var h = a * 73856093 xor b * 19349663
    h = h xor (h ushr 13)
    h *= 0x5bd1e995
    h = h xor (h ushr 15)
    return h
}

fun xorshift(s0: Int): Int {
    var s = s0
    s = s xor (s shl 13)
    s = s xor (s ushr 17)
    s = s xor (s shl 5)
    return s
}

fun unit01(s: Int): Float = (s ushr 8) * (1f / 16777216f)

object Palette {
    val COLORS = intArrayOf(
        0xFF3DFF9E.toInt(), // 0 green
        0xFFFF3DF0.toInt(), // 1 magenta
        0xFF3DD8FF.toInt(), // 2 cyan
        0xFFFFD23D.toInt(), // 3 yellow
        0xFFFF7A3D.toInt(), // 4 orange
        0xFFB06BFF.toInt(), // 5 purple
        0xFFFF3D6E.toInt(), // 6 pink-red
        0xFFB6FF3D.toInt(), // 7 lime
        0xFF4D86FF.toInt(), // 8 blue
        0xFFF2F2FF.toInt()  // 9 white
    )
    const val CYAN = 2
    val count get() = COLORS.size
}

object Names {
    private val adj = arrayOf(
        "Sneaky", "Lazy", "Hungry", "Grumpy", "Speedy", "Wiggly", "Sly", "Dizzy",
        "Turbo", "Lucky", "Spicy", "Sleepy", "Jolly", "Shy", "Mighty", "Wobbly", "Zappy", "Fuzzy"
    )
    private val noun = arrayOf(
        "Noodle", "Viper", "Wiggler", "Slinky", "Zapper", "Sprout", "Mamba", "Ribbon",
        "Worm", "Fang", "Coil", "Zigzag", "Squiggle", "Spaghetti", "Hose", "Sock"
    )
    fun random(): String = adj[rndInt(adj.size)] + " " + noun[rndInt(noun.size)]
}

/** Uniform grid rebuilt every frame around a moving origin (counting sort, no allocation). */
class Grid(val cell: Float, val dim: Int, initialCap: Int) {
    var ox = 0f
    var oy = 0f
    val start = IntArray(dim * dim + 1)
    private val cursor = IntArray(dim * dim)
    var ids = IntArray(initialCap)
    private var tmpIds = IntArray(initialCap)
    private var keys = IntArray(initialCap)
    var n = 0

    fun begin(cx: Float, cy: Float) {
        ox = cx - dim * cell * 0.5f
        oy = cy - dim * cell * 0.5f
        n = 0
    }

    fun add(id: Int, x: Float, y: Float) {
        if (x < ox || y < oy) return
        val gx = ((x - ox) / cell).toInt()
        val gy = ((y - oy) / cell).toInt()
        if (gx >= dim || gy >= dim) return
        if (n == tmpIds.size) {
            tmpIds = tmpIds.copyOf(n * 2)
            keys = keys.copyOf(n * 2)
        }
        tmpIds[n] = id
        keys[n] = gy * dim + gx
        n++
    }

    fun build() {
        java.util.Arrays.fill(start, 0)
        for (i in 0 until n) start[keys[i] + 1]++
        for (c in 1..dim * dim) start[c] += start[c - 1]
        System.arraycopy(start, 0, cursor, 0, dim * dim)
        if (ids.size < n) ids = IntArray(tmpIds.size)
        for (i in 0 until n) {
            ids[cursor[keys[i]]++] = tmpIds[i]
        }
    }

    inline fun query(x: Float, y: Float, rad: Float, fn: (Int) -> Unit) {
        var x0 = kotlin.math.floor((x - rad - ox) / cell).toInt()
        var x1 = kotlin.math.floor((x + rad - ox) / cell).toInt()
        var y0 = kotlin.math.floor((y - rad - oy) / cell).toInt()
        var y1 = kotlin.math.floor((y + rad - oy) / cell).toInt()
        if (x1 < 0 || y1 < 0 || x0 >= dim || y0 >= dim) return
        if (x0 < 0) x0 = 0
        if (y0 < 0) y0 = 0
        if (x1 >= dim) x1 = dim - 1
        if (y1 >= dim) y1 = dim - 1
        for (gy in y0..y1) {
            for (gx in x0..x1) {
                val c = gy * dim + gx
                for (k in start[c] until start[c + 1]) fn(ids[k])
            }
        }
    }
}

/** Speed pads: deterministic per world chunk. */
object Pads {
    const val CHUNK = 1400f
    const val HL = 90f
    const val HW = 40f

    /** Writes up to 2 pads as (x, y, angle) triples into out. Returns pad count. */
    fun padsInChunk(cx: Int, cy: Int, out: FloatArray): Int {
        var s = hash2(cx, cy) or 1
        s = xorshift(s)
        val r0 = unit01(s)
        val n = if (r0 < 0.45f) 0 else if (r0 < 0.85f) 1 else 2
        for (j in 0 until n) {
            s = xorshift(s); val ux = unit01(s)
            s = xorshift(s); val uy = unit01(s)
            s = xorshift(s); val ua = unit01(s)
            out[j * 3] = (cx + 0.15f + 0.7f * ux) * CHUNK
            out[j * 3 + 1] = (cy + 0.15f + 0.7f * uy) * CHUNK
            out[j * 3 + 2] = ua * TWO_PI
        }
        return n
    }
}
