package com.quickify.app.push

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class PushTokenWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val uploader: PushTokenUploader
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val token = inputData.getString(KEY_TOKEN) ?: return Result.failure()
        return when (uploader.upload(token)) {
            TokenUploadResult.DONE -> Result.success()
            TokenUploadResult.REJECTED -> {
                Log.e(TAG, "The API rejected the FCM token")
                Result.failure()
            }
            TokenUploadResult.RETRY ->
                if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_TOKEN = "fcm_token"
        private const val TAG = "PushTokenWorker"
        private const val MAX_RETRIES = 5
    }
}
