package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.hidden.DroppedShowsStore
import com.example.maratonador.data.hidden.HiddenShowsStore
import com.example.maratonador.data.hidden.LocalShow
import com.example.maratonador.data.hidden.push
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.toSyncRequest
import com.example.maratonador.data.model.toListPart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaListAdapter
import com.example.maratonador.ui.lists.ListPickerDialog
import kotlinx.coroutines.CancellationException
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class ListDetailActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var listId: String = ""
    private val traktIds = mutableMapOf<Int, Int?>()
    private val logosByKey = mutableMapOf<String, List<String>>()
    private var currentItems: List<CollectionPart> = emptyList()
    private var providersJob: Job? = null
    private val watchlistMovieIds = mutableSetOf<Int>()
    private val watchlistShowIds = mutableSetOf<Int>()

    private val auth by lazy { TraktAuthRepository(applicationContext) }

    private val adapter: MediaListAdapter = MediaListAdapter(
        onMenuClick = { part, anchor -> showMenu(part, anchor) },
        menuOnShows = true,
        providersAtBottom = true,
        reserveProviderSpace = true,
        maxOverviewLines = 1,
    ) { part ->
        if (part.isShow) {
            startActivity(ShowDetailActivity.createIntent(this, part.id, part.title))
        } else {
            startActivity(MovieDetailActivity.createIntent(this, part.id, part.title, traktIds[part.id]))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_collection)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.collection_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        listId = intent.getStringExtra(EXTRA_LIST_ID).orEmpty()
        if (listId.isEmpty()) {
            finish()
            return
        }

        toolbar = findViewById(R.id.toolbar)
        toolbar.title = intent.getStringExtra(EXTRA_LIST_NAME).orEmpty()
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        recyclerView = findViewById(R.id.rv_collection_movies)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btn_retry).setOnClickListener { loadList() }
        loadList()
        lifecycleScope.launch { refreshWatchlist() }
        lifecycleScope.launch { WatchedMoviesStore.watched.collect { adapter.notifyDataSetChanged() } }
    }

    private fun loadList() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false

        val auth = TraktAuthRepository(applicationContext)
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.lists_sign_in_required))
                return@launch
            }
            runCatching {
                val raw = TraktClient.api.getListItems("Bearer $token", listId)
                val items = raw.mapNotNull { it.toListPart() }
                WatchedMoviesStore.ensureLoaded(applicationContext)
                items
            }.onSuccess { entries ->
                traktIds.clear()
                entries.forEach { (part, traktId) -> traktIds[part.id] = traktId }
                if (entries.isEmpty()) {
                    showMessage(getString(R.string.list_detail_empty))
                } else {
                    showMovies(entries.map { it.first })
                }
            }.onFailure { throwable ->
                showMessage(
                    getString(
                        R.string.list_detail_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun showMovies(movies: List<CollectionPart>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        currentItems = movies
        adapter.submitList(movies.withLogos())
        loadProviders(movies)
    }

    private suspend fun refreshWatchlist() {
        val token = auth.validAccessToken() ?: return
        val bearer = "Bearer $token"
        try {
            val movies = TraktClient.api.getMovieWatchlist(bearer, extended = null).mapNotNull { it.movie?.ids?.tmdb }
            val shows = TraktClient.api.getShowWatchlist(bearer, extended = null).mapNotNull { it.show?.ids?.tmdb }
            watchlistMovieIds.clear()
            watchlistMovieIds.addAll(movies)
            watchlistShowIds.clear()
            watchlistShowIds.addAll(shows)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }

    private fun idsFor(part: CollectionPart) = if (part.isShow) watchlistShowIds else watchlistMovieIds

    private fun toggleWatchlist(part: CollectionPart, inWatchlist: Boolean) {
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                val bearer = "Bearer $token"
                if (inWatchlist) {
                    TraktClient.api.removeFromWatchlist(bearer, part.toSyncRequest())
                    idsFor(part).remove(part.id)
                } else {
                    TraktClient.api.addToWatchlist(bearer, part.toSyncRequest())
                    idsFor(part).add(part.id)
                }
                toast(getString(if (inWatchlist) R.string.action_removed_watchlist else R.string.action_added_watchlist))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(getString(R.string.action_failed, error.localizedMessage ?: error.javaClass.simpleName))
            }
        }
    }

    private fun showMenu(part: CollectionPart, anchor: View) {
        val inWatchlist = part.id in idsFor(part)
        PopupMenu(this, anchor).apply {
            menu.add(0, MENU_WATCHED, 0, R.string.menu_mark_watched)
            menu.add(
                0,
                MENU_WATCHLIST,
                1,
                if (inWatchlist) R.string.menu_remove_watchlist else R.string.menu_add_watchlist,
            )
            menu.add(0, MENU_LISTS, 2, R.string.menu_manage_lists)
            if (part.isShow) {
                menu.add(0, MENU_HIDE_PROGRESS, 3, R.string.menu_hide_progress)
                menu.add(0, MENU_DROP, 4, R.string.menu_drop)
            }
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_WATCHED -> markWatched(part)
                    MENU_WATCHLIST -> toggleWatchlist(part, inWatchlist)
                    MENU_LISTS -> ListPickerDialog(this@ListDetailActivity, lifecycleScope, part).show()
                    MENU_HIDE_PROGRESS -> hideShow(part, dropped = false)
                    MENU_DROP -> hideShow(part, dropped = true)
                }
                true
            }
            show()
        }
    }

    private fun markWatched(part: CollectionPart) {
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                TraktClient.api.addToHistory("Bearer $token", part.toSyncRequest())
                if (!part.isShow) WatchedMoviesStore.add(part.id)
                toast(getString(R.string.action_marked_watched))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(getString(R.string.action_failed, error.localizedMessage ?: error.javaClass.simpleName))
            }
        }
    }

    private fun hideShow(part: CollectionPart, dropped: Boolean) {
        val showId = traktIds[part.id]
        if (showId == null) {
            toast(getString(R.string.action_failed, "missing show id"))
            return
        }
        val local = LocalShow(part, showId, pending = true)
        if (dropped) DroppedShowsStore.store.add(local) else HiddenShowsStore.store.add(local)
        toast(getString(if (dropped) R.string.action_dropped else R.string.action_hidden_progress))
        lifecycleScope.launch {
            val token = auth.validAccessToken() ?: return@launch
            try {
                if (dropped) DroppedShowsStore.push("Bearer $token") else HiddenShowsStore.push("Bearer $token")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun CollectionPart.key() = "${if (isShow) "tv" else "movie"}:$id"

    private fun List<CollectionPart>.withLogos(): List<CollectionPart> =
        map { it.copy(providerLogos = logosByKey[it.key()]?.takeIf { logos -> logos.isNotEmpty() }) }

    private fun loadProviders(items: List<CollectionPart>) {
        val missing = items.filter { it.key() !in logosByKey }
        if (missing.isEmpty()) return
        providersJob?.cancel()
        providersJob = lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            coroutineScope {
                missing.map { part ->
                    async {
                        val info = semaphore.withPermit {
                            if (part.isShow) WatchProviders.show(part.id) else WatchProviders.movie(part.id)
                        }
                        logosByKey[part.key()] = info?.previewLogos().orEmpty()
                    }
                }.awaitAll()
            }
            adapter.submitList(currentItems.withLogos())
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
        private const val MENU_WATCHED = 1
        private const val MENU_LISTS = 2
        private const val MENU_HIDE_PROGRESS = 3
        private const val MENU_DROP = 4
        private const val MENU_WATCHLIST = 5
        private const val EXTRA_LIST_ID = "extra_list_id"
        private const val EXTRA_LIST_NAME = "extra_list_name"

        fun createIntent(context: Context, listId: String, listName: String): Intent =
            Intent(context, ListDetailActivity::class.java).apply {
                putExtra(EXTRA_LIST_ID, listId)
                putExtra(EXTRA_LIST_NAME, listName)
            }
    }
}
