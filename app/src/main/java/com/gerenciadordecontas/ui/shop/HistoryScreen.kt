package com.gerenciadordecontas.ui.shop

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.LastTimes
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopChances
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.flow.first

/** The parts of the [HistoryScreen]. */
enum class HistoryView(@param:StringRes val label: Int) {
    LAST(R.string.history_last),
    NORMAL(R.string.shop_normal),
    MIRAGE(R.string.shop_mirage),
    RECORDS(R.string.shop_records);

    val shop: Shop?
        get() = when (this) {
            NORMAL -> Shop.NORMAL
            MIRAGE -> Shop.MIRAGE
            else -> null
        }

    val color: Color get() = shop?.color ?: if (this == RECORDS) Palette.Gold else Palette.Foam
}

/** What the shops have sold: when each fruit was last there, every change of each shop, and the records. */
@Composable
fun HistoryScreen(
    /** Null until it is read. */
    past: ShopPast?,
    now: State<Long>,
    wishes: List<Fruit>,
    start: HistoryView,
    /** Whether the user came here to type the name of a fruit. */
    opensKeyboard: Boolean,
    onOpenFruit: (Fruit) -> Unit,
    onBack: () -> Unit,
) {
    var view by rememberSaveable { mutableStateOf(start) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    var hasOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (opensKeyboard && !hasOpened) focus.requestFocus()
        hasOpened = true
    }
    val count = remember(past) { past?.history?.let { history -> Shop.entries.sumOf { history.of(it).size } } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            stringResource(R.string.history_title),
            onBack,
            subtitle = count?.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.history_count, it, groupedNumber(it)) },
        )
        SearchField(
            query,
            {
                query = it
                if (view == HistoryView.RECORDS && it.isNotBlank()) view = HistoryView.LAST // There is nothing to search in the records.
            },
            stringResource(R.string.history_search),
            Modifier.padding(horizontal = 16.dp).focusRequester(focus),
        )
        val views = rememberScrollState()
        LaunchedEffect(view) {
            val end = snapshotFlow { views.maxValue }.first { it != Int.MAX_VALUE } // Until they are measured.
            views.animateScrollTo(end * view.ordinal / HistoryView.entries.lastIndex)
        }
        Row(
            Modifier
                .horizontalScroll(views)
                .selectableGroup()
                .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in HistoryView.entries) {
                FilterBlock(
                    stringResource(option.label),
                    selected = option == view,
                    onClick = {
                        view = option
                        if (option == HistoryView.RECORDS) query = ""
                    },
                    color = option.color,
                )
            }
        }
        if (past != null) {
            Crossfade(view, Modifier.weight(1f), label = "view") { shown ->
                when (shown) {
                    HistoryView.LAST -> LastTimesList(past, now, query, wishes, onOpenFruit)
                    HistoryView.NORMAL -> SalesList(Shop.NORMAL, past, now, query, onOpenFruit)
                    HistoryView.MIRAGE -> SalesList(Shop.MIRAGE, past, now, query, onOpenFruit)
                    HistoryView.RECORDS -> RecordsList(past, now, onOpenFruit)
                }
            }
        }
    }
}

/** Why the search found nothing in what the shops sell in turns. */
@Composable
private fun NotFound(query: String) {
    val fruit = remember(query) { FruitCatalog.all.firstOrNull { it.isNamed(query) } }
    val text = when {
        fruit == null -> stringResource(R.string.fruits_not_found)
        fruit.isAlwaysSold -> stringResource(R.string.history_always, fruit.name)
        else -> stringResource(R.string.history_mutation, fruit.name)
    }
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Palette.Mist, modifier = Modifier.padding(vertical = 24.dp))
}

// --- When each fruit was last there

private enum class LastOrder(@param:StringRes val label: Int, val comparator: Comparator<Pair<Fruit, LastTimes>>) {
    RAREST(R.string.sort_rarest, compareBy(RarestFirst) { it.first }),

    /** Those that never came have been away for the longest. */
    AWAY(R.string.sort_away, compareBy<Pair<Fruit, LastTimes>> { it.second.latest?.until ?: 0L }.thenBy(RarestFirst) { it.first }),
    RECENT(R.string.sort_recent, compareByDescending<Pair<Fruit, LastTimes>> { it.second.latest?.until ?: 0L }.thenBy(RarestFirst) { it.first }),
}

@Composable
private fun LastTimesList(past: ShopPast, now: State<Long>, query: String, wishes: List<Fruit>, onOpenFruit: (Fruit) -> Unit) {
    var order by rememberSaveable { mutableStateOf(LastOrder.RAREST) }
    val shown = remember(past, query, order) {
        FruitCatalog.rotating.filter { it.matches(query) }.map { it to past.history.last(it) }.sortedWith(order.comparator)
    }
    val list = rememberLazyListState()
    LaunchedEffect(query, order) { list.scrollToItem(0) }
    LazyColumn(
        Modifier.fillMaxSize(),
        list,
        contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (shown.isEmpty()) {
            item("nothing") { NotFound(query) }
        } else if (query.isBlank()) {
            item("order") {
                SoftButton(
                    stringResource(order.label),
                    { order = LastOrder.entries[(order.ordinal + 1) % LastOrder.entries.size] },
                    Modifier.fillMaxWidth(),
                    icon = R.drawable.ic_sort,
                    color = Palette.Mist,
                )
            }
        }
        items(shown, key = { (fruit, _) -> fruit.id }) { (fruit, last) ->
            LastTimeCard(fruit, last, past.chances, now, fruit in wishes, { onOpenFruit(fruit) }, Modifier.animateItem())
        }
    }
}

@Composable
private fun LastTimeCard(
    fruit: Fruit,
    last: LastTimes,
    chances: ShopChances,
    now: State<Long>,
    wished: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BlockCard(modifier, onClick, padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FruitBlock(fruit, 54.dp, wished = wished)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(fruit.name, style = MaterialTheme.typography.titleMedium)
                for (shop in Shop.entries) {
                    LastTimeLine(shop, last.inShop[shop], now, never = chances.count(fruit, shop)?.takeIf { it.times == 0 }?.since)
                }
                last.inEither?.let { LastTimeLine(shop = null, it, now) }
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
        }
    }
}

/** "28/12, 13h  há 2 dias". A [shop] that is null is one of the two, and nobody knows which. */
@Composable
internal fun LastTimeLine(shop: Shop?, last: SaleTime?, now: State<Long>, modifier: Modifier = Modifier, never: Long? = null) {
    val style = MaterialTheme.typography.bodyMedium
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val name = shop?.let { stringResource(it.title) }
        Icon(
            painterResource(shop?.icon ?: R.drawable.ic_history),
            name ?: stringResource(R.string.in_either),
            Modifier.size(17.dp),
            tint = shop?.color ?: Palette.Mist,
        )
        when {
            last == null -> Text(
                if (never == null) stringResource(R.string.history_unwritten) else stringResource(R.string.history_never, dateText(never, now.value)),
                style = style,
                color = Palette.Fog,
            )
            now.value < last.until -> Text(stringResource(R.string.history_on_sale, hourText(last.until)), style = style, color = Palette.Sea)
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(momentText(last.at, now.value), style = style)
                Text(agoText(now.value - last.until), style = style, color = Palette.Mist)
                if (shop == null) Text(stringResource(R.string.in_either), style = style, color = Palette.Fog)
            }
        }
    }
}
