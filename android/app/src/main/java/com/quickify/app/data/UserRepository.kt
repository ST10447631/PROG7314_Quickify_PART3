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

    suspend fun getDefaultAddress(): DefaultAddress? {
        return try {
            val me = api.getCurrentUser()
            val label = me.defaultAddress?.label?.trim().orEmpty()
            val address = me.defaultAddress?.address?.trim().orEmpty()
            if (label.isNotEmpty() && address.isNotEmpty()) {
                DefaultAddress(label, address, me.defaultAddress?.latitude, me.defaultAddress?.longitude)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Could not read the saved address, using the placeholder", e)
            null
        }
    }
}
