package com.example.maratonador.ui.towatch

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.DroppedActivity
import com.example.maratonador.HiddenProgressActivity
import com.example.maratonador.R
import com.example.maratonador.UpcomingActivity
import com.example.maratonador.ShowDetailActivity
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.hidden.DroppedShowsStore
import com.example.maratonador.data.hidden.HiddenShowsStore
import com.example.maratonador.data.hidden.LocalShow
import com.example.maratonador.data.hidden.push
import com.example.maratonador.data.hidden.sync
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.TraktEpisodeInfo
import com.example.maratonador.data.model.TraktMedia
import com.example.maratonador.data.model.TraktSyncIds
import com.example.maratonador.data.model.TraktSyncItem
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.TraktWatchlistItem
import com.example.maratonador.data.model.toNextEpisodePart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.UpcomingLoader
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.ui.media.MediaListAdapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class ToWatchFragment : Fragment(R.layout.fragment_trending) {

    private class Entry(
        val part: CollectionPart,
        val traktId: Int?,
        val show: TraktMedia,
        val episode: TraktEpisodeInfo,
    )

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var entries: List<Entry> = emptyList()
    private var returnedFromHidden = false
    private val logosById = mutableMapOf<Int, List<String>>()
    private var providersJob: Job? = null

    private val auth by lazy { TraktAuthRepository(requireContext().applicationContext) }

    private val upcomingAdapter = UpcomingHeaderAdapter(
        onSeeAll = { startActivity(UpcomingActivity.createIntent(requireContext())) },
    ) { item ->
        startActivity(ShowDetailActivity.createIntent(requireContext(), item.showTmdbId, item.title))
    }

    private val summaryAdapter = SummaryAdapter()

    private val emptyAdapter = MessageAdapter { load() }

    private val adapter: MediaListAdapter = MediaListAdapter(
        onMenuClick = { part, anchor -> showMenu(part, anchor) },
        menuOnShows = true,
        providersAtBottom = true,
    ) { part ->
        startActivity(ShowDetailActivity.createIntent(requireContext(), part.id, part.title))
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        recyclerView = view.findViewById(R.id.rv_trending)

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = ConcatAdapter(
            upcomingAdapter,
            summaryAdapter,
            emptyAdapter,
            adapter,
            FooterAdapter(
                onHiddenClick = {
                    returnedFromHidden = true
                    startActivity(HiddenProgressActivity.createIntent(requireContext()))
                },
                onDroppedClick = {
                    returnedFromHidden = true
                    startActivity(DroppedActivity.createIntent(requireContext()))
                },
            ),
        )

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
    }

    private fun load() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false

        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.to_watch_sign_in_required))
                return@launch
            }
            loadUpcoming("Bearer $token")
            runCatching { fetchNextEpisodes("Bearer $token") }
                .onSuccess { result ->
                    entries = result
                    render()
                    loadProviders()
                }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    showMessage(
                        getString(
                            R.string.to_watch_error,
                            throwable.localizedMessage ?: throwable.javaClass.simpleName,
                        ),
                    )
                }
        }
    }

    private fun loadUpcoming(bearer: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val upcoming = try {
                UpcomingLoader.load(bearer, onePerShow = true)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emptyList()
            }
            upcomingAdapter.submit(upcoming)
        }
    }

    private suspend fun fetchNextEpisodes(bearer: String): List<Entry> {
        val watchlist = TraktClient.api.getShowWatchlist(bearer)
        val hiddenIds = loadHiddenShowIds(bearer) + loadDroppedShowIds(bearer)
        val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
        val results = coroutineScope {
            watchlist
                .filterNot { it.show?.ids?.trakt in hiddenIds }
                .map { item -> async { semaphore.withPermit { nextEpisodeFor(bearer, item) } } }
                .awaitAll()
        }
        if (results.isNotEmpty() && results.all { it.isFailure }) {
            throw results.first().exceptionOrNull() ?: IllegalStateException("Request failed")
        }
        return results.mapNotNull { it.getOrNull() }
    }

    private suspend fun loadHiddenShowIds(bearer: String): Set<Int?> {
        try {
            HiddenShowsStore.sync(bearer)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
        return HiddenShowsStore.store.traktIds()
    }

    private suspend fun loadDroppedShowIds(bearer: String): Set<Int?> {
        try {
            DroppedShowsStore.sync(bearer)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
        return DroppedShowsStore.store.traktIds()
    }

    private suspend fun nextEpisodeFor(bearer: String, item: TraktWatchlistItem): Result<Entry?> {
        val show = item.show ?: return Result.success(null)
        return try {
            Result.success(nextEntry(bearer, show))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private suspend fun nextEntry(bearer: String, show: TraktMedia): Entry? {
        val traktId = show.ids?.trakt ?: return null
        val progress = TraktClient.api.getShowProgress(bearer, traktId.toString())
        if (progress.completed >= progress.aired) return null
        val episode = progress.nextEpisode ?: return null
        val (part, showTraktId) = show.toNextEpisodePart(episode, progress) ?: return null
        return Entry(part, showTraktId, show, episode)
    }

    private fun Entry.episodesLeft(): Int =
        ((part.totalCount ?: 0) - (part.watchedCount ?: 0)).coerceAtLeast(0)

    private fun Entry.withFootnote(): CollectionPart {
        val left = episodesLeft()
        val footnote = if (left > 0) resources.getQuantityString(R.plurals.to_watch_episodes_left, left, left) else null
        return part.copy(footnote = footnote, providerLogos = logosById[part.id])
    }

    private fun loadProviders() {
        providersJob?.cancel()
        val ids = entries.map { it.part.id }.filter { it !in logosById }
        if (ids.isEmpty()) return
        providersJob = viewLifecycleOwner.lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            coroutineScope {
                ids.map { id ->
                    async {
                        val info = semaphore.withPermit { WatchProviders.show(id) }
                        logosById[id] = info?.previewLogos().orEmpty()
                    }
                }.awaitAll()
            }
            render()
        }
    }

    private fun updateSummary() {
        val totalLeft = entries.sumOf { it.episodesLeft() }
        if (totalLeft <= 0) {
            summaryAdapter.set(null)
            return
        }
        val totalMinutes = entries.sumOf { entry ->
            val runtime = entry.show.runtime?.takeIf { it > 0 } ?: return@sumOf 0L
            entry.episodesLeft().toLong() * runtime
        }
        val episodes = resources.getQuantityString(R.plurals.to_watch_episodes_left, totalLeft, totalLeft)
        summaryAdapter.set(
            if (totalMinutes > 0) {
                getString(R.string.to_watch_left_with_time, episodes, formatDuration(totalMinutes))
            } else {
                episodes
            },
        )
    }

    private fun formatDuration(totalMinutes: Long): String {
        val days = totalMinutes / (60 * 24)
        val hours = totalMinutes / 60 % 24
        val minutes = totalMinutes % 60
        return buildString {
            if (days > 0) append(days).append("d ")
            if (hours > 0 || days > 0) append(hours).append("h ")
            if (days == 0L) append(minutes).append("m")
        }.trim()
    }

    private fun showMenu(part: CollectionPart, anchor: View) {
        val entry = entries.firstOrNull { it.part.id == part.id } ?: return
        PopupMenu(requireContext(), anchor).apply {
            menu.add(0, MENU_WATCHED_NOW, 0, R.string.menu_mark_watched_now)
            menu.add(0, MENU_HIDE_PROGRESS, 1, R.string.menu_hide_progress)
            menu.add(0, MENU_DROP, 2, R.string.menu_drop)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_WATCHED_NOW -> markWatchedNow(entry)
                    MENU_HIDE_PROGRESS -> hideFromProgress(entry)
                    MENU_DROP -> dropShow(entry)
                }
                true
            }
            show()
        }
    }

    private fun markWatchedNow(entry: Entry) {
        val episodeId = entry.episode.ids?.trakt
        if (episodeId == null) {
            toast(getString(R.string.action_failed, "missing episode id"))
            return
        }
        perform(R.string.action_episode_watched) { bearer ->
            TraktClient.api.addToHistory(
                bearer,
                TraktSyncRequest(episodes = listOf(TraktSyncItem(TraktSyncIds(trakt = episodeId)))),
            )
            val next = nextEntry(bearer, entry.show)
            entries = entries.mapNotNull { if (it.part.id == entry.part.id) next else it }
            render()
        }
    }

    private fun hideFromProgress(entry: Entry) {
        val showId = entry.show.ids?.trakt
        if (showId == null) {
            toast(getString(R.string.action_failed, "missing show id"))
            return
        }
        HiddenShowsStore.store.add(LocalShow(entry.part, showId, pending = true))
        removeEntry(entry)
        toast(getString(R.string.action_hidden_progress))
        pushLocal { HiddenShowsStore.push(it) }
    }

    private fun dropShow(entry: Entry) {
        val showId = entry.show.ids?.trakt
        if (showId == null) {
            toast(getString(R.string.action_failed, "missing show id"))
            return
        }
        DroppedShowsStore.store.add(LocalShow(entry.part, showId, pending = true))
        removeEntry(entry)
        toast(getString(R.string.action_dropped))
        pushLocal { DroppedShowsStore.push(it) }
    }

    private fun removeEntry(entry: Entry) {
        entries = entries.filterNot { it.part.id == entry.part.id }
        render()
    }

    private fun pushLocal(push: suspend (String) -> Unit) {
        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken() ?: return@launch
            try {
                push("Bearer $token")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
            }
        }
    }

    private fun perform(successMessage: Int, call: suspend (String) -> Unit) {
        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                call("Bearer $token")
                toast(getString(successMessage))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(
                    getString(
                        R.string.action_failed,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun render() {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        if (entries.isEmpty()) emptyAdapter.show(getString(R.string.to_watch_empty), false) else emptyAdapter.hide()
        adapter.submitList(entries.map { it.withFootnote() })
        updateSummary()
    }

    override fun onResume() {
        super.onResume()
        if (returnedFromHidden) {
            returnedFromHidden = false
            load()
        }
    }

    private class MessageAdapter(
        private val onRetry: () -> Unit,
    ) : RecyclerView.Adapter<MessageAdapter.ViewHolder>() {
        private var message: String? = null
        private var retry = false

        fun show(text: String, withRetry: Boolean) {
            val had = message != null
            message = text
            retry = withRetry
            if (had) notifyItemChanged(0) else notifyItemInserted(0)
        }

        fun hide() {
            if (message == null) return
            message = null
            notifyItemRemoved(0)
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = android.view.LayoutInflater.from(parent.context)
                .inflate(R.layout.item_to_watch_empty, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.itemView.findViewById<TextView>(R.id.tv_empty_message).text = message
            holder.itemView.findViewById<Button>(R.id.btn_retry).apply {
                isVisible = retry
                setOnClickListener { onRetry() }
            }
        }

        override fun getItemCount(): Int = if (message != null) 1 else 0

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)
    }

    private class SummaryAdapter : RecyclerView.Adapter<SummaryAdapter.ViewHolder>() {
        private var text: String? = null

        fun set(value: String?) {
            val had = text != null
            text = value
            when {
                had && value == null -> notifyItemRemoved(0)
                !had && value != null -> notifyItemInserted(0)
                value != null -> notifyItemChanged(0)
            }
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = android.view.LayoutInflater.from(parent.context)
                .inflate(R.layout.item_to_watch_summary, parent, false)
            return ViewHolder(view as TextView)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.textView.text = text
        }

        override fun getItemCount(): Int = if (text != null) 1 else 0

        class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)
    }

    private class FooterAdapter(
        private val onHiddenClick: () -> Unit,
        private val onDroppedClick: () -> Unit,
    ) : RecyclerView.Adapter<FooterAdapter.ViewHolder>() {
        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = android.view.LayoutInflater.from(parent.context)
                .inflate(R.layout.item_hidden_progress_footer, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.itemView.findViewById<View>(R.id.btn_hidden_progress).setOnClickListener { onHiddenClick() }
            holder.itemView.findViewById<View>(R.id.btn_dropped).setOnClickListener { onDroppedClick() }
        }

        override fun getItemCount(): Int = 1

        class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)
    }

    private fun showMessage(message: String) {
        entries = emptyList()
        adapter.submitList(emptyList())
        summaryAdapter.set(null)
        emptyAdapter.show(message, true)
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
    }

    private fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val MAX_PARALLEL_REQUESTS = 6
        const val MENU_WATCHED_NOW = 1
        const val MENU_HIDE_PROGRESS = 2
        const val MENU_DROP = 3
    }
}
