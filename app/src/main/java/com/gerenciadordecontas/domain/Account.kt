package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

@Immutable
data class OwnedFruit(val fruit: Fruit, val quantity: Int)

/** A secondary account as the screens see it. The password is left out: it is only decrypted on request. */
@Immutable
data class Account(
    val id: Long,
    val name: String,
    val hasPassword: Boolean,
    val notes: String,
    /** Index in the avatar palette. */
    val color: Int,
    /** When the next roll is allowed; null if a roll was never registered. */
    val readyAt: Long?,
    /** Rarest first. */
    val fruits: List<OwnedFruit>,
    /** The roll that started the last wait, if it was written down. */
    val lastRoll: Roll? = null,
) {
    val fruitCount: Int get() = fruits.sumOf { it.quantity }

    fun quantityOf(fruitId: String): Int = fruits.firstOrNull { it.fruit.id == fruitId }?.quantity ?: 0

    /** How many there are without counting the one that came out of [roll]. */
    fun quantityWithout(roll: Roll?, fruitId: String): Int =
        quantityOf(fruitId) - if (roll != null && roll.kept && roll.fruit?.id == fruitId) 1 else 0
}

/** The [ready] accounts can roll now, the longest free first. The [waiting] ones cannot, the next one first. */
@Immutable
data class Turns(val ready: List<Account>, val waiting: List<Account>)

fun List<Account>.turns(now: Long): Turns {
    val (ready, waiting) = partition { Cooldown.isReady(it.readyAt, now) }
    return Turns(ready.sortedBy { it.readyAt ?: 0 }, waiting.sortedBy { it.readyAt })
}

/** Rarest first, then most expensive. Mutations have no price and come right after the other mythical ones. */
val RarestFirst: Comparator<Fruit> =
    compareByDescending<Fruit> { it.rarity }.thenByDescending { it.beli ?: 0 }.thenBy { it.name }
