package com.example.maratonador.ui.trending

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.MovieDetailActivity
import com.example.maratonador.R
import com.example.maratonador.ShowDetailActivity
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TrendingMediaUi
import com.example.maratonador.data.model.toUi
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaActionsController
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class TrendingFragment : Fragment(R.layout.fragment_trending) {

    private val isSeries: Boolean
        get() = requireArguments().getBoolean(ARG_IS_SERIES)

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private val logosById = mutableMapOf<Int, List<String>>()
    private var currentItems: List<TrendingMediaUi> = emptyList()
    private var providersJob: Job? = null

    private val actions: MediaActionsController by lazy {
        MediaActionsController(requireContext(), viewLifecycleOwner.lifecycleScope, shows = isSeries)
    }

    private val adapter: TrendingMediaAdapter by lazy {
        TrendingMediaAdapter(
            dimWatched = !isSeries,
            onMenuClick = { item, anchor ->
                actions.show(
                    anchor,
                    CollectionPart(
                        id = item.tmdbId,
                        title = item.title,
                        mediaType = if (isSeries) "show" else "movie",
                    ),
                )
            },
        ) { item ->
            if (isSeries) {
                startActivity(ShowDetailActivity.createIntent(requireContext(), item.tmdbId, item.title))
            } else {
                startActivity(
                    MovieDetailActivity.createIntent(requireContext(), item.tmdbId, item.title, item.traktId),
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        recyclerView = view.findViewById(R.id.rv_trending)

        recyclerView.layoutManager = GridLayoutManager(requireContext(), GRID_SPAN_COUNT)
        recyclerView.adapter = adapter

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
        viewLifecycleOwner.lifecycleScope.launch { actions.refreshWatchlist() }
        if (!isSeries) {
            viewLifecycleOwner.lifecycleScope.launch {
                WatchedMoviesStore.watched.collect { adapter.notifyDataSetChanged() }
            }
        }
    }

    private fun load() {
        showLoading()
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                if (isSeries) {
                    TraktClient.api.getTrendingShows().mapNotNull { it.toUi() }
                } else {
                    val movies = TraktClient.api.getTrendingMovies().mapNotNull { it.toUi() }
                    WatchedMoviesStore.ensureLoaded(requireContext().applicationContext)
                    movies
                }
            }.onSuccess { items ->
                showItems(items)
            }.onFailure { throwable ->
                showError(throwable.localizedMessage ?: throwable.javaClass.simpleName)
            }
        }
    }

    private fun showLoading() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false
    }

    private fun showItems(items: List<TrendingMediaUi>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        currentItems = items
        adapter.submitList(items.withLogos())
        loadProviders(items)
    }

    private fun List<TrendingMediaUi>.withLogos(): List<TrendingMediaUi> =
        map { it.copy(providerLogos = logosById[it.tmdbId]?.takeIf { logos -> logos.isNotEmpty() }) }

    private fun loadProviders(items: List<TrendingMediaUi>) {
        val missing = items.map { it.tmdbId }.filter { it !in logosById }
        if (missing.isEmpty()) return
        providersJob?.cancel()
        providersJob = viewLifecycleOwner.lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            coroutineScope {
                missing.map { id ->
                    async {
                        val info = semaphore.withPermit {
                            if (isSeries) WatchProviders.show(id) else WatchProviders.movie(id)
                        }
                        logosById[id] = info?.previewLogos().orEmpty()
                    }
                }.awaitAll()
            }
            adapter.submitList(currentItems.withLogos())
        }
    }

    private fun showError(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = getString(
            if (isSeries) R.string.trending_shows_error else R.string.trending_error,
            message,
        )
    }

    companion object {
        private const val ARG_IS_SERIES = "is_series"
        private const val GRID_SPAN_COUNT = 2
        private const val MAX_PARALLEL_REQUESTS = 6

        fun newInstance(isSeries: Boolean) = TrendingFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_IS_SERIES, isSeries) }
        }
    }
}
