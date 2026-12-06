package com.totallyfreegames.neonnoodle

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/** Colours the player can pick for their snake. */
object SkinColors {
    val COLORS = intArrayOf(
        0xFF3DFF9E.toInt(), // neon green
        0xFFB6FF3D.toInt(), // lime
        0xFF7DFFE0.toInt(), // mint
        0xFF3DD8FF.toInt(), // cyan
        0xFF8AB4FF.toInt(), // sky
        0xFF4D6BFF.toInt(), // blue
        0xFFB06BFF.toInt(), // purple
        0xFFFF3DF0.toInt(), // magenta
        0xFFFF8AD8.toInt(), // pink
        0xFFFF3D5A.toInt(), // red
        0xFFFF8A3D.toInt(), // orange
        0xFFFFD23D.toInt(), // gold
        0xFFF2F2FF.toInt(), // white
        0xFF9AA3C0.toInt()  // silver
    )
    const val GREEN = 0; const val LIME = 1; const val MINT = 2; const val CYAN = 3; const val SKY = 4
    const val BLUE = 5; const val PURPLE = 6; const val MAGENTA = 7; const val PINK = 8; const val RED = 9
    const val ORANGE = 10; const val GOLD = 11; const val WHITE = 12; const val SILVER = 13
}

object SkinOpt {
    val PATTERNS = arrayOf("Stripes", "Solid", "Zebra", "Bands", "Rainbow", "Fade", "Spots")
    const val P_STRIPES = 0; const val P_SOLID = 1; const val P_ZEBRA = 2; const val P_BANDS = 3
    const val P_RAINBOW = 4; const val P_FADE = 5; const val P_SPOTS = 6

    val HATS = arrayOf("None", "Crown", "Party hat", "Cat ears", "Horns", "Unicorn", "Halo", "Shades", "Bow")
    const val H_NONE = 0; const val H_CROWN = 1; const val H_PARTY = 2; const val H_CAT = 3; const val H_HORNS = 4
    const val H_UNICORN = 5; const val H_HALO = 6; const val H_SHADES = 7; const val H_BOW = 8

    val EYES = arrayOf("Normal", "Googly", "Angry", "Happy")
    const val E_NORMAL = 0; const val E_GOOGLY = 1; const val E_ANGRY = 2; const val E_HAPPY = 3

    val TRAILS = arrayOf("None", "Sparkles", "Hearts", "Stars", "Bubbles")
    const val T_NONE = 0; const val T_SPARKLES = 1; const val T_HEARTS = 2; const val T_STARS = 3; const val T_BUBBLES = 4
}

class Preset(
    val name: String, val main: Int, val second: Int, val pattern: Int,
    val hat: Int, val eyes: Int, val trail: Int
)

object Presets {
    private val C = SkinColors
    private val O = SkinOpt
    val ALL = arrayOf(
        Preset("Classic", C.GREEN, C.LIME, O.P_STRIPES, O.H_NONE, O.E_NORMAL, O.T_NONE),
        Preset("Unicorn", C.PINK, C.WHITE, O.P_RAINBOW, O.H_UNICORN, O.E_HAPPY, O.T_STARS),
        Preset("Dragon", C.RED, C.ORANGE, O.P_FADE, O.H_HORNS, O.E_ANGRY, O.T_SPARKLES),
        Preset("Candy Cane", C.RED, C.WHITE, O.P_ZEBRA, O.H_BOW, O.E_HAPPY, O.T_SPARKLES),
        Preset("Ice Queen", C.CYAN, C.WHITE, O.P_FADE, O.H_CROWN, O.E_NORMAL, O.T_SPARKLES),
        Preset("Cool Dude", C.CYAN, C.BLUE, O.P_FADE, O.H_SHADES, O.E_NORMAL, O.T_BUBBLES),
        Preset("Watermelon", C.PINK, C.GREEN, O.P_STRIPES, O.H_NONE, O.E_GOOGLY, O.T_HEARTS),
        Preset("Galaxy", C.PURPLE, C.BLUE, O.P_SPOTS, O.H_HALO, O.E_NORMAL, O.T_STARS),
        Preset("Royal", C.GOLD, C.PURPLE, O.P_BANDS, O.H_CROWN, O.E_NORMAL, O.T_SPARKLES),
        Preset("Ghost", C.WHITE, C.SILVER, O.P_SOLID, O.H_HALO, O.E_HAPPY, O.T_BUBBLES),
        Preset("Party", C.MAGENTA, C.CYAN, O.P_ZEBRA, O.H_PARTY, O.E_GOOGLY, O.T_STARS),
        Preset("Tiger", C.ORANGE, C.GOLD, O.P_STRIPES, O.H_CAT, O.E_ANGRY, O.T_NONE)
    )
}

/** The player's chosen look. Saved in SharedPreferences. */
class SkinConfig {
    var main = SkinColors.GREEN
    var second = SkinColors.LIME
    var pattern = SkinOpt.P_STRIPES
    var hat = SkinOpt.H_NONE
    var eyes = SkinOpt.E_NORMAL
    var trail = SkinOpt.T_NONE

    fun load(p: SharedPreferences) {
        main = p.getInt("skin_main", main).coerceIn(0, SkinColors.COLORS.size - 1)
        second = p.getInt("skin_second", second).coerceIn(0, SkinColors.COLORS.size - 1)
        pattern = p.getInt("skin_pattern", pattern).coerceIn(0, SkinOpt.PATTERNS.size - 1)
        hat = p.getInt("skin_hat", hat).coerceIn(0, SkinOpt.HATS.size - 1)
        eyes = p.getInt("skin_eyes", eyes).coerceIn(0, SkinOpt.EYES.size - 1)
        trail = p.getInt("skin_trail", trail).coerceIn(0, SkinOpt.TRAILS.size - 1)
    }

    fun save(p: SharedPreferences) {
        p.edit()
            .putInt("skin_main", main).putInt("skin_second", second).putInt("skin_pattern", pattern)
            .putInt("skin_hat", hat).putInt("skin_eyes", eyes).putInt("skin_trail", trail)
            .apply()
    }

    fun apply(pr: Preset) {
        main = pr.main; second = pr.second; pattern = pr.pattern
        hat = pr.hat; eyes = pr.eyes; trail = pr.trail
    }

    fun matches(pr: Preset) = main == pr.main && second == pr.second && pattern == pr.pattern &&
        hat == pr.hat && eyes == pr.eyes && trail == pr.trail

    val mainColor get() = SkinColors.COLORS[main]
    val secondColor get() = SkinColors.COLORS[second]
}

/**
 * Pattern -> colour "slot" for each body segment.
 * Slots: 0 = main, 1 = second, FADE0.. = blend steps main->second, RAIN0.. = rainbow hues.
 */
object SkinPattern {
    const val FADE_STEPS = 8
    const val RAIN_STEPS = 12
    const val FADE0 = 2
    const val RAIN0 = FADE0 + FADE_STEPS
    const val SLOTS = RAIN0 + RAIN_STEPS

    val RAINBOW = IntArray(RAIN_STEPS) { Color.HSVToColor(floatArrayOf(it * 360f / RAIN_STEPS, 0.7f, 1f)) }

    fun slot(pattern: Int, k: Int, t: Float): Int = when (pattern) {
        SkinOpt.P_SOLID -> 0
        SkinOpt.P_ZEBRA -> k % 2
        SkinOpt.P_BANDS -> (k / 3) % 2
        SkinOpt.P_RAINBOW -> {
            val shift = (t * 10f).toInt()
            RAIN0 + (((k - shift) % RAIN_STEPS) + RAIN_STEPS) % RAIN_STEPS
        }
        SkinOpt.P_FADE -> {
            val period = 2 * (FADE_STEPS - 1)
            val p = k % period
            FADE0 + if (p < FADE_STEPS) p else period - p
        }
        SkinOpt.P_SPOTS -> if (k > 0 && (hash2(k, 99) ushr 1) % 5 == 0) 1 else 0
        else -> if (k % 3 == 0) 1 else 0 // stripes
    }

    fun slotColor(main: Int, second: Int, slot: Int): Int = when {
        slot == 0 -> main
        slot == 1 -> second
        slot < RAIN0 -> lerpColor(main, second, (slot - FADE0) / (FADE_STEPS - 1f))
        else -> RAINBOW[slot - RAIN0]
    }

    fun lerpColor(a: Int, b: Int, f: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt()
    )
}

/** Glow sprites for the player's skin; rebuilt only when the colours change. */
class SkinSprites {
    private val rainbow: Array<Bitmap> = Array(SkinPattern.RAIN_STEPS) { Sprites.makeSeg(SkinPattern.RAINBOW[it]) }
    var seg: Array<Bitmap> = emptyArray()
        private set
    lateinit var glow: Bitmap
        private set
    private var key = -1

    fun ensure(skin: SkinConfig) {
        val k = skin.main * 100 + skin.second
        if (k == key) return
        key = k
        val m = skin.mainColor
        val s = skin.secondColor
        seg = Array(SkinPattern.SLOTS) {
            if (it >= SkinPattern.RAIN0) rainbow[it - SkinPattern.RAIN0]
            else Sprites.makeSeg(SkinPattern.slotColor(m, s, it))
        }
        glow = Sprites.makeOrb(m)
    }
}

/** Small decorative particles (sparkles, hearts, stars, bubbles) left behind the player. */
class TrailPool(val max: Int) {
    val x = FloatArray(max); val y = FloatArray(max)
    val vx = FloatArray(max); val vy = FloatArray(max)
    val life = FloatArray(max); val maxLife = FloatArray(max)
    val size = FloatArray(max); val rot = FloatArray(max); val spin = FloatArray(max)
    val color = IntArray(max); val shape = IntArray(max)
    var n = 0
        private set

    fun clear() { n = 0 }

    fun spawn(px: Float, py: Float, sz: Float, c: Int, sh: Int) {
        if (n >= max) return
        val a = rnd(0f, TWO_PI)
        val sp = rnd(10f, 40f)
        x[n] = px; y[n] = py
        vx[n] = cos(a) * sp; vy[n] = sin(a) * sp
        val l = rnd(0.7f, 1.1f)
        life[n] = l; maxLife[n] = l
        size[n] = sz; rot[n] = rnd(0f, 360f); spin[n] = rnd(-120f, 120f)
        color[n] = c; shape[n] = sh
        n++
    }

    fun update(dt: Float) {
        var i = 0
        while (i < n) {
            life[i] -= dt
            if (life[i] <= 0f) {
                val l = n - 1
                x[i] = x[l]; y[i] = y[l]; vx[i] = vx[l]; vy[i] = vy[l]; life[i] = life[l]; maxLife[i] = maxLife[l]
                size[i] = size[l]; rot[i] = rot[l]; spin[i] = spin[l]; color[i] = color[l]; shape[i] = shape[l]
                n--
                continue
            }
            x[i] += vx[i] * dt; y[i] += vy[i] * dt; rot[i] += spin[i] * dt
            i++
        }
    }
}

/** Emits trail particles along a snake's body. */
class TrailEmitter {
    private var acc = 0f

    fun update(pool: TrailPool, s: Snake, skin: SkinConfig, t: Float, dt: Float) {
        pool.update(dt)
        if (skin.trail == SkinOpt.T_NONE || !s.alive) return
        acc += dt * (if (s.boosting) 30f else 14f)
        while (acc >= 1f) {
            acc -= 1f
            val n = s.segCount
            val k = if (n > 3) n / 4 + rndInt(n - n / 4) else n - 1
            val j = s.radius * 0.6f
            val c = if (skin.pattern == SkinOpt.P_RAINBOW) SkinPattern.RAINBOW[rndInt(SkinPattern.RAIN_STEPS)]
            else if (rnd() < 0.5f) skin.mainColor else skin.secondColor
            pool.spawn(s.segX[k] + rnd(-j, j), s.segY[k] + rnd(-j, j), s.radius * rnd(1.0f, 1.5f), c, skin.trail)
        }
    }
}
