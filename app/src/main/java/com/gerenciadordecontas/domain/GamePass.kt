package com.gerenciadordecontas.domain

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.gerenciadordecontas.R

/** Something that the game sells for Robux and that players can put in a trade. */
@Immutable
data class GamePass(
    override val id: String,
    override val name: String,
    val portugueseName: String,
    override val robux: Int,
    @param:DrawableRes override val image: Int,
    /** What it does. */
    @param:StringRes val text: Int,
    /** A player can have many of it. Nobody can receive another one of the rest. */
    val isRepeatable: Boolean = false,
    private val aliases: String = "",
) : Tradable {
    override val beli: Int? get() = null
    override val hasPermanent: Boolean get() = false

    private val searchText = "$name $portugueseName $aliases".foldForSearch()

    override fun matches(query: String): Boolean = searchText.contains(query.trim().foldForSearch())
}

/**
 * The game passes of Blox Fruits, the extra storage and the scrolls, which players trade like one, the most valuable
 * first, as listed by the Blox Fruits Wiki in December 2026.
 *
 * To add one: drop its image in `res/drawable-nodpi/<id>.webp`, a line here and, when the site calls it something else,
 * its address in the [com.gerenciadordecontas.data.ValuesPage]. The id is what the database stores, so never change the
 * id of one that was released.
 */
object GamePassCatalog {

    val all: List<GamePass> = listOf(
        GamePass(
            "pass_fruit_notifier", "Fruit Notifier", "Notificador de frutas", 2_700,
            R.drawable.pass_fruit_notifier, R.string.pass_fruit_notifier, aliases = "fn aviso",
        ),
        GamePass(
            "pass_mythical_scrolls", "Mythical Scrolls", "Pergaminhos míticos", 1_500,
            R.drawable.pass_mythical_scrolls, R.string.pass_mythical_scrolls, isRepeatable = true, aliases = "3x encantar encantamento",
        ),
        GamePass(
            "pass_dark_blade", "Dark Blade", "Lâmina das trevas", 1_200,
            R.drawable.pass_dark_blade, R.string.pass_dark_blade, aliases = "db yoru espada",
        ),
        GamePass(
            "pass_legendary_scrolls", "Legendary Scrolls", "Pergaminhos lendários", 800,
            R.drawable.pass_legendary_scrolls, R.string.pass_legendary_scrolls, isRepeatable = true, aliases = "5x encantar encantamento",
        ),
        GamePass(
            "pass_double_money", "2x Money", "Dinheiro em dobro", 450,
            R.drawable.pass_double_money, R.string.pass_double_money, aliases = "x2 beli",
        ),
        GamePass(
            "pass_double_mastery", "2x Mastery", "Maestria em dobro", 450,
            R.drawable.pass_double_mastery, R.string.pass_double_mastery, aliases = "x2",
        ),
        GamePass(
            "pass_fruit_storage", "+1 Fruit Storage", "Espaço para frutas", 400,
            R.drawable.pass_fruit_storage, R.string.pass_fruit_storage, isRepeatable = true, aliases = "armazenamento estoque slot",
        ),
        GamePass(
            "pass_fast_boats", "Fast Boats", "Barcos rápidos", 350,
            R.drawable.pass_fast_boats, R.string.pass_fast_boats, aliases = "miracle sentinel",
        ),
        GamePass(
            "pass_double_drops", "2x Boss Drops", "Itens de chefe em dobro", 350,
            R.drawable.pass_double_drops, R.string.pass_double_drops, aliases = "x2 chance",
        ),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): GamePass? = byId[id]
}
