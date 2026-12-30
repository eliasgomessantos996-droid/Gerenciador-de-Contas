package com.gerenciadordecontas.ui.fruits

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.TradeValue.Scale
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.launch

/** What is being typed for one value. */
internal data class Typed(val text: String, val scale: Scale) {
    val isEmpty get() = text.isBlank()
    val value get() = if (isEmpty) null else TradeValue.parse(text, scale)
    val isWrong get() = !isEmpty && value == null

    companion object {
        fun of(value: Long?, scale: Scale): Typed = value?.let { TradeValue.toEdit(it).let { (text, own) -> Typed(text, own) } } ?: Typed("", scale)
    }
}

/**
 * Types what a fruit or a game pass is worth in a trade. With a [next] one it can go on to it without closing, to fill
 * in the whole list quickly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSheet(
    item: Tradable,
    mark: FruitMark,
    onSave: (Long?, Long?) -> Unit,
    onDismiss: () -> Unit,
    next: Tradable? = null,
    onNext: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    AppSheet(onDismiss) { sheet ->
        AnimatedContent(
            targetState = item,
            transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) },
            label = "item",
        ) { shown ->
            ValueForm(
                item = shown,
                // While it slides away, the previous one keeps what was typed for it.
                mark = remember(shown) { mark },
                next = next,
                onSave = { value, permanent, goOn ->
                    onSave(value, permanent)
                    if (goOn) onNext() else scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
                },
            )
        }
    }
}

/**
 * The [ValueSheet] of the one being typed, or nothing. From one it can go on to the next of [all] that still
 * [isMissing] a value.
 */
@Composable
fun ValueSheets(
    typing: Tradable?,
    onType: (Tradable?) -> Unit,
    all: List<Tradable>,
    isMissing: (Tradable) -> Boolean,
    marks: Map<String, FruitMark>,
    onValues: (Tradable, Long?, Long?) -> Unit,
) {
    if (typing == null) return
    // After the last one, back to the start of the list.
    val at = all.indexOf(typing)
    val next = (all.drop(at + 1) + all.take(at.coerceAtLeast(0))).firstOrNull(isMissing)
    ValueSheet(
        item = typing,
        mark = marks[typing.id] ?: FruitMark(),
        onSave = { value, permanent -> onValues(typing, value, permanent) },
        onDismiss = { onType(null) },
        next = next,
        onNext = { onType(next) },
    )
}

@Composable
private fun ValueForm(item: Tradable, mark: FruitMark, next: Tradable?, onSave: (value: Long?, permanent: Long?, goOn: Boolean) -> Unit) {
    val shownNormal = remember(item) { Typed.of(mark.value, Scale.M) }
    val shownPermanent = remember(item) { Typed.of(mark.permanentValue, Scale.M) }
    var normal by remember(item) { mutableStateOf(shownNormal) }
    var permanent by remember(item) { mutableStateOf(shownPermanent) }
    val focus = remember { FocusRequester() }
    fun save(goOn: Boolean) {
        if (normal.isWrong || permanent.isWrong) return
        onSave(
            // What was not touched goes on following the table, which may have changed in the meantime.
            if (normal == shownNormal) mark.ownValue else normal.value,
            if (permanent == shownPermanent) mark.ownPermanentValue else permanent.value,
            goOn,
        )
    }
    LaunchedEffect(item) { focus.requestFocus() }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ItemImage(item, Modifier.size(64.dp))
            Column {
                Text(item.name, style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.trade_value), style = MaterialTheme.typography.bodyMedium, color = Palette.Gold)
            }
        }
        ValueField(
            stringResource(if (item is GamePass) R.string.game_pass else R.string.value_normal),
            normal,
            mark.listed,
            { normal = it },
            if (item.hasPermanent) ImeAction.Next else ImeAction.Done,
            onDone = { save(goOn = next != null) },
            modifier = Modifier.focusRequester(focus),
        )
        if (item.hasPermanent) {
            ValueField(
                stringResource(R.string.value_permanent),
                permanent,
                mark.listedPermanent,
                { permanent = it },
                ImeAction.Done,
                onDone = { save(goOn = next != null) },
            )
        }
        Text(stringResource(R.string.trade_value_help), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        val ready = !normal.isWrong && !permanent.isWrong
        if (next == null) {
            BlockButton(stringResource(R.string.save), { save(goOn = false) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_check, enabled = ready)
        } else {
            BlockButton(
                stringResource(R.string.save_and_next, next.name),
                { save(goOn = true) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_check,
                enabled = ready,
            )
            SoftButton(stringResource(R.string.save_and_close), { save(goOn = false) }, Modifier.fillMaxWidth(), color = Palette.Mist)
        }
    }
}

/**
 * A number and the letter that goes after it. Below, the number in full, to catch a wrong letter before saving, and the
 * [listed] one when it is another.
 */
@Composable
internal fun ValueField(
    label: String,
    typed: Typed,
    listed: ListedValue?,
    onChange: (Typed) -> Unit,
    action: ImeAction,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes whenEmpty: Int = R.string.value_none,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    val line by animateColorAsState(
        when {
            typed.isWrong -> Palette.Danger
            focused -> Palette.Gold
            else -> Palette.Line
        },
        label = "line",
    )
    // Starts at the end of what is already there, which is where one goes on typing.
    var field by remember { mutableStateOf(TextFieldValue(typed.text, TextRange(typed.text.length))) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Palette.Hull)
                .border(if (focused) 2.dp else 1.dp, line, shape)
                .heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
                BasicTextField(
                    value = field,
                    onValueChange = {
                        field = it
                        onChange(typed.copy(text = it.text))
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall.copy(color = Palette.Foam),
                    cursorBrush = SolidColor(Palette.Gold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = action),
                    keyboardActions = KeyboardActions(onDone = { onDone() }),
                    interactionSource = interactions,
                    modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
                    decorationBox = { inner ->
                        Box {
                            if (field.text.isEmpty()) Text("0", style = MaterialTheme.typography.headlineSmall, color = Palette.Fog)
                            inner()
                        }
                    },
                )
            }
            Scales(typed.scale) { onChange(typed.copy(scale = it)) }
        }
        Text(
            when (val value = typed.value) {
                null -> when {
                    typed.isWrong -> stringResource(R.string.value_wrong)
                    listed == null -> stringResource(whenEmpty)
                    else -> stringResource(
                        if (listed.source == ListedValue.Source.SHOP) R.string.value_none_shop else R.string.value_none_listed,
                        TradeValue.compact(listed.value),
                    )
                }
                listed?.value -> stringResource(R.string.value_in_full, groupedNumber(value))
                else -> listOfNotNull(
                    stringResource(R.string.value_in_full, groupedNumber(value)),
                    listed?.takeIf { it.source != ListedValue.Source.SHOP }
                        ?.let { stringResource(R.string.value_listed, TradeValue.compact(it.value)) },
                ).joinToString("  ·  ")
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (typed.isWrong) Palette.Danger else Palette.Fog,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp),
        )
    }
}

/** K, M or B. */
@Composable
private fun Scales(selected: Scale, onSelect: (Scale) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(13.dp)).background(Palette.Abyss).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Scale.entries.forEach { scale ->
            val isSelected = scale == selected
            val background by animateColorAsState(if (isSelected) Palette.Gold else Color.Transparent, label = "scale")
            val radius by animateDpAsState(if (isSelected) 10.dp else 6.dp, label = "radius")
            val description = stringResource(
                when (scale) {
                    Scale.K -> R.string.scale_thousands
                    Scale.M -> R.string.scale_millions
                    Scale.B -> R.string.scale_billions
                },
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(radius))
                    .background(background)
                    .selectable(isSelected, role = Role.RadioButton, onClick = { onSelect(scale) })
                    .widthIn(min = 40.dp)
                    .heightIn(min = 44.dp)
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) { Text(scale.name, style = CountdownStyle, color = if (isSelected) Palette.GoldInk else Palette.Mist) }
        }
    }
}
