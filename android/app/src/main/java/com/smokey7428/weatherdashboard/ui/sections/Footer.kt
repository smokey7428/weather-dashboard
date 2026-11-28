package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.ui.KeyValueList
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors

@Composable
fun PrivacyCard(modifier: Modifier = Modifier) {
    SectionCard("What leaves this device", modifier) {
        Text(
            "No accounts, no analytics, no advertising, no cookies, no tracking, and no " +
                "third-party SDKs. Coordinates are rounded to about 1 km before any weather " +
                "request, and no Referer header is sent. Place names are resolved on this " +
                "device from a bundled GeoNames list. The list below is the complete set of " +
                "servers this app can reach — the native request layer blocks every other " +
                "destination.",
            fontSize = 12.sp,
            color = WxColors.Tx2
        )
        Spacer(Modifier.height(10.dp))
        KeyValueList(
            listOf(
                "Place name lookup" to "On device — nothing sent",
                "Forecast & air quality" to "Open-Meteo · coordinates (~1 km)",
                "Historical & climate" to "Open-Meteo ERA5 · coordinates (~1 km)",
                "City search" to "Open-Meteo · only the text you type",
                "Rain radar" to "RainViewer · your IP and the viewed map area",
                "Basemap" to "Esri · your IP and the viewed map area"
            )
        )
    }
}

@Composable
fun Footer(onAbout: () -> Unit, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    fun open(url: String) {
        runCatching { uri.openUri(url) }
    }
    val sources = listOf(
        "Open-Meteo" to "https://open-meteo.com/",
        "RainViewer" to "https://www.rainviewer.com/api.html",
        "Esri" to "https://www.esri.com/",
        "GeoNames" to "https://www.geonames.org/"
    )

    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            "Weather & air quality: Open-Meteo (CC-BY 4.0) · Historical/climate: " +
                "Open-Meteo ERA5 · Observed radar: RainViewer · Basemap: Esri " +
                "(World Dark Gray Canvas) · Place names: GeoNames (CC-BY 4.0, bundled offline)",
            fontSize = 11.sp,
            color = WxColors.Tx2,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            sources.forEachIndexed { index, (label, url) ->
                if (index > 0) Text("  ·  ", fontSize = 11.sp, color = WxColors.Tx2)
                Text(
                    label,
                    fontSize = 11.sp,
                    color = WxColors.Acc,
                    modifier = Modifier.clickable { open(url) }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "About & privacy",
            fontSize = 12.sp,
            color = WxColors.Acc,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAbout)
                .padding(6.dp)
        )
    }
}
