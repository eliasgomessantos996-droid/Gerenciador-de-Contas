package com.gerenciadordecontas.ui.shop

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.BestOnSale
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.NoticeLevel
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.TradeValue.Scale
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.fruits.Typed
import com.gerenciadordecontas.ui.fruits.ValueField
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.launch

/** The fruits the user is looking for: whether they are there, when they last were and how likely they are to come. */
@Composable
internal fun WishesCard(
    wishes: List<Fruit>,
    onSale: Map<Shop, Stock>,
    past: ShopPast?,
    now: State<Long>,
    onOpen: (Fruit) -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showsAll by rememberSaveable { mutableStateOf(false) }
    // The ones that can be bought now come first.
    val sorted = remember(wishes, onSale) { wishes.sortedByDescending { fruit -> onSale.values.any { fruit in it.fruits } } }
    val shown = if (showsAll || sorted.size <= MAX_WISHES + 1) sorted else sorted.take(MAX_WISHES)
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CardTitle(R.drawable.ic_heart_fill, Palette.Heart, stringResource(R.string.wishes_yours))
            if (wishes.isEmpty()) {
                Text(stringResource(R.string.wishes_empty), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
            }
            for (fruit in shown) {
                Wish(fruit, onSale.filterValues { fruit in it.fruits }.keys, past, now, onClick = { onOpen(fruit) })
            }
            if (shown.size < sorted.size) {
                val rest = sorted.size - shown.size
                SoftButton(
                    pluralStringResource(R.plurals.wishes_more, rest, rest),
                    { showsAll = true },
                    Modifier.fillMaxWidth(),
                    color = Palette.Mist,
                )
            }
            SoftButton(
                stringResource(if (wishes.isEmpty()) R.string.wishes_choose else R.string.wishes_change),
                onChoose,
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_heart_fill,
                color = Palette.Heart,
            )
        }
    }
}

private const val MAX_WISHES = 5

@Composable
private fun Wish(fruit: Fruit, shops: Set<Shop>, past: ShopPast?, now: State<Long>, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FruitBlock(fruit, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(fruit.name, style = MaterialTheme.typography.titleSmall)
            val last = remember(past, fruit) { past?.history?.last(fruit)?.latest }
            when {
                shops.isNotEmpty() -> StatusLine(
                    stringResource(shops.whereNow),
                    Palette.Sea,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                )
                past == null -> Unit
                fruit.isAlwaysSold -> Text(stringResource(R.string.past_always), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
                else -> Text(awayText(fruit, last, past, now.value), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            }
        }
        val chance = remember(past, fruit) { past?.chance(fruit, DAY_MS, now.value) }
        if (shops.isNotEmpty()) {
            Aside(formatCountdown(shops.maxOf { it.nextChange(now.value) } - now.value), stringResource(R.string.until_it_leaves), Palette.Sea)
        } else if (chance != null) {
            Aside(percentText(chance), stringResource(R.string.chance_in_day))
        }
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
    }
}

/** A number at the end of the row, and what it is. */
@Composable
private fun Aside(number: String, label: String, color: Color = Palette.Foam) {
    Column(horizontalAlignment = Alignment.End) {
        Text(number, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.Fog)
    }
}

@Composable
private fun CardTitle(@DrawableRes icon: Int, color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(icon), null, Modifier.size(21.dp), tint = color)
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    }
}

// --- What the user can buy

/** The beli of the user and what it buys right now. */
@Composable
internal fun BeliCard(beli: Long?, onSale: Map<Shop, Stock>, best: BestOnSale?, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier, onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardTitle(R.drawable.ic_beli, Palette.Sea, stringResource(R.string.beli_title))
                if (beli == null) {
                    Text(stringResource(R.string.beli_empty), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                } else {
                    Text(stringResource(R.string.price_beli, groupedNumber(beli)), style = MaterialTheme.typography.headlineSmall, color = Palette.Sea)
                    val fruits = remember(onSale) { onSale.values.flatMap { it.fruits }.distinct().sortedWith(RarestFirst) }
                    if (fruits.isNotEmpty()) Text(buyText(beli, fruits, best?.fruit), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                }
            }
            Icon(
                painterResource(R.drawable.ic_edit),
                stringResource(if (beli == null) R.string.beli_type else R.string.beli_edit),
                Modifier.size(24.dp),
                tint = Palette.Gold,
            )
        }
    }
}

@Composable
private fun buyText(beli: Long, onSale: List<Fruit>, best: Fruit?): String {
    val affordable = onSale.filter { (it.beli ?: 0) <= beli }
    val missing = best?.beli?.let { it - beli }?.takeIf { it > 0 }
    val names = affordable.take(MAX_AFFORDABLE).map { it.name }
    val rest = affordable.size - names.size
    return listOfNotNull(
        when {
            affordable.isEmpty() -> stringResource(R.string.beli_nothing)
            affordable.size == onSale.size -> stringResource(R.string.beli_everything)
            else -> stringResource(
                R.string.beli_buys,
                LocalResources.current.and(names + listOfNotNull(rest.takeIf { it > 0 }?.let { stringResource(R.string.shop_more, it) })),
            )
        },
        missing?.let { stringResource(R.string.beli_missing, TradeValue.compact(it), best.name) },
    ).joinToString(" ")
}

private const val MAX_AFFORDABLE = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BeliSheet(beli: Long?, onSave: (Long?) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf(Typed.of(beli, Scale.M)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AppSheet(onDismiss) { sheet ->
        fun save() {
            if (typed.isWrong) return
            onSave(typed.value)
            scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.beli_title), style = MaterialTheme.typography.headlineSmall)
            ValueField(
                stringResource(R.string.beli_label),
                typed,
                listed = null,
                { typed = it },
                ImeAction.Done,
                onDone = ::save,
                modifier = Modifier.focusRequester(focus),
                whenEmpty = R.string.beli_none,
            )
            Text(stringResource(R.string.beli_note), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            BlockButton(stringResource(R.string.save), ::save, Modifier.fillMaxWidth(), icon = R.drawable.ic_check, enabled = !typed.isWrong)
        }
    }
}

// --- Notices

private val NoticeLevel.label: Int
    @StringRes get() = when (this) {
        NoticeLevel.EVERYTHING -> R.string.level_everything
        NoticeLevel.LEGENDARY -> R.string.level_legendary
        NoticeLevel.MYTHICAL -> R.string.level_mythical
        NoticeLevel.WISHED -> R.string.level_wished
    }

/** What to be told about the shops, and other ways to see them without opening the app. */
@Composable
internal fun NoticesCard(
    options: ShopNoticeOptions,
    wishes: List<Fruit>,
    areOn: Boolean,
    onChoose: (ShopNoticeOptions) -> Unit,
    onChooseWishes: () -> Unit,
    onAddWidget: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = options.levelFor(wishes)
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(R.drawable.ic_notifications, Palette.Tide, stringResource(R.string.shop_notices))
            Text(
                stringResource(if (areOn) R.string.shop_notices_what else R.string.shop_notices_off),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
            )
            FlowRow(
                Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (option in NoticeLevel.entries) {
                    FilterBlock(
                        stringResource(option.label),
                        selected = option == level,
                        onClick = {
                            onChoose(options.copy(level = option))
                            if (option == NoticeLevel.WISHED && wishes.isEmpty()) onChooseWishes()
                        },
                        color = if (option == NoticeLevel.WISHED) Palette.Heart else Palette.Tide,
                        unselected = Palette.HullHigh,
                    )
                }
            }
            if (level == NoticeLevel.LEGENDARY || level == NoticeLevel.MYTHICAL) {
                Text(stringResource(R.string.level_note), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
            }
            Option(
                R.drawable.ic_hourglass,
                stringResource(R.string.last_call),
                stringResource(R.string.last_call_text),
                options.lastCall,
                {
                    onChoose(options.copy(lastCall = it))
                    if (it && wishes.isEmpty()) onChooseWishes()
                },
            )
            Option(
                R.drawable.ic_pin,
                stringResource(R.string.pinned),
                stringResource(R.string.pinned_text),
                options.pinned,
                { onChoose(options.copy(pinned = it)) },
            )
            SoftButton(
                stringResource(R.string.shop_widget_add),
                onAddWidget,
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_widget,
                color = Palette.Tide,
            )
        }
    }
}

/** Something that can be on or off. */
@Composable
private fun Option(@DrawableRes icon: Int, title: String, text: String, isOn: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .toggleable(isOn, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = if (isOn) Palette.Tide else Palette.Fog)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        }
        Switch(
            isOn,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.Abyss,
                checkedTrackColor = Palette.Tide,
                uncheckedThumbColor = Palette.Mist,
                uncheckedTrackColor = Palette.HullHigh,
                uncheckedBorderColor = Palette.Line,
            ),
        )
    }
}
