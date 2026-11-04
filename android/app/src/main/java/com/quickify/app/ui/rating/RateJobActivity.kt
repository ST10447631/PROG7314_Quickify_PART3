package com.quickify.app.ui.rating

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.ui.common.messageRes
import com.quickify.app.ui.common.titleRes
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.quotes.Quote
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Rates the other party on a completed job. Used by both sides: the customer rates
 * the provider after the job, and the provider rates the customer from their jobs
 * list. The API decides who the counterparty is from the caller's token, so the
 * screen only needs the request id and a name for the heading.
 */
@AndroidEntryPoint
class RateJobActivity : AppCompatActivity() {

    private val tag = "RateJobActivity"

    private val viewModel: RateJobViewModel by viewModels()

    private var rating = 0
    private lateinit var requestId: String

    /** True when opened from the provider's jobs list: going "home" there means going back. */
    private var finishOnDone = false

    private val stars = mutableListOf<ImageView>()
    private lateinit var btnSubmit: MaterialButton
    private lateinit var btnSkip: MaterialButton
    private lateinit var etReview: TextInputEditText
    private lateinit var progress: View
    private lateinit var statusTitle: TextView
    private lateinit var statusMessage: TextView

    private val revealSlowHint = Runnable {
        statusMessage.setText(R.string.load_slow_hint)
        statusMessage.visibility = View.VISIBLE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_rate_job)
        Log.d(tag, "onCreate")

        val id = intent.getStringExtra(EXTRA_REQUEST_ID)
        if (id.isNullOrBlank()) {
            Log.e(tag, "Opened without a request id, finishing")
            finish()
            return
        }
        requestId = id
        finishOnDone = intent.getBooleanExtra(EXTRA_FINISH_ON_DONE, false)
        val counterpartyName = intent.getStringExtra(EXTRA_COUNTERPARTY_NAME).orEmpty()

        rating = savedInstanceState?.getInt(STATE_RATING) ?: 0

        applyWindowInsets()
        findViewById<TextView>(R.id.tvRateHeading).text = getString(R.string.rate_heading, counterpartyName)
        findViewById<TextView>(R.id.tvDoubleBlindNote).setText(
            if (finishOnDone) R.string.rate_double_blind_note_provider else R.string.rate_double_blind_note
        )
        populateStars()

        etReview = findViewById(R.id.etReview)
        btnSubmit = findViewById(R.id.btnSubmitRating)
        btnSkip = findViewById(R.id.btnSkipRating)
        progress = findViewById(R.id.progressRate)
        statusTitle = findViewById(R.id.tvRateStatusTitle)
        statusMessage = findViewById(R.id.tvRateStatusMessage)

        btnSubmit.isEnabled = rating > 0
        btnSubmit.setOnClickListener {
            val review = etReview.text?.toString()?.trim().orEmpty()
            Log.d(tag, "Submit rating tapped for request $requestId, stars=$rating")
            viewModel.submit(requestId, rating, review)
        }

        btnSkip.setOnClickListener {
            Log.d(tag, "Skip for now tapped for request $requestId")
            leave()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        RateJobState.Idle -> renderIdle()
                        RateJobState.Submitting -> renderSubmitting()
                        is RateJobState.Failed -> renderFailed(state.error)
                        is RateJobState.Rejected -> renderRejected(state.message)
                        is RateJobState.Submitted -> {
                            Log.d(tag, "Rating stored for request $requestId")
                            leave()
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_RATING, rating)
    }

    override fun onDestroy() {
        if (::btnSubmit.isInitialized) btnSubmit.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    // ---------- Render ----------

    private fun renderIdle() {
        btnSubmit.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        btnSubmit.isEnabled = rating > 0
        btnSubmit.setText(R.string.rate_submit)
        btnSkip.isEnabled = true
        setStarsEnabled(true)
        etReview.isEnabled = true
    }

    private fun renderSubmitting() {
        renderIdle()
        progress.visibility = View.VISIBLE
        btnSubmit.isEnabled = false
        btnSubmit.setText(R.string.rate_submitting)
        btnSkip.isEnabled = false
        setStarsEnabled(false)
        etReview.isEnabled = false
        btnSubmit.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
    }

    private fun renderFailed(error: LoadError) {
        renderIdle()
        statusTitle.setText(error.titleRes())
        statusMessage.setText(error.messageRes())
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        // The rating is still on screen and still editable, so the button retries.
        btnSubmit.setText(R.string.load_retry)
    }

    private fun renderRejected(message: String?) {
        renderIdle()
        statusTitle.setText(R.string.lifecycle_rejected_title)
        if (message.isNullOrBlank()) {
            statusMessage.setText(R.string.lifecycle_rejected_message)
        } else {
            statusMessage.text = message
        }
        statusTitle.visibility = View.VISIBLE
        statusMessage.visibility = View.VISIBLE
        // Retrying cannot help - the job is in the wrong state, or it is already rated.
        btnSubmit.isEnabled = false
    }

    // ---------- Stars ----------

    private fun populateStars() {
        val row = findViewById<LinearLayout>(R.id.starRow)
        repeat(STAR_COUNT) { index ->
            val star = layoutInflater.inflate(R.layout.item_star, row, false) as ImageView
            star.contentDescription = getString(R.string.rate_star_description, index + 1, STAR_COUNT)
            star.setOnClickListener { setRating(index + 1) }
            stars.add(star)
            row.addView(star)
        }
        showRating()
    }

    private fun setRating(value: Int) {
        rating = value
        showRating()
        btnSubmit.isEnabled = true
    }

    private fun showRating() {
        val filled = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_coral))
        val empty = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.ink_faint))
        stars.forEachIndexed { index, star ->
            ImageViewCompat.setImageTintList(star, if (index < rating) filled else empty)
        }
    }

    private fun setStarsEnabled(enabled: Boolean) {
        stars.forEach { it.isEnabled = enabled }
    }

    // ---------- Chrome ----------

    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.rateScroll)
        val footer = findViewById<View>(R.id.rateFooter)
        val scrollTop = scroll.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rateRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            scroll.updatePadding(top = scrollTop + bars.top)
            footer.updatePadding(bottom = footerBottom + maxOf(bars.bottom, ime.bottom))
            insets
        }
    }

    /**
     * The customer reaches this screen at the end of their job, so they go on to home.
     * The provider reaches it from their jobs list, so they go back to it.
     */
    private fun leave() {
        if (finishOnDone) {
            finish()
            return
        }
        startActivity(
            Intent(this, CustomerHomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    companion object {
        private const val EXTRA_REQUEST_ID = "extra_request_id"
        private const val EXTRA_COUNTERPARTY_NAME = "extra_counterparty_name"
        private const val EXTRA_FINISH_ON_DONE = "extra_finish_on_done"
        private const val STATE_RATING = "state_rating"
        private const val STAR_COUNT = 5
        private const val SLOW_HINT_DELAY_MS = 6_000L

        /** Customer rating the provider at the end of a job. */
        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, RateJobActivity::class.java).apply {
                putExtra(EXTRA_REQUEST_ID, quote.requestId)
                putExtra(EXTRA_COUNTERPARTY_NAME, quote.businessName)
                putExtra(EXTRA_FINISH_ON_DONE, false)
            }

        /** Provider rating the customer from their jobs list. */
        fun createIntent(context: Context, requestId: String, counterpartyName: String): Intent =
            Intent(context, RateJobActivity::class.java).apply {
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_COUNTERPARTY_NAME, counterpartyName)
                putExtra(EXTRA_FINISH_ON_DONE, true)
            }
    }
}
