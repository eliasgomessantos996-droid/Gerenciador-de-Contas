package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Seen
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Stock
import java.time.Instant
import java.time.format.DateTimeParseException

/** The page of [VulcanSite] that shows what the shops are selling. */
object StockPage {

    const val ADDRESS = VulcanSite.ADDRESS + "/stock"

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
        val changedAt = timeIn(board) ?: return null
        val tiles = tile.findAll(board).map { match -> find(match.groupValues[1]) to nameIn(match.groupValues[2]) }.toList()
        if (tiles.isEmpty()) return null
        val before = previous.find(board)?.groupValues?.get(1).orEmpty().split(",").map { FruitCatalog.named(it) to it.asName() }
            .takeIf { names -> names.any { (fruit, _) -> fruit != null } }.orEmpty() // Otherwise it may be saying that there is none.
        return Stock(
            changedAt = changedAt,
            fruits = tiles.known(),
            previous = before.known(),
            unknown = tiles.unknown(),
            unknownPrevious = before.unknown(),
        )
    }

    private fun List<Pair<Fruit?, String?>>.known(): List<Fruit> = mapNotNull { (fruit, _) -> fruit }.distinct().sortedWith(RarestFirst)

    private fun List<Pair<Fruit?, String?>>.unknown(): List<String> = mapNotNull { (fruit, name) -> name.takeIf { fruit == null } }.distinct()

    /** When each fruit was last there and how many times it came, by the id of the fruit, as far as the [html] still tells. */
    fun seen(html: String): Map<String, Seen> = buildMap {
        for (match in card.findAll(html.substringAfter("class=\"lastseen", "").substringBefore("</section>"))) {
            val (address, content) = match.destructured
            val fruit = find(address) ?: continue
            val counts = count.findAll(content).associate { it.groupValues[2] to it.groupValues[1].replace(",", "").toIntOrNull() }
            val times = buildMap {
                counts["Normal"]?.let { put(Shop.NORMAL, it) }
                counts["Mirage"]?.let { put(Shop.MIRAGE, it) }
            }
            put(fruit.id, Seen(until = timeIn(content), times = times))
        }
    }

    private val time = Regex("""data-ago="([^"]+)"""")
    private val tile = Regex("""href="/values/([a-z0-9-]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val name = Regex("""class="tile-name"[^>]*>([^<]+)<""")
    private val previous = Regex("""class="prev"[^>]*>.*?</span>([^<]*)<""", RegexOption.DOT_MATCHES_ALL)
    private val card = Regex("""class="seen-card[^"]*" href="/values/([a-z0-9-]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val count = Regex("""<strong>([\d,]+)</strong>\s*<small>([^<]+)</small>""")

    /** The page writes the names of the fruits in its addresses the way the app writes its ids, but with hyphens. */
    private fun find(address: String): Fruit? = FruitCatalog.find(address.replace('-', '_'))

    private fun nameIn(tile: String): String? = name.find(tile)?.groupValues?.get(1)?.asName()

    /** Comes from outside and goes straight to the screen, so it can only be a short name. */
    private fun String.asName(): String? = filter { it.isLetterOrDigit() || it in " -()" }.trim().take(24).ifEmpty { null }

    /** The first one in the [html]. */
    private fun timeIn(html: String): Long? = try {
        time.find(html)?.let { Instant.parse(it.groupValues[1]).toEpochMilli() }
    } catch (_: DateTimeParseException) {
        null
    }
}
