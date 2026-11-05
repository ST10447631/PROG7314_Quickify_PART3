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
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PushTokenSync @Inject constructor(
    @ApplicationContext private val context: Context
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

    fun logTokenIfDebuggable() {
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { Log.d(TAG, it) }
    }

    private companion object {
        const val TAG = "FcmToken"
        const val WORK_NAME = "quickify-fcm-token"
    }
}
