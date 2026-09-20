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
import androidx.lifecycle.lifecycleScope
import com.quickify.app.R
import com.quickify.app.data.QuoteRepository
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import com.quickify.app.ui.common.LoadStateView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import javax.inject.Inject

/**
 * Quote comparison: the quotes providers have sent for the customer's request, loaded from the API
 * through [QuoteRepository] (with loading, error and empty states).
 * Opened from [com.quickify.app.ui.sent.RequestSentActivity] with the request's id, category and suburb
 * passed via intent extras (see [createIntent]).
 */
@AndroidEntryPoint
class QuoteComparisonActivity : AppCompatActivity() {

    private val tag = "QuoteComparisonActivity"

    @Inject
    lateinit var quoteRepository: QuoteRepository

    private lateinit var loadState: LoadStateView
    private lateinit var requestId: String
    private var loadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_quote_comparison)
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        val id = intent.getStringExtra(EXTRA_REQUEST_ID)
        if (category == null || id.isNullOrBlank()) {
            Log.e(tag, "Opened without a valid category or request id, finishing")
            finish()
            return
        }
        requestId = id
        val suburb = intent.getStringExtra(EXTRA_SUBURB).orEmpty()

        applyWindowInsets()

        findViewById<TextView>(R.id.tvQuotesSubtitle).text =
            getString(R.string.quotes_subtitle, category.displayName, suburb)
        loadState = LoadStateView(findViewById(R.id.quotesLoadState)) { loadQuotes() }

        loadQuotes()
    }

    override fun onRestart() {
        super.onRestart()
        // Back from a quote's detail: it may have been withdrawn or the request closed meanwhile.
        loadQuotes()
    }

    private fun loadQuotes() {
        loadJob?.cancel()
        findViewById<TextView>(R.id.tvQuotesTitle).setText(R.string.quotes_heading)
        findViewById<View>(R.id.quotesScroll).visibility = View.GONE
        findViewById<View>(R.id.quotesEmpty).visibility = View.GONE
        loadState.showLoading(R.string.quotes_loading)
        loadJob = lifecycleScope.launch {
            quoteRepository.getQuotes(requestId)
                .onSuccess { quotes ->
                    loadState.hide()
                    if (quotes.isEmpty()) showEmpty() else showQuotes(quotes)
                }
                .onFailure { loadState.showError(it.toLoadError()) }
        }
    }

    private fun showEmpty() {
        findViewById<View>(R.id.quotesEmpty).visibility = View.VISIBLE
    }

    private fun showQuotes(quotes: List<Quote>) {
        findViewById<TextView>(R.id.tvQuotesTitle).text =
            resources.getQuantityString(R.plurals.quotes_title, quotes.size, quotes.size)
        findViewById<View>(R.id.quotesScroll).visibility = View.VISIBLE
        populateQuoteCards(quotes)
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

    private fun populateQuoteCards(quotes: List<Quote>) {
        val container = findViewById<LinearLayout>(R.id.quoteList)
        container.removeAllViews()
        val priceFormat = NumberFormat.getIntegerInstance()
        quotes.forEach { quote ->
            val card = layoutInflater.inflate(R.layout.item_quote_card, container, false)
            card.findViewById<TextView>(R.id.tvQuoteBusiness).text = quote.businessName
            card.findViewById<TextView>(R.id.tvQuotePrice).text =
                getString(R.string.quote_price, priceFormat.format(quote.amount))
            // A provider with no rating yet shows no star rather than "0.0".
            val hasRating = quote.rating > 0f
            card.findViewById<View>(R.id.ivQuoteStar).visibility = if (hasRating) View.VISIBLE else View.GONE
            card.findViewById<TextView>(R.id.tvQuoteRating).apply {
                visibility = if (hasRating) View.VISIBLE else View.GONE
                if (hasRating) showRating(quote.rating)
            }
            card.findViewById<TextView>(R.id.badgeQuoteTier).apply {
                setText(quote.tier.labelRes)
                styleAsTierBadge(quote.tier)
            }
            card.findViewById<TextView>(R.id.tvQuoteDistance).apply {
                val distance = quote.distanceKm
                visibility = if (distance != null) View.VISIBLE else View.GONE
                if (distance != null) text = getString(R.string.quote_distance, distance)
            }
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
        private const val EXTRA_REQUEST_ID = "extra_request_id"
        private const val EXTRA_SUBURB = "extra_suburb"

        /** [category] is the category chosen for this request; [requestId] is the request whose quotes to load. */
        fun createIntent(context: Context, category: CategoryDto, suburb: String, requestId: String): Intent =
            Intent(context, QuoteComparisonActivity::class.java).apply {
                putExtra(EXTRA_CATEGORY, category)
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_SUBURB, suburb)
            }
    }
}
