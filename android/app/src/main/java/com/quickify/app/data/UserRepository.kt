package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/** The customer's single default address: a label (Home / Work / Other) and the address itself. */
data class DefaultAddress(val label: String, val address: String)

/** Reads the signed-in customer's profile (GET /api/v1/users/me). */
@Singleton
class UserRepository @Inject constructor(
    private val api: QuickifyApiService
) {
    private val tag = "UserRepository"

    /**
     * The saved default address, or null when it can't be read for any reason (endpoint missing,
     * signed out, no address saved, or a response that doesn't have the expected fields). Callers
     * fall back to their placeholder; nothing is guessed.
     */
    suspend fun getDefaultAddress(): DefaultAddress? {
        return try {
            val me = api.getCurrentUser()
            val label = me.defaultAddress?.label?.trim().orEmpty()
            val address = me.defaultAddress?.address?.trim().orEmpty()
            if (label.isNotEmpty() && address.isNotEmpty()) DefaultAddress(label, address) else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Could not read the saved address, using the placeholder", e)
            null
        }
    }
}
