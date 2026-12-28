package com.gerenciadordecontas.domain

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

/** What players can exchange: a [Fruit] or a [GamePass]. */
@Immutable
sealed interface Tradable {
    /** What the database stores, with both in the same table: a game pass never has the id of a fruit. */
    val id: String

    /** The name the game shows, in English. */
    val name: String

    @get:DrawableRes
    val image: Int

    /** Price at the dealer. Null for what he does not sell. */
    val beli: Int?

    /** Price in the shop of the game, which for a fruit is the one of its permanent version. Null when it does not exist. */
    val robux: Int?

    /** Whether it comes in two versions, which are worth very different things. */
    val hasPermanent: Boolean

    fun matches(query: String): Boolean

    companion object {
        /** Null when the id is unknown, for example in something kept by a newer version of the app. */
        fun find(id: String): Tradable? = FruitCatalog.find(id) ?: GamePassCatalog.find(id)
    }
}
