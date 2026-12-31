package com.gerenciadordecontas.data

import android.database.sqlite.SQLiteException
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopHistory
import com.gerenciadordecontas.domain.Sighting
import com.gerenciadordecontas.domain.Stocks
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/** What the shops have sold: what this phone wrote down and, from before that, the past that comes with the app. */
class HistoryRepository(
    private val dao: HistoryDao,
    loadPast: () -> List<Sale>,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val past by lazy(loadPast)

    val history: Flow<ShopHistory> = combine(dao.observeSales(), dao.observeSightings()) { sales, sightings ->
        ShopHistory(
            // What the phone saw goes last, because it is what counts when both know what a shop had.
            sales = past + sales.map { it.toSale() },
            sightings = sightings.mapNotNull { sighting -> FruitCatalog.find(sighting.fruitId)?.let { Sighting(it, sighting.until) } },
        )
    }.flowOn(dispatcher)

    /** Writes down what has just been read. */
    suspend fun record(stocks: Stocks) {
        val now = mutableListOf<SaleEntity>()
        val before = mutableListOf<SaleEntity>()
        for ((shop, stock) in stocks.shops) {
            val change = shop.changeSeenAt(stock.changedAt)
            now += SaleEntity(shop, change, write(stock.fruits, stock.unknown))
            // The site says nothing about a change that brought the same again.
            if (stocks.freshness(shop, stocks.readAt) == Freshness.REPEATED) {
                now += SaleEntity(shop, shop.lastChange(stocks.readAt), write(stock.fruits, stock.unknown))
            }
            // Seen late, because the site was down or because the game changed the shop at a strange time, there is no way
            // to know when what came before was on sale.
            val isOnTime = stock.changedAt < change + LATE_MS
            val hadSomething = stock.previous.isNotEmpty() || stock.unknownPrevious.isNotEmpty()
            if (isOnTime && hadSomething) before += SaleEntity(shop, change - shop.cycleMs, write(stock.previous, stock.unknownPrevious))
        }
        val sightings = stocks.seen.mapNotNull { (fruitId, seen) -> seen.until?.let { SightingEntity(fruitId, nearestChange(it)) } }
        try {
            dao.record(now.filter { it.fruits.isNotEmpty() }, before, sightings)
        } catch (_: SQLiteException) {
            // Probably no space left on the phone. The history gets a hole, but the shops go on working.
        }
    }

    /** At every change of the normal shop there is also one of the island, so this covers both. */
    private fun nearestChange(time: Long): Long =
        Shop.MIRAGE.lastChange(time).let { last -> listOf(last, last + Shop.MIRAGE.cycleMs).minBy { abs(it - time) } }

    private fun write(fruits: List<Fruit>, unknown: List<String>) = (fruits.map { it.id } + unknown).joinToString(",")

    private fun SaleEntity.toSale(): Sale {
        val (known, unknown) = list.map { it to (FruitCatalog.find(it) ?: FruitCatalog.named(it)) }.partition { (_, fruit) -> fruit != null }
        return Sale(shop, at, known.mapNotNull { (_, fruit) -> fruit }.distinct().sortedWith(RarestFirst), unknown.map { (name, _) -> name })
    }

    private companion object {
        const val LATE_MS = 10 * 60_000L
    }
}
