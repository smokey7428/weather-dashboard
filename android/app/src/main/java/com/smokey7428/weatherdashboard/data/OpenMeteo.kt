package com.smokey7428.weatherdashboard.data

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* Every request this app makes is built here, so the rounding rule and the
 * parameter lists have exactly one home and can be unit-tested without a
 * device. Coordinates are always passed through Geo.coord(), which never emits
 * more than 2 decimals (~1.1 km). */
object OpenMeteo {

    val CURRENT_VARS = listOf(
        "temperature_2m", "relative_humidity_2m", "apparent_temperature", "is_day",
        "precipitation", "rain", "showers", "snowfall", "weather_code", "cloud_cover",
        "pressure_msl", "surface_pressure", "wind_speed_10m", "wind_direction_10m",
        "wind_gusts_10m"
    )

    val HOURLY_VARS = listOf(
        "temperature_2m", "relative_humidity_2m", "dew_point_2m", "apparent_temperature",
        "precipitation_probability", "precipitation", "rain", "showers", "snowfall",
        "snow_depth", "weather_code", "pressure_msl", "surface_pressure", "cloud_cover",
        "cloud_cover_low", "cloud_cover_mid", "cloud_cover_high", "visibility",
        "evapotranspiration", "et0_fao_evapotranspiration", "vapour_pressure_deficit",
        "wind_speed_10m", "wind_speed_80m", "wind_speed_120m", "wind_speed_180m",
        "wind_direction_10m", "wind_direction_80m", "wind_direction_120m",
        "wind_direction_180m", "wind_gusts_10m", "temperature_80m", "temperature_120m",
        "temperature_180m", "soil_temperature_0cm", "soil_temperature_6cm",
        "soil_temperature_18cm", "soil_temperature_54cm", "soil_moisture_0_to_1cm",
        "soil_moisture_1_to_3cm", "soil_moisture_3_to_9cm", "soil_moisture_9_to_27cm",
        "soil_moisture_27_to_81cm", "uv_index", "uv_index_clear_sky", "is_day",
        "sunshine_duration", "freezing_level_height", "wet_bulb_temperature_2m",
        "total_column_integrated_water_vapour", "cape", "lifted_index",
        "convective_inhibition", "boundary_layer_height", "shortwave_radiation",
        "direct_radiation", "direct_normal_irradiance", "diffuse_radiation",
        "global_tilted_irradiance", "terrestrial_radiation", "albedo"
    )

    val DAILY_VARS = listOf(
        "weather_code", "temperature_2m_max", "temperature_2m_min",
        "apparent_temperature_max", "apparent_temperature_min", "sunrise", "sunset",
        "daylight_duration", "sunshine_duration", "uv_index_max", "uv_index_clear_sky_max",
        "precipitation_sum", "rain_sum", "showers_sum", "snowfall_sum",
        "precipitation_hours", "precipitation_probability_max", "wind_speed_10m_max",
        "wind_gusts_10m_max", "wind_direction_10m_dominant", "shortwave_radiation_sum",
        "et0_fao_evapotranspiration"
    )

    val AIR_VARS = listOf(
        "european_aqi", "us_aqi", "pm10", "pm2_5", "carbon_monoxide", "nitrogen_dioxide",
        "sulphur_dioxide", "ozone", "aerosol_optical_depth", "dust", "alder_pollen",
        "birch_pollen", "grass_pollen", "mugwort_pollen", "olive_pollen", "ragweed_pollen"
    )

    private val HISTORY_VARS = listOf(
        "temperature_2m_mean", "temperature_2m_max", "temperature_2m_min",
        "apparent_temperature_mean", "precipitation_sum", "rain_sum", "snowfall_sum",
        "wind_speed_10m_max", "wind_gusts_10m_max", "shortwave_radiation_sum",
        "sunshine_duration", "daylight_duration", "weather_code",
        "relative_humidity_2m_mean", "surface_pressure_mean"
    )

    private const val NORMAL_START = 1991
    private const val NORMAL_END = 2020

    fun unitQuery(metric: Boolean): String = if (metric) {
        "&temperature_unit=celsius&wind_speed_unit=kmh&precipitation_unit=mm"
    } else {
        "&temperature_unit=fahrenheit&wind_speed_unit=mph&precipitation_unit=inch"
    }

    fun forecastUrl(lat: Double, lon: Double, metric: Boolean): String =
        "https://${Hosts.FORECAST}/v1/forecast" +
            "?latitude=${Geo.coord(lat)}&longitude=${Geo.coord(lon)}" +
            "&timezone=auto&forecast_days=8" +
            "&current=${CURRENT_VARS.joinToString(",")}" +
            "&hourly=${HOURLY_VARS.joinToString(",")}" +
            "&daily=${DAILY_VARS.joinToString(",")}" +
            unitQuery(metric)

    fun airUrl(lat: Double, lon: Double): String =
        "https://${Hosts.AIR}/v1/air-quality" +
            "?latitude=${Geo.coord(lat)}&longitude=${Geo.coord(lon)}" +
            "&timezone=auto&forecast_days=3&past_days=1" +
            "&current=${AIR_VARS.joinToString(",")}" +
            "&hourly=pm10,pm2_5,european_aqi,us_aqi,ozone,nitrogen_dioxide,uv_index"

    fun archiveUrl(
        lat: Double,
        lon: Double,
        start: String,
        end: String,
        metric: Boolean,
        extraDaily: List<String> = emptyList()
    ): String {
        val daily = (HISTORY_VARS + extraDaily).joinToString(",")
        return "https://${Hosts.ARCHIVE}/v1/archive" +
            "?latitude=${Geo.coord(lat)}&longitude=${Geo.coord(lon)}" +
            "&start_date=$start&end_date=$end" +
            "&timezone=auto&daily=$daily" +
            unitQuery(metric)
    }

    /** The full annual series since 1940 and the 1991–2020 daily normal. */
    fun climatologyUrls(lat: Double, lon: Double, metric: Boolean, lastFullYear: Int): Pair<String, String> =
        archiveUrl(lat, lon, "1940-01-01", "$lastFullYear-12-31", metric) to
            archiveUrl(lat, lon, "$NORMAL_START-01-01", "$NORMAL_END-12-31", metric)

    fun geocodeUrl(name: String): String =
        "https://${Hosts.GEOCODING}/v1/search?count=8&language=en&format=json&name=${encodeComponent(name)}"

    fun radarUrl(): String = "https://${Hosts.RADAR_API}/public/weather-maps.json"

    /* ---- forecast precipitation grid ---- */

    const val GRID_NX = 20
    const val GRID_NY = 20
    const val GRID_STEP = 0.08
    const val GRID_HOURS = 24

    fun gridPoints(lat: Double, lon: Double): Pair<List<String>, List<String>> {
        val baseLat = Geo.r2(lat)
        val baseLon = Geo.r2(lon)
        val lats = ArrayList<String>(GRID_NX * GRID_NY)
        val lons = ArrayList<String>(GRID_NX * GRID_NY)
        for (y in 0 until GRID_NY) {
            for (x in 0 until GRID_NX) {
                lats.add(Geo.fixed2(baseLat + ((GRID_NY - 1) / 2.0 - y) * GRID_STEP))
                lons.add(Geo.fixed2(baseLon + (x - (GRID_NX - 1) / 2.0) * GRID_STEP))
            }
        }
        return lats to lons
    }

    fun gridBody(lat: Double, lon: Double): String {
        val (lats, lons) = gridPoints(lat, lon)
        return "latitude=" + lats.joinToString("%2C") +
            "&longitude=" + lons.joinToString("%2C") +
            "&hourly=precipitation" +
            "&forecast_days=2" +
            "&timezone=auto" +
            "&precipitation_unit=mm"
    }

    /* ---- date helpers ---- */

    private fun utcFormat(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /** Wall-clock time at the location, as Open-Meteo returns times for it. */
    fun localNowIso(offsetSeconds: Int, nowMillis: Long = System.currentTimeMillis()): String =
        utcFormat("yyyy-MM-dd'T'HH:mm").format(Date(nowMillis + offsetSeconds * 1000L))

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String =
        utcFormat("yyyy-MM-dd").format(Date(nowMillis))

    fun nearestHourIndex(times: List<String>, nowLocal: String): Int {
        if (times.isEmpty()) return 0
        val i = times.indexOfFirst { it >= nowLocal }
        return when {
            i < 0 -> times.size - 1
            i == 0 -> 0
            else -> {
                /* Compare the two candidates as strings; ISO local timestamps
                 * sort chronologically, and the hour boundaries are fixed. */
                val before = times[i - 1]
                if (nowLocal.length >= 13 && before.length >= 13 && times[i].length >= 13) {
                    val dBefore = minutesBetween(before, nowLocal)
                    val dAfter = minutesBetween(nowLocal, times[i])
                    if (dBefore <= dAfter) i - 1 else i
                } else i
            }
        }
    }

    private fun minutesBetween(a: String, b: String): Int {
        fun part(s: String) = s.substring(0, 16)
        val fmt = utcFormat("yyyy-MM-dd'T'HH:mm")
        return try {
            val d = fmt.parse(part(b))!!.time - fmt.parse(part(a))!!.time
            (d / 60000).toInt()
        } catch (e: Exception) {
            Int.MAX_VALUE
        }
    }

    /* ---- parsing ---- */

    fun parseForecast(json: String): Forecast {
        val o = JSONObject(json)
        return Forecast(
            latitude = o.optDouble("latitude", 0.0),
            longitude = o.optDouble("longitude", 0.0),
            elevation = o.doubleOrNull("elevation"),
            timezone = o.optString("timezone", "UTC"),
            utcOffsetSeconds = o.optInt("utc_offset_seconds", 0),
            current = parseSnapshot(
                o.optJSONObject("current"),
                o.optJSONObject("current_units"),
                CURRENT_VARS
            ),
            hourly = parseSeries(
                o.optJSONObject("hourly"),
                o.optJSONObject("hourly_units"),
                HOURLY_VARS
            ),
            daily = parseSeries(
                o.optJSONObject("daily"),
                o.optJSONObject("daily_units"),
                DAILY_VARS
            )
        )
    }

    fun parseAir(json: String): AirQuality {
        val o = JSONObject(json)
        val current = o.optJSONObject("current")
        return AirQuality(
            current = if (current == null) null else
                parseSnapshot(current, o.optJSONObject("current_units"), AIR_VARS),
            hourly = parseSeries(
                o.optJSONObject("hourly"),
                o.optJSONObject("hourly_units"),
                AIR_HOURLY_VARS
            )
        )
    }

    fun parseHistory(json: String): History {
        val o = JSONObject(json)
        return History(
            parseSeries(o.optJSONObject("daily"), o.optJSONObject("daily_units"), HISTORY_VARS)
        )
    }

    fun parseRadar(json: String): RadarInfo {
        val o = JSONObject(json)
        val past = o.optJSONObject("radar")?.optJSONArray("past")
        val frames = ArrayList<RadarFrame>(past?.length() ?: 0)
        if (past != null) {
            for (i in 0 until past.length()) {
                val f = past.optJSONObject(i) ?: continue
                frames.add(RadarFrame(f.optLong("time"), f.optString("path")))
            }
        }
        return RadarInfo(o.optString("host"), frames)
    }

    fun parseSearch(json: String): List<SearchResult> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<SearchResult>(results.length())
        for (i in 0 until results.length()) {
            val r = results.optJSONObject(i) ?: continue
            if (!r.has("latitude") || !r.has("longitude")) continue
            out.add(
                SearchResult(
                    name = r.optString("name"),
                    admin1 = r.optString("admin1"),
                    country = r.optString("country"),
                    latitude = r.optDouble("latitude"),
                    longitude = r.optDouble("longitude")
                )
            )
        }
        return out
    }

    fun parseGrid(json: String): ForecastGrid {
        val arr = JSONArray(json)
        if (arr.length() != GRID_NX * GRID_NY) {
            throw IllegalArgumentException("grid returned ${arr.length()} points")
        }
        val times = ArrayList<String>()
        val values = ArrayList<List<Double?>>(arr.length())
        for (i in 0 until arr.length()) {
            val hourly = arr.getJSONObject(i).optJSONObject("hourly")
                ?: throw IllegalArgumentException("grid point $i has no hourly data")
            if (times.isEmpty()) {
                times.addAll(timeArray(hourly.optJSONArray("time")))
            }
            values.add(doubleArray(hourly.optJSONArray("precipitation")))
        }
        if (times.isEmpty()) throw IllegalArgumentException("grid has no times")
        return ForecastGrid(
            nx = GRID_NX,
            ny = GRID_NY,
            step = GRID_STEP,
            times = times,
            values = values,
            start = 0,
            maxFrame = 0
        )
    }

    fun parseSeries(
        obj: JSONObject?,
        unitsObj: JSONObject?,
        order: List<String> = HOURLY_VARS
    ): Series {
        if (obj == null) return Series.EMPTY
        val time = timeArray(obj.optJSONArray("time"))
        val keys = ArrayList<String>()
        val numbers = LinkedHashMap<String, List<Double?>>()
        val strings = LinkedHashMap<String, List<String?>>()

        for (key in orderedKeys(obj, setOf("time"), order)) {
            val arr = obj.optJSONArray(key) ?: continue
            if (isTextArray(arr)) {
                keys.add(key)
                strings[key] = stringArray(arr)
            } else {
                keys.add(key)
                numbers[key] = doubleArray(arr)
            }
        }
        return Series(time, keys, numbers, strings, unitMap(unitsObj))
    }

    private val AIR_HOURLY_VARS = listOf(
        "pm10", "pm2_5", "european_aqi", "us_aqi", "ozone", "nitrogen_dioxide", "uv_index"
    )

    /* JSON object order is not guaranteed by org.json on every platform, and the
     * UI lists variables in the order they were requested. Each table is sorted
     * against its own request list, so `et0_fao_evapotranspiration` stays at the
     * end of the daily table even though the hourly request names it earlier. */
    private fun orderedKeys(obj: JSONObject, exclude: Set<String>, order: List<String>): List<String> {
        val present = LinkedHashSet<String>()
        for (key in obj.keys()) if (key !in exclude) present.add(key)
        val ordered = ArrayList<String>(present.size)
        for (key in order) if (present.remove(key)) ordered.add(key)
        ordered.addAll(present)
        return ordered
    }

    private fun parseSnapshot(
        obj: JSONObject?,
        unitsObj: JSONObject?,
        order: List<String> = CURRENT_VARS
    ): Snapshot {
        if (obj == null) return Snapshot.EMPTY
        val keys = orderedKeys(obj, setOf("time", "interval"), order)
        val numbers = LinkedHashMap<String, Double?>()
        val strings = LinkedHashMap<String, String?>()
        for (key in keys) {
            if (obj.isNull(key)) {
                numbers[key] = null
            } else {
                val v = obj.opt(key)
                if (v is String) strings[key] = v else numbers[key] = obj.doubleOrNull(key)
            }
        }
        return Snapshot(
            time = obj.optString("time"),
            keys = keys,
            numbers = numbers,
            strings = strings,
            units = unitMap(unitsObj)
        )
    }

    private fun isTextArray(arr: JSONArray): Boolean {
        for (i in 0 until arr.length()) {
            if (arr.isNull(i)) continue
            return arr.opt(i) is String
        }
        return false
    }

    private fun stringArray(arr: JSONArray?): List<String?> {
        if (arr == null) return emptyList()
        val out = ArrayList<String?>(arr.length())
        for (i in 0 until arr.length()) out.add(if (arr.isNull(i)) null else arr.optString(i))
        return out
    }

    private fun timeArray(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) out.add(arr.optString(i))
        return out
    }

    private fun doubleArray(arr: JSONArray?): List<Double?> {
        if (arr == null) return emptyList()
        val out = ArrayList<Double?>(arr.length())
        for (i in 0 until arr.length()) {
            if (arr.isNull(i)) {
                out.add(null)
            } else {
                val d = arr.optDouble(i, Double.NaN)
                out.add(if (d.isNaN()) null else d)
            }
        }
        return out
    }

    private fun unitMap(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (key in obj.keys()) out[key] = obj.optString(key)
        return out
    }

    private fun JSONObject.doubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d
    }

    /* encodeURIComponent: everything except A-Z a-z 0-9 - _ . ! ~ * ' ( ) */
    private fun encodeComponent(s: String): String {
        val sb = StringBuilder(s.length * 3)
        for (b in s.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (c < 0x80 && (ch.isLetterOrDigit() || ch in "-_.!~*'()")) {
                sb.append(ch)
            } else {
                sb.append('%').append(HEX[c ushr 4]).append(HEX[c and 0x0F])
            }
        }
        return sb.toString()
    }

    private val HEX = "0123456789ABCDEF".toCharArray()
}
