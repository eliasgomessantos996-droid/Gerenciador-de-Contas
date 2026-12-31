package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Shop.MIRAGE
import com.gerenciadordecontas.domain.Shop.NORMAL
import com.gerenciadordecontas.ui.shop.where
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockTest {

    private fun fruits(vararg ids: String) = ids.map { FruitCatalog.find(it)!! }

    /** The normal shop changed at [start], and so did the one of the island. */
    private val start = 1_000 * Shop.NORMAL.cycleMs
    private val seconds = 1_000L
    private val minutes = 60 * seconds
    private val hours = 60 * minutes

    private val stocks = Stocks(
        readAt = start + 60 * seconds,
        shops = mapOf(
            // The site noticed them 18 seconds before the hour, as it did on the day this was written.
            Shop.NORMAL to Stock(start - 18 * seconds, fruits("light", "spike"), previous = fruits("quake")),
            Shop.MIRAGE to Stock(start - 18 * seconds, fruits("kitsune"), previous = fruits("eagle", "bomb")),
        ),
    )

    @Test
    fun `it is on sale until the shop changes`() {
        assertEquals(fruits("light", "spike"), stocks.current(Shop.NORMAL, start)!!.fruits)
        assertEquals(fruits("light", "spike"), stocks.current(Shop.NORMAL, start + 4 * hours - 1)!!.fruits)
        assertNull(stocks.current(Shop.NORMAL, start + 4 * hours))

        assertEquals(fruits("kitsune"), stocks.current(Shop.MIRAGE, start + 2 * hours - 1)!!.fruits)
        assertNull(stocks.current(Shop.MIRAGE, start + 2 * hours))
    }

    @Test
    fun `it has to be read again when one of the shops has changed`() {
        assertTrue(stocks.isCurrent(start + hours))
        assertFalse(stocks.isCurrent(start + 2 * hours))
        assertFalse(Stocks(start, stocks.shops - Shop.NORMAL).isCurrent(start + hours))
    }

    @Test
    fun `a change that the site noticed late is not taken for old`() {
        val late = Stocks(start + hours, mapOf(Shop.NORMAL to Stock(start + 3 * hours, fruits("light"))))
        assertEquals(fruits("light"), late.current(Shop.NORMAL, start + 3 * hours)!!.fruits)
        assertNull(late.current(Shop.NORMAL, start + 4 * hours))
    }

    @Test
    fun `what it had before is only shown when it is really what came before`() {
        assertEquals(fruits("quake"), stocks.previous(Shop.NORMAL, start + hours))
        assertEquals("the new one is still unknown", fruits("light", "spike"), stocks.previous(Shop.NORMAL, start + 4 * hours))
        assertEquals("two changes later", emptyList<Fruit>(), stocks.previous(Shop.NORMAL, start + 8 * hours))
        assertEquals(emptyList<Fruit>(), Stocks(start, emptyMap()).previous(Shop.NORMAL, start))
    }

    /** What the site showed at [readAt], with the last change that it noticed in each shop. */
    private fun seen(readAt: Long, normal: Long = start, mirage: Long = start) = Stocks(
        readAt,
        mapOf(
            Shop.NORMAL to Stock(normal + 36 * seconds, fruits("light", "spike"), previous = fruits("quake"), seenAt = readAt),
            Shop.MIRAGE to Stock(mirage + 38 * seconds, fruits("kitsune"), previous = fruits("eagle", "bomb"), seenAt = readAt),
        ),
    )

    @Test
    fun `when the site notices no change in the island, it may have brought the same again`() {
        val change = start + 2 * hours
        val tooSoon = seen(readAt = change + 2 * minutes)
        assertEquals(Freshness.UNKNOWN, tooSoon.freshness(Shop.MIRAGE, change + 2 * minutes))
        assertEquals("nobody has looked again", Freshness.UNKNOWN, tooSoon.freshness(Shop.MIRAGE, change + hours))
        assertNull(tooSoon.likely(Shop.MIRAGE, change + hours))

        val stocks = seen(readAt = change + 3 * minutes)
        assertEquals(Freshness.UNCHANGED, stocks.freshness(Shop.MIRAGE, change + hours))
        assertEquals(fruits("kitsune"), stocks.likely(Shop.MIRAGE, change + hours)!!.fruits)
        assertNull("but nobody knows for sure", stocks.current(Shop.MIRAGE, change + hours))
        assertFalse("so it is worth looking again", stocks.isCurrent(change + hours))
        assertTrue("it was the same before", stocks.previous(Shop.MIRAGE, change + hours).isEmpty())
        assertEquals("the normal shop did not have to change", Freshness.NEW, stocks.freshness(Shop.NORMAL, change + hours))
        assertEquals("until the next change", Freshness.UNKNOWN, stocks.freshness(Shop.MIRAGE, change + 2 * hours))
    }

    @Test
    fun `when the site notices the change of only one shop, the other brought the same again`() {
        val change = start + 4 * hours
        val normal = seen(readAt = change + 3 * minutes, mirage = change)
        assertEquals(Freshness.REPEATED, normal.freshness(Shop.NORMAL, change + hours))
        assertEquals(fruits("light", "spike"), normal.current(Shop.NORMAL, change + hours)!!.fruits)
        assertEquals(fruits("light", "spike"), normal.likely(Shop.NORMAL, change + hours)!!.fruits)
        assertTrue(normal.previous(Shop.NORMAL, change + hours).isEmpty())
        assertTrue("there is nothing else to find out", normal.isCurrent(change + hours))

        val island = seen(readAt = change + 3 * minutes, normal = change, mirage = change - 2 * hours)
        assertEquals(Freshness.REPEATED, island.freshness(Shop.MIRAGE, change + hours))
        assertTrue(island.isCurrent(change + hours))
    }

    @Test
    fun `when the site misses too much it is late`() {
        val change = start + 4 * hours
        val both = seen(readAt = change + 3 * minutes, mirage = change - 2 * hours)
        for (shop in Shop.entries) {
            assertEquals(Freshness.LATE, both.freshness(shop, change + hours))
            assertNull(both.likely(shop, change + hours))
        }
        assertFalse(both.isCurrent(change + hours))
        assertEquals("what was there before is still true", fruits("kitsune"), both.previous(Shop.MIRAGE, change + hours))

        val twice = seen(readAt = change + 3 * minutes, normal = change)
        assertEquals("no shop brings the same three times in a row", Freshness.LATE, twice.freshness(Shop.MIRAGE, change + hours))
        assertTrue(twice.previous(Shop.MIRAGE, change + hours).isEmpty())
        assertEquals(Freshness.UNKNOWN, Stocks(change, emptyMap()).freshness(Shop.MIRAGE, change))
    }

    @Test
    fun `what every shop is selling at a moment`() {
        assertEquals(setOf(Shop.NORMAL, Shop.MIRAGE), stocks.current(start + hours).keys)
        assertEquals("the island has changed", setOf(Shop.NORMAL), stocks.current(start + 2 * hours).keys)
        assertTrue(stocks.current(start + 4 * hours).isEmpty())
    }

    @Test
    fun `the best on sale is one the user wants or, without one, the rarest`() {
        val onSale = mapOf(
            Shop.NORMAL to Stock(start, fruits("portal", "light")),
            Shop.MIRAGE to Stock(start, fruits("kitsune", "portal", "spike")),
        )
        assertEquals(BestOnSale(Shop.MIRAGE, FruitCatalog.find("kitsune")!!, isWished = false), onSale.best(emptyList()))
        assertEquals(BestOnSale(Shop.MIRAGE, FruitCatalog.find("spike")!!, isWished = true), onSale.best(fruits("spike", "dough")))
        assertEquals("in both, the shop that is always there", Shop.NORMAL, onSale.best(fruits("portal"))!!.shop)
        assertNull("nothing special", mapOf(Shop.NORMAL to Stock(start, fruits("light", "blade"))).best(fruits("dough")))
        assertNull(emptyMap<Shop, Stock>().best(emptyList()))
    }

    @Test
    fun `where each fruit is on sale`() {
        val onSale = mapOf(Shop.NORMAL to Stock(start, fruits("portal", "light")), Shop.MIRAGE to Stock(start, fruits("kitsune", "portal")))
        assertEquals(
            mapOf(
                "portal" to listOf(Shop.NORMAL, Shop.MIRAGE),
                "light" to listOf(Shop.NORMAL),
                "kitsune" to listOf(Shop.MIRAGE),
                // Nobody lists them, because they are always there.
                "rocket" to listOf(Shop.NORMAL, Shop.MIRAGE),
                "spin" to listOf(Shop.NORMAL, Shop.MIRAGE),
            ),
            onSale.byFruit().mapKeys { it.key.id },
        )
        assertTrue("nobody knows", emptyMap<Shop, Stock>().byFruit().isEmpty())
    }
}
