package com.example.maratonador.ui.providers

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil.load
import com.example.maratonador.R
import com.example.maratonador.data.model.TmdbWatchProvider
import com.example.maratonador.data.model.WatchProviderInfo
import com.example.maratonador.data.remote.TmdbClient

object WatchProviderList {

    fun render(container: LinearLayout, info: WatchProviderInfo) {
        container.removeAllViews()
        addGroup(container, R.string.watch_group_stream, info.streamAll(), info.link)
        addGroup(container, R.string.watch_group_rent, info.rent, info.link)
        addGroup(container, R.string.watch_group_buy, info.buy, info.link)
    }

    private fun addGroup(
        container: LinearLayout,
        titleRes: Int,
        providers: List<TmdbWatchProvider>,
        link: String?,
    ) {
        if (providers.isEmpty()) return
        val inflater = LayoutInflater.from(container.context)
        val header = inflater.inflate(R.layout.item_watch_provider_header, container, false) as TextView
        header.setText(titleRes)
        container.addView(header)
        providers.forEach { provider ->
            val row = inflater.inflate(R.layout.item_watch_provider, container, false)
            row.findViewById<TextView>(R.id.tv_provider_name).text = provider.providerName
            row.findViewById<ImageView>(R.id.iv_provider_logo)
                .load(TmdbClient.imageUrl(provider.logoPath, size = "w92")) { crossfade(true) }
            if (link != null) {
                row.setOnClickListener {
                    runCatching { it.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                }
            } else {
                row.isClickable = false
            }
            container.addView(row)
        }
    }
}
