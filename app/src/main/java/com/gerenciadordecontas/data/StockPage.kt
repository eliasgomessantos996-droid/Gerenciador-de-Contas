package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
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
