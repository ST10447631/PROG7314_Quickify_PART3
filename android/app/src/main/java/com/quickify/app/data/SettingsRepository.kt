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
 * Settings data source: reads and writes the signed-in user's profile
 * (GET/PUT /api/v1/users/me and PUT /api/v1/users/me/address).
 *
 * Results are wrapped in Result so the ViewModel can show a message instead of crashing;
 * CancellationException is rethrown so coroutine cancellation still works normally.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "SettingsRepository"

    /** Loads the profile that populates the Settings screen. */
    suspend fun getProfile(): Result<UserProfileResponse> = call("load profile") {
        api.getCurrentUser()
    }

    /** Saves changed fields only - nulls are left untouched by the API. */
    suspend fun updateProfile(
        displayName: String? = null,
        phone: String? = null,
        language: String? = null,
        jobAlertsEnabled: Boolean? = null,
        marketingNotificationsEnabled: Boolean? = null,
        biometricEnabled: Boolean? = null
    ): Result<UserProfileResponse> = call("update profile") {
        api.updateProfile(
            UpdateProfileRequest(
                displayName = displayName,
                phone = phone,
                language = language,
                jobAlertsEnabled = jobAlertsEnabled,
                marketingNotificationsEnabled = marketingNotificationsEnabled,
                biometricEnabled = biometricEnabled
            )
        )
    }

    /** Saves the default address; the API geocodes it (suburb + coordinates). */
    suspend fun setAddress(address: String, label: String): Result<UserProfileResponse> = call("save address") {
        api.setAddress(SetAddressRequest(address = address.trim(), label = label))
    }

    private suspend fun <T> call(action: String, block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed to $action", e)
            Result.failure(e)
        }
}