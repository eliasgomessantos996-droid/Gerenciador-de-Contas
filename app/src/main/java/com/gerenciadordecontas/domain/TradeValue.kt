package com.gerenciadordecontas.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

/** Trade values, written the way players write them: 850K, 7,5M, 1,2B. */
object TradeValue {

    enum class Scale(val factor: Long) { K(1_000), M(1_000_000), B(1_000_000_000) }

    const val MAX = 999_999_999_999

    private val symbols = DecimalFormatSymbols(BrazilianPortuguese)

    /**
     * Reads what was typed, with the [scale] chosen next to it. A letter in the text wins over [scale], and so does a
     * number that is already written in full, such as 7.500.000. Null when it is not a value.
     */
    fun parse(text: String, scale: Scale): Long? {
        val typed = text.filterNot { it.isWhitespace() }.lowercase()
        val letter = Scale.entries.firstOrNull { typed.endsWith(it.name.lowercase()) }
        val number = if (letter == null) typed else typed.dropLast(1)
        if (number.isEmpty() || number.any { it !in "0123456789.," }) return null
        val value = when {
            grouped.matches(number) -> BigDecimal(number.filter(Char::isDigit))
            else -> {
                val decimalAt = number.indexOfLast { it == ',' || it == '.' }
                val whole = (if (decimalAt < 0) number else number.take(decimalAt)).filter(Char::isDigit)
                val decimals = if (decimalAt < 0) "" else number.drop(decimalAt + 1)
                val exact = BigDecimal(whole.ifEmpty { "0" } + "." + decimals.ifEmpty { "0" })
                if (letter == null && whole.length > 6) exact else exact * (letter ?: scale).factor.toBigDecimal()
            }
        }.setScale(0, RoundingMode.HALF_UP)
        return if (value.signum() > 0 && value <= MAX.toBigDecimal()) value.toLong() else null
    }

    /** 7.500.000 or 7,500,000: at least two separators, always the same one, with three digits after each. */
    private val grouped = Regex("""\d{1,3}(\.\d{3}){2,}|\d{1,3}(,\d{3}){2,}""")

    /** "7,5M", with two decimals at most. */
    fun compact(value: Long): String {
        val scale = scaleOf(value) ?: return value.toString()
        return decimal(value.toBigDecimal().divide(scale.factor.toBigDecimal(), 2, RoundingMode.HALF_UP)) + scale.name
    }

    /** What goes in the field to edit [value]: the number and its letter, without losing any digit. */
    fun toEdit(value: Long): Pair<String, Scale> {
        val scale = scaleOf(value) ?: Scale.K
        return decimal(value.toBigDecimal().divide(scale.factor.toBigDecimal())) to scale
    }

    private fun scaleOf(value: Long): Scale? {
        // 999.999.999 reads better as 1B than as 1000M.
        return Scale.entries.lastOrNull { value >= it.factor - it.factor / 200_000 }
    }

    private fun decimal(value: BigDecimal): String = DecimalFormat("0.#########", symbols).format(value)
}
