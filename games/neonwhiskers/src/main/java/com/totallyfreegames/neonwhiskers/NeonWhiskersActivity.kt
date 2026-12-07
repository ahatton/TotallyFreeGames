package com.totallyfreegames.neonwhiskers

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import com.totallyfreegames.core.hideSystemBars

class NeonWhiskersActivity : Activity() {
    private lateinit var audio: Audio
    private lateinit var game: Game
    private lateinit var view: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        audio = Audio(applicationContext)
        game = Game(getSharedPreferences("neon_whiskers", Context.MODE_PRIVATE), audio)
        game.onExit = { runOnUiThread { finish() } }
        view = GameView(this, game)
        setContentView(view)
        hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        view.resume()
        audio.setMusicActive(true)
    }

    override fun onPause() {
        synchronized(game) { game.onAppPause() }
        view.pause()
        audio.setMusicActive(false)
        super.onPause()
    }

    override fun onDestroy() {
        audio.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val handled = synchronized(game) { game.onBack() }
        @Suppress("DEPRECATION")
        if (!handled) super.onBackPressed()
    }
}
