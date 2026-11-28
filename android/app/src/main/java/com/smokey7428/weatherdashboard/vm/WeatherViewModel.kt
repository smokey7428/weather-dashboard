package com.smokey7428.weatherdashboard.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smokey7428.weatherdashboard.data.Cities
import com.smokey7428.weatherdashboard.data.Climate
import com.smokey7428.weatherdashboard.data.Forecast
import com.smokey7428.weatherdashboard.data.Favorites
import com.smokey7428.weatherdashboard.data.ForecastGrid
import com.smokey7428.weatherdashboard.data.HistoryView
import com.smokey7428.weatherdashboard.data.LatLon
import com.smokey7428.weatherdashboard.data.AirQuality
import com.smokey7428.weatherdashboard.data.Locator
import com.smokey7428.weatherdashboard.data.OpenMeteo
import com.smokey7428.weatherdashboard.data.PlaceRef
import com.smokey7428.weatherdashboard.data.RadarInfo
import com.smokey7428.weatherdashboard.data.SearchResult
import com.smokey7428.weatherdashboard.data.Store
import com.smokey7428.weatherdashboard.data.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MapMode { RADAR, FORECAST }

data class UiState(
    val place: PlaceRef? = null,
    val metric: Boolean = true,
    val forecast: Forecast? = null,
    val air: AirQuality? = null,
    val loading: Boolean = false,
    val status: String = "",
    val statusIsError: Boolean = false,
    val stale: Boolean = false,
    val climate: Climate? = null,
    val climateLoading: Boolean = false,
    val climateError: String? = null,
    val history: HistoryView? = null,
    val historyLoading: Boolean = false,
    val historyStatus: String = "",
    val radar: RadarInfo? = null,
    val radarError: String? = null,
    val grid: ForecastGrid? = null,
    val gridLoading: Boolean = false,
    val mapMode: MapMode = MapMode.RADAR,
    val frame: Int = 0,
    val playing: Boolean = false,
    val searchResults: List<SearchResult> = emptyList(),
    val searching: Boolean = false,
    val sortKey: String? = null,
    val sortAscending: Boolean = true,
    val favorites: List<PlaceRef> = emptyList(),
    val aboutOpen: Boolean = false
) {
    val frameCount: Int
        get() = when (mapMode) {
            MapMode.RADAR -> radar?.frames?.size ?: 0
            MapMode.FORECAST -> (grid?.maxFrame ?: 0) + 1
        }
}

class WeatherViewModel(
    private val repo: WeatherRepository,
    private val store: Store,
    private val cities: Cities
) : ViewModel() {

    private val _state = MutableStateFlow(UiState(metric = store.metric))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var climateJob: Job? = null
    private var historyJob: Job? = null
    private var gridJob: Job? = null
    private var playJob: Job? = null
    private var lastRefresh = 0L

    init {
        _state.update { it.copy(favorites = Favorites.decode(store.favoritesJson())) }
        val saved = store.savedPlace()
        if (saved != null) {
            load(saved)
        } else {
            load(FALLBACK)
        }
    }

    fun refresh() {
        val place = _state.value.place ?: return
        load(place)
    }

    fun refreshIfStale(maxAgeMs: Long) {
        if (_state.value.place == null) return
        /* `lastRefresh` is stamped when a load starts, so the ON_RESUME that
         * follows the first composition does not start a second, redundant load
         * on top of the one the ViewModel is already running. */
        if (System.currentTimeMillis() - lastRefresh > maxAgeMs) refresh()
    }

    fun load(place: PlaceRef) {
        loadJob?.cancel()
        climateJob?.cancel()
        historyJob?.cancel()
        gridJob?.cancel()
        stopPlayback()
        lastRefresh = System.currentTimeMillis()
        store.savePlace(place)
        _state.update {
            it.copy(
                place = place,
                loading = true,
                status = "Loading weather…",
                statusIsError = false,
                stale = false,
                searchResults = emptyList(),
                history = null,
                historyStatus = "",
                historyLoading = false,
                climate = null,
                climateError = null,
                climateLoading = false,
                grid = null,
                gridLoading = false,
                frame = 0
            )
        }
        loadJob = viewModelScope.launch {
            val metric = _state.value.metric
            try {
                /* Air quality must never take the screen down with it: it is
                 * optional, and an un-awaited failing child would crash the
                 * whole coroutine (and the app). */
                val airDeferred = async {
                    runCatching { repo.air(place.lat, place.lon) }.getOrNull()
                }
                val forecast = repo.forecast(place.lat, place.lon, metric)
                val air = airDeferred.await()
                val now = clockNow()
                val offsetHours = forecast.value.utcOffsetSeconds / 3600
                val offsetText = "UTC" + (if (offsetHours >= 0) "+" else "") + offsetHours
                val status = "Updated $now · ${forecast.value.timezone} ($offsetText)" +
                    if (forecast.fromCache) " · offline (saved data)" else ""
                _state.update {
                    it.copy(
                        forecast = forecast.value,
                        air = air,
                        loading = false,
                        stale = forecast.fromCache,
                        status = status,
                        statusIsError = false
                    )
                }
                loadClimate(place, metric, forecast.value.daily, forecast.value.utcOffsetSeconds)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        status = "Error: ${e.message ?: "could not load weather data"}",
                        statusIsError = true
                    )
                }
            }
            loadRadar()
        }
    }

    private fun loadClimate(
        place: PlaceRef,
        metric: Boolean,
        daily: com.smokey7428.weatherdashboard.data.Series,
        utcOffsetSeconds: Int
    ) {
        climateJob?.cancel()
        _state.update { it.copy(climateLoading = true, climateError = null) }
        climateJob = viewModelScope.launch {
            try {
                /* "Today" at the location, not at the phone — the forecast in
                 * daily[0] is the location's today. */
                val today = OpenMeteo.localNowIso(utcOffsetSeconds).take(10)
                val result = repo.climate(place.lat, place.lon, metric, daily, today)
                _state.update { it.copy(climate = result.value, climateLoading = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        climateLoading = false,
                        climateError = "Historical data unavailable for this location."
                    )
                }
            }
        }
    }

    private fun loadRadar() {
        viewModelScope.launch {
            try {
                val radar = repo.radar()
                val now = radar.frames.lastIndex.coerceAtLeast(0)
                _state.update { s ->
                    val keep = s.mapMode == MapMode.RADAR
                    s.copy(
                        radar = radar,
                        radarError = null,
                        frame = if (keep) now else s.frame
                    )
                }
                if (_state.value.mapMode == MapMode.FORECAST) loadGrid()
            } catch (e: Exception) {
                _state.update { it.copy(radarError = "Radar unavailable") }
            }
        }
    }

    fun setMetric(metric: Boolean) {
        if (_state.value.metric == metric) return
        store.metric = metric
        _state.update { it.copy(metric = metric) }
        refresh()
    }

    fun search(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        _state.update {
            it.copy(
                searching = true,
                status = "Searching…",
                statusIsError = false,
                searchResults = emptyList()
            )
        }
        viewModelScope.launch {
            try {
                val results = repo.search(q)
                if (results.isEmpty()) {
                    _state.update {
                        it.copy(
                            searching = false,
                            status = "No matches for “$q”.",
                            statusIsError = true
                        )
                    }
                } else if (results.size == 1) {
                    val r = results.first()
                    _state.update { it.copy(searching = false) }
                    load(PlaceRef(r.latitude, r.longitude, r.name, r.region))
                } else {
                    _state.update {
                        it.copy(
                            searching = false,
                            searchResults = results,
                            status = "${results.size} matches — choose one below."
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        searching = false,
                        status = "Search failed: ${e.message}",
                        statusIsError = true
                    )
                }
            }
        }
    }

    fun choose(result: SearchResult) {
        _state.update { it.copy(searchResults = emptyList()) }
        load(PlaceRef(result.latitude, result.longitude, result.name, result.region))
    }

    fun dismissSearchResults() {
        _state.update { it.copy(searchResults = emptyList()) }
    }

    fun useCurrentLocation(locator: Locator) {
        _state.update { it.copy(status = "Locating…", statusIsError = false) }
        viewModelScope.launch {
            try {
                val fix: LatLon = locator.current()
                val place = withContext(Dispatchers.IO) { cities.nearest(fix.lat, fix.lon) }
                val region = place?.let { listOf(it.region, it.country).filter(String::isNotBlank).joinToString(", ") }
                    ?: ""
                load(
                    PlaceRef(
                        lat = fix.lat,
                        lon = fix.lon,
                        name = place?.name ?: "My location",
                        region = region
                    )
                )
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        status = "Location error: ${e.message ?: "unavailable"}",
                        statusIsError = true
                    )
                }
            }
        }
    }

    /* ---- map ---- */

    fun setMapMode(mode: MapMode) {
        if (_state.value.mapMode == mode) return
        stopPlayback()
        _state.update {
            it.copy(
                mapMode = mode,
                frame = if (mode == MapMode.RADAR) (it.radar?.frames?.lastIndex ?: 0) else 0
            )
        }
        if (mode == MapMode.FORECAST) loadGrid()
    }

    fun setFrame(index: Int) {
        stopPlayback()
        val max = (_state.value.frameCount - 1).coerceAtLeast(0)
        _state.update { it.copy(frame = index.coerceIn(0, max)) }
    }

    fun togglePlay() {
        if (_state.value.playing) {
            stopPlayback()
            return
        }
        if (_state.value.frameCount == 0) return
        _state.update { it.copy(playing = true) }
        playJob = viewModelScope.launch {
            while (isActive) {
                delay(if (_state.value.mapMode == MapMode.RADAR) 800 else 900)
                stepFrame()
            }
        }
    }

    private fun stepFrame() {
        val s = _state.value
        if (s.frameCount == 0) return
        _state.update { it.copy(frame = (it.frame + 1) % it.frameCount) }
    }

    fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        if (_state.value.playing) _state.update { it.copy(playing = false) }
    }

    private fun loadGrid() {
        val forecast = _state.value.forecast ?: return
        if (_state.value.grid != null || gridJob?.isActive == true) return
        val place = _state.value.place ?: return
        _state.update { it.copy(gridLoading = true) }
        gridJob = viewModelScope.launch {
            try {
                val grid = repo.grid(place.lat, place.lon, forecast.utcOffsetSeconds)
                _state.update {
                    it.copy(grid = grid, gridLoading = false, frame = 0)
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        gridLoading = false,
                        status = "Forecast grid failed: ${e.message}",
                        statusIsError = true
                    )
                }
            }
        }
    }

    /* ---- history ---- */

    fun loadHistory(from: String, to: String) {
        val place = _state.value.place ?: return
        if (from.isBlank()) {
            _state.update { it.copy(historyStatus = "Pick a start date.") }
            return
        }
        if (from > to) {
            _state.update { it.copy(historyStatus = "The start date is after the end date.") }
            return
        }
        historyJob?.cancel()
        _state.update {
            it.copy(
                historyLoading = true,
                historyStatus = "Loading historical data…",
                history = null
            )
        }
        historyJob = viewModelScope.launch {
            try {
                val data = repo.history(place.lat, place.lon, from, to, _state.value.metric)
                _state.update {
                    it.copy(
                        historyLoading = false,
                        history = HistoryView(from, to, data.daily),
                        historyStatus = "Historical data from $from" +
                            (if (to != from) " to $to" else "") + "."
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        historyLoading = false,
                        historyStatus = "Could not load history: ${e.message}. No data for that period " +
                            "(ERA5 archive may lag a few days)."
                    )
                }
            }
        }
    }

    fun setSort(key: String) {
        _state.update {
            if (it.sortKey == key) it.copy(sortAscending = !it.sortAscending)
            else it.copy(sortKey = key, sortAscending = true)
        }
    }

    fun toggleFavorite() {
        val state = _state.value
        val place = state.place ?: return
        val existing = Favorites.contains(state.favorites, place)
        val next = when {
            existing -> state.favorites.filterNot { Favorites.samePlace(it, place) }
            state.favorites.size >= Favorites.MAX -> {
                _state.update {
                    it.copy(
                        status = "Favourites are limited to ${Favorites.MAX} places.",
                        statusIsError = true
                    )
                }
                return
            }
            else -> state.favorites + PlaceRef(
                lat = place.lat,
                lon = place.lon,
                name = place.name.ifBlank { "My location" },
                region = place.region
            )
        }
        persistFavorites(next)
    }

    fun removeFavorite(place: PlaceRef) {
        persistFavorites(_state.value.favorites.filterNot { Favorites.samePlace(it, place) })
    }

    private fun persistFavorites(next: List<PlaceRef>) {
        store.saveFavoritesJson(Favorites.encode(next))
        _state.update { it.copy(favorites = next) }
    }

    fun setAboutOpen(open: Boolean) {
        _state.update { it.copy(aboutOpen = open) }
    }

    fun reportLocationError(message: String) {
        _state.update { it.copy(status = "Location error: $message", statusIsError = true) }
    }

    fun onPause() {
        stopPlayback()
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
    }

    private fun clockNow(): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    companion object {
        val FALLBACK = PlaceRef(52.3676, 4.9041, "Amsterdam", "North Holland, Netherlands")
    }
}
