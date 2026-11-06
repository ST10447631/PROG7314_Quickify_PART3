package com.quickify.app.ui.quote

import android.content.Context
import android.content.Intent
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
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.quickify.app.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import coil.load

/**
 * Send Quote (UD2 - Structured Quoting): the provider prices a job in-app.
 * The typed amount is the authoritative price the customer compares and accepts;
 * the API caps each request at five quotes and one quote per provider.
 */
@AndroidEntryPoint
class SendQuoteActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_REQUEST_ID = "requestId"
        private const val EXTRA_CATEGORY = "categoryName"
        private const val EXTRA_SUBURB = "suburb"
        private const val EXTRA_DISTANCE = "distanceKm"
        private const val EXTRA_SLOTS_USED = "slotsUsed"

        /** Opens the screen for a job from the provider feed. */
        fun intent(
            context: Context,
            requestId: String,
            categoryName: String,
            suburb: String,
            distanceKm: Double,
            slotsUsed: Int
        ): Intent = Intent(context, SendQuoteActivity::class.java).apply {
            putExtra(EXTRA_REQUEST_ID, requestId)
            putExtra(EXTRA_CATEGORY, categoryName)
            putExtra(EXTRA_SUBURB, suburb)
            putExtra(EXTRA_DISTANCE, distanceKm)
            putExtra(EXTRA_SLOTS_USED, slotsUsed)
        }
    }

    private val tag = "SendQuoteActivity"
    private val viewModel: SendQuoteViewModel by viewModels()

    private lateinit var requestId: String
    private lateinit var etAmount: TextInputEditText
    private lateinit var etNote: TextInputEditText
    private lateinit var cgArrival: ChipGroup
    private lateinit var btnSend: MaterialButton
    private lateinit var loadingOverlay: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_send_quote)

        requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        if (requestId.isEmpty()) {
            Log.e(tag, "Opened without a request id")
            Toast.makeText(this, R.string.send_quote_job_not_found, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        Log.d(tag, "onCreate for request $requestId")

        bindViews()
        applyWindowInsets()
        showJobSummary()
        setupListeners()
        observeViewModel()
        viewModel.loadPhotos(requestId)
        observePhotos()
    }

    private fun bindViews() {
        etAmount = findViewById(R.id.etAmount)
        etNote = findViewById(R.id.etNote)
        cgArrival = findViewById(R.id.cgArrival)
        btnSend = findViewById(R.id.btnSendQuote)
        loadingOverlay = findViewById(R.id.quoteLoadingOverlay)
    }

    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.quoteScroll)
        val top = scroll.paddingTop
        val bottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.quoteRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = top + bars.top, bottom = bottom + bars.bottom)
            insets
        }
    }

    /** Shows what the provider is quoting on - suburb and distance only, never the exact address. */
    private fun showJobSummary() {
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: getString(R.string.send_quote_job_fallback)
        val suburb = intent.getStringExtra(EXTRA_SUBURB) ?: ""
        val distance = intent.getDoubleExtra(EXTRA_DISTANCE, 0.0)
        val slotsUsed = intent.getIntExtra(EXTRA_SLOTS_USED, 0)

        findViewById<TextView>(R.id.tvJobTitle).text = category
        findViewById<TextView>(R.id.tvJobLocation).text =
            if (suburb.isBlank()) getString(R.string.send_quote_nearby)
            else getString(R.string.send_quote_location, suburb, distance)
        findViewById<TextView>(R.id.tvSlots).text = getString(R.string.send_quote_slots, slotsUsed)
    }

    private fun setupListeners() {
        btnSend.setOnClickListener { sendQuote() }
    }

    private fun sendQuote() {
        val amount = etAmount.text?.toString()?.trim()?.toDoubleOrNull()
        if (amount == null || amount < 50 || amount > 100_000) {
            etAmount.error = getString(R.string.send_quote_amount_error)
            return
        }

        val arrival = selectedArrivalWindow()
        if (arrival == null) {
            Toast.makeText(this, R.string.send_quote_choose_arrival, Toast.LENGTH_SHORT).show()
            return
        }

        Log.d(tag, "Sending quote of R$amount ($arrival) for request $requestId")
        viewModel.submit(requestId, amount, arrival, etNote.text?.toString())
    }

    /** Maps the selected chip to the API's ArrivalWindow value. */
    private fun selectedArrivalWindow(): String? = when (cgArrival.checkedChipId) {
        R.id.chipWithin1Hour -> "Within1Hour"
        R.id.chipWithin3Hours -> "Within3Hours"
        R.id.chipToday -> "Today"
        R.id.chipTomorrow -> "Tomorrow"
        else -> null
    }



    private fun observePhotos() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.photos.collect(::showPhotos)
            }
        }
    }

    /** Thumbnails of what the customer attached. Tap opens the full photo in the browser. */
    private fun showPhotos(urls: List<String>) {
        val section = findViewById<View>(R.id.quotePhotosSection)
        val row = findViewById<LinearLayout>(R.id.quotePhotos)
        row.removeAllViews()
        if (urls.isEmpty()) {
            section.visibility = View.GONE
            return
        }
        val density = resources.displayMetrics.density
        val size = (96 * density).toInt()
        urls.forEach { url ->
            val image = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (8 * density).toInt() }
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = getString(R.string.send_quote_photo_description)
                load(url) { crossfade(true) }
                setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            }
            row.addView(image)
        }
        section.visibility = View.VISIBLE
        Log.d(tag, "Showing ${urls.size} customer photos")
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is SendQuoteUiState.Ready -> {
                            loadingOverlay.visibility = View.GONE
                            btnSend.isEnabled = true
                        }
                        is SendQuoteUiState.Sending -> {
                            loadingOverlay.visibility = View.VISIBLE
                            btnSend.isEnabled = false
                        }
                        is SendQuoteUiState.Sent -> {
                            loadingOverlay.visibility = View.GONE
                            Log.d(tag, "Quote ${state.quote.id} sent for R${state.quote.amount}")
                            Toast.makeText(
                                this@SendQuoteActivity,
                                getString(R.string.send_quote_sent, state.quote.amount.toInt()),
                                Toast.LENGTH_LONG
                            ).show()
                            setResult(RESULT_OK)
                            finish()
                        }
                        is SendQuoteUiState.Failed -> {
                            loadingOverlay.visibility = View.GONE
                            btnSend.isEnabled = true
                            Toast.makeText(this@SendQuoteActivity, state.messageRes, Toast.LENGTH_LONG).show()
                            viewModel.reset()
                        }
                    }
                }
            }
        }
    }
}
