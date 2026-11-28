package com.smokey7428.weatherdashboard.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/* Saved places live in this device's preferences only: no account, no sync and
 * no request. Coordinates are kept as they were saved; every load rounds them
 * again through Geo.coord(), so a favourite never sends more precision than any
 * other request. */
object Favorites {

    const val MAX = 12

    /** Two fixes closer than ~50 m are the same place for starring purposes. */
    private const val SAME_PLACE_DEGREES = 5e-4

    fun samePlace(a: PlaceRef, b: PlaceRef): Boolean =
        abs(a.lat - b.lat) < SAME_PLACE_DEGREES && abs(a.lon - b.lon) < SAME_PLACE_DEGREES

    fun contains(items: List<PlaceRef>, place: PlaceRef): Boolean =
        items.any { samePlace(it, place) }

    fun encode(items: List<PlaceRef>): String {
        val array = JSONArray()
        for (place in items.take(MAX)) {
            array.put(
                JSONObject()
                    .put("lat", place.lat)
                    .put("lon", place.lon)
                    .put("name", place.name)
                    .put("region", place.region)
            )
        }
        return array.toString()
    }

    fun decode(json: String?): List<PlaceRef> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val out = ArrayList<PlaceRef>(minOf(array.length(), MAX))
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val lat = o.optDouble("lat", Double.NaN)
                val lon = o.optDouble("lon", Double.NaN)
                if (!lat.isFinite() || !lon.isFinite()) continue
                if (abs(lat) > 90.0 || abs(lon) > 180.0) continue
                out.add(
                    PlaceRef(
                        lat = lat,
                        lon = lon,
                        name = o.optString("name").ifBlank { "Saved place" },
                        region = o.optString("region")
                    )
                )
                if (out.size == MAX) break
            }
            out
        } catch (e: Exception) {
            /* A corrupted preference must not stop the app from starting. */
            emptyList()
        }
    }
}
