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
import com.example.maratonador.ui.providers.ProviderIcons

class MediaListAdapter(
    private val onMenuClick: ((CollectionPart, View) -> Unit)? = null,
    private val dimWatched: Boolean = true,
    private val menuOnShows: Boolean = false,
    private val providersAtBottom: Boolean = false,
    private val reserveProviderSpace: Boolean = false,
    private val maxOverviewLines: Int = 2,
    private val onMovieClick: (CollectionPart) -> Unit,
) : ListAdapter<CollectionPart, MediaListAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_row, parent, false)
        return ViewHolder(view, onMovieClick, onMenuClick, dimWatched, menuOnShows, providersAtBottom, reserveProviderSpace, maxOverviewLines)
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
        private val providersAtBottom: Boolean,
        private val reserveProviderSpace: Boolean,
        private val maxOverviewLines: Int,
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
        private val footnoteText: TextView = itemView.findViewById(R.id.tv_part_footnote)
        private val metaRow: View = itemView.findViewById(R.id.meta_row)
        private val footerRow: View = itemView.findViewById(R.id.footer_row)
        private val bottomProviders: android.widget.LinearLayout =
            itemView.findViewById(R.id.ll_part_providers_bottom)
        private val providersContainer: android.widget.LinearLayout = itemView.findViewById(R.id.ll_part_providers)

        init {
            titleText.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitOverview() }
        }

        private fun fitOverview() {
            val used = (if (titleText.lineCount >= 2) 1 else 0) + (if (footnoteText.isVisible && !providersAtBottom) 1 else 0)
            val target = (maxOverviewLines - used).coerceAtLeast(1)
            if (overviewText.maxLines != target) overviewText.post { overviewText.maxLines = target }
        }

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

            overviewText.text = part.overview
            overviewText.isVisible = !part.overview.isNullOrBlank()

            footnoteText.text = part.footnote
            footnoteText.isVisible = !part.footnote.isNullOrBlank()
            fitOverview()

            val logos = part.providerLogos.orEmpty()
            val strokeColor = (itemView as? com.google.android.material.card.MaterialCardView)?.cardBackgroundColor
            val topLogos = if (providersAtBottom) emptyList() else logos
            val bottomLogos = if (providersAtBottom) logos else emptyList()
            ProviderIcons.fill(providersContainer, topLogos, sizeDp = 18, overlapDp = 9, strokeColor = strokeColor)
            providersContainer.isVisible = topLogos.isNotEmpty()
            metaRow.isVisible = metaText.text.isNotBlank() || topLogos.isNotEmpty()
            ProviderIcons.fill(bottomProviders, bottomLogos, sizeDp = 18, overlapDp = 9, strokeColor = strokeColor)
            bottomProviders.isVisible = bottomLogos.isNotEmpty()
            footerRow.visibility = when {
                footnoteText.isVisible || bottomLogos.isNotEmpty() -> View.VISIBLE
                reserveProviderSpace -> View.INVISIBLE
                else -> View.GONE
            }
            val density = context.resources.displayMetrics.density
            val iconsWidth = if (bottomLogos.isEmpty()) 0 else 18 + (minOf(bottomLogos.size, 4) - 1) * 9
            footerRow.setPaddingRelative(0, 0, ((if (iconsWidth == 0) 0 else iconsWidth + 4) * density).toInt(), 0)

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
