package com.quickify.app.ui.signin

import android.content.Intent
import android.content.pm.ApplicationInfo // TEMP-SKIP-SIGN-IN
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.quickify.app.data.LoadError
import com.quickify.app.data.SessionRepository
import com.quickify.app.data.apiMessage
import com.quickify.app.data.toLoadError
import com.quickify.app.network.dto.SessionResponse
import retrofit2.HttpException
import com.quickify.app.data.OnboardingRepository
import com.quickify.app.ui.onboarding.customerEntryTarget

// EXPLICIT PLAY SERVICES IMPORTS
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.quickify.app.ui.customer.CustomerHomeActivity // TEMP-SKIP-SIGN-IN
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

    private lateinit var signInButton: Button
    private var signInLabel: CharSequence = ""   // original button text, restored after the loading state

    // Progress bar + status line shown while a sign-in or session call runs (the API can cold-start for a
    // minute, so the disabled button alone looks frozen), with an explanation added after a few seconds.
    private lateinit var sessionProgress: View
    private lateinit var sessionStatus: TextView
    private val revealSlowHint = Runnable { sessionStatus.setText(R.string.load_slow_hint) }

    /** True while a sign-in or session call runs, so a double tap can't start a second one. */
    private var busy = false

    private lateinit var googleSignInClient: GoogleSignInClient

    private val signInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
            Log.d(tag, "Google account retrieved: ${account.email}")
            val idToken = account.idToken
            if (idToken != null) {
                firebaseAuthWithGoogle(idToken)
            } else {
                Log.e(tag, "Google account returned no ID token")
                Toast.makeText(this, "Sign-in failed: no ID token", Toast.LENGTH_SHORT).show()
            }
        } catch (e: ApiException) {
            Log.e(tag, "Google sign-in failed, status code: ${e.statusCode}", e)
            Toast.makeText(this, "Google sign-in failed", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_sign_in)
        Log.d(tag, "onCreate")

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        signInButton = findViewById(R.id.btnGoogleSignIn)
        signInLabel = signInButton.text
        sessionProgress = findViewById(R.id.progressSession)
        sessionStatus = findViewById(R.id.tvSessionStatus)
        signInButton.setOnClickListener {
            if (busy) return@setOnClickListener
            if (authRepository.currentUser != null) {
                // Firebase user exists but the session call failed earlier: retry that, don't redo Google sign-in.
                startSession()
            } else {
                Log.d(tag, "Google sign-in button clicked")
                signInLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        // TEMP-SKIP-SIGN-IN START: debug-only shortcut, delete this block and the button in
        // activity_sign_in.xml (plus the debug_skip_sign_in string and the ApplicationInfo and
        // CustomerHomeActivity imports) before committing. Navigation only: it signs nobody in and skips the
        // session call and onboarding, going straight to Customer Home. Only shown when the app is debuggable
        // (BuildConfig isn't available). With no Firebase user, API calls carry no token: public ones
        // (categories) work, the rest get 401 (profile / saved address, send request, provider feed).
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            findViewById<View>(R.id.btnDebugSkipSignIn).apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    Log.d(this@SignInActivity.tag, "DEBUG: Skip sign-in tapped")
                    startActivity(Intent(this@SignInActivity, CustomerHomeActivity::class.java))
                    finish()
                }
            }
        }
        // TEMP-SKIP-SIGN-IN END
    }

    override fun onStart() {
        super.onStart()
        val existing = authRepository.currentUser
        if (existing != null) {
            Log.d(tag, "Already signed in as ${existing.uid}, asking the API where to send them")
            startSession()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        if (busy) return
        setBusy(true)
        lifecycleScope.launch {
            authRepository.signInWithGoogle(idToken)
                .onSuccess { user ->
                    Log.d(tag, "Firebase sign-in ok for ${user.email}, loading the API session")
                    loadSession()
                }
                .onFailure {
                    Toast.makeText(this@SignInActivity, "Sign-in failed: ${it.message}", Toast.LENGTH_SHORT).show()
                    setBusy(false)
                }
        }
    }

    private fun startSession() {
        if (busy) return
        setBusy(true)
        lifecycleScope.launch { loadSession() }
    }

    /** POST /auth/session, then route on the result. The API can cold-start (20-30 s), hence the busy state. */
    private suspend fun loadSession() {
        sessionRepository.createSession()
            .onSuccess { route(it) }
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
            PostLoginDestination.PROVIDER_HOME -> goTo(ProviderFeedActivity::class.java)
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

    private fun goTo(target: Class<*>) {
        Log.d(tag, "Navigating to ${target.simpleName}")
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
                googleSignInClient.signOut()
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
