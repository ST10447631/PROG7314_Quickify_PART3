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
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.quickify.app.R
import com.quickify.app.data.LoadError
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.toLoadError
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** Onboarding step 2 of 3: saves the customer's mobile number (PUT /users/me). */
@AndroidEntryPoint
class PhoneNumberActivity : AppCompatActivity() {

    private val tag = "PhoneNumberActivity"

    @Inject
    lateinit var onboardingRepository: OnboardingRepository

    private lateinit var layoutPhone: TextInputLayout
    private lateinit var etPhone: TextInputEditText
    private lateinit var btnContinue: MaterialButton
    private var saving = false   // blocks double taps while the PUT is in flight

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_onboarding_phone)
        Log.d(tag, "onCreate")

        layoutPhone = findViewById(R.id.layoutPhone)
        etPhone = findViewById(R.id.etPhone)
        btnContinue = findViewById(R.id.btnPhoneContinue)

        // An error should disappear the moment the user starts fixing the number.
        etPhone.doAfterTextChanged { layoutPhone.error = null }
        // Keyboard "Done" behaves like the Continue button.
        etPhone.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        btnContinue.setOnClickListener { submit() }
    }

    private fun submit() {
        if (saving) return

        // Validate on the device first: no network call for input the API would reject anyway.
        val phone = normalizeSaMobile(etPhone.text?.toString().orEmpty())
        if (phone == null) {
            Log.d(tag, "Phone rejected by client-side validation")
            layoutPhone.error = getString(R.string.onboarding_phone_invalid)
            return
        }

        setSaving(true)
        lifecycleScope.launch {
            onboardingRepository.savePhone(phone)
                .onSuccess {
                    Log.d(tag, "Phone saved, moving to the address step")
                    startActivity(Intent(this@PhoneNumberActivity, AddressActivity::class.java))
                    finish()
                }
                .onFailure {
                    layoutPhone.error = errorText(it)
                    setSaving(false)
                }
        }
    }

    private fun errorText(e: Throwable): String = when (e.toLoadError()) {
        LoadError.NO_INTERNET -> getString(R.string.session_error_no_internet)
        LoadError.UNAUTHORIZED -> getString(R.string.session_error_unauthorized)
        // The API's own message (e.g. a validation failure) beats a generic one.
        LoadError.SERVER -> (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
    }

    private fun setSaving(value: Boolean) {
        saving = value
        etPhone.isEnabled = !value
        btnContinue.isEnabled = !value
        btnContinue.text = getString(if (value) R.string.onboarding_saving else R.string.onboarding_continue)
    }
}