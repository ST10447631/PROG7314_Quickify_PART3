package com.quickify.app.ui.provider

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.quickify.app.R
import com.quickify.app.network.dto.FeedItemResponse

/**
 * Cards for the provider's job feed. Shows the suburb and distance only -
 * the customer's exact address is never part of the feed (staged disclosure).
 */
class FeedAdapter(
    private val onJobClick: (FeedItemResponse) -> Unit
) : ListAdapter<FeedItemResponse, FeedAdapter.JobViewHolder>(Diff) {

    object Diff : DiffUtil.ItemCallback<FeedItemResponse>() {
        override fun areItemsTheSame(a: FeedItemResponse, b: FeedItemResponse) = a.requestId == b.requestId
        override fun areContentsTheSame(a: FeedItemResponse, b: FeedItemResponse) = a == b
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JobViewHolder =
        JobViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_feed_job, parent, false))

    override fun onBindViewHolder(holder: JobViewHolder, position: Int) = holder.bind(getItem(position))

    inner class JobViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val tvUrgency: TextView = view.findViewById(R.id.tvUrgency)
        private val tvBadge: TextView = view.findViewById(R.id.tvBadge)
        private val tvTitle: TextView = view.findViewById(R.id.tvJobCardTitle)
        private val tvDescription: TextView = view.findViewById(R.id.tvJobCardDescription)
        private val tvMeta: TextView = view.findViewById(R.id.tvJobCardMeta)

        fun bind(job: FeedItemResponse) {
            // Emergencies stand out so providers can prioritise them
            val (label, colour) = when (job.urgency) {
                "Emergency" -> "EMERGENCY" to "#D32F2F"
                "SameDay" -> "SAME DAY" to "#F57C00"
                else -> "FLEXIBLE" to "#388E3C"
            }
            tvUrgency.text = label
            tvUrgency.setTextColor(Color.parseColor(colour))

            tvTitle.text = "${job.categoryName} · ${job.suburb}"
            tvDescription.text = job.descriptionPreview
            tvMeta.text = "%.1f km away · %d of %d quotes".format(job.distanceKm, job.activeQuoteCount, job.maxQuotes)

            val badge = when {
                job.myQuoteStatus == "Pending" -> "You quoted"
                job.myQuoteStatus == "Accepted" -> "Accepted"
                job.quoteSlotsFull -> "Full"
                else -> null
            }
            tvBadge.text = badge
            tvBadge.visibility = if (badge == null) View.GONE else View.VISIBLE

            itemView.setOnClickListener { onJobClick(job) }
        }
    }
}
