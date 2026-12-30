package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ShopNoticeTest {

    private fun fruit(id: String) = FruitCatalog.find(id)!!
    private val shop = listOf("kitsune", "portal", "light", "blade").map(::fruit)
    private val wishes = listOf(fruit("light"))

    private fun told(level: NoticeLevel, wishes: List<Fruit> = this.wishes) = shop.filter { level.covers(it, wishes) }.map { it.id }

    @Test
    fun `the fruits the user is looking for count at every level`() {
        assertEquals(listOf("kitsune", "portal", "light", "blade"), told(NoticeLevel.EVERYTHING))
        assertEquals(listOf("kitsune", "portal", "light"), told(NoticeLevel.LEGENDARY))
        assertEquals(listOf("kitsune", "light"), told(NoticeLevel.MYTHICAL))
        assertEquals(listOf("light"), told(NoticeLevel.WISHED))
        assertEquals(emptyList<String>(), told(NoticeLevel.WISHED, wishes = emptyList()))
    }

    @Test
    fun `who is looking for nothing hears about everything, unless they chose a rarity`() {
        assertEquals(NoticeLevel.EVERYTHING, ShopNoticeOptions().levelFor(emptyList()))
        assertEquals(NoticeLevel.WISHED, ShopNoticeOptions().levelFor(wishes))
        assertEquals(NoticeLevel.MYTHICAL, ShopNoticeOptions(NoticeLevel.MYTHICAL).levelFor(emptyList()))
    }
}
