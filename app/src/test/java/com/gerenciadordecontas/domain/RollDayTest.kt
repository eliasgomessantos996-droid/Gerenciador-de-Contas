package com.gerenciadordecontas.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RollDayTest {

    private val brasilia = ZoneId.of("America/Sao_Paulo")

    private fun roll(id: Long, at: String, fruit: String?, kept: Boolean = true) =
        Roll(id, 1, LocalDateTime.parse(at).atZone(brasilia).toInstant().toEpochMilli(), fruit?.let { FruitCatalog.find(it)!! }, kept)

    @Test
    fun `a day goes from midnight to midnight on the clock of the phone`() {
        val rolls = listOf(roll(3, "2026-12-28T00:00", "ice"), roll(2, "2026-12-27T23:59", "dough"), roll(1, "2026-12-27T00:00", "light"))
        assertEquals(
            listOf(LocalDate.of(2026, 12, 28) to listOf(3L), LocalDate.of(2026, 12, 27) to listOf(2L, 1L)),
            rolls.byDay(brasilia).map { day -> day.date to day.rolls.map { it.id } },
        )
        assertEquals("already the 28th in Greenwich", listOf(2, 1), rolls.byDay(ZoneOffset.UTC).map { it.rolls.size })
        assertTrue(emptyList<Roll>().byDay(brasilia).isEmpty())
    }

    @Test
    fun `counts what was kept, thrown away and not written down`() {
        val day = RollDay(
            LocalDate.of(2026, 12, 28),
            listOf(
                roll(5, "2026-12-28T19:00", "dough"),
                roll(4, "2026-12-28T18:00", "dough", kept = false),
                roll(3, "2026-12-28T17:00", null),
                roll(2, "2026-12-28T16:00", "ice"),
                roll(1, "2026-12-28T15:00", "kitsune", kept = false),
            ),
        )
        assertEquals(listOf(2, 2, 1), listOf(day.kept, day.thrownAway, day.unknown))

        // Only what was kept adds to the value of the day.
        val worth = day.worth(mapOf("dough" to FruitMark(30_000_000), "kitsune" to FruitMark(200_000_000)))
        assertEquals(30_000_000, worth.value)
        assertEquals(listOf("ice"), worth.missing.map { it.fruit.id })
    }

    @Test
    fun `the fruit of a roll does not count when looking for a repeated one`() {
        val account = Account(1, "farm_01", false, "", 0, null, listOf(OwnedFruit(FruitCatalog.find("ice")!!, 1)))
        val ice = roll(1, "2026-12-28T19:00", "ice")
        assertEquals(0, account.quantityWithout(ice, "ice"))
        assertEquals("another one is stored", 1, account.quantityWithout(roll(2, "2026-12-28T19:00", "ice", kept = false), "ice"))
        assertEquals(1, account.quantityWithout(roll(3, "2026-12-28T19:00", "dough"), "ice"))
        assertEquals(1, account.quantityWithout(null, "ice"))
    }
}
