package com.gerenciadordecontas.ui.fruits

import android.content.res.Resources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.Move
import com.gerenciadordecontas.domain.Moves
import com.gerenciadordecontas.domain.RollStats
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.parseMoves
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.sharedBlock
import com.gerenciadordecontas.ui.edgeToEdge
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.shop.chanceText
import com.gerenciadordecontas.ui.shop.color
import com.gerenciadordecontas.ui.shop.icon
import com.gerenciadordecontas.ui.shop.lastTimeText
import com.gerenciadordecontas.ui.shop.title
import com.gerenciadordecontas.ui.tableText
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The attacks of every fruit, read from the app the first time they are needed. */
object FruitMoves {
    @Volatile
    private var all: Map<String, Moves>? = null

    fun load(resources: Resources): Map<String, Moves> =
        all ?: parseMoves(resources.openRawResource(R.raw.moves).bufferedReader().readText()).also { all = it }
}

/** Everything about one fruit: what it is worth, how likely it is, its attacks and which accounts have it. */
@Composable
fun FruitScreen(
    fruit: Fruit,
    mark: FruitMark,
    /** When the table of values was read, as in the [com.gerenciadordecontas.domain.ValueTable]. */
    tableReadAt: Long?,
    accounts: List<Account>,
    stats: RollStats,
    /** Null until it is read. */
    past: ShopPast?,
    now: State<Long>,
    onBack: () -> Unit,
    onWish: (Boolean) -> Unit,
    onValues: (Long?, Long?) -> Unit,
    onOpenPast: () -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    onOpenAccount: (Account) -> Unit,
) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val owners = remember(accounts, fruit) { accounts.filter { it.quantityOf(fruit.id) > 0 } }
    val resources = LocalResources.current
    val moves by produceState<Moves?>(null, fruit) {
        value = withContext(Dispatchers.Default) { FruitMoves.load(resources)[fruit.id] }
    }
    var form by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(fruit.name, onBack, subtitle = fruit.portugueseName.takeIf { it != fruit.name }) { WishButton(mark.wished, onWish) }
        LazyColumn(
            contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("portrait") { FruitHero(fruit, onOpenFruit) }
            item("value") { ValueCard(mark, tableReadAt, now, onEdit = { typing = true }) }
            if (fruit.beli != null && fruit.robux != null) item("prices") { Prices(fruit.beli, fruit.robux) }
            item("chances title") { SectionTitle(stringResource(R.string.chances), Modifier.padding(top = 14.dp, bottom = 2.dp), color = Palette.Tide) }
            if (past != null) item("shops") { ShopChancesCard(fruit, past, now, onOpenPast) }
            item("chances") { SpinChance(fruit, stats) }
            moves?.let { loaded ->
                item("moves title") {
                    SectionTitle(stringResource(R.string.moves), Modifier.padding(top = 14.dp, bottom = 2.dp), color = fruit.rarity.color)
                }
                moves(loaded, form, { form = it }, fruit.rarity.color)
            }
            item("owners title") {
                SectionTitle(
                    stringResource(R.string.who_has_it),
                    Modifier.padding(top = 14.dp, bottom = 2.dp),
                    count = owners.size.takeIf { it > 0 },
                    color = Palette.Sea,
                )
            }
            if (owners.isEmpty()) {
                item("no owners") {
                    Text(stringResource(R.string.nobody_has_it), style = MaterialTheme.typography.bodyLarge, color = Palette.Mist)
                }
            }
            items(owners, key = { "account ${it.id}" }) { Owner(it, fruit, onClick = { onOpenAccount(it) }) }
        }
    }

    if (typing) {
        ValueSheet(
            item = fruit,
            mark = mark,
            onSave = onValues,
            onDismiss = { typing = false },
        )
    }
}

@Composable
private fun WishButton(wished: Boolean, onWish: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val state = stringResource(if (wished) R.string.on else R.string.off)
    IconBlock(
        icon = if (wished) R.drawable.ic_heart_fill else R.drawable.ic_heart,
        description = stringResource(R.string.wish),
        onClick = {
            haptics.performHapticFeedback(if (wished) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            onWish(!wished)
        },
        modifier = Modifier.semantics { stateDescription = state }.then(if (wished) Modifier.popIn(true) else Modifier),
        tint = if (wished) Palette.Heart else Palette.Mist,
        background = Palette.Hull,
    )
}

/** The fruit floating in its own light. */
@Composable
private fun FruitHero(fruit: Fruit, onOpenFruit: (Fruit) -> Unit) {
    val color = fruit.rarity.color
    val sway by rememberInfiniteTransition(label = "hero").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_600, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "sway",
    )
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(212.dp).glow(color, strength = 0.42f, spread = 0.52f), contentAlignment = Alignment.Center) {
            ItemImage(
                fruit,
                Modifier
                    .sharedBlock("fruit ${fruit.id}")
                    .graphicsLayer {
                        translationY = sway * 5.dp.toPx()
                        rotationZ = sway * 1.6f
                    }
                    .size(172.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag(stringResource(fruit.rarity.label), background = color, ink = Palette.Abyss)
            Tag(stringResource(fruit.type.label))
        }
        fruit.mutationOf?.let(FruitCatalog::find)?.let { original ->
            Text(
                stringResource(R.string.mutation_of, original.name),
                style = MaterialTheme.typography.titleSmall,
                color = original.rarity.color,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { onOpenFruit(original) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

/** The number that matters for a trade, so it is the biggest one and has a colour of its own. */
@Composable
private fun ValueCard(mark: FruitMark, tableReadAt: Long?, now: State<Long>, onEdit: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(lerp(Palette.Hull, Palette.Gold, 0.24f), lerp(Palette.Hull, Palette.Gold, 0.07f))))
            .border(1.dp, Palette.Gold.copy(alpha = 0.45f), shape)
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.trade_value), style = MaterialTheme.typography.titleSmall)
                AnimatedContent(mark, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "value") { ValueText(it, tableReadAt, now) }
            }
            Icon(
                painterResource(R.drawable.ic_edit),
                stringResource(if (mark.value == null) R.string.trade_value_type else R.string.trade_value_edit),
                Modifier.size(24.dp),
                tint = Palette.Gold,
            )
        }
    }
}

@Composable
private fun ValueText(mark: FruitMark, tableReadAt: Long?, now: State<Long>) {
    Column {
        when {
            mark.value != null -> {
                Text(TradeValue.compact(mark.value), style = MaterialTheme.typography.displayMedium, color = Palette.Gold)
                ValueNote(mark, now)
            }
            mark.permanentValue != null -> Text(stringResource(R.string.trade_value_only_permanent), style = MaterialTheme.typography.titleMedium)
            else -> {
                Text(stringResource(R.string.trade_value_missing), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.trade_value_help), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            }
        }
        if (mark.permanentValue != null) {
            Text(
                stringResource(R.string.trade_value_permanent, TradeValue.compact(mark.permanentValue)),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Gold,
                modifier = Modifier.padding(top = 8.dp),
            )
            ValueNote(mark, now, permanent = true)
        }
        val sources = listOfNotNull(
            mark.listed.takeIf { mark.ownValue == null },
            mark.listedPermanent.takeIf { mark.ownPermanentValue == null },
        ).map { it.source }
        val source = when {
            ListedValue.Source.VULCAN in sources -> tableText(tableReadAt, now.value)
            ListedValue.Source.WIKI in sources -> tableText(null, now.value)
            else -> null
        }
        if (source != null) {
            Text(source, style = MaterialTheme.typography.bodySmall, color = Palette.Mist, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun Prices(beli: Int, robux: Int) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Price(stringResource(R.string.price_in_shop), stringResource(R.string.price_beli, groupedNumber(beli)), Palette.Sea, Modifier.weight(1f))
        Price(stringResource(R.string.price_permanent), stringResource(R.string.price_robux, groupedNumber(robux)), Palette.Foam, Modifier.weight(1f))
    }
}

@Composable
private fun Price(label: String, price: String, color: Color, modifier: Modifier) {
    BlockCard(modifier.fillMaxHeight()) {
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
            val style = MaterialTheme.typography.titleMedium
            Text(
                price,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** How often each shop has the fruit and when that last happened. A tap opens every time it came. */
@Composable
private fun ShopChancesCard(fruit: Fruit, past: ShopPast, now: State<Long>, onOpen: () -> Unit) {
    val rotates = fruit in FruitCatalog.rotating
    BlockCard(onClick = onOpen.takeIf { rotates }) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!rotates) {
                val text = if (fruit.isAlwaysSold) R.string.chance_shop_always else R.string.chance_shop_not_sold
                Chance(R.drawable.ic_shop, Palette.Tide, stringResource(R.string.chance_shop), stringResource(text))
                return@Column
            }
            val last = remember(past, fruit) { past.history.last(fruit) }
            for (shop in Shop.entries) {
                Chance(
                    shop.icon,
                    shop.color,
                    stringResource(shop.title),
                    text = past.chances.count(fruit, shop)?.let { chanceText(it, shop) } ?: stringResource(R.string.chance_shop_unknown),
                    source = last.inShop[shop]?.let { lastTimeText(it, now.value) },
                )
            }
            past.chances.within(fruit, DAY_MS)?.let { share ->
                Chance(
                    R.drawable.ic_percent,
                    Palette.Gold,
                    stringResource(R.string.chance_day),
                    stringResource(R.string.chance_day_text, percentText(share)),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_history), null, Modifier.size(20.dp), tint = Palette.Tide)
                Text(stringResource(R.string.past_open), style = MaterialTheme.typography.titleSmall, color = Palette.Tide, modifier = Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
            }
        }
    }
}

private const val DAY_MS = 24 * 60 * 60 * 1000L

@Composable
private fun SpinChance(fruit: Fruit, stats: RollStats) {
    BlockCard {
        val times = stats.times[fruit.id] ?: 0
        val total = stats.registered
        Chance(
            R.drawable.ic_dice,
            Palette.Gold,
            stringResource(R.string.chance_spin),
            text = when {
                total == 0 -> stringResource(R.string.chance_spin_unknown)
                times == 0 -> pluralStringResource(R.plurals.chance_spin_never, total, total)
                else -> pluralStringResource(R.plurals.chance_spin_yours, times, times, total, percentText(times.toDouble() / total))
            },
        )
    }
}

@Composable
private fun Chance(icon: Int, color: Color, title: String, text: String, source: String? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), null, Modifier.size(21.dp), tint = color) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
            if (source != null) {
                Text(source, style = MaterialTheme.typography.bodySmall, color = Palette.Fog, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

private fun LazyListScope.moves(moves: Moves, form: Int, onForm: (Int) -> Unit, color: Color) {
    if (moves.passive != null) {
        item("passive") {
            Text(moves.passive, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
    if (moves.sets.size > 1) {
        item("forms") {
            Row(
                Modifier
                    .edgeToEdge()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup()
                    .padding(PaddingValues(horizontal = 16.dp)),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                moves.sets.forEachIndexed { index, set -> FilterBlock(set.form, index == form, { onForm(index) }, color = color) }
            }
        }
    }
    item("moves") {
        AnimatedContent(moves.sets[form], transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "form") { set ->
            BlockCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    set.moves.forEach { MoveRow(it, color) }
                    if (set.fragments != null) {
                        Text(
                            stringResource(R.string.move_awakening, groupedNumber(set.fragments)),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.Fog,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveRow(move: Move, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        KeyCap(move.key, color)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(move.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                if (move.mastery != null) {
                    Text(stringResource(R.string.move_mastery, move.mastery), style = MaterialTheme.typography.labelMedium, color = Palette.Fog)
                }
            }
            Text(move.text, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
        }
    }
}

/** The button of the attack, drawn like a key. */
@Composable
private fun KeyCap(key: String, color: Color) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier
            .clip(shape)
            .background(lerp(Palette.Hull, color, 0.42f))
            .padding(bottom = 3.dp)
            .clip(shape)
            .background(lerp(Palette.HullHigh, color, 0.14f))
            .widthIn(min = 38.dp)
            .heightIn(min = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(key, style = CountdownStyle.copy(fontWeight = FontWeight.ExtraBold), color = lerp(color, Color.White, 0.3f), textAlign = TextAlign.Center)
    }
}

@Composable
private fun Owner(account: Account, fruit: Fruit, onClick: () -> Unit) {
    BlockCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccountTile(account.name, account.color, Modifier.size(40.dp), radius = 12.dp, textSize = 15)
            Text(
                account.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.quantity_badge, account.quantityOf(fruit.id)),
                style = MaterialTheme.typography.titleMedium,
                color = fruit.rarity.color,
            )
        }
    }
}
