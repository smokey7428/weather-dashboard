package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.ClimateCalc
import com.smokey7428.weatherdashboard.data.ClimateStats
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.ui.LoadingLine
import com.smokey7428.weatherdashboard.ui.MetricGrid
import com.smokey7428.weatherdashboard.ui.MetricItem
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.ui.charts.ChartLegend
import com.smokey7428.weatherdashboard.ui.charts.LegendEntry
import com.smokey7428.weatherdashboard.ui.charts.LegendKind
import com.smokey7428.weatherdashboard.ui.charts.ChartSeries
import com.smokey7428.weatherdashboard.ui.charts.LineChart
import com.smokey7428.weatherdashboard.vm.UiState
import kotlin.math.abs

@Composable
fun ClimateCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    SectionCard("Climate: is today warmer or colder than normal?", modifier) {
        val stats = state.climate?.stats
        if (stats == null) {
            when {
                state.climateLoading -> LoadingLine("Loading historical data…")
                state.climateError != null -> Text(state.climateError, fontSize = 13.sp, color = WxColors.Err)
                else -> Text("—", color = WxColors.Tx2)
            }
            return@SectionCard
        }
        ClimateBody(stats, columns)
    }
}

@Composable
private fun ClimateBody(s: ClimateStats, columns: Int) {
    if (s.todayMean == null || s.normalToday == null) {
        Text(
            "Not enough overlapping data to compare today to normal.",
            fontSize = 13.sp,
            color = WxColors.Tx2
        )
    } else {
        val diff = s.todayMean - s.normalToday
        val verdict = when {
            abs(diff) < 0.5 -> "close to normal"
            diff > 0 -> "warmer than normal"
            else -> "colder than normal"
        }
        val arrow = if (diff > 0) "▲" else if (diff < 0) "▼" else "■"
        MetricGrid(
            items = listOf(
                MetricItem("Today (mean of high/low)", "${Geo.fmt(s.todayMean)} ${s.units}"),
                MetricItem(
                    "Normal for this date",
                    "${Geo.fmt(s.normalToday)} ${s.units}",
                    "1991–2020 average"
                ),
                MetricItem(
                    "Difference",
                    "$arrow ${if (diff > 0) "+" else ""}${Geo.fmt(diff)} ${s.units}",
                    verdict,
                    deltaColor(diff)
                ),
                MetricItem(
                    "Warming trend since 1940",
                    "${if ((s.trend ?: 0.0) > 0) "+" else ""}${Geo.fmt(s.trend)} ${s.units}",
                    "last year vs first year",
                    deltaColor(s.trend)
                )
            ),
            columns = columns
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Today high ${Geo.fmt(s.todayHigh)} / low ${Geo.fmt(s.todayLow)} ${s.units} · " +
                "Warmest ${s.warmestYear ?: "—"} (${Geo.fmt(s.warmestValue)}) · " +
                "Coldest ${s.coldestYear ?: "—"} (${Geo.fmt(s.coldestValue)}) for ${s.monthDay}.",
            fontSize = 12.sp,
            color = WxColors.Tx2
        )
    }

    Spacer(Modifier.height(14.dp))
    Text("Temperature trend by year", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx)
    Spacer(Modifier.height(6.dp))
    val values = s.years.map { s.yearMeans[it] }
    val baseline = ClimateCalc.mean(values)
    LineChart(
        labels = s.years.map { it.toString() },
        series = listOfNotNull(
            ChartSeries("Annual mean", values, WxColors.Hot, widthDp = 2f, fill = true),
            baseline?.let {
                ChartSeries(
                    "1991–2020 average",
                    List(s.years.size) { _ -> baseline },
                    WxColors.Acc,
                    widthDp = 1.5f,
                    dashed = true
                )
            }
        ),
        yUnit = s.units,
        tooltipLines = { i ->
            listOf(
                s.years.getOrNull(i)?.toString() ?: "",
                "Annual mean: ${Geo.fmt(values.getOrNull(i))} ${s.units}",
                "1991–2020 average: ${Geo.fmt(baseline)} ${s.units}"
            )
        },
        modifier = Modifier.fillMaxWidth().height(220.dp)
    )
    Spacer(Modifier.height(8.dp))
    ChartLegend(
        listOf(
            LegendEntry("Annual mean", WxColors.Hot),
            LegendEntry("1991–2020 average", WxColors.Acc, LegendKind.DASHED)
        )
    )
}

private fun deltaColor(v: Double?): Color = when {
    v == null -> WxColors.Tx2
    abs(v) < 0.05 -> WxColors.Tx2
    v > 0 -> WxColors.Hot
    else -> WxColors.Acc
}
