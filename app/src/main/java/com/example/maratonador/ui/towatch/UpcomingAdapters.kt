package com.example.maratonador.ui.towatch

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.maratonador.R
import com.example.maratonador.data.model.UpcomingEpisode
import com.example.maratonador.data.remote.TmdbClient
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class UpcomingHeaderAdapter(
    private val onSeeAll: () -> Unit,
    private val onClick: (UpcomingEpisode) -> Unit,
) : RecyclerView.Adapter<UpcomingHeaderAdapter.ViewHolder>() {

    private var items: List<UpcomingEpisode> = emptyList()

    fun submit(list: List<UpcomingEpisode>) {
        val had = items.isNotEmpty()
        items = list
        when {
            had && list.isEmpty() -> notifyItemRemoved(0)
            !had && list.isNotEmpty() -> notifyItemInserted(0)
            list.isNotEmpty() -> notifyItemChanged(0)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_upcoming_section, parent, false)
        return ViewHolder(view, onSeeAll, onClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items)

    override fun getItemCount(): Int = if (items.isEmpty()) 0 else 1

    class ViewHolder(itemView: View, onSeeAll: () -> Unit, onClick: (UpcomingEpisode) -> Unit) :
        RecyclerView.ViewHolder(itemView) {
        private val adapter = UpcomingAdapter(onClick)

        init {
            itemView.findViewById<View>(R.id.btn_upcoming_see_all).setOnClickListener { onSeeAll() }
            itemView.findViewById<RecyclerView>(R.id.rv_upcoming).apply {
                layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
                this.adapter = this@ViewHolder.adapter
            }
        }

        fun bind(items: List<UpcomingEpisode>) = adapter.submitList(items)
    }
}

private class UpcomingAdapter(
    private val onClick: (UpcomingEpisode) -> Unit,
) : ListAdapter<UpcomingEpisode, UpcomingAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_upcoming, parent, false)
        return ViewHolder(view, onClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class ViewHolder(itemView: View, private val onClick: (UpcomingEpisode) -> Unit) :
        RecyclerView.ViewHolder(itemView) {
        private val poster: ImageView = itemView.findViewById(R.id.iv_upcoming_poster)
        private val meta: TextView = itemView.findViewById(R.id.tv_upcoming_meta)

        fun bind(item: UpcomingEpisode) {
            val context = itemView.context
            val days = ChronoUnit.DAYS.between(LocalDate.now(), item.airDate).toInt().coerceAtLeast(0)
            val remaining = when (days) {
                0 -> context.getString(R.string.upcoming_today)
                1 -> context.getString(R.string.upcoming_tomorrow)
                else -> context.getString(R.string.upcoming_in_days, days)
            }
            meta.text = remaining
            poster.contentDescription = item.title
            poster.load(TmdbClient.imageUrl(item.posterUrl, size = "w185")) { crossfade(true) }
            itemView.setOnClickListener { onClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<UpcomingEpisode>() {
        override fun areItemsTheSame(a: UpcomingEpisode, b: UpcomingEpisode) = a.showTmdbId == b.showTmdbId
        override fun areContentsTheSame(a: UpcomingEpisode, b: UpcomingEpisode) = a == b
    }
}
