package com.quickify.app

import android.util.Log
import com.quickify.app.data.AcceptOutcome
import com.quickify.app.data.LoadError
import com.quickify.app.data.QuoteRepository
import com.quickify.app.network.QuickifyApiService
import com.quickify.app.network.dto.AcceptQuoteBody
import com.quickify.app.network.dto.AcceptQuoteResponse
import com.quickify.app.network.dto.QuoteDto
import com.quickify.app.network.dto.QuoteStatusDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Accepting a quote: the plain success, the HTTP 409 "already taken" case, and the lost-response check
 * (a 409 can be the answer to a retry after the first attempt actually went through, so
 * [QuoteRepository.acceptQuote] re-reads the quotes to see whether this very quote is the accepted one).
 */
class QuoteRepositoryAcceptTest {

    private val requestId = "req-1"
    private val quoteId = "q-1"
    private val body = AcceptQuoteBody(quoteId)

    private lateinit var api: QuickifyApiService
    private lateinit var repository: QuoteRepository

    @Before
    fun setUp() {
        // The repository logs failures; android.util.Log isn't implemented in plain JVM unit tests.
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0

        api = mockk()
        repository = QuoteRepository(api)
    }

    @After
    fun tearDown() {
        unmockkStatic(Log::class)
    }

    private fun http(code: Int) = HttpException(
        Response.error<Any>(code, "{}".toResponseBody("application/json".toMediaType()))
    )

    private fun quote(id: String, status: QuoteStatusDto) =
        QuoteDto(id = id, requestId = requestId, businessName = "Acme Plumbing", status = status)

    // ---------- success ----------

    @Test
    fun accept_success_returnsAccepted_andSendsTheQuoteId() = runTest {
        coEvery { api.acceptQuote(requestId, body) } returns AcceptQuoteResponse(requestId = requestId)

        assertEquals(AcceptOutcome.Accepted, repository.acceptQuote(requestId, quoteId))

        coVerify(exactly = 1) { api.acceptQuote(requestId, body) }
        // A clean success needs no second look at the quotes.
        coVerify(exactly = 0) { api.getQuotes(any()) }
    }

    // ---------- 409: already taken ----------

    @Test
    fun accept_409_whenAnotherQuoteWasAccepted_returnsNoLongerAvailable() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } returns listOf(
            quote(quoteId, QuoteStatusDto.REJECTED),
            quote("q-2", QuoteStatusDto.ACCEPTED)
        )

        assertEquals(AcceptOutcome.NoLongerAvailable, repository.acceptQuote(requestId, quoteId))

        coVerify(exactly = 1) { api.getQuotes(requestId) }
    }

    @Test
    fun accept_409_whenThisQuoteIsStillPending_returnsNoLongerAvailable() = runTest {
        // Only an ACCEPTED status counts: a pending quote means the accept did not go through.
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } returns listOf(quote(quoteId, QuoteStatusDto.PENDING))

        assertEquals(AcceptOutcome.NoLongerAvailable, repository.acceptQuote(requestId, quoteId))
    }

    @Test
    fun accept_409_whenThisQuoteWasWithdrawn_returnsNoLongerAvailable() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } returns listOf(quote(quoteId, QuoteStatusDto.WITHDRAWN))

        assertEquals(AcceptOutcome.NoLongerAvailable, repository.acceptQuote(requestId, quoteId))
    }

    @Test
    fun accept_409_whenThisQuoteIsNoLongerListed_returnsNoLongerAvailable() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } returns emptyList()

        assertEquals(AcceptOutcome.NoLongerAvailable, repository.acceptQuote(requestId, quoteId))
    }

    // ---------- 409: lost response, the quote actually got accepted ----------

    @Test
    fun accept_409_whenThisQuoteIsTheAcceptedOne_returnsAccepted() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } returns listOf(
            quote("q-2", QuoteStatusDto.REJECTED),
            quote(quoteId, QuoteStatusDto.ACCEPTED)
        )

        assertEquals(AcceptOutcome.Accepted, repository.acceptQuote(requestId, quoteId))

        coVerify(exactly = 1) { api.getQuotes(requestId) }
    }

    @Test
    fun accept_409_whenTheCheckItselfFails_fallsBackToNoLongerAvailable() = runTest {
        // Can't confirm it was accepted, so it must not be reported as accepted.
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } throws UnknownHostException("offline")

        assertEquals(AcceptOutcome.NoLongerAvailable, repository.acceptQuote(requestId, quoteId))
    }

    @Test
    fun accept_lostResponse_timeoutThenRetry_endsAsAccepted() = runTest {
        // First attempt: the server accepted it but the response never arrived, so the app saw a timeout.
        // The user retries: the server now says 409 (already accepted), and the re-check finds this quote.
        coEvery { api.acceptQuote(requestId, body) } throws
            SocketTimeoutException("timeout") andThenThrows http(409)
        coEvery { api.getQuotes(requestId) } returns listOf(quote(quoteId, QuoteStatusDto.ACCEPTED))

        val first = repository.acceptQuote(requestId, quoteId)
        assertTrue("a timeout is a failure the user can retry", first is AcceptOutcome.Failed)
        assertEquals(LoadError.SERVER, (first as AcceptOutcome.Failed).error)
        // The first attempt failed without a 409, so nothing was checked yet.
        coVerify(exactly = 0) { api.getQuotes(any()) }

        assertEquals(AcceptOutcome.Accepted, repository.acceptQuote(requestId, quoteId))
        coVerify(exactly = 1) { api.getQuotes(requestId) }
    }

    // ---------- other failures are not second-guessed ----------

    @Test
    fun accept_serverError_returnsFailedServer_withoutRecheck() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(500)

        val outcome = repository.acceptQuote(requestId, quoteId)

        assertEquals(AcceptOutcome.Failed(LoadError.SERVER), outcome)
        coVerify(exactly = 0) { api.getQuotes(any()) }
    }

    @Test
    fun accept_401_returnsFailedUnauthorized_withoutRecheck() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(401)

        assertEquals(AcceptOutcome.Failed(LoadError.UNAUTHORIZED), repository.acceptQuote(requestId, quoteId))
        coVerify(exactly = 0) { api.getQuotes(any()) }
    }

    @Test
    fun accept_noConnection_returnsFailedNoInternet_withoutRecheck() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws UnknownHostException("no network")

        assertEquals(AcceptOutcome.Failed(LoadError.NO_INTERNET), repository.acceptQuote(requestId, quoteId))
        coVerify(exactly = 0) { api.getQuotes(any()) }
    }

    @Test
    fun accept_otherIoFailure_returnsFailedServer() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws IOException("connection reset")

        assertEquals(AcceptOutcome.Failed(LoadError.SERVER), repository.acceptQuote(requestId, quoteId))
    }

    // ---------- cancellation is never swallowed ----------

    @Test
    fun accept_cancellation_propagates() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws CancellationException("screen closed")

        try {
            repository.acceptQuote(requestId, quoteId)
            fail("CancellationException should propagate, not become an AcceptOutcome")
        } catch (expected: CancellationException) {
            // ok
        }
    }

    @Test
    fun accept_cancellationDuringTheRecheck_propagates() = runTest {
        coEvery { api.acceptQuote(requestId, body) } throws http(409)
        coEvery { api.getQuotes(requestId) } throws CancellationException("screen closed")

        try {
            repository.acceptQuote(requestId, quoteId)
            fail("CancellationException should propagate, not be treated as 'not accepted'")
        } catch (expected: CancellationException) {
            // ok
        }
    }
}
