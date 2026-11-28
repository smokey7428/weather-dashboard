package com.smokey7428.weatherdashboard.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.smokey7428.weatherdashboard.data.Locator
import com.smokey7428.weatherdashboard.ui.map.TileStore
import com.smokey7428.weatherdashboard.ui.sections.AirAndSun
import com.smokey7428.weatherdashboard.ui.sections.ClimateCard
import com.smokey7428.weatherdashboard.ui.sections.CurrentAllCard
import com.smokey7428.weatherdashboard.ui.sections.CurrentCard
import com.smokey7428.weatherdashboard.ui.sections.DaysCard
import com.smokey7428.weatherdashboard.ui.sections.FavoritesCard
import com.smokey7428.weatherdashboard.ui.sections.Footer
import com.smokey7428.weatherdashboard.ui.sections.GlanceCard
import com.smokey7428.weatherdashboard.ui.sections.HistoryCard
import com.smokey7428.weatherdashboard.ui.sections.HourlyChartCard
import com.smokey7428.weatherdashboard.ui.sections.HourlyTableCard
import com.smokey7428.weatherdashboard.ui.sections.MapCard
import com.smokey7428.weatherdashboard.ui.sections.OutlookCard
import com.smokey7428.weatherdashboard.ui.sections.PlaceCard
import com.smokey7428.weatherdashboard.ui.sections.PrivacyCard
import com.smokey7428.weatherdashboard.ui.sections.SearchResultsCard
import com.smokey7428.weatherdashboard.ui.sections.WeatherHeader
import com.smokey7428.weatherdashboard.vm.WeatherViewModel
import kotlinx.coroutines.delay

@Composable
fun WeatherScreen(
    vm: WeatherViewModel,
    locator: Locator,
    tileStore: TileStore
) {
    val state by vm.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            vm.useCurrentLocation(locator)
        } else {
            vm.reportLocationError("Location permission denied")
        }
    }

    fun locate() {
        if (locator.hasPermission()) {
            vm.useCurrentLocation(locator)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshIfStale(REFRESH_AFTER_MS)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        vm.onPause()
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(REFRESH_AFTER_MS)
                vm.refresh()
            }
        }
    }

    if (state.aboutOpen) {
        AboutDialog { vm.setAboutOpen(false) }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(WxColors.Bg)
            .safeDrawingPadding()
    ) {
        val wide = maxWidth >= 720.dp
        val columns = if (wide) 3 else 2

        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                WeatherHeader(
                    state = state,
                    onSearch = vm::search,
                    onLocate = { locate() },
                    onMetric = vm::setMetric,
                    onRefresh = vm::refresh,
                    onAbout = { vm.setAboutOpen(true) },
                    modifier = Modifier
                        .widthIn(max = 1000.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 1000.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.searchResults.isNotEmpty()) {
                        item {
                            SearchResultsCard(
                                results = state.searchResults,
                                onChoose = vm::choose,
                                onDismiss = vm::dismissSearchResults
                            )
                        }
                    }
                    if (state.stale) {
                        item { OfflineBadge() }
                    }
                    item { PlaceCard(state, vm::toggleFavorite) }
                    if (state.favorites.isNotEmpty()) {
                        item {
                            FavoritesCard(
                                favorites = state.favorites,
                                onLoad = vm::load,
                                onRemove = vm::removeFavorite
                            )
                        }
                    }
                    item {
                        if (wide) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CurrentCard(state, columns, Modifier.weight(1f))
                                GlanceCard(state, columns, Modifier.weight(1f))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CurrentCard(state, columns)
                                GlanceCard(state, columns)
                            }
                        }
                    }
                    item { HourlyChartCard(state) }
                    item { DaysCard(state, if (wide) 4 else 2) }
                    item {
                        MapCard(
                            state = state,
                            store = tileStore,
                            onMode = vm::setMapMode,
                            onFrame = vm::setFrame,
                            onPlay = vm::togglePlay
                        )
                    }
                    item { OutlookCard(state, columns) }
                    item { ClimateCard(state, if (wide) 4 else 2) }
                    item { HistoryCard(state, vm::loadHistory, columns) }
                    item { AirAndSun(state, 2, wide) }
                    item { HourlyTableCard(state, vm::setSort) }
                    item { CurrentAllCard(state, if (wide) 3 else 1) }
                    item { PrivacyCard() }
                    item { Footer(onAbout = { vm.setAboutOpen(true) }) }
                }
            }
        }
    }
}

private const val REFRESH_AFTER_MS = 10 * 60 * 1000L
