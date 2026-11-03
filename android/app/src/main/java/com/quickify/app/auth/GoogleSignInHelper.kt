package com.quickify.app.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.quickify.app.R

/**
 * Google sign-in through Credential Manager. This replaces the deprecated GoogleSignIn client.
 * It only fetches a Google ID token; AuthRepository still exchanges it for a Firebase user.
 * frof: https://developer.android.com/identity/sign-in/credential-manager-siwg
 */
object GoogleSignInHelper {
    private const val TAG = "GoogleSignInHelper"

    /** Shows the Google account sheet and returns the ID token. Needs an Activity so the sheet can attach to it. */
    suspend fun getIdToken(activity: Activity): Result<String> {
        return try {
            // GetSignInWithGoogleOption = the explicit "Sign in with Google" button flow (user tapped a button).
            val option = GetSignInWithGoogleOption.Builder(
                activity.getString(R.string.default_web_client_id)
            ).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()

            val response = CredentialManager.create(activity).getCredential(activity, request)
            val credential = response.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Log.d(TAG, "Got Google ID token via Credential Manager")
                Result.success(token)
            } else {
                Log.e(TAG, "Unexpected credential type: ${credential.type}")
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: GetCredentialException) {
            // Includes user-cancelled and no-account cases; the caller decides what to show.
            Log.e(TAG, "getCredential failed: ${e.javaClass.simpleName}", e)
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Could not parse Google ID token", e)
            Result.failure(e)
        }
    }

    /** Clears the cached Google credential state, so the next sign-in shows the account picker again. */
    suspend fun clear(context: Context) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            Log.d(TAG, "Credential state cleared")
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "clearCredentialState failed", e)
        }
    }
}