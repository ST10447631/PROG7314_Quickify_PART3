package com.quickify.app.ui.map

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

data class GeoPoint(val latitude: Double, val longitude: Double) {

    fun approximate(): GeoPoint = GeoPoint(latitude.roundTo2dp(), longitude.roundTo2dp())

    fun circle(radiusMeters: Double, steps: Int = CIRCLE_STEPS): List<GeoPoint> {
        val metersPerDegreeLat = METERS_PER_DEGREE_LAT
        val metersPerDegreeLng = METERS_PER_DEGREE_LAT * cos(Math.toRadians(latitude))
        val ring = (0 until steps).map { i ->
            val angle = 2 * PI * i / steps
            GeoPoint(
                latitude + radiusMeters * sin(angle) / metersPerDegreeLat,
                longitude + radiusMeters * cos(angle) / metersPerDegreeLng
            )
        }
        return ring + ring.first()
    }

    private fun Double.roundTo2dp(): Double = (this * 100).roundToLong() / 100.0

    companion object {
        const val PRECISION_RADIUS_METERS = 1_100.0
        private const val CIRCLE_STEPS = 64
        private const val METERS_PER_DEGREE_LAT = 111_320.0
    }
}
