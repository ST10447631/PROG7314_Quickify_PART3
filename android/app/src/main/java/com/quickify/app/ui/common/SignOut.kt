package com.quickify.app.ui.common

import android.content.Intent
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.quickify.app.R
import com.quickify.app.auth.AuthRepository
import com.quickify.app.ui.signin.SignInActivity

/**
 * Full sign-out, role-agnostic (customer Account tab and provider nav both use it).
 * Signs out of Firebase AND the Google client: without the Google half, the app keeps the
 * last Google account cached and the next "Sign in" tap silently re-picks it, which makes
 * switching accounts impossible without clearing app data.
 * Only runs on an explicit sign-out tap; returning users stay signed in because
 * SignInActivity.onStart routes on authRepository.currentUser.
 */
fun AppCompatActivity.signOutToSignIn(authRepository: AuthRepository) {
    Log.d("SignOut", "Signing out of Firebase and Google")
    authRepository.signOut()

    // Same options SignInActivity builds, so we clear the same client's cached account.
    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(getString(R.string.default_web_client_id))
        .requestEmail()
        .build()

    // Navigate on completion (success or not) so the sign-in screen can't race the Google sign-out.
    GoogleSignIn.getClient(this, gso).signOut().addOnCompleteListener {
        startActivity(
            Intent(this, SignInActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }
}