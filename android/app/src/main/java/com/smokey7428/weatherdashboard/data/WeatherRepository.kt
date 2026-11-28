package com.smokey7428.weatherdashboard.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.math.min

/* Network access plus the offline fallback. Every call here is on a
 * background dispatcher, and each one keeps the last successful body so the UI
 * can still show something — labelled as saved data — without a network. */
class WeatherRepository(
    private val http: Http,
    private val store: Store
) {

    class Loaded<T>(val value: T, val fromCache: Boolean, val error: String?)

    suspend fun forecast(lat: Double, lon: Double, metric: Boolean): Loaded<Forecast> =
        withContext(Dispatchers.IO) {
            val key = store.cacheKey("forecast", lat, lon, metric)
            try {
                val json = http.get(OpenMeteo.forecastUrl(lat, lon, metric))
                val parsed = OpenMeteo.parseForecast(json)
                store.store(key, json)
                Loaded(parsed, false, null)
            } catch (e: Exception) {
                val cached = store.cached(key) ?: throw e
                Loaded(OpenMeteo.parseForecast(cached), true, e.message)
            }
        }

    suspend fun air(lat: Double, lon: Double): AirQuality? = withContext(Dispatchers.IO) {
        val key = store.cacheKey("air", lat, lon)
        try {
            val json = http.get(OpenMeteo.airUrl(lat, lon))
            val parsed = OpenMeteo.parseAir(json)
            store.store(key, json)
            parsed
        } catch (e: Exception) {
            /* Air quality is a bonus: the dashboard is complete without it. */
            store.cached(key)?.let { runCatching { OpenMeteo.parseAir(it) }.getOrNull() }
        }
    }

    suspend fun climate(
        lat: Double,
        lon: Double,
        metric: Boolean,
        forecastDaily: Series?,
        todayIso: String
    ): Loaded<Climate> = withContext(Dispatchers.IO) {
        val keyFull = store.cacheKey("climate_full", lat, lon, metric)
        val keyNormal = store.cacheKey("climate_normal", lat, lon, metric)
        try {
            val lastFullYear = todayIso.substring(0, 4).toInt() - 1
            val (fullUrl, normalUrl) = OpenMeteo.climatologyUrls(lat, lon, metric, lastFullYear)
            val (fullJson, normalJson) = coroutineScope {
                val a = async(Dispatchers.IO) { http.get(fullUrl) }
                val b = async(Dispatchers.IO) { http.get(normalUrl) }
                a.await() to b.await()
            }
            store.store(keyFull, fullJson)
            store.store(keyNormal, normalJson)
            Loaded(
                computeClimate(fullJson, normalJson, forecastDaily, metric, todayIso),
                false,
                null
            )
        } catch (e: Exception) {
            val full = store.cached(keyFull)
            val normal = store.cached(keyNormal)
            if (full != null && normal != null) {
                Loaded(computeClimate(full, normal, forecastDaily, metric, todayIso), true, e.message)
            } else {
                throw e
            }
        }
    }

    private fun computeClimate(
        fullJson: String,
        normalJson: String,
        forecastDaily: Series?,
        metric: Boolean,
        todayIso: String
    ): Climate = Climate(
        ClimateCalc.compute(
            OpenMeteo.parseHistory(fullJson).daily,
            OpenMeteo.parseHistory(normalJson).daily,
            forecastDaily,
            metric,
            todayIso
        )
    )

    suspend fun history(
        lat: Double,
        lon: Double,
        from: String,
        to: String,
        metric: Boolean
    ): History = withContext(Dispatchers.IO) {
        val key = store.cacheKey("history_${from}_${to}", lat, lon, metric)
        try {
            val json = http.get(OpenMeteo.archiveUrl(lat, lon, from, to, metric))
            val parsed = OpenMeteo.parseHistory(json)
            store.store(key, json)
            parsed
        } catch (e: Exception) {
            val cached = store.cached(key) ?: throw e
            OpenMeteo.parseHistory(cached)
        }
    }

    suspend fun radar(): RadarInfo = withContext(Dispatchers.IO) {
        try {
            val json = http.get(OpenMeteo.radarUrl())
            val parsed = OpenMeteo.parseRadar(json)
            store.store("radar.json", json)
            parsed
        } catch (e: Exception) {
            val cached = store.cached("radar.json") ?: throw e
            OpenMeteo.parseRadar(cached)
        }
    }

    suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        OpenMeteo.parseSearch(http.get(OpenMeteo.geocodeUrl(query)))
    }

    suspend fun grid(lat: Double, lon: Double, utcOffsetSeconds: Int): ForecastGrid =
        withContext(Dispatchers.IO) {
            val json = http.post(
                "https://${Hosts.FORECAST}/v1/forecast",
                OpenMeteo.gridBody(lat, lon)
            )
            val raw = OpenMeteo.parseGrid(json)
            val localNow = OpenMeteo.localNowIso(utcOffsetSeconds)
            var start = raw.times.indexOfFirst { it >= localNow }
            if (start < 0) start = 0
            raw.copy(
                start = start,
                maxFrame = min(OpenMeteo.GRID_HOURS, raw.times.size - 1 - start).coerceAtLeast(0)
            )
        }
}
