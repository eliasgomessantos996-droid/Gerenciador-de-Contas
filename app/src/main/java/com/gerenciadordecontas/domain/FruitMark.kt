package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** What a fruit or a game pass is worth in a trade, and whether the user is looking for the fruit. */
@Immutable
data class FruitMark(
    /** The value that the user typed or, without one, the one of the [ValueTable]. */
    val value: Long? = null,
    /** The same for the permanent version of the fruit. */
    val permanentValue: Long? = null,
    /** When the user typed a value. Null when both come from the [ValueTable]. */
    val valuedAt: Long? = null,
    /** The user wants to be reminded of it when the shop changes. */
    val wished: Boolean = false,
    /** What the [ValueTable] says, whatever the user typed. */
    val listed: ListedValue? = null,
    val listedPermanent: ListedValue? = null,
) {
    /** The [value], or null when it is the one of the table, which goes on changing by itself. */
    val ownValue: Long? get() = value.takeIf { it != listed?.value }
    val ownPermanentValue: Long? get() = permanentValue.takeIf { it != listedPermanent?.value }
}

/** The fruits to look for in the shop, rarest first. A mutation can be wished for as well, but the shop has none. */
fun Map<String, FruitMark>.wishedInShop(): List<Fruit> =
    FruitCatalog.sold.filter { this[it.id]?.wished == true }.sortedWith(RarestFirst)
