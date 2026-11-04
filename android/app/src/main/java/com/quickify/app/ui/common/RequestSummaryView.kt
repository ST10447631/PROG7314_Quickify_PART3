package com.quickify.app.ui.common

import android.view.View
import android.widget.TextView
import com.quickify.app.R

class RequestSummaryView(private val root: View) {

    private val category: TextView = root.findViewById(R.id.tvSummaryCategory)
    private val urgency: TextView = root.findViewById(R.id.tvSummaryUrgency)
    private val description: TextView = root.findViewById(R.id.tvSummaryDescription)

    fun bind(categoryName: String?, descriptionText: String?, urgencyLabel: String?) {
        val name = categoryName?.trim()?.takeIf { it.isNotEmpty() }
        val detail = descriptionText?.trim()?.takeIf { it.isNotEmpty() }
        val urgencyText = urgencyLabel?.trim()?.takeIf { it.isNotEmpty() }

        if (name == null && detail == null && urgencyText == null) {
            hide()
            return
        }

        category.visibility = if (name == null) View.GONE else View.VISIBLE
        category.text = name

        urgency.visibility = if (urgencyText == null) View.GONE else View.VISIBLE
        urgency.text = urgencyText

        description.visibility = if (detail == null) View.GONE else View.VISIBLE
        description.text = detail

        root.visibility = View.VISIBLE
    }

    fun hide() {
        root.visibility = View.GONE
    }
}
