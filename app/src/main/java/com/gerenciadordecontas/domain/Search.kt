package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** A fruit and the accounts that have it, the ones with more of it first. */
@Immutable
data class StoredFruit(val fruit: Fruit, val owners: List<Account>) {
    val quantity: Int get() = owners.sumOf { it.quantityOf(fruit.id) }
}

/** What was found for a text that can be the name of an account or of a fruit. */
@Immutable
data class SearchResults(
    val accounts: List<Account>,
    /** Rarest first. */
    val stored: List<StoredFruit>,
    /** The ones that no account has. */
    val notStored: List<Fruit>,
) {
    val isEmpty: Boolean get() = accounts.isEmpty() && stored.isEmpty() && notStored.isEmpty()
}

/** Looks for [query] in the names of the accounts and in what they have stored. */
fun List<Account>.search(query: String): SearchResults {
    val text = query.trim().foldForSearch()
    val (stored, notStored) = FruitCatalog.all
        // A single letter starts the name of too many fruits to say anything.
        .filter { text.length >= 2 && it.isNamed(text) }
        .sortedWith(RarestFirst)
        .map { fruit -> StoredFruit(fruit, filter { it.quantityOf(fruit.id) > 0 }.sortedByDescending { it.quantityOf(fruit.id) }) }
        .partition { it.owners.isNotEmpty() }
    return SearchResults(
        accounts = filter { text in it.name.foldForSearch() },
        stored = stored,
        notStored = notStored.map { it.fruit },
    )
}
