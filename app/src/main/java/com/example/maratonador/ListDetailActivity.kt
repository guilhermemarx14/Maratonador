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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.model.toListPart
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaListAdapter
import com.example.maratonador.ui.media.MediaActionsController
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.launch

class ListDetailActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var listId: String = ""
    private val traktIds = mutableMapOf<Int, Int?>()

    private val actions by lazy { MediaActionsController(this, lifecycleScope) }

    private val adapter: MediaListAdapter = MediaListAdapter(
        onMenuClick = { part, anchor -> actions.show(anchor, part) },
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
        lifecycleScope.launch { actions.refreshWatchlist() }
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
        adapter.submitList(movies)
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = message
    }

    companion object {
        private const val EXTRA_LIST_ID = "extra_list_id"
        private const val EXTRA_LIST_NAME = "extra_list_name"

        fun createIntent(context: Context, listId: String, listName: String): Intent =
            Intent(context, ListDetailActivity::class.java).apply {
                putExtra(EXTRA_LIST_ID, listId)
                putExtra(EXTRA_LIST_NAME, listName)
            }
    }
}
