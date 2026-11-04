package com.quickify.app.ui.common

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.google.android.material.button.MaterialButton
import com.quickify.app.R

class EmptyStateView(private val root: View) {

    private val icon: ImageView = root.findViewById(R.id.emptyStateIcon)
    private val title: TextView = root.findViewById(R.id.tvEmptyStateTitle)
    private val message: TextView = root.findViewById(R.id.tvEmptyStateMessage)
    private val action: MaterialButton = root.findViewById(R.id.btnEmptyStateAction)

    fun bind(
        @DrawableRes iconRes: Int,
        @StringRes titleRes: Int,
        @StringRes messageRes: Int,
        @StringRes actionLabelRes: Int? = null,
        onAction: (() -> Unit)? = null
    ) {
        icon.setImageResource(iconRes)
        title.setText(titleRes)
        message.setText(messageRes)
        if (actionLabelRes != null && onAction != null) {
            action.setText(actionLabelRes)
            action.visibility = View.VISIBLE
            action.setOnClickListener { onAction() }
        } else {
            action.visibility = View.GONE
            action.setOnClickListener(null)
        }
    }

    fun show() {
        root.visibility = View.VISIBLE
    }

    fun hide() {
        root.visibility = View.GONE
    }
}
