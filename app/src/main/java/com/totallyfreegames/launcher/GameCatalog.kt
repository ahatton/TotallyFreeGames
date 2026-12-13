package com.totallyfreegames.launcher

import com.totallyfreegames.core.GameInfo
import com.totallyfreegames.glowmirrors.GlowMirrorsGame
import com.totallyfreegames.neonlinks.NeonLinksGame
import com.totallyfreegames.neonnoodle.NeonNoodleGame
import com.totallyfreegames.neonplop.NeonPlopGame
import com.totallyfreegames.neonracers.NeonRacersGame
import com.totallyfreegames.neonscribbles.NeonScribblesGame
import com.totallyfreegames.neonwhiskers.NeonWhiskersGame

/**
 * The games on the picker, in card order. Each game lives in its own module under games/
 * and provides a [GameInfo] object; adding a game here is the only change the app needs.
 */
object GameCatalog {
    val games: List<GameInfo> = listOf(
        NeonNoodleGame,
        NeonScribblesGame,
        NeonWhiskersGame,
        NeonRacersGame,
        NeonLinksGame,
        NeonPlopGame,
        GlowMirrorsGame,
    )
}
