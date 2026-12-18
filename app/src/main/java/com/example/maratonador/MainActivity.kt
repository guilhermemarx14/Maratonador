package com.example.maratonador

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
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.data.model.TrendingMovieUi
import com.example.maratonador.data.model.toUi
import com.example.maratonador.data.remote.TraktClient
import com.example.maratonador.ui.trending.TrendingMoviesAdapter
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var trendingRecyclerView: RecyclerView

    private val adapter = TrendingMoviesAdapter { movie ->
        startActivity(
            MovieDetailActivity.createIntent(this, movie.tmdbId, movie.title, movie.traktId),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        bindViews()
        loadTrendingMovies()
    }

    private fun bindViews() {
        progressBar = findViewById(R.id.progress_bar)
        errorContainer = findViewById(R.id.error_container)
        errorText = findViewById(R.id.tv_error)
        trendingRecyclerView = findViewById(R.id.rv_trending_movies)

        trendingRecyclerView.layoutManager = GridLayoutManager(this, GRID_SPAN_COUNT)
        trendingRecyclerView.adapter = adapter

        findViewById<Button>(R.id.btn_retry).setOnClickListener {
            loadTrendingMovies()
        }
    }

    private fun loadTrendingMovies() {
        showLoading()
        lifecycleScope.launch {
            runCatching {
                TraktClient.api.getTrendingMovies().mapNotNull { it.toUi() }
            }.onSuccess { movies ->
                showMovies(movies)
            }.onFailure { throwable ->
                showError(throwable.localizedMessage ?: throwable.javaClass.simpleName)
            }
        }
    }

    private fun showLoading() {
        progressBar.isVisible = true
        errorContainer.isVisible = false
        trendingRecyclerView.isVisible = false
    }

    private fun showMovies(movies: List<TrendingMovieUi>) {
        progressBar.isVisible = false
        errorContainer.isVisible = false
        trendingRecyclerView.isVisible = true
        adapter.submitList(movies)
    }

    private fun showError(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        trendingRecyclerView.isVisible = false
        errorText.text = getString(R.string.trending_error, message)
    }

    private companion object {
        const val GRID_SPAN_COUNT = 2
    }
}
