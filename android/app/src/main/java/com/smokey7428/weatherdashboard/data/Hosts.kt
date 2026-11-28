package com.smokey7428.weatherdashboard.data

/* The complete set of upstream hosts this app may reach. Must stay in step with
 * the connect-src/img-src directives in index.html and with the service worker
 * predicates — tests/consistency.test.js fails if they drift apart. */
object Hosts {
    const val FORECAST = "api.open-meteo.com"
    const val AIR = "air-quality-api.open-meteo.com"
    const val GEOCODING = "geocoding-api.open-meteo.com"
    const val ARCHIVE = "archive-api.open-meteo.com"
    const val RADAR_API = "api.rainviewer.com"
    const val BASEMAP = "server.arcgisonline.com"
    const val RADAR_TILES = "tilecache.rainviewer.com"

    val ALLOWED_HOSTS = setOf(
        FORECAST,
        AIR,
        GEOCODING,
        ARCHIVE,
        RADAR_API,
        BASEMAP,
        RADAR_TILES
    )
}
