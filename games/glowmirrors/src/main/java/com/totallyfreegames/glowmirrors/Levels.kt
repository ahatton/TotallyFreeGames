package com.totallyfreegames.glowmirrors

/**
 * The five packs of 15 levels. Map tokens are explained in [Level.parse].
 * LevelCheckTest proves every level can be solved and isn't solved at the start.
 * Changing a level changes its par, so saved stars may no longer match; avoid after release.
 */
object Levels {
    const val PER_PACK = 15

    val PACK_NAMES = arrayOf("Basics", "Colours", "Splitters", "Portals", "Mix")

    private val cache = HashMap<Int, Level>()

    fun get(pack: Int, index: Int): Level =
        cache.getOrPut(pack * 100 + index) { Level.parse(pack, index, MAPS[pack][index]) }

    val MAPS: Array<Array<String>> = arrayOf(MAPS_BASICS, MAPS_COLOURS, MAPS_SPLITTERS, MAPS_PORTALS, MAPS_MIX)
}
