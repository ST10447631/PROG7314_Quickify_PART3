package com.quickify.app.ui.quotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.chip.ChipGroup
import com.quickify.app.R
import java.text.NumberFormat

/**
 * Quote detail: everything about one provider's quote, with accept / message actions.
 * Opened from [QuoteComparisonActivity] with the tapped [Quote] passed via an intent extra
 * (see [createIntent]).
 * UI only for now: nothing here talks to the backend yet.
 */
class QuoteDetailActivity : AppCompatActivity() {

    private val tag = "QuoteDetailActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_quote_detail)
        Log.d(tag, "onCreate")

        val quote = intent.getQuoteExtra(EXTRA_QUOTE)
        if (quote == null) {
            Log.e(tag, "Opened without a valid quote, finishing")
            finish()
            return
        }

        applyWindowInsets()
        showQuote(quote)

        findViewById<View>(R.id.btnAcceptQuote).setOnClickListener {
            Log.d(tag, "Accept tapped: ${quote.businessName} (${quote.id}), amount=R${quote.amount}")
            // TODO: accept the quote (POST /requests/{id}/quotes/{quoteId}/accept) before moving on,
            //  with loading and error states.
            startActivity(ConfirmCalloutTimeActivity.createIntent(this, quote))
        }
        findViewById<View>(R.id.btnMessageProvider).setOnClickListener {
            Log.d(tag, "Message before deciding tapped: ${quote.businessName} (${quote.id})")
            // TODO: open a conversation with the provider once messaging exists.
        }
    }

    /** Keeps the content clear of the status bar and the actions clear of the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.detailScroll)
        val footer = findViewById<View>(R.id.detailFooter)
        val scrollTop = scroll.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.detailRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    private fun showQuote(quote: Quote) {
        findViewById<TextView>(R.id.tvDetailBusiness).text = quote.businessName
        val reviews = resources.getQuantityString(R.plurals.quote_reviews, quote.reviewCount, quote.reviewCount)
        val distance = getString(R.string.quote_distance, quote.distanceKm)
        findViewById<TextView>(R.id.tvDetailSummary).apply {
            // The star icon sits beside this text in the layout.
            text = listOf(getString(R.string.rating_value, quote.rating), reviews, distance).joinToString(" · ")
            contentDescription =
                listOf(getString(R.string.rating_description, quote.rating), reviews, distance).joinToString(", ")
        }

        val badges = findViewById<ChipGroup>(R.id.groupBadges)
        addBadge(badges, getString(R.string.quote_detail_tier_badge, getString(quote.tier.labelRes)), quote.tier)
        quote.certifications.forEach { addBadge(badges, it) }

        findViewById<TextView>(R.id.tvDetailPrice).text =
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))
        findViewById<TextView>(R.id.tvDetailArrival).setText(quote.arrivalWindow.labelRes)

        // TODO: open the itemised PDF once documents are served by the API; the row is display-only.
        val cardDocument = findViewById<View>(R.id.cardDocument)
        if (quote.documentName != null) {
            findViewById<TextView>(R.id.tvDocumentName).text = quote.documentName
        } else {
            cardDocument.visibility = View.GONE
        }

        val note = findViewById<TextView>(R.id.tvDetailNote)
        if (!quote.note.isNullOrBlank()) {
            note.text = getString(R.string.quote_detail_note, quote.note)
        } else {
            note.visibility = View.GONE
        }
    }

    /** [tier] gives the badge its gold / silver / bronze colours; other badges keep the coral style. */
    private fun addBadge(group: ChipGroup, text: String, tier: ReliabilityTier? = null) {
        val badge = layoutInflater.inflate(R.layout.item_badge, group, false) as TextView
        badge.text = text
        tier?.let { badge.styleAsTierBadge(it) }
        group.addView(badge)
    }

    companion object {
        private const val EXTRA_QUOTE = "extra_quote"

        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, QuoteDetailActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
            }
    }
}
