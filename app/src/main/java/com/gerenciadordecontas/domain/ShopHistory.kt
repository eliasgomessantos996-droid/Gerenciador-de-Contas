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

    /** The changes of which everything is known, in the order they came. */
    private val changes: Map<Shop, LongArray>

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
        changes = byShop.mapValues { (_, all) -> all.filter { it.isComplete }.map { it.at }.toLongArray().apply { sort() } }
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

    /**
     * Every time that [fruit] stayed away from [shop] and came back, the latest first. Leaves out those with many changes
     * that nobody wrote down, because it may have come in one of them.
     */
    fun waits(fruit: Fruit, shop: Shop): List<Wait> =
        times(fruit).filter { it.shop == shop }.zipWithNext { later, earlier -> Wait(fruit, shop, earlier.until, later.at) }
            .filter { it.lengthMs > 0 && isWellKnown(shop, it.from, it.until) }

    private fun isWellKnown(shop: Shop, from: Long, until: Long): Boolean {
        val changes = changes.getValue(shop)
        fun before(time: Long) = changes.binarySearch(time).let { if (it < 0) -it - 1 else it }
        return before(until) - before(from) >= (until - from) / shop.cycleMs * WELL_KNOWN
    }

    val isEmpty: Boolean get() = byShop.values.all { it.isEmpty() }

    private companion object {
        /** The share of the changes that have to be known. */
        const val WELL_KNOWN = 0.9
    }
}

/** How long a [fruit] stayed away from a [shop]: from the change that took it away to the one that brought it back. */
@Immutable
data class Wait(val fruit: Fruit, val shop: Shop, val from: Long, val until: Long) {
    val lengthMs: Long get() = until - from
}

/** The [sales] of one day, from midnight to midnight on the clock of the phone. */
@Immutable
data class SaleDay(
    val date: LocalDate,
    val sales: List<Sale>,
    /** The changes of that day of which nothing is known, in the order they came. */
    val missing: List<Long> = emptyList(),
)

/** The day in which [time] falls on a clock in [zone]. */
fun dateOf(time: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

/** Keeps the order of the sales, which come with the latest first. */
fun List<Sale>.byDay(zone: ZoneId): List<SaleDay> = groupBy { dateOf(it.at, zone) }.map { (date, sales) -> SaleDay(date, sales) }

/**
 * Everything that [shop] has sold until [now], day by day, the latest first. Leaves out the days without a single sale
 * that is known. What is on sale right now does not count as missing, because it can still be read.
 */
fun ShopHistory.days(shop: Shop, now: Long, zone: ZoneId): List<SaleDay> {
    val sales = of(shop).ifEmpty { return emptyList() }
    val known = sales.mapTo(mutableSetOf()) { it.at }
    val missing = generateSequence(shop.lastChange(now) - shop.cycleMs) { it - shop.cycleMs }
        .takeWhile { it > sales.last().at }
        .filterNot { it in known }
        .groupBy { dateOf(it, zone) }
    return sales.byDay(zone).map { it.copy(missing = missing[it.date].orEmpty().sorted()) }
}
