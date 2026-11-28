package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.Favorites
import com.smokey7428.weatherdashboard.data.PlaceRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesTest {

    private fun place(
        name: String = "Amsterdam",
        lat: Double = 52.3676,
        lon: Double = 4.9041,
        region: String = "North Holland, Netherlands"
    ) = PlaceRef(lat, lon, name, region)

    @Test
    fun roundTripsNamesAndRegions() {
        val items = listOf(
            place("São Paulo", -23.5505, -46.6333, "São Paulo, Brazil"),
            place("Quotation \"Inn\"", 51.5, -0.12, "Greater London"),
            PlaceRef(35.6895, 139.6917, "Tokyo", "")
        )
        val decoded = Favorites.decode(Favorites.encode(items))
        assertEquals(items.size, decoded.size)
        assertEquals(items.map { it.name }, decoded.map { it.name })
        assertEquals(items.map { it.region }, decoded.map { it.region })
        assertEquals(items[0].lat, decoded[0].lat, 1e-9)
        assertEquals(items[1].lon, decoded[1].lon, 1e-9)
    }

    @Test
    fun ignoresCorruptOrImpossibleEntries() {
        assertEquals(emptyList<PlaceRef>(), Favorites.decode(null))
        assertEquals(emptyList<PlaceRef>(), Favorites.decode(""))
        assertEquals(emptyList<PlaceRef>(), Favorites.decode("{ not json"))
        val mixed = """
            [
              {"lat": 52.3, "lon": 4.9, "name": "Amsterdam", "region": "North Holland"},
              {"lat": "north", "lon": 4.9, "name": "Bad"},
              {"lat": 91.0, "lon": 4.9, "name": "Out of range"},
              {"lon": 4.9, "name": "No latitude"},
              {"lat": 35.6, "lon": 139.7}
            ]
        """.trimIndent()
        val decoded = Favorites.decode(mixed)
        assertEquals(2, decoded.size)
        assertEquals("Amsterdam", decoded[0].name)
        assertEquals("Saved place", decoded[1].name)
    }

    @Test
    fun capsTheListAtTheLimit() {
        val many = (0 until Favorites.MAX + 5).map {
            place("Place $it", 40.0 + it * 0.01, 4.0 + it * 0.01, "")
        }
        val encoded = Favorites.encode(many)
        assertEquals(Favorites.MAX, Favorites.decode(encoded).size)
        val padded = many.take(Favorites.MAX + 4)
        val json = Favorites.encode(padded)
        assertEquals(Favorites.MAX, Favorites.decode(json).size)
    }

    @Test
    fun samePlaceIsTolerantAtFiftyMetres() {
        val here = place()
        assertTrue(Favorites.samePlace(here, place(lat = 52.3679, lon = 4.9041)))
        assertTrue(Favorites.samePlace(here, place(lat = 52.3676, lon = 4.9044)))
        assertFalse(Favorites.samePlace(here, place(lat = 52.3686, lon = 4.9041)))
        assertFalse(Favorites.samePlace(here, place(name = "Rotterdam", lat = 51.9244, lon = 4.4777)))
    }

    @Test
    fun containsFindsASavedPlaceByCoordinates() {
        val items = listOf(place(), place("Tokyo", 35.6895, 139.6917, "Tokyo, Japan"))
        assertTrue(Favorites.contains(items, place(lat = 52.3677, lon = 4.9040)))
        assertTrue(Favorites.contains(items, place("Tokyo", 35.6895, 139.6917, "")))
        assertFalse(Favorites.contains(items, place("Paris", 48.8566, 2.3522, "")))
    }
}
