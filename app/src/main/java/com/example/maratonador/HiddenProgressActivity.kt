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
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.ShowProgressLoader
import com.example.maratonador.data.model.toSyncRequest
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.remote.WatchProviders
import com.example.maratonador.data.hidden.HiddenShowsStore
import com.example.maratonador.data.hidden.sync
import com.example.maratonador.data.hidden.push
import com.example.maratonador.ui.media.MediaListAdapter
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class HiddenProgressActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var items: List<CollectionPart> = emptyList()
    private val logosById = mutableMapOf<Int, List<String>>()
    private var providersJob: Job? = null

    private val auth by lazy { TraktAuthRepository(applicationContext) }

    private val adapter = MediaListAdapter(
        onMenuClick = { part, anchor -> showMenu(part, anchor) },
        menuOnShows = true,
        providersAtBottom = true,
    ) { part ->
        startActivity(ShowDetailActivity.createIntent(this, part.id, part.title))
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

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = getString(R.string.hidden_progress_title)
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }
        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        recyclerView = findViewById(R.id.rv_collection_movies)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
    }

    private fun load() {
        items = HiddenShowsStore.store.all().map { it.part }.sortedBy { it.title.lowercase() }
        if (items.isEmpty()) {
            progressBar.isVisible = true
            errorContainer.isVisible = false
            recyclerView.isVisible = false
        } else {
            render()
        }
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                render()
                return@launch
            }
            val bearer = "Bearer $token"
            try {
                val synced = HiddenShowsStore.sync(bearer)
                items = synced.map { it.part }.sortedBy { it.title.lowercase() }
                render()
                loadProgress(bearer)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                render()
                loadProgress(bearer)
            }
        }
    }

    private fun loadProgress(bearer: String) {
        val entries = HiddenShowsStore.store.all().map { it.part to it.traktId }
            .sortedBy { it.first.title.lowercase() }
        if (entries.isEmpty()) return
        lifecycleScope.launch {
            val enriched = runCatching {
                ShowProgressLoader.withProgress(bearer, entries)
            }.getOrNull() ?: return@launch
            HiddenShowsStore.store.updateParts(enriched)
            val current = items.map { it.id }.toSet()
            items = enriched.filter { it.id in current }
            render()
        }
    }

    private fun loadProviders() {
        val ids = items.map { it.id }.filter { it !in logosById }
        if (ids.isEmpty()) return
        providersJob?.cancel()
        providersJob = lifecycleScope.launch {
            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            coroutineScope {
                ids.map { id ->
                    async {
                        val info = semaphore.withPermit { WatchProviders.show(id) }
                        logosById[id] = info?.previewLogos().orEmpty()
                    }
                }.awaitAll()
            }
            adapter.submitList(items.map { it.copy(providerLogos = logosById[it.id]) })
        }
    }

    private fun render() {
        if (items.isEmpty()) {
            showMessage(getString(R.string.hidden_progress_empty))
        } else {
            progressBar.isVisible = false
            errorContainer.isVisible = false
            recyclerView.isVisible = true
            adapter.submitList(items.map { it.copy(providerLogos = logosById[it.id]) })
            loadProviders()
        }
    }

    private fun showMenu(part: CollectionPart, anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, R.string.menu_unhide_progress)
            setOnMenuItemClickListener {
                unhide(part)
                true
            }
            show()
        }
    }

    private fun unhide(part: CollectionPart) {
        HiddenShowsStore.store.remove(part.id)
        items = items.filterNot { it.id == part.id }
        render()
        toast(getString(R.string.action_unhidden_progress))
        lifecycleScope.launch {
            val token = auth.validAccessToken() ?: return@launch
            val bearer = "Bearer $token"
            try {
                HiddenShowsStore.push(bearer)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
            }
            try {
                TraktClient.api.addToWatchlist(bearer, part.toSyncRequest())
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
            }
        }
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val MAX_PARALLEL_REQUESTS = 6

        fun createIntent(context: Context): Intent = Intent(context, HiddenProgressActivity::class.java)
    }
}
