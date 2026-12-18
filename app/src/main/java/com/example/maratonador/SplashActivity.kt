package com.example.maratonador

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.maratonador.data.auth.TraktAuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContentView(R.layout.activity_splash)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.splash_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        animateSplashElements()
        routeAfterSplash()
    }

    private fun routeAfterSplash() {
        val repository = TraktAuthRepository(this)
        lifecycleScope.launch {
            val startedAt = System.currentTimeMillis()
            val authenticated = repository.isConfigured && repository.ensureValidSession()
            val remaining = SPLASH_DURATION_MS - (System.currentTimeMillis() - startedAt)
            if (remaining > 0) delay(remaining)

            val target = if (authenticated) MainActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@SplashActivity, target))
            finish()
        }
    }

    private fun animateSplashElements() {
        val logo = findViewById<View>(R.id.iv_splash_logo)
        val title = findViewById<View>(R.id.tv_splash_title)
        val interpolator = DecelerateInterpolator()

        logo.alpha = 0f
        logo.scaleX = 0.85f
        logo.scaleY = 0.85f
        logo.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(550L)
            .setInterpolator(interpolator)
            .start()

        title.alpha = 0f
        title.translationY = 24f
        title.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(150L)
            .setDuration(550L)
            .setInterpolator(interpolator)
            .start()
    }

    private companion object {
        const val SPLASH_DURATION_MS = 2000L
    }
}
