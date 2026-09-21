package com.quickify.app.ui.provider.onboarding

import com.quickify.app.network.dto.ProviderProfileResponse

/*
 * Pure validation for the provider-onboarding screens. No Android types, so it runs as a JVM unit test
 * in GitHub Actions. Limits mirror PUT /provider/profile (businessName 2-120, radius 1-100).
 */

const val BUSINESS_NAME_MIN_LENGTH = 2
const val BUSINESS_NAME_MAX_LENGTH = 120
const val RADIUS_MIN_KM = 1
const val RADIUS_MAX_KM = 100
const val RADIUS_DEFAULT_KM = 25   // Part 1 design default

enum class FieldProblem { TOO_SHORT, TOO_LONG, INVALID }

fun checkBusinessName(input: String): FieldProblem? {
    val length = input.trim().length
    return when {
        length < BUSINESS_NAME_MIN_LENGTH -> FieldProblem.TOO_SHORT
        length > BUSINESS_NAME_MAX_LENGTH -> FieldProblem.TOO_LONG
        else -> null
    }
}

// android.util.Patterns is null in JVM unit tests, so use a plain regex instead.
private val EMAIL_PATTERN = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

/** The email is optional on the API: blank is fine, anything typed must look like an address. */
fun checkBusinessEmail(input: String): FieldProblem? {
    val email = input.trim()
    return if (email.isEmpty() || EMAIL_PATTERN.matches(email)) null else FieldProblem.INVALID
}

/**
 * True when the provider still has to onboard. The DB holds a stub ProviderProfiles row (NULL suburb,
 * lat/lng 0,0) for providers who never finished, so "profile exists" is NOT enough: 0,0 is in the
 * Atlantic, so it can never be a real South African base location.
 */
fun needsProviderOnboarding(profile: ProviderProfileResponse?): Boolean {
    if (profile == null) return true
    val lat = profile.baseLatitude
    val lng = profile.baseLongitude
    return lat == null || lng == null || (lat == 0.0 && lng == 0.0)
}