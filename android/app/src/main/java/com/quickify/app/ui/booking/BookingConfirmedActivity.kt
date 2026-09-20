package com.quickify.app.ui.booking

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.quickify.app.R
import com.quickify.app.data.RequestRepository
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.common.RequestStatusWatcher
import com.quickify.app.ui.common.StatusTimelineView
import com.quickify.app.ui.location.ConfirmLocationActivity
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.getQuoteExtra
import com.quickify.app.ui.tracking.LiveTrackingActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject

/**
 * Booking confirmed: the callout time is agreed, so the provider's contact details and the full
 * address are now revealed.
 * Opened from [com.quickify.app.ui.quotes.ConfirmCalloutTimeActivity] with the accepted [Quote]
 * and the confirmed time passed via intent extras (see [createIntent]).
 * The status timeline shows the request's real status; the rest is still UI only.
 */
@AndroidEntryPoint
class BookingConfirmedActivity : AppCompatActivity() {

    private val tag = "BookingConfirmedActivity"

    @Inject
    lateinit var requestRepository: RequestRepository

    // True once live tracking has been opened automatically for an en-route request.
    private var openedTracking = false

    // SAMPLE DATA — replace with the provider's real phone number once the API returns it
    // (it is only released after confirmation).
    private val providerPhone = "+27 82 555 0142"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_booking_confirmed)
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

        applyWindowInsets()

        openedTracking = savedInstanceState?.getBoolean(STATE_OPENED_TRACKING) ?: false
        // When the provider goes en route, move on to live tracking. Back from tracking returns here,
        // so this happens once per visit rather than every time the status is re-read.
        val statusWatcher = RequestStatusWatcher(
            requestRepository, quote.requestId,
            findViewById<StatusTimelineView>(R.id.statusTimeline), findViewById(R.id.tvStatusNotice)
        ) { progress ->
            if (progress == RequestProgress.Step(RequestStatus.EN_ROUTE) && !openedTracking) {
                Log.d(tag, "Request ${quote.requestId} is en route, opening live tracking")
                openedTracking = true
                startActivity(LiveTrackingActivity.createIntent(this, quote, confirmedAt))
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { statusWatcher.run() }
        }

        findViewById<TextView>(R.id.tvBookedHeading).text = getString(
            R.string.booked_heading,
            quote.businessName,
            dayPhrase(confirmedAt),
            confirmedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        )
        findViewById<TextView>(R.id.tvBookedProvider).text = quote.businessName
        findViewById<TextView>(R.id.tvBookedPhone).text = providerPhone
        findViewById<TextView>(R.id.tvBookedPrice).text =
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))

        // TODO: show the address the customer actually chose at "Confirm location"; it doesn't travel
        //  with the request yet, so this reuses that screen's placeholder address.
        findViewById<TextView>(R.id.tvBookedAddress).text = ConfirmLocationActivity.PLACEHOLDER_HOME_ADDRESS

        findViewById<View>(R.id.btnCancelBooking).setOnClickListener {
            Log.d(tag, "Cancel booking tapped: ${quote.businessName} (${quote.id})")
            // TODO: cancellation flow (confirmation, API call) is out of scope for now.
        }

        // TEMP-SIMULATE-EN-ROUTE START: debug-only shortcut, delete this block and the button in
        // activity_booking_confirmed.xml (plus the debug_simulate_en_route string and the
        // LiveTrackingActivity import) before committing.
        findViewById<View>(R.id.btnDebugSimulateEnRoute).setOnClickListener {
            Log.d(tag, "DEBUG: Simulate en route tapped")
            startActivity(LiveTrackingActivity.createIntent(this, quote, confirmedAt))
        }
        // TEMP-SIMULATE-EN-ROUTE END
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPENED_TRACKING, openedTracking)
    }

    /** Keeps the content clear of the status bar and the action clear of the nav bar. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.bookedScroll)
        val footer = findViewById<View>(R.id.bookedFooter)
        val scrollTop = scroll.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bookedRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = scrollTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    /** "today" / "tomorrow" / "on Sat 12 Oct", for use mid-sentence. */
    private fun dayPhrase(time: LocalDateTime): String {
        val today = LocalDateTime.now().toLocalDate()
        return when (time.toLocalDate()) {
            today -> getString(R.string.booked_day_today)
            today.plusDays(1) -> getString(R.string.booked_day_tomorrow)
            else -> getString(R.string.booked_day_on, time.format(DateTimeFormatter.ofPattern("EEE d MMM")))
        }
    }

    companion object {
        private const val EXTRA_QUOTE = "extra_quote"
        private const val EXTRA_CONFIRMED_AT = "extra_confirmed_at"
        private const val STATE_OPENED_TRACKING = "state_opened_tracking"

        /** [quote] is the accepted quote; [confirmedAt] the agreed callout time. */
        fun createIntent(context: Context, quote: Quote, confirmedAt: LocalDateTime): Intent =
            Intent(context, BookingConfirmedActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
                putExtra(EXTRA_CONFIRMED_AT, confirmedAt.toString())
            }
    }
}
