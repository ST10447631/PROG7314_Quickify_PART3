package com.quickify.app.ui.notifications

import com.quickify.app.auth.AuthRepository
import com.quickify.app.auth.BiometricPrefs
import com.quickify.app.data.QuoteRepository
import com.quickify.app.data.RatingRepository
import com.quickify.app.data.RequestRepository
import com.quickify.app.data.SettingsRepository
import com.quickify.app.network.dto.UserRole
import com.quickify.app.ui.quotes.Quote
import com.quickify.app.ui.requests.RequestDetail
import com.quickify.app.ui.requests.RequestRoute
import com.quickify.app.ui.requests.route
import javax.inject.Inject

sealed interface NotificationDestination {
    data object SignIn : NotificationDestination
    data object ProviderJobs : NotificationDestination
    data object ProviderVerification : NotificationDestination
    data object History : NotificationDestination
    data class Details(val requestId: String) : NotificationDestination
    data class Screen(val detail: RequestDetail, val route: RequestRoute, val quote: Quote?) : NotificationDestination
}

class NotificationRouter @Inject constructor(
    private val authRepository: AuthRepository,
    private val biometricPrefs: BiometricPrefs,
    private val settingsRepository: SettingsRepository,
    private val requestRepository: RequestRepository,
    private val quoteRepository: QuoteRepository,
    private val ratingRepository: RatingRepository
) {
    suspend fun resolve(requestId: String?, unlocked: Boolean): Result<NotificationDestination> {
        val uid = authRepository.currentUser?.uid ?: return Result.success(NotificationDestination.SignIn)
        if (!unlocked && biometricPrefs.isEnabled(uid)) return Result.success(NotificationDestination.SignIn)

        val profile = settingsRepository.getProfile().getOrElse { return Result.failure(it) }
        if (profile.role == UserRole.PROVIDER) {
            val destination = if (requestId.isNullOrBlank()) NotificationDestination.ProviderVerification
            else NotificationDestination.ProviderJobs
            return Result.success(destination)
        }
        if (requestId.isNullOrBlank()) return Result.success(NotificationDestination.History)

        val detail = requestRepository.getRequestDetail(requestId).getOrElse { return Result.failure(it) }
        val route = detail.progress.route() ?: return Result.success(NotificationDestination.Details(requestId))

        if (route == RequestRoute.RATE_JOB && ratingRepository.getRating(requestId).getOrNull()?.hasRated == true) {
            return Result.success(NotificationDestination.Details(requestId))
        }
        if (!route.needsAcceptedQuote) return Result.success(NotificationDestination.Screen(detail, route, null))

        val quote = quoteRepository.getAcceptedQuote(requestId).getOrElse { return Result.failure(it) }
            ?: return Result.success(NotificationDestination.Details(requestId))
        return Result.success(NotificationDestination.Screen(detail, route, quote))
    }
}
