package com.quickify.app.ui.provider.onboarding

import com.quickify.app.network.dto.ProviderProfileResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderOnboardingLogicTest {

    // Only userId and businessName are required; everything else has a default in the DTO.
    private fun profile(lat: Double?, lng: Double?) =
        ProviderProfileResponse(userId = "u1", businessName = "Test", baseLatitude = lat, baseLongitude = lng)

    @Test
    fun businessName_enforcesLengthLimits() {
        assertEquals(FieldProblem.TOO_SHORT, checkBusinessName(" a "))   // trimmed first
        assertNull(checkBusinessName("Al"))
        assertEquals(FieldProblem.TOO_LONG, checkBusinessName("x".repeat(121)))
    }

    @Test
    fun businessEmail_isOptionalButMustLookLikeAnEmail() {
        assertNull(checkBusinessEmail("   "))
        assertNull(checkBusinessEmail("a@b.co"))
        assertEquals(FieldProblem.INVALID, checkBusinessEmail("a@b"))
    }

    @Test
    fun stubProfile_stillNeedsOnboarding() {
        assertTrue(needsProviderOnboarding(null))
        assertTrue(needsProviderOnboarding(profile(null, null)))
        assertTrue(needsProviderOnboarding(profile(0.0, 0.0)))
    }

    @Test
    fun geocodedProfile_isOnboarded() {
        assertFalse(needsProviderOnboarding(profile(-33.97, 18.49)))
    }

    @Test
    fun stubProfileNeedsOnboarding() {
        assertTrue(needsProviderOnboarding(ProviderProfileResponse(baseLatitude = 0.0, baseLongitude = 0.0)))
        assertTrue(needsProviderOnboarding(null))
        assertFalse(needsProviderOnboarding(ProviderProfileResponse(baseLatitude = -33.9, baseLongitude = 18.4)))
    }
}