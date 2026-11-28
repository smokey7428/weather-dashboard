package com.smokey7428.weatherdashboard.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/* Display-only helpers. Dates from Open-Meteo are wall-clock strings for the
 * location ("2026-11-28T14:00"), so they are formatted as-is rather than
 * converted into the phone's timezone. */
object Display {

    private val utc = TimeZone.getTimeZone("UTC")

    fun tempUnit(metric: Boolean) = if (metric) "°C" else "°F"

    fun windUnit(metric: Boolean) = if (metric) "km/h" else "mph"

    fun precipUnit(metric: Boolean) = if (metric) "mm" else "in"

    fun coord4(v: Double): String = String.format(Locale.US, "%.4f", v)

    fun dayLabel(iso: String): String {
        val d = parseIsoDate(iso) ?: return iso
        return SimpleDateFormat("EEE d MMM", Locale.getDefault()).apply { timeZone = utc }.format(d)
    }

    fun dayShort(iso: String): String {
        val d = parseIsoDate(iso) ?: return iso
        return SimpleDateFormat("d MMM", Locale.getDefault()).apply { timeZone = utc }.format(d)
    }

    fun weekday(iso: String): String {
        val d = parseIsoDate(iso) ?: return iso
        return SimpleDateFormat("EEE", Locale.getDefault()).apply { timeZone = utc }.format(d)
    }

    fun monthDay(iso: String): String {
        val d = parseIsoDate(iso) ?: return iso
        return SimpleDateFormat("d MMM", Locale.getDefault()).apply { timeZone = utc }.format(d)
    }

    fun parseIsoDate(iso: String): Date? = try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }
            .parse(iso.take(10))
    } catch (e: Exception) {
        null
    }

    fun isoFromMillis(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }.format(Date(millis))

    fun millisFromIso(iso: String): Long? = parseIsoDate(iso)?.time

    fun todayIso(): String = isoFromMillis(System.currentTimeMillis())

    fun yearsAgo(years: Int): String {
        val c = Calendar.getInstance(utc)
        c.add(Calendar.YEAR, -years)
        return isoFromMillis(c.timeInMillis)
    }

    fun clockNow(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

    fun radarTime(seconds: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(seconds * 1000L))
}
