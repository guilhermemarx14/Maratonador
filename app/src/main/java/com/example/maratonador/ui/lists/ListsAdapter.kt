package com.example.maratonador.ui.lists

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.R
import com.example.maratonador.data.model.TraktList

class ListsAdapter(
    private val onListClick: (TraktList) -> Unit,
    private val onMenuClick: (TraktList, View) -> Unit,
) : ListAdapter<TraktList, ListsAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_trakt_list, parent, false)
        return ViewHolder(view, onListClick, onMenuClick)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ViewHolder(
        itemView: View,
        private val onListClick: (TraktList) -> Unit,
        private val onMenuClick: (TraktList, View) -> Unit,
    ) : RecyclerView.ViewHolder(itemView) {
        private val optionsButton: View = itemView.findViewById(R.id.btn_list_options)
        private val nameText: TextView = itemView.findViewById(R.id.tv_list_name)
        private val descriptionText: TextView = itemView.findViewById(R.id.tv_list_description)
        private val countText: TextView = itemView.findViewById(R.id.tv_list_count)

        fun bind(list: TraktList) {
            nameText.text = list.name
            itemView.setOnClickListener { onListClick(list) }
            optionsButton.setOnClickListener { onMenuClick(list, optionsButton) }
            descriptionText.text = list.description
            descriptionText.isVisible = !list.description.isNullOrBlank()
            countText.text = itemView.resources.getQuantityString(
                R.plurals.lists_item_count,
                list.itemCount,
                list.itemCount,
            )
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<TraktList>() {
        override fun areItemsTheSame(oldItem: TraktList, newItem: TraktList): Boolean =
            oldItem.ids?.trakt == newItem.ids?.trakt && oldItem.name == newItem.name

        override fun areContentsTheSame(oldItem: TraktList, newItem: TraktList): Boolean =
            oldItem == newItem
    }
}
