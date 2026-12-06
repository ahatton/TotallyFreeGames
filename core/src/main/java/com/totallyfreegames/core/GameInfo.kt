package com.totallyfreegames.core

import android.app.Activity
import android.graphics.Canvas
import android.graphics.RectF

/**
 * What a game tells the launcher about itself. Each game module has one `object` implementing
 * this (e.g. `NeonNoodleGame`), and the app lists those objects in `GameCatalog`.
 */
interface GameInfo {
    /** Shown on the card. */
    val title: String
    val tagline: String
    /** Card outline glow colour (ARGB). */
    val accent: Int
    /** Started when the card is tapped. Declare it in the game module's AndroidManifest.xml. */
    val activity: Class<out Activity>

    /** Draws the card's animated preview into [area]; [t] is seconds since the launcher opened. */
    fun drawPreview(c: Canvas, area: RectF, t: Float)
}
