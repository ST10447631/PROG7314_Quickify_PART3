package com.quickify.app.ui.quotes

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private val TODAY_EARLIEST = LocalTime.of(17, 0)
private val TODAY_LATEST = LocalTime.of(23, 55)
private val TOMORROW_TIME = LocalTime.of(9, 0)

fun ArrivalWindow.proposedCalloutTime(now: LocalDateTime): LocalDateTime {
    val current = now.truncatedTo(ChronoUnit.MINUTES)
    return when (this) {
        ArrivalWindow.WITHIN_1_HOUR -> roundDownToFiveMinutes(current.plusHours(1))
        ArrivalWindow.WITHIN_3_HOURS -> roundDownToFiveMinutes(current.plusHours(3))
        ArrivalWindow.TODAY -> {
            val today = current.toLocalDate()
            val preferred = maxOf(roundDownToFiveMinutes(current.plusHours(3)), today.atTime(TODAY_EARLIEST))
            maxOf(minOf(preferred, today.atTime(TODAY_LATEST)), current)
        }
        ArrivalWindow.TOMORROW -> current.toLocalDate().plusDays(1).atTime(TOMORROW_TIME)
    }
}

private fun roundDownToFiveMinutes(time: LocalDateTime): LocalDateTime =
    time.minusMinutes(time.minute % 5L)
