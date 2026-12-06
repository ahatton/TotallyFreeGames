package com.totallyfreegames.launcher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.widget.ScrollView
import com.totallyfreegames.core.hideSystemBars

/** App entry point: shows the game picker. Each game is its own Activity. */
class LauncherActivity : Activity() {
    private lateinit var launcher: LauncherView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launcher = LauncherView(this)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(7, 11, 26))
            isVerticalScrollBarEnabled = false
            addView(launcher)
        }
        setContentView(scroll)
        hideSystemBars(edgeToEdge = false)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars(edgeToEdge = false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars(edgeToEdge = false)
    }
}
