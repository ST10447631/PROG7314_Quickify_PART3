package com.quickify.app.ui.provider.onboarding

import com.quickify.app.data.ProviderOnboardingRepository
import com.quickify.app.ui.provider.ProviderFeedActivity

/**
 * Where a provider with a saved role should land: step 1 of onboarding if the profile is still the
 * 0,0 stub (or missing), otherwise the job feed. The decision lives in the pure needsProviderOnboarding().
 */
suspend fun ProviderOnboardingRepository.providerEntryTarget(): Result<Class<*>> =
    getProfile().map { profile ->
        if (needsProviderOnboarding(profile)) ProviderBusinessActivity::class.java
        else ProviderFeedActivity::class.java
    }