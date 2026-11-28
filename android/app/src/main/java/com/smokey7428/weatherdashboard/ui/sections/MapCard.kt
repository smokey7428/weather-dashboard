package com.smokey7428.weatherdashboard.ui.sections

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.LatLon
import com.smokey7428.weatherdashboard.ui.CellShape
import com.smokey7428.weatherdashboard.ui.Display
import com.smokey7428.weatherdashboard.ui.LoadingLine
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.Segmented
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.ui.map.MapLayer
import com.smokey7428.weatherdashboard.ui.map.TileMap
import com.smokey7428.weatherdashboard.ui.map.TileStore
import com.smokey7428.weatherdashboard.ui.map.rememberTileMapState
import com.smokey7428.weatherdashboard.vm.MapMode
import com.smokey7428.weatherdashboard.vm.UiState
import kotlin.math.min
import kotlin.math.roundToInt

private const val BASEMAP =
    "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile"
private const val LABELS =
    "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Reference/MapServer/tile"

@Composable
fun MapCard(
    state: UiState,
    store: TileStore,
    onMode: (MapMode) -> Unit,
    onFrame: (Int) -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val place = state.place ?: return
    val start = LatLon(place.lat, place.lon)
    val mapState = rememberTileMapState(start)
    var fullscreen by rememberSaveable { mutableStateOf(false) }

    val radarPath = state.radar?.let { radar ->
        if (radar.frames.isEmpty()) null
        else radar.frames.getOrNull(state.frame.coerceIn(0, radar.frames.lastIndex))?.path
    }
    val grid = state.grid
    val frame = state.frame

    val baseUrl = remember { { z: Int, x: Int, y: Int -> "$BASEMAP/$z/$y/$x" } }
    val labelUrl = remember { { z: Int, x: Int, y: Int -> "$LABELS/$z/$y/$x" } }
    val radarHost = state.radar?.host.orEmpty()
    val radarUrl = remember(radarHost, radarPath) {
        if (radarPath == null) null
        else { z: Int, x: Int, y: Int -> "$radarHost$radarPath/256/$z/$x/$y/2/1_1.png" }
    }
    val patch = remember(grid, frame, place.lat, place.lon) {
        if (grid == null || state.mapMode != MapMode.FORECAST) null else buildGridPatch(grid, frame, place.lat, place.lon)
    }

    val layers = remember(baseUrl, labelUrl, radarUrl, patch, state.mapMode) {
        buildList {
            add(MapLayer.Tiles(baseUrl, 1f, 16))
            add(MapLayer.Tiles(labelUrl, 0.9f, 16))
            if (state.mapMode == MapMode.RADAR && radarUrl != null) {
                add(MapLayer.Tiles(radarUrl, 0.72f, 7))
            }
            if (state.mapMode == MapMode.FORECAST) patch?.let { add(it) }
        }
    }

    SectionCard(
        "Rain radar & precipitation forecast map",
        modifier,
        trailing = {
            Text(
                "⛶",
                fontSize = 15.sp,
                color = WxColors.Tx2,
                modifier = Modifier
                    .clickable { fullscreen = true }
                    .semantics { contentDescription = "Full screen map" }
                    .padding(4.dp)
            )
        }
    ) {
        Segmented(
            options = listOf("radar" to "Observed rain radar", "forecast" to "Forecast precipitation"),
            selected = if (state.mapMode == MapMode.RADAR) "radar" else "forecast",
            onSelect = { onMode(if (it == "radar") MapMode.RADAR else MapMode.FORECAST) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        TileMap(
            state = mapState,
            start = start,
            layers = layers,
            store = store,
            markerLabel = place.name,
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, WxColors.Line, RoundedCornerShape(12.dp))
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayButton(state.playing, enabled = state.frameCount > 1, onClick = onPlay)
            Spacer(Modifier.width(10.dp))
            Slider(
                value = state.frame.toFloat().coerceIn(
                    0f,
                    (state.frameCount - 1).coerceAtLeast(1).toFloat()
                ),
                onValueChange = { onFrame(it.roundToInt()) },
                valueRange = 0f..(state.frameCount - 1).coerceAtLeast(1).toFloat(),
                enabled = state.frameCount > 1,
                colors = SliderDefaults.colors(
                    thumbColor = WxColors.Acc,
                    activeTrackColor = WxColors.Acc,
                    inactiveTrackColor = WxColors.Card2
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                frameLabel(state),
                fontSize = 12.sp,
                color = WxColors.Tx,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(8.dp))
        if (state.mapMode == MapMode.RADAR) {
            GradientLegend(
                colors = listOf(
                    Color(0xFF00ECFF), Color(0xFF00C8FF), Color(0xFF0096FF), Color(0xFF0064FF),
                    Color(0xFF00FF00), Color(0xFF00D800), Color(0xFFFFFF00), Color(0xFFFFA500),
                    Color(0xFFFF0000), Color(0xFFD20000), Color(0xFF960000), Color(0xFFFF00FF)
                ),
                left = "Light",
                right = "Heavy / hail"
            )
        } else {
            GradientLegend(
                colors = listOf(
                    Color(0x2638D39F), Color(0xFF38D39F), Color(0xFF4DA3FF), Color(0xFFA35BFF)
                ),
                left = "Dry",
                right = "Heavy rain"
            )
        }
        Spacer(Modifier.height(8.dp))
        if (state.mapMode == MapMode.RADAR) {
            Text(
                state.radarError ?: "Observed rainfall, 10-minute frames over the past ~2 hours. " +
                    "The RainViewer free tier no longer publishes nowcast frames.",
                fontSize = 12.sp,
                color = WxColors.Tx2
            )
        } else {
            Text(
                "Forecast precipitation starting now, next 24 hours (1-hour steps), " +
                    "20×20 grid over your location — drag the slider or press Play.",
                fontSize = 12.sp,
                color = WxColors.Tx2
            )
            if (state.gridLoading) {
                Spacer(Modifier.height(6.dp))
                LoadingLine("Loading forecast grid…")
            }
        }
    }

    if (fullscreen) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(Modifier.fillMaxSize().background(WxColors.Bg).safeDrawingPadding()) {
                TileMap(
                    state = mapState,
                    start = start,
                    layers = layers,
                    store = store,
                    markerLabel = place.name,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(WxColors.Card2.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                        .border(1.dp, WxColors.Line, RoundedCornerShape(8.dp))
                        .clickable { fullscreen = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("✕", fontSize = 15.sp, color = WxColors.Tx)
                }
            }
        }
    }
}

private fun frameLabel(state: UiState): String {
    return when (state.mapMode) {
        MapMode.RADAR -> {
            val r = state.radar ?: return "—"
            if (r.frames.isEmpty()) return "—"
            val idx = state.frame.coerceIn(0, r.frames.lastIndex)
            val f = r.frames[idx]
            val now = r.frames.lastIndex
            val ago = ((r.frames[now].timeSeconds - f.timeSeconds) / 60).toInt()
            val prefix = if (idx == now) "Now " else ""
            "$prefix${Display.radarTime(f.timeSeconds)} (${ago}m)"
        }
        MapMode.FORECAST -> {
            val g = state.grid ?: return "—"
            val t = g.start + state.frame
            val iso = g.times.getOrNull(min(t, g.times.lastIndex)) ?: return "—"
            val prefix = if (state.frame == 0) "Now" else "+${state.frame} h"
            "$prefix ${Geo.timeL(iso)}"
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CellShape)
            .background(if (playing) WxColors.Acc else WxColors.Card2)
            .border(1.dp, if (playing) WxColors.Acc else WxColors.Line, CellShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (playing) "⏸ Pause" else "▶ Play",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (playing) WxColors.OnAccent else if (enabled) WxColors.Tx else WxColors.Tx2
        )
    }
}

@Composable
private fun GradientLegend(colors: List<Color>, left: String, right: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(left, fontSize = 11.sp, color = WxColors.Tx2)
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .weight(1f)
                .height(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Brush.horizontalGradient(colors))
        )
        Spacer(Modifier.width(6.dp))
        Text(right, fontSize = 11.sp, color = WxColors.Tx2)
    }
}

private fun buildGridPatch(
    grid: com.smokey7428.weatherdashboard.data.ForecastGrid,
    frame: Int,
    placeLat: Double,
    placeLon: Double
): MapLayer.Patch {
    val d = 8
    val w = grid.nx * d
    val h = grid.ny * d
    val pixels = IntArray(w * h)
    val t = grid.start + frame
    for (y in 0 until grid.ny) {
        for (x in 0 until grid.nx) {
            val value = grid.values.getOrNull(y * grid.nx + x)?.getOrNull(t)
            val color = precipColor(value)
            for (dy in 0 until d) {
                val rowOffset = (y * d + dy) * w
                for (dx in 0 until d) {
                    pixels[rowOffset + x * d + dx] = color
                }
            }
        }
    }
    val bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    val halfX = (grid.nx - 1) / 2.0 * grid.step
    val halfY = (grid.ny - 1) / 2.0 * grid.step
    val lat = Geo.r2(placeLat)
    val lon = Geo.r2(placeLon)
    return MapLayer.Patch(
        bitmap = bitmap,
        north = lat + halfY,
        south = lat - halfY,
        west = lon - halfX,
        east = lon + halfX,
        opacity = 0.62f
    )
}

private fun precipColor(v: Double?): Int {
    if (v == null || v <= 0.001) return 0
    val stops = arrayOf(
        0.05 to intArrayOf(56, 211, 159),
        0.5 to intArrayOf(61, 155, 255),
        2.0 to intArrayOf(120, 90, 255),
        5.0 to intArrayOf(200, 60, 255),
        10.0 to intArrayOf(255, 60, 120),
        20.0 to intArrayOf(255, 40, 40)
    )
    var c0 = stops[0]
    var c1 = stops[1]
    if (v <= stops[0].first) {
        c0 = stops[0]
        c1 = stops[0]
    } else if (v >= stops.last().first) {
        c0 = stops.last()
        c1 = stops.last()
    } else {
        for (i in 0 until stops.size - 1) {
            if (v >= stops[i].first && v <= stops[i + 1].first) {
                c0 = stops[i]
                c1 = stops[i + 1]
                break
            }
        }
    }
    val f = if (c1.first == c0.first) 0.0 else (v - c0.first) / (c1.first - c0.first)
    val r = Math.round(c0.second[0] + f * (c1.second[0] - c0.second[0])).toInt()
    val g = Math.round(c0.second[1] + f * (c1.second[1] - c0.second[1])).toInt()
    val b = Math.round(c0.second[2] + f * (c1.second[2] - c0.second[2])).toInt()
    return android.graphics.Color.argb(170, r, g, b)
}
