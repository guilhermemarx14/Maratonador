package com.example.maratonador.ui.trending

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
import com.example.maratonador.data.model.TrendingMediaUi
import com.example.maratonador.data.watched.WatchedMoviesStore
import com.example.maratonador.ui.providers.ProviderIcons

class TrendingMediaAdapter(
    private val onMenuClick: ((TrendingMediaUi, View) -> Unit)? = null,
    private val dimWatched: Boolean = true,
    private val onMovieClick: (TrendingMediaUi) -> Unit,
) : ListAdapter<TrendingMediaUi, TrendingMediaAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_card, parent, false)
        return ViewHolder(view, onMovieClick, onMenuClick, dimWatched)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        itemView: View,
        private val onMovieClick: (TrendingMediaUi) -> Unit,
        private val onMenuClick: ((TrendingMediaUi, View) -> Unit)?,
        private val dimWatched: Boolean,
    ) : RecyclerView.ViewHolder(itemView) {

        private val posterImage: ImageView = itemView.findViewById(R.id.iv_poster)
        private val titleText: TextView = itemView.findViewById(R.id.tv_title)
        private val metaText: TextView = itemView.findViewById(R.id.tv_meta)
        private val optionsButton: View = itemView.findViewById(R.id.btn_options)
        private val providersContainer: android.widget.LinearLayout = itemView.findViewById(R.id.ll_card_providers)

        fun bind(movie: TrendingMediaUi) {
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

            (itemView as ViewGroup).getChildAt(0).alpha =
                if (dimWatched && WatchedMoviesStore.isWatched(movie.tmdbId)) 0.45f else 1f

            itemView.setOnClickListener {
                onMovieClick(movie)
            }

            val logos = movie.providerLogos.orEmpty()
            ProviderIcons.fill(
                providersContainer,
                logos,
                sizeDp = 18,
                overlapDp = 9,
                strokeColor = (itemView as? com.google.android.material.card.MaterialCardView)?.cardBackgroundColor,
                maxIcons = MAX_ICONS,
            )
            providersContainer.isVisible = logos.isNotEmpty()

            optionsButton.isVisible = onMenuClick != null
            optionsButton.setOnClickListener { onMenuClick?.invoke(movie, optionsButton) }
        }
    }

    private companion object {
        const val MAX_ICONS = 3
    }

    private object DiffCallback : DiffUtil.ItemCallback<TrendingMediaUi>() {
        override fun areItemsTheSame(oldItem: TrendingMediaUi, newItem: TrendingMediaUi): Boolean =
            oldItem.tmdbId == newItem.tmdbId

        override fun areContentsTheSame(oldItem: TrendingMediaUi, newItem: TrendingMediaUi): Boolean =
            oldItem == newItem
    }
}
