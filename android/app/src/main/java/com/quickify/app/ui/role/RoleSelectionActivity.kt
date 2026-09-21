package com.quickify.app.ui.role

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.quickify.app.R
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.data.SessionRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.httpCode
import com.quickify.app.network.dto.UserRole
import com.quickify.app.ui.onboarding.customerEntryTarget

import com.quickify.app.ui.signin.PostLoginDestination
import com.quickify.app.data.ProviderOnboardingRepository
import com.quickify.app.ui.provider.onboarding.providerEntryTarget
import com.quickify.app.ui.signin.destinationFor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * One-time role choice (Customer or Provider), saved via PUT /api/v1/users/me/role.
 * Customers continue to onboarding; providers go to their job feed.
 */
@AndroidEntryPoint
class RoleSelectionActivity : AppCompatActivity() {

    private val tag = "RoleSelectionActivity"

    @Inject
    lateinit var sessionRepository: SessionRepository

    @Inject
    lateinit var onboardingRepository: OnboardingRepository

    @Inject
    lateinit var providerOnboardingRepository: ProviderOnboardingRepository

    private lateinit var needHelpCard: View
    private lateinit var provideServicesCard: View
    private var saving = false   // blocks double taps while the PUT is in flight

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_role_selection)
        Log.d(tag, "onCreate")

        // Bind views directly and register single click listeners (fixes two-tap bug)
        needHelpCard = findViewById(R.id.btnNeedHelp)
        provideServicesCard = findViewById(R.id.btnProvideServices)

        needHelpCard.setOnClickListener { chooseRole(UserRole.CUSTOMER) }
        provideServicesCard.setOnClickListener { chooseRole(UserRole.PROVIDER) }
    }

    private fun chooseRole(role: UserRole) {
        if (saving) return
        Log.d(tag, "Role chosen: $role")
        setSaving(true)

        lifecycleScope.launch {
            sessionRepository.chooseRole(role)
                .onSuccess { openHomeFor(role) }
                .onFailure { e ->
                    if (e.httpCode() == 409) {
                        // Role is write-once server-side: a 409 means one is already saved. Check which.
                        Log.w(tag, "Role already set (409), re-checking the session")
                        resolveExistingRole()
                    } else {
                        showError(e)
                        setSaving(false)
                    }
                }
        }
    }

    /** A role already exists: route to whichever home matches it. */
    private suspend fun resolveExistingRole() {
        sessionRepository.createSession()
            .onSuccess { session ->
                when (destinationFor(session)) {
                    PostLoginDestination.CUSTOMER_HOME -> openHomeFor(UserRole.CUSTOMER)
                    PostLoginDestination.PROVIDER_HOME -> openHomeFor(UserRole.PROVIDER)
                    else -> {
                        Toast.makeText(this, R.string.role_error_already_set, Toast.LENGTH_LONG).show()
                        setSaving(false)
                    }
                }
            }
            .onFailure { showError(it); setSaving(false) }
    }

    private suspend fun openHomeFor(role: UserRole) {
        if (role == UserRole.PROVIDER) {
            openProviderEntry()
        } else {
            openCustomerEntry()
        }
    }

    /** Role is saved: go to the next missing onboarding step (a new user has no phone or address yet). */
    private suspend fun openCustomerEntry() {
        onboardingRepository.customerEntryTarget()
            .onSuccess {
                startActivity(Intent(this, it))
                finish()
            }
            .onFailure { showError(it); setSaving(false) }
    }

    /** Role is saved: a new provider has a stub profile, so this lands on onboarding step 1. */
    private suspend fun openProviderEntry() {
        providerOnboardingRepository.providerEntryTarget()
            .onSuccess {
                Log.d(tag, "Opening ${it.simpleName}")
                startActivity(Intent(this, it))
                finish()
            }
            .onFailure { showError(it); setSaving(false) }
    }

    private fun showError(e: Throwable) {
        Log.e(tag, "Saving the role failed", e)
        val message = (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun setSaving(value: Boolean) {
        saving = value
        needHelpCard.isEnabled = !value
        provideServicesCard.isEnabled = !value
        needHelpCard.alpha = if (value) 0.6f else 1f
        provideServicesCard.alpha = if (value) 0.6f else 1f
    }
}
