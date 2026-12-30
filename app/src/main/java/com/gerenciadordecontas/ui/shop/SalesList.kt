package com.gerenciadordecontas.ui.shop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.SaleDay
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.byDay
import com.gerenciadordecontas.domain.days
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.EmptyState
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.dayTitle
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.rememberToday
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.shortDateText
import com.gerenciadordecontas.ui.shortMonthText
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private sealed interface HistoryRow {
    data class Day(val day: SaleDay) : HistoryRow

    /** Days of which nothing is known, from the first to the last one. */
    data class Gap(val from: LocalDate, val until: LocalDate) : HistoryRow
}

/** The [days], the latest first, with what is missing between them and until [today]. */
private fun rowsOf(days: List<SaleDay>, today: LocalDate): List<HistoryRow> = buildList {
    var following = today // The day may have just started, with no change in it yet.
    for (day in days) {
        val next = day.date.plusDays(1)
        if (next < following) add(HistoryRow.Gap(next, following.minusDays(1)))
        add(HistoryRow.Day(day))
        following = day.date
    }
}

/** Every change of the [shop] or, with a [query], only those that brought the fruit. */
@Composable
internal fun SalesList(shop: Shop, past: ShopPast, now: State<Long>, query: String, onOpenFruit: (Fruit) -> Unit) {
    val today = rememberToday(now)
    val change by remember(shop) { derivedStateOf { shop.lastChange(now.value) } }
    val searched = remember(query) { if (query.isBlank()) null else FruitCatalog.rotating.filter { it.matches(query) } }
    val rows = remember(past, shop, searched, change, today) {
        val zone = ZoneId.systemDefault()
        if (searched == null) {
            rowsOf(past.history.days(shop, change, zone), today)
        } else {
            past.history.of(shop).filter { sale -> sale.fruits.any { it in searched } }.byDay(zone).map { HistoryRow.Day(it) }
        }
    }
    val months = remember(rows) {
        rows.withIndex().filter { it.value is HistoryRow.Day }.groupBy { YearMonth.from((it.value as HistoryRow.Day).day.date) }
            .mapValues { (_, rows) -> rows.first().index }
    }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(query) { list.scrollToItem(0) }

    Column(Modifier.fillMaxSize()) {
        if (months.size > 1) {
            val first by remember(rows) { derivedStateOf { rows.getOrNull(list.firstVisibleItemIndex - 1) ?: rows.first() } }
            val shown = when (val row = first) {
                is HistoryRow.Day -> YearMonth.from(row.day.date)
                is HistoryRow.Gap -> YearMonth.from(row.until)
            }
            Months(months.keys.toList(), shown, onSelect = { month -> scope.launch { list.scrollToItem(months.getValue(month) + 1) } })
        }
        LazyColumn(
            Modifier.weight(1f),
            list,
            contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Always there, so that the position of the rows does not depend on it.
            item("head") { Head(shop, past, searched, rows.sumOf { (it as? HistoryRow.Day)?.day?.sales?.size ?: 0 }, now, onOpenFruit) }
            items(rows, key = { if (it is HistoryRow.Day) "day ${it.day.date}" else "gap ${(it as HistoryRow.Gap).from}" }, contentType = { it::class }) { row ->
                when (row) {
                    is HistoryRow.Day -> DayCard(shop, row.day, today, now, searched, onOpenFruit)
                    is HistoryRow.Gap -> GapLine(row)
                }
            }
            if (searched == null && rows.isNotEmpty()) {
                item("end") {
                    Text(
                        stringResource(if (shop == Shop.NORMAL) R.string.history_end_normal else R.string.history_end_mirage),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Fog,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
    }
}

/** Jumps to a month. */
@Composable
private fun Months(months: List<YearMonth>, shown: YearMonth, onSelect: (YearMonth) -> Unit) {
    val row = rememberLazyListState()
    LaunchedEffect(shown) {
        val index = months.indexOf(shown)
        // With the one before it in sight, so that it is clear that there are more on both sides.
        if (index >= 0) row.animateScrollToItem((index - 1).coerceAtLeast(0))
    }
    LazyRow(
        Modifier.selectableGroup().padding(bottom = 12.dp),
        row,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(months, key = { it.toString() }) { month ->
            FilterBlock(shortMonthText(month), selected = month == shown, onClick = { onSelect(month) }, color = Palette.Mist)
        }
    }
}

/** What the search found, or why there is nothing yet. */
@Composable
private fun Head(shop: Shop, past: ShopPast, searched: List<Fruit>?, times: Int, now: State<Long>, onOpenFruit: (Fruit) -> Unit) {
    val text = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    when {
        searched == null && times == 0 -> EmptyState(
            title = stringResource(R.string.history_empty_title),
            text = stringResource(if (shop == Shop.MIRAGE) R.string.history_empty_mirage else R.string.history_empty_text),
            modifier = Modifier.padding(top = 40.dp),
            picture = { Icon(painterResource(shop.icon), null, Modifier.size(64.dp), tint = shop.color) },
        )
        searched == null -> Unit
        searched.isEmpty() -> Text(stringResource(R.string.fruits_not_found), text, Palette.Mist, style = MaterialTheme.typography.bodyLarge)
        searched.size > MAX_SEARCHED -> Text(
            pluralStringResource(R.plurals.history_found, times, groupedNumber(times)),
            text,
            Palette.Mist,
            style = MaterialTheme.typography.bodyLarge,
        )
        else -> Column(text, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (fruit in searched) {
                val came = remember(past, fruit, shop) { past.history.times(fruit).count { it.shop == shop } }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { onOpenFruit(fruit) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FruitBlock(fruit, 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(fruit.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (came == 0) {
                                stringResource(R.string.history_found_none, stringResource(shop.where))
                            } else {
                                pluralStringResource(R.plurals.history_came, came, groupedNumber(came), stringResource(shop.where))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Mist,
                        )
                    }
                    Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
                }
            }
        }
    }
}

private const val MAX_SEARCHED = 3

@Composable
private fun DayCard(shop: Shop, day: SaleDay, today: LocalDate, now: State<Long>, searched: List<Fruit>?, onOpenFruit: (Fruit) -> Unit) {
    BlockCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(dayTitle(day.date, today), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            for (sale in day.sales) SaleRow(shop, sale, now, searched, onOpenFruit)
            if (day.missing.isNotEmpty()) {
                Text(
                    stringResource(R.string.history_missing, LocalResources.current.and(day.missing.map { hourText(it) })),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Fog,
                )
            }
        }
    }
}

@Composable
private fun SaleRow(shop: Shop, sale: Sale, now: State<Long>, searched: List<Fruit>?, onOpenFruit: (Fruit) -> Unit) {
    val isOnSale by remember(sale) { derivedStateOf { now.value < sale.at + shop.cycleMs } }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.widthIn(min = 46.dp).heightIn(min = 38.dp), verticalArrangement = Arrangement.Center) {
            Text(hourText(sale.at), style = MaterialTheme.typography.titleSmall, color = if (isOnSale) Palette.Sea else shop.color)
            if (isOnSale) Text(stringResource(R.string.history_now), style = MaterialTheme.typography.labelSmall, color = Palette.Sea)
        }
        FlowRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            for (fruit in sale.fruits) {
                FruitBlock(
                    fruit,
                    38.dp,
                    Modifier
                        .alpha(if (searched == null || fruit in searched) 1f else 0.35f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClickLabel = fruit.name, role = Role.Button) { onOpenFruit(fruit) }
                        .semantics { contentDescription = fruit.name },
                )
            }
            for (name in sale.unknown) Text(name, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            if (!sale.isComplete) Text(stringResource(R.string.history_incomplete), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
        }
    }
}

@Composable
private fun GapLine(gap: HistoryRow.Gap) {
    val from = shortDateText(gap.from)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = Palette.Line)
        Text(
            if (gap.from == gap.until) stringResource(R.string.history_gap_day, from)
            else stringResource(R.string.history_gap, from, shortDateText(gap.until)),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Fog,
        )
        HorizontalDivider(Modifier.weight(1f), color = Palette.Line)
    }
}
