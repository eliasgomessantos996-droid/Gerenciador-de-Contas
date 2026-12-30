package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What a [shop] sold between one change and the next. */
@Immutable
data class Sale(
    val shop: Shop,
    /** The change that brought it, on the hour. */
    val at: Long,
    /** Rarest first. */
    val fruits: List<Fruit>,
    /** Names of the fruits that are newer than this version of the app. */
    val unknown: List<String> = emptyList(),
    /** False when there may have been others that nobody wrote down. */
    val isComplete: Boolean = true,
)

/** Somebody saw [fruit] leave the shops at the change of [until], without saying which of the two had it. */
data class Sighting(val fruit: Fruit, val until: Long)

/** One of the times that a fruit was on sale. */
@Immutable
data class SaleTime(
    /** The change that brought it. When the shop is not known, a time at which it was surely there. */
    val at: Long,
    /** Null when it was one of the two, and nobody knows which. */
    val shop: Shop?,
) {
    /** The change that took it away. */
    val until: Long get() = at + (shop ?: Shop.MIRAGE).cycleMs
}

/** The last time that a fruit was on sale, in each shop. */
@Immutable
data class LastTimes(
    val inShop: Map<Shop, SaleTime> = emptyMap(),
    /** When it was in one of the two and nobody knows which. Null unless that was after the times that are known. */
    val inEither: SaleTime? = null,
) {
    /** The one that ended last. */
    val latest: SaleTime? = (inShop.values + listOfNotNull(inEither)).maxByOrNull { it.until }
}

/**
 * Everything that is known about what the shops have sold. A [Sighting] does not say which shop it was, but the sales
 * that are known often give it away: what was not in one of them was in the other.
 */
@Immutable
class ShopHistory(sales: Collection<Sale> = emptyList(), sightings: Collection<Sighting> = emptyList()) {

    private val byShop: Map<Shop, List<Sale>>
    private val byFruit: Map<String, List<SaleTime>>

    init {
        val known = Shop.entries.associateWith { shop -> sales.filter { it.shop == shop }.associateByTo(mutableMapOf()) { it.at } }

        /** Null when nobody knows what the shop had. */
        fun had(shop: Shop, change: Long, fruit: Fruit): Boolean? = known.getValue(shop)[change]?.let { fruit in it.fruits }

        val found = mutableMapOf<Pair<Shop, Long>, List<Fruit>>()
        fun find(shop: Shop, change: Long, fruit: Fruit) = found.merge(shop to change, listOf(fruit), List<Fruit>::plus)

        val inEither = mutableListOf<Pair<Fruit, SaleTime>>()
        for ((fruit, until) in sightings.toSet()) {
            val normal = until - Shop.NORMAL.cycleMs
            val mirage = until - Shop.MIRAGE.cycleMs
            // Only every other change of the island comes with one of the normal shop.
            val inNormal = if (Shop.NORMAL.lastChange(until) == until) had(Shop.NORMAL, normal, fruit) else false
            val inMirage = had(Shop.MIRAGE, mirage, fruit)
            when {
                inNormal == true || inMirage == true -> Unit
                inNormal == null && inMirage == null -> inEither += fruit to SaleTime(mirage, shop = null)
                inMirage == null -> find(Shop.MIRAGE, mirage, fruit)
                inNormal == null -> find(Shop.NORMAL, normal, fruit)
            }
        }
        for ((place, fruits) in found) {
            val (shop, change) = place
            known.getValue(shop)[change] = Sale(shop, change, fruits.sortedWith(RarestFirst), isComplete = false)
        }

        byShop = known.mapValues { (_, all) -> all.values.sortedByDescending { it.at } }
        val times = byShop.values.flatten().flatMap { sale -> sale.fruits.map { it to SaleTime(sale.at, sale.shop) } } + inEither
        byFruit = times.groupBy({ (fruit, _) -> fruit.id }, { (_, time) -> time })
            .mapValues { (_, all) -> all.sortedWith(compareByDescending<SaleTime> { it.at }.thenBy(nullsLast()) { it.shop }) }
    }

    /** What [shop] sold, the latest first. */
    fun of(shop: Shop): List<Sale> = byShop.getValue(shop)

    /** Every time that [fruit] was on sale, the latest first. */
    fun times(fruit: Fruit): List<SaleTime> = byFruit[fruit.id].orEmpty()

    fun last(fruit: Fruit): LastTimes {
        val times = times(fruit)
        return LastTimes(
            inShop = buildMap { for (shop in Shop.entries) times.firstOrNull { it.shop == shop }?.let { put(shop, it) } },
            inEither = times.firstOrNull()?.takeIf { it.shop == null },
        )
    }

    val isEmpty: Boolean get() = byShop.values.all { it.isEmpty() }
}

/** The sales of one day, from midnight to midnight on the clock of the phone. */
@Immutable
data class SaleDay(val date: LocalDate, val sales: List<Sale>)

/** Keeps the order of the sales, which come with the latest first. */
fun List<Sale>.byDay(zone: ZoneId): List<SaleDay> =
    groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.map { (date, sales) -> SaleDay(date, sales) }
