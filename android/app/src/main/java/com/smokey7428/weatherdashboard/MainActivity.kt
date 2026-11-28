package com.smokey7428.weatherdashboard

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.smokey7428.weatherdashboard.data.Cities
import com.smokey7428.weatherdashboard.data.Http
import com.smokey7428.weatherdashboard.data.Locator
import com.smokey7428.weatherdashboard.data.Store
import com.smokey7428.weatherdashboard.data.WeatherRepository
import com.smokey7428.weatherdashboard.ui.WeatherScreen
import com.smokey7428.weatherdashboard.ui.WeatherTheme
import com.smokey7428.weatherdashboard.ui.map.TileStore
import com.smokey7428.weatherdashboard.vm.WeatherViewModel

/* A native app, not a WebView shell. Everything the website draws with HTML,
 * Leaflet and Chart.js is drawn here with Compose, and every request goes
 * through Http, which owns the host allow-list. There is no analytics, no
 * advertising and no crash reporting. */
class MainActivity : ComponentActivity() {

    private val http by lazy { Http() }
    private lateinit var locator: Locator
    private lateinit var tileStore: TileStore

    private val viewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                val store = Store(applicationContext)
                WeatherViewModel(
                    repo = WeatherRepository(http, store),
                    store = store,
                    cities = Cities.fromAssets(applicationContext.assets)
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        /* Android 15 targets are edge-to-edge whether or not the app asks for
         * it, so opt in explicitly. The app is always dark, so the system bars
         * always need light icons. */
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        locator = Locator(this)
        tileStore = TileStore(this, http)

        setContent {
            WeatherTheme {
                WeatherScreen(
                    vm = viewModel,
                    locator = locator,
                    tileStore = tileStore
                )
            }
        }
    }
}
