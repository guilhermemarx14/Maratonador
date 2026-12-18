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
import com.example.maratonador.data.model.TrendingMovieUi

class TrendingMoviesAdapter(
    private val onMovieClick: (TrendingMovieUi) -> Unit,
) : ListAdapter<TrendingMovieUi, TrendingMoviesAdapter.ViewHolder>(DiffCallback) {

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
        private val onMovieClick: (TrendingMovieUi) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {

        private val posterImage: ImageView = itemView.findViewById(R.id.iv_poster)
        private val titleText: TextView = itemView.findViewById(R.id.tv_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_meta)

        fun bind(movie: TrendingMovieUi) {
            val context = itemView.context
            titleText.text = movie.title

            val rating = movie.rating
            metaText.text = when {
                rating != null && movie.year != null ->
                    context.getString(R.string.trending_movie_meta_format, rating, movie.year.toString())
                rating != null -> context.getString(R.string.trending_movie_rating_only_format, rating)
                else -> movie.year?.toString().orEmpty()
            }

            posterImage.contentDescription = context.getString(R.string.movie_poster_description, movie.title)
            posterImage.load(movie.posterUrl) {
                crossfade(true)
            }

            itemView.setOnClickListener {
                onMovieClick(movie)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TrendingMovieUi>() {
        override fun areItemsTheSame(oldItem: TrendingMovieUi, newItem: TrendingMovieUi): Boolean =
            oldItem.tmdbId == newItem.tmdbId

        override fun areContentsTheSame(oldItem: TrendingMovieUi, newItem: TrendingMovieUi): Boolean =
            oldItem == newItem
    }
}
