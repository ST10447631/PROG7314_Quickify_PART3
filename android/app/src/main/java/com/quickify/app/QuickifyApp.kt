package com.quickify.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.quickify.app.data.sync.OutboxSync
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * A Worker is built by the framework, not by Hilt, so Hilt supplies a factory that
 * WorkManager uses instead of its default one. That is what lets SyncRequestsWorker
 * take the API, the DAO and Json as constructor parameters.
 */
@HiltAndroidApp
class QuickifyApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var outboxSync: OutboxSync

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        // Anything left in the outbox from a previous session - the app was closed
        // before the network came back - is picked up here.
        outboxSync.requestDrain()
    }
}
