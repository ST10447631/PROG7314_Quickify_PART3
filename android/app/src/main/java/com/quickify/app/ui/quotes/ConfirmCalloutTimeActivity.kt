package com.quickify.app.ui.quotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.ui.booking.BookingConfirmedActivity
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.titleRes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Confirm the callout time the provider proposed for an accepted quote.
 * Opened from [QuoteDetailActivity] with the accepted [Quote] passed via an intent extra
 * (see [createIntent]). Confirming calls POST /api/v1/requests/{id}/confirm-time (which discloses the
 * address and the provider's phone) before moving on to [BookingConfirmedActivity], with loading and
 * error states in the footer, the same way Confirm Location does.
 */
@AndroidEntryPoint
class ConfirmCalloutTimeActivity : AppCompatActivity() {

    private val tag = "ConfirmCalloutTimeActivity"

    private val viewModel: ConfirmCalloutTimeViewModel by viewModels()

    private lateinit var btnConfirm: MaterialButton
    private lateinit var btnSuggest: MaterialButton
    private lateinit var progress: View
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView
    private lateinit var proposedTime: String

    // After a few seconds of waiting, explain that the server may be cold-starting.
    private val revealSlowHint = Runnable {
        statusMessage.setText(R.string.load_slow_hint)
        statusMessage.visibility = View.VISIBLE
    }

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
        proposedTime = getString(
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

        btnConfirm = findViewById(R.id.btnConfirmTime)
        btnSuggest = findViewById(R.id.btnSuggestTime)
        progress = findViewById(R.id.progressConfirm)
        statusTitle = findViewById(R.id.tvConfirmStatusTitle)
        statusMessage = findViewById(R.id.tvConfirmStatusMessage)

        btnConfirm.setOnClickListener {
            Log.d(
                tag,
                "Confirm tapped: ${quote.businessName} (${quote.id}), amount=R${quote.amount}, " +
                    "proposedBy=$proposerName, time=$proposedAt"
            )
            viewModel.confirm(quote.requestId, proposedAt)
        }

        btnSuggest.setOnClickListener {
            Log.d(tag, "Suggest another time tapped ($suggestionsRemaining of $maxSuggestions remaining)")
            // TODO: let the customer propose a different time and count it against the cap.
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        ConfirmState.Idle -> renderIdle()
                        ConfirmState.Confirming -> renderConfirming()
                        is ConfirmState.Failed -> renderFailed(state.error)
                        is ConfirmState.Rejected -> renderRejected(state.message)
                        is ConfirmState.Confirmed -> {
                            Log.d(tag, "Time confirmed for request ${quote.requestId}")
                            // Finish so back from the booking never returns to a confirmed time that
                            // could be sent again.
                            startActivity(
                                BookingConfirmedActivity.createIntent(this@ConfirmCalloutTimeActivity, quote, proposedAt, state.details)
                            )
                            finish()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (::btnConfirm.isInitialized) btnConfirm.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private fun renderIdle() {
        btnConfirm.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        btnConfirm.isEnabled = true
        btnConfirm.text = getString(R.string.confirm_time_confirm, proposedTime)
        btnSuggest.isEnabled = suggestionsRemaining > 0
    }

    private fun renderConfirming() {
        renderIdle()
        progress.visibility = View.VISIBLE
        btnConfirm.isEnabled = false
        btnConfirm.setText(R.string.confirm_time_confirming)
        btnSuggest.isEnabled = false
        btnConfirm.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    private fun renderFailed(error: LoadError) {
        renderIdle()
        statusTitle.setText(error.titleRes())
        statusMessage.setText(error.messageRes())
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnConfirm.setText(R.string.load_retry)
    }

    /** The API refused this time: sending it again can't help, so the button stays off. */
    private fun renderRejected(message: String?) {
        renderIdle()
        statusTitle.setText(R.string.lifecycle_rejected_title)
        if (message.isNullOrBlank()) statusMessage.setText(R.string.lifecycle_rejected_message) else statusMessage.text = message
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnConfirm.isEnabled = false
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
        private const val SLOW_HINT_DELAY_MS = 6_000L

        /** [quote] is the quote the customer just accepted. */
        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, ConfirmCalloutTimeActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
            }
    }
}
