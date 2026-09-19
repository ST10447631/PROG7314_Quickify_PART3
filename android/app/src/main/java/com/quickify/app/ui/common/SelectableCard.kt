package com.quickify.app.ui.common

import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import com.quickify.app.R

/** Shared selected / unselected look for option cards: coral border and soft fill when selected. */
fun MaterialCardView.applySelectedStyle(selected: Boolean) {
    isSelected = selected
    setCardBackgroundColor(
        ContextCompat.getColor(context, if (selected) R.color.surface_selected else R.color.white)
    )
    setStrokeColor(
        ContextCompat.getColorStateList(context, if (selected) R.color.brand_coral else R.color.border_subtle)
    )
    strokeWidth = ((if (selected) 2f else 1.5f) * resources.displayMetrics.density).toInt()
}
