package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.ui.map.WebMercator
import org.junit.Assert.assertEquals
import org.junit.Test

class WebMercatorTest {

    @Test
    fun thePrimeMeridianAndEquatorAreTheCentreOfTheWorld() {
        assertEquals(128.0, WebMercator.x(0.0, 0.0), 1e-9)
        assertEquals(128.0, WebMercator.y(0.0, 0.0), 1e-9)
        assertEquals(32768.0, WebMercator.worldSize(7.0), 1e-9)
    }

    @Test
    fun projectionRoundTrips() {
        val lat = 52.3676
        val lon = 4.9041
        for (zoom in listOf(2.0, 7.0, 12.0, 16.0)) {
            val x = WebMercator.x(lon, zoom)
            val y = WebMercator.y(lat, zoom)
            assertEquals(lon, WebMercator.lon(x, zoom), 1e-9)
            assertEquals(lat, WebMercator.lat(y, zoom), 1e-9)
        }
    }

    @Test
    fun latitudeIsClampedToTheProjection() {
        assertEquals(WebMercator.y(WebMercator.MAX_LAT, 5.0), WebMercator.y(89.0, 5.0), 1e-9)
        assertEquals(WebMercator.y(-WebMercator.MAX_LAT, 5.0), WebMercator.y(-89.0, 5.0), 1e-9)
    }

    @Test
    fun zoomingInDoublesTheWorld() {
        assertEquals(WebMercator.worldSize(7.0) / 2.0, WebMercator.worldSize(6.0), 1e-9)
        assertEquals(WebMercator.x(4.9041, 7.0) / 2.0, WebMercator.x(4.9041, 6.0), 1e-9)
    }
}
