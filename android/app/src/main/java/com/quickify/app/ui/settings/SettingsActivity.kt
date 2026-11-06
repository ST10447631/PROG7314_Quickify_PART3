package com.quickify.app.ui.settings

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
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import androidx.biometric.BiometricPrompt
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.auth.BiometricHelper
import com.quickify.app.auth.BiometricPrefs
import javax.inject.Inject
import com.quickify.app.network.dto.UserProfileResponse
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import android.widget.RadioGroup
import com.quickify.app.ui.common.AppLocale
import com.quickify.app.ui.common.setupBackButton

/**
 * Settings: profile (name, phone), language, notification preferences and the default address.
 * Loads from GET /api/v1/users/me; saves via PUT /users/me and PUT /users/me/address.
 * The address is geocoded server-side, so only the suburb is shown back to the user.
 */
@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    private val tag = "SettingsActivity"
    private val viewModel: SettingsViewModel by viewModels()

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var biometricPrefs: BiometricPrefs

    private lateinit var etDisplayName: TextInputEditText
    private lateinit var etPhone: TextInputEditText
    private lateinit var etAddress: TextInputEditText
    private lateinit var tvEmail: TextView
    private lateinit var tvSuburb: TextView
    private lateinit var rgLanguage: RadioGroup
    private lateinit var swJobAlerts: SwitchMaterial
    private lateinit var swMarketing: SwitchMaterial
    private lateinit var swBiometric: SwitchMaterial
    private lateinit var cgAddressLabel: ChipGroup
    private lateinit var loadingOverlay: View

    /** True while the screen is being populated, so programmatic changes don't fire save calls. */
    private var binding = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_settings)
        setupBackButton()
        Log.d(tag, "onCreate")

        bindViews()
        applyWindowInsets()
        setupListeners()
        observeViewModel()
    }

    private fun bindViews() {
        etDisplayName = findViewById(R.id.etDisplayName)
        etPhone = findViewById(R.id.etPhone)
        etAddress = findViewById(R.id.etAddress)
        tvEmail = findViewById(R.id.tvEmail)
        tvSuburb = findViewById(R.id.tvSuburb)
        rgLanguage = findViewById(R.id.rgLanguage)
        swJobAlerts = findViewById(R.id.swJobAlerts)
        swMarketing = findViewById(R.id.swMarketing)
        swBiometric = findViewById(R.id.swBiometric)
        cgAddressLabel = findViewById(R.id.cgAddressLabel)
        loadingOverlay = findViewById(R.id.loadingOverlay)
    }

    /** Keeps the form clear of the status and navigation bars. */
    private fun applyWindowInsets() {
        val scroll = findViewById<View>(R.id.settingsScroll)
        val top = scroll.paddingTop
        val bottom = scroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.settingsRoot)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = top + bars.top, bottom = bottom + bars.bottom)
            insets
        }
    }

    private fun setupListeners() {
        findViewById<MaterialButton>(R.id.btnSaveProfile).setOnClickListener { saveProfile() }
        findViewById<MaterialButton>(R.id.btnSaveAddress).setOnClickListener { saveAddress() }

        // Toggles save immediately so they feel instant
        swJobAlerts.setOnCheckedChangeListener { _, checked ->
            if (!binding) viewModel.saveToggle(jobAlerts = checked)
        }
        swMarketing.setOnCheckedChangeListener { _, checked ->
            if (!binding) viewModel.saveToggle(marketing = checked)
        }
        swBiometric.setOnCheckedChangeListener { _, checked ->
            if (!binding) onBiometricToggled(checked)
        }
    }

    /**
     * Turning ON needs a successful prompt first, so the user proves it works before the app
     * starts asking for it at launch. Turning OFF applies straight away.
     * The local flag drives the launch gate; the server copy is saved too.
     */
    private fun onBiometricToggled(enable: Boolean) {
        val uid = authRepository.currentUser?.uid ?: return

        if (!enable) {
            biometricPrefs.setEnabled(uid, false)
            viewModel.saveToggle(biometric = false)
            return
        }

        if (!BiometricHelper.isAvailable(this)) {
            Toast.makeText(this, R.string.biometric_unavailable, Toast.LENGTH_LONG).show()
            setBiometricSwitch(false)
            return
        }

        BiometricHelper.authenticate(
            activity = this,
            title = getString(R.string.biometric_enable_title),
            subtitle = getString(R.string.biometric_enable_subtitle),
            onSuccess = {
                biometricPrefs.setEnabled(uid, true)
                viewModel.saveToggle(biometric = true)
            },
            onFailure = { code, message ->
                setBiometricSwitch(false)
                if (!BiometricHelper.isUserCancel(code)) {
                    Toast.makeText(this, getString(R.string.biometric_failed, message), Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    /** Moves the switch without triggering its listener. */
    private fun setBiometricSwitch(checked: Boolean) {
        binding = true
        swBiometric.isChecked = checked
        binding = false
    }

    private fun saveProfile() {
        val name = etDisplayName.text?.toString()?.trim().orEmpty()
        if (name.length < 2) {
            etDisplayName.error = getString(R.string.settings_error_name)
            return
        }

        val phone = etPhone.text?.toString()?.trim()
        if (!phone.isNullOrBlank() && !phone.matches(Regex("^(\\+27|0)[6-8]\\d{8}$"))) {
            etPhone.error = getString(R.string.settings_error_phone)
            return
        }

        Log.d(tag, "Saving profile")
        viewModel.saveProfile(name, phone, selectedLanguage())
    }

    private fun saveAddress() {
        val address = etAddress.text?.toString()?.trim().orEmpty()
        if (address.length < 5) {
            etAddress.error = getString(R.string.settings_error_address)
            return
        }

        Log.d(tag, "Saving address")
        viewModel.saveAddress(address, selectedLabel())
    }

    private fun selectedLanguage(): String = when (rgLanguage.checkedRadioButtonId) {
        R.id.rbZulu -> "zu"
        R.id.rbAfrikaans -> "af"
        else -> "en"
    }

    private fun selectedLabel(): String = when (cgAddressLabel.checkedChipId) {
        R.id.chipWork -> "Work"
        R.id.chipOther -> "Other"
        else -> "Home"
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.state.collect { state ->
                        when (state) {
                            is SettingsUiState.Loading -> loadingOverlay.visibility = View.VISIBLE
                            is SettingsUiState.Ready -> {
                                loadingOverlay.visibility = View.GONE
                                showProfile(state.profile)
                            }
                            is SettingsUiState.Error -> {
                                loadingOverlay.visibility = View.GONE
                                Toast.makeText(this@SettingsActivity, state.messageRes, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }

                launch {
                    viewModel.saving.collect { saving ->
                        loadingOverlay.visibility = if (saving) View.VISIBLE else View.GONE
                    }
                }

                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is SettingsEvent.ProfileSaved -> {
                                Toast.makeText(this@SettingsActivity, R.string.settings_saved, Toast.LENGTH_SHORT).show()
                                AppLocale.apply(event.language)
                            }
                            is SettingsEvent.AddressSaved ->
                                Toast.makeText(this@SettingsActivity, addressSavedMessage(event.suburb), Toast.LENGTH_SHORT).show()
                            is SettingsEvent.SaveFailed ->
                                Toast.makeText(this@SettingsActivity, event.messageRes, Toast.LENGTH_LONG).show()
                            null -> return@collect
                        }
                        viewModel.consumeEvent()
                    }
                }
            }
        }
    }

    private fun addressSavedMessage(suburb: String?): String =
        if (suburb.isNullOrBlank()) getString(R.string.settings_address_saved)
        else getString(R.string.settings_address_saved_suburb, suburb)

    /** Fills the form from the API response without triggering the save listeners. */
    private fun showProfile(profile: UserProfileResponse) {
        binding = true

        etDisplayName.setText(profile.displayName.orEmpty())
        etPhone.setText(profile.phone.orEmpty())
        tvEmail.text = profile.email?.let { getString(R.string.settings_signed_in_as, it) }.orEmpty()

        when (profile.language) {
            "zu" -> rgLanguage.check(R.id.rbZulu)
            "af" -> rgLanguage.check(R.id.rbAfrikaans)
            else -> rgLanguage.check(R.id.rbEnglish)
        }

        swJobAlerts.isChecked = profile.jobAlertsEnabled
        swMarketing.isChecked = profile.marketingNotificationsEnabled
        // Shows this device's setting; the gate reads the local flag, the server copy is just saved alongside.
        swBiometric.isChecked = authRepository.currentUser?.uid?.let { biometricPrefs.isEnabled(it) } ?: false

        val address = profile.defaultAddress
        etAddress.setText(address?.address.orEmpty())

        when (address?.label) {
            "Work" -> cgAddressLabel.check(R.id.chipWork)
            "Other" -> cgAddressLabel.check(R.id.chipOther)
            else -> cgAddressLabel.check(R.id.chipHome)
        }

        // Reassures the user that only the suburb is shared before a job is confirmed
        val suburb = address?.suburb
        if (suburb.isNullOrBlank()) {
            tvSuburb.visibility = View.GONE
        } else {
            tvSuburb.text = getString(R.string.settings_providers_will_see, suburb)
            tvSuburb.visibility = View.VISIBLE
        }

        binding = false
    }
}
