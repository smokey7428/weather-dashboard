package com.smokey7428.weatherdashboard.data

import com.smokey7428.weatherdashboard.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

/* The only way this app talks to the network.
 *
 * Three properties are enforced here rather than left to a convention:
 *   - HTTPS only, and only to a host in Hosts.ALLOWED_HOSTS. Redirects are
 *     refused outright, because a redirect is how an allow-listed host could
 *     hand the request to a host that is not on the list.
 *   - No Referer, no cookies, no query string beyond what the caller built.
 *   - A fixed, generic User-Agent. No device model, no build number that would
 *     make one install distinguishable from another. */
class Http(
    private val allowedHosts: Set<String> = Hosts.ALLOWED_HOSTS,
    private val userAgent: String = "WeatherDashboard/${BuildConfig.VERSION_NAME}"
) {

    fun get(url: String): String =
        String(requestBytes(url, "application/json"), Charsets.UTF_8)

    fun post(url: String, body: String): String =
        String(requestBytes(url, "application/x-www-form-urlencoded", "POST", body), Charsets.UTF_8)

    fun getBytes(url: String): ByteArray = requestBytes(url, "image/*")

    private fun requestBytes(
        url: String,
        accept: String,
        method: String = "GET",
        body: String? = null
    ): ByteArray {
        val uri = URI(url)
        if (uri.scheme != "https") throw IOException("refusing non-HTTPS request")
        val host = uri.host?.lowercase() ?: throw IOException("request has no host")
        if (host !in allowedHosts) throw IOException("host not allowed: $host")

        val conn = uri.toURL().openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.setRequestProperty("Accept", accept)
            conn.setRequestProperty("User-Agent", userAgent)

            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                conn.errorStream?.close()
                throw IOException("HTTP $code")
            }
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
    }
}
