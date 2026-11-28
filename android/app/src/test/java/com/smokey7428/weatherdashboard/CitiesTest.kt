package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.Cities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/* Parity with tests/cities.test.js: the same fixtures, the same expectations.
 * The data is the committed Android export of vendor/cities/cities.js. */
class CitiesTest {

    @Test
    fun offlineListMatchesTheWebExport() {
        assertEquals(34135, cities.count)
    }

    @Test
    fun recognisesMajorCities() {
        assertCases("cities", 73)
    }

    @Test
    fun recognisesSmallTowns() {
        assertCases("towns", 18)
    }

    private fun assertCases(key: String, expectedCount: Int) {
        val cases = Fixtures.cityCases().getJSONArray(key)
        assertEquals(expectedCount, cases.length())
        for (i in 0 until cases.length()) {
            val row = cases.getJSONArray(i)
            val accepted = row.getString(0).split("|").map(::deaccent)
            val place = cities.nearest(row.getDouble(1), row.getDouble(2))
            assertNotNull("no place for $accepted", place)
            val got = deaccent(place!!.name)
            assertTrue(
                "expected $accepted but the lookup said ${place.name}",
                accepted.any { got.contains(it) || it.contains(got) }
            )
        }
    }

    private fun deaccent(value: String): String {
        val decomposed = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "").lowercase(java.util.Locale.ROOT)
    }

    @Test
    fun returnsRegionAndCountryForDisplay() {
        val place = cities.nearest(52.3676, 4.9041)
        assertNotNull(place)
        assertEquals("Amsterdam", place!!.name)
        assertEquals("North Holland", place.region)
        assertEquals("The Netherlands", place.country)
        assertTrue(place.distanceKm < 5.0)
    }

    @Test
    fun largeCityWinsOverItsDowntownNeighbourhood() {
        val place = cities.nearest(43.6532, -79.3832)
        assertNotNull(place)
        assertEquals("Toronto", place!!.name)
    }

    private companion object {
        val cities: Cities by lazy { Cities.fromDirectory(Fixtures.assetsDir()) }
    }
}
