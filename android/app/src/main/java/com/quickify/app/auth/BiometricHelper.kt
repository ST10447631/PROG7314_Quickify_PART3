package com.quickify.app.auth

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

/**
 * Wraps BiometricPrompt. Fingerprint or face first; the device PIN/pattern is the fallback,
 * so phones without a sensor can still use the feature.
 * Pattern from: https://developer.android.com/identity/sign-in/biometric-auth
 */
object BiometricHelper {
    private const val TAG = "BiometricHelper"

    // BIOMETRIC_STRONG | DEVICE_CREDENTIAL is not supported on API 28-29, so we use WEAK.
    private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    /** True when the user (or the system) just closed the prompt, which is not worth an error message. */
    fun isUserCancel(errorCode: Int): Boolean =
        errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED
    /** True if the phone has a biometric or a screen lock enrolled, so the prompt can actually be shown. */
    fun isAvailable(activity: AppCompatActivity): Boolean {
        val result = BiometricManager.from(activity).canAuthenticate(AUTHENTICATORS)
        Log.d(TAG, "canAuthenticate = $result")
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Shows the system prompt. onSuccess runs only if the user passes.
     * onFailure runs if they cancel or the prompt errors out (the caller decides what to show).
     */
    fun authenticate(
        activity: AppCompatActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailure: (errorCode: Int, message: String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                Log.d(TAG, "Authentication succeeded")
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                Log.w(TAG, "Authentication error $errorCode: $errString")
                onFailure(errorCode, errString.toString())
            }
            // onAuthenticationFailed (a wrong finger) is deliberately not handled: the prompt stays open for a retry.
        }

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            // No negative button: it can't be combined with DEVICE_CREDENTIAL.
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(info)
    }
}