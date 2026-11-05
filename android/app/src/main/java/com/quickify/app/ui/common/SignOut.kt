package com.quickify.app.ui.common

import android.content.Intent
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.quickify.app.auth.AuthRepository
import com.quickify.app.auth.GoogleSignInHelper
import com.quickify.app.push.PushTokenSync
import com.quickify.app.ui.signin.SignInActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SignOutEntryPoint {
    fun pushTokenSync(): PushTokenSync
}

/**
 * Full sign-out, role-agnostic (customer Account tab and provider nav both use it).
 * Signs out of Firebase AND clears the Credential Manager state: without the second half,
 * the app can keep the last Google account cached and silently re-pick it, which makes
 * switching accounts hard.
 * Only runs on an explicit sign-out tap; returning users stay signed in because
 * SignInActivity.onStart routes on authRepository.currentUser.
 */
fun AppCompatActivity.signOutToSignIn(authRepository: AuthRepository) {
    Log.d("SignOut", "Signing out of Firebase and clearing Google credential state")
    val pushTokens = EntryPointAccessors
        .fromApplication(applicationContext, SignOutEntryPoint::class.java)
        .pushTokenSync()

    lifecycleScope.launch {
        withContext(NonCancellable) {
            pushTokens.clearBeforeSignOut()
            authRepository.signOut()
            // Navigate after the clear finishes (it never throws), so the sign-in screen can't race it.
            GoogleSignInHelper.clear(this@signOutToSignIn)
            startActivity(
                Intent(this@signOutToSignIn, SignInActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }
    }
}
