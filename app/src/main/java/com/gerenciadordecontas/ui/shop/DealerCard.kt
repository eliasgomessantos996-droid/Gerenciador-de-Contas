package com.gerenciadordecontas.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopChances
import com.gerenciadordecontas.domain.StockGrade
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.price
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.FruitRow
import com.gerenciadordecontas.ui.components.ItemTile
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.timer.ClockCard
import com.gerenciadordecontas.ui.timer.ClockTime
import com.gerenciadordecontas.ui.timer.ClockTimes

/** One of the shops: when it changes, how good what it has is, every fruit and what it had before. */
@Composable
internal fun DealerCard(
    shop: Shop,
    now: State<Long>,
    stock: StockState,
    chances: ShopChances?,
    marks: Map<String, FruitMark>,
    beli: Long?,
    notices: Set<Int>,
    onChooseNotices: (Set<Int>) -> Unit,
    wishes: List<Fruit>,
    onOpenFruit: (Fruit) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val next by remember(shop) { derivedStateOf { shop.nextChange(now.value) } }
    val freshness by remember(shop, stock.stocks) { derivedStateOf { stock.freshness(shop, now.value) } }
    val onSale by remember(shop, stock.stocks) { derivedStateOf { stock.stocks?.likely(shop, now.value) } }
    val before by remember(shop, stock.stocks) { derivedStateOf { stock.stocks?.previous(shop, now.value).orEmpty() } }
    val changed = clockText(next - shop.cycleMs)
    val status = when {
        freshness == Freshness.NEW -> null
        freshness == Freshness.REPEATED -> stringResource(R.string.shop_repeated, changed)
        freshness == Freshness.UNCHANGED -> stringResource(R.string.shop_unchanged, changed)
        stock.problem != null -> null // A card of its own tells it.
        freshness == Freshness.LATE -> stringResource(R.string.shop_late, changed)
        else -> stringResource(if (stock.isReading) R.string.shop_reading else R.string.shop_waiting)
    }
    ClockCard(
        title = stringResource(shop.title),
        icon = shop.icon,
        color = shop.color,
        next = next,
        now = { now.value },
        progress = { shop.progress(now.value) },
        bell = stringResource(if (shop == Shop.NORMAL) R.string.shop_normal_notice else R.string.shop_mirage_notice),
        ringing = notices.isNotEmpty(),
        onRing = { onChooseNotices(if (it) shop.everyChange else emptySet()) },
        modifier = modifier,
        content = {
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (status != null) Text(status, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                onSale?.let { stock ->
                    val share = remember(chances, stock) { chances?.shareAsGood(shop, stock.fruits) }
                    if (share != null) GradeLine(share)
                    OnSale(stock.fruits, marks, wishes, beli, onOpenFruit)
                    if (stock.unknown.isNotEmpty()) {
                        Text(
                            stringResource(R.string.shop_unknown, stock.unknown.joinToString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Fog,
                        )
                    }
                }
                if (before.isNotEmpty()) Before(before)
                GuideLink(shop, onOpenGuide)
            }
        },
    ) {
        Text(stringResource(R.string.shop_times), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        ClockTimes(
            shop.nextDay(next - 1).map { change ->
                val position = shop.position(change)
                ClockTime(
                    time = change,
                    isNext = change == next,
                    rings = position in notices,
                    description = stringResource(R.string.shop_notice_at, clockText(change)),
                    onRing = { onChooseNotices(if (it) notices + position else notices - position) },
                )
            },
            color = shop.color,
        )
    }
}

/** How often the shop has something as good, from 0 to 1. */
@Composable
private fun GradeLine(share: Double) {
    val grade = StockGrade.of(share)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(grade.label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Palette.Abyss,
            modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(grade.color).padding(horizontal = 9.dp, vertical = 4.dp),
        )
        Text(gradeText(share), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
    }
}

/** The fruits with what they cost in the game and, below, what they are worth in a trade. */
@Composable
private fun OnSale(fruits: List<Fruit>, marks: Map<String, FruitMark>, wishes: List<Fruit>, beli: Long?, onOpen: (Fruit) -> Unit) {
    val gap = 8
    val columns = ((LocalWindowInfo.current.containerDpSize.width.value.toInt() - 60 + gap) / (92 + gap)).coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(gap.dp)) {
        fruits.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (fruit in row) {
                    ItemTile(
                        fruit,
                        onClick = { onOpen(fruit) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        wished = fruit in wishes,
                        footer = { Prices(fruit, marks[fruit.id]?.value, beli) },
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The price is green when the user can pay it. */
@Composable
private fun Prices(fruit: Fruit, value: Long?, beli: Long?) {
    val style = MaterialTheme.typography.labelMedium
    fruit.beli?.let { price ->
        Text(
            stringResource(R.string.price_beli, TradeValue.compact(price.toLong())),
            style = style,
            color = if (beli != null && beli >= price) Palette.Sea else Palette.Foam,
            maxLines = 1,
        )
    }
    if (value != null) Text(TradeValue.compact(value), style = style.copy(fontWeight = FontWeight.Bold), color = Palette.Gold, maxLines = 1)
}

@Composable
private fun Before(fruits: List<Fruit>) {
    val description = stringResource(R.string.shop_before, fruits.joinToString { it.name })
    Row(
        Modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.shop_before_label), style = MaterialTheme.typography.labelMedium, color = Palette.Fog)
        FruitRow(fruits, max = MAX_BEFORE, size = 28.dp)
    }
}

private const val MAX_BEFORE = 7

/** Where to buy: the dealers of the normal shop, or how to find the island. */
@Composable
private fun GuideLink(shop: Shop, onOpen: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 40.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_explore), null, Modifier.size(20.dp), tint = shop.color)
        Text(
            stringResource(shop.guide),
            style = MaterialTheme.typography.titleSmall,
            color = shop.color,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(18.dp), tint = Palette.Fog)
    }
}
