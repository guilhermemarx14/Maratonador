package com.example.maratonador

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import coil.load
import com.example.maratonador.data.model.TvEpisode
import com.example.maratonador.data.remote.TmdbClient
import com.google.android.material.appbar.MaterialToolbar

class EpisodeDetailActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_episode_detail)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.episode_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            title = intent.getStringExtra(EXTRA_SHOW_NAME).orEmpty()
            setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }

        val season = intent.getIntExtra(EXTRA_SEASON, 0)
        val number = intent.getIntExtra(EXTRA_NUMBER, 0)
        val voteCount = intent.getIntExtra(EXTRA_VOTE_COUNT, 0)
        val runtime = intent.getIntExtra(EXTRA_RUNTIME, 0)
        val airDate = intent.getStringExtra(EXTRA_AIR_DATE)
        val overview = intent.getStringExtra(EXTRA_OVERVIEW)

        findViewById<ImageView>(R.id.iv_episode_still)
            .load(TmdbClient.imageUrl(intent.getStringExtra(EXTRA_STILL), size = "w780")) { crossfade(true) }
        findViewById<TextView>(R.id.tv_episode_code).text = getString(R.string.episode_code_format, season, number)
        findViewById<TextView>(R.id.tv_episode_name).text = intent.getStringExtra(EXTRA_NAME).orEmpty()
        findViewById<TextView>(R.id.tv_episode_metadata).text = listOfNotNull(
            airDate?.takeIf { it.isNotBlank() }?.let { getString(R.string.episode_aired_format, it) },
            runtime.takeIf { it > 0 }?.let { getString(R.string.movie_runtime_format, it) },
        ).joinToString(" \u2022 ")
        findViewById<TextView>(R.id.tv_episode_rating).apply {
            text = getString(R.string.movie_rating_format, intent.getDoubleExtra(EXTRA_RATING, 0.0), voteCount)
            isVisible = voteCount > 0
        }
        findViewById<TextView>(R.id.tv_episode_overview).text =
            overview?.takeIf { it.isNotBlank() } ?: getString(R.string.show_no_overview)
    }

    companion object {
        private const val EXTRA_SHOW_NAME = "extra_show_name"
        private const val EXTRA_SEASON = "extra_season"
        private const val EXTRA_NUMBER = "extra_number"
        private const val EXTRA_NAME = "extra_name"
        private const val EXTRA_OVERVIEW = "extra_overview"
        private const val EXTRA_AIR_DATE = "extra_air_date"
        private const val EXTRA_RUNTIME = "extra_runtime"
        private const val EXTRA_STILL = "extra_still"
        private const val EXTRA_RATING = "extra_rating"
        private const val EXTRA_VOTE_COUNT = "extra_vote_count"

        fun createIntent(context: Context, showName: String, episode: TvEpisode): Intent =
            Intent(context, EpisodeDetailActivity::class.java).apply {
                putExtra(EXTRA_SHOW_NAME, showName)
                putExtra(EXTRA_SEASON, episode.seasonNumber)
                putExtra(EXTRA_NUMBER, episode.episodeNumber)
                putExtra(EXTRA_NAME, episode.name)
                putExtra(EXTRA_OVERVIEW, episode.overview)
                putExtra(EXTRA_AIR_DATE, episode.airDate)
                putExtra(EXTRA_RUNTIME, episode.runtime ?: 0)
                putExtra(EXTRA_STILL, episode.stillPath)
                putExtra(EXTRA_RATING, episode.voteAverage)
                putExtra(EXTRA_VOTE_COUNT, episode.voteCount)
            }
    }
}
