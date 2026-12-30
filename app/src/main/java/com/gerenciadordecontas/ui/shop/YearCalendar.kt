package com.gerenciadordecontas.ui.shop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopHistory
import com.gerenciadordecontas.domain.dateOf
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.LegendItem
import com.gerenciadordecontas.ui.dayTitle
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.rememberToday
import com.gerenciadordecontas.ui.shortMonthText
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private const val MONTHS = 12
private const val DAYS = 31

/** The last twelve months, a row for each, with the days on which the fruit came. A tap tells about a day. */
@Composable
internal fun YearCalendar(
    /** When the fruit was on sale, the latest first and at least once. */
    times: List<SaleTime>,
    history: ShopHistory,
    now: State<Long>,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = rememberToday(now)
    val first = YearMonth.from(today).minusMonths(MONTHS - 1L)
    val days = remember(times) { times.groupBy { dateOf(it.at, zone) } }
    val known = remember(history) { Shop.entries.flatMap { history.of(it) }.filter { it.isComplete }.mapTo(mutableSetOf()) { dateOf(it.at, zone) } }
    var selected by rememberSaveable(stateSaver = DateSaver) { mutableStateOf(days.keys.max()) }
    val shown = remember(days, first) { days.filterKeys { YearMonth.from(it) >= first } }

    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(stringResource(R.string.calendar_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(
                    pluralStringResource(R.plurals.calendar_days, shown.size, shown.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Mist,
                )
            }
            Days(first, today, days, known, selected, onSelect = { selected = it })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (shop in Shop.entries) LegendItem(shop.mark, stringResource(shop.title))
                if (shown.values.any { all -> all.any { it.shop == null } }) LegendItem(eitherMark, stringResource(R.string.calendar_either))
                LegendItem(unknownDay, stringResource(R.string.history_unwritten))
            }
            HorizontalDivider(color = Palette.Line.copy(alpha = 0.6f))
            DayDetails(selected, days[selected].orEmpty(), isKnown = selected in known, today)
        }
    }
}

private val DateSaver = Saver<LocalDate, Long>(save = { it.toEpochDay() }, restore = { LocalDate.ofEpochDay(it) })

/** One of the two shops, and nobody knows which. */
private val eitherMark = Palette.Fog
private val quietDay = Palette.HullHigh
private val unknownDay = Color(0xFF0C1825)

@Composable
private fun Days(
    first: YearMonth,
    today: LocalDate,
    days: Map<LocalDate, List<SaleTime>>,
    known: Set<LocalDate>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = Palette.Fog)
    val months = remember(first) { List(MONTHS) { first.plusMonths(it.toLong()) } }
    val names = remember(months, style) { months.map { measurer.measure(shortMonthText(it), style) } }
    val numbers = remember(style) { listOf(1, 5, 10, 15, 20, 25, 30).map { it to measurer.measure(it.toString(), style) } }
    val density = LocalDensity.current
    val rowHeight = with(density) { maxOf(16.dp.toPx(), names.first().size.height.toFloat()) }
    val left = with(density) { names.maxOf { it.size.width } + 8.dp.toPx() }
    val top = with(density) { numbers.first().second.size.height + 5.dp.toPx() }
    val description = stringResource(R.string.calendar_description)
    val latestDays by rememberUpdatedState(days)

    /** The day under the finger or, when it is close, the one on which the fruit came. */
    fun dayAt(position: Offset, width: Float): LocalDate? {
        val month = months[((position.y - top) / rowHeight).toInt().coerceIn(0, MONTHS - 1)]
        val day = ((position.x - left) / ((width - left) / DAYS)).toInt().coerceIn(0, month.lengthOfMonth() - 1) + 1
        val touched = month.atDay(day)
        val near = (1..NEAR_DAYS).asSequence().flatMap { sequenceOf(touched.minusDays(it.toLong()), touched.plusDays(it.toLong())) }
            .filter { YearMonth.from(it) == month }
        return (sequenceOf(touched) + near).firstOrNull { it in latestDays } ?: touched.takeIf { it <= today }
    }
    fun select(position: Offset, width: Int) {
        val day = dayAt(position, width.toFloat()) ?: return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onSelect(day)
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(with(density) { (top + rowHeight * MONTHS).toDp() })
            .pointerInput(months) { detectTapGestures { select(it, size.width) } }
            .semantics { contentDescription = description },
    ) {
        val column = (size.width - left) / DAYS
        val gap = 2.dp.toPx().coerceAtMost(column * 0.25f)
        val corner = CornerRadius(2.dp.toPx())
        val cell = Size(column - gap, rowHeight - 2.dp.toPx())
        for ((day, text) in numbers) {
            val x = left + (day - 1) * column + (cell.width - text.size.width) / 2
            drawText(text, topLeft = Offset(x.coerceAtMost(size.width - text.size.width), 0f))
        }
        months.forEachIndexed { row, month ->
            val y = top + row * rowHeight
            drawText(names[row], topLeft = Offset(0f, y + (cell.height - names[row].size.height) / 2))
            for (day in 1..month.lengthOfMonth()) {
                val date = month.atDay(day)
                if (date > today) break
                val at = Offset(left + (day - 1) * column, y)
                val shops = days[date]?.mapTo(mutableSetOf()) { it.shop }
                when {
                    shops == null -> drawRoundRect(if (date in known) quietDay else unknownDay, at, cell, corner)
                    shops.size == 1 -> drawRoundRect(shops.first()?.mark ?: eitherMark, at, cell, corner)
                    else -> {
                        // One above the other, always in the same order.
                        val sorted = shops.sortedWith(nullsLast())
                        val part = Size(cell.width, (cell.height - (sorted.size - 1) * 1.dp.toPx()) / sorted.size)
                        sorted.forEachIndexed { index, shop ->
                            drawRoundRect(shop?.mark ?: eitherMark, at.copy(y = y + index * (part.height + 1.dp.toPx())), part, corner)
                        }
                    }
                }
                if (date == selected) {
                    val line = 1.5.dp.toPx()
                    drawRoundRect(
                        Palette.Foam,
                        Offset(at.x - line, at.y - line),
                        Size(cell.width + 2 * line, cell.height + 2 * line),
                        CornerRadius(3.5.dp.toPx()),
                        Stroke(line),
                    )
                }
            }
        }
    }
}

/** How far from the finger, in days, a day on which the fruit came is still what the user meant. */
private const val NEAR_DAYS = 3

@Composable
private fun DayDetails(day: LocalDate, times: List<SaleTime>, isKnown: Boolean, today: LocalDate) {
    Column(Modifier.heightIn(min = 62.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(dayTitle(day, today), style = MaterialTheme.typography.titleSmall)
        if (times.isEmpty()) {
            Text(
                stringResource(if (isKnown) R.string.calendar_did_not_come else R.string.history_unwritten),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
            )
        }
        for ((shop, all) in times.sortedBy { it.at }.groupBy { it.shop }.toSortedMap(nullsLast())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(shop?.mark ?: eitherMark))
                Text(
                    stringResource(
                        R.string.calendar_came,
                        stringResource(shop?.title ?: R.string.calendar_either),
                        LocalResources.current.and(all.map { hourText(it.at) }),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Mist,
                )
            }
        }
    }
}
