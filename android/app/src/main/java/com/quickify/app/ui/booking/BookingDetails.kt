package com.quickify.app.ui.booking

import android.content.Intent
import com.quickify.app.ui.common.getSerializableCompat
import java.io.Serializable

/**
 * What the API discloses about a booking once the customer confirms the callout time (staged
 * disclosure). Both fields are null until then, so the screens must show something sensible without them.
 * Blank values are normalised to null by [of], so a null here is the only "not available" case.
 */
data class BookingDetails(
    /** The exact callout address. */
    val address: String? = null,
    /** The provider's phone number. Only the confirm-time response carries it for a customer. */
    val providerPhone: String? = null
) : Serializable {

    companion object {
        /** Nothing disclosed yet. */
        val UNDISCLOSED = BookingDetails()

        fun of(address: String?, providerPhone: String?) = BookingDetails(
            address = address?.trim()?.takeIf { it.isNotEmpty() },
            providerPhone = providerPhone?.trim()?.takeIf { it.isNotEmpty() }
        )
    }
}

/** Reads a [BookingDetails] passed as an Intent extra; [BookingDetails.UNDISCLOSED] when there is none. */
fun Intent.getBookingDetailsExtra(name: String): BookingDetails =
    getSerializableCompat<BookingDetails>(name) ?: BookingDetails.UNDISCLOSED
