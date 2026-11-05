package com.quickify.app.push

import com.quickify.app.auth.AuthRepository
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.UpdateProfileRequest
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import javax.inject.Inject

enum class TokenUploadResult { DONE, RETRY, REJECTED }

class PushTokenUploader @Inject constructor(
    private val api: QuickifyApiService,
    private val authRepository: AuthRepository
) {
    suspend fun upload(token: String): TokenUploadResult {
        if (authRepository.currentUser == null) return TokenUploadResult.DONE
        return try {
            api.updateProfile(UpdateProfileRequest(fcmToken = token))
            TokenUploadResult.DONE
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            if (e.code() in RETRYABLE_CODES || e.code() !in 400..499) TokenUploadResult.RETRY
            else TokenUploadResult.REJECTED
        } catch (e: Exception) {
            TokenUploadResult.RETRY
        }
    }

    private companion object {
        val RETRYABLE_CODES = setOf(401, 408, 429)
    }
}
