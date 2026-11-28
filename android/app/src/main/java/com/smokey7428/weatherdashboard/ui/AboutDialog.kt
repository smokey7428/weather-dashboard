package com.smokey7428.weatherdashboard.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.BuildConfig

/* The website hides the "vibe coded" notice once the app is installed, and this
 * APK is an installed app. Keeping it out of the main screen is therefore
 * deliberate; it lives here so it is still one tap away rather than deleted. */
@Composable
fun AboutDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = onClose) { Text("Close") }
        },
        title = { Text("About Weather Dashboard") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (native Android app)",
                    fontSize = 12.sp,
                    color = WxColors.Tx2
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "⚠ Vibe coded — install and use at your own risk",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = WxColors.Warn
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "This app was vibe coded: written by an AI coding agent from plain-English " +
                        "prompts, steered and reviewed by one person. It has had no professional " +
                        "security audit, no penetration test, and no review by anyone other than " +
                        "its author.",
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "We have genuinely tried to make it private and safe, and the " +
                        "\"What leaves this device\" card describes exactly how. But trying to " +
                        "be safe is not proof of being safe. There is no warranty of any kind. " +
                        "If you need weather you can rely on, use a service with a company " +
                        "behind it.",
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(14.dp))
                Text("Data", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = WxColors.Tx2)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Weather and air quality from Open-Meteo (CC-BY 4.0). Historical weather " +
                        "and the climate comparison use the Open-Meteo ERA5 archive. Radar tiles " +
                        "from RainViewer; the basemap is Esri World Dark Gray Canvas. Place names " +
                        "come from GeoNames (CC-BY 4.0) and are bundled with the app, so naming " +
                        "your location never contacts a server.",
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "There is no analytics, no advertising, no crash reporting and no account. " +
                        "The app asks for internet access and location, and for nothing else.",
                    fontSize = 12.sp
                )
            }
        }
    )
}
