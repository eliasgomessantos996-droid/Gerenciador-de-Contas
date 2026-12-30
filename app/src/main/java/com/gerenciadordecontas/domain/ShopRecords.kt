package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.ZoneId

/** A [fruit] that came to a [shop] in several [changes] in a row. */
@Immutable
data class Streak(val fruit: Fruit, val shop: Shop, val from: Long, val changes: Int)

/** The [fruits] that made a day special. */
@Immutable
data class BestDay(val date: LocalDate, val fruits: List<Fruit>)

/** The most remarkable things that the shops have done, as far as somebody wrote them down. */
@Immutable
class ShopRecords(history: ShopHistory, zone: ZoneId = ZoneId.systemDefault()) {

    private val all = Shop.entries.flatMap { history.of(it) }

    /** The sale whose fruits, all together, cost the most. */
    val dearest: Sale? = all.maxByOrNull { it.price }

    /** The sale with the most fruits. */
    val fullest: Sale? = all.maxWithOrNull(compareBy<Sale> { it.fruits.size + it.unknown.size }.thenBy { it.price })

    val longestWait: Wait? = FruitCatalog.rotating.flatMap { fruit -> Shop.entries.flatMap { history.waits(fruit, it) } }.maxByOrNull { it.lengthMs }

    val longestStreak: Streak? = Shop.entries.mapNotNull { shop -> longestStreak(shop, history.of(shop)) }.maxByOrNull { it.changes }

    /** The day with the most mythical fruits, in both shops. */
    val bestDay: BestDay? = all
        .groupBy { dateOf(it.at, zone) }
        .map { (date, sales) -> BestDay(date, sales.flatMap { it.fruits }.filter { it.rarity == Rarity.MYTHICAL }.sortedWith(RarestFirst)) }
        .filter { it.fruits.isNotEmpty() }
        .maxWithOrNull(compareBy<BestDay> { it.fruits.size }.thenBy { it.date })

    private fun longestStreak(shop: Shop, sales: List<Sale>): Streak? {
        var longest: Streak? = null
        var running = emptyMap<Fruit, Streak>()
        var previous: Long? = null
        for (sale in sales.asReversed()) {
            val goesOn = previous == sale.at - shop.cycleMs
            running = sale.fruits.associateWith { fruit ->
                val before = running[fruit].takeIf { goesOn }
                Streak(fruit, shop, before?.from ?: sale.at, (before?.changes ?: 0) + 1)
            }
            previous = sale.at
            running.values.maxByOrNull { it.changes }?.let { if (it.changes > (longest?.changes ?: 1)) longest = it }
        }
        return longest
    }
}

/** What all the fruits of the sale cost together, in beli. */
val Sale.price: Long get() = fruits.sumOf { (it.beli ?: 0).toLong() }
