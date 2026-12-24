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
import com.example.maratonador.data.model.TraktSyncEpisode
import com.example.maratonador.data.model.TraktSyncIds
import com.example.maratonador.data.model.TraktSyncItem
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.TraktSyncSeason
import com.example.maratonador.data.model.TvEpisode
import com.example.maratonador.data.model.watchedKeys
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.ui.episodes.EpisodeRow
import com.example.maratonador.ui.episodes.EpisodesAdapter
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.LocalDate

class EpisodesActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var showId: Int = INVALID_ID
    private var showName: String = ""

    private val auth by lazy { TraktAuthRepository(applicationContext) }

    private val adapter = EpisodesAdapter(
        onEpisodeClick = { episode -> openEpisode(episode) },
        onEpisodeMenu = { episode, anchor -> showEpisodeMenu(episode, anchor) },
        onSeasonMenu = { season, anchor -> showSeasonMenu(season, anchor) },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_episodes)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.episodes_root)) { v, insets ->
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

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = showName
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        recyclerView = findViewById(R.id.rv_episodes)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
        findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
    }

    private fun load() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false
        lifecycleScope.launch {
            runCatching {
                val show = TmdbClient.api.getTvShow(showId)
                val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
                val watched = async { loadWatchedKeys() }
                val seasons = coroutineScope {
                    show.seasons
                        .filter { it.seasonNumber > 0 }
                        .sortedBy { it.seasonNumber }
                        .map { summary ->
                            async {
                                semaphore.withPermit { TmdbClient.api.getTvSeason(showId, summary.seasonNumber) }
                            }
                        }
                        .awaitAll()
                }
                seasons to watched.await()
            }.onSuccess { (seasons, watchedKeys) ->
                val today = LocalDate.now()
                val rows = buildList {
                    seasons.sortedBy { it.seasonNumber }.forEach { season ->
                        add(EpisodeRow.Header(season.seasonNumber, getString(R.string.season_format, season.seasonNumber)))
                        season.episodes.sortedBy { it.episodeNumber }.forEach { episode ->
                            val aired = isAired(episode, today)
                            val watched = aired && (episode.seasonNumber to episode.episodeNumber) in watchedKeys
                            add(EpisodeRow.Episode(episode, aired = aired, watched = watched))
                        }
                    }
                }
                if (rows.isEmpty()) {
                    showMessage(getString(R.string.episodes_empty))
                } else {
                    progressBar.isVisible = false
                    errorContainer.isVisible = false
                    recyclerView.isVisible = true
                    adapter.submitList(rows)
                }
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                showMessage(
                    getString(
                        R.string.episodes_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun isAired(episode: TvEpisode, today: LocalDate): Boolean {
        val date = episode.airDate?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
            ?: return false
        return !date.isAfter(today)
    }

    private suspend fun loadWatchedKeys(): Set<Pair<Int, Int>> {
        val token = auth.validAccessToken() ?: return emptySet()
        return try {
            val bearer = "Bearer $token"
            val traktId = TraktClient.api.searchByTmdbId(showId, type = "show")
                .firstNotNullOfOrNull { it.show?.ids?.trakt }
                ?: return emptySet()
            TraktClient.api.getShowProgress(bearer, traktId.toString(), hidden = true).watchedKeys()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun showEpisodeMenu(episode: TvEpisode, anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, R.string.menu_mark_watched)
            setOnMenuItemClickListener {
                markWatched(
                    R.string.action_episode_watched,
                    TraktSyncRequest(
                        shows = listOf(
                            TraktSyncItem(
                                TraktSyncIds(tmdb = showId),
                                seasons = listOf(TraktSyncSeason(episode.seasonNumber, listOf(TraktSyncEpisode(episode.episodeNumber)))),
                            ),
                        ),
                    ),
                )
                true
            }
            show()
        }
    }

    private fun showSeasonMenu(seasonNumber: Int, anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, R.string.menu_mark_season_watched)
            setOnMenuItemClickListener {
                markWatched(
                    R.string.action_season_watched,
                    TraktSyncRequest(
                        shows = listOf(
                            TraktSyncItem(TraktSyncIds(tmdb = showId), seasons = listOf(TraktSyncSeason(seasonNumber))),
                        ),
                    ),
                )
                true
            }
            show()
        }
    }

    private fun markWatched(successMessage: Int, body: TraktSyncRequest) {
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                val response = TraktClient.api.addToHistoryWithResult("Bearer $token", body)
                val added = response.added?.episodes ?: 0
                if (added > 0) {
                    addShowToWatchlist("Bearer $token")
                    toast(getString(successMessage))
                } else {
                    toast(getString(R.string.action_failed, getString(R.string.action_nothing_added)))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(getString(R.string.action_failed, error.localizedMessage ?: error.javaClass.simpleName))
            }
        }
    }

    private suspend fun addShowToWatchlist(bearer: String) {
        try {
            TraktClient.api.addToWatchlist(
                bearer,
                TraktSyncRequest(shows = listOf(TraktSyncItem(TraktSyncIds(tmdb = showId)))),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun openEpisode(episode: TvEpisode) {
        startActivity(EpisodeDetailActivity.createIntent(this, showName, episode))
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    companion object {
        private const val EXTRA_SHOW_ID = "extra_show_id"
        private const val EXTRA_SHOW_NAME = "extra_show_name"
        private const val INVALID_ID = -1
        private const val MAX_PARALLEL_REQUESTS = 4

        fun createIntent(context: Context, showId: Int, showName: String): Intent =
            Intent(context, EpisodesActivity::class.java).apply {
                putExtra(EXTRA_SHOW_ID, showId)
                putExtra(EXTRA_SHOW_NAME, showName)
            }
    }
}
