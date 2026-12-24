package com.example.maratonador.ui.watchlist

import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.MovieDetailActivity
import com.example.maratonador.R
import com.example.maratonador.ShowDetailActivity
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.hidden.HiddenMedia
import com.example.maratonador.data.hidden.HiddenMediaStore
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.toCollectionPart
import com.example.maratonador.data.model.toShowPart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.media.MediaListAdapter
import com.example.maratonador.ui.media.MediaActionsController
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Locale

class WatchlistFragment : Fragment(R.layout.fragment_watchlist) {

    private val isShows: Boolean
        get() = arguments?.getBoolean(ARG_SHOWS) == true

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private lateinit var searchInput: TextInputEditText
    private lateinit var searchLayout: TextInputLayout
    private lateinit var searchFab: FloatingActionButton

    private lateinit var orderButton: MaterialButton

    private enum class Order(val labelRes: Int) {
        RELEASE_NEWEST(R.string.order_release_newest),
        RELEASE_OLDEST(R.string.order_release_oldest),
        RATING_HIGH(R.string.order_rating_high),
        RATING_LOW(R.string.order_rating_low),
        TITLE_AZ(R.string.order_title_az),
        TITLE_ZA(R.string.order_title_za),
        ADDED_RECENT(R.string.order_added_recent),
        ADDED_OLDEST(R.string.order_added_oldest),
    }

    private var order = Order.RELEASE_NEWEST
    private var scrollToTopOnNextSubmit = false
    private val listedAt = mutableMapOf<Int, String>()
    private val traktIds = mutableMapOf<Int, Int?>()
    private var allMovies: List<CollectionPart> = emptyList()
    private var loaded = false
    private val logosById = mutableMapOf<Int, List<String>>()
    private var providersJob: Job? = null

    private val actions: MediaActionsController by lazy {
        MediaActionsController(
            requireContext(),
            viewLifecycleOwner.lifecycleScope,
            onWatchlistChanged = { part, inWatchlist ->
                if (!inWatchlist) removeFromList(part)
            },
            onWatched = { part -> removeFromList(part) },
            onHide = { part ->
                HiddenMediaStore.hide(HiddenMedia(part, traktIds[part.id]))
            },
            shows = isShows,
        )
    }

    private fun removeFromList(part: CollectionPart) {
        allMovies = allMovies.filterNot { it.id == part.id }
        HiddenMediaStore.unhide(part.id)
        applyFilter()
    }

    private val adapter: MediaListAdapter = MediaListAdapter(
        onMenuClick = { part, anchor -> actions.show(anchor, part) },
        providersAtBottom = true,
        reserveProviderSpace = true,
        maxOverviewLines = 1,
    ) { part ->
        if (part.isShow) {
            startActivity(ShowDetailActivity.createIntent(requireContext(), part.id, part.title))
        } else {
            startActivity(
                MovieDetailActivity.createIntent(requireContext(), part.id, part.title, traktIds[part.id]),
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        HiddenMediaStore.init(requireContext())
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        recyclerView = view.findViewById(R.id.rv_trending)
        searchInput = view.findViewById(R.id.et_search)
        searchLayout = view.findViewById(R.id.search_layout)
        searchFab = view.findViewById(R.id.fab_search)
        orderButton = view.findViewById(R.id.btn_order_by)
        order = loadSavedOrder()
        orderButton.setOnClickListener { showOrderMenu() }
        recyclerView.updatePadding(bottom = (88 * resources.displayMetrics.density).toInt())
        searchFab.setOnClickListener { openSearch() }
        searchLayout.setStartIconOnClickListener { closeSearch() }
        searchInput.doAfterTextChanged { text ->
            applyFilter()
            if (text.isNullOrEmpty()) resetToInitialState()
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()

        viewLifecycleOwner.lifecycleScope.launch {
            HiddenMediaStore.hidden.collect { applyFilter() }
        }
        if (!isShows) {
            viewLifecycleOwner.lifecycleScope.launch {
                HiddenMediaStore.watchlistVersion.drop(1).collect { load() }
            }
        }
    }

    private fun load() {
        showLoading()
        val auth = TraktAuthRepository(requireContext().applicationContext)
        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.watchlist_sign_in_required))
                return@launch
            }
            runCatching {
                if (isShows) {
                    TraktClient.api.getShowWatchlist("Bearer $token")
                        .mapNotNull { item -> item.toShowPart()?.let { it to item.listedAt } }
                } else {
                    TraktClient.api.getMovieWatchlist("Bearer $token")
                        .mapNotNull { item -> item.toCollectionPart()?.let { it to item.listedAt } }
                }
            }.onSuccess { entries ->
                traktIds.clear()
                listedAt.clear()
                entries.forEach { (entry, listed) ->
                    traktIds[entry.first.id] = entry.second
                    listed?.let { listedAt[entry.first.id] = it }
                }
                loaded = true
                allMovies = entries.map { it.first.first }
                actions.watchlistTmdbIds.clear()
                actions.watchlistTmdbIds.addAll(allMovies.map { it.id })
                applyFilter()
                loadProviders(allMovies.map { it.id })
            }.onFailure { throwable ->
                showMessage(
                    getString(
                        R.string.watchlist_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun loadProviders(ids: List<Int>) {
        providersJob?.cancel()
        logosById.clear()
        providersJob = viewLifecycleOwner.lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            var pending = 0
            coroutineScope {
                ids.map { id ->
                    async {
                        val info = semaphore.withPermit {
                            if (isShows) WatchProviders.show(id) else WatchProviders.movie(id)
                        }
                        logosById[id] = info?.previewLogos().orEmpty()
                        if (++pending % RENDER_EVERY == 0) applyFilter()
                    }
                }.awaitAll()
            }
            applyFilter()
        }
    }

    private fun CollectionPart.withProviders(): CollectionPart {
        val logos = logosById[id] ?: return this
        return copy(providerLogos = logos.takeIf { it.isNotEmpty() })
    }

    private fun sortMovies(movies: List<CollectionPart>): List<CollectionPart> = when (order) {
        Order.RELEASE_NEWEST -> movies.sortedByDescending { it.releaseDate.orEmpty() }
        Order.RELEASE_OLDEST -> movies.sortedBy { it.releaseDate.orEmpty() }
        Order.RATING_HIGH -> movies.sortedByDescending { it.voteAverage }
        Order.RATING_LOW -> movies.sortedBy { it.voteAverage }
        Order.TITLE_AZ -> movies.sortedBy { it.title.lowercase(Locale.getDefault()) }
        Order.TITLE_ZA -> movies.sortedByDescending { it.title.lowercase(Locale.getDefault()) }
        Order.ADDED_RECENT -> movies.sortedByDescending { listedAt[it.id].orEmpty() }
        Order.ADDED_OLDEST -> movies.sortedBy { listedAt[it.id].orEmpty() }
    }

    private fun showOrderMenu() {
        val current = order
        PopupMenu(requireContext(), orderButton).apply {
            Order.entries.forEachIndexed { index, option ->
                val label = SpannableString(getString(option.labelRes))
                if (option == current) {
                    val color = MaterialColors.getColor(orderButton, androidx.appcompat.R.attr.colorPrimary)
                    label.setSpan(ForegroundColorSpan(color), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    label.setSpan(StyleSpan(Typeface.BOLD), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                menu.add(ORDER_GROUP, index, index, label)
            }
            setOnMenuItemClickListener { item ->
                order = Order.entries[item.itemId]
                saveOrder()
                scrollToTopOnNextSubmit = true
                applyFilter()
                true
            }
            show()
        }
    }

    private fun loadSavedOrder(): Order {
        val saved = requireContext()
            .getSharedPreferences(if (isShows) PREFS_NAME_SHOWS else PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_ORDER, null)
        return Order.entries.firstOrNull { it.name == saved } ?: Order.RELEASE_NEWEST
    }

    private fun saveOrder() {
        requireContext()
            .getSharedPreferences(if (isShows) PREFS_NAME_SHOWS else PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDER, order.name)
            .apply()
    }

    private fun openSearch() {
        searchFab.hide()
        searchLayout.isVisible = true
        searchInput.requestFocus()
        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun closeSearch() {
        searchInput.text?.clear()
        resetToInitialState()
        searchLayout.isVisible = false
        searchFab.show()
    }

    private fun resetToInitialState() {
        if (!loaded) return
        recyclerView.scrollToPosition(0)
        searchInput.clearFocus()
        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(searchInput.windowToken, 0)
    }

    private fun applyFilter() {
        if (!loaded) return
        val query = searchInput.text?.toString().orEmpty().trim().lowercase(Locale.getDefault())
        val hiddenIds = HiddenMediaStore.hidden.value.filter { it.part.isShow == isShows }.map { it.part.id }.toSet()
        val visible = sortMovies(allMovies.filterNot { it.id in hiddenIds })
        val filtered = if (query.isEmpty()) {
            visible
        } else {
            visible.filter { it.title.lowercase(Locale.getDefault()).contains(query) }
        }
        when {
            visible.isEmpty() -> showMessage(getString(R.string.watchlist_empty))
            filtered.isEmpty() -> showMessage(getString(R.string.watchlist_no_results))
            else -> showMovies(filtered)
        }
    }

    private fun showLoading() {
        loaded = false
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false
    }

    private fun showMovies(movies: List<CollectionPart>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        val scrollToTop = scrollToTopOnNextSubmit
        scrollToTopOnNextSubmit = false
        adapter.submitList(movies.map { it.withProviders() }) {
            if (scrollToTop) {
                (recyclerView.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(0, 0)
            }
        }
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    companion object {
        private const val ARG_SHOWS = "shows"

        fun newInstance(shows: Boolean) = WatchlistFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOWS, shows) }
        }

        private const val ORDER_GROUP = 1
        private const val MAX_PARALLEL_REQUESTS = 6
        private const val RENDER_EVERY = 8
        private const val PREFS_NAME = "watchlist_prefs"
        private const val PREFS_NAME_SHOWS = "watchlist_shows_prefs"
        private const val KEY_ORDER = "order"
    }
}
