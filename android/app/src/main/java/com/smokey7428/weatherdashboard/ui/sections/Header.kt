package com.smokey7428.weatherdashboard.ui.sections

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.Favorites
import com.smokey7428.weatherdashboard.data.Geo
import com.smokey7428.weatherdashboard.data.SearchResult
import com.smokey7428.weatherdashboard.ui.CellShape
import com.smokey7428.weatherdashboard.ui.Display
import com.smokey7428.weatherdashboard.ui.SectionTitleStyle
import com.smokey7428.weatherdashboard.ui.Segmented
import com.smokey7428.weatherdashboard.ui.WxCard
import com.smokey7428.weatherdashboard.ui.WxColors
import com.smokey7428.weatherdashboard.vm.UiState

@Composable
fun WeatherHeader(
    state: UiState,
    onSearch: (String) -> Unit,
    onLocate: () -> Unit,
    onMetric: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submit() {
        if (query.isNotBlank()) {
            keyboard?.hide()
            onSearch(query)
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(WxColors.Bg2, RoundedCornerShape(14.dp))
            .border(1.dp, WxColors.Line, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(WxColors.Acc, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                "Weather Dashboard",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = WxColors.Tx,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Segmented(
                options = listOf("metric" to "°C", "imperial" to "°F"),
                selected = if (state.metric) "metric" else "imperial",
                onSelect = { onMetric(it == "metric") },
                modifier = Modifier.width(84.dp)
            )
            Spacer(Modifier.width(6.dp))
            HeaderButton("↻", "Refresh now", onRefresh)
            Spacer(Modifier.width(6.dp))
            HeaderButton("ⓘ", "About", onAbout)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .background(WxColors.Card, CellShape)
                    .border(1.dp, WxColors.Line, CellShape)
                    .padding(horizontal = 12.dp),
                textStyle = TextStyle(color = WxColors.Tx, fontSize = 15.sp),
                singleLine = true,
                cursorBrush = SolidColor(WxColors.Acc),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                "Search a city…  (Amsterdam, Tokyo, New York)",
                                color = WxColors.Tx2,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                }
            )
            Spacer(Modifier.width(6.dp))
            HeaderButton("🔍", "Search") { submit() }
            Spacer(Modifier.width(6.dp))
            HeaderButton("📍", "Use my location", onLocate)
        }
    }
}

@Composable
private fun HeaderButton(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .background(WxColors.Card2, CellShape)
            .border(1.dp, WxColors.Line, CellShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 16.sp, color = WxColors.Tx)
    }
}

@Composable
fun PlaceCard(
    state: UiState,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val place = state.place ?: return
    val forecast = state.forecast
    val saved = Favorites.contains(state.favorites, place)
    WxCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                place.name.ifBlank { "My location" },
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = WxColors.Tx,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(44.dp)
                    .clickable(onClick = onToggleFavorite)
                    .semantics {
                        contentDescription =
                            if (saved) "Remove from favourites" else "Save this place"
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (saved) "★" else "☆",
                    fontSize = 22.sp,
                    color = if (saved) WxColors.Warn else WxColors.Tx2
                )
            }
        }
        val sub = buildString {
            if (place.region.isNotBlank()) append(place.region).append(" · ")
            append(Display.coord4(place.lat)).append(", ").append(Display.coord4(place.lon))
            if (forecast != null) {
                if (forecast.timezone.isNotBlank()) append(" · ").append(forecast.timezone)
                forecast.elevation?.let { append(" · ").append(Geo.fmt(it, 0)).append(" m") }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(sub, fontSize = 12.sp, color = WxColors.Tx2)
    }
}

@Composable
fun SearchResultsCard(
    results: List<SearchResult>,
    onChoose: (SearchResult) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    WxCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SEARCH RESULTS", style = SectionTitleStyle, modifier = Modifier.weight(1f))
            Text(
                "✕",
                fontSize = 14.sp,
                color = WxColors.Tx2,
                modifier = Modifier
                    .clickable(onClick = onDismiss)
                    .semantics { contentDescription = "Dismiss search results" }
                    .padding(4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        results.forEach { r ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onChoose(r) }
                    .padding(vertical = 8.dp)
            ) {
                Text(r.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx)
                if (r.region.isNotBlank()) {
                    Text(r.region, fontSize = 12.sp, color = WxColors.Tx2)
                }
            }
        }
    }
}
