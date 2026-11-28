package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.ClimateCalc
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.HistoryView
import com.smokey7428.weatherdashboard.data.Series
import com.smokey7428.weatherdashboard.ui.CellShape
import com.smokey7428.weatherdashboard.ui.Display
import com.smokey7428.weatherdashboard.ui.Expandable
import com.smokey7428.weatherdashboard.ui.KeyValueList
import com.smokey7428.weatherdashboard.ui.LoadingLine
import com.smokey7428.weatherdashboard.ui.MetricGrid
import com.smokey7428.weatherdashboard.ui.MetricItem
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.ui.charts.ChartLegend
import com.smokey7428.weatherdashboard.ui.charts.LegendEntry
import com.smokey7428.weatherdashboard.ui.charts.ChartSeries
import com.smokey7428.weatherdashboard.ui.charts.LineChart
import com.smokey7428.weatherdashboard.vm.UiState
import java.util.Calendar

@Composable
fun HistoryCard(
    state: UiState,
    onLoad: (String, String) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier
) {
    var from by rememberSaveable { mutableStateOf(Display.yearsAgo(1)) }
    var to by rememberSaveable { mutableStateOf("") }

    SectionCard("Historical weather — pick a date", modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("From", from, Modifier.weight(1f)) { from = it }
            DateField("To (optional)", to, Modifier.weight(1f)) { to = it }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onLoad(from, to.ifBlank { from }) },
            colors = ButtonDefaults.buttonColors(
                containerColor = WxColors.Acc,
                contentColor = WxColors.OnAccent
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Show history", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            state.historyStatus.ifBlank {
                "Choose a date (or range) to see past weather at this location. " +
                    "Archive starts in 1940; the most recent few days may not be available yet."
            },
            fontSize = 12.sp,
            color = WxColors.Tx2
        )
        Spacer(Modifier.height(10.dp))
        when {
            state.historyLoading -> LoadingLine("Loading…")
            state.history == null -> Unit
            else -> HistoryBody(state.history, columns)
        }
    }
}

@Composable
private fun HistoryBody(view: HistoryView, columns: Int) {
    val d = view.data
    val unitT = d.unit("temperature_2m_mean") ?: "°C"
    if (view.isRange) {
        val rows = listOf(
            "Days" to "${view.dayCount} days",
            "Mean temperature" to "${Geo.fmt(ClimateCalc.mean(d.numbers["temperature_2m_mean"].orEmpty()), 1)} $unitT",
            "Mean daily high" to "${Geo.fmt(ClimateCalc.mean(d.numbers["temperature_2m_max"].orEmpty()), 1)} $unitT",
            "Mean daily low" to "${Geo.fmt(ClimateCalc.mean(d.numbers["temperature_2m_min"].orEmpty()), 1)} $unitT",
            "Mean feels like" to "${Geo.fmt(ClimateCalc.mean(d.numbers["apparent_temperature_mean"].orEmpty()), 1)} $unitT",
            "Total precipitation" to "${Geo.fmt(total(d, "precipitation_sum"), 1)} ${d.unit("precipitation_sum") ?: "mm"}",
            "Total snowfall" to "${Geo.fmt(total(d, "snowfall_sum"), 1)} ${d.unit("snowfall_sum") ?: "cm"}",
            "Mean humidity" to "${Geo.fmt(ClimateCalc.mean(d.numbers["relative_humidity_2m_mean"].orEmpty()), 0)} %",
            "Max wind gust" to "${Geo.fmt(maxOf(d, "wind_gusts_10m_max"), 1)} ${d.unit("wind_gusts_10m_max") ?: "km/h"}"
        )
        KeyValueList(rows, columns = if (columns > 1) 2 else 1)

        val labels = d.time.map { if (it.length >= 10) it.substring(5) else it }
        val maxSeries = d.numbers["temperature_2m_max"].orEmpty()
        val meanSeries = d.numbers["temperature_2m_mean"].orEmpty()
        val minSeries = d.numbers["temperature_2m_min"].orEmpty()
        Spacer(Modifier.height(14.dp))
        LineChart(
            labels = labels,
            series = listOf(
                ChartSeries("Max", maxSeries, WxColors.Hot, widthDp = 1.5f),
                ChartSeries("Mean", meanSeries, WxColors.Warn, widthDp = 2f),
                ChartSeries("Min", minSeries, WxColors.Acc, widthDp = 1.5f)
            ),
            yUnit = unitT,
            tooltipLines = { i ->
                listOf(
                    d.time.getOrNull(i) ?: "",
                    "Max: ${Geo.fmt(maxSeries.getOrNull(i))} $unitT",
                    "Mean: ${Geo.fmt(meanSeries.getOrNull(i))} $unitT",
                    "Min: ${Geo.fmt(minSeries.getOrNull(i))} $unitT"
                )
            },
            modifier = Modifier.fillMaxWidth().height(220.dp)
        )
        Spacer(Modifier.height(8.dp))
        ChartLegend(
            listOf(
                LegendEntry("Max", WxColors.Hot),
                LegendEntry("Mean", WxColors.Warn),
                LegendEntry("Min", WxColors.Acc)
            )
        )
    } else {
        val weather = Geo.wx(d.at("weather_code", 0))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(weather.icon, fontSize = 44.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(weather.desc, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx)
                Text(view.from, fontSize = 12.sp, color = WxColors.Tx2)
            }
        }
        Spacer(Modifier.height(10.dp))
        MetricGrid(
            items = listOf(
                MetricItem("High", "${Geo.fmt(d.at("temperature_2m_max", 0))} $unitT"),
                MetricItem("Low", "${Geo.fmt(d.at("temperature_2m_min", 0))} $unitT"),
                MetricItem("Mean", "${Geo.fmt(d.at("temperature_2m_mean", 0))} $unitT"),
                MetricItem("Precipitation", "${Geo.fmt(d.at("precipitation_sum", 0))} ${d.unit("precipitation_sum") ?: "mm"}"),
                MetricItem("Max gust", "${Geo.fmt(d.at("wind_gusts_10m_max", 0))} ${d.unit("wind_gusts_10m_max") ?: "km/h"}"),
                MetricItem("Sunshine", Geo.dur(d.at("sunshine_duration", 0)))
            ),
            columns = columns
        )
    }

    Spacer(Modifier.height(12.dp))
    Expandable("All variables for the selected period") {
        val rows = d.keys.mapNotNull { key ->
            val values = d.numbers[key]?.filterNotNull() ?: return@mapNotNull null
            if (values.isEmpty()) return@mapNotNull null
            val text = when (key) {
                "weather_code" -> {
                    val w = Geo.wx(d.at(key, 0))
                    "${w.icon} ${w.desc}"
                }
                "daylight_duration", "sunshine_duration" -> Geo.dur(ClimateCalc.mean(values))
                else -> "${Geo.fmt(ClimateCalc.mean(values), 1)} ${d.unit(key).orEmpty()}".trim()
            }
            val label = Geo.label(key) + if (values.size > 1) " (mean)" else ""
            label to text
        }
        KeyValueList(rows, columns = if (columns > 1) 2 else 1)
    }
}

private fun total(d: Series, key: String): Double =
    d.numbers[key]?.filterNotNull()?.sum() ?: 0.0

private fun maxOf(d: Series, key: String): Double =
    d.numbers[key]?.filterNotNull()?.maxOrNull() ?: 0.0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    iso: String,
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = WxColors.Tx2)
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(WxColors.Card, CellShape)
                .border(1.dp, WxColors.Line, CellShape)
                .clickable { open = true }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                iso.ifBlank { "Pick a date" },
                fontSize = 14.sp,
                color = if (iso.isBlank()) WxColors.Tx2 else WxColors.Tx
            )
        }
    }

    if (open) {
        val thisYear = Calendar.getInstance().get(Calendar.YEAR)
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = Display.millisFromIso(iso) ?: System.currentTimeMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= System.currentTimeMillis()

                override fun isSelectableYear(year: Int): Boolean = year in 1940..thisYear
            }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onPick(Display.isoFromMillis(it)) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(picker)
        }
    }
}
