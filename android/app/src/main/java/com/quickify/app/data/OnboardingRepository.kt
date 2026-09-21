package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.SetAddressRequest
import com.quickify.app.network.dto.UpdateProfileRequest
import com.quickify.app.network.dto.UserProfileResponse
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The calls the customer-onboarding screens make. Kept apart from SettingsRepository so the two
 * features never edit the same file (merge safety). Deliberately never logs the phone number or
 * address: that is personal data and logcat is not a safe place for it.
 */
@Singleton
class OnboardingRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "OnboardingRepository"

    /** GET /users/me: used to decide which onboarding step (if any) the customer still needs. */
    suspend fun fetchProfile(): Result<UserProfileResponse> = call("fetchProfile") { api.getCurrentUser() }

    /** PUT /users/me with only the phone (the API applies non-null fields). Expects "+27..." from normalizeSaMobile. */
    suspend fun savePhone(phone: String): Result<UserProfileResponse> =
        call("savePhone") { api.updateProfile(UpdateProfileRequest(phone = phone)) }

    /** PUT /users/me/address. The API geocodes the text; a 400 means it couldn't (see apiMessage()). */
    suspend fun saveAddress(address: String, label: String): Result<UserProfileResponse> =
        call("saveAddress") { api.setAddress(SetAddressRequest(address = address.trim(), label = label)) }

    // Result wrapper so screens use onSuccess/onFailure; CancellationException must still propagate.
    private suspend fun <T> call(name: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "$name failed", e)
        Result.failure(e)
    }
}