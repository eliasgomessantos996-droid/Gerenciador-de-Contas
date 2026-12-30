package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Shop.MIRAGE
import com.gerenciadordecontas.domain.Shop.NORMAL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopHistoryTest {

    private fun fruit(id: String) = FruitCatalog.find(id)!!
    private fun sale(shop: Shop, at: Long, vararg ids: String) = Sale(shop, at, ids.map(::fruit).sortedWith(RarestFirst))

    /** Both shops change at this hour. */
    private val start = 1_000 * NORMAL.cycleMs
    private val hours = 3_600_000L

    private val kitsune = fruit("kitsune")

    @Test
    fun `it knows every time that a fruit came, in each shop`() {
        val history = ShopHistory(
            listOf(
                sale(NORMAL, start - 8 * hours, "kitsune", "light"),
                sale(NORMAL, start - 4 * hours, "light"),
                sale(NORMAL, start, "light", "bomb"),
                sale(MIRAGE, start - 2 * hours, "light", "kitsune"),
            ),
        )
        assertEquals(listOf(start, start - 4 * hours, start - 8 * hours), history.of(NORMAL).map { it.at })
        assertEquals(listOf(SaleTime(start - 2 * hours, MIRAGE), SaleTime(start - 8 * hours, NORMAL)), history.times(kitsune))
        assertEquals(4, history.times(fruit("light")).size)
        val last = history.last(kitsune)
        assertEquals(LastTimes(mapOf(NORMAL to SaleTime(start - 8 * hours, NORMAL), MIRAGE to SaleTime(start - 2 * hours, MIRAGE))), last)
        assertEquals("it left just now", start, last.latest!!.until)

        assertTrue(history.times(fruit("venom")).isEmpty())
        assertEquals(LastTimes(), history.last(fruit("venom")))
        assertEquals(null, history.last(fruit("venom")).latest)
        assertTrue(ShopHistory().isEmpty)
    }

    @Test
    fun `when there are two for the same change the last one counts`() {
        val history = ShopHistory(listOf(sale(NORMAL, start, "light"), sale(NORMAL, start, "bomb")))
        assertEquals(listOf(sale(NORMAL, start, "bomb")), history.of(NORMAL))
    }

    @Test
    fun `a fruit that left when only the island changed was in the island`() {
        val history = ShopHistory(sightings = listOf(Sighting(kitsune, start + 2 * hours)))
        val sale = history.of(MIRAGE).single()
        assertEquals(start, sale.at)
        assertEquals(listOf(kitsune), sale.fruits)
        assertEquals("maybe there were others", false, sale.isComplete)
        assertTrue(history.of(NORMAL).isEmpty())
        assertEquals(mapOf(MIRAGE to SaleTime(start, MIRAGE)), history.last(kitsune).inShop)
    }

    @Test
    fun `when both shops changed, what is known of one tells about the other`() {
        val until = start + 4 * hours
        val left = listOf(Sighting(kitsune, until))

        val normalWithoutIt = ShopHistory(listOf(sale(NORMAL, start, "light")), left)
        assertEquals("it was in the island", listOf(SaleTime(start + 2 * hours, MIRAGE)), normalWithoutIt.times(kitsune))

        val mirageWithoutIt = ShopHistory(listOf(sale(MIRAGE, start + 2 * hours, "light")), left)
        assertEquals("it was in the normal shop", listOf(SaleTime(start, NORMAL)), mirageWithoutIt.times(kitsune))

        for (known in listOf(sale(NORMAL, start, "kitsune"), sale(MIRAGE, start + 2 * hours, "kitsune"))) {
            assertEquals("nothing new", listOf(SaleTime(known.at, known.shop)), ShopHistory(listOf(known), left).times(kitsune))
        }

        val neither = ShopHistory(listOf(sale(NORMAL, start, "light"), sale(MIRAGE, start + 2 * hours, "light")), left)
        assertTrue("somebody is wrong, so it is better to say nothing", neither.times(kitsune).isEmpty())
    }

    @Test
    fun `when nobody knows which shop it was, it says so`() {
        val until = start + 4 * hours
        val old = sale(NORMAL, start - 40 * hours, "kitsune")
        val history = ShopHistory(listOf(old), listOf(Sighting(kitsune, until)))
        assertEquals(listOf(SaleTime(until - 2 * hours, null), SaleTime(old.at, NORMAL)), history.times(kitsune))
        assertEquals(LastTimes(mapOf(NORMAL to SaleTime(old.at, NORMAL)), inEither = SaleTime(until - 2 * hours, null)), history.last(kitsune))
        assertEquals(until, history.last(kitsune).latest!!.until)

        val later = sale(MIRAGE, until + 6 * hours, "kitsune")
        assertEquals("it is no longer the last time", null, ShopHistory(listOf(old, later), listOf(Sighting(kitsune, until))).last(kitsune).inEither)
    }

    @Test
    fun `fruits that left together are one sale`() {
        val history = ShopHistory(sightings = listOf("light", "kitsune", "light").map { Sighting(fruit(it), start + 2 * hours) })
        assertEquals(listOf("kitsune", "light"), history.of(MIRAGE).single().fruits.map { it.id })
    }

    @Test
    fun `the days go from midnight to midnight on the clock of the phone`() {
        // 21:00 of the 27th and 1:00 and 5:00 of the 28th in Brasília.
        val times = listOf("2026-12-28T08:00:00Z", "2026-12-28T04:00:00Z", "2026-12-28T00:00:00Z").map { Instant.parse(it).toEpochMilli() }
        val days = times.map { sale(NORMAL, it, "light") }.byDay(ZoneId.of("America/Sao_Paulo"))
        assertEquals(listOf(LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 27)), days.map { it.date })
        assertEquals(listOf(2, 1), days.map { it.sales.size })
    }

    @Test
    fun `the days also tell which changes nobody wrote down`() {
        fun at(time: String) = Instant.parse(time).toEpochMilli()
        // In Brasília: 21:00 of the 25th, 1:00 and 9:00 of the 28th. Now it is 18:00 of the 28th.
        val history = ShopHistory(listOf("2026-12-26T00:00:00Z", "2026-12-28T04:00:00Z", "2026-12-28T12:00:00Z").map { sale(NORMAL, at(it), "light") })
        val days = history.days(NORMAL, at("2026-12-28T21:00:00Z"), ZoneId.of("America/Sao_Paulo"))
        assertEquals("nothing is known of the 26th and the 27th", listOf(28, 25), days.map { it.date.dayOfMonth })
        assertEquals("the one of 17:00 can still be read", listOf(at("2026-12-28T08:00:00Z"), at("2026-12-28T16:00:00Z")), days[0].missing)
        assertEquals("what came before the first one does not count", emptyList<Long>(), days[1].missing)
        assertTrue(ShopHistory().days(NORMAL, start, ZoneId.of("UTC")).isEmpty())
    }

    @Test
    fun `how long a fruit stayed away`() {
        val all = (0..20).map { sale(NORMAL, start + it * NORMAL.cycleMs, if (it in setOf(0, 5, 6, 20)) "kitsune" else "light") }
        val waits = ShopHistory(all).waits(kitsune, NORMAL)
        assertEquals(listOf(13, 4), waits.map { it.lengthMs / NORMAL.cycleMs }.map { it.toInt() })
        assertEquals(Wait(kitsune, NORMAL, from = start + 7 * NORMAL.cycleMs, until = start + 20 * NORMAL.cycleMs), waits.first())
        assertTrue(ShopHistory(all).waits(kitsune, MIRAGE).isEmpty())

        val oneMissing = ShopHistory(all.filterIndexed { index, _ -> index != 10 })
        assertEquals("one that nobody knows in thirteen", 2, oneMissing.waits(kitsune, NORMAL).size)
        val twoMissing = ShopHistory(all.filterIndexed { index, _ -> index !in 10..11 })
        assertEquals("it may have come in one of the two", listOf(4), twoMissing.waits(kitsune, NORMAL).map { (it.lengthMs / NORMAL.cycleMs).toInt() })
    }
}
