package com.smokey7428.weatherdashboard.data

/* The API responses are wide and irregular: Open-Meteo returns one array per
 * variable, some of them numeric and some (sunrise, sunset) textual, and the
 * web UI deliberately shows every variable it received. Keeping the JSON order
 * in `keys` lets the native tables list the same rows in the same order. */

class Series(
    val time: List<String>,
    val keys: List<String>,
    val numbers: Map<String, List<Double?>>,
    val strings: Map<String, List<String?>>,
    val units: Map<String, String>
) {
    val size: Int get() = time.size

    fun has(key: String): Boolean = numbers.containsKey(key) || strings.containsKey(key)

    fun at(key: String, index: Int): Double? = numbers[key]?.getOrNull(index)

    fun text(key: String, index: Int): String? = strings[key]?.getOrNull(index)

    fun unit(key: String): String? = units[key]

    companion object {
        val EMPTY = Series(emptyList(), emptyList(), emptyMap(), emptyMap(), emptyMap())
    }
}

class Snapshot(
    val time: String,
    val keys: List<String>,
    val numbers: Map<String, Double?>,
    val strings: Map<String, String?>,
    val units: Map<String, String>
) {
    fun at(key: String): Double? = numbers[key]

    fun text(key: String): String? = strings[key]

    fun unit(key: String): String? = units[key]

    companion object {
        val EMPTY = Snapshot("", emptyList(), emptyMap(), emptyMap(), emptyMap())
    }
}

class Forecast(
    val latitude: Double,
    val longitude: Double,
    val elevation: Double?,
    val timezone: String,
    val utcOffsetSeconds: Int,
    val current: Snapshot,
    val hourly: Series,
    val daily: Series
)

class AirQuality(
    val current: Snapshot?,
    val hourly: Series
)

class History(
    val daily: Series
)

class SearchResult(
    val name: String,
    val admin1: String,
    val country: String,
    val latitude: Double,
    val longitude: Double
) {
    val region: String
        get() = listOf(admin1, country).filter { it.isNotBlank() }.joinToString(", ")
}

class RadarFrame(val timeSeconds: Long, val path: String)

class RadarInfo(val host: String, val frames: List<RadarFrame>)

data class ForecastGrid(
    val nx: Int,
    val ny: Int,
    val step: Double,
    val times: List<String>,
    /** Point-major: values[point][hour]. Points run north-to-south, then west-to-east. */
    val values: List<List<Double?>>,
    /** Index into `times` that corresponds to the current local hour. */
    val start: Int,
    val maxFrame: Int
)

data class LatLon(val lat: Double, val lon: Double)

class PlaceRef(
    val lat: Double,
    val lon: Double,
    val name: String,
    val region: String
)

class ClimateStats(
    val units: String,
    val todayHigh: Double?,
    val todayLow: Double?,
    val todayMean: Double?,
    val normalToday: Double?,
    val warmestYear: Int?,
    val warmestValue: Double?,
    val coldestYear: Int?,
    val coldestValue: Double?,
    val yearMeans: Map<Int, Double?>,
    val years: List<Int>,
    val trend: Double?,
    val monthDay: String,
    val normalLabel: String
)

class Climate(
    val stats: ClimateStats
)

class HistoryView(
    val from: String,
    val to: String,
    val data: Series
) {
    val dayCount: Int get() = data.size
    val isRange: Boolean get() = data.size > 1
}
