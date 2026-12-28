package com.gerenciadordecontas.domain

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** The app speaks only Brazilian Portuguese, whatever the phone is set to. */
val BrazilianPortuguese: Locale = Locale.forLanguageTag("pt-BR")

private val accents = Regex("\\p{Mn}+")

/** Lower case and without accents, so that "agua" finds "Água". */
fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(accents, "").lowercase(Locale.ROOT)

/** The words of a text that went through [foldForSearch], without the punctuation around them. */
internal fun String.words(): List<String> = split(notInAWord).filter { it.isNotEmpty() }

private val notInAWord = Regex("[^\\p{L}\\p{N}]+")

/** Orders names the way people do: "conta2" before "conta10", ignoring case and accents. */
class NaturalOrder : Comparator<String> {

    private val chunks = Regex("\\d+|\\D+")
    private val collator = Collator.getInstance(BrazilianPortuguese).apply { strength = Collator.PRIMARY }

    override fun compare(a: String, b: String): Int {
        val left = chunks.findAll(a).map { it.value }.toList()
        val right = chunks.findAll(b).map { it.value }.toList()
        for ((x, y) in left.zip(right)) {
            val order = if (x[0].isDigit() && y[0].isDigit()) compareNumbers(x, y) else collator.compare(x, y)
            if (order != 0) return order
        }
        return left.size.compareTo(right.size).takeIf { it != 0 } ?: a.compareTo(b)
    }

    /** Compares digits as text, so a name with an absurdly long number cannot overflow. */
    private fun compareNumbers(x: String, y: String): Int {
        val a = x.trimStart('0')
        val b = y.trimStart('0')
        return a.length.compareTo(b.length).takeIf { it != 0 } ?: a.compareTo(b)
    }
}

/**
 * One to three characters that tell accounts apart at a glance. Secondary accounts tend to share a name and
 * differ by a number ("farm_07"), so a short number at the end wins over the initials.
 */
fun monogram(name: String): String {
    val number = name.trim().takeLastWhile { it.isDigit() }
    if (number.length in 1..3) return number
    val initials = name.split(' ').mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
    return if (initials.isEmpty()) "?" else initials.take(2).joinToString("").uppercase(BrazilianPortuguese)
}
