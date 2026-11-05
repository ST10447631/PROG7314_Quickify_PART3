package com.quickify.app.ui.signin

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.quickify.app.auth.GoogleSignInHelper
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.SessionRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.SessionResponse
import com.quickify.app.ui.common.AppLocale
import retrofit2.HttpException
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.ui.onboarding.customerEntryTarget
import com.quickify.app.data.ProviderOnboardingRepository
import com.quickify.app.ui.provider.onboarding.providerEntryTarget


import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.auth.BiometricHelper
import com.quickify.app.auth.BiometricPrefs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.quickify.app.ui.provider.ProviderFeedActivity
import com.quickify.app.ui.role.RoleSelectionActivity

@AndroidEntryPoint
class SignInActivity : AppCompatActivity() {

    private val tag = "SignInActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var sessionRepository: SessionRepository

    @Inject
    lateinit var onboardingRepository: OnboardingRepository

    @Inject
    lateinit var providerOnboardingRepository: ProviderOnboardingRepository

    @Inject
    lateinit var biometricPrefs: BiometricPrefs

    /** True once this launch has passed the biometric prompt (or just signed in with Google), so it isn't asked twice. */
    private var gatePassed = false
    private var promptShowing = false
    private var savedLanguage: String? = null

    private lateinit var signInButton: Button
    private var signInLabel: CharSequence = ""   // original button text, restored after the loading state

    // Progress bar + status line shown while a sign-in or session call runs (the API can cold-start for a
    // minute, so the disabled button alone looks frozen), with an explanation added after a few seconds.
    private lateinit var sessionProgress: View
    private lateinit var sessionStatus: TextView
    private val revealSlowHint = Runnable { sessionStatus.setText(R.string.load_slow_hint) }

    /** True while a sign-in or session call runs, so a double tap can't start a second one. */
    private var busy = false

    /** Opens the Google account sheet (Credential Manager), then hands the ID token to Firebase. */
    private fun startGoogleSignIn() {
        if (busy) return
        setBusy(true) // blocks a second tap while the account sheet is open
        lifecycleScope.launch {
            GoogleSignInHelper.getIdToken(this@SignInActivity)
                .onSuccess { idToken ->
                    setBusy(false) // firebaseAuthWithGoogle sets busy again itself
                    firebaseAuthWithGoogle(idToken)
                }
                .onFailure { e ->
                    setBusy(false)
                    when (e) {
                        // User closed the sheet: not an error, so no toast.
                        is GetCredentialCancellationException -> Log.d(tag, "Google sign-in cancelled by user")
                        is NoCredentialException -> Toast.makeText(
                            this@SignInActivity,
                            "No Google account found on this device. Add one in Settings and try again.",
                            Toast.LENGTH_LONG
                        ).show()
                        else -> Toast.makeText(
                            this@SignInActivity, "Google sign-in failed", Toast.LENGTH_SHORT
                        ).show()
                    }
                }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sign_in)
        Log.d(tag, "onCreate")



        signInButton = findViewById(R.id.btnGoogleSignIn)
        signInLabel = signInButton.text
        sessionProgress = findViewById(R.id.progressSession)
        sessionStatus = findViewById(R.id.tvSessionStatus)
        signInButton.setOnClickListener {
            if (busy) return@setOnClickListener
            if (authRepository.currentUser != null) {
                // Firebase user exists but the session call failed earlier (or biometric was cancelled): retry, don't redo Google sign-in.
                enterApp()
            } else {
                Log.d(tag, "Google sign-in button clicked")
                startGoogleSignIn()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val existing = authRepository.currentUser
        if (existing != null) {
            Log.d(tag, "Already signed in as ${existing.uid}")
            enterApp()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        if (busy) return
        setBusy(true)
        lifecycleScope.launch {
            authRepository.signInWithGoogle(idToken)
                .onSuccess { user ->
                    Log.d(tag, "Firebase sign-in ok for ${user.email}, loading the API session")
                    gatePassed = true // they just proved who they are with Google, no second prompt
                    loadSession()
                }
                .onFailure {
                    Toast.makeText(this@SignInActivity, "Sign-in failed: ${it.message}", Toast.LENGTH_SHORT).show()
                    setBusy(false)
                }
        }
    }

    /**
     * Entry point for an already signed-in user. If they turned biometric unlock on (and the phone can
     * still do it), show the prompt first; only a pass continues to the API session.
     * If the phone no longer has a biometric or screen lock, we let them in rather than lock them out of the app.
     */
    private fun enterApp() {
        if (busy || promptShowing) return
        val uid = authRepository.currentUser?.uid ?: return

        val gateRequired = !gatePassed && biometricPrefs.isEnabled(uid)
        if (!gateRequired) {
            startSession()
            return
        }
        if (!BiometricHelper.isAvailable(this)) {
            Log.w(tag, "Biometric unlock is on but unavailable on this phone, skipping the gate")
            startSession()
            return
        }

        promptShowing = true
        BiometricHelper.authenticate(
            activity = this,
            title = getString(R.string.biometric_prompt_title),
            subtitle = getString(R.string.biometric_prompt_subtitle),
            onSuccess = {
                promptShowing = false
                gatePassed = true
                startSession()
            },
            onFailure = { code, message ->
                promptShowing = false
                // Cancelled: stay on this screen, the button runs the gate again.
                if (!BiometricHelper.isUserCancel(code)) {
                    Toast.makeText(this, getString(R.string.biometric_failed, message), Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun startSession() {
        if (busy) return
        setBusy(true)
        lifecycleScope.launch { loadSession() }
    }

    /** POST /auth/session, then route on the result. The API can cold-start (20-30 s), hence the busy state. */
    private suspend fun loadSession() {
        sessionRepository.createSession()
            .onSuccess {
                savedLanguage = onboardingRepository.fetchProfile().getOrNull()?.language
                route(it)
            }
            .onFailure {
                showSessionError(it)
                setBusy(false)
            }
    }

    /** Sends the user to the right home for their role. Providers land on their job feed (UD2). */
    private fun route(session: SessionResponse) {
        when (destinationFor(session)) {
            PostLoginDestination.ROLE_SELECTION -> goTo(RoleSelectionActivity::class.java)
            PostLoginDestination.CUSTOMER_HOME -> openCustomerEntry()
            PostLoginDestination.PROVIDER_HOME -> openProviderEntry()
        }
    }

    /** Customer with a saved role: resume onboarding at the missing step, or go Home. A failure stays here with a retry. */
    private fun openCustomerEntry() {
        lifecycleScope.launch {
            onboardingRepository.customerEntryTarget()
                .onSuccess { goTo(it) }
                .onFailure {
                    showSessionError(it)
                    setBusy(false)
                }
        }
    }

    /** Provider with a saved role: resume onboarding at step 1 if the profile is still the stub, else the feed. */
    private fun openProviderEntry() {
        lifecycleScope.launch {
            providerOnboardingRepository.providerEntryTarget()
                .onSuccess { goTo(it) }
                .onFailure {
                    showSessionError(it)
                    setBusy(false)
                }
        }
    }

    private fun goTo(target: Class<*>) {
        Log.d(tag, "Navigating to ${target.simpleName}")
        AppLocale.apply(savedLanguage)
        startActivity(Intent(this, target))
        finish()
    }

    private fun showSessionError(e: Throwable) {
        Log.e(tag, "Session call failed", e)
        val message = when (e.toLoadError()) {
            LoadError.NO_INTERNET -> getString(R.string.session_error_no_internet)
            LoadError.UNAUTHORIZED -> {
                // API rejected our token: sign out fully so the next tap starts a fresh Google sign-in.
                authRepository.signOut()
                lifecycleScope.launch { GoogleSignInHelper.clear(this@SignInActivity) }
                getString(R.string.session_error_unauthorized)
            }
            LoadError.SERVER -> (e as? HttpException)?.apiMessage() ?: getString(R.string.session_error_server)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun setBusy(value: Boolean) {
        busy = value
        signInButton.isEnabled = !value
        signInButton.text = if (value) getString(R.string.sign_in_loading) else signInLabel

        sessionStatus.removeCallbacks(revealSlowHint)
        sessionProgress.visibility = if (value) View.VISIBLE else View.GONE
        if (value) {
            sessionStatus.setText(R.string.sign_in_checking_account)
            sessionStatus.visibility = View.VISIBLE
            sessionStatus.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)
        } else {
            sessionStatus.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        if (::sessionStatus.isInitialized) sessionStatus.removeCallbacks(revealSlowHint)
        super.onDestroy()
    }

    private companion object {
        const val SLOW_HINT_DELAY_MS = 6_000L
    }
}
