package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownTest {

    private val rolledAt = 1_800_000_000_000L
    private val readyAt = Cooldown.readyAt(rolledAt)

    @Test
    fun `blocks for exactly two hours`() {
        assertEquals(2 * 60 * 60 * 1000L, readyAt - rolledAt)
        assertFalse(Cooldown.isReady(readyAt, rolledAt))
        assertFalse(Cooldown.isReady(readyAt, readyAt - 1))
        assertTrue(Cooldown.isReady(readyAt, readyAt))
        assertTrue(Cooldown.isReady(readyAt, readyAt + 86_400_000))
    }

    @Test
    fun `an account that never rolled is available`() {
        assertTrue(Cooldown.isReady(null, rolledAt))
        assertEquals(0, Cooldown.remaining(null, rolledAt))
        assertEquals(1f, Cooldown.progress(null, rolledAt))
    }

    @Test
    fun `never waits more than two hours if the clock goes back`() {
        assertEquals(Cooldown.DURATION_MS, Cooldown.remaining(readyAt, rolledAt - 86_400_000))
    }

    @Test
    fun `progress goes from zero to one`() {
        assertEquals(0f, Cooldown.progress(readyAt, rolledAt), 0f)
        assertEquals(0.5f, Cooldown.progress(readyAt, rolledAt + 3_600_000), 0.0001f)
        assertEquals(1f, Cooldown.progress(readyAt, readyAt), 0f)
    }

    @Test
    fun `countdown text only reaches zero when it is over`() {
        assertEquals("2:00:00", formatCountdown(Cooldown.DURATION_MS))
        assertEquals("2:00:00", formatCountdown(Cooldown.DURATION_MS - 999))
        assertEquals("1:59:59", formatCountdown(Cooldown.DURATION_MS - 1000))
        assertEquals("1:00:00", formatCountdown(3_600_000))
        assertEquals("0:59:59", formatCountdown(3_599_000))
        assertEquals("0:00:01", formatCountdown(1))
        assertEquals("0:00:00", formatCountdown(0))
    }
}
