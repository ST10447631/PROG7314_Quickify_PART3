package com.quickify.app.ui.booking

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.data.RequestRepository
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.common.RequestStatusWatcher
import com.quickify.app.ui.common.StatusTimelineView
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.titleRes
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.getQuoteExtra
import com.quickify.app.ui.rating.RateJobActivity
import com.quickify.app.ui.tracking.LiveTrackingActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.inject.Inject

@AndroidEntryPoint
class BookingConfirmedActivity : AppCompatActivity() {

    private val tag = "BookingConfirmedActivity"

    @Inject
    lateinit var requestRepository: RequestRepository

    private val viewModel: BookingViewModel by viewModels()

    private lateinit var btnCancel: MaterialButton
    private lateinit var progress: View
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView

    private var openedTracking = false

    private var openedRating = false

    private val revealSlowHint = Runnable {
        statusMessage.setText(R.string.load_slow_hint)
        statusMessage.visibility = View.VISIBLE
    }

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

        val details = intent.getBookingDetailsExtra(EXTRA_DETAILS)

        applyWindowInsets()

        openedTracking = savedInstanceState?.getBoolean(STATE_OPENED_TRACKING) ?: false
        openedRating = savedInstanceState?.getBoolean(STATE_OPENED_RATING) ?: false
        val statusWatcher = RequestStatusWatcher(
            requestRepository, quote.requestId,
            findViewById<StatusTimelineView>(R.id.statusTimeline), findViewById(R.id.tvStatusNotice)
        ) { progress ->
            if (progress == RequestProgress.Step(RequestStatus.EN_ROUTE) && !openedTracking) {
                Log.d(tag, "Request ${quote.requestId} is en route, opening live tracking")
                openedTracking = true
                startActivity(LiveTrackingActivity.createIntent(this, quote, confirmedAt, details))
            } else if (progress == RequestProgress.Step(RequestStatus.COMPLETED) && !openedRating) {
                Log.d(tag, "Request ${quote.requestId} is completed, opening the rating screen")
                openedRating = true
                startActivity(RateJobActivity.createIntent(this, quote))
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { statusWatcher.run() }
        }

        findViewById<TextView>(R.id.tvBookedSubheading).text = getString(
            R.string.booked_subheading,
            quote.businessName,
            dayPhrase(confirmedAt),
            confirmedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        )
        findViewById<TextView>(R.id.tvBookedProvider).text = quote.businessName

        val phone = details.providerPhone
        findViewById<TextView>(R.id.tvBookedPhone).text =
            phone ?: getString(R.string.booked_phone_unavailable)
        val rowCall = findViewById<View>(R.id.rowBookedCall)
        rowCall.isEnabled = phone != null
        rowCall.setOnClickListener {
            Log.d(tag, "Call provider tapped: ${quote.businessName} (${quote.id})")
            if (phone != null) dial(phone)
        }
        findViewById<TextView>(R.id.tvBookedPrice).text =
            getString(R.string.quote_price, NumberFormat.getIntegerInstance().format(quote.amount))

        findViewById<TextView>(R.id.tvBookedAddress).text =
            details.address ?: getString(R.string.booked_address_unavailable)

        findViewById<MaterialButton>(R.id.btnBookedHome).setOnClickListener {
            Log.d(tag, "Back to home tapped for request ${quote.requestId}")
            startActivity(
                Intent(this, CustomerHomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }

        btnCancel = findViewById(R.id.btnCancelBooking)
        progress = findViewById(R.id.progressCancel)
        statusTitle = findViewById(R.id.tvCancelStatusTitle)
        statusMessage = findViewById(R.id.tvCancelStatusMessage)

        btnCancel.setOnClickListener {
            Log.d(tag, "Cancel booking tapped: ${quote.businessName} (${quote.id})")
            val retryReason = viewModel.lastReason
            if (viewModel.cancelState.value is CancelState.Failed && retryReason != null) {
                viewModel.cancel(quote.requestId, retryReason)
            } else {
                askCancelReason { reason -> viewModel.cancel(quote.requestId, reason) }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.cancelState.collect { state ->
                    when (state) {
                        CancelState.Idle -> renderCancelIdle()
                        CancelState.Cancelling -> renderCancelling()
                        is CancelState.Failed -> renderCancelFailed(state.error)
                        is CancelState.Rejected -> renderCancelRejected(state.message)
                        CancelState.Cancelled -> {
                            Log.d(tag, "Request ${quote.requestId} cancelled")
                            Toast.makeText(this@BookingConfirmedActivity, R.string.booked_cancelled_toast, Toast.LENGTH_LONG).show()
                            startActivity(
                                Intent(this@BookingConfirmedActivity, CustomerHomeActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_OPENED_TRACKING, openedTracking)
        outState.putBoolean(STATE_OPENED_RATING, openedRating)
    }

    override fun onDestroy() {
        if (::btnCancel.isInitialized) btnCancel.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private fun dial(phone: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
        } catch (e: ActivityNotFoundException) {
            Log.w(tag, "No app can dial a number", e)
        }
    }

    private fun askCancelReason(onConfirmed: (String) -> Unit) {
        val reasons = resources.getStringArray(R.array.booked_cancel_reasons)
        val reasonValues = resources.getStringArray(R.array.booked_cancel_reason_values)
        var selected = 0
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.booked_cancel_dialog_title)
            .setSingleChoiceItems(reasons, selected) { _, which -> selected = which }
            .setPositiveButton(R.string.booked_cancel) { _, _ -> onConfirmed(reasonValues[selected]) }
            .setNegativeButton(R.string.booked_cancel_dialog_keep, null)
            .show()
    }

    private fun renderCancelIdle() {
        btnCancel.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        btnCancel.isEnabled = true
        btnCancel.setText(R.string.booked_cancel)
    }

    private fun renderCancelling() {
        renderCancelIdle()
        progress.visibility = View.VISIBLE
        btnCancel.isEnabled = false
        btnCancel.setText(R.string.booked_cancelling)
        btnCancel.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    private fun renderCancelFailed(error: LoadError) {
        renderCancelIdle()
        statusTitle.setText(error.titleRes())
        statusMessage.setText(error.messageRes())
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnCancel.setText(R.string.load_retry)
    }

    private fun renderCancelRejected(message: String?) {
        renderCancelIdle()
        statusTitle.setText(R.string.lifecycle_rejected_title)
        if (message.isNullOrBlank()) statusMessage.setText(R.string.lifecycle_rejected_message) else statusMessage.text = message
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        btnCancel.isEnabled = false
    }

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
        private const val EXTRA_DETAILS = "extra_details"
        private const val STATE_OPENED_TRACKING = "state_opened_tracking"
        private const val STATE_OPENED_RATING = "state_opened_rating"
        private const val SLOW_HINT_DELAY_MS = 6_000L

        fun createIntent(
            context: Context,
            quote: Quote,
            confirmedAt: LocalDateTime,
            details: BookingDetails = BookingDetails.UNDISCLOSED
        ): Intent =
            Intent(context, BookingConfirmedActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
                putExtra(EXTRA_CONFIRMED_AT, confirmedAt.toString())
                putExtra(EXTRA_DETAILS, details)
            }
    }
}

