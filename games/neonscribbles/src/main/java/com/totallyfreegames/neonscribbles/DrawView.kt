package com.totallyfreegames.neonscribbles

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowInsets
import kotlin.math.min

/**
 * The SurfaceView and its render thread. Unlike an arcade game it only draws when something
 * changed or an animation is running; otherwise the thread idles.
 */
@SuppressLint("ViewConstructor")
class DrawView(ctx: Context, private val s: Scribbles) : SurfaceView(ctx), SurfaceHolder.Callback, Runnable {
    private val chrome = Chrome(resources.displayMetrics.density)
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
            if (width > 0) synchronized(s) { s.setScreen(width, height, insetL, insetR) }
        }
        return super.onApplyWindowInsets(insets)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        s.dirty = true
        startIfReady()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        synchronized(s) { s.setScreen(width, height, insetL, insetR) }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopThread()
    }

    fun resume() {
        resumed = true
        s.dirty = true
        startIfReady()
    }

    fun pause() {
        resumed = false
        stopThread()
    }

    private fun startIfReady() {
        if (!surfaceReady || !resumed || running) return
        running = true
        thread = Thread(this, "scribbles-render").also { it.start() }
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
            val need = synchronized(s) {
                s.update(dt)
                s.needsFrame()
            }
            if (!need) {
                try {
                    Thread.sleep(10)
                } catch (_: InterruptedException) {
                }
                continue
            }
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: Exception) {
                null
            } ?: continue
            // Post inside the lock: posting uploads the page bitmap to the GPU, and if a stroke,
            // fill or undo changed the bitmap mid-upload the GPU would keep a torn copy.
            synchronized(s) {
                try {
                    s.dirty = false
                    chrome.draw(canvas, s)
                } finally {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        synchronized(s) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val i = e.actionIndex
                    s.pointerDown(e.getPointerId(i), e.getX(i), e.getY(i))
                }
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until e.pointerCount) {
                        val id = e.getPointerId(i)
                        // include batched points so fast strokes stay smooth
                        for (h in 0 until e.historySize) s.pointerMove(id, e.getHistoricalX(i, h), e.getHistoricalY(i, h))
                        s.pointerMove(id, e.getX(i), e.getY(i))
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val i = e.actionIndex
                    s.pointerUp(e.getPointerId(i), e.getX(i), e.getY(i))
                }
                MotionEvent.ACTION_CANCEL -> s.cancelPointers()
            }
        }
        return true
    }
}
