package com.quickify.app

import com.google.firebase.auth.FirebaseUser
import com.quickify.app.auth.AuthRepository
import com.quickify.app.auth.BiometricPrefs
import com.quickify.app.data.QuoteRepository
import com.quickify.app.data.RatingRepository
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.SettingsRepository
import com.quickify.app.network.dto.CategoryDto
import com.quickify.app.network.dto.RatingResponse
import com.quickify.app.network.dto.UserProfileResponse
import com.quickify.app.network.dto.UserRole
import com.quickify.app.ui.common.RequestProgress
import com.quickify.app.ui.common.RequestStatus
import com.quickify.app.ui.notifications.NotificationDestination
import com.quickify.app.ui.notifications.NotificationRouter
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestRoute
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class NotificationRouterTest {

    private val requestId = "req-1"
    private val quote = mockk<Quote>()

    private lateinit var biometrics: BiometricPrefs
    private lateinit var settings: SettingsRepository
    private lateinit var requests: RequestRepository
    private lateinit var router: NotificationRouter

    @Before
    fun setUp() {
        val auth = mockk<AuthRepository>()
        val quotes = mockk<QuoteRepository>()
        val ratings = mockk<RatingRepository>()
        biometrics = mockk()
        settings = mockk()
        requests = mockk()
        router = NotificationRouter(auth, biometrics, settings, requests, quotes, ratings)

        val user = mockk<FirebaseUser>()
        every { user.uid } returns "uid-1"
        every { auth.currentUser } returns user
        every { biometrics.isEnabled("uid-1") } returns false
        coEvery { settings.getProfile() } returns Result.success(UserProfileResponse(role = UserRole.CUSTOMER))
        coEvery { quotes.getAcceptedQuote(requestId) } returns Result.success(quote)
        coEvery { ratings.getRating(requestId) } returns Result.success(RatingResponse(requestId = requestId))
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

    @Test
    fun aLockedTapWithBiometricsOnGoesToSignInWithoutTouchingTheApi() = runTest {
        every { biometrics.isEnabled("uid-1") } returns true

        assertEquals(NotificationDestination.SignIn, router.resolve(requestId, unlocked = false).getOrThrow())
        coVerify(exactly = 0) { settings.getProfile() }
    }

    @Test
    fun aProviderGoesToTheirJobsWhateverTheStatus() = runTest {
        coEvery { settings.getProfile() } returns Result.success(UserProfileResponse(role = UserRole.PROVIDER))

        assertEquals(NotificationDestination.ProviderJobs, router.resolve(requestId, unlocked = false).getOrThrow())
        coVerify(exactly = 0) { requests.getRequestDetail(any()) }
    }

    @Test
    fun aProviderPushWithoutARequestOpensVerification() = runTest {
        coEvery { settings.getProfile() } returns Result.success(UserProfileResponse(role = UserRole.PROVIDER))

        assertEquals(NotificationDestination.ProviderVerification, router.resolve(null, unlocked = false).getOrThrow())
    }

    @Test
    fun laterStatusesRouteWithTheAcceptedQuote() = runTest {
        val cases = mapOf(
            RequestStatus.ACCEPTED to RequestRoute.CONFIRM_TIME,
            RequestStatus.CONFIRMED to RequestRoute.BOOKING,
            RequestStatus.EN_ROUTE to RequestRoute.TRACKING,
            RequestStatus.COMPLETED to RequestRoute.RATE_JOB
        )
        cases.forEach { (status, route) ->
            val detail = detail(status)
            coEvery { requests.getRequestDetail(requestId) } returns Result.success(detail)

            assertEquals(
                NotificationDestination.Screen(detail, route, quote),
                router.resolve(requestId, unlocked = false).getOrThrow()
            )
        }
    }
}
