package com.gerenciadordecontas.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesTest {

    private val all = parseMoves(File("src/main/res/raw/moves.txt").readText())

    @Test
    fun `every fruit has its attacks`() {
        assertEquals(FruitCatalog.all.map { it.id }.toSet(), all.keys)
        for ((fruit, moves) in all) {
            assertTrue(fruit, moves.sets.isNotEmpty())
            assertEquals("forms of $fruit", moves.sets.size, moves.sets.map { it.form }.toSet().size)
            for (set in moves.sets) {
                val where = "$fruit, ${set.form}"
                assertTrue(where, set.moves.size >= 3)
                assertEquals(where, set.moves.size, set.moves.map { it.key }.toSet().size)
                for (move in set.moves) {
                    assertTrue("$where: ${move.key}", move.key in listOf("M1", "Z", "X", "C", "V", "F"))
                    assertTrue("$where: ${move.key}", move.name.isNotBlank() && move.text.endsWith("."))
                    assertTrue("$where: ${move.key}", move.mastery == null || move.mastery in 1..350)
                }
            }
        }
    }

    @Test
    fun `reads what is written about a fruit`() {
        val dough = all.getValue("dough")
        assertEquals("Reflexo elemental: golpes físicos sem Aura não acertam você.", dough.passive)
        assertEquals(listOf("Normal", "Desperta"), dough.sets.map { it.form })
        assertEquals(listOf(null, 18_500), dough.sets.map { it.fragments })
        assertEquals(Move("Z", "Missile Jab", 1, "Míssil de massa quente que arrasta o inimigo."), dough.sets[1].moves[1])
        assertEquals("Ataque normal", dough.sets[1].moves[0].name)
        assertNull(dough.sets[1].moves[0].mastery)
        assertNull(all.getValue("rocket").passive)
    }
}
