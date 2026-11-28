package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.Geo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class GeoTest {

    @Test
    fun coordinatesNeverCarryMoreThanTwoDecimals() {
        assertEquals("52.37", Geo.coord(52.3676123))
        assertEquals("4.9", Geo.coord(4.9041))
        assertEquals("-73.57", Geo.coord(-73.5673))
        assertEquals("0", Geo.coord(0.0))
        assertEquals("0", Geo.coord(-0.0001))
        assertEquals("100", Geo.coord(100.0))
        assertEquals("53.13", Geo.coord(52.37 + 0.76))
    }

    @Test
    fun formattingIsLocaleIndependent() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("nl-NL"))
            assertEquals("52.37", Geo.coord(52.3676))
            assertEquals("4.9", Geo.coord(4.9041))
            assertEquals("1.5", Geo.fmt(1.5))
            assertEquals("52.30", Geo.fixed2(52.3))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun numberFormattingMatchesTheWebsite() {
        assertEquals("—", Geo.fmt(null as Double?))
        assertEquals("19", Geo.fmt(19.04, 1))
        assertEquals("0.5", Geo.fmt(0.5, 1))
        assertEquals("100", Geo.fmt(100.4))
        assertEquals("99.9", Geo.fmt(99.94, 1))
        assertEquals("-3.2", Geo.fmt(-3.24, 1))
        assertEquals("45", Geo.fmt(45.2, 0))
    }

    @Test
    fun durationsAndCompassMatchTheWebsite() {
        assertEquals("1 h 1 m", Geo.dur(3661.0))
        assertEquals("0 h 1 m", Geo.dur(59.0))
        assertEquals("0 h 0 m", Geo.dur(0.0))
        assertEquals("—", Geo.dur(null))
        assertEquals("N", Geo.compass(0.0))
        assertEquals("NNE", Geo.compass(22.5))
        assertEquals("S", Geo.compass(180.0))
        assertEquals("N", Geo.compass(360.0))
        assertEquals("", Geo.compass(null))
    }

    @Test
    fun weatherCodesHaveDescriptions() {
        assertEquals("Clear sky", Geo.wx(0).desc)
        assertEquals("☀️", Geo.wx(0).icon)
        assertEquals("Thunderstorm, heavy hail", Geo.wx(99).desc)
        assertEquals("Unknown", Geo.wx(1234).desc)
        assertEquals("Unknown", Geo.wx(null as Int?).desc)
    }

    @Test
    fun labelsFallBackToAHumanisedKey() {
        assertEquals("Temperature", Geo.label("temperature_2m"))
        assertEquals("Mean temperature", Geo.label("temperature_2m_mean"))
        assertEquals("some unknown thing", Geo.label("some_unknown_thing"))
    }

    @Test
    fun localTimesAreShownAsWallClockStrings() {
        assertEquals("14:00", Geo.timeL("2026-11-28T14:00"))
        assertEquals("—", Geo.timeL(null))
        assertEquals("—", Geo.timeL("2026-11-28"))
    }
}
