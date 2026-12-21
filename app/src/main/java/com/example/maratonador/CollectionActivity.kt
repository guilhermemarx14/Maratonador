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
import com.example.maratonador.data.model.CollectionDetails
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.media.MediaListAdapter
import com.example.maratonador.ui.media.MediaActionsController
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.launch

class CollectionActivity : AppCompatActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var recyclerView: RecyclerView

    private var collectionId: Int = INVALID_ID

    private val actions by lazy { MediaActionsController(this, lifecycleScope) }

    private val adapter = MediaListAdapter(
        onMenuClick = { part, anchor -> actions.show(anchor, part) },
    ) { part ->
        startActivity(MovieDetailActivity.createIntent(this, part.id, part.title))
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

        collectionId = intent.getIntExtra(EXTRA_COLLECTION_ID, INVALID_ID)
        if (collectionId == INVALID_ID) {
            finish()
            return
        }

        toolbar = findViewById(R.id.toolbar)
        toolbar.title = intent.getStringExtra(EXTRA_COLLECTION_NAME).orEmpty()
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        recyclerView = findViewById(R.id.rv_collection_movies)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<Button>(R.id.btn_retry).setOnClickListener { loadCollection() }
        loadCollection()
        lifecycleScope.launch { actions.refreshWatchlist() }
        lifecycleScope.launch { WatchedMoviesStore.watched.collect { adapter.notifyDataSetChanged() } }
    }

    private fun loadCollection() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        recyclerView.isVisible = false

        lifecycleScope.launch {
            runCatching {
                val collection = TmdbClient.api.getCollection(collectionId)
                WatchedMoviesStore.ensureLoaded(applicationContext)
                collection
            }
                .onSuccess { showCollection(it) }
                .onFailure { showError(it.localizedMessage ?: it.javaClass.simpleName) }
        }
    }

    private fun showCollection(collection: CollectionDetails) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        recyclerView.isVisible = true
        toolbar.title = collection.name
        adapter.submitList(
            collection.parts.sortedWith(
                compareBy({ it.releaseDate.isNullOrBlank() }, { it.releaseDate }),
            ),
        )
    }

    private fun showError(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        recyclerView.isVisible = false
        errorText.text = getString(R.string.collection_error, message)
    }

    companion object {
        private const val EXTRA_COLLECTION_ID = "extra_collection_id"
        private const val EXTRA_COLLECTION_NAME = "extra_collection_name"
        private const val INVALID_ID = -1

        fun createIntent(context: Context, collectionId: Int, collectionName: String? = null): Intent =
            Intent(context, CollectionActivity::class.java).apply {
                putExtra(EXTRA_COLLECTION_ID, collectionId)
                putExtra(EXTRA_COLLECTION_NAME, collectionName)
            }
    }
}
