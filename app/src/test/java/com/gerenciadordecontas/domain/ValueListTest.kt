package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.ListedValue.Margin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueListTest {

    private val everything: List<Tradable> = FruitCatalog.all + GamePassCatalog.all

    private fun of(id: String, permanent: Boolean = false) = ValueList.of(Tradable.find(id)!!, permanent)

    @Test
    fun `every fruit has a value, and a permanent one if it exists`() {
        for (fruit in FruitCatalog.all) {
            assertNotNull(fruit.id, ValueList.of(fruit))
            assertEquals(fruit.id, fruit.hasPermanent, ValueList.of(fruit, permanent = true) != null)
        }
        assertEquals("from the list, not from the shop", 31, FruitCatalog.all.count { !ValueList.of(it)!!.isShopPrice })
        assertEquals(43, FruitCatalog.all.count { it.hasPermanent })
    }

    @Test
    fun `every game pass has a value of the list, the most valuable first`() {
        val values = GamePassCatalog.all.map { pass -> ValueList.of(pass)!!.also { assertEquals(pass.id, Demand.HIGH, it.demand) }.value }
        assertEquals(listOf(2_880L, 825, 300, 300, 270, 180, 180).map { it * 1_000_000 }, values)
        for (pass in GamePassCatalog.all) assertNull(pass.id, ValueList.of(pass, permanent = true))
        assertEquals(ListedValue(270_000_000, Margin.ABOVE, Demand.HIGH), of("pass_fruit_storage"))
        assertEquals(ListedValue(825_000_000, null, Demand.HIGH), of("pass_dark_blade"))
    }

    @Test
    fun `the marks are of everything that can be traded`() {
        assertEquals(everything.map { it.id }.toSet(), ValueList.marks.keys)
        assertEquals(FruitMark(value = 2_880_000_000), ValueList.marks["pass_fruit_notifier"])
    }

    @Test
    fun `reads the signs and the demand`() {
        assertEquals(ListedValue(510_000_000, Margin.ABOVE, Demand.HIGH), of("kitsune"))
        assertEquals(ListedValue(120_000_000, Margin.BELOW, Demand.HIGH), of("venom"))
        assertEquals(ListedValue(340_000_000, null, Demand.HIGH), of("magnet"))
        assertEquals(ListedValue(2_750_000, null, Demand.LOW), of("phoenix"))
        assertEquals(ListedValue(1_200_000, Margin.ABOVE, Demand.MEDIUM), of("magma"))
        assertEquals(ListedValue(8_710_000_000, Margin.BELOW, Demand.HIGH), of("empyrean"))
        assertEquals(ListedValue(6_420_000_000, null, Demand.HIGH), of("dragon_west", permanent = true))
        assertEquals(ListedValue(10_000_000, null, Demand.LOW), of("rocket", permanent = true))
    }

    @Test
    fun `the cheap ones are worth what they cost in the shop`() {
        assertEquals(ListedValue(5_000, isShopPrice = true), of("rocket"))
        assertEquals(ListedValue(940_000, isShopPrice = true), of("ghost"))
        for (fruit in FruitCatalog.all) {
            val value = ValueList.of(fruit)!!
            if (value.isShopPrice) assertTrue(fruit.id, value.value < 1_000_000) else assertTrue(fruit.id, value.value >= 1_000_000)
        }
    }

    /** Otherwise saving the form without touching anything would pass for a value typed by the user. */
    @Test
    fun `no digit is lost on the screen or in the form`() {
        for (listed in everything.flatMap { listOf(ValueList.of(it), ValueList.of(it, permanent = true)) }.filterNotNull()) {
            val (text, scale) = TradeValue.toEdit(listed.value)
            assertEquals(listed.value, TradeValue.parse(text, scale))
            assertEquals(listed.value, TradeValue.parse(TradeValue.compact(listed.value), TradeValue.Scale.M))
        }
    }

    @Test
    fun `the permanent version is always worth more`() {
        for (fruit in FruitCatalog.all.filter { it.hasPermanent }) {
            assertTrue(fruit.id, ValueList.of(fruit, permanent = true)!!.value > ValueList.of(fruit)!!.value)
        }
    }
}
