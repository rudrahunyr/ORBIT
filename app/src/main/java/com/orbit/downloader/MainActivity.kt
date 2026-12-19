package com.orbit.downloader

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var etUrl: EditText
    private lateinit var btnPaste: MaterialButton
    private lateinit var btnDownload: ImageView
    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar
    private var isDownloading = false
    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.etUrl)
        btnPaste = findViewById(R.id.btnPaste)
        btnDownload = findViewById(R.id.btnDownload)
        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)

        checkStoragePermission()
        updateEngine()

        btnPaste.setOnClickListener {
            pasteFromClipboard()
        }

        btnDownload.setOnClickListener {
            if (isDownloading) return@setOnClickListener
            if (isUpdating) {
                Toast.makeText(this, "Engine update ho raha hai, 2 second ruko...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            var url = etUrl.text.toString().trim()
            if (url.isEmpty()) {
                pasteFromClipboard()
                url = etUrl.text.toString().trim()
            }

            if (url.isEmpty() || !url.startsWith("http")) {
                Toast.makeText(this, "Pehle koi valid video link paste karo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            startDownload(url)
        }
    }

    private fun updateEngine() {
        isUpdating = true
        tvStatus.text = "UPDATING ENGINE..."
        CoroutineScope(Dispatchers.IO).launch {
            try {
                YoutubeDL.getInstance().updateYoutubeDL(
                    applicationContext,
                    YoutubeDL.UpdateChannel.NIGHTLY
                )
            } catch (_: Exception) {
                // Ignore if offline or already up to date
            } finally {
                withContext(Dispatchers.Main) {
                    isUpdating = false
                    if (!isDownloading) {
                        tvStatus.text = "TAP TO DOWNLOAD"
                    }
                }
            }
        }
    }

    private fun pasteFromClipboard() {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString()?.trim() ?: ""
            etUrl.setText(text)
        } else {
            Toast.makeText(this, "Clipboard khali hai", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startDownload(url: String) {
        isDownloading = true
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 0
        tvStatus.text = "STARTING..."
        startRingAnimation()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val downloadDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "Orbit"
                )
                if (!downloadDir.exists()) downloadDir.mkdirs()

                val request = YoutubeDLRequest(url)
                request.addOption("-o", "${downloadDir.absolutePath}/%(title).50s_%(id)s.%(ext)s")
                request.addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                request.addOption("--merge-output-format", "mp4")

                YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                    val pct = progress.toInt().coerceIn(0, 100)
                    runOnUiThread {
                        progressBar.progress = pct
                        tvStatus.text = "DOWNLOADING $pct%"
                    }
                }

                downloadDir.listFiles()?.maxByOrNull { it.lastModified() }?.let { latestFile ->
                    MediaScannerConnection.scanFile(
                        applicationContext,
                        arrayOf(latestFile.absolutePath),
                        null,
                        null
                    )
                }

                withContext(Dispatchers.Main) {
                    tvStatus.text = "SAVED TO GALLERY ✓"
                    etUrl.text.clear()
                    Toast.makeText(this@MainActivity, "Video Downloads/Orbit mein save ho gayi!", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "FAILED - TRY AGAIN"
                    Toast.makeText(this@MainActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isDownloading = false
                    progressBar.visibility = View.GONE
                    btnDownload.clearAnimation()
                }
            }
        }
    }

    private fun startRingAnimation() {
        val rotate = RotateAnimation(
            0f, 360f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        )
        rotate.duration = 1800
        rotate.repeatCount = Animation.INFINITE
        rotate.interpolator = LinearInterpolator()
        btnDownload.startAnimation(rotate)
    }

    private fun checkStoragePermission() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    101
                )
            }
        }
    }
}
