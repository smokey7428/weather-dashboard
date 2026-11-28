package com.smokey7428.weatherdashboard.ui.map

import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/* Standard Web Mercator, the projection every raster tile set uses. Kept as
 * plain functions so the projection can be unit-tested without a UI. */
object WebMercator {

    const val TILE = 256.0
    const val MAX_LAT = 85.05112878

    fun worldSize(zoom: Double): Double = TILE * 2.0.pow(zoom)

    fun x(lon: Double, zoom: Double): Double = (lon + 180.0) / 360.0 * worldSize(zoom)

    fun y(lat: Double, zoom: Double): Double {
        val clamped = lat.coerceIn(-MAX_LAT, MAX_LAT)
        val r = Math.toRadians(clamped)
        return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0 * worldSize(zoom)
    }

    fun lon(x: Double, zoom: Double): Double = x / worldSize(zoom) * 360.0 - 180.0

    fun lat(y: Double, zoom: Double): Double {
        val n = PI - 2.0 * PI * y / worldSize(zoom)
        return Math.toDegrees(atan(sinh(n)))
    }
}
