package com.gerenciadordecontas.ui.shop

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.price
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.components.Bar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.FruitChip
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.everyText
import com.gerenciadordecontas.ui.longDayText
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** The most remarkable things that the shops have done, and how often each fruit comes. */
@Composable
internal fun RecordsList(past: ShopPast, now: State<Long>, onOpenFruit: (Fruit) -> Unit) {
    val records = past.records
    var shop by rememberSaveable { mutableStateOf(Shop.NORMAL) }
    val ranking = remember(past, shop) {
        FruitCatalog.rotating.mapNotNull { fruit -> past.chances.count(fruit, shop)?.let { fruit to it } }
            .filter { (_, count) -> count.times > 0 }
            .sortedByDescending { (_, count) -> count.times.toDouble() / count.changes }
    }
    val rarest = remember(past) {
        FruitCatalog.rotating.map { fruit -> fruit to past.history.times(fruit).count { it.shop == Shop.NORMAL } }
            .filter { (_, times) -> times > 0 }
            .minByOrNull { (_, times) -> times }
    }
    val missing = remember(past) {
        FruitCatalog.rotating.mapNotNull { fruit -> past.history.last(fruit).latest?.let { fruit to it.until } }.minByOrNull { (_, until) -> until }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        records.dearest?.let { sale ->
            item("dearest") {
                Record(
                    R.drawable.ic_beli,
                    stringResource(R.string.record_dearest),
                    stringResource(R.string.record_dearest_text, stringResource(R.string.price_beli, TradeValue.compact(sale.price))),
                    saleText(sale, now.value),
                    sale.fruits,
                    onOpenFruit,
                )
            }
        }
        records.fullest?.let { sale ->
            item("fullest") {
                val size = sale.fruits.size + sale.unknown.size
                Record(
                    R.drawable.ic_shop,
                    stringResource(R.string.record_fullest),
                    pluralStringResource(R.plurals.record_fullest_text, size, size),
                    saleText(sale, now.value),
                    sale.fruits,
                    onOpenFruit,
                )
            }
        }
        records.bestDay?.let { day ->
            item("day") {
                Record(
                    R.drawable.ic_star,
                    stringResource(R.string.record_day),
                    pluralStringResource(R.plurals.record_day_text, day.fruits.size, day.fruits.size),
                    longDayText(day.date),
                    day.fruits,
                    onOpenFruit,
                )
            }
        }
        records.longestWait?.let { wait ->
            item("wait") {
                Record(
                    R.drawable.ic_hourglass,
                    stringResource(R.string.record_wait),
                    stringResource(R.string.record_wait_text, wait.fruit.name, everyText(wait.lengthMs), stringResource(wait.shop.where)),
                    stringResource(R.string.from_to, dateText(wait.from, now.value), dateText(wait.until, now.value)),
                    listOf(wait.fruit),
                    onOpenFruit,
                )
            }
        }
        records.longestStreak?.let { streak ->
            item("streak") {
                Record(
                    R.drawable.ic_sparkle,
                    stringResource(R.string.record_streak),
                    stringResource(R.string.record_streak_text, streak.fruit.name, streak.changes, stringResource(streak.shop.where)),
                    momentText(streak.from, now.value),
                    listOf(streak.fruit),
                    onOpenFruit,
                )
            }
        }
        rarest?.let { (fruit, times) ->
            item("rarest") {
                val since = remember(past) { past.history.of(Shop.NORMAL).last().at }
                Record(
                    R.drawable.ic_trophy,
                    stringResource(R.string.record_rarest),
                    pluralStringResource(R.plurals.record_rarest_text, times, fruit.name, times),
                    stringResource(R.string.record_since, dateText(since, now.value)),
                    listOf(fruit),
                    onOpenFruit,
                )
            }
        }
        missing?.let { (fruit, until) ->
            item("missing") {
                Record(
                    R.drawable.ic_history,
                    stringResource(R.string.record_missing),
                    stringResource(R.string.record_missing_text, fruit.name, agoText(now.value - until)),
                    note = null,
                    listOf(fruit),
                    onOpenFruit,
                )
            }
        }
        item("ranking") {
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle(stringResource(R.string.record_ranking), color = shop.color)
                Text(stringResource(R.string.record_ranking_text), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in Shop.entries) {
                        FilterBlock(stringResource(option.title), option == shop, { shop = option }, color = option.color)
                    }
                }
            }
        }
        if (ranking.isEmpty()) {
            item("no ranking") {
                Text(stringResource(R.string.chance_shop_unknown), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
            }
        } else {
            val longest = ranking.first().second.let { it.times.toFloat() / it.changes }
            items(ranking, key = { (fruit, _) -> fruit.id }) { (fruit, count) ->
                val share = count.times.toDouble() / count.changes
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onOpenFruit(fruit) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FruitBlock(fruit, 36.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row {
                            Text(fruit.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(percentText(share), style = MaterialTheme.typography.titleSmall)
                        }
                        Bar(share.toFloat() / longest, shop.mark, height = 8.dp, track = false)
                    }
                }
            }
        }
    }
}

/** "Loja normal  ·  2/7, 9h". */
@Composable
private fun saleText(sale: Sale, now: Long): String = stringResource(sale.shop.title) + "  ·  " + momentText(sale.at, now)

@Composable
private fun Record(
    @DrawableRes icon: Int,
    title: String,
    text: String,
    note: String?,
    fruits: List<Fruit>,
    onOpenFruit: (Fruit) -> Unit,
) {
    BlockCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Palette.Gold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(painterResource(icon), null, Modifier.size(23.dp), tint = Palette.Gold) }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.labelMedium, color = Palette.Gold)
                    Text(text, style = MaterialTheme.typography.titleMedium)
                    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (fruit in fruits) FruitChip(fruit, onClick = { onOpenFruit(fruit) })
            }
        }
    }
}
