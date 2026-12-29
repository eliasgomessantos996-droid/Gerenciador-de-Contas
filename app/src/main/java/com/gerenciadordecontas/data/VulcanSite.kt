package com.gerenciadordecontas.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The site of Vulcan, a bot made by fans. It is the only one the app ever connects to, and nothing about the user goes
 * with the request.
 */
object VulcanSite {

    const val ADDRESS = "https://vulcanvalues.com"

    private const val TIMEOUT_MS = 7_000

    /** A few times the size of the largest page. */
    private const val MAX_BYTES = 1_000_000

    @Throws(IOException::class)
    fun download(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            // The one that Android sends by itself says which phone this is.
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            connection.setRequestProperty("Accept", "text/html")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val content = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    content.write(buffer, 0, count)
                    if (content.size() > MAX_BYTES) throw IOException("The page is too big")
                }
            }
            return content.toString("UTF-8")
        } finally {
            connection.disconnect()
        }
    }
}

/** Why the last attempt to read a page gave nothing. */
enum class SiteProblem {
    /** No internet, or the site is down. */
    NO_ANSWER,

    /** The site answered with something else, probably because it has a new design. */
    NOT_UNDERSTOOD,
}
