package com.example.maratonador.ui.providers

import android.content.res.ColorStateList
import android.widget.ImageView
import android.widget.LinearLayout
import coil.load
import com.example.maratonador.data.remote.TmdbClient
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.RelativeCornerSize
import com.google.android.material.shape.ShapeAppearanceModel

object ProviderIcons {

    private const val MAX_ICONS = 4

    fun fill(
        container: LinearLayout,
        logoPaths: List<String>,
        sizeDp: Int,
        overlapDp: Int,
        strokeColor: ColorStateList?,
        maxIcons: Int = MAX_ICONS,
    ) {
        container.removeAllViews()
        val density = container.resources.displayMetrics.density
        val size = (sizeDp * density).toInt()
        val overlap = (overlapDp * density).toInt()
        val stroke = 1.5f * density
        val shape = ShapeAppearanceModel.builder().setAllCornerSizes(RelativeCornerSize(0.5f)).build()
        logoPaths.take(maxIcons).forEachIndexed { index, path ->
            val icon = ShapeableImageView(container.context).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    if (index > 0) marginStart = -overlap
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                shapeAppearanceModel = shape
                if (strokeColor != null) {
                    strokeWidth = stroke
                    this.strokeColor = strokeColor
                    val padding = (stroke / 2).toInt().coerceAtLeast(1)
                    setPadding(padding, padding, padding, padding)
                }
                load(TmdbClient.imageUrl(path, size = "w92")) { crossfade(true) }
            }
            container.addView(icon)
        }
    }
}
