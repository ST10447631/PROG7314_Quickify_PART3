package com.quickify.app.ui.quotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.quickify.app.R
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import java.math.BigDecimal
import java.text.NumberFormat

/**
 * Quote comparison: the quotes providers have sent for the customer's request.
 * Opened from [com.quickify.app.ui.sent.RequestSentActivity] with the request's category and suburb
 * passed via intent extras (see [createIntent]).
 * UI only for now: nothing here talks to the backend yet.
 */
class QuoteComparisonActivity : AppCompatActivity() {

    private val tag = "QuoteComparisonActivity"

    // SAMPLE DATA — replace with real API response once GET /requests/{id}/quotes exists.
    private val quotes = listOf(
        Quote(
            id = "sample-1",
            businessName = "Swift Callout Co",
            rating = 4.8f,
            reviewCount = 127,
            tier = ReliabilityTier.GOLD,
            certifications = listOf("IOPSA", "Insured"),
            distanceKm = 2.3,
            amount = BigDecimal("850"),
            arrivalWindow = ArrivalWindow.WITHIN_1_HOUR,
            note = "I can be there within the hour. Price covers callout and labour; parts are extra if needed.",
            documentName = "Itemised quote.pdf"
        ),
        Quote(
            id = "sample-2",
            businessName = "Reliable Trades",
            rating = 4.5f,
            reviewCount = 84,
            tier = ReliabilityTier.SILVER,
            certifications = listOf("Insured"),
            distanceKm = 4.1,
            amount = BigDecimal("720"),
            arrivalWindow = ArrivalWindow.WITHIN_3_HOURS,
            note = "Happy to take a look this afternoon. Final price confirmed on site.",
            documentName = "Itemised quote.pdf"
        ),
        Quote(
            id = "sample-3",
            businessName = "Northside Pros",
            rating = 4.1f,
            reviewCount = 12,
            tier = ReliabilityTier.BRONZE,
            certifications = emptyList(),
            distanceKm = 6.8,
            amount = BigDecimal("590"),
            arrivalWindow = ArrivalWindow.TODAY
            // No note or itemised PDF: exercises the detail screen's hidden-row paths.
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_quote_comparison)
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        if (category == null) {
            Log.e(tag, "Opened without a valid category, finishing")
            finish()
            return
        }
        val suburb = intent.getStringExtra(EXTRA_SUBURB).orEmpty()

        applyWindowInsets()

        findViewById<TextView>(R.id.tvQuotesTitle).text =
            resources.getQuantityString(R.plurals.quotes_title, quotes.size, quotes.size)
        findViewById<TextView>(R.id.tvQuotesSubtitle).text =
            getString(R.string.quotes_subtitle, category.displayName, suburb)

        populateQuoteCards()
    }

    /** Keeps the header below the status bar and the list clear of the nav bar. */
    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.quotesHeader)
        val scroll = findViewById<View>(R.id.quotesScroll)
        val headerTop = header.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.quotesRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            scroll.updatePadding(bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    private fun populateQuoteCards() {
        val container = findViewById<LinearLayout>(R.id.quoteList)
        val priceFormat = NumberFormat.getIntegerInstance()
        quotes.forEach { quote ->
            val card = layoutInflater.inflate(R.layout.item_quote_card, container, false)
            card.findViewById<TextView>(R.id.tvQuoteBusiness).text = quote.businessName
            card.findViewById<TextView>(R.id.tvQuotePrice).text =
                getString(R.string.quote_price, priceFormat.format(quote.amount))
            card.findViewById<TextView>(R.id.tvQuoteRating).showRating(quote.rating)
            card.findViewById<TextView>(R.id.badgeQuoteTier).apply {
                setText(quote.tier.labelRes)
                styleAsTierBadge(quote.tier)
            }
            card.findViewById<TextView>(R.id.tvQuoteDistance).text =
                getString(R.string.quote_distance, quote.distanceKm)
            card.findViewById<TextView>(R.id.tvQuoteArrival).setText(quote.arrivalWindow.labelRes)
            card.setOnClickListener {
                Log.d(tag, "Quote tapped: ${quote.businessName} (${quote.id})")
                startActivity(QuoteDetailActivity.createIntent(this, quote))
            }
            container.addView(card)
        }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_SUBURB = "extra_suburb"

        /** [category] is the category chosen for this request. */
        fun createIntent(context: Context, category: CategoryDto, suburb: String): Intent =
            Intent(context, QuoteComparisonActivity::class.java).apply {
                putExtra(EXTRA_CATEGORY, category)
                putExtra(EXTRA_SUBURB, suburb)
            }
    }
}
