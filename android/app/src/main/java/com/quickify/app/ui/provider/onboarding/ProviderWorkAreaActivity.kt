package com.quickify.app.ui.provider.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.data.ProviderOnboardingRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.toLoadError
import com.quickify.app.ui.onboarding.AddressProblem
import com.quickify.app.ui.onboarding.checkAddress
import com.quickify.app.ui.provider.ProviderFeedActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Provider onboarding step 3 of 3: base address + travel radius, then the single profile save
 * (phone via PUT /users/me, then PUT /provider/profile). Steps 1-2 hand their answers over as Intent extras.
 */
@AndroidEntryPoint
class ProviderWorkAreaActivity : AppCompatActivity() {

    private val tag = "ProviderWorkAreaActivity"

    @Inject
    lateinit var providerOnboardingRepository: ProviderOnboardingRepository

    private lateinit var layoutAddress: TextInputLayout
    private lateinit var etAddress: TextInputEditText
    private lateinit var sliderRadius: Slider
    private lateinit var tvRadius: TextView
    private lateinit var btnFinish: MaterialButton
    private var saving = false   // blocks double taps while the calls are in flight

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provider_work_area)
        Log.d(tag, "onCreate")

        layoutAddress = findViewById(R.id.layoutAddress)
        etAddress = findViewById(R.id.etAddress)
        sliderRadius = findViewById(R.id.sliderRadius)
        tvRadius = findViewById(R.id.tvRadiusValue)
        btnFinish = findViewById(R.id.btnFinish)

        // Read the slider (not the default) so a value restored after rotation shows correctly.
        showRadius(sliderRadius.value.toInt())
        sliderRadius.addOnChangeListener { _, value, _ -> showRadius(value.toInt()) }

        // An error should disappear the moment the user starts fixing the address.
        etAddress.doAfterTextChanged { layoutAddress.error = null }
        etAddress.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        btnFinish.setOnClickListener { submit() }
    }

    private fun showRadius(km: Int) {
        tvRadius.text = getString(R.string.provider_onb_radius_value, km)
    }

    private fun submit() {
        if (saving) return

        // Validate on the device first: no network call for input the API would reject anyway.
        val address = etAddress.text?.toString().orEmpty()
        val problem = checkAddress(address)
        if (problem != null) {
            Log.d(tag, "Address rejected by client-side validation: $problem")
            layoutAddress.error = getString(
                if (problem == AddressProblem.TOO_SHORT) R.string.provider_onb_address_too_short
                else R.string.provider_onb_address_too_long
            )
            return
        }

        // Steps 1-2 always set these. If one is missing something is wrong, so bail rather than send a bad save.
        val name = intent.getStringExtra(ProviderOnboardingExtras.BUSINESS_NAME)
        val email = intent.getStringExtra(ProviderOnboardingExtras.BUSINESS_EMAIL).orEmpty()
        val phone = intent.getStringExtra(ProviderOnboardingExtras.PHONE)
        val categoryIds = intent.getStringArrayListExtra(ProviderOnboardingExtras.CATEGORY_IDS)
        if (name == null || phone == null || categoryIds.isNullOrEmpty()) {
            Log.e(tag, "Details from the earlier onboarding steps are missing")
            Toast.makeText(this, R.string.provider_onb_missing_details, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val radiusKm = sliderRadius.value.toInt()
        setSaving(true)
        lifecycleScope.launch {
            providerOnboardingRepository.submit(phone, name, email, address, radiusKm, categoryIds)
                .onSuccess {
                    Log.d(tag, "Provider profile saved, geocoded suburb=${it.baseSuburb}, opening the job feed")
                    // Clear the task so Back can't return into the onboarding steps.
                    startActivity(
                        Intent(this@ProviderWorkAreaActivity, ProviderFeedActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                    finish()
                }
                .onFailure {
                    layoutAddress.error = errorText(it)
                    setSaving(false)
                }
        }
    }

    private fun errorText(e: Throwable): String = when (e.toLoadError()) {
        LoadError.NO_INTERNET -> getString(R.string.session_error_no_internet)
        LoadError.UNAUTHORIZED -> getString(R.string.session_error_unauthorized)
        // The API's own message (e.g. "couldn't find that address") beats a generic one.
        LoadError.SERVER -> (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
    }

    private fun setSaving(value: Boolean) {
        saving = value
        etAddress.isEnabled = !value
        sliderRadius.isEnabled = !value
        btnFinish.isEnabled = !value
        btnFinish.text = getString(if (value) R.string.onboarding_saving else R.string.provider_onb_finish)
    }
}