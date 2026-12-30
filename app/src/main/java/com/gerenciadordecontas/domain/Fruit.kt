package com.gerenciadordecontas.domain

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

/** From the most ordinary to the hardest to get; the order is used for sorting. */
enum class Rarity { COMMON, UNCOMMON, RARE, LEGENDARY, MYTHICAL }

enum class FruitType { NATURAL, ELEMENTAL, BEAST }

@Immutable
data class Fruit(
    override val id: String,
    override val name: String,
    val portugueseName: String,
    val rarity: Rarity,
    val type: FruitType,
    @param:DrawableRes override val image: Int,
    /** Null for mutations. */
    override val beli: Int? = null,
    override val robux: Int? = null,
    /** Id of the original fruit when this one is a mutation. */
    val mutationOf: String? = null,
    private val aliases: String = "",
) : Tradable {
    /** Mutations only exist as fruits to eat. */
    override val hasPermanent: Boolean get() = robux != null

    /** The shops never lack these two, so nobody writes down when they come. */
    val isAlwaysSold: Boolean get() = id == "rocket" || id == "spin"

    private val searchText = "$name $portugueseName $aliases".foldForSearch()

    override fun matches(query: String): Boolean = searchText.contains(query.trim().foldForSearch())

    private val words = searchText.words()

    /** Stricter than [matches], for when the text may be about something else: "dra le" finds "Dragão do Leste", "ago" does not. */
    fun isNamed(query: String): Boolean {
        val typed = query.foldForSearch().words()
        return typed.isNotEmpty() && typed.all { start -> words.any { it.startsWith(start) } }
    }
}
