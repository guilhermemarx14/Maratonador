package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import coil.load

class FullscreenImageActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContentView(R.layout.activity_fullscreen_image)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val url = intent.getStringExtra(EXTRA_IMAGE_URL)
        if (url.isNullOrBlank()) {
            finish()
            return
        }

        val imageView = findViewById<ImageView>(R.id.iv_fullscreen)
        val progress = findViewById<View>(R.id.fullscreen_progress)
        intent.getStringExtra(EXTRA_IMAGE_DESCRIPTION)?.let { imageView.contentDescription = it }

        imageView.load(url) {
            listener(
                onSuccess = { _, _ -> progress.isVisible = false },
                onError = { _, _ -> progress.isVisible = false },
            )
        }

        findViewById<View>(R.id.fullscreen_root).setOnClickListener { finish() }
    }

    companion object {
        private const val EXTRA_IMAGE_URL = "extra_image_url"
        private const val EXTRA_IMAGE_DESCRIPTION = "extra_image_description"

        fun createIntent(context: Context, imageUrl: String, description: String? = null): Intent =
            Intent(context, FullscreenImageActivity::class.java).apply {
                putExtra(EXTRA_IMAGE_URL, imageUrl)
                putExtra(EXTRA_IMAGE_DESCRIPTION, description)
            }
    }
}
