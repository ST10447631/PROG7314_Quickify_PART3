package com.quickify.app.ui.signin

import android.content.Intent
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

// EXPLICIT PLAY SERVICES IMPORTS
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.UserRole
import com.quickify.app.ui.customer.CustomerHomeActivity
import com.quickify.app.ui.role.RoleSelectionActivity

@AndroidEntryPoint
class SignInActivity : AppCompatActivity() {

    private val tag = "SignInActivity"

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var apiService: QuickifyApiService

    private lateinit var googleSignInClient: GoogleSignInClient

    private var sessionCheckStarted = false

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

        findViewById<Button>(R.id.btnGoogleSignIn).setOnClickListener {
            Log.d(tag, "Google sign-in button clicked")
            signInLauncher.launch(googleSignInClient.signInIntent)
        }
    }

    override fun onStart() {
        super.onStart()
        val existing = authRepository.currentUser
        if (existing != null) {
            Log.d(tag, "Already signed in as ${existing.uid}, checking the session before skipping sign-in")
            lifecycleScope.launch { goToNextScreenAfterSessionCheck() }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        lifecycleScope.launch {
            val result = authRepository.signInWithGoogle(idToken)
            result.onSuccess {
                Toast.makeText(this@SignInActivity, "Signed in as ${it.email}", Toast.LENGTH_SHORT).show()
                goToNextScreenAfterSessionCheck()
            }.onFailure {
                Toast.makeText(this@SignInActivity, "Sign-in failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Calls POST /auth/session and skips Role Selection when the user has already picked a role.
     * Any failure (network error, cold start, non-2xx) falls back to Role Selection so sign-in is
     * never blocked on this check. Used for both a fresh sign-in and an already signed-in relaunch (onStart).
     */
    private suspend fun goToNextScreenAfterSessionCheck() {
        // onStart can run again while a check is still in flight (e.g. the app is backgrounded and
        // reopened during a slow cold start); every path below finishes this screen, so once is enough.
        if (sessionCheckStarted) return
        sessionCheckStarted = true

        val signInButton = findViewById<Button>(R.id.btnGoogleSignIn)
        val progress = findViewById<View>(R.id.progressSession)
        val status = findViewById<TextView>(R.id.tvSessionStatus)
        // The API can take up to a minute to cold-start: show progress, then explain the wait.
        val revealSlowHint = Runnable { status.setText(R.string.load_slow_hint) }

        signInButton.isEnabled = false
        progress.visibility = View.VISIBLE
        status.setText(R.string.sign_in_checking_account)
        status.visibility = View.VISIBLE
        status.postDelayed(revealSlowHint, SLOW_HINT_DELAY_MS)

        val session = try {
            apiService.createSession()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Session check failed, falling back to role selection", e)
            Toast.makeText(this, R.string.sign_in_session_check_failed, Toast.LENGTH_SHORT).show()
            null
        } finally {
            status.removeCallbacks(revealSlowHint)
            progress.visibility = View.GONE
            status.visibility = View.GONE
            signInButton.isEnabled = true
        }

        // Only Customer has a home screen in Part 2; a Provider still goes through Role Selection.
        if (session != null && session.roleSelected && session.role == UserRole.CUSTOMER) {
            Log.d(tag, "Role already selected (Customer), going straight to Customer Home")
            startActivity(Intent(this, CustomerHomeActivity::class.java))
            finish()
        } else {
            goToNextScreen()
        }
    }

    private fun goToNextScreen() {
        Log.d(tag, "Navigating past sign-in to role selection")
        startActivity(Intent(this, RoleSelectionActivity::class.java))
        finish()
    }

    private companion object {
        const val SLOW_HINT_DELAY_MS = 6_000L
    }
}