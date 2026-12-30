package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RobuxDealTest {

    private val deals = ValueList.table.marks.robuxDeals()

    @Test
    fun `what yields the most comes first`() {
        val yields = deals.map { it.value.toDouble() / it.robux }
        assertEquals(yields.sortedDescending(), yields)
        assertEquals(deals.size, deals.map { it.item.id }.toSet().size)
    }

    @Test
    fun `a fruit counts as permanent, because that is what Robux buys`() {
        val kitsune = deals.single { it.item.id == "kitsune" }
        assertEquals(FruitCatalog.find("kitsune")!!.robux, kitsune.robux)
        assertEquals(ValueList.table.marks.getValue("kitsune").permanentValue, kitsune.value)
        assertEquals(kitsune.value / kitsune.robux, kitsune.perRobux)
        assertTrue("game passes too", deals.any { it.item is GamePass })
    }

    @Test
    fun `it leaves out what has no price in Robux or no value`() {
        assertTrue("mutations are not sold", deals.none { it.item.id == "werewolf" })
        val typed = mapOf("kitsune" to FruitMark(value = 5), "dough" to FruitMark(permanentValue = 1_000_000))
        assertEquals(listOf("dough"), typed.robuxDeals().map { it.item.id })
        assertTrue(emptyMap<String, FruitMark>().robuxDeals().isEmpty())
    }
}
