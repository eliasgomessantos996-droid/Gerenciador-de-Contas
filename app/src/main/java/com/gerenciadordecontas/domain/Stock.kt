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
)

/** What the shops had the last time somebody looked. */
@Immutable
data class Stocks(val readAt: Long, val shops: Map<Shop, Stock>) {

    /** What [shop] is selling at [now], or null if it has changed since it was read. */
    fun current(shop: Shop, now: Long): Stock? = shops[shop]?.takeIf { it.changedAt >= shop.lastChange(now) - EARLY_MS }

    /** What [shop] had before what is on sale at [now], as far as it is known. */
    fun previous(shop: Shop, now: Long): List<Fruit> =
        current(shop, now)?.previous ?: shops[shop]?.takeIf { it.changedAt >= shop.lastChange(now) - shop.cycleMs - EARLY_MS }?.fruits.orEmpty()

    fun isCurrent(now: Long): Boolean = Shop.entries.all { current(it, now) != null }

    private companion object {
        /** The change is noticed some seconds before the hour, and the clock of the phone may be a little off. */
        const val EARLY_MS = 5 * 60 * 1000L
    }
}
