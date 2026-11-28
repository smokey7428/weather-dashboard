package com.smokey7428.weatherdashboard.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/* Formatting, labels and the WMO code table, ported one-to-one from the web
 * app so the native UI reads the same as the site. Every number that is shown
 * or sent is formatted with Locale.US: a Dutch or German device would otherwise
 * produce "52,37" in a URL, which is not a coordinate. */
object Geo {

    fun r2(v: Double): Double = Math.round(v * 100.0) / 100.0

    /** A coordinate with at most 2 decimals, formatted the way JS String() does. */
    fun coord(v: Double): String {
        val r = r2(v)
        var s = String.format(Locale.US, "%.2f", r)
        if (s.contains('.')) s = s.trimEnd('0').trimEnd('.')
        if (s == "-0") s = "0"
        return s
    }

    /** Always exactly 2 decimals, matching JS toFixed(2) for the forecast grid. */
    fun fixed2(v: Double): String = String.format(Locale.US, "%.2f", v)

    fun fmt(v: Double?, digits: Int = 1): String {
        if (v == null || v.isNaN() || v.isInfinite()) return "—"
        if (abs(v) >= 100) return Math.round(v).toString()
        return trimZeros(String.format(Locale.US, "%.${digits}f", v))
    }

    fun fmt(v: Int?, digits: Int = 1): String = fmt(v?.toDouble(), digits)

    private fun trimZeros(s: String): String {
        if (!s.contains('.')) return s
        var t = s.trimEnd('0').trimEnd('.')
        if (t == "-0") t = "0"
        return t
    }

    fun dur(seconds: Double?): String {
        if (seconds == null || seconds.isNaN()) return "—"
        val h = floor(seconds / 3600.0).toLong()
        val m = ((seconds % 3600.0) / 60.0).roundToLong()
        return "$h h $m m"
    }

    fun compass(deg: Double?): String {
        if (deg == null || deg.isNaN()) return ""
        val d = arrayOf(
            "N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"
        )
        return d[((deg / 22.5).roundToInt() % 16 + 16) % 16]
    }

    /** Local time of an Open-Meteo local ISO string ("2026-11-28T14:00"). */
    fun timeL(iso: String?): String {
        if (iso == null || iso.length < 16) return "—"
        return iso.substring(11, 16)
    }

    fun kmh(km: Double?): String = if (km == null) "—" else String.format(Locale.US, "%.1f km", km)

    data class Weather(val desc: String, val icon: String)

    private val WMO: Map<Int, Weather> = mapOf(
        0 to Weather("Clear sky", "☀️"),
        1 to Weather("Mainly clear", "🌤️"),
        2 to Weather("Partly cloudy", "⛅"),
        3 to Weather("Overcast", "☁️"),
        45 to Weather("Fog", "🌫️"),
        48 to Weather("Depositing rime fog", "🌫️"),
        51 to Weather("Light drizzle", "🌦️"),
        53 to Weather("Moderate drizzle", "🌦️"),
        55 to Weather("Dense drizzle", "🌧️"),
        56 to Weather("Light freezing drizzle", "🌧️"),
        57 to Weather("Dense freezing drizzle", "🌧️"),
        61 to Weather("Slight rain", "🌧️"),
        63 to Weather("Moderate rain", "🌧️"),
        65 to Weather("Heavy rain", "🌧️"),
        66 to Weather("Light freezing rain", "🌧️"),
        67 to Weather("Heavy freezing rain", "🌧️"),
        71 to Weather("Slight snow", "🌨️"),
        73 to Weather("Moderate snow", "🌨️"),
        75 to Weather("Heavy snow", "❄️"),
        77 to Weather("Snow grains", "🌨️"),
        80 to Weather("Slight rain showers", "🌦️"),
        81 to Weather("Moderate rain showers", "🌧️"),
        82 to Weather("Violent rain showers", "⛈️"),
        85 to Weather("Slight snow showers", "🌨️"),
        86 to Weather("Heavy snow showers", "❄️"),
        95 to Weather("Thunderstorm", "⛈️"),
        96 to Weather("Thunderstorm, slight hail", "⛈️"),
        99 to Weather("Thunderstorm, heavy hail", "⛈️")
    )

    private val UNKNOWN = Weather("Unknown", "❓")

    fun wx(code: Int?): Weather = WMO[code] ?: UNKNOWN

    fun wx(code: Double?): Weather = WMO[code?.roundToInt()] ?: UNKNOWN

    private val LABELS: Map<String, String> = mapOf(
        "temperature_2m" to "Temperature", "relative_humidity_2m" to "Humidity",
        "apparent_temperature" to "Feels like", "is_day" to "Daylight",
        "precipitation" to "Precipitation", "rain" to "Rain", "showers" to "Showers",
        "snowfall" to "Snowfall", "weather_code" to "Weather", "cloud_cover" to "Cloud cover",
        "pressure_msl" to "Pressure (MSL)", "surface_pressure" to "Surface pressure",
        "wind_speed_10m" to "Wind speed", "wind_direction_10m" to "Wind direction",
        "wind_gusts_10m" to "Wind gusts", "dew_point_2m" to "Dew point",
        "precipitation_probability" to "Precip. probability", "snow_depth" to "Snow depth",
        "cloud_cover_low" to "Cloud cover low", "cloud_cover_mid" to "Cloud cover mid",
        "cloud_cover_high" to "Cloud cover high", "visibility" to "Visibility",
        "evapotranspiration" to "Evapotranspiration",
        "et0_fao_evapotranspiration" to "Reference ET (FAO)",
        "vapour_pressure_deficit" to "Vapour pressure deficit",
        "wind_speed_80m" to "Wind 80 m", "wind_speed_120m" to "Wind 120 m",
        "wind_speed_180m" to "Wind 180 m", "wind_direction_80m" to "Wind dir 80 m",
        "wind_direction_120m" to "Wind dir 120 m", "wind_direction_180m" to "Wind dir 180 m",
        "temperature_80m" to "Temp 80 m", "temperature_120m" to "Temp 120 m",
        "temperature_180m" to "Temp 180 m", "soil_temperature_0cm" to "Soil temp 0 cm",
        "soil_temperature_6cm" to "Soil temp 6 cm", "soil_temperature_18cm" to "Soil temp 18 cm",
        "soil_temperature_54cm" to "Soil temp 54 cm",
        "soil_moisture_0_to_1cm" to "Soil moisture 0–1 cm",
        "soil_moisture_1_to_3cm" to "Soil moisture 1–3 cm",
        "soil_moisture_3_to_9cm" to "Soil moisture 3–9 cm",
        "soil_moisture_9_to_27cm" to "Soil moisture 9–27 cm",
        "soil_moisture_27_to_81cm" to "Soil moisture 27–81 cm",
        "uv_index" to "UV index", "uv_index_clear_sky" to "UV index (clear)",
        "sunshine_duration" to "Sunshine duration", "freezing_level_height" to "Freezing level",
        "wet_bulb_temperature_2m" to "Wet-bulb temperature",
        "total_column_integrated_water_vapour" to "Integrated water vapour",
        "cape" to "CAPE", "lifted_index" to "Lifted index",
        "convective_inhibition" to "Convective inhibition",
        "boundary_layer_height" to "Boundary layer height",
        "shortwave_radiation" to "Shortwave radiation", "direct_radiation" to "Direct radiation",
        "direct_normal_irradiance" to "Direct normal irradiance",
        "diffuse_radiation" to "Diffuse radiation",
        "global_tilted_irradiance" to "Global tilted irradiance",
        "terrestrial_radiation" to "Terrestrial radiation", "albedo" to "Albedo",
        "temperature_2m_max" to "Max temperature", "temperature_2m_min" to "Min temperature",
        "apparent_temperature_max" to "Max feels like",
        "apparent_temperature_min" to "Min feels like",
        "sunrise" to "Sunrise", "sunset" to "Sunset",
        "daylight_duration" to "Daylight duration", "uv_index_max" to "Max UV index",
        "uv_index_clear_sky_max" to "Max UV (clear sky)",
        "precipitation_sum" to "Precipitation total", "rain_sum" to "Rain total",
        "showers_sum" to "Showers total", "snowfall_sum" to "Snowfall total",
        "precipitation_hours" to "Precipitation hours",
        "precipitation_probability_max" to "Max precip. probability",
        "wind_speed_10m_max" to "Max wind speed", "wind_gusts_10m_max" to "Max wind gusts",
        "wind_direction_10m_dominant" to "Dominant wind direction",
        "shortwave_radiation_sum" to "Shortwave radiation sum",
        "temperature_2m_mean" to "Mean temperature",
        "apparent_temperature_mean" to "Mean feels like",
        "relative_humidity_2m_mean" to "Mean humidity",
        "surface_pressure_mean" to "Mean surface pressure",
        "european_aqi" to "European AQI", "us_aqi" to "US AQI", "pm10" to "PM10",
        "pm2_5" to "PM2.5", "carbon_monoxide" to "Carbon monoxide",
        "nitrogen_dioxide" to "Nitrogen dioxide", "sulphur_dioxide" to "Sulphur dioxide",
        "ozone" to "Ozone", "aerosol_optical_depth" to "Aerosol optical depth",
        "dust" to "Dust", "ammonia" to "Ammonia", "carbon_dioxide" to "Carbon dioxide",
        "formaldehyde" to "Formaldehyde", "nitrogen_monoxide" to "Nitrogen monoxide",
        "non_methane_volatile_organic_compounds" to "NMVOC", "methane" to "Methane",
        "alder_pollen" to "Alder pollen", "birch_pollen" to "Birch pollen",
        "grass_pollen" to "Grass pollen", "mugwort_pollen" to "Mugwort pollen",
        "olive_pollen" to "Olive pollen", "ragweed_pollen" to "Ragweed pollen"
    )

    fun label(key: String): String = LABELS[key] ?: key.replace('_', ' ')
}
