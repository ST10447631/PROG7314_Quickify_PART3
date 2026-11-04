package com.quickify.app.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks WorkManager to drain the outbox when there is a network.
 *
 * The work is enqueued as *unique* work with KEEP, so however many times this is
 * called only one drain is ever scheduled or running. That is the client-side half
 * of duplicate protection: two drains running at once could send the same row twice.
 */
@Singleton
class OutboxSync @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun requestDrain() {
        val work = OneTimeWorkRequestBuilder<SyncRequestsWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            // A failed drain waits before trying again instead of hammering an API
            // that may itself be struggling.
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, work)

        Log.d(TAG, "Outbox drain scheduled (runs when a network is available)")
    }

    private companion object {
        const val TAG = "OutboxSync"
        const val WORK_NAME = "quickify-outbox-sync"
    }
}
