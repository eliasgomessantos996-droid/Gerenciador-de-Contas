package com.gerenciadordecontas.domain

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

/** From the most ordinary to the hardest to get; the order is used for sorting. */
enum class Rarity { COMMON, UNCOMMON, RARE, LEGENDARY, MYTHICAL }

enum class FruitType { NATURAL, ELEMENTAL, BEAST }

@Immutable
data class Fruit(
    val id: String,
    /** The name the game shows, in English. */
    val name: String,
    val portugueseName: String,
    val rarity: Rarity,
    val type: FruitType,
    @param:DrawableRes val image: Int,
    /** Price at the dealer. Null for mutations, which he does not sell. */
    val beli: Int? = null,
    val robux: Int? = null,
    /** Id of the original fruit when this one is a mutation. */
    val mutationOf: String? = null,
    private val aliases: String = "",
) {
    /** Mutations only exist as fruits to eat. */
    val hasPermanent: Boolean get() = robux != null

    private val searchText = "$name $portugueseName $aliases".foldForSearch()

    fun matches(query: String): Boolean = searchText.contains(query.trim().foldForSearch())

    private val words = searchText.words()

    /** Stricter than [matches], for when the text may be about something else: "dra le" finds "Dragão do Leste", "ago" does not. */
    fun isNamed(query: String): Boolean {
        val typed = query.foldForSearch().words()
        return typed.isNotEmpty() && typed.all { start -> words.any { it.startsWith(start) } }
    }
}
