package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.smokey7428.weatherdashboard.ui.Display
import com.smokey7428.weatherdashboard.ui.KeyValueList
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.vm.UiState
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun HourlyTableCard(
    state: UiState,
    onSort: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard("All hourly metrics — next 72 h", modifier) {
        val f = state.forecast
        if (f == null) {
            Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val h = f.hourly
        Text(
            "Every variable returned for this location. Tap a column header to sort.",
            fontSize = 12.sp,
            color = WxColors.Tx2
        )
        Spacer(Modifier.height(8.dp))
        if (h.size == 0) {
            Text("No hourly data.", fontSize = 13.sp, color = WxColors.Tx2)
            return@SectionCard
        }
        val start = OpenMeteo.nearestHourIndex(h.time, OpenMeteo.localNowIso(f.utcOffsetSeconds))
        val end = min(h.size, start + 72)
        val indices = remember(h, state.sortKey, state.sortAscending, start, end) {
            val list = (start until end).toMutableList()
            val key = state.sortKey
            if (key == "time") {
                if (!state.sortAscending) list.reverse()
            } else if (key != null && h.has(key)) {
                val dir = if (state.sortAscending) 1 else -1
                list.sortWith { a, b ->
                    val va = h.at(key, a)
                    val vb = h.at(key, b)
                    when {
                        va == null && vb == null -> 0
                        va == null -> 1
                        vb == null -> -1
                        else -> va.compareTo(vb) * dir
                    }
                }
            }
            list
        }

        val firstWidth = 92.dp
        val cellWidth = 96.dp
        val total = firstWidth + cellWidth * h.keys.size
        val scroll = rememberScrollState()
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Column(Modifier.width(total)) {
                Row {
                    HeaderCell("Time", firstWidth, state.sortKey == "time", state.sortAscending) { onSort("time") }
                    h.keys.forEach { key ->
                        val unit = h.unit(key)?.takeIf { it.isNotBlank() }
                        val label = Geo.label(key) + (unit?.let { " ($it)" } ?: "")
                        HeaderCell(label, cellWidth, state.sortKey == key, state.sortAscending) { onSort(key) }
                    }
                }
                LazyColumn(Modifier.height(380.dp)) {
                    items(indices) { i ->
                        Row {
                            Text(
                                "${Display.weekday(h.time[i])} ${Geo.timeL(h.time[i])}",
                                Modifier.width(firstWidth).padding(horizontal = 8.dp, vertical = 5.dp),
                                fontSize = 12.sp,
                                color = WxColors.Tx,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            h.keys.forEach { key ->
                                Text(
                                    hourlyValue(h, key, i),
                                    Modifier.width(cellWidth).padding(horizontal = 8.dp, vertical = 5.dp),
                                    fontSize = 12.sp,
                                    color = WxColors.Tx,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(
    label: String,
    width: Dp,
    sorted: Boolean,
    ascending: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .width(width)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (sorted) WxColors.Acc else WxColors.Tx2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (sorted) Text(if (ascending) "▲" else "▼", fontSize = 8.sp, color = WxColors.Acc)
    }
}

private fun hourlyValue(h: Series, key: String, i: Int): String {
    val value = h.at(key, i)
    return when {
        key == "weather_code" -> {
            val w = Geo.wx(value)
            "${w.icon} ${w.desc}"
        }
        key == "is_day" -> if ((value ?: 0.0) > 0.5) "☀️" else "🌙"
        key.startsWith("wind_direction_") -> value?.let {
            "${Geo.compass(it)} (${it.roundToInt()}°)"
        } ?: "—"
        key == "sunshine_duration" -> Geo.dur(value)
        else -> Geo.fmt(value)
    }
}

@Composable
fun CurrentAllCard(state: UiState, columns: Int, modifier: Modifier = Modifier) {
    SectionCard("All current metrics", modifier) {
        val current = state.forecast?.current
        if (current == null) {
            Text("—", color = WxColors.Tx2)
            return@SectionCard
        }
        val rows = current.keys.map { key ->
            val value = when (key) {
                "weather_code" -> {
                    val w = Geo.wx(current.at(key))
                    "${w.icon} ${w.desc}"
                }
                "is_day" -> if ((current.at(key) ?: 0.0) > 0.5) "Daylight" else "Night"
                "wind_direction_10m" -> current.at(key)?.let {
                    "${Geo.compass(it)} (${it.roundToInt()}°)"
                } ?: "—"
                else -> "${Geo.fmt(current.at(key), 2)} ${current.unit(key).orEmpty()}".trim()
            }
            Geo.label(key) to value
        }
        KeyValueList(rows, columns = if (columns > 1) 2 else 1)
    }
}
