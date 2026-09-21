package com.quickify.app.ui.tracking

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.quickify.app.R
import com.quickify.app.data.RequestRepository
import com.quickify.app.ui.booking.BookingDetails
import com.quickify.app.ui.booking.getBookingDetailsExtra
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.common.RequestStatusWatcher
import com.quickify.app.ui.common.StatusTimelineView
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.getQuoteExtra
import com.quickify.app.ui.quotes.showRating
import com.quickify.app.ui.quotes.styleAsTierBadge
import com.quickify.app.ui.rating.RateJobActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject

/**
 * Live tracking: the provider is on the way to a confirmed booking.
 * Opened from [com.quickify.app.ui.booking.BookingConfirmedActivity] with the accepted [Quote], the
 * confirmed callout time and what the API disclosed on confirming ([BookingDetails]) passed via intent
 * extras (see [createIntent]). The provider's phone can be missing (staged disclosure); Call then stays
 * off and a note says why. The status timeline shows the request's real status, and the rating screen
 * opens once the provider marks the job complete (that call is provider-only, so it's seen by polling).
 */
@AndroidEntryPoint
class LiveTrackingActivity : AppCompatActivity() {

    private val tag = "LiveTrackingActivity"

    @Inject
    lateinit var requestRepository: RequestRepository

    // True once the rating screen has been opened for a completed job.
    private var openedRating = false

    // SAMPLE DATA — replace with the provider's live ETA once tracking updates exist
    // (push notification / polling / provider location feed).
    private val etaMinutes = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_live_tracking)
        Log.d(tag, "onCreate")

        val quote = intent.getQuoteExtra(EXTRA_QUOTE)
        val confirmedAt = try {
            intent.getStringExtra(EXTRA_CONFIRMED_AT)?.let { LocalDateTime.parse(it) }
        } catch (e: DateTimeParseException) {
            null
        }
        if (quote == null || confirmedAt == null) {
            Log.e(tag, "Opened without a valid quote or time, finishing")
            finish()
            return
        }

        val details = intent.getBookingDetailsExtra(EXTRA_DETAILS)

        applyWindowInsets()

        openedRating = savedInstanceState?.getBoolean(STATE_OPENED_RATING) ?: false
        // When the provider marks the job complete, move on to rating. Back returns here, so this
        // happens once per visit rather than every time the status is re-read.
        val statusWatcher = RequestStatusWatcher(
            requestRepository, quote.requestId,
            findViewById<StatusTimelineView>(R.id.statusTimeline), findViewById(R.id.tvStatusNotice)
        ) { progress ->
            if (progress == RequestProgress.Step(RequestStatus.COMPLETED) && !openedRating) {
                Log.d(tag, "Request ${quote.requestId} is completed, opening the rating screen")
                openedRating = true
                startActivity(RateJobActivity.createIntent(this, quote))
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { statusWatcher.run() }
        }

        findViewById<TextView>(R.id.badgeEta).text = getString(R.string.track_eta_badge, etaMinutes)
        findViewById<TextView>(R.id.tvTrackProvider).text = quote.businessName
        findViewById<TextView>(R.id.tvTrackRating).showRating(quote.rating)
        findViewById<TextView>(R.id.badgeTrackTier).apply {
            text = getString(R.string.quote_detail_tier_badge, getString(quote.tier.labelRes))
            styleAsTierBadge(quote.tier)
        }
        findViewById<TextView>(R.id.tvTrackPrice).text =
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))

        findViewById<TextView>(R.id.tvStatusConfirmed).text = getString(
            R.string.track_status_confirmed,
            confirmedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        )
        findViewById<TextView>(R.id.tvStatusEnRoute).text = getString(R.string.track_status_en_route, etaMinutes)

        // Staged disclosure: no number until the API releases it, so Call stays off rather than dialling nothing.
        val phone = details.providerPhone
        val btnCall = findViewById<View>(R.id.btnCall)
        btnCall.isEnabled = phone != null
        btnCall.setOnClickListener {
            Log.d(tag, "Call tapped: ${quote.businessName} (${quote.id})")
            if (phone != null) dial(phone)
        }
        findViewById<View>(R.id.tvCallUnavailable).visibility = if (phone == null) View.VISIBLE else View.GONE
        findViewById<View>(R.id.btnMessage).setOnClickListener {
            Log.d(tag, "Message tapped: ${quote.businessName} (${quote.id})")
            // TODO: open a conversation with the provider once messaging exists.
        }

        // TEMP-SIMULATE-JOB-COMPLETE START: debug-only shortcut, delete this block and the button in
        // activity_live_tracking.xml (plus the debug_simulate_job_complete string and the
        // RateJobActivity import) before committing.
        findViewById<View>(R.id.btnDebugSimulateJobComplete).setOnClickListener {
            Log.d(tag, "DEBUG: Simulate job complete tapped")
            startActivity(RateJobActivity.createIntent(this, quote))
        }
        // TEMP-SIMULATE-JOB-COMPLETE END
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPENED_RATING, openedRating)
    }

    /** Opens the dialler with [phone] filled in; the customer still has to press call. */
    private fun dial(phone: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        } catch (e: ActivityNotFoundException) {
            Log.w(tag, "No app can dial a number", e)
        }
    }

    /** Keeps the content clear of the status bar and the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.trackScroll)
        val scrollTop = scroll.paddingTop
        val scrollBottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.trackRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top, bottom = scrollBottom + bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_QUOTE = "extra_quote"
        private const val EXTRA_CONFIRMED_AT = "extra_confirmed_at"
        private const val EXTRA_DETAILS = "extra_details"
        private const val STATE_OPENED_RATING = "state_opened_rating"

        /**
         * [quote] is the accepted quote; [confirmedAt] the agreed callout time; [details] what the API
         * disclosed on confirming (nothing, when it isn't known).
         */
        fun createIntent(
            context: Context,
            quote: Quote,
            confirmedAt: LocalDateTime,
            details: BookingDetails = BookingDetails.UNDISCLOSED
        ): Intent =
            Intent(context, LiveTrackingActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
                putExtra(EXTRA_CONFIRMED_AT, confirmedAt.toString())
                putExtra(EXTRA_DETAILS, details)
            }
    }
}
