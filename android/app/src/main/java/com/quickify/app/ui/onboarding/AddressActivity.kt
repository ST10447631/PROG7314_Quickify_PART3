package com.quickify.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.toLoadError
import com.quickify.app.ui.customer.CustomerHomeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Onboarding step 3 of 3: saves the default address (PUT /users/me/address). The API geocodes the
 * text server-side, so there is no map pin here; the app never sends coordinates.
 */
@AndroidEntryPoint
class AddressActivity : AppCompatActivity() {

    private val tag = "AddressActivity"

    @Inject
    lateinit var onboardingRepository: OnboardingRepository

    private lateinit var layoutAddress: TextInputLayout
    private lateinit var etAddress: TextInputEditText
    private lateinit var labelGroup: MaterialButtonToggleGroup
    private lateinit var btnSave: MaterialButton
    private var saving = false   // blocks double taps; geocoding can take a few seconds

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_onboarding_address)
        Log.d(tag, "onCreate")

        layoutAddress = findViewById(R.id.layoutAddress)
        etAddress = findViewById(R.id.etAddress)
        labelGroup = findViewById(R.id.labelGroup)
        btnSave = findViewById(R.id.btnAddressSave)

        etAddress.doAfterTextChanged { layoutAddress.error = null }
        etAddress.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        btnSave.setOnClickListener { submit() }
    }

    /** The toggle group's selected button -> the label the API accepts (Home / Work / Other). */
    private fun selectedLabel(): AddressLabel = when (labelGroup.checkedButtonId) {
        R.id.btnLabelWork -> AddressLabel.WORK
        R.id.btnLabelOther -> AddressLabel.OTHER
        else -> AddressLabel.HOME
    }

    private fun submit() {
        if (saving) return

        val address = etAddress.text?.toString().orEmpty().trim()
        val problem = checkAddress(address)
        if (problem != null) {
            Log.d(tag, "Address rejected by client-side validation: $problem")
            layoutAddress.error = getString(
                if (problem == AddressProblem.TOO_SHORT) R.string.onboarding_address_too_short
                else R.string.onboarding_address_too_long
            )
            return
        }

        setSaving(true)
        lifecycleScope.launch {
            onboardingRepository.saveAddress(address, selectedLabel().apiValue)
                .onSuccess { profile ->
                    Log.d(tag, "Address saved, geocoded suburb=${profile.defaultAddress?.suburb}")
                    // TODO: go to the "You're all set" confirmation screen once it exists.
                    startActivity(Intent(this@AddressActivity, CustomerHomeActivity::class.java))
                    finish()
                }
                .onFailure {
                    // A 400 here usually means the API couldn't geocode the text; show its message.
                    layoutAddress.error = errorText(it)
                    setSaving(false)
                }
        }
    }

    private fun errorText(e: Throwable): String = when (e.toLoadError()) {
        LoadError.NO_INTERNET -> getString(R.string.session_error_no_internet)
        LoadError.UNAUTHORIZED -> getString(R.string.session_error_unauthorized)
        LoadError.SERVER -> (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
    }

    private fun setSaving(value: Boolean) {
        saving = value
        etAddress.isEnabled = !value
        btnSave.isEnabled = !value
        btnSave.text = getString(if (value) R.string.onboarding_saving else R.string.onboarding_save_finish)
    }
}