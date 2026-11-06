package com.quickify.app

import com.quickify.app.ui.quotes.ArrivalWindow
import com.quickify.app.ui.quotes.proposedCalloutTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class CalloutTimeTest {

    private fun at(day: Int, hour: Int, minute: Int, second: Int = 0) =
        LocalDateTime.of(2026, 11, day, hour, minute, second)

    @Test
    fun todayLateEveningStaysOnTheSameDay() {
        assertEquals(at(6, 23, 55), ArrivalWindow.TODAY.proposedCalloutTime(at(6, 22, 40)))
        assertEquals(at(6, 23, 58), ArrivalWindow.TODAY.proposedCalloutTime(at(6, 23, 58, 30)))
    }

    @Test
    fun tomorrowIsNineTheNextMorningEvenJustBeforeMidnight() {
        assertEquals(at(7, 9, 0), ArrivalWindow.TOMORROW.proposedCalloutTime(at(6, 10, 0)))
        assertEquals(at(7, 9, 0), ArrivalWindow.TOMORROW.proposedCalloutTime(at(6, 23, 59)))
    }
}
