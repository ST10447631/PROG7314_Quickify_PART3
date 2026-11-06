package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Customer request photos. Photos are uploaded only after the request exists on the server
 * (the endpoint needs the request id), and a photo failing never undoes the request.
 */
@Singleton
class RequestPhotoRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "RequestPhotoRepository"

    /** True when the photo was stored. Never throws: the caller just counts failures. */
    suspend fun upload(requestId: String, path: String): Boolean = try {
        val part = MultipartBody.Part.createFormData(
            "file", "photo.jpg", File(path).asRequestBody("image/jpeg".toMediaType())
        )
        api.uploadRequestPhoto(requestId, part)
        Log.d(tag, "Photo uploaded for request $requestId")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "Photo upload failed for request $requestId", e)
        false
    }

    /** Read links for the photos on a request the caller is allowed to see. Empty on any failure. */
    suspend fun getPhotoUrls(requestId: String): List<String> = try {
        api.getRequest(requestId).photoUrls.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(tag, "Could not load photos for request $requestId", e)
        emptyList()
    }

    /** Deletes the staged copies once they are no longer needed. */
    fun discard(paths: List<String>) {
        paths.forEach { File(it).delete() }
    }
}