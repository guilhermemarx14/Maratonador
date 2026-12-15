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
import com.example.maratonador.data.model.TrendingMovie
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.ui.trending.TrendingMoviesAdapter
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var trendingRecyclerView: RecyclerView

    private val adapter = TrendingMoviesAdapter { movie ->
        startActivity(MovieDetailActivity.createIntent(this, movie.id, movie.title))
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
                TmdbClient.api.getTrendingMovies(
                    timeWindow = TIME_WINDOW_DAY,
                    language = LANGUAGE_EN_US,
                )
            }.onSuccess { response ->
                showMovies(response.results)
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

    private fun showMovies(movies: List<TrendingMovie>) {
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
        const val TIME_WINDOW_DAY = "day"
        const val LANGUAGE_EN_US = "en-US"
    }
}
