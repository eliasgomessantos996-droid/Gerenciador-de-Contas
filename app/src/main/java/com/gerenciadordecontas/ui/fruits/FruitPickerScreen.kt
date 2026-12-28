package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.components.Stepper
import com.gerenciadordecontas.ui.theme.color

/** A roll usually gives an ordinary fruit, so those come first when registering one. */
internal val MostLikelyFirst: Comparator<Fruit> =
    compareBy<Fruit> { it.rarity }.thenBy { it.beli ?: Int.MAX_VALUE }.thenBy { it.name }

/** "Which fruit came out?" of a [roll]: one tap answers it. The [account] is null when it no longer exists. */
@Composable
fun RolledFruitScreen(
    account: Account?,
    roll: Roll?,
    marks: Map<String, FruitMark>,
    onAnswer: (fruit: Fruit, kept: Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var repeated by remember { mutableStateOf<Fruit?>(null) }
    val haptics = LocalHapticFeedback.current
    FruitChooser(
        title = stringResource(R.string.which_fruit),
        subtitle = account?.name ?: stringResource(R.string.deleted_account),
        marks = marks,
        owned = account?.fruitIds().orEmpty(),
        order = MostLikelyFirst,
        onClose = onClose,
    ) { fruit ->
        FruitTile(
            fruit,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                // The game only stores one of each fruit, so a repeated one is usually thrown away.
                if (account != null && account.quantityWithout(roll, fruit.id) > 0) repeated = fruit else onAnswer(fruit, true)
            },
            modifier = Modifier.animateItem(),
            quantity = account?.quantityOf(fruit.id) ?: 0,
            wished = marks[fruit.id]?.wished == true,
        )
    }

    val fruit = repeated
    if (fruit != null && account != null) {
        RepeatedSheet(
            fruit = fruit,
            mark = marks[fruit.id] ?: FruitMark(),
            account = account,
            onAnswer = { kept -> onAnswer(fruit, kept) },
            onDismiss = { repeated = null },
        )
    }
}

/** Marks everything that an account has stored. */
@Composable
fun AccountFruitsScreen(
    account: Account,
    marks: Map<String, FruitMark>,
    onChange: (Fruit, Int) -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    FruitChooser(
        title = stringResource(R.string.fruits_of, account.name),
        subtitle = null,
        marks = marks,
        owned = account.fruitIds(),
        order = RarestFirst,
        onClose = onClose,
        below = {
            BlockButton(
                stringResource(R.string.finish),
                onClose,
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                icon = R.drawable.ic_check,
            )
        },
    ) { fruit ->
        val quantity = account.quantityOf(fruit.id)
        FruitTile(
            fruit,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onChange(fruit, +1)
            },
            modifier = Modifier.animateItem(),
            highlighted = quantity > 0,
            footer = if (quantity == 0) {
                null
            } else {
                {
                    Stepper(
                        quantity,
                        { onChange(fruit, it) },
                        // Swallows a near miss, which would otherwise reach the tile and add one.
                        Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }.padding(top = 2.dp),
                        color = fruit.rarity.color,
                        buttonSize = 34.dp,
                    )
                }
            },
        )
    }
}

private fun Account.fruitIds(): Set<String> = fruits.mapTo(mutableSetOf()) { it.fruit.id }
