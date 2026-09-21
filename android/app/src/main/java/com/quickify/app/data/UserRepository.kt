package com.quickify.app.data

import android.util.Log
import com.quickify.app.network.QuickifyApiService
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

data class DefaultAddress(val label: String, val address: String)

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
            if (label.isNotEmpty() && address.isNotEmpty()) DefaultAddress(label, address) else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(tag, "Could not read the saved address, using the placeholder", e)
            null
        }
    }
}
