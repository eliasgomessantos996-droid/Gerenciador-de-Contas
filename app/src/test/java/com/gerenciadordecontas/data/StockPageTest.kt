package com.gerenciadordecontas.data

import com.gerenciadordecontas.Board
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.stockPage
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockPageTest {

    private val normalChange = Instant.parse("2026-12-28T07:59:42.749Z").toEpochMilli()
    private val mirageChange = Instant.parse("2026-12-28T07:59:43.112Z").toEpochMilli()

    private val page = stockPage(
        mapOf(
            Shop.NORMAL to Board(normalChange, listOf("Blade", "Spike", "Light"), listOf("Smoke", "Rubber", "Quake")),
            Shop.MIRAGE to Board(mirageChange, listOf("Bomb", "T-Rex", "Dragon (East)"), listOf("Spring", "Eagle")),
        ),
    )

    @Test
    fun `reads both shops`() {
        val shops = StockPage.parse(page)
        val normal = shops.getValue(Shop.NORMAL)
        assertEquals(normalChange, normal.changedAt)
        assertEquals("the rarest first", listOf("light", "spike", "blade"), normal.fruits.map { it.id })
        assertEquals(listOf("quake", "rubber", "smoke"), normal.previous.map { it.id })
        assertTrue(normal.unknown.isEmpty())

        val mirage = shops.getValue(Shop.MIRAGE)
        assertEquals(mirageChange, mirage.changedAt)
        assertEquals(listOf("dragon_east", "t_rex", "bomb"), mirage.fruits.map { it.id })
        assertEquals(listOf("eagle", "spring"), mirage.previous.map { it.id })
    }

    @Test
    fun `a fruit that the app does not know is still named`() {
        val normal = StockPage.parse(page.replace("<span class=\"tile-name\">Spike</span>", "<span class=\"tile-name\">Phoenix 2</span>").replace("/values/spike", "/values/phoenix-2")).getValue(Shop.NORMAL)
        assertEquals(listOf("light", "blade"), normal.fruits.map { it.id })
        assertEquals(listOf("Phoenix 2"), normal.unknown)
    }

    @Test
    fun `a name from outside cannot bring anything else along`() {
        val strange = "&lt;b&gt;" + "x".repeat(500)
        val changed = page.replace("/values/spike", "/values/spike-9").replace("<span class=\"tile-name\">Spike</span>", "<span class=\"tile-name\">$strange</span>")
        val name = StockPage.parse(changed).getValue(Shop.NORMAL).unknown.single()
        assertEquals(24, name.length)
        assertTrue(name, name.all { it.isLetterOrDigit() })
    }

    @Test
    fun `a page that changed gives nothing instead of something wrong`() {
        assertTrue(StockPage.parse("").isEmpty())
        assertTrue(StockPage.parse("<html><body>Just a moment...</body></html>").isEmpty())
        assertTrue(StockPage.parse(page.replace("board-", "stock-")).isEmpty())
        // One shop lost its time and the other lost its fruits.
        assertNull(StockPage.parse(page.replaceFirst("data-ago", "data-time"))[Shop.NORMAL])
        assertEquals(setOf(Shop.MIRAGE), StockPage.parse(page.replaceFirst("data-ago=\"2026", "data-ago=\"now")).keys)
        assertTrue(StockPage.parse(page.replace("/values/", "/fruits/")).isEmpty())
    }
}
