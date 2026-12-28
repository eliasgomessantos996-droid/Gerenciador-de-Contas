package com.gerenciadordecontas.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.BrazilianPortuguese
import java.text.NumberFormat
import java.util.Date

/** "16:42" or "4:42 PM", as set on the phone. */
@Composable
fun clockText(time: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(time))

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

fun groupedNumber(value: Int): String = NumberFormat.getIntegerInstance(BrazilianPortuguese).format(value)
