package com.smokey7428.weatherdashboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CardShape = RoundedCornerShape(14.dp)
val CellShape = RoundedCornerShape(10.dp)

@Composable
fun WxCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(WxColors.Card, CardShape)
            .border(1.dp, WxColors.Line, CardShape)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    WxCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title.uppercase(),
                style = SectionTitleStyle,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

data class MetricItem(
    val label: String,
    val value: String,
    val sub: String? = null,
    val valueColor: Color = WxColors.Tx
)

@Composable
fun MetricCell(item: MetricItem, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Column(
        modifier
            .background(WxColors.Card2, CellShape)
            .border(1.dp, WxColors.Line, CellShape)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            item.label.uppercase(),
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            color = WxColors.Tx2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            item.value,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = item.valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (item.sub != null) {
            Text(item.sub, fontSize = 11.sp, color = WxColors.Tx2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
fun MetricGrid(items: List<MetricItem>, columns: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    MetricCell(item, Modifier.weight(1f))
                }
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun KeyValueList(rows: List<Pair<String, String>>, columns: Int = 1, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { (key, value) ->
                    Row(
                        Modifier.weight(1f).padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            key,
                            fontSize = 13.sp,
                            color = WxColors.Tx2,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            value,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WxColors.Tx,
                            textAlign = TextAlign.End,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun Segmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .clip(CellShape)
            .border(1.dp, WxColors.Line, CellShape)
            .background(WxColors.Bg2)
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .background(if (on) WxColors.Acc else Color.Transparent)
                    .clickable { if (!on) onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) WxColors.OnAccent else WxColors.Tx,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusLine(text: String, isError: Boolean = false, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    Text(
        text,
        modifier = modifier.fillMaxWidth(),
        fontSize = 12.sp,
        color = if (isError) WxColors.Err else WxColors.Tx2
    )
}

@Composable
fun OfflineBadge(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(CellShape)
            .background(WxColors.Warn.copy(alpha = 0.12f))
            .border(1.dp, WxColors.Warn.copy(alpha = 0.5f), CellShape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text("⚠ Offline — showing last saved data", fontSize = 13.sp, color = Color(0xFFFFD7A0))
    }
}

@Composable
fun LoadingLine(text: String = "Loading…") {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = WxColors.Tx2
        )
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = WxColors.Tx2)
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(WxColors.Card2)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color)
        )
    }
}

@Composable
fun Expandable(
    title: String,
    modifier: Modifier = Modifier,
    initiallyOpen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(CellShape)
            .background(WxColors.Card2)
            .border(1.dp, WxColors.Line, CellShape)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (open) "▾" else "▸", fontSize = 12.sp, color = WxColors.Tx2)
            Spacer(Modifier.width(6.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx2)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                content()
            }
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(16.dp)
                .height(3.dp)
                .background(if (dashed) Color.Transparent else color, RoundedCornerShape(2.dp))
        ) {
            if (dashed) {
                Row(Modifier.fillMaxWidth()) {
                    repeat(3) {
                        Box(Modifier.width(3.dp).height(3.dp).background(color))
                        Spacer(Modifier.width(2.dp))
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, color = WxColors.Tx2)
    }
}
