package com.smokey7428.weatherdashboard

import com.smokey7428.weatherdashboard.data.Hosts
import com.smokey7428.weatherdashboard.data.Http
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class HttpTest {

    @Test
    fun theAllowListIsExactlyTheDocumentedSet() {
        assertEquals(
            setOf(
                "api.open-meteo.com",
                "air-quality-api.open-meteo.com",
                "geocoding-api.open-meteo.com",
                "archive-api.open-meteo.com",
                "api.rainviewer.com",
                "server.arcgisonline.com",
                "tilecache.rainviewer.com"
            ),
            Hosts.ALLOWED_HOSTS
        )
    }

    @Test
    fun refusesAHostThatIsNotOnTheList() {
        val http = Http()
        assertThrows(IOException::class.java) {
            http.get("https://example.com/steal")
        }
        assertThrows(IOException::class.java) {
            http.get("https://api.open-meteo.com.evil.example/steal")
        }
    }

    @Test
    fun refusesPlainHttp() {
        val http = Http()
        assertThrows(IOException::class.java) {
            http.get("http://api.open-meteo.com/v1/forecast")
        }
    }

    @Test
    fun everyHostIsAPlainHttpsNameWithoutWildcards() {
        for (host in Hosts.ALLOWED_HOSTS) {
            assertTrue(host, host.matches(Regex("[a-z0-9.-]+")))
            assertTrue(host, !host.contains("*"))
            assertTrue(host, host.contains("."))
        }
    }
}
