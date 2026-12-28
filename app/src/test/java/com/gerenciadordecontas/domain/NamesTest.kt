package com.gerenciadordecontas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NamesTest {

    @Test
    fun `numbers are ordered by value`() {
        val expected = listOf("conta 1", "conta 2", "conta 10", "conta 10b", "conta 100")
        assertEquals(expected, expected.shuffled().sortedWith(NaturalOrder()))
    }

    @Test
    fun `case and accents do not change the order`() {
        assertEquals(listOf("Água", "alt", "Beta", "çara"), listOf("çara", "Beta", "alt", "Água").sortedWith(NaturalOrder()))
    }

    @Test
    fun `huge numbers are fine`() {
        val names = listOf("x99999999999999999999999999", "x100000000000000000000000000")
        assertEquals(names, names.reversed().sortedWith(NaturalOrder()))
    }

    @Test
    fun `the block shows the number or the initials`() {
        assertEquals("07", monogram("farm_07"))
        assertEquals("123", monogram("conta123"))
        assertEquals("MC", monogram("minha conta"))
        assertEquals("K", monogram("kitsune2026"))
        assertEquals("A", monogram("_alt"))
        assertEquals("?", monogram("___"))
    }
}
