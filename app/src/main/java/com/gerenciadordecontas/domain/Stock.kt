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
)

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

    /** What [shop] is selling at [now], or null if it has changed since it was read. */
    fun current(shop: Shop, now: Long): Stock? = shops[shop]?.takeIf { shop.changeSeenAt(it.changedAt) >= shop.lastChange(now) }

    /** What [shop] had before what is on sale at [now], as far as it is known. */
    fun previous(shop: Shop, now: Long): List<Fruit> =
        current(shop, now)?.previous ?: shops[shop]?.takeIf { shop.changeSeenAt(it.changedAt) == shop.lastChange(now) - shop.cycleMs }?.fruits.orEmpty()

    fun isCurrent(now: Long): Boolean = Shop.entries.all { current(it, now) != null }
}
