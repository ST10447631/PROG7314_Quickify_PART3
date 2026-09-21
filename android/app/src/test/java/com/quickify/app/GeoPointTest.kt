package com.quickify.app

import com.quickify.app.ui.map.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot

class GeoPointTest {

    @Test
    fun approximateRoundsToTwoDecimals() {
        val approx = GeoPoint(-26.107567, 28.056702).approximate()
        assertEquals(-26.11, approx.latitude, 1e-9)
        assertEquals(28.06, approx.longitude, 1e-9)
    }

    @Test
    fun circleIsClosedAndEveryPointIsOnTheRadius() {
        val center = GeoPoint(-26.11, 28.06)
        val radius = GeoPoint.PRECISION_RADIUS_METERS
        val ring = center.circle(radius)

        assertEquals(ring.first(), ring.last())
        ring.forEach { p ->
            val dy = (p.latitude - center.latitude) * 111_320.0
            val dx = (p.longitude - center.longitude) * 111_320.0 * cos(Math.toRadians(center.latitude))
            assertEquals(radius, hypot(dx, dy), 1.0)
        }
    }

    @Test
    fun locationIsOnlyPresentWhenBothCoordinatesAre() {
        val full = com.quickify.app.data.DefaultAddress("Home", "1 Test St", -26.1, 28.0)
        assertEquals(GeoPoint(-26.1, 28.0), full.location)
        assertTrue(com.quickify.app.data.DefaultAddress("Home", "1 Test St", -26.1, null).location == null)
        assertTrue(com.quickify.app.data.DefaultAddress("Home", "1 Test St").location == null)
    }
}
