package com.gerenciadordecontas.domain

import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PastSalesTest {

    private val text = File("src/main/res/raw/stock_history.txt").readText()
    private val sales = parsePastSales(text.lineSequence())

    private fun at(time: String) = Instant.parse(time).toEpochMilli()

    @Test
    fun `reads what the wiki writes`() {
        val lines = """
            # Dia | Hora em UTC | Frutas

            Month: 2026-02
            28 | 20:00 | Spring, T-Rex, Dragon (East)
            30 | 00:00 | Light
            Month: 2026-03
            01 | 00:00 | Phoenix 2, Light
        """.trimIndent().lineSequence()
        val (first, second) = parsePastSales(lines).also { assertEquals("there is no 30th of February", 2, it.size) }
        assertEquals(at("2026-02-28T20:00:00Z"), first.at)
        assertEquals(listOf("dragon_east", "t_rex", "spring"), first.fruits.map { it.id })
        assertEquals(at("2026-03-01T00:00:00Z"), second.at)
        assertEquals(listOf("light"), second.fruits.map { it.id })
        assertEquals(listOf("Phoenix 2"), second.unknown)
    }

    @Test
    fun `the past that comes with the app makes sense`() {
        val lines = text.lines().count { it.isNotBlank() && it[0].isDigit() }
        assertEquals("every line was read", lines, sales.size)
        assertTrue("${sales.size} changes", sales.size > 1_800)
        for (sale in sales) {
            assertEquals(Shop.NORMAL, sale.shop)
            assertEquals("the shop changes at this time", sale.at, Shop.NORMAL.lastChange(sale.at))
            assertTrue("$sale", sale.fruits.isNotEmpty() && sale.unknown.isEmpty() && sale.isComplete)
            assertTrue("$sale", sale.fruits.all { it in FruitCatalog.rotating })
            assertEquals("$sale", sale.fruits.size, sale.fruits.toSet().size)
        }
        assertEquals("in order and without repeating any", sales.map { it.at }.toSortedSet().toList(), sales.map { it.at })
        assertEquals("the whole year", 12, sales.map { YearMonth.from(Instant.ofEpochMilli(it.at).atZone(ZoneOffset.UTC)) }.toSet().count { it.year == 2026 })
    }

    @Test
    fun `it says where it came from`() {
        for (credit in listOf("Blox Fruits Wiki", "https://blox-fruits.fandom.com/wiki/History_of_Stock", "CC BY-SA 3.0", "Mudanças")) {
            assertTrue(credit, credit in text.substringBefore("Month:"))
        }
    }
}
