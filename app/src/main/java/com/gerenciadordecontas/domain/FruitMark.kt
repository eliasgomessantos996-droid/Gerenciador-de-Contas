package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** What the user wrote down about a fruit. */
@Immutable
data class FruitMark(
    /** Trade value, as the lists of the community give it. The app has no internet, so the user types it. */
    val value: Long? = null,
    /** The same for the permanent version of the fruit. */
    val permanentValue: Long? = null,
    /** When the values were typed; they change with every update of the game. */
    val valuedAt: Long? = null,
    /** The user wants to be reminded of it when the shop changes. */
    val wished: Boolean = false,
)

/** The fruits to look for in the shop, rarest first. A mutation can be wished for as well, but the shop has none. */
fun Map<String, FruitMark>.wishedInShop(): List<Fruit> =
    FruitCatalog.sold.filter { this[it.id]?.wished == true }.sortedWith(RarestFirst)
