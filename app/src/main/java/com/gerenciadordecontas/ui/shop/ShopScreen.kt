package com.gerenciadordecontas.ui.shop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.timer.ClockCard
import com.gerenciadordecontas.ui.timer.ClockTime
import com.gerenciadordecontas.ui.timer.ClockTimes

/** What each shop is selling, when it changes, when to give notice, and the fruits the user is looking for. */
@Composable
fun ShopScreen(
    now: State<Long>,
    stock: StockState,
    marks: Map<String, FruitMark>,
    notices: Map<Shop, Set<Int>>,
    onChooseNotices: (Shop, Set<Int>) -> Unit,
    wishes: List<Fruit>,
    onChooseWishes: () -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(
            stringResource(R.string.shop_title),
            onBack,
            subtitle = stock.stocks?.let { stringResource(R.string.shop_read, agoText(now.value - it.readAt)) },
        ) { RefreshButton(stock.isReading, onRefresh) }
        LazyColumn(
            contentPadding = screenPadding(top = 4.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // While it tries again, the notice stays: it would only blink.
            stock.problem?.let { item("problem") { ProblemCard(it, onRefresh, Modifier.animateItem()) } }
            for (shop in Shop.entries) {
                item(shop) {
                    Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle(
                            stringResource(if (shop == Shop.NORMAL) R.string.shop_normal_section else R.string.shop_mirage_section),
                            Modifier.padding(start = 4.dp, top = 6.dp),
                            color = shop.color,
                        )
                        ShopSection(
                            shop = shop,
                            now = now,
                            stock = stock,
                            marks = marks,
                            notices = notices[shop].orEmpty(),
                            onChooseNotices = { onChooseNotices(shop, it) },
                            wishes = wishes,
                            onOpenFruit = onOpenFruit,
                        )
                    }
                }
            }
            item("wishes") { Wishes(wishes, onChooseWishes, onOpenFruit) }
            item("credit") {
                Text(
                    stringResource(R.string.shop_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Fog,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun RefreshButton(isReading: Boolean, onRefresh: () -> Unit) {
    val turn = if (isReading) {
        rememberInfiniteTransition(label = "refresh")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn").value
    } else {
        0f
    }
    IconBlock(
        R.drawable.ic_refresh,
        stringResource(R.string.shop_refresh),
        onRefresh,
        tint = Palette.Mist,
        background = Palette.Hull,
        iconModifier = Modifier.rotate(turn),
    )
}

@Composable
private fun ProblemCard(problem: StockState.Problem, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val (title, text) = when (problem) {
        StockState.Problem.NO_ANSWER -> R.string.shop_offline_title to R.string.shop_offline_text
        StockState.Problem.NOT_UNDERSTOOD -> R.string.shop_unavailable_title to R.string.shop_unavailable_text
    }
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(painterResource(R.drawable.ic_offline), null, Modifier.size(26.dp), tint = Palette.Gold)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                }
            }
            SoftButton(stringResource(R.string.shop_retry), onRetry, Modifier.fillMaxWidth(), icon = R.drawable.ic_refresh, color = Palette.Gold)
        }
    }
}

// --- One shop

@Composable
private fun ShopSection(
    shop: Shop,
    now: State<Long>,
    stock: StockState,
    marks: Map<String, FruitMark>,
    notices: Set<Int>,
    onChooseNotices: (Set<Int>) -> Unit,
    wishes: List<Fruit>,
    onOpenFruit: (Fruit) -> Unit,
) {
    val next by remember(shop) { derivedStateOf { shop.nextChange(now.value) } }
    val onSale by remember(shop, stock.stocks) { derivedStateOf { stock.stocks?.current(shop, now.value) } }
    val before by remember(shop, stock.stocks) { derivedStateOf { stock.stocks?.previous(shop, now.value).orEmpty() } }
    val status = when {
        onSale != null || stock.problem != null -> null // A card of its own tells the problem.
        stock.isReading -> R.string.shop_reading
        else -> R.string.shop_waiting
    }
    val notes = listOfNotNull(
        onSale?.unknown?.ifEmpty { null }?.let { stringResource(R.string.shop_unknown, it.joinToString()) },
        before.ifEmpty { null }?.let { fruits -> stringResource(R.string.shop_before, fruits.joinToString { it.name }) },
        if (shop == Shop.MIRAGE) stringResource(R.string.shop_mirage_text) else null,
    )
    ClockCard(
        title = stringResource(R.string.shop_changes_in),
        icon = shop.icon,
        color = shop.color,
        next = next,
        now = { now.value },
        progress = { shop.progress(now.value) },
        bell = stringResource(if (shop == Shop.NORMAL) R.string.shop_normal_notice else R.string.shop_mirage_notice),
        ringing = notices.isNotEmpty(),
        onRing = { onChooseNotices(if (it) shop.everyChange else emptySet()) },
        content = {
            if (onSale == null && status == null && notes.isEmpty()) return@ClockCard
            Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status != null) Text(stringResource(status), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                onSale?.fruits?.let { fruits ->
                    val wished = fruits.filter { it in wishes }
                    if (wished.isNotEmpty()) WishedOnSale(wished)
                    OnSale(fruits, marks, wishes, onOpenFruit)
                }
                for (note in notes) Text(note, style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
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

@Composable
private fun WishedOnSale(fruits: List<Fruit>) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_heart_fill), null, Modifier.size(18.dp), tint = Palette.Heart)
        Text(
            pluralStringResource(R.plurals.shop_has_wished, fruits.size, LocalResources.current.and(fruits.map { it.name })),
            style = MaterialTheme.typography.titleSmall,
            color = Palette.Heart,
        )
    }
}

/** The fruits with what they cost in the game and, below, what they are worth in a trade. */
@Composable
private fun OnSale(fruits: List<Fruit>, marks: Map<String, FruitMark>, wishes: List<Fruit>, onOpen: (Fruit) -> Unit) {
    val gap = 8
    val columns = ((LocalConfiguration.current.screenWidthDp - 60 + gap) / (92 + gap)).coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(gap.dp)) {
        fruits.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (fruit in row) {
                    FruitTile(
                        fruit,
                        onClick = { onOpen(fruit) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        wished = fruit in wishes,
                        footer = { Prices(fruit, marks[fruit.id]?.value) },
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Prices(fruit: Fruit, value: Long?) {
    val style = MaterialTheme.typography.labelMedium
    fruit.beli?.let { Text(stringResource(R.string.price_beli, TradeValue.compact(it.toLong())), style = style, color = Palette.Foam, maxLines = 1) }
    if (value != null) Text(TradeValue.compact(value), style = style.copy(fontWeight = FontWeight.Bold), color = Palette.Gold, maxLines = 1)
}

// --- Wish list

@Composable
private fun Wishes(wishes: List<Fruit>, onChoose: () -> Unit, onOpenFruit: (Fruit) -> Unit) {
    BlockCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.wishes), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (wishes.isEmpty()) R.string.wishes_empty else R.string.wishes_text),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
            )
            if (wishes.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (fruit in wishes) FruitChip(fruit, onClick = { onOpenFruit(fruit) })
                }
            }
            SoftButton(
                stringResource(if (wishes.isEmpty()) R.string.wishes_choose else R.string.wishes_change),
                onChoose,
                icon = R.drawable.ic_heart_fill,
                color = Palette.Heart,
            )
        }
    }
}

/** A fruit with its name, in a list that flows like text. */
@Composable
internal fun FruitChip(fruit: Fruit, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(lerp(Palette.Hull, fruit.rarity.color, 0.2f))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FruitImage(fruit, Modifier.size(32.dp))
        Text(fruit.name, style = MaterialTheme.typography.labelLarge)
    }
}
