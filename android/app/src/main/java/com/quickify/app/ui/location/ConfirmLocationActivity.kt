package com.quickify.app.ui.location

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
import android.widget.Toast
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.CreateServiceRequestBody
import com.quickify.app.network.dto.IntakeAnswerDto
import com.quickify.app.ui.category.displayName
import com.quickify.app.ui.category.getCategoryExtra
import com.quickify.app.ui.common.setupBackButton
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.map.LocationMapView
import com.quickify.app.ui.request.Urgency
import com.quickify.app.ui.request.getIntakeAnswersExtra
import com.quickify.app.ui.request.putIntakeAnswersExtra
import com.quickify.app.ui.request.toDto
import com.quickify.app.ui.sent.RequestSentActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.quickify.app.ui.settings.SettingsActivity

@AndroidEntryPoint
class ConfirmLocationActivity : AppCompatActivity() {

    private val tag = "ConfirmLocationActivity"

    private val viewModel: ConfirmLocationViewModel by viewModels()

    private lateinit var btnSend: MaterialButton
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
        setContentView(R.layout.activity_confirm_location)
        Log.d(tag, "onCreate")

        val category = intent.getCategoryExtra(EXTRA_CATEGORY)
        val categoryId = category?.id
        val urgency = intent.getStringExtra(EXTRA_URGENCY)?.let { name ->
            Urgency.entries.firstOrNull { it.name == name }
        }
        if (category == null || categoryId == null || urgency == null) {
            Log.e(tag, "Opened without a valid category or urgency, finishing")
            finish()
            return
        }
        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        val photoPaths = intent.getStringArrayListExtra(EXTRA_PHOTO_PATHS).orEmpty()
        val intakeAnswers = intent.getIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS)

        val requestBody = CreateServiceRequestBody(
            categoryId = categoryId,
            description = description,
            urgency = urgency.toDto(),
            intakeAnswers = intakeAnswers
        )

        setupBackButton()
        applyWindowInsets()

        btnSend = findViewById(R.id.btnSendRequest)
        progress = findViewById(R.id.progressSend)
        statusTitle = findViewById(R.id.tvSendStatusTitle)
        statusMessage = findViewById(R.id.tvSendStatusMessage)

        btnSend.setOnClickListener {
            Log.d(
                tag,
                "Send request tapped: category=${category.displayName}, body=$requestBody, photos=${photoPaths.size}"
            )
            viewModel.submit(requestBody, category.displayName, photoPaths)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.address.collect(::renderAddress)
                }
                launch {
                    viewModel.sendState.collect { state ->
                        when (state) {
                            SendState.Idle -> renderIdle()
                            SendState.Sending -> renderSending()
                            is SendState.Failed -> renderFailed(state.error)
                            is SendState.Sent -> {
                                if (state.photosFailed > 0) {
                                    // applicationContext: the toast must outlive this screen, which is about to close
                                    Toast.makeText(applicationContext, R.string.photos_upload_failed, Toast.LENGTH_LONG).show()
                                }
                                startActivities(
                                    arrayOf(
                                        Intent(this@ConfirmLocationActivity, CustomerHomeActivity::class.java)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                                        RequestSentActivity.createIntent(this@ConfirmLocationActivity, urgency)
                                    )
                                )
                            }
                            SendState.Queued -> {
                                // Saved locally with no network. The "Request sent"
                                // confirmation is skipped on purpose - it hasn't been
                                // sent. Home shows it as waiting until the queue drains.
                                Log.d(tag, "No network - request queued, going home")
                                if (photoPaths.isNotEmpty()) {
                                    Toast.makeText(applicationContext, R.string.photos_queued_without, Toast.LENGTH_LONG).show()
                                }
                                startActivity(
                                    Intent(this@ConfirmLocationActivity, CustomerHomeActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                )
                                finish()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming back from Settings after adding an address (or after a failed load): try again.
        // The ViewModel ignores this while loading or when an address is already showing.
        viewModel.refreshAddress()
    }

    override fun onDestroy() {
        if (::btnSend.isInitialized) btnSend.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private fun renderAddress(state: AddressState) {
        val card = findViewById<View>(R.id.cardHomeAddress)
        val label = findViewById<TextView>(R.id.tvAddressLabel)
        val address = findViewById<TextView>(R.id.tvAddress)
        val map = findViewById<LocationMapView>(R.id.mapLocation)

        // The card is only tappable when there is something to do (open Settings, or retry).
        // setOnClickListener(null) still leaves the view clickable, so switch that off explicitly.
        card.setOnClickListener(null)
        card.isClickable = false

        when (state) {
            AddressState.Loading -> {
                label.visibility = View.INVISIBLE
                address.setText(R.string.location_address_loading)
            }
            is AddressState.Saved -> {
                // The label is optional on the server: hide the line if it is blank rather than inventing one.
                label.text = state.label
                label.visibility = if (state.label.isBlank()) View.GONE else View.VISIBLE
                address.text = state.address
                // Providers only ever see the address rounded to ~1.1 km, so the map shows the same.
                val location = state.location
                if (location != null) map.showLocation(location.approximate(), precisionRing = true) else map.showUnavailable()
            }
            AddressState.NotSet -> {
                label.visibility = View.VISIBLE
                label.setText(R.string.location_address_missing_title)
                address.setText(R.string.location_address_missing_message)
                map.showUnavailable()
                card.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
            }
            AddressState.Failed -> {
                label.visibility = View.VISIBLE
                label.setText(R.string.location_address_failed_title)
                address.setText(R.string.location_address_failed_message)
                map.showUnavailable()
                card.setOnClickListener { viewModel.refreshAddress() }
            }
        }
        updateSendEnabled()
    }

    private fun renderIdle() {
        btnSend.removeCallbacks(revealSlowHint)
        progress.visibility = View.GONE
        statusTitle.visibility = View.GONE
        statusMessage.visibility = View.GONE
        updateSendEnabled()
        btnSend.setText(R.string.location_send_request)
    }

    // Send is blocked only when the server has confirmed there is no saved address, or while a send is
    // already in flight. A failed address load does NOT block it: the request body has no address (the
    // server uses the profile one), and Kaveer's offline queue will need to send from this screen with no network.
    // Both states live in the ViewModel, so read them there instead of keeping copies in the Activity.
    private fun updateSendEnabled() {
        btnSend.isEnabled = viewModel.address.value !is AddressState.NotSet &&
                viewModel.sendState.value !is SendState.Sending
    }

    private fun renderSending() {
        renderIdle()
        progress.visibility = View.VISIBLE
        btnSend.isEnabled = false
        btnSend.setText(R.string.location_sending)
        btnSend.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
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
        btnSend.setText(R.string.load_retry)
    }

    private fun applyWindowInsets() {
        val header = findViewById<View>(R.id.locationHeader)
        val footer = findViewById<View>(R.id.locationFooter)
        val headerTop = header.paddingTop
        val footerBottom = footer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.locationRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.updatePadding(top = headerTop + bars.top)
            footer.updatePadding(bottom = footerBottom + bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_CATEGORY = "extra_category"
        private const val EXTRA_DESCRIPTION = "extra_description"
        private const val EXTRA_PHOTO_PATHS = "extra_photo_paths"
        private const val EXTRA_URGENCY = "extra_urgency"
        private const val EXTRA_INTAKE_ANSWERS = "extra_intake_answers"
        private const val SLOW_HINT_DELAY_MS = 6_000L


        fun createIntent(
            context: Context,
            category: CategoryDto,
            description: String,
            photoPaths: List<String>,
            urgency: Urgency,
            intakeAnswers: List<IntakeAnswerDto>
        ): Intent = Intent(context, ConfirmLocationActivity::class.java).apply {
            putExtra(EXTRA_CATEGORY, category)
            putExtra(EXTRA_DESCRIPTION, description)
            putStringArrayListExtra(EXTRA_PHOTO_PATHS, ArrayList(photoPaths))
            putExtra(EXTRA_URGENCY, urgency.name)
            putIntakeAnswersExtra(EXTRA_INTAKE_ANSWERS, intakeAnswers)
        }
    }
}
