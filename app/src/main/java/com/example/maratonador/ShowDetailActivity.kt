package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import coil.load
import com.example.maratonador.data.model.TvShow
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.providers.WatchProvidersSection
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ShowDetailActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var scroll: View

    private var showId: Int = INVALID_ID
    private var showName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_show_detail)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.show_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        showId = intent.getIntExtra(EXTRA_SHOW_ID, INVALID_ID)
        showName = intent.getStringExtra(EXTRA_SHOW_NAME).orEmpty()
        if (showId == INVALID_ID) {
            finish()
            return
        }

        toolbar = findViewById(R.id.toolbar)
        toolbar.title = showName
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        scroll = findViewById(R.id.show_scroll)
        findViewById<Button>(R.id.btn_retry).setOnClickListener { loadShow() }
        loadShow()
    }

    private fun loadShow() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        scroll.isVisible = false
        lifecycleScope.launch {
            runCatching { TmdbClient.api.getTvShow(showId) }
                .onSuccess { show -> bind(show) }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    progressBar.isVisible = false
                    errorContainer.isVisible = true
                    errorText.text = getString(
                        R.string.show_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    )
                }
        }
    }

    private fun bind(show: TvShow) {
        progressBar.isVisible = false
        scroll.isVisible = true
        showName = show.name
        toolbar.title = show.name

        findViewById<ImageView>(R.id.iv_show_backdrop)
            .load(TmdbClient.imageUrl(show.backdropPath ?: show.posterPath, size = "w780")) { crossfade(true) }
        val posterImage = findViewById<ImageView>(R.id.iv_show_poster)
        posterImage.load(TmdbClient.imageUrl(show.posterPath, size = "w342")) { crossfade(true) }
        posterImage.contentDescription = getString(R.string.movie_poster_description, show.name)
        posterImage.setOnClickListener {
            val url = TmdbClient.imageUrl(show.posterPath, size = ORIGINAL_SIZE) ?: return@setOnClickListener
            startActivity(FullscreenImageActivity.createIntent(this, url, show.name))
        }

        findViewById<TextView>(R.id.tv_show_title).text = show.name
        findViewById<TextView>(R.id.tv_show_tagline).apply {
            text = show.tagline
            isVisible = !show.tagline.isNullOrBlank()
        }
        findViewById<TextView>(R.id.tv_show_metadata).text = listOfNotNull(
            show.firstAirDate?.takeIf { it.isNotBlank() }?.let { getString(R.string.show_first_aired, it) },
            show.numberOfSeasons.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.show_seasons, it, it) },
            show.status?.takeIf { it.isNotBlank() },
        ).joinToString(" \u2022 ")
        findViewById<TextView>(R.id.tv_show_rating).apply {
            text = getString(R.string.movie_rating_format, show.voteAverage, show.voteCount)
            isVisible = show.voteCount > 0
        }
        findViewById<TextView>(R.id.tv_show_genres).apply {
            text = show.genres.joinToString(" \u2022 ") { it.name }
            isVisible = show.genres.isNotEmpty()
        }
        findViewById<TextView>(R.id.tv_show_overview).text =
            show.overview?.takeIf { it.isNotBlank() } ?: getString(R.string.show_no_overview)

        findViewById<View>(R.id.btn_episodes).setOnClickListener {
            startActivity(EpisodesActivity.createIntent(this, show.id, show.name))
        }

        val providers = WatchProvidersSection(findViewById(R.id.watch_providers_section)) {
            startActivity(WatchProvidersActivity.createIntent(this, show.id, true, show.name))
        }
        lifecycleScope.launch { providers.bind(WatchProviders.show(show.id)) }
    }

    companion object {
        private const val EXTRA_SHOW_ID = "extra_show_id"
        private const val EXTRA_SHOW_NAME = "extra_show_name"
        private const val INVALID_ID = -1
        private const val ORIGINAL_SIZE = "original"

        fun createIntent(context: Context, showId: Int, showName: String): Intent =
            Intent(context, ShowDetailActivity::class.java).apply {
                putExtra(EXTRA_SHOW_ID, showId)
                putExtra(EXTRA_SHOW_NAME, showName)
            }
    }
}
