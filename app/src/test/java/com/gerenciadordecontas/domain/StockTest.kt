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
    private val hours = 3_600 * seconds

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
