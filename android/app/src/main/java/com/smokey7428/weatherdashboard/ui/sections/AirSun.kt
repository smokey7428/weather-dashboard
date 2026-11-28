package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.Series
import com.smokey7428.weatherdashboard.ui.Expandable
import com.smokey7428.weatherdashboard.ui.KeyValueList
import com.smokey7428.weatherdashboard.ui.MetricGrid
import com.smokey7428.weatherdashboard.ui.MetricItem
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.vm.UiState
import kotlin.math.roundToInt

@Composable
fun AirCard(state: UiState, columns: Int, wide: Boolean, modifier: Modifier = Modifier) {
    SectionCard("Air quality", modifier) {
        val air = state.air
        val current = air?.current
        if (current == null) {
            Text(
                "Air-quality data not available for this location.",
                fontSize = 13.sp,
                color = WxColors.Tx2
            )
            return@SectionCard
        }
        val european = current.at("european_aqi")
        val index = european ?: current.at("us_aqi")
        val band = aqiBand(index)
        val aqiBlock: @Composable () -> Unit = {
            Column {
                Text(
                    Geo.fmt(index, 0),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = band.second
                )
                Text(
                    "${if (european != null) "European AQI" else "US AQI"} · ${band.first}",
                    fontSize = 11.sp,
                    color = WxColors.Tx2
                )
            }
        }
        val metrics = listOf(
            MetricItem("PM2.5", "${Geo.fmt(current.at("pm2_5"))} ${current.unit("pm2_5") ?: "µg/m³"}"),
            MetricItem("PM10", "${Geo.fmt(current.at("pm10"))} ${current.unit("pm10") ?: "µg/m³"}"),
            MetricItem("Ozone", "${Geo.fmt(current.at("ozone"), 0)} ${current.unit("ozone") ?: "µg/m³"}"),
            MetricItem("NO₂", "${Geo.fmt(current.at("nitrogen_dioxide"))} ${current.unit("nitrogen_dioxide") ?: "µg/m³"}")
        )
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                aqiBlock()
                Spacer(Modifier.width(18.dp))
                MetricGrid(metrics, columns = 2, modifier = Modifier.weight(1f))
            }
        } else {
            aqiBlock()
            Spacer(Modifier.height(10.dp))
            MetricGrid(metrics, columns = 2)
        }
        Spacer(Modifier.height(12.dp))
        Expandable("All air-quality metrics") {
            val rows = current.keys.map { key ->
                val value = if (key == "european_aqi" || key == "us_aqi") {
                    Geo.fmt(current.at(key), 0)
                } else {
                    "${Geo.fmt(current.at(key), 2)} ${current.unit(key).orEmpty()}".trim()
                }
                Geo.label(key) to value
            }
            KeyValueList(rows, columns = if (columns > 1) 2 else 1)
        }
    }
}

@Composable
fun SunCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    SectionCard("Sun & daylight", modifier) {
        val daily: Series = state.forecast?.daily ?: Series.EMPTY
        if (daily.size == 0) {
            Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val rows = listOf(
            "Sunrise" to Geo.timeL(daily.text("sunrise", 0)),
            "Sunset" to Geo.timeL(daily.text("sunset", 0)),
            "Daylight" to Geo.dur(daily.at("daylight_duration", 0)),
            "Sunshine today" to Geo.dur(daily.at("sunshine_duration", 0)),
            "Max UV today" to Geo.fmt(daily.at("uv_index_max", 0)),
            "Solar radiation (sum)" to
                "${Geo.fmt(daily.at("shortwave_radiation_sum", 0))} ${daily.unit("shortwave_radiation_sum") ?: "MJ/m²"}"
        )
        KeyValueList(rows, columns = if (columns > 1) 2 else 1)
        Spacer(Modifier.height(12.dp))
        Expandable("Astronomy & solar detail") {
            val extra = listOf(
                "sunrise", "sunset", "daylight_duration", "sunshine_duration", "uv_index_max",
                "uv_index_clear_sky_max", "shortwave_radiation_sum", "et0_fao_evapotranspiration"
            ).filter { daily.has(it) }
            val extraRows = extra.map { key ->
                val value = when (key) {
                    "sunrise", "sunset" -> Geo.timeL(daily.text(key, 0))
                    "daylight_duration", "sunshine_duration" -> Geo.dur(daily.at(key, 0))
                    else -> Geo.fmt(daily.at(key, 0), 2)
                }
                Geo.label(key) to "$value ${daily.unit(key).orEmpty()}".trim()
            }
            KeyValueList(extraRows, columns = if (columns > 1) 2 else 1)
        }
    }
}

@Composable
fun AirAndSun(state: UiState, columns: Int, wide: Boolean, modifier: Modifier = Modifier) {
    if (wide) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AirCard(state, columns, wide = true, modifier = Modifier.weight(1f))
            SunCard(state, columns, Modifier.weight(1f))
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AirCard(state, columns, wide = false)
            SunCard(state, columns)
        }
    }
}

private fun aqiBand(index: Double?): Pair<String, Color> {
    val i = index?.roundToInt() ?: return "Unknown" to WxColors.Tx2
    return when {
        i <= 20 -> "Good" to WxColors.Acc2
        i <= 40 -> "Fair" to Color(0xFFA3D338)
        i <= 60 -> "Moderate" to WxColors.Warn
        i <= 80 -> "Poor" to WxColors.Hot
        i <= 100 -> "Very poor" to Color(0xFFFF5470)
        else -> "Extremely poor" to Color(0xFFC04DFF)
    }
}
