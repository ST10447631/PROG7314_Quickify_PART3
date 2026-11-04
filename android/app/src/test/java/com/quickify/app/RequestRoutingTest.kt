package com.quickify.app

import com.quickify.app.data.parseServerInstant
import com.quickify.app.data.toDetail
import com.quickify.app.data.toProgress
import com.quickify.app.data.toSummary
import com.quickify.app.network.dto.RequestIntakeAnswerResponse
import com.quickify.app.network.dto.RequestStatusDto
import com.quickify.app.network.dto.ServiceRequestDetailResponse
import com.quickify.app.network.dto.ServiceRequestSummaryResponse
import com.quickify.app.network.dto.UrgencyDto
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.request.Urgency
import com.quickify.app.ui.requests.RequestRoute
import com.quickify.app.ui.requests.isActive
import com.quickify.app.ui.requests.route
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RequestRoutingTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun step(status: RequestStatus) = RequestProgress.Step(status)

    @Test
    fun each_active_status_routes_to_its_own_screen() {
        assertEquals(RequestRoute.CHECK_QUOTES, step(RequestStatus.REQUESTED).route())
        assertEquals(RequestRoute.VIEW_QUOTES, step(RequestStatus.QUOTED).route())
        assertEquals(RequestRoute.CONFIRM_TIME, step(RequestStatus.ACCEPTED).route())
        assertEquals(RequestRoute.BOOKING, step(RequestStatus.CONFIRMED).route())
        assertEquals(RequestRoute.TRACKING, step(RequestStatus.EN_ROUTE).route())
    }

    @Test
    fun completed_requests_route_to_rating() {
        assertEquals(RequestRoute.RATE_JOB, step(RequestStatus.COMPLETED).route())
        assertTrue(RequestRoute.RATE_JOB.needsAcceptedQuote)
    }

    @Test
    fun finished_or_unknown_requests_have_no_route() {
        assertNull(RequestProgress.Cancelled.route())
        assertNull(RequestProgress.Expired.route())
        assertNull((null as RequestProgress?).route())
    }

    @Test
    fun only_the_late_stages_need_the_accepted_quote() {
        assertFalse(RequestRoute.CHECK_QUOTES.needsAcceptedQuote)
        assertFalse(RequestRoute.VIEW_QUOTES.needsAcceptedQuote)
        assertTrue(RequestRoute.CONFIRM_TIME.needsAcceptedQuote)
        assertTrue(RequestRoute.BOOKING.needsAcceptedQuote)
        assertTrue(RequestRoute.TRACKING.needsAcceptedQuote)
    }

    @Test
    fun active_means_not_completed_cancelled_or_expired() {
        assertTrue(step(RequestStatus.REQUESTED).isActive)
        assertTrue(step(RequestStatus.QUOTED).isActive)
        assertTrue(step(RequestStatus.EN_ROUTE).isActive)
        assertFalse(step(RequestStatus.COMPLETED).isActive)
        assertFalse(RequestProgress.Cancelled.isActive)
        assertFalse(RequestProgress.Expired.isActive)
    }

    @Test
    fun every_swagger_status_maps_to_a_progress() {
        assertEquals(step(RequestStatus.REQUESTED), RequestStatusDto.REQUESTED.toProgress())
        assertEquals(step(RequestStatus.EN_ROUTE), RequestStatusDto.EN_ROUTE.toProgress())
        assertEquals(RequestProgress.Cancelled, RequestStatusDto.CANCELLED.toProgress())
        assertEquals(RequestProgress.Expired, RequestStatusDto.EXPIRED.toProgress())
        assertNull((null as RequestStatusDto?).toProgress())
    }

    @Test
    fun summary_list_decodes_the_swagger_shape_and_skips_rows_without_an_id() {
        val body = """
            [
              {"id":"11111111-1111-1111-1111-111111111111","categoryId":"c1","categoryName":"Plumbing",
               "description":"Leaking tap","urgency":"SameDay","status":"Quoted","suburb":"Sandton",
               "quoteCount":3,"createdAt":"2026-09-21T08:30:00Z","expiresAt":"2026-09-22T08:30:00Z"},
              {"categoryName":"No id row","status":"Requested"}
            ]
        """.trimIndent()

        val rows = json.decodeFromString<List<ServiceRequestSummaryResponse>>(body).mapNotNull { it.toSummary() }

        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals("Plumbing", row.categoryName)
        assertEquals(Urgency.SAME_DAY, row.urgency)
        assertEquals(step(RequestStatus.QUOTED), row.progress)
        assertEquals(3, row.quoteCount)
        assertEquals(Instant.parse("2026-09-21T08:30:00Z"), row.createdAt)
    }

    @Test
    fun an_unknown_status_in_the_list_is_kept_but_has_no_progress() {
        val body = """[{"id":"a","categoryName":"Gas","status":"SomethingNew","urgency":"Flexible"}]"""

        val row = json.decodeFromString<List<ServiceRequestSummaryResponse>>(body).mapNotNull { it.toSummary() }.single()

        assertNull(row.progress)
        assertFalse(row.progress.isActive)
    }

    @Test
    fun detail_decodes_the_swagger_shape_including_the_disclosed_fields() {
        val body = """
            {"id":"22222222-2222-2222-2222-222222222222","categoryId":"c2","categoryName":"Electrical",
             "description":"No power in the kitchen","urgency":"Emergency","status":"Confirmed","suburb":"Rosebank",
             "distanceKm":4.2,"quoteCount":2,"createdAt":"2026-09-21T09:00:00+02:00",
             "expiresAt":"2026-09-22T09:00:00+02:00","confirmedCalloutTime":"2026-09-21T15:30:00Z",
             "detailsDisclosed":true,"preciseAddress":"12 Sample Street","customerPhone":"0821234567",
             "intakeAnswers":[{"questionKey":"q1","label":"Any smell?","answerValue":"No"},
                              {"questionKey":null,"label":"x","answerValue":"y"}]}
        """.trimIndent()

        val detail = json.decodeFromString<ServiceRequestDetailResponse>(body).toDetail()

        assertNotNull(detail)
        detail!!
        assertEquals(step(RequestStatus.CONFIRMED), detail.progress)
        assertEquals(RequestRoute.BOOKING, detail.progress.route())
        assertEquals(Urgency.EMERGENCY, detail.urgency)
        assertEquals("Electrical", detail.category.name)
        assertEquals("c2", detail.category.id)
        assertTrue(detail.detailsDisclosed)
        assertEquals("12 Sample Street", detail.preciseAddress)
        assertEquals(Instant.parse("2026-09-21T15:30:00Z"), detail.confirmedCalloutTime)
        assertEquals(Instant.parse("2026-09-21T07:00:00Z"), detail.createdAt)
        assertEquals(1, detail.intakeAnswers.size)
        assertEquals("q1", detail.intakeAnswers.single().questionKey)
    }

    @Test
    fun detail_without_a_known_status_or_id_is_rejected() {
        assertNull(ServiceRequestDetailResponse(id = "x", status = null).toDetail())
        assertNull(ServiceRequestDetailResponse(id = null, status = RequestStatusDto.QUOTED).toDetail())
        assertNull(ServiceRequestDetailResponse(id = " ", status = RequestStatusDto.QUOTED).toDetail())
    }

    @Test
    fun server_times_parse_with_or_without_an_offset_and_bad_values_are_null() {
        assertEquals(Instant.parse("2026-09-21T08:30:00Z"), parseServerInstant("2026-09-21T08:30:00Z"))
        assertEquals(Instant.parse("2026-09-21T06:30:00Z"), parseServerInstant("2026-09-21T08:30:00+02:00"))
        assertEquals(Instant.parse("2026-09-21T08:30:00Z"), parseServerInstant("2026-09-21T08:30:00"))
        assertNull(parseServerInstant("not a date"))
        assertNull(parseServerInstant(""))
        assertNull(parseServerInstant(null))
    }

    @Test
    fun a_disclosed_flag_without_an_address_shows_no_address() {
        val detail = ServiceRequestDetailResponse(
            id = "x", status = RequestStatusDto.CONFIRMED, detailsDisclosed = true,
            intakeAnswers = listOf(RequestIntakeAnswerResponse(questionKey = "k", answerValue = "v"))
        ).toDetail()

        assertNull(detail!!.preciseAddress)
    }
}
