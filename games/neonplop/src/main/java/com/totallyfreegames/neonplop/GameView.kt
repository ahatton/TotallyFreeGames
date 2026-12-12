package com.totallyfreegames.neonplop

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowInsets
import kotlin.math.ceil
import kotlin.math.min

/** The SurfaceView game loop (fixed 60 Hz sub-steps) and touch input. */
@SuppressLint("ViewConstructor")
class GameView(ctx: Context, private val game: Game) : SurfaceView(ctx), SurfaceHolder.Callback, Runnable {
    private val renderer = Renderer(resources.displayMetrics.density)
    private var thread: Thread? = null
    @Volatile private var running = false
    private var surfaceReady = false
    private var resumed = false
    private var insetL = 0f
    private var insetR = 0f

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val cut = insets.displayCutout
            insetL = (cut?.safeInsetLeft ?: 0).toFloat()
            insetR = (cut?.safeInsetRight ?: 0).toFloat()
            if (width > 0) synchronized(game) {
                game.setScreen(width, height, resources.displayMetrics.density, insetL, insetR)
            }
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        startIfReady()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        synchronized(game) {
            game.setScreen(width, height, resources.displayMetrics.density, insetL, insetR)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopThread()
    }

    fun resume() {
        resumed = true
        startIfReady()
    }

    fun pause() {
        resumed = false
        stopThread()
    }

    private fun startIfReady() {
        if (!surfaceReady || !resumed || running) return
        running = true
        thread = Thread(this, "plop-loop").also { it.start() }
    }

    private fun stopThread() {
        running = false
        val t = thread ?: return
        thread = null
        try {
            t.join(1000)
        } catch (_: InterruptedException) {
        }
    }

    override fun run() {
        var last = System.nanoTime()
        while (running) {
            val now = System.nanoTime()
            val dt = min((now - last) / 1e9f, 0.05f)
            last = now
            val steps = ceil(dt / (1f / 60f)).toInt().coerceAtLeast(1)
            val sub = dt / steps
            synchronized(game) {
                for (i in 0 until steps) game.update(sub)
            }
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: Exception) {
                null
            } ?: continue
            try {
                synchronized(game) { renderer.draw(canvas, game) }
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        synchronized(game) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val i = e.actionIndex
                    game.pointerDown(e.getPointerId(i), e.getX(i), e.getY(i))
                }
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until e.pointerCount) {
                        // replay the in-between points for smooth aiming
                        for (hI in 0 until e.historySize) {
                            game.pointerMove(e.getPointerId(i), e.getHistoricalX(i, hI), e.getHistoricalY(i, hI))
                        }
                        game.pointerMove(e.getPointerId(i), e.getX(i), e.getY(i))
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val i = e.actionIndex
                    game.pointerUp(e.getPointerId(i), e.getX(i), e.getY(i))
                }
                MotionEvent.ACTION_CANCEL -> game.cancelPointers()
            }
        }
        return true
    }
}
