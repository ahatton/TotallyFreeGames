package com.totallyfreegames.neonscribbles

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import com.totallyfreegames.core.hideSystemBars
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NeonScribblesActivity : Activity() {
    private lateinit var audio: Audio
    private lateinit var scribbles: Scribbles
    private lateinit var view: DrawView
    private var pendingSave: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        audio = Audio(applicationContext)
        scribbles = Scribbles(
            getSharedPreferences("neon_scribbles", Context.MODE_PRIVATE), audio, resources.displayMetrics.density
        )
        scribbles.onExit = { finish() }
        // Called inside the lock on the UI thread; post so saving runs outside it.
        scribbles.onSave = { bmp -> view.post { save(bmp) } }
        view = DrawView(this, scribbles)
        setContentView(view)
        hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        view.resume()
    }

    override fun onPause() {
        synchronized(scribbles) { scribbles.onAppPause() }
        view.pause()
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
        val handled = synchronized(scribbles) { scribbles.onBack() }
        @Suppress("DEPRECATION")
        if (!handled) super.onBackPressed()
    }

    // ---- saving to Photos ----

    private fun save(bmp: Bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingSave = bmp
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
            return
        }
        Thread({
            val ok = try {
                writeImage(bmp)
                true
            } catch (_: Exception) {
                false
            }
            synchronized(scribbles) { scribbles.saveDone(ok) }
        }, "scribbles-save").start()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_STORAGE) return
        val bmp = pendingSave ?: return
        pendingSave = null
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) save(bmp)
        else synchronized(scribbles) { scribbles.saveDone(false) }
    }

    private fun writeImage(bmp: Bitmap) {
        val name = "Neon Scribbles " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date()) + ".png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Neon Scribbles")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Couldn't create image")
            try {
                contentResolver.openOutputStream(uri).use { out ->
                    if (out == null || !bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) error("Couldn't write image")
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            } catch (e: Exception) {
                contentResolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Neon Scribbles")
            dir.mkdirs()
            val f = File(dir, name)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            MediaScannerConnection.scanFile(this, arrayOf(f.path), arrayOf("image/png"), null)
        }
    }

    companion object {
        private const val REQ_STORAGE = 7
    }
}
