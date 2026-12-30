package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Shop.MIRAGE
import com.gerenciadordecontas.domain.Shop.NORMAL
import com.gerenciadordecontas.pastSales
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ShopRecordsTest {

    private fun fruit(id: String) = FruitCatalog.find(id)!!
    private fun at(time: String) = Instant.parse(time).toEpochMilli()
    private val brasilia = ZoneId.of("America/Sao_Paulo")

    /** The real past of the normal shop, up to the end of November: from there on the file goes on growing. */
    private val records = ShopRecords(ShopHistory(pastSales.filter { it.at < at("2026-12-01T00:00:00Z") }), brasilia)

    private val start = 1_000 * NORMAL.cycleMs
    private val hours = 3_600_000L

    private fun sale(shop: Shop, at: Long, vararg ids: String) = Sale(shop, at, ids.map(::fruit).sortedWith(RarestFirst))

    @Test
    fun `the sales that stood out in 2026`() {
        val dearest = records.dearest!!
        assertEquals(at("2026-07-02T12:00:00Z"), dearest.at)
        assertEquals("kitsune", dearest.fruits.first().id)
        assertEquals(dearest.fruits.sumOf { it.beli!!.toLong() }, dearest.price)

        val fullest = records.fullest!!
        assertEquals("others had as many, but were cheaper", dearest, fullest)
        assertEquals(9, fullest.fruits.size)

        val day = records.bestDay!!
        assertEquals(LocalDate.of(2026, 8, 7), day.date)
        assertEquals(setOf("t_rex", "spirit", "venom", "gravity"), day.fruits.map { it.id }.toSet())
    }

    @Test
    fun `the longest wait leaves out those with many changes that nobody wrote down`() {
        val wait = records.longestWait!!
        assertEquals("tiger", wait.fruit.id)
        assertEquals(LocalDate.of(2026, 1, 10), dateOf(wait.from, brasilia))
        assertEquals(LocalDate.of(2026, 4, 6), dateOf(wait.until, brasilia))
        assertEquals(86, wait.lengthMs / (24 * hours))
    }

    @Test
    fun `the longest streak`() {
        assertEquals(Streak(fruit("blade"), NORMAL, at("2026-11-27T04:00:00Z"), changes = 6), records.longestStreak)
    }

    @Test
    fun `a streak ends when nobody knows what the shop had`() {
        val sales = listOf(0, 1, 2, 4, 5).map { sale(NORMAL, start + it * NORMAL.cycleMs, "light") }
        assertEquals(Streak(fruit("light"), NORMAL, start, changes = 3), ShopRecords(ShopHistory(sales)).longestStreak)
    }

    @Test
    fun `there are no records without a history, nor of what happened only once`() {
        val none = ShopRecords(ShopHistory())
        assertEquals(listOf(null, null, null, null, null), listOf(none.dearest, none.fullest, none.longestWait, none.longestStreak, none.bestDay))
        val one = ShopRecords(ShopHistory(listOf(sale(MIRAGE, start, "light", "bomb"))))
        assertEquals(null, one.longestStreak)
        assertEquals(null, one.longestWait)
        assertEquals("no mythical fruit", null, one.bestDay)
        assertEquals(2, one.fullest!!.fruits.size)
    }
}
