package com.example.maratonador.ui.trending

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.maratonador.R
import com.example.maratonador.data.model.TrendingMovie
import com.example.maratonador.data.remote.TmdbClient

class TrendingMoviesAdapter(
    private val onMovieClick: (TrendingMovie) -> Unit,
) : ListAdapter<TrendingMovie, TrendingMoviesAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_trending_movie, parent, false)
        return ViewHolder(view, onMovieClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        itemView: View,
        private val onMovieClick: (TrendingMovie) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {

        private val posterImage: ImageView = itemView.findViewById(R.id.iv_poster)
        private val titleText: TextView = itemView.findViewById(R.id.tv_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_meta)

        fun bind(movie: TrendingMovie) {
            val context = itemView.context
            titleText.text = movie.title

            val releaseYear = movie.releaseDate?.take(4).orEmpty()
            metaText.text = if (releaseYear.isNotBlank()) {
                context.getString(R.string.trending_movie_meta_format, movie.voteAverage, releaseYear)
            } else {
                context.getString(R.string.trending_movie_rating_only_format, movie.voteAverage)
            }

            posterImage.contentDescription = context.getString(R.string.movie_poster_description, movie.title)
            val posterUrl = TmdbClient.imageUrl(movie.posterPath, size = "w342")
            posterImage.load(posterUrl) {
                crossfade(true)
            }

            itemView.setOnClickListener {
                onMovieClick(movie)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TrendingMovie>() {
        override fun areItemsTheSame(oldItem: TrendingMovie, newItem: TrendingMovie): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: TrendingMovie, newItem: TrendingMovie): Boolean =
            oldItem == newItem
    }
}
