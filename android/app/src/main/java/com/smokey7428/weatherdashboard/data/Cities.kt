package com.smokey7428.weatherdashboard.data

import android.content.res.AssetManager
import java.io.File
import java.io.InputStream
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/* On-device nearest-place lookup. The data is the same GeoNames cities15000
 * set the website bundles, exported to plain text by
 * tools/export-android-assets.mjs; no reverse-geocoding service is contacted,
 * so the coordinates never leave the device for this step.
 *
 * The scoring is the web app's, including the metro radius that stops a
 * downtown neighbourhood from outranking the city it belongs to. */
class Cities(
    private val openCities: () -> InputStream,
    private val openCountries: () -> InputStream,
    private val openRegions: () -> InputStream
) {

    @Volatile
    private var cache: Data? = null

    class Place(
        val name: String,
        val region: String,
        val country: String,
        val lat: Double,
        val lon: Double,
        val distanceKm: Double
    )

    fun nearest(lat: Double, lon: Double): Place? {
        val d = data()
        var k = Math.cos(Math.toRadians(lat))
        if (k < 0.01) k = 0.01
        var best = -1
        var bestScore = Double.MAX_VALUE
        var bestKm = 0.0
        for (i in d.lat.indices) {
            val dy = d.lat[i] - lat
            val dx = (d.lon[i] - lon) * k
            val km = sqrt(dx * dx + dy * dy) * 111.32
            var eff = km
            val pop = d.pop[i]
            if (pop >= METRO_MIN_POP) {
                val rad = METRO_COEF * (log10(pop.toDouble()) - 5.7) / 1.3
                if (rad > 0) eff = max(0.0, km - rad)
            }
            val score = eff - POP_WEIGHT * log10(max(pop, 1).toDouble()) +
                (if (d.hood[i]) HOOD_PENALTY else 0.0)
            if (score < bestScore) {
                bestScore = score
                best = i
                bestKm = km
            }
        }
        if (best < 0) return null
        val ri = d.regionIndex[best]
        val ci = d.countryIndex[best]
        return Place(
            name = d.names[best],
            region = if (ri in d.regionNames.indices) d.regionNames[ri] else "",
            country = if (ci in d.countryNames.indices) d.countryNames[ci] else "",
            lat = d.lat[best],
            lon = d.lon[best],
            distanceKm = bestKm
        )
    }

    val count: Int get() = data().lat.size

    private fun data(): Data {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val loaded = load()
            cache = loaded
            return loaded
        }
    }

    private fun load(): Data {
        val countryNames = ArrayList<String>()
        val countryLookup = HashMap<String, Int>()
        openCountries().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEach
                val code = line.substring(0, tab)
                if (!countryLookup.containsKey(code)) {
                    countryLookup[code] = countryNames.size
                    countryNames.add(line.substring(tab + 1))
                }
            }
        }
        val regionNames = ArrayList<String>()
        val regionLookup = HashMap<String, Int>()
        openRegions().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEach
                val key = line.substring(0, tab)
                if (!regionLookup.containsKey(key)) {
                    regionLookup[key] = regionNames.size
                    regionNames.add(line.substring(tab + 1))
                }
            }
        }

        val names = ArrayList<String>(35000)
        val lat = ArrayList<Double>(35000)
        val lon = ArrayList<Double>(35000)
        val pop = ArrayList<Int>(35000)
        val hood = ArrayList<Boolean>(35000)
        val countryIndex = ArrayList<Int>(35000)
        val regionIndex = ArrayList<Int>(35000)

        openCities().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                val f = line.split('|')
                if (f.size < 7) return@forEach
                val la = (f[4].toIntOrNull(36) ?: return@forEach).let { (it - LAT_OFFSET) / LAT_SCALE }
                val lo = (f[5].toIntOrNull(36) ?: return@forEach).let { (it - LON_OFFSET) / LAT_SCALE }
                val p = f[3].toIntOrNull(36) ?: 0
                val cc = f[1]
                names.add(f[0])
                lat.add(la)
                lon.add(lo)
                pop.add(p)
                hood.add(f[6] == "1")
                countryIndex.add(countryLookup[cc] ?: -1)
                val a1 = f[2]
                regionIndex.add(if (a1.isEmpty()) -1 else regionLookup["$cc.$a1"] ?: -1)
            }
        }
        if (names.size < 1000) {
            throw IllegalStateException("city list looks truncated (${names.size} places)")
        }
        return Data(
            names.toTypedArray(),
            lat.toDoubleArray(),
            lon.toDoubleArray(),
            pop.toIntArray(),
            hood.toBooleanArray(),
            countryIndex.toIntArray(),
            regionIndex.toIntArray(),
            countryNames.toTypedArray(),
            regionNames.toTypedArray()
        )
    }

    private class Data(
        val names: Array<String>,
        val lat: DoubleArray,
        val lon: DoubleArray,
        val pop: IntArray,
        val hood: BooleanArray,
        val countryIndex: IntArray,
        val regionIndex: IntArray,
        val countryNames: Array<String>,
        val regionNames: Array<String>
    )

    companion object {
        private const val LAT_OFFSET = 90000
        private const val LON_OFFSET = 180000
        private const val LAT_SCALE = 10000.0
        private const val METRO_MIN_POP = 500_000
        private const val METRO_COEF = 6.0
        private const val POP_WEIGHT = 2.0
        private const val HOOD_PENALTY = 6.0

        fun fromAssets(assets: AssetManager): Cities = Cities(
            { assets.open("cities.txt") },
            { assets.open("countries.tsv") },
            { assets.open("regions.tsv") }
        )

        fun fromDirectory(dir: File): Cities = Cities(
            { File(dir, "cities.txt").inputStream() },
            { File(dir, "countries.tsv").inputStream() },
            { File(dir, "regions.tsv").inputStream() }
        )
    }
}
