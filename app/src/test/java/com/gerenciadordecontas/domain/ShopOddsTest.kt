package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.ShopOdds.Odds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopOddsTest {

    private fun of(id: String) = ShopOdds.of(FruitCatalog.find(id)!!)

    @Test
    fun `there is something to say about every fruit`() {
        for (fruit in FruitCatalog.all) {
            val odds = ShopOdds.of(fruit)
            if (odds is Odds.Seen) assertTrue(fruit.id, odds.times in 0..odds.changes)
        }
        assertEquals(Odds.Always, of("rocket"))
        assertEquals(Odds.Always, of("spin"))
        assertEquals(Odds.NotSold, of("werewolf"))
    }

    @Test
    fun `the share says how long one waits on average`() {
        val blade = of("blade") as Odds.Seen
        assertEquals(0.355, blade.share!!, 0.001)
        assertEquals(11.3, blade.everyMs!! / 3_600_000.0, 0.1)
        val kitsune = of("kitsune") as Odds.Seen
        assertEquals(39.0, kitsune.everyMs!! / 86_400_000.0, 0.1)
    }

    @Test
    fun `a fruit seen only a few times gets no estimate`() {
        for (id in listOf("dragon_east", "control", "magnet")) assertNull(id, (of(id) as Odds.Seen).share)
    }
}
