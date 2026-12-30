package com.gerenciadordecontas

import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.Seen
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopHistory
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.Sighting
import com.gerenciadordecontas.domain.Stocks
import com.gerenciadordecontas.domain.parsePastSales
import java.io.File
import java.time.Instant
import kotlin.random.Random

/** What the normal shop sold in 2026, as the app brings it. */
val pastSales: List<Sale> by lazy { File("src/main/res/raw/stock_history.txt").useLines(block = ::parsePastSales) }

/**
 * What the app knows about the shops after some weeks on the phone: the real past of the normal shop, an invented one
 * for the island, what the site saw before that, also invented, and what is on sale in the [stocks].
 */
fun shopPast(now: Long, stocks: Stocks? = null): ShopPast {
    val before = pastSales.filter { it.at + Shop.NORMAL.cycleMs <= Shop.NORMAL.lastChange(now) }
    val times = before.flatMap { it.fruits }.groupingBy { it.id }.eachCount()
    val chance = FruitCatalog.rotating.associateWith { (times[it.id] ?: 0) * 1.5 / before.size }
    val luck = Random(31)
    val island = (1..WEEKS_ON_THE_PHONE * 7 * 12).map { back ->
        val fruits = chance.filter { (_, share) -> luck.nextDouble() < share }.keys.ifEmpty { setOf(FruitCatalog.find("blade")!!) }
        Sale(Shop.MIRAGE, Shop.MIRAGE.lastChange(now) - back * Shop.MIRAGE.cycleMs, fruits.sortedWith(RarestFirst))
    }
    val current = stocks?.shops.orEmpty().map { (shop, stock) -> Sale(shop, shop.changeSeenAt(stock.changedAt), stock.fruits, stock.unknown) }
    val venom = Sighting(FruitCatalog.find("venom")!!, Instant.parse("2026-10-31T14:00:00Z").toEpochMilli())
    return ShopPast(
        ShopHistory(before + island + current, listOf(venom)),
        times.mapValues { (_, count) -> Seen(until = null, mapOf(Shop.NORMAL to count, Shop.MIRAGE to count * 3)) },
    )
}

private const val WEEKS_ON_THE_PHONE = 4
