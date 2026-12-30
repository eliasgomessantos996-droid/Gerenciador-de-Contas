package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** What the [item], bought with [robux] in the game, is worth in a trade: a permanent fruit or a game pass. */
@Immutable
data class RobuxDeal(val item: Tradable, val robux: Int, val value: Long) {
    /** How much each Robux buys. */
    val perRobux: Long get() = value / robux
}

/** Everything that can be bought with Robux and traded, from what yields the most to what yields the least. */
fun Map<String, FruitMark>.robuxDeals(): List<RobuxDeal> =
    (FruitCatalog.all + GamePassCatalog.all).mapNotNull { item ->
        val robux = item.robux ?: return@mapNotNull null
        val mark = this[item.id] ?: return@mapNotNull null
        val value = if (item is Fruit) mark.permanentValue else mark.value
        value?.takeIf { it > 0 }?.let { RobuxDeal(item, robux, it) }
    }.sortedByDescending { it.value.toDouble() / it.robux }
