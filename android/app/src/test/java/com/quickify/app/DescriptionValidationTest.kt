package com.quickify.app

import com.quickify.app.ui.request.MAX_DESCRIPTION_LENGTH
import com.quickify.app.ui.request.MIN_DESCRIPTION_LENGTH
import com.quickify.app.ui.request.isValidDescription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionValidationTest {

    @Test
    fun limits_match_the_backend_contract() {
        assertEquals(20, MIN_DESCRIPTION_LENGTH)
        assertEquals(500, MAX_DESCRIPTION_LENGTH)
    }

    @Test
    fun null_and_empty_are_rejected() {
        assertFalse(isValidDescription(null))
        assertFalse(isValidDescription(""))
    }

    @Test
    fun one_character_short_is_rejected_and_the_minimum_is_accepted() {
        assertFalse(isValidDescription("a".repeat(MIN_DESCRIPTION_LENGTH - 1)))
        assertTrue(isValidDescription("a".repeat(MIN_DESCRIPTION_LENGTH)))
    }

    @Test
    fun the_maximum_is_accepted_and_one_over_is_rejected() {
        assertTrue(isValidDescription("a".repeat(MAX_DESCRIPTION_LENGTH)))
        assertFalse(isValidDescription("a".repeat(MAX_DESCRIPTION_LENGTH + 1)))
    }

    @Test
    fun surrounding_whitespace_does_not_count_toward_the_minimum() {
        val padded = "   " + "a".repeat(MIN_DESCRIPTION_LENGTH - 1) + "   "
        assertFalse(isValidDescription(padded))
        assertTrue(isValidDescription("   " + "a".repeat(MIN_DESCRIPTION_LENGTH) + "   "))
        assertFalse(isValidDescription(" ".repeat(MIN_DESCRIPTION_LENGTH)))
    }

    @Test
    fun inner_spaces_and_newlines_count() {
        assertTrue(isValidDescription("The tap is dripping\nall day"))
    }
}
