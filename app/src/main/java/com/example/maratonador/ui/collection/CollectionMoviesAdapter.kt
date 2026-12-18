package com.example.maratonador.ui.collection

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

class CollectionMoviesAdapter(
    private val onMovieClick: (CollectionPart) -> Unit,
) : ListAdapter<CollectionPart, CollectionMoviesAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_collection_movie, parent, false)
        return ViewHolder(view, onMovieClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        itemView: View,
        private val onMovieClick: (CollectionPart) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {

        private val posterImage: ImageView = itemView.findViewById(R.id.iv_part_poster)
        private val titleText: TextView = itemView.findViewById(R.id.tv_part_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_part_meta)
        private val overviewText: TextView = itemView.findViewById(R.id.tv_part_overview)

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

            posterImage.contentDescription = context.getString(R.string.movie_poster_description, part.title)
            posterImage.load(TmdbClient.imageUrl(part.posterPath, size = "w185")) {
                crossfade(true)
            }

            itemView.setOnClickListener { onMovieClick(part) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CollectionPart>() {
        override fun areItemsTheSame(oldItem: CollectionPart, newItem: CollectionPart): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: CollectionPart, newItem: CollectionPart): Boolean =
            oldItem == newItem
    }
}
