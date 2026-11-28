package com.smokey7428.weatherdashboard.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/* The website's palette, so the app and the site look like the same product. */
object WxColors {
    val Bg = Color(0xFF0B1220)
    val Bg2 = Color(0xFF111A2E)
    val Card = Color(0xFF151F36)
    val Card2 = Color(0xFF1B2843)
    val Line = Color(0xFF26344F)
    val Tx = Color(0xFFE8EEFC)
    val Tx2 = Color(0xFF9FB0CC)
    val Acc = Color(0xFF4DA3FF)
    val Acc2 = Color(0xFF38D39F)
    val Warn = Color(0xFFFFB454)
    val Hot = Color(0xFFFF7A59)
    val Violet = Color(0xFFA35BFF)
    val Err = Color(0xFFFF8080)
    val OnAccent = Color(0xFF04101F)
}

private val scheme = darkColorScheme(
    primary = WxColors.Acc,
    onPrimary = WxColors.OnAccent,
    secondary = WxColors.Acc2,
    onSecondary = WxColors.OnAccent,
    tertiary = WxColors.Warn,
    background = WxColors.Bg,
    onBackground = WxColors.Tx,
    surface = WxColors.Card,
    onSurface = WxColors.Tx,
    surfaceVariant = WxColors.Card2,
    onSurfaceVariant = WxColors.Tx2,
    outline = WxColors.Line,
    error = WxColors.Err,
    onError = WxColors.Bg
)

val SectionTitleStyle = TextStyle(
    fontSize = 12.sp,
    letterSpacing = 0.8.sp,
    fontWeight = FontWeight.SemiBold,
    color = WxColors.Tx2
)

@Composable
fun WeatherTheme(content: @Composable () -> Unit) {
    /* Dark only on purpose: the palette is the site's, and there is no light
     * variant that would still look like it. */
    MaterialTheme(colorScheme = scheme, content = content)
}
