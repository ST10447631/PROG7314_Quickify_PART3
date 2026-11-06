package com.quickify.app

import androidx.lifecycle.SavedStateHandle
import com.quickify.app.data.QuoteRepository
import com.quickify.app.data.RatingRepository
import com.quickify.app.data.RequestRepository
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.RatingResponse
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.requests.DetailUiState
import com.quickify.app.ui.requests.OpenState
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestDetailActivity
import com.quickify.app.ui.requests.RequestDetailViewModel
import com.quickify.app.ui.requests.RequestRoute
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RequestDetailViewModelTest {

    private val requestId = "request-1"
    private val quote = mockk<Quote>()

    private lateinit var requests: RequestRepository
    private lateinit var quotes: QuoteRepository
    private lateinit var ratings: RatingRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        requests = mockk()
        quotes = mockk()
        ratings = mockk()
        coEvery { requests.getRequestDetail(requestId) } returns Result.success(detail(RequestStatus.COMPLETED))
        coEvery { quotes.getAcceptedQuote(requestId) } returns Result.success(quote)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun detail(status: RequestStatus) = RequestDetail(
        id = requestId,
        category = CategoryDto(id = "plumbing", name = "Plumbing"),
        description = "Dripping tap",
        urgency = null,
        progress = RequestProgress.Step(status),
        suburb = "Sandton",
        quoteCount = 1,
        createdAt = null,
        expiresAt = null,
        confirmedCalloutTime = null,
        intakeAnswers = emptyList(),
        preciseAddress = null,
        detailsDisclosed = false
    )

    private fun viewModel() = RequestDetailViewModel(
        requests,
        quotes,
        ratings,
        SavedStateHandle(mapOf(RequestDetailActivity.EXTRA_REQUEST_ID to requestId))
    )

    private fun loaded(viewModel: RequestDetailViewModel) = viewModel.state.value as DetailUiState.Loaded

    private fun rated(hasRated: Boolean) = Result.success(RatingResponse(requestId = requestId, hasRated = hasRated))

    @Test
    fun aCompletedJobAlreadyRatedIsMarkedAndCannotBeOpened() {
        coEvery { ratings.getRating(requestId) } returns rated(true)
        val viewModel = viewModel()

        assertTrue(loaded(viewModel).alreadyRated)

        viewModel.open()

        assertEquals(OpenState.Idle, viewModel.openState.value)
        coVerify(exactly = 1) { quotes.getAcceptedQuote(any()) }
    }

    @Test
    fun theAcceptedQuoteLoadsWithTheRequestAndIsReusedWhenOpening() {
        coEvery { requests.getRequestDetail(requestId) } returns Result.success(detail(RequestStatus.EN_ROUTE))
        val viewModel = viewModel()

        assertEquals(quote, loaded(viewModel).quote)

        viewModel.open()

        assertEquals(OpenState.Ready(RequestRoute.TRACKING, quote), viewModel.openState.value)
        coVerify(exactly = 1) { quotes.getAcceptedQuote(requestId) }
    }

    @Test
    fun aCompletedJobNotYetRatedOpensTheRatingScreen() {
        coEvery { ratings.getRating(requestId) } returns rated(false)
        val viewModel = viewModel()

        assertFalse(loaded(viewModel).alreadyRated)

        viewModel.open()

        assertEquals(OpenState.Ready(RequestRoute.RATE_JOB, quote), viewModel.openState.value)
    }

    @Test
    fun aFailedRatingCheckLeavesTheActionAvailable() {
        coEvery { ratings.getRating(requestId) } returns Result.failure(java.net.UnknownHostException())
        val viewModel = viewModel()

        assertFalse(loaded(viewModel).alreadyRated)

        viewModel.open()

        assertEquals(OpenState.Ready(RequestRoute.RATE_JOB, quote), viewModel.openState.value)
    }

    @Test
    fun anActiveJobDoesNotCheckForARating() {
        coEvery { requests.getRequestDetail(requestId) } returns Result.success(detail(RequestStatus.EN_ROUTE))
        val viewModel = viewModel()

        assertFalse(loaded(viewModel).alreadyRated)
        coVerify(exactly = 0) { ratings.getRating(any()) }
    }

    @Test
    fun refreshPicksUpARatingMadeWhileAway() {
        coEvery { ratings.getRating(requestId) } returns rated(false)
        val viewModel = viewModel()
        assertFalse(loaded(viewModel).alreadyRated)

        coEvery { ratings.getRating(requestId) } returns rated(true)
        viewModel.refresh()

        assertTrue(loaded(viewModel).alreadyRated)
    }

    @Test
    fun refreshKeepsAKnownRatingWithoutCheckingAgain() {
        coEvery { ratings.getRating(requestId) } returns rated(true)
        val viewModel = viewModel()

        coEvery { ratings.getRating(requestId) } returns Result.failure(java.net.UnknownHostException())
        viewModel.refresh()

        assertTrue(loaded(viewModel).alreadyRated)
        coVerify(exactly = 1) { ratings.getRating(requestId) }
    }
}
