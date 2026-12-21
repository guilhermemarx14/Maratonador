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
import com.example.maratonador.data.model.TraktSyncIds
import com.example.maratonador.data.model.TraktSyncItem
import com.example.maratonador.data.model.TraktSyncRequest
import com.example.maratonador.data.model.toHiddenPart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.ui.media.MediaListAdapter
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class HiddenProgressActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var items: List<CollectionPart> = emptyList()
    private val traktIds = mutableMapOf<Int, Int?>()

    private val auth by lazy { TraktAuthRepository(applicationContext) }

    private val adapter = MediaListAdapter(
        onMenuClick = { part, anchor -> showMenu(part, anchor) },
        menuOnShows = true,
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
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                showMessage(getString(R.string.to_watch_sign_in_required))
                return@launch
            }
            runCatching {
                TraktClient.api.getHiddenProgress("Bearer $token", extended = "full").mapNotNull { it.toHiddenPart() }
            }.onSuccess { entries ->
                traktIds.clear()
                entries.forEach { (part, traktId) -> traktIds[part.id] = traktId }
                items = entries.map { it.first }.sortedBy { it.title.lowercase() }
                render()
                loadProgress(token, entries)
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                showMessage(
                    getString(
                        R.string.hidden_progress_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun loadProgress(token: String, entries: List<Pair<CollectionPart, Int?>>) {
        lifecycleScope.launch {
            val enriched = runCatching {
                ShowProgressLoader.withProgress("Bearer $token", entries.sortedBy { it.first.title.lowercase() })
            }.getOrNull() ?: return@launch
            val removed = items.map { it.id }.toSet()
            items = enriched.filter { it.id in removed }
            render()
        }
    }

    private fun render() {
        if (items.isEmpty()) {
            showMessage(getString(R.string.hidden_progress_empty))
        } else {
            progressBar.isVisible = false
            errorContainer.isVisible = false
            recyclerView.isVisible = true
            adapter.submitList(items)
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
        val traktId = traktIds[part.id]
        if (traktId == null) {
            toast(getString(R.string.action_failed, "missing show id"))
            return
        }
        lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(getString(R.string.action_sign_in_required))
                return@launch
            }
            try {
                TraktClient.api.unhideFromProgress(
                    "Bearer $token",
                    TraktSyncRequest(shows = listOf(TraktSyncItem(TraktSyncIds(trakt = traktId)))),
                )
                items = items.filterNot { it.id == part.id }
                render()
                toast(getString(R.string.action_unhidden_progress))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(getString(R.string.action_failed, error.localizedMessage ?: error.javaClass.simpleName))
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
        fun createIntent(context: Context): Intent = Intent(context, HiddenProgressActivity::class.java)
    }
}
