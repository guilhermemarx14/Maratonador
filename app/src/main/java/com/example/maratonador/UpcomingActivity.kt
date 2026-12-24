package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.UpcomingEpisode
import com.example.maratonador.data.remote.UpcomingLoader
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.history.HistoryHeaderAdapter
import com.example.maratonador.ui.media.MediaListAdapter
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class UpcomingActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private val auth by lazy { TraktAuthRepository(applicationContext) }
    private val concatAdapter = ConcatAdapter()
    private val dayAdapters = mutableListOf<Pair<List<UpcomingEpisode>, MediaListAdapter>>()
    private var providerLogos: Map<Int, List<String>> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_collection)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.collection_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = getString(R.string.upcoming_title)
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        recyclerView = findViewById(R.id.rv_collection_movies)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = concatAdapter

        findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
    }

    private fun load() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false

        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.to_watch_sign_in_required))
                return@launch
            }
            try {
                val items = UpcomingLoader.load("Bearer $token", onePerShow = false)
                if (items.isEmpty()) showMessage(getString(R.string.upcoming_empty)) else showDays(items)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showMessage(
                    getString(
                        R.string.upcoming_error,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun showDays(items: List<UpcomingEpisode>) {
        concatAdapter.adapters.toList().forEach { concatAdapter.removeAdapter(it) }
        dayAdapters.clear()
        items.groupBy { it.airDate }.forEach { (date, episodes) ->
            concatAdapter.addAdapter(HistoryHeaderAdapter(dayTitle(date)))
            val adapter = MediaListAdapter(dimWatched = false, providersAtBottom = true) { part ->
                startActivity(ShowDetailActivity.createIntent(this, part.id, part.title))
            }
            adapter.submitList(episodes.map { it.toPart() })
            dayAdapters += episodes to adapter
            concatAdapter.addAdapter(adapter)
        }
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        loadProviders(items)
    }

    private fun loadProviders(items: List<UpcomingEpisode>) {
        lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            val logos = coroutineScope {
                items.map { it.showTmdbId }.distinct()
                    .map { id ->
                        async { semaphore.withPermit { id to WatchProviders.show(id)?.streamingLogos().orEmpty() } }
                    }
                    .awaitAll()
            }.filter { it.second.isNotEmpty() }.toMap()
            if (logos.isEmpty()) return@launch
            providerLogos = logos
            dayAdapters.forEach { (episodes, adapter) -> adapter.submitList(episodes.map { it.toPart() }) }
        }
    }

    private fun UpcomingEpisode.toPart() = CollectionPart(
        id = showTmdbId,
        title = title,
        overview = episodeLine(),
        footnote = if (providerLogos[showTmdbId].isNullOrEmpty()) whereLine() else airTime?.format(TIME_FORMAT),
        providerLogos = providerLogos[showTmdbId],
        posterPath = posterUrl,
        mediaType = "show",
    )

    private fun UpcomingEpisode.episodeLine(): String? =
        listOfNotNull(episodeLabel.takeIf { it.isNotEmpty() }, episodeTitle)
            .joinToString(" • ")
            .takeIf { it.isNotEmpty() }

    private fun UpcomingEpisode.whereLine(): String? {
        val time = airTime?.format(TIME_FORMAT)
        return when {
            time != null && network != null -> getString(R.string.upcoming_time_at_network, time, network)
            time != null -> time
            else -> network
        }
    }

    private fun dayTitle(date: LocalDate): String {
        val today = LocalDate.now()
        return when (date) {
            today -> getString(R.string.history_today)
            today.plusDays(1) -> getString(R.string.upcoming_tomorrow_header)
            else -> DAY_FORMAT.format(date)
        }
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    companion object {
        private const val MAX_PARALLEL_REQUESTS = 6
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private val DAY_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.ENGLISH)

        fun createIntent(context: Context): Intent = Intent(context, UpcomingActivity::class.java)
    }
}
