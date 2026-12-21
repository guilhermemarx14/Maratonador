package com.example.maratonador.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.maratonador.R

class HistoryHeaderAdapter(
    private val title: String,
) : RecyclerView.Adapter<HistoryHeaderAdapter.ViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history_header, parent, false)
        return ViewHolder(view as TextView)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.textView.text = title
    }

    override fun getItemCount(): Int = 1

    class ViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)
}
