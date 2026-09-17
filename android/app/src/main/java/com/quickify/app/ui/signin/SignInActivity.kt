package com.quickify.app.ui.signin

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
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
import kotlinx.coroutines.launch
import javax.inject.Inject

import com.quickify.app.ui.role.RoleSelectionActivity

@AndroidEntryPoint
class SignInActivity : AppCompatActivity() {

    private val tag = "SignInActivity"

    @Inject
    lateinit var authRepository: AuthRepository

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

        findViewById<Button>(R.id.btnGoogleSignIn).setOnClickListener {
            Log.d(tag, "Google sign-in button clicked")
            signInLauncher.launch(googleSignInClient.signInIntent)
        }
    }

    override fun onStart() {
        super.onStart()
        val existing = authRepository.currentUser
        if (existing != null) {
            Log.d(tag, "Already signed in as ${existing.uid}, skipping sign-in screen")
            goToNextScreen()
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        lifecycleScope.launch {
            val result = authRepository.signInWithGoogle(idToken)
            result.onSuccess {
                Toast.makeText(this@SignInActivity, "Signed in as ${it.email}", Toast.LENGTH_SHORT).show()
                goToNextScreen()
            }.onFailure {
                Toast.makeText(this@SignInActivity, "Sign-in failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun goToNextScreen() {
        Log.d(tag, "Navigating past sign-in to role selection")
        startActivity(Intent(this, RoleSelectionActivity::class.java))
        finish()
    }
}