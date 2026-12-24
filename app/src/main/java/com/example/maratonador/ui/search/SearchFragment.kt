package com.example.maratonador.ui.search

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.MovieDetailActivity
import com.example.maratonador.R
import com.example.maratonador.ShowDetailActivity
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TrendingMediaUi
import com.example.maratonador.data.model.toShowUi
import com.example.maratonador.data.model.toUi
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaActionsController
import com.example.maratonador.ui.trending.TrendingMediaAdapter
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class SearchFragment : Fragment(R.layout.fragment_search) {

    private val isShows: Boolean
        get() = arguments?.getBoolean(ARG_SHOWS) == true

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var searchInput: TextInputEditText

    private var searchJob: Job? = null
    private var providersJob: Job? = null
    private val logosById = mutableMapOf<Int, List<String>>()
    private var currentResults: List<TrendingMediaUi> = emptyList()

    private val actions: MediaActionsController by lazy {
        MediaActionsController(requireContext(), viewLifecycleOwner.lifecycleScope, shows = isShows)
    }

    private val adapter: TrendingMediaAdapter by lazy {
        TrendingMediaAdapter(
            dimWatched = !isShows,
            onMenuClick = { item, anchor ->
                actions.show(
                    anchor,
                    CollectionPart(
                        id = item.tmdbId,
                        title = item.title,
                        mediaType = if (isShows) "show" else "movie",
                    ),
                )
            },
        ) { item ->
            if (isShows) {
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
        searchInput = view.findViewById(R.id.et_search)
        if (isShows) {
            view.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.search_layout)
                .hint = getString(R.string.search_hint_shows)
        }
        view.findViewById<Button>(R.id.btn_retry).isVisible = false

        recyclerView.layoutManager = GridLayoutManager(requireContext(), GRID_SPAN_COUNT)
        recyclerView.adapter = adapter

        searchInput.doAfterTextChanged { text -> onQueryChanged(text?.toString().orEmpty().trim()) }
        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                requireContext().getSystemService(InputMethodManager::class.java)
                    .hideSoftInputFromWindow(searchInput.windowToken, 0)
                true
            } else {
                false
            }
        }

        showPrompt()
        viewLifecycleOwner.lifecycleScope.launch { actions.refreshWatchlist() }
        if (!isShows) {
            viewLifecycleOwner.lifecycleScope.launch {
                WatchedMoviesStore.watched.collect { adapter.notifyDataSetChanged() }
            }
        }
    }

    private fun onQueryChanged(query: String) {
        searchJob?.cancel()
        providersJob?.cancel()
        if (query.isEmpty()) {
            currentResults = emptyList()
            adapter.submitList(emptyList())
            showPrompt()
            return
        }
        searchJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            progressBar.isVisible = true
            errorContainer.isVisible = false
            recyclerView.isVisible = false
            runCatching {
                if (isShows) {
                    TraktClient.api.searchShows(query).mapNotNull { it.toShowUi() }
                } else {
                    val results = TraktClient.api.searchMovies(query).mapNotNull { it.toUi() }
                    WatchedMoviesStore.ensureLoaded(requireContext().applicationContext)
                    results
                }
            }.onSuccess { results ->
                if (results.isEmpty()) {
                    showMessage(getString(R.string.watchlist_no_results))
                } else {
                    showResults(results)
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                showMessage(
                    getString(
                        R.string.trending_search_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun showResults(results: List<TrendingMediaUi>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        currentResults = results
        adapter.submitList(results.withLogos()) { recyclerView.scrollToPosition(0) }
        loadProviders(results)
    }

    private fun List<TrendingMediaUi>.withLogos(): List<TrendingMediaUi> =
        map { it.copy(providerLogos = logosById[it.tmdbId]?.takeIf { logos -> logos.isNotEmpty() }) }

    private fun loadProviders(results: List<TrendingMediaUi>) {
        val missing = results.map { it.tmdbId }.filter { it !in logosById }
        if (missing.isEmpty()) return
        providersJob = viewLifecycleOwner.lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            coroutineScope {
                missing.map { id ->
                    async {
                        val info = semaphore.withPermit {
                            if (isShows) WatchProviders.show(id) else WatchProviders.movie(id)
                        }
                        logosById[id] = info?.previewLogos().orEmpty()
                    }
                }.awaitAll()
            }
            adapter.submitList(currentResults.withLogos())
        }
    }

    private fun showPrompt() {
        showMessage(getString(if (isShows) R.string.search_prompt_shows else R.string.search_prompt))
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    override fun onDestroyView() {
        searchJob?.cancel()
        providersJob?.cancel()
        super.onDestroyView()
    }

    companion object {
        private const val ARG_SHOWS = "shows"

        fun newInstance(shows: Boolean) = SearchFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOWS, shows) }
        }

        private const val GRID_SPAN_COUNT = 2
        private const val SEARCH_DEBOUNCE_MS = 400L
        private const val MAX_PARALLEL_REQUESTS = 6
    }
}
