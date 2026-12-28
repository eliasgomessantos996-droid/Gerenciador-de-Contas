package com.gerenciadordecontas.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresentsTest {

    private val brasilia = ZoneId.of("America/Sao_Paulo")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(brasilia).toInstant().toEpochMilli()
    private fun read(time: Long) = Instant.ofEpochMilli(time).atZone(brasilia).toLocalDateTime().toString()

    /** Every present after [time], as the user sees them. */
    private fun from(time: String, shift: Int = 0) =
        generateSequence(Presents.next(at(time), shift)) { Presents.next(it.time, shift) }.map { read(it.time) }.toList()

    @Test
    fun `at first they fall at the even hours of Brasilia`() {
        assertEquals(
            listOf("2026-12-28T04:00", "2026-12-28T06:00", "2026-12-28T08:00", "2026-12-28T10:00"),
            from("2026-12-28T02:10").take(4),
        )
    }

    @Test
    fun `from 30 December at 2 in the morning they are 4 hours apart, until the event ends`() {
        val times = from("2026-12-29T22:30")
        assertEquals(listOf("2026-12-30T00:00", "2026-12-30T02:00", "2026-12-30T06:00", "2026-12-30T10:00"), times.take(4))
        assertEquals("2027-01-03T22:00", times.last())
        assertEquals(1 + 30, times.size)
        assertNull(Presents.next(at("2027-01-03T22:00")))
    }

    @Test
    fun `the shift only moves the second part`() {
        assertEquals("2026-12-28T04:00", from("2026-12-28T02:10", shift = 1).first())
        assertEquals(listOf("2026-12-30T03:00", "2026-12-30T07:00"), from("2026-12-30T00:30", shift = 1).take(2))
        // An hour earlier is the same as 3 later: 1h, 5h, 9h...
        assertEquals(listOf("2026-12-30T05:00", "2026-12-30T09:00"), from("2026-12-30T00:30", shift = 3).take(2))
        assertTrue((0..3).all { shift -> from("2026-12-28T02:10", shift).last() < "2027-01-04T02:00" })
    }

    @Test
    fun `an hour that was left out stays out in the second part`() {
        val slots = Presents.everySlot - Presents.next(at("2026-12-28T01:00"))!!.slot // 2h
        assertEquals("2026-12-28T04:00", read(Presents.next(at("2026-12-28T01:00"), slots = slots)!!.time))
        assertEquals("2026-12-31T06:00", read(Presents.next(at("2026-12-31T01:00"), slots = slots)!!.time))
        assertNull(Presents.next(at("2026-12-28T01:00"), slots = emptySet()))
    }

    @Test
    fun `the day to choose from has the hours of the part that is on`() {
        fun hours(time: String, shift: Int = 0) = Presents.dayOf(Presents.next(at(time), shift)!!, shift).map { read(it.time).substring(11, 13).toInt() }.sorted()
        assertEquals((0..22 step 2).toList(), hours("2026-12-28T12:00"))
        assertEquals(listOf(2, 6, 10, 14, 18, 22), hours("2026-12-31T12:00"))
        assertEquals(listOf(3, 7, 11, 15, 19, 23), hours("2026-12-31T12:00", shift = 1))
    }

    @Test
    fun `progress runs from one present to the next`() {
        val next = Presents.next(at("2026-12-28T04:00"))!!
        assertEquals(0f, Presents.progress(at("2026-12-28T04:00"), next))
        assertEquals(0.5f, Presents.progress(at("2026-12-28T05:00"), next))
        val later = Presents.next(at("2026-12-31T06:00"))!!
        assertEquals(0.25f, Presents.progress(at("2026-12-31T07:00"), later))
    }
}
