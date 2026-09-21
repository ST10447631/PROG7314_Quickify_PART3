package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.ProviderProfileResponse
import com.quickify.app.network.dto.UpdateProfileRequest
import com.quickify.app.network.dto.UpdateProviderProfileRequest
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The calls the provider-onboarding screens make. Separate from OnboardingRepository (customer) so the
 * two flows never edit the same file. Never logs the phone number or address (personal data).
 */
@Singleton
class ProviderOnboardingRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "ProviderOnboardingRepo"

    /** GET /provider/profile. The API returns a stub row (0,0) for new providers, so success != onboarded. */
    suspend fun getProfile(): Result<ProviderProfileResponse> = runCatching { api.getProviderProfile() }

    /**
     * GET /provider/profile. Success(null) means 404 = no profile yet, i.e. the provider still needs
     * The DB can also hold a stub row with no coordinates, so callers must use needsProviderOnboarding(), not just a null check."
     * Any other failure (no network, 403, 5xx) stays a failure so the caller shows an error + retry
     * instead of wrongly re-running onboarding for someone who already has a profile.
     */
    suspend fun fetchProfile(): Result<ProviderProfileResponse?> = try {
        Result.success(api.getProviderProfile())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (e.httpCode() == 404) {
            Log.d(tag, "No provider profile yet (404), needs onboarding")
            Result.success(null)
        } else {
            Log.e(tag, "fetchProfile failed", e)
            Result.failure(e)
        }
    }

    /**
     * Final onboarding submit. Phone goes first: the customer only sees it after the time handshake, and
     * the provider API has no phone field. Phone first means a failed profile save (e.g. an address the
     * geocoder rejects) can simply be retried, and nobody ends up with a profile but no phone, which
     * would make them look "onboarded" on the next launch.
     */
    suspend fun submit(
        phone: String,
        businessName: String,
        businessEmail: String,
        address: String,
        radiusKm: Int,
        categoryIds: List<String>
    ): Result<ProviderProfileResponse> = try {
        api.updateProfile(UpdateProfileRequest(phone = phone))
        Result.success(
            api.saveProviderProfile(
                UpdateProviderProfileRequest(
                    businessName = businessName.trim(),
                    // Optional server-side: send null rather than an empty string that might fail validation.
                    businessEmail = businessEmail.trim().takeIf { it.isNotEmpty() },
                    baseAddress = address.trim(),
                    serviceRadiusKm = radiusKm,
                    categoryIds = categoryIds
                )
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(tag, "submit failed", e)
        Result.failure(e)
    }
}