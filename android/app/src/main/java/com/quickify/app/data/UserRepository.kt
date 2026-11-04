package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.ui.map.GeoPoint
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

data class DefaultAddress(
    val label: String,
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    /** Where the API geocoded the address, or null if it hasn't (yet). */
    val location: GeoPoint?
        get() = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else null
}

@Singleton
class UserRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "UserRepository"

    /**
     * Three outcomes, and the caller needs to tell them apart:
     *  - success(address): the user has a saved address
     *  - success(null):    the call worked but they have not saved one yet
     *  - failure(error):   the call itself failed (no network, 500, ...)
     * Before, all three came back as null, so a network error displayed a made-up address.
     */
    suspend fun getDefaultAddress(): Result<DefaultAddress?> {
        return try {
            val saved = api.getCurrentUser().defaultAddress
            val address = saved?.address?.trim().orEmpty()
            if (saved == null || address.isEmpty()) {
                Log.d(tag, "Signed-in user has no saved address")
                Result.success(null)
            } else {
                // The label (Home / Work / Other) is optional here: an address with a blank label
                // is still a real address, so it must not fall back to the placeholder.
                Result.success(
                    DefaultAddress(saved.label?.trim().orEmpty(), address, saved.latitude, saved.longitude)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Could not read the saved address", e)
            Result.failure(e)
        }
    }
}