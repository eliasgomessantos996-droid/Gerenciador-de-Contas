package com.gerenciadordecontas.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FruitCatalogTest {

    private val all = FruitCatalog.all

    @Test
    fun `has the fruits of update 31`() {
        val count = all.groupingBy { it.rarity }.eachCount()
        assertEquals(mapOf(Rarity.COMMON to 7, Rarity.UNCOMMON to 6, Rarity.RARE to 4, Rarity.LEGENDARY to 11, Rarity.MYTHICAL to 19), count)
    }

    @Test
    fun `ids, names and images are unique`() {
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
        assertEquals(all.size, all.map { it.image }.toSet().size)
    }

    @Test
    fun `every fruit has its own image file and no image is left over`() {
        val files = File("src/main/res/drawable-nodpi").list().orEmpty().filter { it.startsWith("fruit_") }.toSet()
        assertEquals(all.map { "fruit_${it.id}.webp" }.toSet(), files)
    }

    @Test
    fun `mutations point to a fruit and only they have no price`() {
        for (fruit in all) {
            if (fruit.mutationOf == null) {
                assertTrue(fruit.name, fruit.beli!! > 0 && fruit.robux!! > 0)
            } else {
                assertNotNull(fruit.name, FruitCatalog.find(fruit.mutationOf))
                assertEquals(fruit.name, null, fruit.beli)
            }
        }
    }

    @Test
    fun `search works in both languages, with old names and without accents`() {
        fun search(text: String) = all.filter { it.matches(text) }.map { it.id }
        assertEquals(listOf("kitsune"), search("kitsu"))
        assertEquals(listOf("eagle"), search("aguia"))
        assertEquals(listOf("eagle"), search("FALCÃO"))
        assertEquals(listOf("tiger"), search(" leopardo "))
        assertEquals(listOf("dragon_east", "dragon_west"), search("dragon"))
        assertEquals(all.map { it.id }, search(""))
    }
}
