package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.ListedValue.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueListTest {

    private val table = ValueList.table
    private val everything: List<Tradable> = FruitCatalog.all + GamePassCatalog.all

    /** The wiki does not have them. */
    private val scrolls = listOf("pass_mythical_scrolls", "pass_legendary_scrolls")

    private fun of(id: String, permanent: Boolean = false) = table.of(Tradable.find(id)!!, permanent)

    @Test
    fun `every fruit has a value, and a permanent one if it exists`() {
        for (fruit in FruitCatalog.all) {
            assertNotNull(fruit.id, table.of(fruit))
            assertEquals(fruit.id, fruit.hasPermanent, table.of(fruit, permanent = true) != null)
        }
        assertEquals("from the list, not from the shop", 31, FruitCatalog.all.count { table.of(it)!!.source == Source.WIKI })
        assertEquals(43, FruitCatalog.all.count { it.hasPermanent })
    }

    @Test
    fun `every game pass has a value of the list, the most valuable first`() {
        assertEquals(scrolls, GamePassCatalog.all.filter { table.of(it) == null }.map { it.id })
        val values = GamePassCatalog.all.filter { it.id !in scrolls }.map { pass -> table.of(pass)!!.also { assertEquals(pass.id, Demand.HIGH, it.demand) }.value }
        assertEquals(listOf(2_880L, 825, 300, 300, 270, 180, 180).map { it * 1_000_000 }, values)
        for (pass in GamePassCatalog.all) assertNull(pass.id, table.of(pass, permanent = true))
        assertEquals(ListedValue(270_000_000, Trend.OVERPAID, Demand.HIGH), of("pass_fruit_storage"))
        assertEquals(ListedValue(825_000_000, null, Demand.HIGH), of("pass_dark_blade"))
    }

    @Test
    fun `the marks are of everything that can be traded`() {
        assertEquals(everything.map { it.id }.toSet(), table.marks.keys)
        val listed = ListedValue(2_880_000_000, null, Demand.HIGH)
        assertEquals(FruitMark(value = 2_880_000_000, listed = listed), table.marks["pass_fruit_notifier"])
        assertEquals(FruitMark(), table.marks["pass_mythical_scrolls"])
    }

    @Test
    fun `reads the signs and the demand`() {
        assertEquals(ListedValue(510_000_000, Trend.OVERPAID, Demand.HIGH), of("kitsune"))
        assertEquals(ListedValue(120_000_000, Trend.UNDERPAID, Demand.HIGH), of("venom"))
        assertEquals(ListedValue(340_000_000, null, Demand.HIGH), of("magnet"))
        assertEquals(ListedValue(2_750_000, null, Demand.LOW), of("phoenix"))
        assertEquals(ListedValue(1_200_000, Trend.OVERPAID, Demand.MEDIUM), of("magma"))
        assertEquals(ListedValue(8_710_000_000, Trend.UNDERPAID, Demand.HIGH), of("empyrean"))
        assertEquals(ListedValue(6_420_000_000, null, Demand.HIGH), of("dragon_west", permanent = true))
        assertEquals(ListedValue(10_000_000, null, Demand.LOW), of("rocket", permanent = true))
    }

    @Test
    fun `the cheap ones are worth what they cost in the shop`() {
        assertEquals(ListedValue(5_000, source = Source.SHOP), of("rocket"))
        assertEquals(ListedValue(940_000, source = Source.SHOP), of("ghost"))
        for (fruit in FruitCatalog.all) {
            val value = table.of(fruit)!!
            if (value.source == Source.SHOP) assertTrue(fruit.id, value.value < 1_000_000) else assertTrue(fruit.id, value.value >= 1_000_000)
        }
    }

    /** Otherwise saving the form without touching anything would pass for a value typed by the user. */
    @Test
    fun `no digit is lost on the screen or in the form`() {
        for (listed in everything.flatMap { listOf(table.of(it), table.of(it, permanent = true)) }.filterNotNull()) {
            val (text, scale) = TradeValue.toEdit(listed.value)
            assertEquals(listed.value, TradeValue.parse(text, scale))
            assertEquals(listed.value, TradeValue.parse(TradeValue.compact(listed.value), TradeValue.Scale.M))
        }
    }

    @Test
    fun `the permanent version is always worth more`() {
        for (fruit in FruitCatalog.all.filter { it.hasPermanent }) {
            assertTrue(fruit.id, table.of(fruit, permanent = true)!!.value > table.of(fruit)!!.value)
        }
    }
}
