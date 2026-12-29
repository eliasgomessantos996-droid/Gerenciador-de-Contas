package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GamePassTest {

    private fun found(query: String) = GamePassCatalog.all.filter { it.matches(query) }.map { it.name }

    @Test
    fun `the six game passes, the extra storage and the scrolls, with the prices of the shop`() {
        val prices = mapOf(
            "Fruit Notifier" to 2_700, "Dark Blade" to 1_200, "2x Money" to 450, "2x Mastery" to 450,
            "+1 Fruit Storage" to 400, "Fast Boats" to 350, "2x Boss Drops" to 350, "Mythical Scrolls" to 1_500, "Legendary Scrolls" to 800,
        )
        assertEquals(prices, GamePassCatalog.all.associate { it.name to it.robux })
        assertEquals("the ones that nobody can have twice", 5_500, GamePassCatalog.all.filter { !it.isRepeatable }.sumOf { it.robux })
        assertEquals(setOf("+1 Fruit Storage", "Mythical Scrolls", "Legendary Scrolls"), GamePassCatalog.all.filter { it.isRepeatable }.map { it.name }.toSet())
        assertEquals("each one with its picture and its text", 9, GamePassCatalog.all.distinctBy { it.image to it.text }.size)
        assertTrue(GamePassCatalog.all.none { it.hasPermanent || it.beli != null })
    }

    /** The values that the user types go by id, all in the same table. */
    @Test
    fun `no game pass has the id of a fruit`() {
        assertTrue(GamePassCatalog.all.all { it.id.startsWith("pass_") } && FruitCatalog.all.none { it.id.startsWith("pass_") })
        assertEquals(9, GamePassCatalog.all.distinctBy { it.id }.size)
    }

    @Test
    fun `finds fruits and game passes by id`() {
        for (item in FruitCatalog.all + GamePassCatalog.all) assertSame(item, Tradable.find(item.id))
        assertNull(Tradable.find("pass_of_the_future"))
    }

    @Test
    fun `finds a game pass by its name, in Portuguese or the way players call it`() {
        assertEquals(listOf("Fruit Notifier"), found("notif"))
        assertEquals(listOf("Fruit Notifier"), found("fn"))
        assertEquals(listOf("Dark Blade"), found("yoru"))
        assertEquals(listOf("Dark Blade"), found("lamina"))
        assertEquals(listOf("2x Money", "2x Mastery", "2x Boss Drops"), found("2x"))
        assertEquals(listOf("2x Money", "2x Mastery", "2x Boss Drops"), found("X2 "))
        assertEquals(listOf("+1 Fruit Storage"), found("+1"))
        assertEquals(listOf("+1 Fruit Storage"), found("espaço"))
        assertEquals(listOf("Fast Boats"), found("Barco"))
        assertEquals(listOf("Mythical Scrolls", "Legendary Scrolls"), found("pergaminho"))
        assertEquals(listOf("Mythical Scrolls"), found("mitico"))
        assertEquals(emptyList<String>(), found("kitsune"))
        assertEquals(GamePassCatalog.all.map { it.name }, found(""))
    }
}
