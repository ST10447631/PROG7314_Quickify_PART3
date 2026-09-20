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
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.quickify.app.R
import com.quickify.app.data.AcceptOutcome
import com.quickify.app.data.LoadError
import com.quickify.app.data.QuoteRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.NumberFormat
import javax.inject.Inject

/**
 * Quote detail: everything about one provider's quote, with accept / message actions.
 * Opened from [QuoteComparisonActivity] with the tapped [Quote] passed via an intent extra
 * (see [createIntent]). Accepting calls the API through [QuoteRepository] before moving on, with
 * loading and error states in the footer.
 */
@AndroidEntryPoint
class QuoteDetailActivity : AppCompatActivity() {

    private val tag = "QuoteDetailActivity"

    @Inject
    lateinit var quoteRepository: QuoteRepository

    private lateinit var btnAccept: MaterialButton
    private lateinit var progress: View
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView
    private var acceptJob: Job? = null

    // After a few seconds of waiting, explain that the server may be cold-starting.
    private val revealSlowHint = Runnable {
        statusMessage.setText(R.string.load_slow_hint)
        statusMessage.visibility = View.VISIBLE
    }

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

        btnAccept = findViewById(R.id.btnAcceptQuote)
        progress = findViewById(R.id.progressAccept)
        statusTitle = findViewById(R.id.tvAcceptStatusTitle)
        statusMessage = findViewById(R.id.tvAcceptStatusMessage)

        btnAccept.setOnClickListener {
            Log.d(tag, "Accept tapped: ${quote.businessName} (${quote.id}), amount=R${quote.amount}")
            acceptQuote(quote)
        }
        findViewById<View>(R.id.btnMessageProvider).setOnClickListener {
            Log.d(tag, "Message before deciding tapped: ${quote.businessName} (${quote.id})")
            // TODO: open a conversation with the provider once messaging exists.
        }
    }

    override fun onDestroy() {
        if (::btnAccept.isInitialized) btnAccept.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private fun acceptQuote(quote: Quote) {
        if (acceptJob?.isActive == true) return
        renderAccepting()
        acceptJob = lifecycleScope.launch {
            when (val outcome = quoteRepository.acceptQuote(quote.requestId, quote.id)) {
                AcceptOutcome.Accepted -> {
                    renderIdle()
                    startActivity(ConfirmCalloutTimeActivity.createIntent(this@QuoteDetailActivity, quote))
                }
                AcceptOutcome.NoLongerAvailable -> renderUnavailable()
                is AcceptOutcome.Failed -> renderFailed(outcome.error)
            }
        }
    }

    private fun renderIdle() {
        btnAccept.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        btnAccept.isEnabled = true
        btnAccept.setText(R.string.quote_detail_accept)
    }

    private fun renderAccepting() {
        renderIdle()
        progress.visibility = View.VISIBLE
        btnAccept.isEnabled = false
        btnAccept.setText(R.string.quote_detail_accepting)
        btnAccept.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    private fun renderFailed(error: LoadError) {
        renderIdle()
        when (error) {
            LoadError.NO_INTERNET -> {
                statusTitle.setText(R.string.load_error_no_internet_title)
                statusMessage.setText(R.string.load_error_no_internet_message)
            }
            LoadError.SERVER -> {
                statusTitle.setText(R.string.load_error_server_title)
                statusMessage.setText(R.string.load_error_server_message)
            }
            LoadError.UNAUTHORIZED -> {
                statusTitle.setText(R.string.load_error_unauthorized_title)
                statusMessage.setText(R.string.load_error_unauthorized_message)
            }
        }
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnAccept.setText(R.string.load_retry)
    }

    /** The quote was taken or the request closed: retrying can't help, so the button stays off. */
    private fun renderUnavailable() {
        renderIdle()
        statusTitle.setText(R.string.quote_unavailable_title)
        statusMessage.setText(R.string.quote_unavailable_message)
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnAccept.isEnabled = false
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
        // Rating, jobs completed and distance; each part is left out when the API has nothing for it
        // (a new provider has no rating yet, and the distance can be unknown).
        val hasRating = quote.rating > 0f
        val jobs = quote.completedJobCount.takeIf { it > 0 }
            ?.let { resources.getQuantityString(R.plurals.quote_jobs_completed, it, it) }
        val distance = quote.distanceKm?.let { getString(R.string.quote_distance, it) }
        val shown = listOfNotNull(if (hasRating) getString(R.string.rating_value, quote.rating) else null, jobs, distance)
        val spoken = listOfNotNull(if (hasRating) getString(R.string.rating_description, quote.rating) else null, jobs, distance)
        // The star icon sits beside this text in the layout.
        findViewById<View>(R.id.ivDetailStar).visibility = if (hasRating) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.tvDetailSummary).apply {
            visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
            text = shown.joinToString(" · ")
            contentDescription = spoken.joinToString(", ")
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
        private const val SLOW_HINT_DELAY_MS = 6_000L

        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, QuoteDetailActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
            }
    }
}
