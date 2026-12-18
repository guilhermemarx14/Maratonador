package com.example.maratonador.ui.timeline

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.R
import com.example.maratonador.data.model.TimelineEvent

class TimelinePreviewAdapter : ListAdapter<TimelineEvent, TimelinePreviewAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_timeline_preview, parent, false),
        )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), isLast = position == itemCount - 1)
    }

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val line: View = itemView.findViewById(R.id.preview_line)
        private val dot: View = itemView.findViewById(R.id.preview_dot)
        private val title: TextView = itemView.findViewById(R.id.tv_preview_title)
        private val date: TextView = itemView.findViewById(R.id.tv_preview_date)

        fun bind(event: TimelineEvent, isLast: Boolean) {
            line.visibility = if (isLast) View.INVISIBLE else View.VISIBLE
            dot.setBackgroundResource(
                if (event.kind == TimelineEvent.Kind.WATCH) R.drawable.bg_timeline_dot_watch
                else R.drawable.bg_timeline_dot_release,
            )
            title.text = event.title
            date.text = event.dateText
        }
    }

    private object Diff : DiffUtil.ItemCallback<TimelineEvent>() {
        override fun areItemsTheSame(oldItem: TimelineEvent, newItem: TimelineEvent) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: TimelineEvent, newItem: TimelineEvent) = oldItem == newItem
    }
}
