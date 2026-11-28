package com.smokey7428.weatherdashboard.data

import android.content.Context
import java.io.File

/* Saved location and units live in SharedPreferences; the last response bodies
 * live in a small private cache directory so the app can show yesterday's data
 * (clearly labelled) when the network is unavailable. Nothing here ever leaves
 * the device. */
class Store(context: Context) {

    private val prefs = context.getSharedPreferences("wx", Context.MODE_PRIVATE)
    private val cacheDir = File(context.filesDir, "response-cache").apply { mkdirs() }

    var metric: Boolean
        get() = prefs.getString(KEY_UNITS, "metric") != "imperial"
        set(value) {
            prefs.edit().putString(KEY_UNITS, if (value) "metric" else "imperial").apply()
        }

    fun savedPlace(): PlaceRef? {
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
        return PlaceRef(
            lat = lat,
            lon = lon,
            name = prefs.getString(KEY_NAME, null).orEmpty(),
            region = prefs.getString(KEY_REGION, null).orEmpty()
        )
    }

    fun savePlace(place: PlaceRef) {
        prefs.edit()
            .putString(KEY_LAT, place.lat.toString())
            .putString(KEY_LON, place.lon.toString())
            .putString(KEY_NAME, place.name)
            .putString(KEY_REGION, place.region)
            .apply()
    }

    fun favoritesJson(): String? = prefs.getString(KEY_FAVORITES, null)

    fun saveFavoritesJson(json: String) {
        prefs.edit().putString(KEY_FAVORITES, json).apply()
    }

    fun cached(key: String): String? = try {
        val f = File(cacheDir, key)
        if (f.isFile && f.length() > 0) f.readText() else null
    } catch (e: Exception) {
        null
    }

    fun store(key: String, body: String) {
        try {
            File(cacheDir, key).writeText(body)
        } catch (e: Exception) {
            /* A full disk must not break a refresh that already succeeded. */
        }
    }

    fun cacheKey(prefix: String, lat: Double, lon: Double, metric: Boolean? = null): String {
        val u = if (metric == null) "" else if (metric) "_m" else "_i"
        return "${prefix}_${Geo.coord(lat)}_${Geo.coord(lon)}$u.json"
    }

    companion object {
        private const val KEY_UNITS = "units"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"
        private const val KEY_NAME = "name"
        private const val KEY_REGION = "region"
    }
}
