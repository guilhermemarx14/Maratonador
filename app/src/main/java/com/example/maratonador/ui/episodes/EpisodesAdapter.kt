package com.example.maratonador.ui.episodes

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.R
import com.example.maratonador.data.model.TvEpisode

sealed interface EpisodeRow {
    data class Header(val seasonNumber: Int, val title: String) : EpisodeRow
    data class Episode(
        val episode: TvEpisode,
        val aired: Boolean = true,
        val watched: Boolean = false,
    ) : EpisodeRow
}

class EpisodesAdapter(
    private val onEpisodeClick: (TvEpisode) -> Unit,
    private val onEpisodeMenu: (TvEpisode, View) -> Unit,
    private val onSeasonMenu: (Int, View) -> Unit,
) : ListAdapter<EpisodeRow, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is EpisodeRow.Header -> TYPE_HEADER
            is EpisodeRow.Episode -> TYPE_EPISODE
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(inflater.inflate(R.layout.item_season_header, parent, false), onSeasonMenu)
        } else {
            EpisodeHolder(inflater.inflate(R.layout.item_episode, parent, false), onEpisodeClick, onEpisodeMenu)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is EpisodeRow.Header -> (holder as HeaderHolder).bind(row)
            is EpisodeRow.Episode -> (holder as EpisodeHolder).bind(row)
        }
    }

    class HeaderHolder(
        itemView: View,
        private val onSeasonMenu: (Int, View) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {
        private val titleText: TextView = itemView.findViewById(R.id.tv_season_header)
        private val optionsButton: View = itemView.findViewById(R.id.btn_season_options)

        fun bind(row: EpisodeRow.Header) {
            titleText.text = row.title
            optionsButton.setOnClickListener { onSeasonMenu(row.seasonNumber, optionsButton) }
        }
    }

    class EpisodeHolder(
        itemView: View,
        private val onEpisodeClick: (TvEpisode) -> Unit,
        private val onEpisodeMenu: (TvEpisode, View) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {

        private val titleText: TextView = itemView.findViewById(R.id.tv_episode_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_episode_meta)
        private val optionsButton: View = itemView.findViewById(R.id.btn_episode_options)

        fun bind(row: EpisodeRow.Episode) {
            val episode = row.episode
            titleText.text = "${episode.episodeNumber}. ${episode.name.orEmpty()}"
            metaText.text = listOfNotNull(
                episode.airDate?.takeIf { it.isNotBlank() },
                episode.runtime?.takeIf { it > 0 }?.let { itemView.context.getString(R.string.movie_runtime_format, it) },
            ).joinToString(" \u2022 ")
            itemView.isEnabled = row.aired
            itemView.setOnClickListener { if (row.aired) onEpisodeClick(episode) }
            optionsButton.isEnabled = row.aired
            optionsButton.isVisible = row.aired
            optionsButton.setOnClickListener { onEpisodeMenu(episode, optionsButton) }
            (itemView as ViewGroup).getChildAt(0).alpha = when {
                !row.aired -> UNAIRED_ALPHA
                row.watched -> WATCHED_ALPHA
                else -> 1f
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<EpisodeRow>() {
        override fun areItemsTheSame(oldItem: EpisodeRow, newItem: EpisodeRow): Boolean =
            when {
                oldItem is EpisodeRow.Header && newItem is EpisodeRow.Header ->
                    oldItem.seasonNumber == newItem.seasonNumber
                oldItem is EpisodeRow.Episode && newItem is EpisodeRow.Episode ->
                    oldItem.episode.id == newItem.episode.id
                else -> false
            }

        override fun areContentsTheSame(oldItem: EpisodeRow, newItem: EpisodeRow): Boolean =
            oldItem == newItem
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_EPISODE = 1
        const val WATCHED_ALPHA = 0.45f
        const val UNAIRED_ALPHA = 0.3f
    }
}
