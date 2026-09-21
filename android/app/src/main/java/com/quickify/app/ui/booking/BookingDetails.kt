package com.quickify.app.ui.booking

import android.content.Intent
import com.quickify.app.ui.common.getSerializableCompat
import java.io.Serializable

data class BookingDetails(
    val address: String? = null,
    val providerPhone: String? = null
) : Serializable {

    companion object {
        val UNDISCLOSED = BookingDetails()

        fun of(address: String?, providerPhone: String?) = BookingDetails(
            address = address?.trim()?.takeIf { it.isNotEmpty() },
            providerPhone = providerPhone?.trim()?.takeIf { it.isNotEmpty() }
        )
    }
}

fun Intent.getBookingDetailsExtra(name: String): BookingDetails =
    getSerializableCompat<BookingDetails>(name) ?: BookingDetails.UNDISCLOSED
