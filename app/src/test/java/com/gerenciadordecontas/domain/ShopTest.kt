package com.gerenciadordecontas.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShopTest {

    private val brasilia = ZoneId.of("America/Sao_Paulo")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(brasilia).toInstant().toEpochMilli()
    private fun read(time: Long) = Instant.ofEpochMilli(time).atZone(brasilia).toLocalDateTime().toString()

    @Test
    fun `the normal shop changes every 4 hours and one of the changes is at 1 in the morning`() {
        val times = Shop.NORMAL.nextDay(at("2026-12-28T00:30")).map { read(it).substringAfter('T') }
        assertEquals(listOf("01:00", "05:00", "09:00", "13:00", "17:00", "21:00"), times)
    }

    @Test
    fun `the shop of the island changes every 2 hours, at the odd ones in Brasília`() {
        val times = Shop.MIRAGE.nextDay(at("2026-12-28T00:30")).map { read(it).substringAfter('T') }
        assertEquals((1..23 step 2).map { "%02d:00".format(it) }, times)
    }

    @Test
    fun `the next change after 21h is at 1 in the morning of the following day`() {
        assertEquals("2026-12-29T01:00", read(Shop.NORMAL.nextChange(at("2026-12-28T21:30"))))
        assertEquals("2026-12-28T23:00", read(Shop.MIRAGE.nextChange(at("2026-12-28T21:30"))))
    }

    @Test
    fun `at the very moment of a change it counts to the following one`() {
        val shop = Shop.NORMAL
        assertEquals(at("2026-12-28T05:00"), shop.nextChange(at("2026-12-28T01:00")))
        assertEquals(at("2026-12-28T01:00"), shop.lastChange(at("2026-12-28T01:00")))
        assertEquals(at("2026-12-28T01:00"), shop.nextChange(at("2026-12-28T01:00") - 1))
        assertEquals(at("2026-12-27T21:00"), shop.lastChange(at("2026-12-28T01:00") - 1))
        assertEquals(0f, shop.progress(at("2026-12-28T01:00")))
        assertEquals(0.75f, shop.progress(at("2026-12-28T04:00")))
        assertEquals(0.5f, Shop.MIRAGE.progress(at("2026-12-28T04:00")))
    }

    @Test
    fun `only the chosen changes count`() {
        val shop = Shop.NORMAL
        val chosen = setOf(shop.position(at("2026-12-28T09:00")), shop.position(at("2026-12-28T21:00")))
        assertEquals("2026-12-28T09:00", read(shop.nextChange(at("2026-12-28T01:10"), chosen)!!))
        assertEquals("2026-12-28T21:00", read(shop.nextChange(at("2026-12-28T09:00"), chosen)!!))
        assertEquals("2026-12-29T09:00", read(shop.nextChange(at("2026-12-28T21:00"), chosen)!!))
        assertNull(shop.nextChange(at("2026-12-28T09:00"), emptySet()))
    }

    @Test
    fun `each change keeps its position from one day to the next`() {
        for (shop in Shop.entries) {
            val days = listOf("2026-12-28", "2026-12-31", "2027-01-01").map { day -> shop.nextDay(at("${day}T00:30")).map(shop::position) }
            assertEquals(1, days.distinct().size)
            assertEquals(shop.everyChange, days.first().toSet())
        }
    }
}
