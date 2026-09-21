package com.quickify.app.ui.role

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.quickify.app.R
import dagger.hilt.android.AndroidEntryPoint
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.quickify.app.data.SessionRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.httpCode
import com.quickify.app.network.dto.UserRole
import com.quickify.app.ui.signin.PostLoginDestination
import com.quickify.app.ui.signin.destinationFor
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.ui.onboarding.customerEntryTarget



@AndroidEntryPoint
class RoleSelectionActivity : AppCompatActivity() {

    private val tag = "RoleSelectionActivity"

    @Inject
    lateinit var sessionRepository: SessionRepository

    @Inject lateinit var onboardingRepository: OnboardingRepository

    private lateinit var needHelpCard: View
    private var saving = false   // blocks double taps while the PUT is in flight

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_role_selection)
        Log.d(tag, "onCreate")

        // Bind view directly and register single click listener (fixes two-tap bug)
        needHelpCard = findViewById(R.id.btnNeedHelp)
        needHelpCard.setOnClickListener { chooseCustomer() }

        findViewById<View>(R.id.btnProvideServices).setOnClickListener {
            Log.d(tag, "Role chosen: Provider (not in Part 2 scope)")
            // Provider flow deferred to Final POE — no destination yet.
        }
    }

    private fun chooseCustomer() {
        if (saving) return
        setSaving(true)
        lifecycleScope.launch {
            sessionRepository.chooseRole(UserRole.CUSTOMER)
                .onSuccess { openCustomerEntry() }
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

    private suspend fun resolveExistingRole() {
        sessionRepository.createSession()
            .onSuccess { session ->
                if (destinationFor(session) == PostLoginDestination.CUSTOMER_HOME) {
                    openCustomerEntry()
                } else {
                    Toast.makeText(this, R.string.role_error_already_set, Toast.LENGTH_LONG).show()
                    setSaving(false)
                }
            }
            .onFailure { showError(it); setSaving(false) }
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

    private fun showError(e: Throwable) {
        Log.e(tag, "Saving the role failed", e)
        val message = (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun setSaving(value: Boolean) {
        saving = value
        needHelpCard.isEnabled = !value
        needHelpCard.alpha = if (value) 0.6f else 1f
    }
}