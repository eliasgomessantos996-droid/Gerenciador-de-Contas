package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.TradeValue.Scale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TradeValueTest {

    @Test
    fun `reads a number with the letter chosen next to it`() {
        assertEquals(7_500_000L, TradeValue.parse("7,5", Scale.M))
        assertEquals(7_500_000L, TradeValue.parse("7.5", Scale.M))
        assertEquals(850_000L, TradeValue.parse("850", Scale.K))
        assertEquals(1_250_000_000L, TradeValue.parse(" 1,25 ", Scale.B))
        assertEquals(500_000L, TradeValue.parse(",5", Scale.M))
        assertEquals(7_000_000L, TradeValue.parse("7,", Scale.M))
    }

    @Test
    fun `a letter in the text wins`() {
        assertEquals(850_000L, TradeValue.parse("850k", Scale.M))
        assertEquals(1_200_000_000L, TradeValue.parse("1.2 B", Scale.K))
    }

    @Test
    fun `a number written in full is taken as it is`() {
        assertEquals(7_500_000L, TradeValue.parse("7.500.000", Scale.M))
        assertEquals(7_500_000L, TradeValue.parse("7,500,000", Scale.M))
        assertEquals(12_345_678L, TradeValue.parse("12345678", Scale.B))
        assertEquals(1_234_500_000L, TradeValue.parse("1.234,5", Scale.M))
    }

    @Test
    fun `refuses what is not a value`() {
        for (text in listOf("", " ", "0", "0,0", "abc", "7,5x", "-3", "k")) assertNull(text, TradeValue.parse(text, Scale.M))
        assertNull("more than any fruit is worth", TradeValue.parse("5000", Scale.B))
    }

    @Test
    fun `is written short`() {
        assertEquals("850", TradeValue.compact(850))
        assertEquals("1K", TradeValue.compact(1_000))
        assertEquals("7,5M", TradeValue.compact(7_500_000))
        assertEquals("12,35M", TradeValue.compact(12_345_678))
        assertEquals("1M", TradeValue.compact(999_999))
        assertEquals("999,99K", TradeValue.compact(999_990))
        assertEquals("1B", TradeValue.compact(999_999_999))
        assertEquals("1,25B", TradeValue.compact(1_250_000_000))
    }

    @Test
    fun `editing a value starts from the very same number`() {
        for (value in listOf(1L, 850, 1_000, 7_500, 850_000, 999_999, 7_500_000, 12_345_678, 999_999_999, 1_234_567_890, TradeValue.MAX)) {
            val (text, scale) = TradeValue.toEdit(value)
            assertEquals("$value as $text $scale", value, TradeValue.parse(text, scale))
        }
        assertEquals("7,5" to Scale.M, TradeValue.toEdit(7_500_000))
    }
}
