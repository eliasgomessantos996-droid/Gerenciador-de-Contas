package com.gerenciadordecontas.ui.shop

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.BrazilianPortuguese
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.Bar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.floating
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.everyText
import com.gerenciadordecontas.ui.fruits.WishButton
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.monthText
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Everything about one fruit in the shops: whether it is there, how likely it is to come and every time it came. */
@Composable
fun FruitHistoryScreen(
    fruit: Fruit,
    wished: Boolean,
    /** Null until it is read. */
    past: ShopPast?,
    now: State<Long>,
    onWish: (Boolean) -> Unit,
    /** The page of the fruit, with what it is worth and its attacks. */
    onOpenFruit: () -> Unit,
    /** The history of another one. */
    onOpenOther: (Fruit) -> Unit,
    onBack: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val times = remember(past, fruit) { past?.history?.times(fruit).orEmpty() }
    val months = remember(times) { times.groupBy { YearMonth.from(Instant.ofEpochMilli(it.at).atZone(zone)) } }
    val sales = remember(past) { Shop.entries.associateWith { shop -> past?.history?.of(shop).orEmpty().associateBy { it.at } } }
    val reveal = rememberReveal(past != null)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(fruit.name, onBack, subtitle = stringResource(R.string.fruit_in_shops)) { WishButton(wished, onWish) }
        if (past == null) return@Column
        LazyColumn(
            contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("now") { Now(fruit, past, now, onOpenFruit, Modifier.reveal(reveal, 0)) }
            item("chances") { Chances(fruit, past, now, Modifier.reveal(reveal, 1)) }
            items(Shop.entries, key = { it }) { shop -> InShop(fruit, shop, past, now, Modifier.reveal(reveal, shop.ordinal + 2)) }
            if (times.isNotEmpty()) {
                item("calendar") { YearCalendar(times, past.history, now, Modifier.reveal(reveal, 4)) }
                item("every time") {
                    SectionTitle(
                        stringResource(R.string.every_time),
                        Modifier.padding(top = 14.dp, bottom = 2.dp),
                        count = times.size,
                        color = fruit.rarity.color,
                    )
                }
            }
            for ((month, inMonth) in months) {
                item("month $month") {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                        Text(
                            monthText(month).replaceFirstChar { it.titlecase(BrazilianPortuguese) },
                            style = MaterialTheme.typography.titleSmall,
                            color = Palette.Mist,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Text(
                            pluralStringResource(R.plurals.times, inMonth.size, inMonth.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Fog,
                        )
                    }
                }
                items(inMonth, key = { "${it.shop} ${it.at}" }, contentType = { "time" }) { time ->
                    TimeRow(time, fruit, time.shop?.let { sales.getValue(it)[time.at] }, now, onOpenOther)
                }
            }
        }
    }
}

/** Whether it is on sale and, if not, since when. */
@Composable
private fun Now(fruit: Fruit, past: ShopPast, now: State<Long>, onOpenFruit: () -> Unit, modifier: Modifier = Modifier) {
    val color = fruit.rarity.color
    val shape = RoundedCornerShape(24.dp)
    val last = remember(past, fruit) { past.history.last(fruit) }
    val latest = last.latest
    val shops = last.inShop.filterValues { now.value < it.until }.keys
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(Palette.Hull, color, 0.12f), lerp(Palette.Hull, color, 0.34f))))
            .border(1.dp, color.copy(alpha = 0.45f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    shops.isNotEmpty() -> {
                        Text(stringResource(shops.whereNow), style = MaterialTheme.typography.headlineSmall, color = Palette.Sea)
                        val until = last.inShop.filterKeys { it in shops }.values.maxOf { it.until }
                        Text(
                            stringResource(R.string.shop_leaves_in, formatCountdown(until - now.value)),
                            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                            color = Palette.Mist,
                        )
                    }
                    latest == null -> {
                        Text(stringResource(R.string.past_never), style = MaterialTheme.typography.headlineSmall)
                        past.chances.count(fruit, Shop.NORMAL)?.since?.let {
                            Text(
                                stringResource(R.string.record_since, dateText(it, now.value)),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Palette.Mist,
                            )
                        }
                    }
                    else -> {
                        Text(stringResource(R.string.fruit_away, agoText(now.value - latest.until)), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.fruit_last_at, momentText(latest.at, now.value), stringResource(latest.shop.where)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Mist,
                        )
                    }
                }
            }
            ItemImage(fruit, Modifier.size(104.dp).glow(color, strength = 0.42f, spread = 0.52f).floating())
        }
        if (past.isGone(fruit, now.value)) {
            Text(stringResource(R.string.fruit_gone), style = MaterialTheme.typography.bodyMedium, color = Palette.Gold)
        }
        SoftButton(stringResource(R.string.see_fruit), onOpenFruit, Modifier.fillMaxWidth(), icon = R.drawable.ic_fruit_fill)
    }
}

private val spans = listOf(1 to R.string.in_24_hours, 7 to R.string.in_7_days, 30 to R.string.in_30_days)

/** How likely it is to come to any of the shops in the next days. */
@Composable
private fun Chances(fruit: Fruit, past: ShopPast, now: State<Long>, modifier: Modifier = Modifier) {
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.fruit_chance), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            val shares = remember(past, fruit) { spans.mapNotNull { (days, label) -> past.chance(fruit, days * DAY_MS, now.value)?.let { label to it } } }
            for ((label, share) in shares) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row {
                        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist, modifier = Modifier.weight(1f))
                        Text(percentText(share), style = MaterialTheme.typography.titleSmall)
                    }
                    Bar(share.toFloat(), Palette.Gold)
                }
            }
            Text(
                stringResource(
                    when {
                        shares.isNotEmpty() -> R.string.fruit_chance_note
                        past.isGone(fruit, now.value) -> R.string.fruit_chance_gone
                        else -> R.string.fruit_chance_unknown
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Fog,
            )
        }
    }
}

/** What one of the shops did with it. */
@Composable
private fun InShop(fruit: Fruit, shop: Shop, past: ShopPast, now: State<Long>, modifier: Modifier = Modifier) {
    val count = remember(past, fruit) { past.chances.count(fruit, shop) }
    val last = remember(past, fruit) { past.history.last(fruit).inShop[shop] }
    val wait = remember(past, fruit) { past.history.waits(fruit, shop).maxByOrNull { it.lengthMs } }
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(shop.icon), null, Modifier.size(22.dp), tint = shop.color)
                Text(
                    stringResource(shop.title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (count != null && count.times > 0) {
                    Text(
                        pluralStringResource(R.plurals.times, count.times, groupedNumber(count.times)),
                        style = MaterialTheme.typography.titleSmall,
                        color = shop.color,
                    )
                }
            }
            Text(
                if (count == null) stringResource(R.string.chance_shop_unknown) else chanceText(count, shop),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
            )
            if (last != null || count?.times != 0) {
                Fact(R.string.history_last) {
                    when {
                        last == null -> stringResource(R.string.history_unwritten)
                        now.value < last.until -> stringResource(R.string.history_now)
                        else -> momentText(last.at, now.value) + "  ·  " + agoText(now.value - last.until)
                    }
                }
            }
            if (wait != null) {
                Fact(R.string.record_wait) {
                    everyText(wait.lengthMs) + "  ·  " + stringResource(R.string.from_to, dateText(wait.from, now.value), dateText(wait.until, now.value))
                }
            }
            val note = when {
                count == null || count.times == 0 -> null
                count.since == null -> stringResource(R.string.count_by_site)
                count.isBack -> stringResource(R.string.count_since_return, dateText(count.since, now.value))
                else -> stringResource(R.string.count_since, dateText(count.since, now.value))
            }
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
        }
    }
}

@Composable
private fun Fact(@StringRes label: Int, value: @Composable () -> String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = Palette.Fog)
        Text(value(), style = MaterialTheme.typography.bodyMedium)
    }
}

/** One of the times that it came, with what came along. */
@Composable
private fun TimeRow(time: SaleTime, fruit: Fruit, sale: Sale?, now: State<Long>, onOpenOther: (Fruit) -> Unit) {
    val isOnSale by remember(time) { derivedStateOf { now.value < time.until } }
    BlockCard(padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.heightIn(min = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painterResource(time.shop?.icon ?: R.drawable.ic_history),
                stringResource(time.shop?.title ?: R.string.in_either),
                Modifier.size(20.dp),
                tint = time.shop?.color ?: Palette.Mist,
            )
            Column {
                Text(momentText(time.at, now.value), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                if (isOnSale) Text(stringResource(R.string.history_now), style = MaterialTheme.typography.labelSmall, color = Palette.Sea)
            }
            Others(sale?.fruits.orEmpty() - fruit, onOpenOther, Modifier.weight(1f))
        }
    }
}

/** As many of the [fruits] as there is room for, with the number of the ones that did not fit. */
@Composable
private fun Others(fruits: List<Fruit>, onOpen: (Fruit) -> Unit, modifier: Modifier = Modifier) {
    val size = 32.dp
    val gap = 5.dp
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterEnd) {
        val room = ((maxWidth + gap) / (size + gap)).toInt()
        val shown = if (fruits.size <= room) fruits else fruits.take((room - 1).coerceAtLeast(0))
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            for (fruit in shown) {
                FruitBlock(
                    fruit,
                    size,
                    Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { onOpen(fruit) }
                        .semantics { contentDescription = fruit.name },
                )
            }
            if (shown.size < fruits.size) {
                Text("+${fruits.size - shown.size}", style = MaterialTheme.typography.labelMedium, color = Palette.Mist, maxLines = 1)
            }
        }
    }
}
