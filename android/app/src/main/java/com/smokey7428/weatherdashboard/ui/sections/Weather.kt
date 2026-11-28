package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.OpenMeteo
import com.smokey7428.weatherdashboard.data.Series
import com.smokey7428.weatherdashboard.data.Snapshot
import com.smokey7428.weatherdashboard.ui.CellShape
import com.smokey7428.weatherdashboard.ui.Display
import com.smokey7428.weatherdashboard.ui.Expandable
import com.smokey7428.weatherdashboard.ui.LoadingLine
import com.smokey7428.weatherdashboard.ui.MetricCell
import com.smokey7428.weatherdashboard.ui.MetricGrid
import com.smokey7428.weatherdashboard.ui.MetricItem
import com.smokey7428.weatherdashboard.ui.ProgressBar
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.StatusLine
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.ui.charts.ChartBars
import com.smokey7428.weatherdashboard.ui.charts.ChartLegend
import com.smokey7428.weatherdashboard.ui.charts.LegendEntry
import com.smokey7428.weatherdashboard.ui.charts.LegendKind
import com.smokey7428.weatherdashboard.ui.charts.ChartSeries
import com.smokey7428.weatherdashboard.ui.charts.LineChart
import com.smokey7428.weatherdashboard.vm.UiState
import kotlin.math.min
import kotlin.math.roundToInt

private fun nowIndex(state: UiState): Int {
    val f = state.forecast ?: return 0
    return OpenMeteo.nearestHourIndex(
        f.hourly.time,
        OpenMeteo.localNowIso(f.utcOffsetSeconds)
    )
}

private fun unit(snapshot: Snapshot, key: String, fallback: String): String =
    snapshot.unit(key) ?: fallback

@Composable
fun CurrentCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    val f = state.forecast
    SectionCard("Current conditions", modifier) {
        if (f == null) {
            if (state.loading) {
                LoadingLine()
            } else {
                Text("Could not load weather data.", fontSize = 13.sp, color = WxColors.Err)
            }
            if (state.status.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                StatusLine(state.status, state.statusIsError)
            }
            return@SectionCard
        }
        val c = f.current
        val weather = Geo.wx(c.at("weather_code"))
        val tempUnit = unit(c, "temperature_2m", Display.tempUnit(state.metric))
        val windUnit = unit(c, "wind_speed_10m", Display.windUnit(state.metric))
        val precipUnit = unit(c, "precipitation", Display.precipUnit(state.metric))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(weather.icon, fontSize = 54.sp)
            Spacer(Modifier.width(14.dp))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        Geo.fmt(c.at("temperature_2m")),
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Light,
                        color = WxColors.Tx
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(tempUnit, fontSize = 22.sp, color = WxColors.Tx2)
                }
                Text(weather.desc, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx)
                Text(
                    "Feels like ${Geo.fmt(c.at("apparent_temperature"))} $tempUnit · ${Geo.timeL(c.time)}",
                    fontSize = 12.sp,
                    color = WxColors.Tx2
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        MetricGrid(
            items = listOf(
                MetricItem("Humidity", Geo.fmt(c.at("relative_humidity_2m"), 0) + " " + unit(c, "relative_humidity_2m", "%")),
                MetricItem(
                    "Wind",
                    Geo.fmt(c.at("wind_speed_10m")) + " " + windUnit + " " +
                        Geo.compass(c.at("wind_direction_10m"))
                ),
                MetricItem("Gusts", Geo.fmt(c.at("wind_gusts_10m")) + " " + windUnit),
                MetricItem("Precipitation", Geo.fmt(c.at("precipitation"), 2) + " " + precipUnit),
                MetricItem("Cloud cover", Geo.fmt(c.at("cloud_cover"), 0) + " " + unit(c, "cloud_cover", "%")),
                MetricItem("Pressure (MSL)", Geo.fmt(c.at("pressure_msl")) + " " + unit(c, "pressure_msl", "hPa"))
            ),
            columns = columns
        )
    }
}

@Composable
fun GlanceCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    val f = state.forecast
    SectionCard("Now at a glance", modifier) {
        if (f == null) {
            Text("—", color = WxColors.Tx2)
            if (state.status.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                StatusLine(state.status, state.statusIsError)
            }
            return@SectionCard
        }
        val h = f.hourly
        val i = nowIndex(state)
        val tempUnit = unit(f.current, "temperature_2m", Display.tempUnit(state.metric))
        val visibility = h.at("visibility", i)
        MetricGrid(
            items = listOf(
                MetricItem("UV index", Geo.fmt(h.at("uv_index", i))),
                MetricItem("Dew point", Geo.fmt(h.at("dew_point_2m", i)) + " " + tempUnit),
                MetricItem("Rain chance", Geo.fmt(h.at("precipitation_probability", i), 0) + " %"),
                MetricItem("Visibility", if (visibility != null) String.format(java.util.Locale.US, "%.1f km", visibility / 1000) else "—"),
                MetricItem("Snow depth", Geo.fmt(h.at("snow_depth", i), 2) + " m"),
                MetricItem("Daylight", if ((f.current.at("is_day") ?: 0.0) > 0.5) "☀️ Day" else "🌙 Night")
            ),
            columns = columns
        )
        Spacer(Modifier.height(10.dp))
        Text(state.status, fontSize = 12.sp, color = if (state.statusIsError) WxColors.Err else WxColors.Tx2)
    }
}

@Composable
fun HourlyChartCard(state: UiState, modifier: Modifier = Modifier) {
    val f = state.forecast
    SectionCard("Next 48 hours", modifier) {
        if (f == null) {
            if (state.loading) LoadingLine() else Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val h = f.hourly
        if (h.size == 0) {
            Text("No hourly data.", color = WxColors.Tx2, fontSize = 13.sp)
            return@SectionCard
        }
        val start = nowIndex(state)
        val end = min(h.size, start + 48)
        val labels = (start until end).map { Geo.timeL(h.time[it]) }
        val temp = (start until end).map { h.at("temperature_2m", it) }
        val feels = (start until end).map { h.at("apparent_temperature", it) }
        val probability = (start until end).map { h.at("precipitation_probability", it) }
        val tempUnit = unit(f.current, "temperature_2m", Display.tempUnit(state.metric))

        LineChart(
            labels = labels,
            series = listOf(
                ChartSeries("Temperature", temp, WxColors.Hot, widthDp = 3f, fill = true),
                ChartSeries("Feels like", feels, WxColors.Warn, widthDp = 2f, dashed = true)
            ),
            bars = if (probability.any { it != null }) ChartBars(probability, WxColors.Acc) else null,
            yUnit = tempUnit,
            tooltipLines = { i ->
                listOf(
                    labels[i],
                    "Temperature: ${Geo.fmt(temp.getOrNull(i))} $tempUnit",
                    "Feels like: ${Geo.fmt(feels.getOrNull(i))} $tempUnit",
                    "Precipitation: ${Geo.fmt(probability.getOrNull(i), 0)} %"
                )
            },
            modifier = Modifier.fillMaxWidth().height(280.dp)
        )
        Spacer(Modifier.height(8.dp))
        ChartLegend(
            listOf(
                LegendEntry("Temperature", WxColors.Hot),
                LegendEntry("Feels like", WxColors.Warn, LegendKind.DASHED),
                LegendEntry("Precip. probability", WxColors.Acc, LegendKind.BAR)
            )
        )
    }
}

@Composable
fun DaysCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    val f = state.forecast
    SectionCard("8-day forecast", modifier) {
        if (f == null) {
            if (state.loading) LoadingLine() else Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val d = f.daily
        if (d.size == 0) {
            Text("No daily data.", color = WxColors.Tx2, fontSize = 13.sp)
            return@SectionCard
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            d.time.indices.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { i -> DayCell(d, i, f, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Expandable("Daily detail table") {
            DailyTable(d)
        }
    }
}

@Composable
private fun DayCell(d: Series, index: Int, f: com.smokey7428.weatherdashboard.data.Forecast, modifier: Modifier) {
    val weather = Geo.wx(d.at("weather_code", index))
    val unitT = d.unit("temperature_2m_max") ?: Display.tempUnit(true)
    val unitP = d.unit("precipitation_sum") ?: "mm"
    Column(
        modifier
            .background(WxColors.Card2, CellShape)
            .border(1.dp, WxColors.Line, CellShape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (index == 0) "Today" else Display.dayLabel(d.time[index]),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = WxColors.Tx,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(weather.icon, fontSize = 28.sp)
        Text(
            "${Geo.fmt(d.at("temperature_2m_min", index), 0)}° / ${Geo.fmt(d.at("temperature_2m_max", index), 0)}° $unitT",
            fontSize = 13.sp,
            color = WxColors.Tx2,
            textAlign = TextAlign.Center
        )
        Text(weather.desc, fontSize = 11.sp, color = WxColors.Tx2, maxLines = 2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(3.dp))
        Text(
            "💧 ${Geo.fmt(d.at("precipitation_probability_max", index), 0)}% · " +
                "${Geo.fmt(d.at("precipitation_sum", index))} $unitP",
            fontSize = 11.sp,
            color = WxColors.Acc
        )
    }
}

@Composable
private fun DailyTable(d: Series) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
        Column {
            Row {
                TableCell("Metric", 132.dp, header = true, align = TextAlign.Start)
                d.time.forEachIndexed { i, t ->
                    TableCell(if (i == 0) "Today" else Display.dayLabel(t), 94.dp, header = true)
                }
            }
            d.keys.forEach { key ->
                Row {
                    val unitText = d.unit(key)?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                    TableCell(Geo.label(key) + unitText, 132.dp, align = TextAlign.Start)
                    d.time.indices.forEach { i ->
                        TableCell(dailyValue(d, key, i), 94.dp)
                    }
                }
            }
        }
    }
}

private fun dailyValue(d: Series, key: String, i: Int): String {
    return when {
        key == "sunrise" || key == "sunset" -> Geo.timeL(d.text(key, i))
        key == "daylight_duration" || key == "sunshine_duration" -> Geo.dur(d.at(key, i))
        key == "wind_direction_10m_dominant" -> d.at(key, i)?.let {
            "${Geo.compass(it)} (${it.roundToInt()}°)"
        } ?: "—"
        key == "weather_code" -> {
            val w = Geo.wx(d.at(key, i))
            "${w.icon} ${w.desc}"
        }
        else -> Geo.fmt(d.at(key, i))
    }
}

@Composable
fun TableCell(
    text: String,
    width: Dp,
    header: Boolean = false,
    align: TextAlign = TextAlign.End
) {
    Text(
        text,
        Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        fontSize = 12.sp,
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        color = if (header) WxColors.Tx2 else WxColors.Tx,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun OutlookCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    val f = state.forecast
    SectionCard("Precipitation outlook (next 12 h)", modifier) {
        if (f == null) {
            Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val h = f.hourly
        val start = nowIndex(state)
        val end = min(h.size, start + 12)
        if (end <= start) {
            Text("No hourly data.", color = WxColors.Tx2, fontSize = 13.sp)
            return@SectionCard
        }
        val unitP = h.unit("precipitation") ?: "mm"
        val entries = (start until end).map { i ->
            val precipitation = h.at("precipitation", i)
            val probability = h.at("precipitation_probability", i)
            val weather = Geo.wx(h.at("weather_code", i))
            MetricItem(
                label = if (i == start) "Now" else Geo.timeL(h.time[i]),
                value = "${weather.icon} ${Geo.fmt(precipitation, 2)} $unitP",
                sub = "${Geo.fmt(probability, 0)}% · ${weather.desc}"
            ) to (probability to precipitation)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (item, values) ->
                        val probability = values.first ?: 0.0
                        val precipitation = values.second ?: 0.0
                        MetricCell(
                            item = item,
                            modifier = Modifier.weight(1f),
                            trailing = {
                                Spacer(Modifier.height(4.dp))
                                ProgressBar(
                                    fraction = (probability / 100.0).toFloat(),
                                    color = if (precipitation > 0) WxColors.Acc2 else WxColors.Acc
                                )
                            }
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
