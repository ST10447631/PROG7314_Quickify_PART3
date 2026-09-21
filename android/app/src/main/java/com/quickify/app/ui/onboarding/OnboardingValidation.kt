package com.quickify.app.ui.onboarding

import com.quickify.app.network.dto.UserProfileResponse

/*
 * Pure validation/formatting for the onboarding screens. No Android types, so it can be unit
 * tested on the JVM (and therefore in GitHub Actions). The rules mirror the API's own validation
 * (UpdateProfileRequest.phone, SetAddressRequest.address/label) so anything we accept, the server accepts.
 */

/** The API takes "+27" or "0", then a mobile prefix digit 6-8, then 8 more digits. */
private val API_PHONE_PATTERN = Regex("""^(\+27|0)[6-8]\d{8}$""")

/**
 * Turns whatever the user typed ("082 123 4567", "+27 82 123 4567", "82-123-4567") into the
 * canonical "+27821234567", or null if it isn't a valid South African mobile number.
 * The screen shows a fixed "+27" prefix (Part 1 mockup), so users may type it with or without it.
 */
fun normalizeSaMobile(input: String): String? {
    // Drop spaces, dashes and brackets; keep digits and any plus sign.
    val cleaned = input.filter { it.isDigit() || it == '+' }
    val national = when {
        cleaned.startsWith("+27") -> cleaned.removePrefix("+27")
        cleaned.startsWith("27") && cleaned.length == 11 -> cleaned.removePrefix("27")
        cleaned.startsWith("0") -> cleaned.removePrefix("0")
        else -> cleaned
    }
    val candidate = "+27$national"
    return if (API_PHONE_PATTERN.matches(candidate)) candidate else null
}

const val ADDRESS_MIN_LENGTH = 5
const val ADDRESS_MAX_LENGTH = 250

enum class AddressProblem { TOO_SHORT, TOO_LONG }

/** Same length limits as SetAddressRequest. Returns null when the address is acceptable. */
fun checkAddress(input: String): AddressProblem? {
    val length = input.trim().length
    return when {
        length < ADDRESS_MIN_LENGTH -> AddressProblem.TOO_SHORT
        length > ADDRESS_MAX_LENGTH -> AddressProblem.TOO_LONG
        else -> null
    }
}

/** The API only accepts these three labels (pattern ^(Home|Work|Other)$). */
enum class AddressLabel(val apiValue: String) { HOME("Home"), WORK("Work"), OTHER("Other") }

enum class OnboardingStep { PHONE, ADDRESS, DONE }

/**
 * Where a customer should resume onboarding, based on what the server already has. Deciding from
 * the profile (not local state) means someone who quits mid-way resumes at the missing step.
 */
fun nextOnboardingStep(profile: UserProfileResponse): OnboardingStep = when {
    profile.phone.isNullOrBlank() -> OnboardingStep.PHONE
    profile.defaultAddress?.address.isNullOrBlank() -> OnboardingStep.ADDRESS
    else -> OnboardingStep.DONE
}