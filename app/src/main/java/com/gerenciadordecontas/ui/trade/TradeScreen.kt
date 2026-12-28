package com.gerenciadordecontas.ui.trade

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.TradeResult
import com.gerenciadordecontas.domain.TradeResult.GameRule
import com.gerenciadordecontas.domain.TradeResult.Verdict
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.Worth
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.RollingText
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.pressScale
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.fruits.ValueSheet
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlin.math.abs

val Trade.Side.title: Int
    @StringRes get() = if (this == Trade.Side.MINE) R.string.trade_mine else R.string.trade_theirs

/** Keeps a trade that is being put together while the user is in the game, even if Android closes the app. */
val TradeSaver: Saver<Trade, Any> = run {
    fun write(items: List<TradeItem>) = items.joinToString(",") { it.fruit.id + if (it.permanent) "+" else "" }
    fun read(text: String) = text.split(",").mapNotNull { code ->
        FruitCatalog.find(code.removeSuffix("+"))?.let { TradeItem(it, permanent = code.endsWith("+")) }
    }
    listSaver(save = { listOf(write(it.mine), write(it.theirs)) }, restore = { (mine, theirs) -> Trade(read(mine), read(theirs)) })
}

/** Says whether a trade is worth it. */
@Composable
fun TradeScreen(
    trade: Trade,
    marks: Map<String, FruitMark>,
    onChange: (Trade) -> Unit,
    onClear: () -> Unit,
    onAdd: (Trade.Side) -> Unit,
    onValues: (Fruit, Long?, Long?) -> Unit,
    onOpenValues: () -> Unit,
    onOpenFruit: (Fruit) -> Unit,
) {
    val result = remember(trade, marks) { TradeResult(trade, marks) }
    var open by remember { mutableStateOf<Pair<Trade.Side, Int>?>(null) }
    var typing by remember { mutableStateOf<Fruit?>(null) }
    val reveal = rememberReveal()
    // Two columns with large text would cut the prices.
    val oneBelowTheOther = LocalDensity.current.fontScale > 1.25f

    @Composable
    fun SideOf(side: Trade.Side, modifier: Modifier = Modifier) = SideCard(
        side = side,
        items = trade[side],
        worth = if (side == Trade.Side.MINE) result.mine else result.theirs,
        marks = marks,
        slotsInARow = if (oneBelowTheOther) 4 else 2,
        onAdd = { onAdd(side) },
        onOpen = { open = side to it },
        modifier = modifier,
    )

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = screenPadding(bottom = DockHeight + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("title") {
            ScreenTitle(stringResource(R.string.tab_trade), subtitle = stringResource(R.string.trade_subtitle)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!trade.isEmpty) {
                        IconBlock(R.drawable.ic_delete, stringResource(R.string.trade_clear), onClear, tint = Palette.Mist, background = Palette.Hull)
                    }
                    IconBlock(R.drawable.ic_tag, stringResource(R.string.values_title), onOpenValues, tint = Palette.Gold, background = Palette.Hull)
                }
            }
        }
        item("scale") { TradeScale(trade, result, Modifier.padding(top = 6.dp).reveal(reveal, 0)) }
        item("answer") {
            Answer(trade, result, onTypeValues = { typing = result.missing.first().fruit }, Modifier.padding(bottom = 8.dp).reveal(reveal, 1))
        }
        if (oneBelowTheOther) {
            for (side in Trade.Side.entries) item(side) { SideOf(side, Modifier.reveal(reveal, 2)) }
        } else {
            item("sides") {
                Row(Modifier.reveal(reveal, 2), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (side in Trade.Side.entries) SideOf(side, Modifier.weight(1f))
                }
            }
        }
        result.gameRule?.let { rule -> item("rule") { GameRuleCard(rule, Modifier.animateItem()) } }
    }

    open?.let { (side, index) ->
        // Gone while the sheet of a fruit that was taken out closes.
        val item = trade[side].getOrNull(index) ?: return@let
        TradeItemSheet(
            item = item,
            marks = marks,
            onChange = { onChange(trade.replace(side, index, it)) },
            onEditValue = { typing = item.fruit },
            onOpenFruit = { onOpenFruit(item.fruit) },
            onRemove = { onChange(trade.remove(side, index)) },
            onDismiss = { open = null },
        )
    }
    typing?.let { fruit ->
        val next = result.missing.map { it.fruit }.firstOrNull { it != fruit }
        ValueSheet(
            fruit = fruit,
            mark = marks[fruit.id] ?: FruitMark(),
            onSave = { value, permanent -> onValues(fruit, value, permanent) },
            onDismiss = { typing = null },
            next = next,
            onNext = { typing = next },
        )
    }
}

// --- The answer

private enum class Step { EMPTY, MINE_NEXT, THEIRS_NEXT, VALUES, DONE }

/** Below the scale: the verdict, or what is still needed to give one. */
@Composable
private fun Answer(trade: Trade, result: TradeResult, onTypeValues: () -> Unit, modifier: Modifier = Modifier) {
    val step = when {
        trade.isEmpty -> Step.EMPTY
        trade.mine.isEmpty() -> Step.MINE_NEXT
        trade.theirs.isEmpty() -> Step.THEIRS_NEXT
        result.verdict == null -> Step.VALUES
        else -> Step.DONE
    }
    AnimatedContent(
        targetState = step to result.verdict,
        transitionSpec = {
            (fadeIn() + scaleIn(spring(dampingRatio = 0.5f, stiffness = 300f), initialScale = 0.7f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.9f))
        },
        contentAlignment = Alignment.Center,
        label = "answer",
        modifier = modifier.fillMaxWidth(),
    ) { (step, verdict) ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            when (step) {
                Step.EMPTY -> Hint(R.string.trade_start)
                Step.MINE_NEXT -> Hint(R.string.trade_mine_next)
                Step.THEIRS_NEXT -> Hint(R.string.trade_theirs_next)
                Step.VALUES -> {
                    val count = result.missing.size.coerceAtLeast(1)
                    Text(
                        pluralStringResource(R.plurals.trade_missing, count, count),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    SoftButton(stringResource(R.string.trade_type_values), onTypeValues, icon = R.drawable.ic_edit, color = Palette.Gold)
                }
                Step.DONE -> if (verdict != null) VerdictText(verdict, result)
            }
        }
    }
}

@Composable
private fun Hint(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = Palette.Mist, textAlign = TextAlign.Center)

@Composable
private fun VerdictText(verdict: Verdict, result: TradeResult) {
    val share = percentText(abs(result.gainShare ?: 0.0))
    val sign = when {
        result.gain > 0 -> "+"
        result.gain < 0 -> "−"
        else -> ""
    }
    Text(
        stringResource(
            when (verdict) {
                Verdict.GOOD -> R.string.trade_good
                Verdict.FAIR -> R.string.trade_fair
                Verdict.BAD -> R.string.trade_bad
            },
        ),
        style = MaterialTheme.typography.displaySmall,
        color = verdict.color,
        textAlign = TextAlign.Center,
    )
    Row(
        Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val style = CountdownStyle.copy(fontSize = 24.sp, lineHeight = 30.sp)
        RollingText(sign + TradeValue.compact(abs(result.gain)), style, Palette.Foam)
        RollingText(sign + share, style, verdict.color)
    }
    Text(
        when {
            result.gain == 0L -> stringResource(R.string.trade_same)
            result.gain > 0 -> stringResource(R.string.trade_gain, share)
            else -> stringResource(R.string.trade_loss, share)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Palette.Mist,
        textAlign = TextAlign.Center,
    )
    if ((result.gameRule as? GameRule.Gap)?.isRefused == true) {
        StatusLine(
            stringResource(R.string.rule_refused_short),
            Palette.Ember,
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

// --- One side

@Composable
private fun SideCard(
    side: Trade.Side,
    items: List<TradeItem>,
    worth: Worth,
    marks: Map<String, FruitMark>,
    slotsInARow: Int,
    onAdd: () -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val title = stringResource(side.title)
            SectionTitle(title, Modifier.padding(bottom = 2.dp), color = side.color)
            (0 until Trade.MAX_ITEMS).chunked(slotsInARow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { index ->
                        val item = items.getOrNull(index)
                        TradeSlot(
                            item = item,
                            value = item?.value(marks),
                            isNext = index == items.size,
                            description = if (item == null) {
                                stringResource(R.string.trade_add_to, title)
                            } else {
                                item.fruit.name + if (item.permanent) ", " + stringResource(R.string.kind_permanent) else ""
                            },
                            onClick = { if (item == null) onAdd() else onOpen(index) },
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                        )
                    }
                }
            }
            Totals(worth, Modifier.padding(top = 4.dp))
        }
    }
}

/** A place for one fruit. [description] says what a tap does, and is null when it does nothing. */
@Composable
internal fun TradeSlot(
    item: TradeItem?,
    value: Long?,
    isNext: Boolean,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .pressScale(interactions, pressed = 0.92f)
            .clip(shape)
            .then(
                if (description == null) {
                    Modifier
                } else {
                    Modifier
                        .clickable(interactions, ripple(), role = Role.Button, onClick = onClick)
                        .semantics(mergeDescendants = true) { contentDescription = description }
                },
            ),
    ) {
        AnimatedContent(
            targetState = item,
            transitionSpec = {
                (fadeIn() + scaleIn(spring(dampingRatio = 0.5f, stiffness = 380f), initialScale = 0.5f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.7f))
            },
            label = "slot",
        ) { shown ->
            if (shown == null) EmptySlot(isNext) else FilledSlot(shown, value)
        }
    }
}

@Composable
private fun EmptySlot(isNext: Boolean) {
    val color = if (isNext) Palette.Gold else Palette.Line
    Box(
        Modifier.fillMaxSize().drawBehind {
            val line = 1.5.dp.toPx()
            drawRoundRect(
                color.copy(alpha = if (isNext) 0.8f else 0.5f),
                Offset(line / 2, line / 2),
                Size(size.width - line, size.height - line),
                CornerRadius(15.dp.toPx()),
                style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        if (isNext) Icon(painterResource(R.drawable.ic_add), null, Modifier.size(26.dp), tint = color)
    }
}

@Composable
private fun FilledSlot(item: TradeItem, value: Long?) {
    val rarity = item.fruit.rarity.color
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(lerp(Palette.Hull, rarity, 0.2f), shape)
            .border(if (item.permanent) 2.dp else 1.dp, if (item.permanent) Palette.Gold else rarity.copy(alpha = 0.4f), shape),
    ) {
        FruitImage(item.fruit, Modifier.fillMaxSize().padding(start = 7.dp, end = 7.dp, top = 4.dp, bottom = 10.dp))
        Text(
            value?.let(TradeValue::compact) ?: "?",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (value == null) Palette.Ember else Palette.Gold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 3.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Palette.Abyss.copy(alpha = 0.78f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun Totals(worth: Worth, modifier: Modifier = Modifier) {
    fun sum(text: String, hasUnknown: Boolean) = if (hasUnknown) "$text + ?" else text
    Column(modifier) {
        Total(
            stringResource(R.string.total_value),
            if (worth.isEmpty) "–" else sum(TradeValue.compact(worth.value), worth.missing.isNotEmpty()),
            MaterialTheme.typography.titleLarge,
            Palette.Gold,
        )
        Total(
            stringResource(R.string.total_shop),
            if (worth.isEmpty) "–" else sum(stringResource(R.string.price_beli, groupedNumber(worth.beli)), worth.unpriced.isNotEmpty()),
            MaterialTheme.typography.titleSmall,
            Palette.Sea,
        )
        Total(
            stringResource(R.string.total_robux),
            if (worth.isEmpty) "–" else sum(groupedNumber(worth.robux), worth.unpriced.isNotEmpty()),
            MaterialTheme.typography.titleSmall,
            Palette.Foam,
        )
    }
}

@Composable
private fun Total(label: String, amount: String, style: TextStyle, color: Color) {
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        AnimatedContent(
            targetState = amount,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.CenterEnd,
            label = "total",
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        ) {
            Text(
                it,
                style = style,
                color = color,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// --- The limit of the game

@Composable
private fun GameRuleCard(rule: GameRule, modifier: Modifier = Modifier) {
    when (rule) {
        is GameRule.Gap -> {
            val share = percentText(rule.share)
            if (rule.isRefused) {
                val price = stringResource(R.string.price_beli, groupedNumber(rule.lacking))
                Rule(
                    R.drawable.ic_close,
                    Palette.Ember,
                    stringResource(R.string.rule_refused),
                    stringResource(if (rule.side == Trade.Side.MINE) R.string.rule_refused_mine else R.string.rule_refused_theirs, share, price),
                    modifier,
                )
            } else {
                Rule(R.drawable.ic_check, Palette.Sea, stringResource(R.string.rule_accepted), stringResource(R.string.rule_accepted_text, share), modifier)
            }
        }
        GameRule.Permanent ->
            Rule(R.drawable.ic_shop, Palette.Mist, stringResource(R.string.rule_title), stringResource(R.string.rule_permanent), modifier)
        is GameRule.Unknown ->
            Rule(
                R.drawable.ic_shop,
                Palette.Mist,
                stringResource(R.string.rule_title),
                stringResource(R.string.rule_unknown, rule.fruits.joinToString(" e ") { it.name }),
                modifier,
            )
    }
}

@Composable
private fun Rule(@DrawableRes icon: Int, color: Color, title: String, text: String, modifier: Modifier = Modifier) {
    BlockCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), null, Modifier.size(21.dp), tint = color) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
            }
        }
    }
}
