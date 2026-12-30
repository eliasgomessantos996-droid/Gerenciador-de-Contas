package com.gerenciadordecontas.ui

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.BrazilianPortuguese
import com.gerenciadordecontas.domain.ValueList
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.roundToInt

/** "Kitsune, Dough e Portal". */
fun Resources.and(names: List<String>): String = join(names, R.string.and)

/** "Kitsune, Dough ou Portal". */
fun Resources.either(names: List<String>): String = join(names, R.string.either)

private fun Resources.join(names: List<String>, @StringRes last: Int): String =
    if (names.size < 2) names.joinToString() else getString(last, names.dropLast(1).joinToString(), names.last())

/** "16:42" or "4:42 PM", as set on the phone. */
@Composable
fun clockText(time: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(time))

/** "13h" or "1 PM", for times that are on the hour. */
@Composable
fun hourText(time: Long): String {
    val local = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
    return when {
        local.minute != 0 -> clockText(time) // A few places in the world are half an hour off.
        DateFormat.is24HourFormat(LocalContext.current) -> stringResource(R.string.hours, local.hour)
        else -> DateTimeFormatter.ofPattern("h a", BrazilianPortuguese).format(local)
    }
}

/** "30/12". */
fun dayText(time: Long): String = DateTimeFormatter.ofPattern("d/M", BrazilianPortuguese).format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

/** "30/12/26". */
fun fullDayText(time: Long): String =
    DateTimeFormatter.ofPattern("d/M/yy", BrazilianPortuguese).format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))

/** "Sábado, 26 de dezembro". */
fun longDayText(day: LocalDate): String =
    DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BrazilianPortuguese).format(day).replaceFirstChar { it.titlecase(BrazilianPortuguese) }

/** Changes at midnight. */
@Composable
fun rememberToday(now: State<Long>): LocalDate {
    val zone = remember { ZoneId.systemDefault() }
    val today by remember { derivedStateOf { Instant.ofEpochMilli(now.value).atZone(zone).toLocalDate() } }
    return today
}

/** "Hoje", "Ontem" or "Sábado, 26 de dezembro". */
@Composable
fun dayTitle(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.today)
    today.minusDays(1) -> stringResource(R.string.yesterday)
    else -> longDayText(date)
}

/** "há 12 min". */
@Composable
fun agoText(elapsedMs: Long): String {
    val minutes = elapsedMs.coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> stringResource(R.string.ago_now)
        minutes < 60 -> stringResource(R.string.ago_minutes, minutes)
        minutes < 24 * 60 -> stringResource(R.string.ago_hours, minutes / 60)
        else -> (minutes / (24 * 60)).toInt().let { pluralStringResource(R.plurals.ago_days, it, it) }
    }
}

/** "2h", "1h 05min" or "35 min", without the seconds. */
@Composable
fun durationText(durationMs: Long): String {
    val minutes = (durationMs + 59_999) / 60_000
    return when {
        durationMs < 60_000 -> stringResource(R.string.less_than_a_minute)
        minutes < 60 -> stringResource(R.string.minutes, minutes)
        minutes % 60 == 0L -> stringResource(R.string.hours, minutes / 60)
        else -> stringResource(R.string.hours_minutes, minutes / 60, minutes % 60)
    }
}

fun groupedNumber(value: Number): String = NumberFormat.getIntegerInstance(BrazilianPortuguese).format(value)

/**
 * "35%", "4,2%" or "0,43%": more digits the smaller it is, because that is where they matter. What is almost certain
 * is "99,9%", and not "100%".
 */
fun percentText(share: Double): String {
    val percent = share * 100
    val isAlmostCertain = percent >= 99.5 && share < 1
    val decimals = when {
        isAlmostCertain -> 1
        percent >= 10 -> 0
        percent >= 1 -> 1
        else -> 2
    }
    val format = NumberFormat.getNumberInstance(BrazilianPortuguese).apply {
        maximumFractionDigits = decimals
        if (isAlmostCertain) roundingMode = RoundingMode.DOWN
    }
    return format.format(percent) + "%"
}

/** "11 horas" or "39 dias", for something that happens once in a while. */
@Composable
fun everyText(ms: Long): String {
    val hours = (ms / 3_600_000.0).roundToInt()
    return if (hours < 48) stringResource(R.string.every_hours, hours) else stringResource(R.string.every_days, (hours / 24.0).roundToInt())
}

/** "28/12", for a day of the last months. */
fun shortDateText(day: LocalDate): String = DateTimeFormatter.ofPattern("d/M", BrazilianPortuguese).format(day)

/** "dez" or, in January, "jan 26", so that the turn of the year can be seen. */
fun shortMonthText(month: YearMonth): String =
    DateTimeFormatter.ofPattern(if (month.monthValue == 1) "MMM yy" else "MMM", BrazilianPortuguese).format(month).replace(".", "")

/** "dezembro de 2025". */
fun monthText(month: YearMonth): String = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BrazilianPortuguese).format(month)

private const val DAY_MS = 24 * 3_600_000L

/** "anotado há 3 dias". */
@Composable
fun valuedText(elapsedMs: Long): String {
    val days = (elapsedMs / DAY_MS).toInt()
    return if (days < 1) stringResource(R.string.valued_today) else pluralStringResource(R.plurals.valued_days_ago, days, days)
}

/** After this long without internet, the table has probably changed. */
private const val OLD_TABLE_DAYS = 14

/** "Tabela do Vulcan, atualizada há 5 min" or, while the app has not read it even once, where the [ValueList] comes from. */
@Composable
fun tableText(readAt: Long?, now: Long): String {
    val source = if (readAt == null) stringResource(R.string.table_wiki, listDateText()) else stringResource(R.string.table_read, agoText(now - readAt))
    val since = readAt ?: ValueList.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return if (now - since < OLD_TABLE_DAYS * DAY_MS) source else source + ". " + stringResource(R.string.table_old)
}

/** "28/12/2026", the day of the [ValueList]. */
fun listDateText(): String = DateTimeFormatter.ofPattern("dd/MM/yyyy", BrazilianPortuguese).format(ValueList.date)
