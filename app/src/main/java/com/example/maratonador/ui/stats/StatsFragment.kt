package com.example.maratonador.ui.stats

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.TraktUserStats
import com.example.maratonador.data.remote.TraktClient
import kotlinx.coroutines.launch
import java.text.NumberFormat

class StatsFragment : Fragment(R.layout.fragment_stats) {

    private lateinit var progressBar: ProgressBar
    private lateinit var errorContainer: View
    private lateinit var errorText: TextView
    private lateinit var content: View
    private val auth by lazy { TraktAuthRepository(requireContext().applicationContext) }
    private val numberFormat: NumberFormat = NumberFormat.getIntegerInstance()
    private var skipNextResume = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        progressBar = view.findViewById(R.id.progress_bar)
        errorContainer = view.findViewById(R.id.error_container)
        errorText = view.findViewById(R.id.tv_error)
        content = view.findViewById(R.id.stats_scroll)
        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { load() }
        load()
    }

    override fun onResume() {
        super.onResume()
        if (skipNextResume) {
            skipNextResume = false
        } else {
            load(silent = true)
        }
    }

    private fun load(silent: Boolean = false) {
        if (!silent) {
            progressBar.isVisible = true
            errorContainer.isVisible = false
            content.isVisible = false
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                if (!silent) showMessage(getString(R.string.stats_sign_in_required))
                return@launch
            }
            runCatching {
                TraktClient.api.getUserStats("Bearer $token")
            }.onSuccess { stats ->
                showStats(stats)
            }.onFailure { throwable ->
                if (silent) return@onFailure
                showMessage(
                    getString(
                        R.string.stats_error,
                        throwable.localizedMessage ?: throwable.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun showStats(stats: TraktUserStats) {
        val root = view ?: return
        val movies = stats.movies
        val episodes = stats.episodes
        val shows = stats.shows

        val moviesMinutes = movies?.minutes ?: 0L
        val episodesMinutes = episodes?.minutes ?: 0L
        val totalMinutes = moviesMinutes + episodesMinutes
        val months = totalMinutes / MINUTES_PER_MONTH
        val days = totalMinutes % MINUTES_PER_MONTH / MINUTES_PER_DAY
        val hours = totalMinutes % MINUTES_PER_DAY / MINUTES_PER_HOUR

        root.findViewById<TextView>(R.id.tv_total_months).text = numberFormat.format(months)
        root.findViewById<TextView>(R.id.tv_total_days).text = numberFormat.format(days)
        root.findViewById<TextView>(R.id.tv_total_hours).text = numberFormat.format(hours)
        root.findViewById<TextView>(R.id.tv_total_hours_summary).text =
            getString(R.string.stats_total_hours_format, numberFormat.format(totalMinutes / MINUTES_PER_HOUR))

        fillRows(
            root.findViewById(R.id.movies_rows),
            listOf(
                R.string.stats_time_watched to formatDuration(moviesMinutes),
                R.string.stats_movies_watched to numberFormat.format(movies?.watched ?: 0),
                R.string.stats_plays to numberFormat.format(movies?.plays ?: 0),
                R.string.stats_comments to numberFormat.format(movies?.comments ?: 0),
            ),
        )
        fillRows(
            root.findViewById(R.id.shows_rows),
            listOf(
                R.string.stats_time_watched to formatDuration(episodesMinutes),
                R.string.stats_shows_watched to numberFormat.format(shows?.watched ?: 0),
                R.string.stats_episodes_watched to numberFormat.format(episodes?.watched ?: 0),
                R.string.stats_plays to numberFormat.format(episodes?.plays ?: 0),
                R.string.stats_comments to numberFormat.format(shows?.comments ?: 0),
            ),
        )
        progressBar.isVisible = false
        errorContainer.isVisible = false
        content.isVisible = true
    }

    private fun fillRows(container: LinearLayout, rows: List<Pair<Int, String>>) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(container.context)
        rows.forEach { (label, value) ->
            val row = inflater.inflate(R.layout.item_stat_row, container, false)
            row.findViewById<TextView>(R.id.stat_label).setText(label)
            row.findViewById<TextView>(R.id.stat_value).text = value
            container.addView(row)
        }
    }

    private fun formatDuration(totalMinutes: Long): String {
        val days = totalMinutes / MINUTES_PER_DAY
        val hours = totalMinutes % MINUTES_PER_DAY / MINUTES_PER_HOUR
        val minutes = totalMinutes % MINUTES_PER_HOUR
        return getString(R.string.stats_duration_format, numberFormat.format(days), hours, minutes)
    }

    private fun showMessage(message: String) {
        progressBar.isVisible = false
        errorContainer.isVisible = true
        content.isVisible = false
        errorText.text = message
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60L
        const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
        const val MINUTES_PER_MONTH = 30 * MINUTES_PER_DAY
    }
}
