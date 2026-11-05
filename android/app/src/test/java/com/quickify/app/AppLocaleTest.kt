package com.quickify.app

import com.quickify.app.ui.common.AppLocale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLocaleTest {

    @Test
    fun `a saved language that differs from the active one is applied`() {
        assertTrue(AppLocale.needsChange("", "en", "zu"))
        assertTrue(AppLocale.needsChange("af", "en", "zu"))
        assertTrue(AppLocale.needsChange("zu", "en", "en"))
    }

    @Test
    fun `the language already showing is not applied again`() {
        assertFalse(AppLocale.needsChange("zu", "en", "zu"))
        assertFalse(AppLocale.needsChange("", "en", "en"))
        assertFalse(AppLocale.needsChange("", "af", "af"))
        assertFalse(AppLocale.needsChange("en-ZA", "af", "en"))
    }

    @Test
    fun `an English profile overrides a device set to another language`() {
        assertTrue(AppLocale.needsChange("", "af", "en"))
    }

    @Test
    fun `missing or unsupported languages are ignored`() {
        assertFalse(AppLocale.needsChange("", "en", null))
        assertFalse(AppLocale.needsChange("", "en", "fr"))
        assertFalse(AppLocale.needsChange("", "en", ""))
    }
}
