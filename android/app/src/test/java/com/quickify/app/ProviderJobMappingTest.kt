package com.quickify.app

import com.quickify.app.data.toProviderJob
import com.quickify.app.network.dto.ProviderJobResponse
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.quotes.ArrivalWindow
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ProviderJobMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val undisclosed = """
        {"requestId":"3fa85f64-5717-4562-b3fc-2c963f66afa6","quoteId":"11111111-1111-1111-1111-111111111111",
         "categoryId":"plumbing","categoryName":"Plumbing","urgency":"SameDay","status":"Accepted",
         "suburb":"Sandton","description":"Leaking tap","amount":850.0,"arrivalWindow":"Within3Hours",
         "confirmedCalloutTime":null,"completedAt":null,"customerFirstName":"Thabo","detailsDisclosed":false,
         "preciseAddress":null,"accessNotes":null,"customerPhone":null}
    """.trimIndent()

    @Test
    fun mapsTheSwaggerShapeAndLeavesUndisclosedDetailsNull() {
        val job = json.decodeFromString<ProviderJobResponse>(undisclosed).toProviderJob()

        assertNotNull(job)
        job!!
        assertEquals("3fa85f64-5717-4562-b3fc-2c963f66afa6", job.id)
        assertEquals("Plumbing", job.categoryName)
        assertEquals("Sandton", job.suburb)
        assertEquals(RequestStatus.ACCEPTED, job.status)
        assertEquals(850.0, job.amount!!, 0.0)
        assertEquals(ArrivalWindow.WITHIN_3_HOURS, job.arrivalWindow)
        assertEquals("Thabo", job.customerFirstName)
        assertFalse(job.detailsDisclosed)
        assertNull(job.confirmedCalloutTime)
        assertNull(job.preciseAddress)
        assertNull(job.accessNotes)
        assertNull(job.customerPhone)
    }

    @Test
    fun disclosedDetailsAndTheCalloutTimeComeThrough() {
        val job = ProviderJobResponse(
            requestId = "job-1",
            status = com.quickify.app.network.dto.RequestStatusDto.CONFIRMED,
            confirmedCalloutTime = "2026-09-21T13:30:00Z",
            detailsDisclosed = true,
            preciseAddress = " 12 Sample Street, Sandton ",
            accessNotes = "Gate code 1234",
            customerPhone = "0821234567"
        ).toProviderJob()!!

        assertEquals(RequestStatus.CONFIRMED, job.status)
        assertEquals(Instant.parse("2026-09-21T13:30:00Z"), job.confirmedCalloutTime)
        assertEquals("12 Sample Street, Sandton", job.preciseAddress)
        assertEquals("Gate code 1234", job.accessNotes)
        assertEquals("0821234567", job.customerPhone)
    }

    @Test
    fun blankDetailsBecomeNullSoTheCardNeverShowsEmptyValues() {
        val job = ProviderJobResponse(
            requestId = "job-1",
            status = com.quickify.app.network.dto.RequestStatusDto.EN_ROUTE,
            detailsDisclosed = true,
            preciseAddress = "  ",
            accessNotes = "",
            customerPhone = null
        ).toProviderJob()!!

        assertNull(job.preciseAddress)
        assertNull(job.accessNotes)
        assertNull(job.customerPhone)
    }

    /**
     * Completed is kept as well as the in-flight statuses: the provider needs it as
     * history, and needs to reach it to rate the customer, which is what releases the
     * other side's rating under the double-blind rule. Cancelled and Expired still
     * drop out - there is nothing for the provider to do with them.
     */
    @Test
    fun jobsTheProviderCanActOnOrRateAreKept() {
        val statuses = com.quickify.app.network.dto.RequestStatusDto.entries
        val kept = statuses.filter { ProviderJobResponse(requestId = "job-1", status = it).toProviderJob() != null }

        assertEquals(
            listOf(
                com.quickify.app.network.dto.RequestStatusDto.ACCEPTED,
                com.quickify.app.network.dto.RequestStatusDto.CONFIRMED,
                com.quickify.app.network.dto.RequestStatusDto.EN_ROUTE,
                com.quickify.app.network.dto.RequestStatusDto.COMPLETED
            ),
            kept
        )
    }

    @Test
    fun aCompletedJobMapsThroughSoItStaysAsHistory() {
        val job = ProviderJobResponse(
            requestId = "job-9",
            status = com.quickify.app.network.dto.RequestStatusDto.COMPLETED,
            categoryName = "Plumbing",
            customerFirstName = "Thabo"
        ).toProviderJob()

        assertNotNull(job)
        assertEquals(RequestStatus.COMPLETED, job!!.status)
        assertEquals("Thabo", job.customerFirstName)
    }

    @Test
    fun aJobWithoutAnIdIsDropped() {
        val response = ProviderJobResponse(status = com.quickify.app.network.dto.RequestStatusDto.CONFIRMED)
        assertNull(response.toProviderJob())
    }
}
