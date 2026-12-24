package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.providers.WatchProviderList
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.launch
import java.util.Locale

class WatchProvidersActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_watch_providers)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.providers_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val tmdbId = intent.getIntExtra(EXTRA_ID, -1)
        val isShow = intent.getBooleanExtra(EXTRA_IS_SHOW, false)
        if (tmdbId == -1) {
            finish()
            return
        }

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
        val progress = findViewById<ProgressBar>(R.id.progress_bar)
        val content = findViewById<View>(R.id.providers_scroll)
        val empty = findViewById<TextView>(R.id.tv_empty)
        val region = findViewById<TextView>(R.id.tv_region)
        val list = findViewById<LinearLayout>(R.id.providers_list)

        lifecycleScope.launch {
            val info = if (isShow) WatchProviders.show(tmdbId) else WatchProviders.movie(tmdbId)
            progress.isVisible = false
            if (info == null) {
                empty.isVisible = true
                return@launch
            }
            region.text = getString(
                R.string.watch_providers_region,
                Locale("", info.region).displayCountry.ifBlank { info.region },
            )
            WatchProviderList.render(list, info)
            content.isVisible = true
        }
    }

    companion object {
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_IS_SHOW = "extra_is_show"
        private const val EXTRA_TITLE = "extra_title"

        fun createIntent(context: Context, tmdbId: Int, isShow: Boolean, title: String): Intent =
            Intent(context, WatchProvidersActivity::class.java).apply {
                putExtra(EXTRA_ID, tmdbId)
                putExtra(EXTRA_IS_SHOW, isShow)
                putExtra(EXTRA_TITLE, title)
            }
    }
}
