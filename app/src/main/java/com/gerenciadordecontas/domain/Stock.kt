package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** What a [Shop] put on sale. */
@Immutable
data class Stock(
    /** When somebody saw it change, which can be some seconds away from the hour. */
    val changedAt: Long,
    /** Rarest first. */
    val fruits: List<Fruit>,
    /** What it had before that. */
    val previous: List<Fruit> = emptyList(),
    /** Names of the fruits that are newer than this version of the app. */
    val unknown: List<String> = emptyList(),
    /** The same, among the ones it had before. */
    val unknownPrevious: List<String> = emptyList(),
    /** The last time that the phone looked and the site still showed it. */
    val seenAt: Long = changedAt,
)

/**
 * How far what the site shows of a shop can be trusted, from the surest. The site only notices a change when the fruits are
 * others, so it says nothing when a shop brings the same again.
 */
enum class Freshness {

    /** It came with the last change. */
    NEW,

    /** The shop brought the same again: the site noticed the other one change, but not this one. */
    REPEATED,

    /**
     * The site noticed no change: either the shop brought the same again, or the site is late. Only the island can be in
     * this doubt, because it also changes whenever the normal shop does.
     */
    UNCHANGED,

    /** The site is late, and nobody knows what the shop has. */
    LATE,

    /** Nobody has looked since the change, or the site has not had the time to notice it. */
    UNKNOWN,
}

/** What the site has counted about a fruit since it began to watch the shops. */
@Immutable
data class Seen(
    /** When it left the shops; the site does not say which of the two had it. Null while it is there, or if it never was. */
    val until: Long?,
    /** How many times it came to each shop. */
    val times: Map<Shop, Int>,
)

/** What the shops had the last time somebody looked. */
@Immutable
data class Stocks(
    val readAt: Long,
    val shops: Map<Shop, Stock>,
    /** By the id of the fruit. Empty when the site no longer tells. */
    val seen: Map<String, Seen> = emptyMap(),
) {

    /** The last change of [shop] that the site noticed. */
    private fun lastNoticed(shop: Shop): Long? = shops[shop]?.let { shop.changeSeenAt(it.changedAt) }

    fun freshness(shop: Shop, now: Long): Freshness {
        val change = shop.lastChange(now)
        val noticed = lastNoticed(shop) ?: return Freshness.UNKNOWN
        val other = Shop.entries.first { it != shop }
        return when {
            noticed >= change -> Freshness.NEW
            shops.getValue(shop).seenAt < change + TIME_TO_NOTICE_MS -> Freshness.UNKNOWN
            // The same three times in a row, or both shops repeating at once, would be too much of a coincidence.
            noticed < change - shop.cycleMs -> Freshness.LATE
            (lastNoticed(other) ?: 0) >= change -> Freshness.REPEATED
            other.lastChange(now) >= change -> Freshness.LATE
            else -> Freshness.UNCHANGED
        }
    }

    /** What [shop] is selling at [now], or null if nobody knows for sure. */
    fun current(shop: Shop, now: Long): Stock? = shops[shop]?.takeIf { freshness(shop, now) <= Freshness.REPEATED }

    /** The same or, when the site noticed no change, what it goes on showing. */
    fun likely(shop: Shop, now: Long): Stock? = shops[shop]?.takeIf { freshness(shop, now) <= Freshness.UNCHANGED }

    /** What all the shops are selling at [now], as far as it is known for sure. */
    fun current(now: Long): Map<Shop, Stock> = buildMap { for (shop in Shop.entries) current(shop, now)?.let { put(shop, it) } }

    /** What [shop] had before what is on sale at [now], as far as it is known. Empty if it was the same. */
    fun previous(shop: Shop, now: Long): List<Fruit> = when (freshness(shop, now)) {
        Freshness.NEW -> shops.getValue(shop).previous
        Freshness.REPEATED, Freshness.UNCHANGED -> emptyList()
        Freshness.LATE, Freshness.UNKNOWN ->
            if (lastNoticed(shop) == shop.lastChange(now) - shop.cycleMs) shops.getValue(shop).fruits else emptyList()
    }

    fun isCurrent(now: Long): Boolean = Shop.entries.all { current(it, now) != null }

    companion object {
        /** The site looks at the game twice a minute, so by then it has had more than enough time to notice a change. */
        const val TIME_TO_NOTICE_MS = 150_000L
    }
}

/** The best thing on sale: a [fruit] that [isWished] by the user or, without one, the rarest. */
@Immutable
data class BestOnSale(val shop: Shop, val fruit: Fruit, val isWished: Boolean)

/** Null when there is nothing special. In both shops, it is the one of the normal shop that counts: that one is always there. */
fun Map<Shop, Stock>.best(wishes: Collection<Fruit>): BestOnSale? =
    flatMap { (shop, stock) -> stock.fruits.map { BestOnSale(shop, it, it in wishes) } }
        .filter { it.isWished || it.fruit.rarity >= Rarity.LEGENDARY }
        .minWithOrNull(compareByDescending<BestOnSale> { it.isWished }.thenBy(RarestFirst) { it.fruit }.thenBy { it.shop })

/** Where each fruit is on sale, as far as it is known. */
fun Map<Shop, Stock>.byFruit(): Map<Fruit, List<Shop>> =
    flatMap { (shop, stock) -> (stock.fruits + FruitCatalog.alwaysSold).map { it to shop } }.groupBy({ it.first }, { it.second })
