package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** What a fruit or a game pass is worth in a trade, and whether the user is looking for the fruit. */
@Immutable
data class FruitMark(
    /** The value that the user typed or, without one, the one of the [ValueList]. */
    val value: Long? = null,
    /** The same for the permanent version of the fruit. */
    val permanentValue: Long? = null,
    /** When the user typed a value. Null when both come from the [ValueList]. */
    val valuedAt: Long? = null,
    /** The user wants to be reminded of it when the shop changes. */
    val wished: Boolean = false,
)

/** The fruits to look for in the shop, rarest first. A mutation can be wished for as well, but the shop has none. */
fun Map<String, FruitMark>.wishedInShop(): List<Fruit> =
    FruitCatalog.sold.filter { this[it.id]?.wished == true }.sortedWith(RarestFirst)
