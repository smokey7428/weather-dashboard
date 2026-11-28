package com.smokey7428.weatherdashboard.data

/* "Is today warmer or colder than normal?" — ported from the web app, same
 * comparison and same trend definition, kept pure so it can be unit-tested
 * against the recorded archive responses. */
object ClimateCalc {

    const val NORMAL_START = 1991
    const val NORMAL_END = 2020

    fun mean(values: Iterable<Double?>): Double? {
        var sum = 0.0
        var n = 0
        for (v in values) {
            if (v != null && !v.isNaN()) {
                sum += v
                n++
            }
        }
        return if (n == 0) null else sum / n
    }

    fun compute(
        full: Series,
        normal: Series,
        forecastDaily: Series?,
        metric: Boolean,
        todayIso: String
    ): ClimateStats {
        val unit = full.unit("temperature_2m_mean") ?: if (metric) "°C" else "°F"
        val high = forecastDaily?.at("temperature_2m_max", 0)
        val low = forecastDaily?.at("temperature_2m_min", 0)
        val todayMean = if (high != null && low != null) (high + low) / 2.0 else null
        val mmdd = todayIso.substring(5, 10)

        val normalMeans = ArrayList<Double?>()
        for (i in normal.time.indices) {
            if (normal.time[i].substring(5, 10) == mmdd) {
                normalMeans.add(normal.at("temperature_2m_mean", i))
            }
        }
        val normalToday = mean(normalMeans)

        var warmestYear: Int? = null
        var warmestValue: Double? = null
        var coldestYear: Int? = null
        var coldestValue: Double? = null
        for (i in full.time.indices) {
            if (full.time[i].substring(5, 10) != mmdd) continue
            val v = full.at("temperature_2m_mean", i) ?: continue
            val year = full.time[i].substring(0, 4).toIntOrNull() ?: continue
            if (warmestValue == null || v > warmestValue) {
                warmestValue = v
                warmestYear = year
            }
            if (coldestValue == null || v < coldestValue) {
                coldestValue = v
                coldestYear = year
            }
        }

        val byYear = LinkedHashMap<Int, MutableList<Double?>>()
        for (i in full.time.indices) {
            val v = full.at("temperature_2m_mean", i) ?: continue
            val year = full.time[i].substring(0, 4).toIntOrNull() ?: continue
            byYear.getOrPut(year) { ArrayList() }.add(v)
        }
        val yearMeans = LinkedHashMap<Int, Double?>()
        for ((year, values) in byYear) yearMeans[year] = mean(values)
        val years = yearMeans.keys.sorted()
        val trend = if (years.size > 10) {
            val first = yearMeans[years.first()]
            val last = yearMeans[years.last()]
            if (first != null && last != null) last - first else null
        } else null

        return ClimateStats(
            units = unit,
            todayHigh = high,
            todayLow = low,
            todayMean = todayMean,
            normalToday = normalToday,
            warmestYear = warmestYear,
            warmestValue = warmestValue,
            coldestYear = coldestYear,
            coldestValue = coldestValue,
            yearMeans = yearMeans,
            years = years,
            trend = trend,
            monthDay = mmdd,
            normalLabel = "$NORMAL_START–$NORMAL_END"
        )
    }
}
