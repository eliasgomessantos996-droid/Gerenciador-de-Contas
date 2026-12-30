package com.gerenciadordecontas.ui.shop

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.BestOnSale
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.best
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.domain.wishedInShop
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.ProblemNotice
import com.gerenciadordecontas.ui.components.RefreshButton
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SearchButton
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.floating
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.pressScale
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.timer.NoticeWarning
import com.gerenciadordecontas.ui.timer.noticesEnabled

/** Where the shops lead to. */
@Immutable
class ShopLinks(
    val onFruit: (Fruit) -> Unit = {},
    /** Every time that the fruit came. */
    val onPast: (Fruit) -> Unit = {},
    val onSearch: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onRecords: () -> Unit = {},
    val onRobux: () -> Unit = {},
    val onWishes: () -> Unit = {},
)

/** The tab of the shops: what they are selling, how good that is, and what the user is looking for. */
@Composable
fun ShopScreen(
    now: State<Long>,
    stock: StockState,
    /** Null until it is read. */
    past: ShopPast?,
    marks: Map<String, FruitMark>,
    accounts: List<Account>,
    notices: Map<Shop, Set<Int>>,
    onChooseNotices: (Shop, Set<Int>) -> Unit,
    options: ShopNoticeOptions,
    onChooseOptions: (ShopNoticeOptions) -> Unit,
    /** How much beli the user has. Null if they never typed it. */
    beli: Long?,
    onBeli: (Long?) -> Unit,
    links: ShopLinks,
    onRefresh: () -> Unit,
    onShare: () -> Unit,
    onAddWidget: () -> Unit,
    list: LazyListState = rememberLazyListState(),
) {
    val wishes = remember(marks) { marks.wishedInShop() }
    val onSale by remember(stock.stocks) { derivedStateOf { stock.stocks?.current(now.value).orEmpty() } }
    val best = remember(onSale, wishes) { onSale.best(wishes) }
    val reveal = rememberReveal()
    var typingBeli by rememberSaveable { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf<Shop?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = screenPadding(bottom = DockHeight + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("title") {
            Column {
                ScreenTitle(
                    title = stringResource(R.string.tab_shop),
                    subtitle = stock.stocks?.let { stringResource(R.string.shop_read, agoText(now.value - it.readAt)) },
                    modifier = Modifier.padding(bottom = 14.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onSale.isNotEmpty()) {
                            IconBlock(R.drawable.ic_share, stringResource(R.string.shop_share), onShare, tint = Palette.Mist, background = Palette.Hull)
                        }
                        RefreshButton(R.string.shop_refresh, stock.isReading, onRefresh)
                    }
                }
                // While it tries again, the notice stays: it would only blink.
                ProblemNotice(stock.problem, R.string.shop_offline_title, R.string.shop_offline_text, R.string.shop_unavailable_text, onRefresh)
                SearchButton(stringResource(R.string.shop_search), links.onSearch)
                Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Shortcut(R.drawable.ic_history, stringResource(R.string.shop_history), Palette.Tide, links.onHistory)
                    Shortcut(R.drawable.ic_trophy, stringResource(R.string.shop_records), Palette.Gold, links.onRecords)
                    Shortcut(R.drawable.ic_premium, stringResource(R.string.shop_robux), Palette.Sea, links.onRobux)
                }
            }
        }
        if (best != null) {
            item("best") {
                BestCard(best, marks[best.fruit.id]?.value, accounts, now, { links.onFruit(best.fruit) }, Modifier.animateItem().reveal(reveal, 0))
            }
        }
        for (shop in Shop.entries) {
            item(shop) {
                DealerCard(
                    shop = shop,
                    now = now,
                    stock = stock,
                    chances = past?.chances,
                    marks = marks,
                    beli = beli,
                    notices = notices[shop].orEmpty(),
                    onChooseNotices = { onChooseNotices(shop, it) },
                    wishes = wishes,
                    onOpenFruit = links.onFruit,
                    onOpenGuide = { guide = shop },
                    modifier = Modifier.animateItem().reveal(reveal, shop.ordinal + 1),
                )
            }
        }
        item("wishes") { WishesCard(wishes, onSale, past, now, links.onPast, links.onWishes, Modifier.animateItem().reveal(reveal, 3)) }
        item("beli") { BeliCard(beli, onSale, best, onEdit = { typingBeli = true }, Modifier.animateItem()) }
        item("notices") {
            val areOn = notices.values.any { it.isNotEmpty() }
            Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NoticesCard(
                    options = options,
                    wishes = wishes,
                    areOn = areOn,
                    onChoose = onChooseOptions,
                    onChooseWishes = links.onWishes,
                    onAddWidget = onAddWidget,
                )
                if ((areOn || options.lastCall || options.pinned) && !noticesEnabled()) NoticeWarning(stringResource(R.string.shop_notices_blocked))
            }
        }
        item("credit") {
            Text(
                stringResource(R.string.shop_credit),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Fog,
                modifier = Modifier.animateItem().padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }

    if (typingBeli) BeliSheet(beli, onBeli, onDismiss = { typingBeli = false })
    guide?.let { ShopGuide(it, onDismiss = { guide = null }) }
}

/** One of the places the shop leads to, under the search. */
@Composable
private fun RowScope.Shortcut(@DrawableRes icon: Int, text: String, color: Color, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(17.dp)
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressScale(interactions, pressed = 0.94f)
            .clip(shape)
            .background(Palette.Hull)
            .border(1.dp, Palette.Line.copy(alpha = 0.55f), shape)
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color)
        val style = MaterialTheme.typography.titleSmall
        Text(
            text,
            style = style,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
    }
}

/** Glows in the colour of its rarity, because it is what the user came to see. */
@Composable
private fun BestCard(
    best: BestOnSale,
    value: Long?,
    accounts: List<Account>,
    now: State<Long>,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fruit = best.fruit
    val color = fruit.rarity.color
    val shape = RoundedCornerShape(24.dp)
    val interactions = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressScale(interactions)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(Palette.Hull, color, 0.12f), lerp(Palette.Hull, color, 0.38f))))
            .border(1.dp, color.copy(alpha = 0.55f), shape)
            .clickable(interactions, ripple(color = color), role = Role.Button, onClick = onOpen)
            .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val note = if (best.isWished) Palette.Heart else Palette.Gold
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(if (best.isWished) R.drawable.ic_heart_fill else R.drawable.ic_sparkle), null, Modifier.size(17.dp), tint = note)
                Text(
                    stringResource(if (best.isWished) R.string.shop_best_wished else R.string.shop_best),
                    style = MaterialTheme.typography.labelMedium,
                    color = note,
                )
            }
            Text(fruit.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 2.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                StatusLine(stringResource(best.shop.title), best.shop.color)
                Text(
                    stringResource(R.string.shop_leaves_in, formatCountdown(best.shop.nextChange(now.value) - now.value)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = Palette.Mist,
                )
            }
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fruit.beli?.let {
                    Text(stringResource(R.string.price_beli, groupedNumber(it)), style = MaterialTheme.typography.titleSmall, color = Palette.Sea)
                }
                if (value != null) {
                    Text(
                        stringResource(R.string.shop_worth, TradeValue.compact(value)),
                        style = MaterialTheme.typography.titleSmall,
                        color = Palette.Gold,
                    )
                }
            }
            Text(ownersText(fruit, accounts), style = MaterialTheme.typography.bodySmall, color = Palette.Mist, modifier = Modifier.padding(top = 6.dp))
        }
        ItemImage(fruit, Modifier.size(116.dp).glow(color, strength = 0.45f, spread = 0.52f).floating())
    }
}

/** "Você já tem 3, em farm_01, farm_02 e mais 1". */
@Composable
private fun ownersText(fruit: Fruit, accounts: List<Account>): String {
    val owners = remember(fruit, accounts) { accounts.filter { it.quantityOf(fruit.id) > 0 } }
    if (owners.isEmpty()) return stringResource(R.string.nobody_has_it)
    val shown = if (owners.size > MAX_OWNERS) owners.take(MAX_OWNERS - 1) else owners
    val names = shown.map { it.name } + listOfNotNull((owners.size - shown.size).takeIf { it > 0 }?.let { stringResource(R.string.shop_more, it) })
    return stringResource(R.string.shop_owned, owners.sumOf { it.quantityOf(fruit.id) }, LocalResources.current.and(names))
}

private const val MAX_OWNERS = 3
