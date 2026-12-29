package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** How many players look for something. With little demand it takes longer to find who gives all that it is worth. */
enum class Demand { LOW, MEDIUM, HIGH }

/** Where a value is going, or on which side of it the offers usually end up. */
enum class Trend {
    /** Players usually give a little more than the value. */
    OVERPAID,

    /** Players usually give a little less than the value. */
    UNDERPAID,
    RISING,
    FALLING,

    /** It goes up and down all the time. */
    UNSTABLE,
}

/** What something is worth in a trade, according to a [ValueTable]. */
@Immutable
data class ListedValue(
    val value: Long,
    /** Null when there is nothing special about it. */
    val trend: Trend? = null,
    /** Null when the table does not say. */
    val demand: Demand? = null,
    val source: Source = Source.WIKI,
) {
    enum class Source {
        /** The table of the site of Vulcan. */
        VULCAN,

        /** The [ValueList], which comes with the app. */
        WIKI,

        /** Too cheap for the [ValueList] to have it: this is what the fruit costs at the dealer. */
        SHOP,
    }
}

/** What everything is worth while the user does not say otherwise. The game has no official values. */
@Immutable
data class ValueTable(
    /** By the id of the fruit or of the game pass. */
    val normal: Map<String, ListedValue>,
    /** The same for the permanent versions. */
    val permanent: Map<String, ListedValue>,
    /** When it was read on the internet. Null for the [ValueList]. */
    val readAt: Long? = null,
) {
    /** By id, what is known of every fruit and game pass while the user does not type anything. */
    val marks: Map<String, FruitMark> = (FruitCatalog.all + GamePassCatalog.all).associate { item ->
        val listed = of(item)
        val permanent = of(item, permanent = true)
        item.id to FruitMark(listed?.value, permanent?.value, listed = listed, listedPermanent = permanent)
    }

    /** Null when nothing is known, as with the permanent version of a mutation, which does not exist. */
    fun of(item: Tradable, permanent: Boolean = false): ListedValue? = (if (permanent) this.permanent else normal)[item.id]

    /** The [newer] table, with what is here in the place of what it does not have. */
    operator fun plus(newer: ValueTable) = ValueTable(normal + newer.normal, permanent + newer.permanent, newer.readAt)
}
