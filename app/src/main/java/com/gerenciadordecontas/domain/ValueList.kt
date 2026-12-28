package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import java.time.LocalDate

/** How many players look for a fruit. With little demand it takes longer to find who gives all that it is worth. */
enum class Demand { LOW, MEDIUM, HIGH }

/** What a fruit is worth in a trade before the user changes anything. */
@Immutable
data class ListedValue(
    val value: Long,
    /** Null when the list gives no more than the number. */
    val margin: Margin? = null,
    /** Null when the list does not say. */
    val demand: Demand? = null,
    /** Too cheap for the list to have it: this is what the fruit costs at the dealer. */
    val isShopPrice: Boolean = false,
) {
    /** Where the offers usually end up: a little above the value, a little below or on either side. */
    enum class Margin { ABOVE, BELOW, EITHER }
}

/**
 * The trade values that come with the app, which does not look for them on the internet. The game has no official ones:
 * these are what the editors of a wiki see players giving.
 *
 * Adapted from the "Тир-Лист" of the Russian Blox Fruits Wiki, kept by Mirozvorec1 and OswinDeira
 * (https://blox-fruits.fandom.com/ru/wiki/Тир-Лист, revision 43846): here the fruits go by id, and the skins and
 * game passes were left out. The list is under CC BY-SA 3.0 (https://creativecommons.org/licenses/by-sa/3.0/), and so
 * is this table.
 */
object ValueList {

    /** The day of the list. */
    val date: LocalDate = LocalDate.of(2026, 12, 28)

    /** The list has every fruit from here up. For the ones that cost less, the price at the dealer is close enough. */
    private const val CHEAP = 1_000_000

    /**
     * Fruit, normal value, permanent value. In millions and with the signs of the wiki: `+` for a little above, `-` for
     * a little below, `±` for either. Then the demand: high, medium or low. Empyrean is the crimson one.
     */
    private const val TABLE = """
werewolf|1140- H|
hellfire|240 M|
fiend|1140- H|
empyrean|8710- H|
dragon_west|3210 H|6420 H
dragon_east|2640 H|6420 H
control|90 H|4950 H
kitsune|510+ H|4950 H
venom|120- H|4050 H
magnet|340 H|4200 H
yeti|70 M|3390 H
tiger|80 H|3390 H
spirit|9 M|2640 M
gas|60+ H|2580 H
shadow|6.5 L|2490 M
dough|30+ H|2460 H
t_rex|20 H|2370 M
mammoth|8 M|2370 M
gravity|8 M|2310 M
blizzard|5 M|2250 M
pain|8 M|2190 M
lightning|15 M|2130 H
portal|10+ H|1890 H
phoenix|2.75 L|1890 L
sound|2.5 M|1770 L
spider|1.5 L|1590 L
creation|2.5 M|1530 L
love|1.5 L|1470 L
buddha|10+ H|1470 H
quake|1 L|1200 L
magma|1.2+ M|960 H
ghost||885 L
rubber||825 L
light||780 H
diamond||660 L
eagle||630 L
dark||600 L
sand||510 L
ice||450 M
flame||330 L
spike||120 L
smoke||60 L
bomb||50 L
spring||40 L
blade||20 L
spin||15 L
rocket||10 L
"""

    private val normal: Map<String, ListedValue>
    private val permanent: Map<String, ListedValue>

    init {
        val rows = TABLE.trim().lines().map { it.split("|") }
        fun column(index: Int) = rows.mapNotNull { row -> parse(row[index])?.let { row[0] to it } }.toMap()
        normal = column(1)
        permanent = column(2)
    }

    private fun parse(cell: String): ListedValue? {
        if (cell.isEmpty()) return null
        val (number, demand) = cell.split(" ")
        return ListedValue(
            value = number.trimEnd('+', '-', '±').toBigDecimal().movePointRight(6).longValueExact(),
            margin = when (number.last()) {
                '+' -> ListedValue.Margin.ABOVE
                '-' -> ListedValue.Margin.BELOW
                '±' -> ListedValue.Margin.EITHER
                else -> null
            },
            demand = Demand.entries.first { it.name.startsWith(demand) },
        )
    }

    /** Null when nothing is known, as with the permanent version of a mutation, which does not exist. */
    fun of(fruit: Fruit, permanent: Boolean = false): ListedValue? = when {
        permanent -> this.permanent[fruit.id]
        else -> normal[fruit.id] ?: fruit.beli?.takeIf { it < CHEAP }?.let { ListedValue(it.toLong(), isShopPrice = true) }
    }

    /** By fruit id, what is known of every fruit while the user changes nothing. */
    val marks: Map<String, FruitMark> = FruitCatalog.all.associate { it.id to FruitMark(of(it)?.value, of(it, permanent = true)?.value) }
}
