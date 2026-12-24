package com.example.maratonador.ui.history

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.MovieDetailActivity
import com.example.maratonador.R
import com.example.maratonador.ShowDetailActivity
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TraktHistoryEntry
import com.example.maratonador.data.model.toHistoryPart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaListAdapter
import com.example.maratonador.ui.media.MediaActionsController
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class HistoryFragment : Fragment(R.layout.fragment_trending) {

    private val isShows: Boolean
        get() = arguments?.getBoolean(ARG_SHOWS) == true

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private val traktIds = mutableMapOf<Int, Int?>()

    private val actions: MediaActionsController by lazy {
        MediaActionsController(requireContext(), viewLifecycleOwner.lifecycleScope, shows = isShows)
    }

    private val concatAdapter = ConcatAdapter()
    private val dayAdapters = mutableListOf<Pair<List<CollectionPart>, MediaListAdapter>>()
    private val logosById = mutableMapOf<Int, List<String>>()
    private var providersJob: Job? = null

    private fun newDayAdapter(): MediaListAdapter = MediaListAdapter(
        dimWatched = false,
        providersAtBottom = true,
        reserveProviderSpace = true,
        onMenuClick = { part, anchor -> actions.show(anchor, part) },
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
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        recyclerView = view.findViewById(R.id.rv_trending)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = concatAdapter

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
        viewLifecycleOwner.lifecycleScope.launch { actions.refreshWatchlist() }
        viewLifecycleOwner.lifecycleScope.launch {
            WatchedMoviesStore.watched.collect {
                concatAdapter.adapters.forEach { it.notifyDataSetChanged() }
            }
        }
    }

    private fun load() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false

        val auth = TraktAuthRepository(requireContext().applicationContext)
        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.history_sign_in_required))
                return@launch
            }
            runCatching {
                if (isShows) {
                    TraktClient.api.getShowHistory("Bearer $token")
                } else {
                    TraktClient.api.getWatchedHistory("Bearer $token")
                }
            }.onSuccess { items ->
                val days = groupByDay(items)
                traktIds.clear()
                days.forEach { day -> day.movies.forEach { (part, traktId) -> traktIds[part.id] = traktId } }
                if (days.isEmpty()) {
                    showMessage(getString(if (isShows) R.string.history_empty_shows else R.string.history_empty))
                } else {
                    showDays(days)
                }
            }.onFailure { throwable ->
                showMessage(
                    getString(
                        R.string.history_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private class Day(val date: LocalDate?, val movies: List<Pair<CollectionPart, Int?>>)

    private fun parseWatchedAt(value: String?): ZonedDateTime? {
        val instant = value?.let {
            runCatching { Instant.parse(it) }.getOrNull()
                ?: runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull()
        } ?: return null
        return instant.atZone(ZoneId.systemDefault())
    }

    private fun groupByDay(items: List<TraktHistoryEntry>): List<Day> {
        val groups = LinkedHashMap<LocalDate?, MutableList<Pair<CollectionPart, Int?>>>()
        for (item in items) {
            val watchedAt = parseWatchedAt(item.watchedAt)
            val entry = item.toHistoryPart() ?: continue
            val list = groups.getOrPut(watchedAt?.toLocalDate()) { mutableListOf() }
            if (list.none { it.first.id == entry.first.id && it.first.overview == entry.first.overview }) {
                list.add(entry)
            }
        }
        val dated = groups.filterKeys { it != null }.map { Day(it.key, it.value) }
        val undated = groups[null]?.let { Day(null, it) }
        return dated + listOfNotNull(undated)
    }

    private fun dayTitle(date: LocalDate?): String {
        if (date == null) return getString(R.string.history_unknown_date)
        val today = LocalDate.now()
        return when (date) {
            today -> getString(R.string.history_today)
            today.minusDays(1) -> getString(R.string.history_yesterday)
            else -> DAY_FORMAT.format(date)
        }
    }

    private fun showDays(days: List<Day>) {
        concatAdapter.adapters.toList().forEach { concatAdapter.removeAdapter(it) }
        dayAdapters.clear()
        for (day in days) {
            val parts = day.movies.map { entry -> entry.first }
            val dayAdapter = newDayAdapter()
            dayAdapter.submitList(parts.withLogos())
            dayAdapters += parts to dayAdapter
            concatAdapter.addAdapter(HistoryHeaderAdapter(dayTitle(day.date)))
            concatAdapter.addAdapter(dayAdapter)
        }
        loadProviders(days.flatMap { day -> day.movies.map { it.first.id } }.distinct())
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
    }

    private fun List<CollectionPart>.withLogos(): List<CollectionPart> =
        map { it.copy(providerLogos = logosById[it.id]) }

    private fun loadProviders(ids: List<Int>) {
        val missing = ids.filter { it !in logosById }
        if (missing.isEmpty()) return
        providersJob?.cancel()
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
            dayAdapters.forEach { (parts, adapter) -> adapter.submitList(parts.withLogos()) }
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
        private const val MAX_PARALLEL_REQUESTS = 6

        fun newInstance(shows: Boolean) = HistoryFragment().apply {
            arguments = Bundle().apply { putBoolean(ARG_SHOWS, shows) }
        }

        private val DAY_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.ENGLISH)
    }
}
