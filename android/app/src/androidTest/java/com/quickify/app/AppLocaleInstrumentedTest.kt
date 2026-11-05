package com.quickify.app

import android.os.SystemClock
import android.widget.Button
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quickify.app.ui.common.AppLocale
import com.quickify.app.ui.signin.SignInActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLocaleInstrumentedTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @After
    fun resetLocale() {
        ActivityScenario.launch(SignInActivity::class.java).use { scenario ->
            instrumentation.runOnMainSync {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
            }
            awaitButtonText(scenario, "Continue with Google")
        }
    }

    @Test
    fun theChosenLanguageIsStillAppliedWhenTheScreenIsReopened() {
        assertButtonTextAfterApplying("af", "Gaan voort met Google")
        ActivityScenario.launch(SignInActivity::class.java).use { scenario ->
            assertEquals("Gaan voort met Google", awaitButtonText(scenario, "Gaan voort met Google"))
        }
    }

    @Test
    fun applyingAfrikaansChangesTheOpenScreen() {
        assertButtonTextAfterApplying("af", "Gaan voort met Google")
    }

    @Test
    fun applyingZuluChangesTheOpenScreen() {
        assertButtonTextAfterApplying("zu", "Qhubeka nge-Google")
    }

    @Test
    fun applyingEnglishAfterAfrikaansRestoresTheOpenScreen() {
        assertButtonTextAfterApplying("af", "Gaan voort met Google")
        assertButtonTextAfterApplying("en", "Continue with Google")
    }

    private fun assertButtonTextAfterApplying(language: String, expected: String) {
        ActivityScenario.launch(SignInActivity::class.java).use { scenario ->
            instrumentation.runOnMainSync { AppLocale.apply(language) }
            assertEquals(expected, awaitButtonText(scenario, expected))
        }
    }

    private fun awaitButtonText(scenario: ActivityScenario<SignInActivity>, expected: String): String {
        val deadline = SystemClock.elapsedRealtime() + TIMEOUT_MS
        var text = ""
        while (SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { text = it.findViewById<Button>(R.id.btnGoogleSignIn).text.toString() }
            if (text == expected) return text
            SystemClock.sleep(POLL_MS)
        }
        return text
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val POLL_MS = 200L
    }
}
