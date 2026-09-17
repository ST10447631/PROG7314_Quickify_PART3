package com.quickify.app.auth

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wraps FirebaseAuth so UI code never talks to the SDK directly.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) {
    private val tag = "AuthRepository"

    val currentUser: FirebaseUser?
        get() = firebaseAuth.currentUser

    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            Log.d(tag, "Exchanging Google ID token for Firebase credential")
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(credential).await()
            val user = authResult.user
            if (user != null) {
                Log.d(tag, "Firebase sign-in succeeded, uid=${user.uid}")
                Result.success(user)
            } else {
                Log.e(tag, "Firebase sign-in returned null user")
                Result.failure(IllegalStateException("Sign-in returned no user"))
            }
        } catch (e: Exception) {
            Log.e(tag, "Firebase sign-in failed", e)
            Result.failure(e)
        }
    }

    fun signOut() {
        Log.d(tag, "Signing out current user")
        firebaseAuth.signOut()
    }
}