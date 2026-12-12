package com.totallyfreegames.neonplop

import android.content.SharedPreferences

/** One Poop Pal choice: its name and the stars needed to unlock it (0 = free). */
class PalItem(val name: String, val cost: Int)

/** Poop Pal: the dress-up tabs and their items, in display order. */
object Pal {
    const val COLOUR = 0
    const val EYES = 1
    const val HAT = 2
    const val EXTRA = 3
    const val FART = 4
    const val TRAIL = 5

    val TAB_NAMES = arrayOf("Colour", "Eyes", "Hat", "Extras", "Fart", "Trail")

    // Colour indices
    const val C_RAINBOW = 5
    const val C_GOLD = 6
    val COLOURS = intArrayOf(
        0xFFFF8A3D.toInt(), 0xFFFF4FD8.toInt(), 0xFF4CFF7A.toInt(), 0xFF3DD8FF.toInt(),
        0xFFB07CFF.toInt(), 0xFFFF8A3D.toInt(), 0xFFFFD23D.toInt(),
    )

    // Eyes
    const val E_NORMAL = 0; const val E_GOOGLY = 1; const val E_SLEEPY = 2
    const val E_ANGRY = 3; const val E_HEARTS = 4; const val E_STARRY = 5
    // Hats
    const val H_NONE = 0; const val H_CROWN = 1; const val H_PARTY = 2; const val H_COWBOY = 3
    const val H_PROPELLER = 4; const val H_BOW = 5; const val H_CHEF = 6; const val H_HALO = 7
    // Extras
    const val X_NONE = 0; const val X_MOUSTACHE = 1; const val X_SHADES = 2; const val X_BOWTIE = 3; const val X_TONGUE = 4
    // Farts (also the Sfx order)
    const val F_SILENT = 5
    // Trails
    const val T_STINK = 0; const val T_SPARKLES = 1; const val T_BUBBLES = 2; const val T_HEARTS = 3; const val T_RAINBOW = 4

    val ITEMS: Array<Array<PalItem>> = arrayOf(
        arrayOf(
            PalItem("Orange", 0), PalItem("Pink", 0), PalItem("Green", 0), PalItem("Blue", 10),
            PalItem("Purple", 25), PalItem("Rainbow", 45), PalItem("Gold", 55),
        ),
        arrayOf(
            PalItem("Normal", 0), PalItem("Googly", 0), PalItem("Sleepy", 0),
            PalItem("Angry", 10), PalItem("Hearts", 25), PalItem("Starry", 40),
        ),
        arrayOf(
            PalItem("None", 0), PalItem("Crown", 0), PalItem("Party hat", 0), PalItem("Cowboy", 5),
            PalItem("Propeller", 20), PalItem("Bow", 35), PalItem("Chef", 35), PalItem("Halo", 50),
        ),
        arrayOf(
            PalItem("None", 0), PalItem("Moustache", 0), PalItem("Shades", 15),
            PalItem("Bow tie", 30), PalItem("Tongue", 40),
        ),
        arrayOf(
            PalItem("Squeaky", 0), PalItem("Trumpet", 0), PalItem("Tuba", 5), PalItem("Raspberry", 0),
            PalItem("Tiny toot", 20), PalItem("Silent!", 50),
        ),
        arrayOf(
            PalItem("Stink", 0), PalItem("Sparkles", 0), PalItem("Bubbles", 15),
            PalItem("Hearts", 30), PalItem("Rainbow", 45),
        ),
    )

    /** Items that unlock when the star total goes from [before] to [after]. */
    fun newlyUnlocked(before: Int, after: Int): List<PalItem> =
        ITEMS.flatMap { tab -> tab.filter { it.cost in (before + 1)..after } }
}

/** The player's Poop Pal choices: one index per tab. */
class PalConfig(val pick: IntArray = IntArray(Pal.ITEMS.size)) {
    val colour get() = pick[Pal.COLOUR]
    val eyes get() = pick[Pal.EYES]
    val hat get() = pick[Pal.HAT]
    val extra get() = pick[Pal.EXTRA]
    val fart get() = pick[Pal.FART]
    val trail get() = pick[Pal.TRAIL]

    fun copyWith(tab: Int, item: Int) = PalConfig(pick.copyOf().also { it[tab] = item })

    fun save(e: SharedPreferences.Editor) { e.putString("pal", pick.joinToString(",")) }

    /** Sets any choice that is still locked at [stars] back to its default. */
    fun dropLocked(stars: Int) {
        for (tab in pick.indices) if (Pal.ITEMS[tab][pick[tab]].cost > stars) pick[tab] = 0
    }

    companion object {
        fun load(p: SharedPreferences): PalConfig {
            val parts = (p.getString("pal", "") ?: "").split(",")
            val c = PalConfig()
            for (tab in c.pick.indices) {
                c.pick[tab] = (parts.getOrNull(tab)?.toIntOrNull() ?: 0).coerceIn(0, Pal.ITEMS[tab].size - 1)
            }
            return c
        }
    }
}
