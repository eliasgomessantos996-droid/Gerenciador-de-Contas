package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FruitTile

/** Chooses the fruits that the notice of the shop is going to name. */
@Composable
fun WishListScreen(
    marks: Map<String, FruitMark>,
    /** Ids of the fruits that some account has. */
    owned: Set<String>,
    onWish: (Fruit, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    FruitChooser(
        title = stringResource(R.string.wishes),
        subtitle = stringResource(R.string.wishes_subtitle),
        marks = marks,
        owned = owned,
        order = RarestFirst,
        onClose = onClose,
        fruits = FruitCatalog.sold,
        below = {
            BlockButton(
                stringResource(R.string.finish),
                onClose,
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                icon = R.drawable.ic_check,
            )
        },
    ) { fruit ->
        val wished = marks[fruit.id]?.wished == true
        FruitTile(
            fruit,
            onClick = {
                haptics.performHapticFeedback(if (wished) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onWish(fruit, !wished)
            },
            modifier = Modifier.animateItem(),
            highlighted = wished,
            wished = wished,
        )
    }
}
