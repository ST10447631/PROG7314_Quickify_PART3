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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.ImageViewCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.quickify.app.R
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.quotes.getQuoteExtra

/**
 * Rate the job: a 1 to 5 star rating and an optional review of the provider.
 * Opened from [com.quickify.app.ui.tracking.LiveTrackingActivity] with the completed job's [Quote]
 * passed via an intent extra (see [createIntent]).
 * UI only for now: nothing here talks to the backend yet.
 */
class RateJobActivity : AppCompatActivity() {

    private val tag = "RateJobActivity"

    private var rating = 0

    private val stars = mutableListOf<ImageView>()
    private lateinit var btnSubmit: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_rate_job)
        Log.d(tag, "onCreate")

        val quote = intent.getQuoteExtra(EXTRA_QUOTE)
        if (quote == null) {
            Log.e(tag, "Opened without a valid quote, finishing")
            finish()
            return
        }

        rating = savedInstanceState?.getInt(STATE_RATING) ?: 0

        applyWindowInsets()
        findViewById<TextView>(R.id.tvRateHeading).text = getString(R.string.rate_heading, quote.businessName)
        populateStars()

        btnSubmit = findViewById(R.id.btnSubmitRating)
        btnSubmit.isEnabled = rating > 0
        btnSubmit.setOnClickListener {
            val review = findViewById<TextInputEditText>(R.id.etReview).text?.toString()?.trim().orEmpty()
            Log.d(tag, "Submit rating tapped: ${quote.businessName} (${quote.id}), stars=$rating, review=\"$review\"")
            // TODO: persist the rating and review (API call) once it exists; it stays hidden from the
            //  provider until both parties have rated (double-blind).
            goToHome()
        }
        findViewById<View>(R.id.btnSkipRating).setOnClickListener {
            Log.d(tag, "Skip for now tapped: ${quote.businessName} (${quote.id})")
            // TODO: record that the customer skipped rating, if the API needs it.
            goToHome()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_RATING, rating)
    }

    /** Keeps the content clear of the status bar and the actions clear of the nav bar / keyboard. */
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

    /** Fills the first [rating] stars in coral and leaves the rest muted. */
    private fun showRating() {
        val filled = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.brand_coral))
        val empty = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.ink_faint))
        stars.forEachIndexed { index, star ->
            ImageViewCompat.setImageTintList(star, if (index < rating) filled else empty)
        }
    }

    /** Back to customer home, dropping the whole request flow from the back stack. */
    private fun goToHome() {
        startActivity(
            Intent(this, CustomerHomeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    companion object {
        private const val EXTRA_QUOTE = "extra_quote"
        private const val STATE_RATING = "state_rating"
        private const val STAR_COUNT = 5

        /** [quote] is the quote of the job being rated. */
        fun createIntent(context: Context, quote: Quote): Intent =
            Intent(context, RateJobActivity::class.java).apply {
                putExtra(EXTRA_QUOTE, quote)
            }
    }
}
