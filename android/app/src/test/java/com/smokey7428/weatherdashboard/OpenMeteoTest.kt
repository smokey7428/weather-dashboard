package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.Hosts
import com.smokey7428.weatherdashboard.data.OpenMeteo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI

class OpenMeteoTest {

    private val decimals = Regex("(latitude|longitude)=(-?\\d+(?:\\.\\d+)?)")

    private fun assertRounded(url: String) {
        for (m in decimals.findAll(url)) {
            val value = m.groupValues[2]
            val fraction = value.substringAfter('.', "")
            assertTrue("more than 2 decimals in $url", fraction.length <= 2)
        }
    }

    @Test
    fun forecastRequestRoundsCoordinatesAndAsksForEverything() {
        val url = OpenMeteo.forecastUrl(52.3676123, 4.90419876, metric = true)
        assertTrue(url, url.startsWith("https://api.open-meteo.com/v1/forecast?latitude=52.37&longitude=4.9"))
        assertTrue(url.contains("&timezone=auto&forecast_days=8"))
        assertTrue(url.contains("&current=temperature_2m,relative_humidity_2m"))
        assertTrue(url.contains("&hourly=temperature_2m,relative_humidity_2m,dew_point_2m"))
        assertTrue(url.contains("&daily=weather_code,temperature_2m_max,temperature_2m_min"))
        assertTrue(url.contains("&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm"))
        assertRounded(url)
    }

    @Test
    fun imperialUnitsChangeOnlyTheQuery() {
        val metricUrl = OpenMeteo.forecastUrl(52.37, 4.9, metric = true)
        val imperialUrl = OpenMeteo.forecastUrl(52.37, 4.9, metric = false)
        assertEquals(
            metricUrl.replace(
                "temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm",
                "temperature_unit=fahrenheit&wind_speed_unit=mph&precipitation_unit=inch"
            ),
            imperialUrl
        )
    }

    @Test
    fun airArchiveAndGeocodingRequests() {
        val air = OpenMeteo.airUrl(52.3676, 4.9041)
        assertTrue(air.startsWith("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=52.37&longitude=4.9"))
        assertTrue(air.contains("&forecast_days=3&past_days=1"))
        assertTrue(air.contains("&current=european_aqi,us_aqi"))
        assertRounded(air)

        val archive = OpenMeteo.archiveUrl(52.3676, 4.9041, "2025-11-28", "2026-11-28", true)
        assertTrue(archive.contains("&start_date=2025-11-28&end_date=2026-11-28"))
        assertTrue(archive.contains("daily=temperature_2m_mean,temperature_2m_max"))
        assertTrue(archive.contains("temperature_unit=celsius"))
        assertRounded(archive)

        val (full, normal) = OpenMeteo.climatologyUrls(52.37, 4.9, true, 2025)
        assertTrue(full.contains("&start_date=1940-01-01&end_date=2025-12-31"))
        assertTrue(normal.contains("&start_date=1991-01-01&end_date=2020-12-31"))

        assertEquals(
            "https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=New%20York",
            OpenMeteo.geocodeUrl("New York")
        )
        assertEquals(
            "https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=S%C3%A3o%20Paulo",
            OpenMeteo.geocodeUrl("São Paulo")
        )
    }

    @Test
    fun everyRequestGoesToAnAllowedHost() {
        val urls = listOf(
            OpenMeteo.forecastUrl(1.0, 2.0, true),
            OpenMeteo.airUrl(1.0, 2.0),
            OpenMeteo.archiveUrl(1.0, 2.0, "2020-01-01", "2020-02-01", true),
            OpenMeteo.climatologyUrls(1.0, 2.0, true, 2024).first,
            OpenMeteo.climatologyUrls(1.0, 2.0, true, 2024).second,
            OpenMeteo.geocodeUrl("Amsterdam"),
            OpenMeteo.radarUrl()
        )
        for (url in urls) {
            val uri = URI(url)
            assertEquals("https", uri.scheme)
            assertTrue("not allowed: ${uri.host}", uri.host in Hosts.ALLOWED_HOSTS)
        }
    }

    @Test
    fun gridBodyHasFourHundredPointsInTheRightOrder() {
        val body = OpenMeteo.gridBody(52.3676, 4.9041)
        val lats = body.substringAfter("latitude=").substringBefore("&longitude=").split("%2C")
        val lons = body.substringAfter("&longitude=").substringBefore("&hourly=").split("%2C")
        assertEquals(400, lats.size)
        assertEquals(400, lons.size)
        assertEquals("53.13", lats.first())
        assertEquals("51.61", lats.last())
        assertEquals("4.14", lons.first())
        assertEquals("5.66", lons.last())
        assertEquals("53.13", lats[0])
        assertEquals("4.14", lons[0])
        assertEquals("53.13", lats[19])
        assertEquals("5.66", lons[19])
        assertEquals("53.05", lats[20])
        for (value in lats + lons) {
            assertEquals("grid coordinate $value must have 2 decimals", 2, value.substringAfter('.').length)
        }
        assertTrue(body.contains("&hourly=precipitation&forecast_days=2&timezone=auto&precipitation_unit=mm"))
    }

    @Test
    fun nearestHourUsesTheLocationClock() {
        val times = listOf(
            "2026-11-28T10:00", "2026-11-28T11:00", "2026-11-28T12:00"
        )
        assertEquals(2, OpenMeteo.nearestHourIndex(times, "2026-11-28T11:40"))
        assertEquals(1, OpenMeteo.nearestHourIndex(times, "2026-11-28T11:10"))
        assertEquals(0, OpenMeteo.nearestHourIndex(times, "2026-11-28T00:00"))
        assertEquals(2, OpenMeteo.nearestHourIndex(times, "2026-11-29T00:00"))
        assertEquals(0, OpenMeteo.nearestHourIndex(emptyList(), "2026-11-28T11:00"))
    }

    @Test
    fun localClockAppliesTheLocationOffset() {
        assertEquals("1970-01-01T01:00", OpenMeteo.localNowIso(3600, 0L))
        assertEquals("1969-12-31T19:00", OpenMeteo.localNowIso(-18000, 0L))
        assertEquals("1970-01-01", OpenMeteo.todayIso(0L))
    }

    @Test
    fun parsesTheRecordedForecast() {
        val f = OpenMeteo.parseForecast(Fixtures.load("forecast"))
        assertEquals(52.366, f.latitude, 0.001)
        assertEquals(4.901, f.longitude, 0.001)
        assertEquals("Europe/Amsterdam", f.timezone)
        assertEquals(3600, f.utcOffsetSeconds)
        assertEquals(11.0, f.elevation!!, 0.001)
        assertEquals("2026-11-27T10:30", f.current.time)
        assertEquals(-1.3, f.current.at("temperature_2m")!!, 0.001)
        assertEquals(0.0, f.current.at("weather_code")!!, 0.001)
        assertTrue(f.current.keys.contains("temperature_2m"))
        assertEquals("°C", f.current.unit("temperature_2m"))

        assertEquals(192, f.hourly.size)
        assertEquals("temperature_2m", f.hourly.keys.first())
        assertTrue(f.hourly.keys.contains("precipitation_probability"))
        assertEquals(8, f.daily.size)
        assertEquals("weather_code", f.daily.keys.first())
        assertEquals("et0_fao_evapotranspiration", f.daily.keys.last())
        assertEquals("2026-11-27T08:21", f.daily.text("sunrise", 0))
        assertEquals("2026-11-27T16:34", f.daily.text("sunset", 0))
        assertNotNull(f.daily.at("temperature_2m_max", 0))
        assertEquals(3.0, f.daily.at("weather_code", 0)!!, 0.001)
    }

    @Test
    fun parsesTheRecordedAirQuality() {
        val air = OpenMeteo.parseAir(Fixtures.load("air"))
        val current = air.current
        assertNotNull(current)
        assertNotNull(current!!.at("european_aqi"))
        assertNotNull(current.at("pm2_5"))
        assertEquals(96, air.hourly.size)
        assertTrue(air.hourly.keys.contains("pm2_5"))
    }

    @Test
    fun parsesTheRecordedArchives() {
        val full = OpenMeteo.parseHistory(Fixtures.load("archiveFull")).daily
        assertEquals(31412, full.size)
        assertEquals("1940-01-01", full.time.first())
        val normal = OpenMeteo.parseHistory(Fixtures.load("archiveNormal")).daily
        assertEquals("1991-01-01", normal.time.first())
        assertEquals("2020-12-31", normal.time.last())
        assertNotNull(normal.at("temperature_2m_mean", 0))
    }

    @Test
    fun parsesTheRecordedRadar() {
        val radar = OpenMeteo.parseRadar(Fixtures.load("radar"))
        assertEquals("https://tilecache.rainviewer.com", radar.host)
        assertEquals(13, radar.frames.size)
        assertTrue(radar.frames.first().path.startsWith("/v2/radar/"))
        assertTrue(radar.frames.first().timeSeconds > 0)
    }

    @Test
    fun parsesTheRecordedGrid() {
        val grid = OpenMeteo.parseGrid(Fixtures.load("grid"))
        assertEquals(20, grid.nx)
        assertEquals(20, grid.ny)
        assertEquals(400, grid.values.size)
        assertEquals(0.08, grid.step, 1e-9)
        assertEquals(48, grid.times.size)
        assertEquals(48, grid.values[0].size)
        assertEquals(0.0, grid.values[0][0] ?: -1.0, 1e-9)
    }

    @Test
    fun searchResultsAreParsedAndFiltered() {
        val json = """
            {"results":[
              {"name":"Amsterdam","admin1":"North Holland","country":"Netherlands","latitude":52.37403,"longitude":4.88969},
              {"name":"Amsterdam","admin1":"New York","country":"United States","latitude":42.9,"longitude":-74.1},
              {"name":"No coordinates"}
            ]}
        """.trimIndent()
        val results = OpenMeteo.parseSearch(json)
        assertEquals(2, results.size)
        assertEquals("Amsterdam", results[0].name)
        assertEquals("North Holland, Netherlands", results[0].region)
        assertFalse(results.any { it.name == "No coordinates" })
        assertNotNull(Geo.wx(0))
    }
}
