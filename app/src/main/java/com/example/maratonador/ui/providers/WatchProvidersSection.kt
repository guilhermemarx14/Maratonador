package com.example.maratonador.ui.providers

import android.content.res.ColorStateList
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.isVisible
import com.example.maratonador.R
import com.example.maratonador.data.model.WatchProviderInfo
import com.google.android.material.color.MaterialColors

class WatchProvidersSection(
    private val root: View,
    private val onClick: () -> Unit,
) {

    private val icons: LinearLayout = root.findViewById(R.id.ll_watch_icons)
    private val unavailable: View = root.findViewById(R.id.tv_watch_unavailable)
    private val chevron: View = root.findViewById(R.id.tv_watch_chevron)

    fun bind(info: WatchProviderInfo?) {
        val available = info != null
        icons.isVisible = available
        chevron.isVisible = available
        unavailable.isVisible = !available
        root.isClickable = available
        root.isFocusable = available
        if (info == null) {
            root.setOnClickListener(null)
            root.isClickable = false
            root.isVisible = true
            return
        }
        val background = MaterialColors.getColor(root, android.R.attr.colorBackground)
        ProviderIcons.fill(
            container = icons,
            logoPaths = info.previewLogos(),
            sizeDp = 40,
            overlapDp = 12,
            strokeColor = ColorStateList.valueOf(background),
            maxIcons = MAX_ICONS,
        )
        root.setOnClickListener { onClick() }
        root.isVisible = true
    }

    private companion object {
        const val MAX_ICONS = 6
    }
}
