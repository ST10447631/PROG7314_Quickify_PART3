package com.quickify.app.ui.provider.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.ui.onboarding.normalizeSaMobile
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Provider onboarding step 1 of 3: business name, optional email, phone. Nothing is saved here:
 * the answers travel forward as Intent extras and the single save happens in ProviderWorkAreaActivity.
 * That keeps an abandoned onboarding resuming at step 1 (the stub row is still 0,0).
 */
@AndroidEntryPoint
class ProviderBusinessActivity : AppCompatActivity() {

    private val tag = "ProviderBusinessActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    private lateinit var layoutName: TextInputLayout
    private lateinit var layoutEmail: TextInputLayout
    private lateinit var layoutPhone: TextInputLayout
    private lateinit var etName: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPhone: TextInputEditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_provider_business)
        Log.d(tag, "onCreate")

        layoutName = findViewById(R.id.layoutBusinessName)
        layoutEmail = findViewById(R.id.layoutBusinessEmail)
        layoutPhone = findViewById(R.id.layoutPhone)
        etName = findViewById(R.id.etBusinessName)
        etEmail = findViewById(R.id.etBusinessEmail)
        etPhone = findViewById(R.id.etPhone)

        // Prefill only on a fresh launch; after rotation the views restore what the user typed.
        if (savedInstanceState == null) {
            etEmail.setText(authRepository.currentUser?.email.orEmpty())
        }

        etName.doAfterTextChanged { layoutName.error = null }
        etEmail.doAfterTextChanged { layoutEmail.error = null }
        etPhone.doAfterTextChanged { layoutPhone.error = null }
        etPhone.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        findViewById<MaterialButton>(R.id.btnBusinessContinue).setOnClickListener { submit() }
    }

    private fun submit() {
        val name = etName.text?.toString().orEmpty().trim()
        val email = etEmail.text?.toString().orEmpty().trim()
        val phone = normalizeSaMobile(etPhone.text?.toString().orEmpty())

        // Validate everything, show every error at once, then bail if any failed.
        val nameProblem = checkBusinessName(name)
        val emailProblem = checkBusinessEmail(email)
        layoutName.error = nameProblem?.let {
            getString(
                if (it == FieldProblem.TOO_LONG) R.string.provider_onb_name_too_long
                else R.string.provider_onb_name_too_short
            )
        }
        layoutEmail.error = emailProblem?.let { getString(R.string.provider_onb_email_invalid) }
        layoutPhone.error = if (phone == null) getString(R.string.provider_onb_phone_invalid) else null

        if (nameProblem != null || emailProblem != null || phone == null) {
            Log.d(tag, "Rejected by client-side validation")
            return
        }

        Log.d(tag, "Business details valid, moving to categories")
        startActivity(
            Intent(this, ProviderCategoriesActivity::class.java)
                .putExtra(ProviderOnboardingExtras.BUSINESS_NAME, name)
                .putExtra(ProviderOnboardingExtras.BUSINESS_EMAIL, email)
                .putExtra(ProviderOnboardingExtras.PHONE, phone)
        )
    }
}