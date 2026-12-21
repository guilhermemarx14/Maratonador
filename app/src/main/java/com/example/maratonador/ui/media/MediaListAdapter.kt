package com.example.maratonador.ui.media

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.maratonador.R
import com.example.maratonador.data.model.CollectionPart
import com.example.maratonador.data.remote.TmdbClient
import com.example.maratonador.data.watched.WatchedMoviesStore

class MediaListAdapter(
    private val onMenuClick: ((CollectionPart, View) -> Unit)? = null,
    private val dimWatched: Boolean = true,
    private val menuOnShows: Boolean = false,
    private val onMovieClick: (CollectionPart) -> Unit,
) : ListAdapter<CollectionPart, MediaListAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_row, parent, false)
        return ViewHolder(view, onMovieClick, onMenuClick, dimWatched, menuOnShows)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    private companion object {
        const val WATCHED_ALPHA = 0.45f
    }

    class ViewHolder(
        itemView: View,
        private val onMovieClick: (CollectionPart) -> Unit,
        private val onMenuClick: ((CollectionPart, View) -> Unit)?,
        private val dimWatched: Boolean,
        private val menuOnShows: Boolean,
    ) : RecyclerView.ViewHolder(itemView) {

        private val posterImage: ImageView = itemView.findViewById(R.id.iv_part_poster)
        private val titleText: TextView = itemView.findViewById(R.id.tv_part_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_part_meta)
        private val overviewText: TextView = itemView.findViewById(R.id.tv_part_overview)
        private val optionsButton: View = itemView.findViewById(R.id.btn_options)
        private val progressContainer: View = itemView.findViewById(R.id.progress_container)
        private val progressBar: com.google.android.material.progressindicator.LinearProgressIndicator =
            itemView.findViewById(R.id.progress_watched)
        private val progressLabel: TextView = itemView.findViewById(R.id.tv_progress_label)

        fun bind(part: CollectionPart) {
            val context = itemView.context
            titleText.text = part.title

            val year = part.releaseDate?.take(4).orEmpty()
            metaText.text = when {
                part.voteAverage > 0 && year.isNotBlank() ->
                    context.getString(R.string.trending_movie_meta_format, part.voteAverage, year)
                part.voteAverage > 0 ->
                    context.getString(R.string.trending_movie_rating_only_format, part.voteAverage)
                else -> year
            }
            metaText.isVisible = metaText.text.isNotBlank()

            overviewText.text = part.overview
            overviewText.isVisible = !part.overview.isNullOrBlank()

            val total = part.totalCount
            val watched = part.watchedCount
            progressContainer.isVisible = total != null && watched != null && total > 0
            if (total != null && watched != null && total > 0) {
                val done = watched.coerceIn(0, total)
                progressBar.max = total
                progressBar.setProgressCompat(done, false)
                progressLabel.text = context.getString(R.string.progress_label_format, done, total - done)
            }

            posterImage.contentDescription = context.getString(R.string.movie_poster_description, part.title)
            posterImage.load(TmdbClient.imageUrl(part.posterPath, size = "w185")) {
                crossfade(true)
            }

            (itemView as ViewGroup).getChildAt(0).alpha =
                if (dimWatched && !part.isShow && WatchedMoviesStore.isWatched(part.id)) 0.45f else 1f

            itemView.setOnClickListener { onMovieClick(part) }

            optionsButton.isVisible = onMenuClick != null && (menuOnShows || !part.isShow)
            optionsButton.setOnClickListener { onMenuClick?.invoke(part, optionsButton) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CollectionPart>() {
        override fun areItemsTheSame(oldItem: CollectionPart, newItem: CollectionPart): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: CollectionPart, newItem: CollectionPart): Boolean =
            oldItem == newItem
    }
}
