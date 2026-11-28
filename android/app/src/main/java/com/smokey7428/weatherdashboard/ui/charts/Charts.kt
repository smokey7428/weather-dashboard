package com.smokey7428.weatherdashboard.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.ui.WxColors
import kotlin.math.ceil
import kotlin.math.roundToInt

data class ChartSeries(
    val label: String,
    val values: List<Double?>,
    val color: Color,
    val widthDp: Float = 2f,
    val dashed: Boolean = false,
    val fill: Boolean = false
)

data class ChartBars(
    val values: List<Double?>,
    val color: Color
)

private class Geometry(val left: Float, val top: Float, val plotW: Float, val plotH: Float, val rightPad: Float)

private fun geometry(width: Float, height: Float, hasBars: Boolean, density: Density): Geometry {
    val left = with(density) { 42.dp.toPx() }
    val top = with(density) { 10.dp.toPx() }
    val bottom = with(density) { 22.dp.toPx() }
    val right = with(density) { (if (hasBars) 34.dp else 10.dp).toPx() }
    return Geometry(left, top, (width - left - right).coerceAtLeast(1f), (height - top - bottom).coerceAtLeast(1f), right)
}

/* A line/bar chart drawn with the Compose canvas. Chart.js is self-hosted on
 * the website, but a WebView is exactly what this rewrite exists to remove, so
 * the three charts the dashboard needs are drawn here. Tapping or dragging
 * shows the values for that hour; there is no hover on a phone. */
@Composable
fun LineChart(
    labels: List<String>,
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    bars: ChartBars? = null,
    yUnit: String = "",
    tooltipLines: ((Int) -> List<String>)? = null
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var selected by remember(labels.size) { mutableStateOf<Int?>(null) }

    val tickStyle = TextStyle(fontSize = 9.sp, color = WxColors.Tx2)
    val axisStyle = TextStyle(fontSize = 9.sp, color = WxColors.Tx2, fontWeight = FontWeight.SemiBold)
    val tipStyle = TextStyle(fontSize = 10.sp, color = WxColors.Tx)

    val allValues = series.flatMap { it.values }.filterNotNull()
    if (labels.isEmpty() || allValues.isEmpty()) {
        Canvas(modifier) {}
        return
    }
    var minV = allValues.min()
    var maxV = allValues.max()
    if (minV == maxV) {
        minV -= 1.0
        maxV += 1.0
    }
    val pad = (maxV - minV) * 0.1
    minV -= pad
    maxV += pad
    val lo = minV
    val hi = maxV
    val axisDigits = if (hi - lo < 20.0) 1 else 0

    fun indexAt(x: Float): Int? {
        if (canvasSize.width == 0) return null
        val g = geometry(canvasSize.width.toFloat(), canvasSize.height.toFloat(), bars != null, density)
        if (x < g.left - 12f) return null
        val frac = ((x - g.left) / g.plotW).coerceIn(0f, 1f)
        return (frac * (labels.size - 1)).roundToInt().coerceIn(0, labels.lastIndex)
    }

    Canvas(
        modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(labels) {
                detectTapGestures { pos -> selected = indexAt(pos.x) }
            }
            .pointerInput(labels) {
                detectHorizontalDragGestures(
                    onDragStart = { pos -> selected = indexAt(pos.x) },
                    onDragEnd = { },
                    onDragCancel = { },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        selected = indexAt(change.position.x)
                    }
                )
            }
    ) {
        val g = geometry(size.width, size.height, bars != null, density)
        val plotBottom = g.top + g.plotH
        val n = labels.size
        fun xAt(i: Int): Float = g.left + if (n <= 1) g.plotW / 2 else g.plotW * i / (n - 1)
        fun yAt(v: Double): Float =
            g.top + (g.plotH * ((hi - v) / (hi - lo))).toFloat()

        /* grid + y labels */
        val gridColor = WxColors.Line.copy(alpha = 0.75f)
        for (k in 0..3) {
            val frac = k / 3f
            val y = g.top + g.plotH * frac
            drawLine(gridColor, Offset(g.left, y), Offset(g.left + g.plotW, y), 1f)
            val value = hi - (hi - lo) * frac
            val t = measurer.measure(AnnotatedString(formatAxis(value, axisDigits)), tickStyle)
            drawText(t, topLeft = Offset(g.left - 6f - t.size.width, y - t.size.height / 2f))
        }

        /* x labels */
        val ticks = minOf(7, n)
        val used = HashSet<Int>()
        for (k in 0 until ticks) {
            val idx = if (ticks == 1) 0 else (k * (n - 1).toFloat() / (ticks - 1)).roundToInt()
            if (!used.add(idx)) continue
            val t = measurer.measure(AnnotatedString(labels[idx]), tickStyle)
            val x = (xAt(idx) - t.size.width / 2f).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = Offset(x, plotBottom + 5f))
        }
        if (yUnit.isNotEmpty()) {
            val t = measurer.measure(AnnotatedString(yUnit), axisStyle)
            drawText(t, topLeft = Offset(g.left, 0f))
        }

        /* right axis for the precipitation bars, fixed 0..100 % */
        if (bars != null) {
            for (pct in intArrayOf(0, 50, 100)) {
                val y = g.top + g.plotH * (1f - pct / 100f)
                val t = measurer.measure(AnnotatedString("$pct"), TextStyle(fontSize = 9.sp, color = WxColors.Acc))
                drawText(t, topLeft = Offset(g.left + g.plotW + 6f, y - t.size.height / 2f))
            }
        }

        if (bars != null) {
            val step = g.plotW / n
            val bw = (step * 0.62f).coerceAtLeast(2f)
            bars.values.forEachIndexed { i, v ->
                if (v == null) return@forEachIndexed
                val h = g.plotH * (v.coerceIn(0.0, 100.0) / 100.0).toFloat()
                if (h <= 0.5f) return@forEachIndexed
                drawRoundRect(
                    color = bars.color.copy(alpha = 0.30f),
                    topLeft = Offset(g.left + step * i + (step - bw) / 2f, plotBottom - h),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                )
            }
        }

        series.forEach { s ->
            drawSeries(s, n, ::xAt, ::yAt, g, plotBottom)
        }

        selected?.let { idx ->
            if (idx !in labels.indices) return@let
            val x = xAt(idx)
            drawLine(WxColors.Tx2.copy(alpha = 0.55f), Offset(x, g.top), Offset(x, plotBottom), 1f)
            series.forEach { s ->
                s.values.getOrNull(idx)?.let { v ->
                    drawCircle(s.color, radius = 3.5f, center = Offset(x, yAt(v)))
                    drawCircle(WxColors.Card, radius = 2f, center = Offset(x, yAt(v)))
                }
            }
            val lines = tooltipLines?.invoke(idx) ?: listOf(labels[idx])
            val tip = measurer.measure(
                AnnotatedString(lines.joinToString("\n")),
                tipStyle.copy(lineHeight = 13.sp)
            )
            val padding = with(density) { 7.dp.toPx() }
            val boxW = tip.size.width + padding * 2
            val boxH = tip.size.height + padding * 2
            val boxX = (x + 10f).let { if (it + boxW > size.width) x - 10f - boxW else it }
                .coerceIn(0f, (size.width - boxW).coerceAtLeast(0f))
            val boxY = g.top + 4f
            drawRoundRect(
                color = WxColors.Card2.copy(alpha = 0.96f),
                topLeft = Offset(boxX, boxY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawRoundRect(
                color = WxColors.Line,
                topLeft = Offset(boxX, boxY),
                size = Size(boxW, boxH),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(1f)
            )
            drawText(tip, topLeft = Offset(boxX + padding, boxY + padding))
        }
    }
}

private fun DrawScope.drawSeries(
    s: ChartSeries,
    n: Int,
    xAt: (Int) -> Float,
    yAt: (Double) -> Float,
    g: Geometry,
    plotBottom: Float
) {
    val points = s.values.mapIndexed { i, v -> if (v == null) null else Offset(xAt(i), yAt(v)) }
    var start = 0
    while (start < n) {
        while (start < n && points[start] == null) start++
        if (start >= n) break
        var end = start
        while (end + 1 < n && points[end + 1] != null) end++
        if (end == start) {
            drawCircle(s.color, radius = 2.5f, center = points[start]!!)
        } else {
            val line = Path()
            val fill = if (s.fill) Path() else null
            line.moveTo(points[start]!!.x, points[start]!!.y)
            fill?.moveTo(points[start]!!.x, plotBottom)
            fill?.lineTo(points[start]!!.x, points[start]!!.y)
            for (i in start until end) {
                val p0 = points[maxOf(start, i - 1)]!!
                val p1 = points[i]!!
                val p2 = points[i + 1]!!
                val p3 = points[minOf(end, i + 2)]!!
                val dx = (p2.x - p1.x) / 3f
                val c1 = Offset(p1.x + dx, p1.y + (p2.y - p0.y) / 6f)
                val c2 = Offset(p2.x - dx, p2.y - (p3.y - p1.y) / 6f)
                line.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                fill?.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
            }
            if (fill != null) {
                fill.lineTo(points[end]!!.x, plotBottom)
                fill.close()
                drawPath(
                    fill,
                    brush = Brush.verticalGradient(
                        listOf(s.color.copy(alpha = 0.22f), Color.Transparent),
                        startY = g.top,
                        endY = plotBottom
                    )
                )
            }
            drawPath(
                line,
                color = s.color,
                style = Stroke(
                    width = s.widthDp,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    pathEffect = if (s.dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null
                )
            )
        }
        start = end + 1
    }
}

private fun formatAxis(v: Double, digits: Int): String =
    com.smokey7428.weatherdashboard.data.Geo.fmt(v, digits)

enum class LegendKind { LINE, DASHED, BAR }

data class LegendEntry(val label: String, val color: Color, val kind: LegendKind = LegendKind.LINE)

@Composable
fun ChartLegend(items: List<LegendEntry>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { index, item ->
            if (index > 0) Spacer(Modifier.width(14.dp))
            Box(Modifier.width(14.dp).height(8.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    val y = size.height / 2f
                    when (item.kind) {
                        LegendKind.BAR -> drawRoundRect(
                            color = item.color.copy(alpha = 0.45f),
                            size = size
                        )
                        LegendKind.DASHED -> {
                            var x = 0f
                            while (x < size.width) {
                                drawLine(item.color, Offset(x, y), Offset(minOf(x + 4f, size.width), y), 2f)
                                x += 7f
                            }
                        }
                        LegendKind.LINE -> drawLine(item.color, Offset(0f, y), Offset(size.width, y), 2f)
                    }
                }
            }
            Spacer(Modifier.width(5.dp))
            Text(item.label, fontSize = 11.sp, color = WxColors.Tx2, maxLines = 1)
        }
    }
}