package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Stock
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * The page of Vulcan, a bot made by fans, that shows what the shops are selling. It is the only address the app ever
 * connects to, and nothing about the user goes with the request.
 */
object StockPage {

    const val ADDRESS = "https://vulcanvalues.com/stock"

    private const val TIMEOUT_MS = 7_000

    /** Many times the size of the page. */
    private const val MAX_BYTES = 1_000_000

    @Throws(IOException::class)
    fun download(address: String = ADDRESS): String {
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

    /** Finds the shops in the [html]. One that no longer looks the way it did is left out. */
    fun parse(html: String): Map<Shop, Stock> = buildMap {
        for (shop in Shop.entries) stockOf(html, shop)?.let { put(shop, it) }
    }

    private fun stockOf(html: String, shop: Shop): Stock? {
        val title = when (shop) {
            Shop.NORMAL -> "id=\"board-normal\""
            Shop.MIRAGE -> "id=\"board-mirage\""
        }
        val board = html.substringAfter(title, "").substringBefore("</section>")
        val changedAt = changed.find(board)?.groupValues?.get(1)?.let(::readTime) ?: return null
        val tiles = tile.findAll(board).map { match -> find(match.groupValues[1]) to nameIn(match.groupValues[2]) }.toList()
        if (tiles.isEmpty()) return null
        return Stock(
            changedAt = changedAt,
            fruits = tiles.mapNotNull { (fruit, _) -> fruit }.distinct().sortedWith(RarestFirst),
            previous = previous.find(board)?.groupValues?.get(1).orEmpty()
                .split(",").mapNotNull { byName[it.trim().lowercase()] }.distinct().sortedWith(RarestFirst),
            unknown = tiles.filter { (fruit, _) -> fruit == null }.mapNotNull { (_, name) -> name }.distinct(),
        )
    }

    private val changed = Regex("""data-ago="([^"]+)"""")
    private val tile = Regex("""href="/values/([a-z0-9-]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val name = Regex("""class="tile-name"[^>]*>([^<]+)<""")
    private val previous = Regex("""class="prev"[^>]*>.*?</span>([^<]*)<""", RegexOption.DOT_MATCHES_ALL)

    private val byName = FruitCatalog.all.associateBy { it.name.lowercase() }

    /** The page writes the names of the fruits in its addresses the way the app writes its ids, but with hyphens. */
    private fun find(address: String): Fruit? = FruitCatalog.find(address.replace('-', '_'))

    /** Comes from outside and goes straight to the screen, so it can only be a short name. */
    private fun nameIn(tile: String): String? =
        name.find(tile)?.groupValues?.get(1)?.filter { it.isLetterOrDigit() || it in " -()" }?.trim()?.take(24)?.ifEmpty { null }

    private fun readTime(text: String): Long? = try {
        Instant.parse(text).toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }
}
