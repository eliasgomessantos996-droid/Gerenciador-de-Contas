package com.gerenciadordecontas.ui.spin

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.ButtonPair
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.fruits.MostLikelyFirst
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.delay

/** How big the panel is. It keeps the same size from the question to the end, because it may be a window of its own. */
@Immutable
data class SpinPanelSize(val width: Dp, val height: Dp) {

    /** Low and wide, over a game that is played with the phone lying down. */
    val isLying: Boolean get() = width > height

    companion object {
        /** The part of the panel by which it can be pulled. */
        val TOP = 60.dp

        fun fitting(width: Dp, height: Dp): SpinPanelSize =
            if (width > height) SpinPanelSize(minOf(width, 600.dp), minOf(height, 340.dp)) else SpinPanelSize(minOf(width, 380.dp), minOf(height, 500.dp))
    }
}

/** The [question] over the game. */
@Composable
fun SpinPanel(question: SpinQuestion, size: SpinPanelSize, onClose: () -> Unit, modifier: Modifier = Modifier, canMove: Boolean = false) {
    val account by question.latest.collectAsStateWithLifecycle(question.account)
    val marks by question.marks.collectAsStateWithLifecycle(emptyMap())
    SpinPanel(
        account = account ?: question.account,
        marks = marks,
        size = size,
        onAnswer = question::answer,
        onNotYet = {
            question.notYet()
            onClose()
        }.takeIf { question.canUndo },
        onClose = onClose,
        modifier = modifier,
        canMove = canMove,
    )
}

/** Where the panel is. */
private sealed interface Step {
    data object Choose : Step

    /** The account already had one like it, so it was probably thrown away. */
    data class Repeated(val fruit: Fruit) : Step

    data class Answered(val fruit: Fruit, val kept: Boolean) : Step
}

/** How long the answer stays on the screen before the panel goes away by itself. */
private const val ANSWER_MS = 5_000L

/**
 * "Which fruit came out?" in a panel that leaves the game in sight. One tap answers it.
 *
 * @param onNotYet the user has not rolled after all. Null when there is nothing left to undo.
 */
@Composable
fun SpinPanel(
    account: Account,
    marks: Map<String, FruitMark>,
    size: SpinPanelSize,
    onAnswer: (fruit: Fruit, kept: Boolean) -> Unit,
    onNotYet: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    canMove: Boolean = false,
) {
    var step by remember { mutableStateOf<Step>(Step.Choose) }
    val haptics = LocalHapticFeedback.current
    val answerMs = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(ANSWER_MS, containsText = true, containsControls = true) ?: ANSWER_MS
    LaunchedEffect(step) {
        if (step is Step.Answered) {
            delay(answerMs)
            onClose()
        }
    }

    fun answer(fruit: Fruit, kept: Boolean) {
        onAnswer(fruit, kept)
        step = Step.Answered(fruit, kept)
    }

    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier
            .size(size.width, size.height)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Palette.Deep, Palette.Abyss)))
            .border(1.dp, Palette.Line, shape),
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { (fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.95f)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.Center,
            label = "step",
        ) { current ->
            Box(Modifier.ignoreTouches(transition.currentState != transition.targetState)) {
                when (current) {
                    Step.Choose -> Choose(account, marks, size.isLying, onNotYet) { fruit ->
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        // The game only stores one of each fruit, so a repeated one is usually thrown away.
                        if (account.quantityWithout(account.lastRoll, fruit.id) > 0) step = Step.Repeated(fruit) else answer(fruit, kept = true)
                    }
                    is Step.Repeated -> FruitPage(current.fruit, size.isLying) {
                        PageText(stringResource(R.string.repeated_title), stringResource(R.string.repeated_text, account.name, current.fruit.name), size.isLying)
                        BlockButton(
                            stringResource(R.string.threw_away),
                            { answer(current.fruit, kept = false) },
                            Modifier.fillMaxWidth(),
                            icon = R.drawable.ic_delete,
                            compact = true,
                        )
                        ButtonPair(
                            { SoftButton(stringResource(R.string.kept_anyway), { answer(current.fruit, kept = true) }, it) },
                            { SoftButton(stringResource(R.string.spin_other_fruit), { step = Step.Choose }, it, color = Palette.Mist) },
                        )
                    }
                    is Step.Answered -> FruitPage(current.fruit, size.isLying, faded = !current.kept) {
                        PageText(
                            title = if (current.kept) {
                                stringResource(R.string.spin_answered_kept, current.fruit.name, account.name)
                            } else {
                                stringResource(R.string.spin_answered_thrown_away, current.fruit.name)
                            },
                            text = stringResource(R.string.spin_answered_text),
                            isLying = size.isLying,
                        )
                        val correct: @Composable (Modifier) -> Unit = {
                            SoftButton(stringResource(R.string.spin_correct), { step = Step.Choose }, it, icon = R.drawable.ic_edit)
                        }
                        if (current.kept) {
                            ButtonPair(
                                correct,
                                { SoftButton(stringResource(R.string.threw_away), { answer(current.fruit, kept = false) }, it, icon = R.drawable.ic_delete) },
                            )
                        } else {
                            correct(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        (step as? Step.Answered)?.let { TimeLeft(it, answerMs, it.fruit.rarity.color, Modifier.align(Alignment.BottomStart)) }
        if (canMove) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 7.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Palette.Line))
        }
        IconBlock(
            R.drawable.ic_close,
            stringResource(if (step is Step.Answered) R.string.close else R.string.spin_leave_blank),
            onClose,
            Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp),
            tint = Palette.Mist,
            background = Color.Transparent,
        )
    }
}

/** While a page is coming in or going away, or a double tap would also press what has just appeared under the finger. */
private fun Modifier.ignoreTouches(ignore: Boolean): Modifier = if (!ignore) this else pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

@Composable
private fun Choose(
    account: Account,
    marks: Map<String, FruitMark>,
    isLying: Boolean,
    onNotYet: (() -> Unit)?,
    onChoose: (Fruit) -> Unit,
) {
    var rarity by remember { mutableStateOf<Rarity?>(null) }
    val fruits = remember(rarity) { FruitCatalog.all.filter { rarity == null || it.rarity == rarity }.sortedWith(MostLikelyFirst) }
    val grid = remember(rarity) { LazyGridState() } // Every filter starts at the top.
    Column(Modifier.fillMaxSize()) {
        Row(
            // The end is for the button that closes the panel.
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 60.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AccountTile(account.name, account.color, Modifier.size(42.dp), textSize = 17)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.which_fruit), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(
                    account.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isLying && onNotYet != null) NotYet(onNotYet)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterBlock(stringResource(R.string.filter_all), rarity == null, { rarity = null })
            Rarity.entries.forEach { FilterBlock(stringResource(it.label), rarity == it, { rarity = it }, color = it.color) }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(80.dp),
            state = grid,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(fruits, key = { it.id }) { fruit ->
                FruitTile(
                    fruit,
                    onClick = { onChoose(fruit) },
                    modifier = Modifier.animateItem(),
                    quantity = account.quantityOf(fruit.id),
                    wished = marks[fruit.id]?.wished == true,
                    footer = {}, // No room for the rarity, which the colour tells.
                )
            }
        }
        if (!isLying && onNotYet != null) NotYet(onNotYet, Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp))
    }
}

@Composable
private fun NotYet(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SoftButton(stringResource(R.string.spin_not_yet), onClick, modifier, icon = R.drawable.ic_undo, color = Palette.Mist)
}

/** A big picture of the [fruit] and, below it or at its side, the [content]. */
@Composable
private fun FruitPage(fruit: Fruit, isLying: Boolean, faded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val picture: @Composable (Dp) -> Unit = { size ->
        Box(
            Modifier.size(size).glow(fruit.rarity.color, strength = if (faded) 0.15f else 0.45f, spread = 0.5f),
            contentAlignment = Alignment.Center,
        ) { FruitImage(fruit, Modifier.size(size * 0.8f).popIn(fruit.id), alpha = if (faded) 0.4f else 1f) }
    }
    if (isLying) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            picture(180.dp)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            picture(180.dp)
            content()
        }
    }
}

@Composable
private fun PageText(title: String, text: String, isLying: Boolean) {
    val align = if (isLying) TextAlign.Start else TextAlign.Center
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = align, modifier = Modifier.fillMaxWidth().semantics { heading() })
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist, textAlign = align, modifier = Modifier.fillMaxWidth())
    }
}

/** A line that gets shorter until the panel goes away. */
@Composable
private fun TimeLeft(key: Any, timeMs: Long, color: Color, modifier: Modifier = Modifier) {
    val left = remember(key) { Animatable(1f) }
    LaunchedEffect(left) { left.animateTo(0f, tween(timeMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), easing = LinearEasing)) }
    Box(
        modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer {
                scaleX = left.value
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .background(color),
    )
}
