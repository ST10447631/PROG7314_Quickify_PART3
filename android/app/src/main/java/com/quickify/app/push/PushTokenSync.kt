package com.quickify.app.push

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.firebase.messaging.FirebaseMessaging
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.UpdateProfileRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PushTokenSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: QuickifyApiService
) {
    fun upload(token: String) {
        val work = OneTimeWorkRequestBuilder<PushTokenWorker>()
            .setInputData(workDataOf(PushTokenWorker.KEY_TOKEN to token))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, work)
    }

    fun uploadCurrentToken() {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { upload(it) }
            .addOnFailureListener { Log.w(TAG, "Could not read the FCM token", it) }
    }

    suspend fun clearBeforeSignOut() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        attempt("clear the server token") { api.updateProfile(UpdateProfileRequest(fcmToken = "")) }
        attempt("delete the FCM token") { FirebaseMessaging.getInstance().deleteToken().await() }
    }

    fun logTokenIfDebuggable() {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { Log.d(TAG, it) }
    }

    private suspend fun attempt(action: String, block: suspend () -> Unit) {
        try {
            withTimeout(CLEAR_TIMEOUT_MS) { block() }
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Timed out trying to $action")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not $action", e)
        }
    }

    private companion object {
        const val TAG = "FcmToken"
        const val WORK_NAME = "quickify-fcm-token"
        const val CLEAR_TIMEOUT_MS = 5_000L
    }
}
