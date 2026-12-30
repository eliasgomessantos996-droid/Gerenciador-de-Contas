package com.gerenciadordecontas.domain

import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Reads `res/raw/stock_history.txt`, with what the normal shop sold before the app began to write it down. It is the
 * history that players keep in the Blox Fruits Wiki, in the format they use there: a line `Month: 2026-12` and, for each
 * change of the shop, `day | hour in UTC | names of the fruits`.
 */
fun parsePastSales(lines: Sequence<String>): List<Sale> {
    val sales = mutableListOf<Sale>()
    var month: YearMonth? = null
    for (line in lines) {
        if (line.startsWith("Month:")) month = YearMonth.parse(line.substringAfter(':').trim())
        val (day, time, names) = line.split(" | ").takeIf { it.size == 3 && !line.startsWith("#") } ?: continue
        val date: LocalDate = month?.atDayOrNull(day.toInt()) ?: continue
        val at = date.atTime(time.substringBefore(':').toInt(), 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val (known, unknown) = names.split(", ").map { it to FruitCatalog.named(it) }.partition { (_, fruit) -> fruit != null }
        sales += Sale(Shop.NORMAL, at, known.mapNotNull { (_, fruit) -> fruit }.sortedWith(RarestFirst), unknown.map { (name, _) -> name })
    }
    return sales
}

private fun YearMonth.atDayOrNull(day: Int): LocalDate? = try {
    atDay(day)
} catch (_: DateTimeException) {
    null
}
