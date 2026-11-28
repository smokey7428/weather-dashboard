package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.ClimateCalc
import com.smokey7428.weatherdashboard.data.OpenMeteo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateCalcTest {

    private val full = OpenMeteo.parseHistory(Fixtures.load("archiveFull")).daily
    private val normal = OpenMeteo.parseHistory(Fixtures.load("archiveNormal")).daily
    private val forecastDaily = OpenMeteo.parseForecast(Fixtures.load("forecast")).daily

    @Test
    fun comparesTodayToTheNormalWhenBothSeriesOverlap() {
        val stats = ClimateCalc.compute(full, normal, forecastDaily, metric = true, todayIso = "2025-07-15")
        assertEquals("07-15", stats.monthDay)
        assertEquals("1991–2020", stats.normalLabel)
        assertEquals("°C", stats.units)
        assertNotNull(stats.todayMean)
        assertNotNull(stats.normalToday)
        assertNotNull(stats.todayHigh)
        assertNotNull(stats.todayLow)
        assertEquals((stats.todayHigh!! + stats.todayLow!!) / 2.0, stats.todayMean!!, 1e-9)
    }

    @Test
    fun findsTheWarmestAndColdestSameDateAndTheTrend() {
        val stats = ClimateCalc.compute(full, normal, forecastDaily, metric = true, todayIso = "2025-07-15")
        assertNotNull(stats.warmestYear)
        assertNotNull(stats.coldestYear)
        assertTrue(stats.warmestValue!! >= stats.coldestValue!!)
        assertTrue(stats.years.size > 80)
        assertTrue(stats.years.first() >= 1940)
        assertTrue(stats.trend != null)
        assertEquals(stats.yearMeans[stats.years.last()]!! - stats.yearMeans[stats.years.first()]!!, stats.trend!!, 1e-9)
    }

    @Test
    fun meanIgnoresNulls() {
        assertEquals(2.0, ClimateCalc.mean(listOf(1.0, null, 3.0))!!, 1e-9)
        assertEquals(null, ClimateCalc.mean(listOf(null, null)))
        assertEquals(null, ClimateCalc.mean(emptyList()))
    }
}
