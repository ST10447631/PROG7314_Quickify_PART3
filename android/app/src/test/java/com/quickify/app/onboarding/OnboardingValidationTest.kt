package com.quickify.app.onboarding


import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.quickify.app.network.dto.AddressDto
import com.quickify.app.network.dto.UserProfileResponse
import com.quickify.app.ui.onboarding.AddressProblem
import com.quickify.app.ui.onboarding.OnboardingStep
import com.quickify.app.ui.onboarding.checkAddress
import com.quickify.app.ui.onboarding.nextOnboardingStep
import com.quickify.app.ui.onboarding.normalizeSaMobile

class OnboardingValidationTest {

    @Test fun localFormatWithSpacesIsNormalised() = assertEquals("+27821234567",
        normalizeSaMobile("082 123 4567")
    )
    @Test fun internationalFormatIsAccepted() = assertEquals("+27821234567",
        normalizeSaMobile("+27 82 123 4567")
    )
    @Test fun numberTypedWithoutLeadingZeroIsAccepted() = assertEquals("+27821234567",
        normalizeSaMobile("82 123 4567")
    )
    @Test fun brackets_and_dashes_areIgnored() = assertEquals("+27821234567",
        normalizeSaMobile("(082) 123-4567")
    )
    @Test fun landlinePrefixIsRejected() = assertNull(normalizeSaMobile("021 123 4567"))
    @Test fun tooShortIsRejected() = assertNull(normalizeSaMobile("082 1234"))
    @Test fun tooLongIsRejected() = assertNull(normalizeSaMobile("082 123 456 789"))
    @Test fun lettersAndBlankAreRejected() {
        assertNull(normalizeSaMobile("abc"))
        assertNull(normalizeSaMobile(""))
    }

    @Test fun shortAddressIsRejected() = assertEquals(
        AddressProblem.TOO_SHORT,
        checkAddress("  12 ")
    )
    @Test fun normalAddressIsAccepted() = assertNull(checkAddress("14 Main Road, Claremont"))
    @Test fun overlongAddressIsRejected() = assertEquals(
        AddressProblem.TOO_LONG,
        checkAddress("x".repeat(251))
    )

    @Test fun missingPhoneResumesAtPhone() =
        assertEquals(OnboardingStep.PHONE, nextOnboardingStep(UserProfileResponse()))

    @Test fun phoneButNoAddressResumesAtAddress() =
        assertEquals(
            OnboardingStep.ADDRESS,
            nextOnboardingStep(UserProfileResponse(phone = "+27821234567"))
        )

    @Test fun blankAddressCountsAsMissing() = assertEquals(
        OnboardingStep.ADDRESS,
        nextOnboardingStep(
            UserProfileResponse(
                phone = "+27821234567",
                defaultAddress = AddressDto(address = " ")
            )
        )
    )

    @Test fun phoneAndAddressMeansDone() = assertEquals(
        OnboardingStep.DONE,
        nextOnboardingStep(
            UserProfileResponse(
                phone = "+27821234567",
                defaultAddress = AddressDto(label = "Home", address = "14 Main Road")
            )
        )
    )
}