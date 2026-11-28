package com.smokey7428.weatherdashboard.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.LatLon
import com.smokey7428.weatherdashboard.ui.WxColors
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/* A small slippy map: raster tiles, pinch-zoom and pan, a marker and one
 * semi-transparent patch (the forecast precipitation grid). Leaflet is not
 * involved — this is the same idea in about three hundred lines, with the same
 * two tile servers the website uses. */

sealed interface MapLayer {
    data class Tiles(
        val url: (z: Int, x: Int, y: Int) -> String,
        val opacity: Float = 1f,
        val maxNativeZoom: Int = 17
    ) : MapLayer

    /** A georeferenced bitmap: the forecast grid overlay. */
    data class Patch(
        val bitmap: ImageBitmap,
        val north: Double,
        val south: Double,
        val west: Double,
        val east: Double,
        val opacity: Float = 1f
    ) : MapLayer
}

class TileMapState(start: LatLon) {
    var lat by mutableDoubleStateOf(start.lat)
    var lon by mutableDoubleStateOf(start.lon)
    var zoom by mutableFloatStateOf(7f)

    fun recenter(start: LatLon) {
        lat = start.lat
        lon = start.lon
    }

    fun zoomIn() {
        zoom = (zoom + 1f).coerceAtMost(16f)
    }

    fun zoomOut() {
        zoom = (zoom - 1f).coerceAtLeast(2f)
    }
}

@Composable
fun rememberTileMapState(start: LatLon): TileMapState = remember(start.lat, start.lon) {
    TileMapState(start)
}

@Composable
fun TileMap(
    state: TileMapState,
    start: LatLon,
    layers: List<MapLayer>,
    store: TileStore,
    markerLabel: String,
    modifier: Modifier = Modifier
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val images = remember { mutableStateMapOf<String, ImageBitmap>() }
    val requests = remember(size, state.lat, state.lon, state.zoom, layers) {
        tileRequests(size, state.lat, state.lon, state.zoom, layers)
    }
    LaunchedEffect(requests) {
        val wanted = requests.toHashSet()
        requests.forEach { url ->
            if (images[url] == null) {
                launch { store.load(url)?.let { images[url] = it } }
            }
        }
        images.keys.filter { it !in wanted }.forEach { images.remove(it) }
    }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    Box(
        modifier
            .background(WxColors.Bg)
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTransformGestures(panZoomLock = true) { centroid, pan, zoomChange, _ ->
                    if (this.size.width == 0 || this.size.height == 0) return@detectTransformGestures
                    val w = this.size.width.toDouble()
                    val h = this.size.height.toDouble()
                    val oldZoom = state.zoom.toDouble()
                    val newZoom = (oldZoom + log2(zoomChange.toDouble())).coerceIn(2.0, 16.0)
                    val k = 2.0.pow(newZoom - oldZoom)
                    val gx = WebMercator.x(state.lon, oldZoom) + (centroid.x - w / 2)
                    val gy = WebMercator.y(state.lat, oldZoom) + (centroid.y - h / 2)
                    val nx = gx * k - (centroid.x - w / 2) - pan.x
                    val ny = gy * k - (centroid.y - h / 2) - pan.y
                    state.lon = WebMercator.lon(nx, newZoom)
                    state.lat = WebMercator.lat(ny, newZoom).coerceIn(-85.0, 85.0)
                    state.zoom = newZoom.toFloat()
                }
            }
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawTiles(images, layers, state.lat, state.lon, state.zoom.toDouble())
            drawMarker(
                start.lat, start.lon, state.lat, state.lon, state.zoom.toDouble(),
                markerLabel, measurer, density.density
            )
        }

        Column(
            Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapButton("＋", "Zoom in") { state.zoomIn() }
            MapButton("−", "Zoom out") { state.zoomOut() }
            MapButton("◎", "Recenter") { state.recenter(start) }
        }

        Text(
            "Tiles © Esri · Radar © RainViewer",
            Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .background(WxColors.Bg.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            fontSize = 9.sp,
            color = WxColors.Tx2
        )
    }
}

@Composable
private fun MapButton(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .background(WxColors.Card2.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
            .border(1.dp, WxColors.Line, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 16.sp, color = WxColors.Tx, fontWeight = FontWeight.Bold)
    }
}

private fun tileRequests(
    size: IntSize,
    lat: Double,
    lon: Double,
    zoom: Float,
    layers: List<MapLayer>
): List<String> {
    if (size.width == 0 || size.height == 0) return emptyList()
    val zInt = zoom.roundToInt().coerceIn(2, 16)
    val out = ArrayList<String>()
    for (layer in layers) {
        if (layer !is MapLayer.Tiles) continue
        val z = min(zInt, layer.maxNativeZoom)
        val scale = 2.0.pow((zoom - z).toDouble())
        val centerX = WebMercator.x(lon, z.toDouble())
        val centerY = WebMercator.y(lat, z.toDouble())
        val minX = floor((centerX - size.width / 2.0 / scale) / WebMercator.TILE).toInt()
        val maxX = floor((centerX + size.width / 2.0 / scale) / WebMercator.TILE).toInt()
        val minY = floor((centerY - size.height / 2.0 / scale) / WebMercator.TILE).toInt()
        val maxY = floor((centerY + size.height / 2.0 / scale) / WebMercator.TILE).toInt()
        val limit = 1 shl z
        if (maxX - minX > 40 || maxY - minY > 40) continue
        for (x in minX..maxX) {
            for (y in minY..maxY) {
                if (y < 0 || y >= limit) continue
                val wrapped = ((x % limit) + limit) % limit
                out.add(layer.url(z, wrapped, y))
            }
        }
    }
    return out
}

private fun DrawScope.drawTiles(
    images: Map<String, ImageBitmap>,
    layers: List<MapLayer>,
    lat: Double,
    lon: Double,
    zoom: Double
) {
    drawRect(WxColors.Bg)
    val zInt = zoom.roundToInt().coerceIn(2, 16)
    for (layer in layers) {
        when (layer) {
            is MapLayer.Tiles -> {
                val z = min(zInt, layer.maxNativeZoom)
                if (z < 0) continue
                val scale = 2.0.pow(zoom - z)
                val tileSize = WebMercator.TILE * scale
                val centerX = WebMercator.x(lon, z.toDouble())
                val centerY = WebMercator.y(lat, z.toDouble())
                val minX = floor((centerX - size.width / 2.0 / scale) / WebMercator.TILE).toInt()
                val maxX = floor((centerX + size.width / 2.0 / scale) / WebMercator.TILE).toInt()
                val minY = floor((centerY - size.height / 2.0 / scale) / WebMercator.TILE).toInt()
                val maxY = floor((centerY + size.height / 2.0 / scale) / WebMercator.TILE).toInt()
                val limit = 1 shl z
                if (maxX - minX > 40 || maxY - minY > 40) continue
                for (x in minX..maxX) {
                    for (y in minY..maxY) {
                        if (y < 0 || y >= limit) continue
                        val wrapped = ((x % limit) + limit) % limit
                        val image = images[layer.url(z, wrapped, y)] ?: continue
                        val sx = ((x * WebMercator.TILE - centerX) * scale + size.width / 2.0).toFloat()
                        val sy = ((y * WebMercator.TILE - centerY) * scale + size.height / 2.0).toFloat()
                        val ts = (tileSize + 1).roundToInt().coerceAtLeast(1)
                        drawImage(
                            image = image,
                            dstOffset = IntOffset(sx.roundToInt(), sy.roundToInt()),
                            dstSize = IntSize(ts, ts),
                            alpha = layer.opacity,
                            filterQuality = FilterQuality.Low
                        )
                    }
                }
            }

            is MapLayer.Patch -> {
                val nwX = WebMercator.x(layer.west, zoom)
                val nwY = WebMercator.y(layer.north, zoom)
                val seX = WebMercator.x(layer.east, zoom)
                val seY = WebMercator.y(layer.south, zoom)
                val cx = WebMercator.x(lon, zoom)
                val cy = WebMercator.y(lat, zoom)
                val left = (nwX - cx + size.width / 2.0).toFloat()
                val top = (nwY - cy + size.height / 2.0).toFloat()
                val w = (seX - nwX).toFloat().roundToInt().coerceAtLeast(1)
                val h = (seY - nwY).toFloat().roundToInt().coerceAtLeast(1)
                drawImage(
                    image = layer.bitmap,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(w, h),
                    alpha = layer.opacity,
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}

private fun DrawScope.drawMarker(
    lat: Double,
    lon: Double,
    centerLat: Double,
    centerLon: Double,
    zoom: Double,
    label: String,
    measurer: TextMeasurer,
    density: Float
) {
    val x = (WebMercator.x(lon, zoom) - WebMercator.x(centerLon, zoom) + size.width / 2.0).toFloat()
    val y = (WebMercator.y(lat, zoom) - WebMercator.y(centerLat, zoom) + size.height / 2.0).toFloat()
    val center = Offset(x, y)
    drawCircle(WxColors.Acc.copy(alpha = 0.22f), radius = 14f * density, center = center)
    drawCircle(WxColors.Acc, radius = 6f * density, center = center)
    drawCircle(WxColors.Acc, radius = 10f * density, center = center, style = Stroke(2f * density))

    if (label.isEmpty()) return
    val style = TextStyle(fontSize = 11.sp, color = WxColors.Tx, fontWeight = FontWeight.SemiBold)
    val text = measurer.measure(AnnotatedString(label), style, maxLines = 1)
    val padX = 6f * density
    val padY = 3f * density
    val boxW = text.size.width + padX * 2
    val boxH = text.size.height + padY * 2
    val boxX = (x - boxW / 2f).coerceIn(2f, (size.width - boxW - 2f).coerceAtLeast(2f))
    val boxY = (y - 22f * density - boxH).coerceAtLeast(2f)
    drawRoundRect(
        color = WxColors.Bg.copy(alpha = 0.88f),
        topLeft = Offset(boxX, boxY),
        size = androidx.compose.ui.geometry.Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
    )
    drawText(text, topLeft = Offset(boxX + padX, boxY + padY))
}
