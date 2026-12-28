package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {

    private fun account(name: String, vararg fruits: Pair<String, Int>) = Account(
        id = name.hashCode().toLong(),
        name = name,
        hasPassword = false,
        notes = "",
        color = 0,
        readyAt = null,
        fruits = fruits.map { (id, quantity) -> OwnedFruit(FruitCatalog.find(id)!!, quantity) },
    )

    private val farm1 = account("farm_01", "kitsune" to 1, "light" to 2)
    private val farm2 = account("farm_02", "dragon_east" to 1)
    private val lucas = account("LucasFarm", "kitsune" to 3)
    private val accounts = listOf(farm1, farm2, lucas)

    @Test
    fun `finds the accounts that have a fruit, the ones with more of it first`() {
        val found = accounts.search("Kitsune")
        val stored = found.stored.single()
        assertEquals("kitsune", stored.fruit.id)
        assertEquals(listOf(lucas, farm1), stored.owners)
        assertEquals(4, stored.quantity)
        assertTrue(found.accounts.isEmpty())
        assertTrue(found.notStored.isEmpty())
    }

    @Test
    fun `a few letters are enough, in either language and without accents`() {
        assertEquals(listOf("kitsune"), accounts.search("  kits ").stored.map { it.fruit.id })
        assertEquals(listOf("dragon_east"), accounts.search("dragao").stored.map { it.fruit.id })
        assertEquals(listOf("dragon_east"), accounts.search("dragon east").stored.map { it.fruit.id })
        assertEquals(listOf("light"), accounts.search("luz").stored.map { it.fruit.id })
    }

    @Test
    fun `it says which fruits nobody has`() {
        val found = accounts.search("dragon")
        assertEquals(listOf("dragon_east"), found.stored.map { it.fruit.id })
        assertEquals(listOf("dragon_west"), found.notStored.map { it.id })
        assertEquals(listOf("dough"), accounts.search("dough").notStored.map { it.id })
    }

    @Test
    fun `it finds accounts by any part of the name`() {
        val found = accounts.search("farm")
        assertEquals(accounts, found.accounts)
        assertTrue(found.stored.isEmpty())
        assertEquals(listOf(lucas), accounts.search("lucas").accounts)
        assertEquals(listOf(farm2), accounts.search("_02").accounts)
    }

    @Test
    fun `text in the middle of a word is not the name of a fruit`() {
        // "uma" is in the middle of "Fumaça" and "ro" starts many, but one letter says nothing.
        assertTrue(accounts.search("uma").isEmpty)
        assertTrue(accounts.search("k").stored.isEmpty())
        assertTrue(accounts.search("_").stored.isEmpty())
        assertTrue(accounts.search("xyz").isEmpty)
        assertFalse(accounts.search("ki").isEmpty)
    }
}
