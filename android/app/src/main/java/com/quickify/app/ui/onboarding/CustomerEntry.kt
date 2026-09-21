package com.quickify.app.ui.onboarding

import com.quickify.app.data.OnboardingRepository
import com.quickify.app.ui.customer.CustomerHomeActivity

/**
 * Which screen a customer with a saved role should open: the first missing onboarding step, or Home.
 * Decided from the server's profile so someone who quit mid-onboarding resumes where they left off.
 * A failed profile load is returned as a failure (callers show an error + retry) rather than
 * silently skipping onboarding.
 */
suspend fun OnboardingRepository.customerEntryTarget(): Result<Class<*>> =
    fetchProfile().map { profile ->
        when (nextOnboardingStep(profile)) {
            OnboardingStep.PHONE -> PhoneNumberActivity::class.java
            OnboardingStep.ADDRESS -> AddressActivity::class.java
            OnboardingStep.DONE -> CustomerHomeActivity::class.java
        }
    }