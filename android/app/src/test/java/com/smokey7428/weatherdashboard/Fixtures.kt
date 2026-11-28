package com.smokey7428.weatherdashboard

import org.json.JSONObject
import java.io.File

/* Test input shared by the JVM tests: the recorded API responses copied from
 * tests/fixtures by tools/export-android-assets.js, the city-lookup cases, and
 * the generated offline city data. */
object Fixtures {

    private fun fixtureIndex(): JSONObject {
        val stream = Fixtures::class.java.classLoader!!.getResourceAsStream("fixtures/index.json")
            ?: error("fixtures/index.json missing")
        return JSONObject(stream.bufferedReader().readText())
    }

    fun load(type: String): String {
        val name = fixtureIndex().getString(type)
        val stream = Fixtures::class.java.classLoader!!.getResourceAsStream("fixtures/$name")
            ?: error("fixture $name missing")
        return stream.bufferedReader().readText()
    }

    fun cityCases(): JSONObject {
        val stream = Fixtures::class.java.classLoader!!.getResourceAsStream("city-cases.json")
            ?: error("city-cases.json missing")
        return JSONObject(stream.bufferedReader().readText())
    }

    fun assetsDir(): File {
        val candidates = listOf("src/main/assets", "app/src/main/assets", "../app/src/main/assets")
        return candidates.map(::File).firstOrNull { File(it, "cities.txt").isFile }
            ?: error("could not find src/main/assets/cities.txt from ${File(".").absolutePath}")
    }
}
