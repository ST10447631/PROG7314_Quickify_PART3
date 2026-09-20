package com.quickify.app.ui.quotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.quickify.app.R
import com.quickify.app.ui.booking.BookingConfirmedActivity
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Confirm the callout time the provider proposed for an accepted quote.
 * Opened from [QuoteDetailActivity] with the accepted [Quote] passed via an intent extra
 * (see [createIntent]).
 * UI only for now: nothing here talks to the backend yet.
 */
class ConfirmCalloutTimeActivity : AppCompatActivity() {

    private val tag = "ConfirmCalloutTimeActivity"

    // SAMPLE DATA — replace with the provider's real time proposal once the API supports it.
    private val proposerName = "Sipho"
    private val proposedAt: LocalDateTime = LocalDateTime.now().plusMinutes(40).let { time ->
        // Round up to the next 5 minutes so it reads like a real proposal.
        time.truncatedTo(ChronoUnit.MINUTES).plusMinutes((5 - time.minute % 5) % 5L)
    }

    // SAMPLE DATA — the cap comes from the Detailed Requirements Specification (max 3 time
    // proposals); the remaining count should come from the request once the API tracks it.
    private val maxSuggestions = 3
    private val suggestionsRemaining = 2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_confirm_callout_time)
        Log.d(tag, "onCreate")

        val quote = intent.getQuoteExtra(EXTRA_QUOTE)
        if (quote == null) {
            Log.e(tag, "Opened without a valid quote, finishing")
            finish()
            return
        }

        applyWindowInsets()

        val price = getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))
        val proposedTime = getString(
            R.string.confirm_time_day_time,
            dayLabel(proposedAt),
            proposedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        )

        findViewById<TextView>(R.id.tvCalloutProvider).text = quote.businessName
        findViewById<TextView>(R.id.tvCalloutPrice).text = price
        findViewById<TextView>(R.id.tvProposedBy).text = getString(R.string.confirm_time_proposed_by, proposerName)
        findViewById<TextView>(R.id.tvProposedTime).text = proposedTime
        findViewById<TextView>(R.id.tvProposedRelative).text = relativeTime(proposedAt)
        findViewById<TextView>(R.id.tvSuggestionsRemaining).text =
            getString(R.string.confirm_time_suggestions_remaining, suggestionsRemaining, maxSuggestions)

        val btnConfirm = findViewById<Button>(R.id.btnConfirmTime)
        btnConfirm.text = getString(R.string.confirm_time_confirm, proposedTime)
        btnConfirm.setOnClickListener {
            Log.d(
                tag,
                "Confirm tapped: ${quote.businessName} (${quote.id}), amount=R${quote.amount}, " +
                    "proposedBy=$proposerName, time=$proposedAt"
            )
            // TODO: confirm the callout time (API call) before moving on, with loading and error states.
            startActivity(BookingConfirmedActivity.createIntent(this, quote, proposedAt))
        }

        val btnSuggest = findViewById<Button>(R.id.btnSuggestTime)
        btnSuggest.isEnabled = suggestionsRemaining > 0
        btnSuggest.setOnClickListener {
            Log.d(tag, "Suggest another time tapped ($suggestionsRemaining of $maxSuggestions remaining)")
            // TODO: let the customer propose a different time and count it against the cap.
        }
    }

    /** Keeps the content clear of the status bar and the actions clear of the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.calloutScroll)
        val footer = findViewById<View>(R.id.calloutFooter)
        val scrollTop = scroll.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.calloutRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    private fun dayLabel(time: LocalDateTime): String {
        val today = LocalDateTime.now().toLocalDate()
        return when (time.toLocalDate()) {
            today -> getString(R.string.confirm_time_today)
            today.plusDays(1) -> getString(R.string.confirm_time_tomorrow)
            else -> time.format(DateTimeFormatter.ofPattern("EEE d MMM"))
        }
    }

    /** "in about 40 minutes" / "in about 2 hours", rounded to 5 minutes / whole hours. */
    private fun relativeTime(time: LocalDateTime): String {
        val minutes = Duration.between(LocalDateTime.now(), time).toMinutes().coerceAtLeast(0).toInt()
        return if (minutes < 60) {
            val rounded = (minutes + 2) / 5 * 5
            resources.getQuantityString(R.plurals.confirm_time_in_minutes, rounded, rounded)
        } else {
            val hours = (minutes + 30) / 60
            resources.getQuantityString(R.plurals.confirm_time_in_hours, hours, hours)
        }
    }

    companion object {
        private const val EXTRA_QUOTE = "extra_quote"

        /** [quote] is the quote the customer just accepted. */
        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, ConfirmCalloutTimeActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
            }
    }
}
