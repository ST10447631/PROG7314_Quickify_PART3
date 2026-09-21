package com.quickify.app

import com.quickify.app.network.dto.AcceptQuoteResponse
import com.quickify.app.network.dto.ArrivalWindowDto
import com.quickify.app.network.dto.CancelRequestBody
import com.quickify.app.network.dto.ConfirmTimeBody
import com.quickify.app.network.dto.LifecycleResponse
import com.quickify.app.network.dto.QuoteDto
import com.quickify.app.network.dto.QuoteStatusDto
import com.quickify.app.network.dto.ReliabilityTierDto
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.network.dto.ServiceRequestDetailResponse
import com.quickify.app.ui.booking.BookingDetails
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Decodes payloads shaped exactly like the live swagger.json schemas (LifecycleResponse, QuoteDto,
 * AcceptQuoteResponse, ServiceRequestDetailDto) with the same Json settings the app uses, and checks the
 * request bodies serialize to the field names the API expects.
 */
class LifecycleDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun lifecycleResponse_beforeConfirmTime_hasNullAddressAndPhone() {
        // What a customer sees while the request is still Accepted: nothing disclosed yet.
        val response = json.decodeFromString<LifecycleResponse>(
            """
            {"requestId":"3f2b1c9e-0000-4000-8000-000000000001","status":"Accepted","confirmedCalloutTime":null,
             "completedAt":null,"detailsDisclosed":false,"preciseAddress":null,"accessNotes":null,
             "customerPhone":null,"providerPhone":null,"providerBusinessName":"Swift Callout Co","agreedAmount":850.0}
            """
        )
        assertEquals(RequestStatusDto.ACCEPTED, response.status)
        assertFalse(response.detailsDisclosed)
        assertNull(response.preciseAddress)
        assertNull(response.providerPhone)
    }

    @Test
    fun lifecycleResponse_afterConfirmTime_carriesAddressAndProviderPhone() {
        val response = json.decodeFromString<LifecycleResponse>(
            """
            {"requestId":"3f2b1c9e-0000-4000-8000-000000000001","status":"Confirmed",
             "confirmedCalloutTime":"2026-09-21T13:30:00Z","completedAt":null,"detailsDisclosed":true,
             "preciseAddress":"12 Sample Street, Sandton","accessNotes":"Gate code 1234","customerPhone":null,
             "providerPhone":"+27825550142","providerBusinessName":"Swift Callout Co","agreedAmount":850.0}
            """
        )
        assertEquals(RequestStatusDto.CONFIRMED, response.status)
        val details = BookingDetails.of(response.preciseAddress, response.providerPhone)
        assertEquals("12 Sample Street, Sandton", details.address)
        assertEquals("+27825550142", details.providerPhone)
    }

    @Test
    fun lifecycleResponse_enRouteStatusUsesTheWireName() {
        val response = json.decodeFromString<LifecycleResponse>("""{"status":"EnRoute"}""")
        assertEquals(RequestStatusDto.EN_ROUTE, response.status)
    }

    @Test
    fun bookingDetails_blankValuesBecomeNull() {
        val details = BookingDetails.of("   ", "")
        assertNull(details.address)
        assertNull(details.providerPhone)
        assertEquals(BookingDetails.UNDISCLOSED, details)
    }

    @Test
    fun requestDetail_readsPreciseAddressWhenPresentAndToleratesItsAbsence() {
        val disclosed = json.decodeFromString<ServiceRequestDetailResponse>(
            """{"id":"3f2b1c9e-0000-4000-8000-000000000001","status":"Confirmed","preciseAddress":"1 Long St","quoteCount":3}"""
        )
        assertEquals("1 Long St", disclosed.preciseAddress)
        val undisclosed = json.decodeFromString<ServiceRequestDetailResponse>(
            """{"id":"3f2b1c9e-0000-4000-8000-000000000001","status":"Accepted","preciseAddress":null}"""
        )
        assertNull(undisclosed.preciseAddress)
    }

    @Test
    fun confirmTimeBody_serializesAsCalloutTime() {
        assertEquals(
            """{"calloutTime":"2026-09-21T13:30:00Z"}""",
            json.encodeToString(ConfirmTimeBody.serializer(), ConfirmTimeBody("2026-09-21T13:30:00Z"))
        )
    }

    @Test
    fun cancelBody_serializesReasonAndOmitsAnAbsentNote() {
        assertEquals(
            """{"reason":"No longer required"}""",
            json.encodeToString(CancelRequestBody.serializer(), CancelRequestBody("No longer required"))
        )
    }

    @Test
    fun quoteList_decodesTheSwaggerQuoteShape() {
        val quotes = json.decodeFromString(
            ListSerializer(QuoteDto.serializer()),
            """
            [{"id":"a1","requestId":"r1","providerId":"p1","businessName":"Swift Callout Co","tier":"Gold",
              "ratingMean":4.8,"completedJobCount":127,"distanceKm":2.3,"badges":["Verified","IOPSA"],
              "amount":850.0,"arrivalWindow":"Within1Hour","note":"On my way","status":"Pending",
              "submittedAt":"2026-09-20T18:00:00Z"},
             {"id":"a2","requestId":"r1","providerId":"p2","businessName":null,"tier":"Bronze",
              "ratingMean":0.0,"completedJobCount":0,"distanceKm":null,"badges":null,
              "amount":590.0,"arrivalWindow":"Tomorrow","note":null,"status":"Accepted",
              "submittedAt":"2026-09-20T18:05:00Z"}]
            """
        )
        assertEquals(2, quotes.size)
        assertEquals(ReliabilityTierDto.GOLD, quotes[0].tier)
        assertEquals(ArrivalWindowDto.WITHIN_1_HOUR, quotes[0].arrivalWindow)
        assertEquals(QuoteStatusDto.PENDING, quotes[0].status)
        assertNull(quotes[1].distanceKm)
        assertNull(quotes[1].badges)
        assertEquals(QuoteStatusDto.ACCEPTED, quotes[1].status)
    }

    @Test
    fun acceptResponse_decodesWithItsStatusAndAcceptedQuote() {
        val response = json.decodeFromString<AcceptQuoteResponse>(
            """
            {"requestId":"r1","status":"Accepted","acceptedQuote":{"id":"a1","requestId":"r1","tier":"Silver",
             "ratingMean":4.0,"completedJobCount":3,"amount":720.0,"arrivalWindow":"Today","status":"Accepted"}}
            """
        )
        assertEquals("r1", response.requestId)
        assertEquals("a1", response.acceptedQuote?.id)
    }
}
