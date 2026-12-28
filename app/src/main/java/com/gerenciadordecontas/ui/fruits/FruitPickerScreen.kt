package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.Stepper
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.flow.drop

/** A roll usually gives an ordinary fruit, so those come first when registering one. */
private val MostLikelyFirst: Comparator<Fruit> =
    compareBy<Fruit> { it.rarity }.thenBy { it.beli ?: Int.MAX_VALUE }.thenBy { it.name }

/**
 * Chooses fruits for an account. After a roll ([rolled]) one tap answers "which fruit came out?" and closes;
 * otherwise the user marks everything the account has stored.
 */
@Composable
fun FruitPickerScreen(
    account: Account,
    marks: Map<String, FruitMark>,
    rolled: Boolean,
    onRolled: (fruit: Fruit, kept: Boolean) -> Unit,
    onChange: (Fruit, Int) -> Unit,
    onClose: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FruitFilter.ALL) }
    val owned = remember(account) { account.fruits.associate { it.fruit.id to it.quantity } }
    // Only matters for the "Tenho" filter: a fruit taken out by mistake must not vanish from under the finger.
    val ownedAtStart = remember(filter) { owned.keys }
    val order = if (rolled) MostLikelyFirst else RarestFirst
    val groups = remember(filter, query, order, ownedAtStart, marks) {
        fruitGroups(filter, query, order, isOwned = { it.id in ownedAtStart }, isWished = { marks[it.id]?.wished == true })
    }
    var repeated by remember { mutableStateOf<Fruit?>(null) }
    val haptics = LocalHapticFeedback.current
    val grid = rememberLazyGridState()

    LaunchedEffect(Unit) { snapshotFlow { filter to query }.drop(1).collect { grid.scrollToItem(0) } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            title = if (rolled) stringResource(R.string.which_fruit) else stringResource(R.string.fruits_of, account.name),
            subtitle = if (rolled) account.name else null,
            onBack = onClose,
            icon = R.drawable.ic_close,
        )
        SearchField(query, { query = it }, stringResource(R.string.fruits_search), Modifier.padding(horizontal = 16.dp))
        FruitFilters(filter, { filter = it }, Modifier.padding(vertical = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            state = grid,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (groups.isEmpty()) {
                item("nothing", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(if (query.isBlank()) R.string.no_fruits_title else R.string.fruits_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Mist,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            groups.forEach { (rarity, fruits) ->
                item(rarity, span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(stringResource(rarity.label), Modifier.padding(top = 6.dp, bottom = 2.dp), fruits.size, rarity.color)
                }
                items(fruits, key = { it.id }) { fruit ->
                    val quantity = owned[fruit.id] ?: 0
                    if (rolled) {
                        FruitTile(
                            fruit,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                // The game only stores one of each fruit, so a repeated one is usually thrown away.
                                if (account.quantityBeforeRoll(fruit.id) > 0) repeated = fruit else onRolled(fruit, true)
                            },
                            modifier = Modifier.animateItem(),
                            quantity = quantity,
                            wished = marks[fruit.id]?.wished == true,
                        )
                    } else {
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
                                        color = rarity.color,
                                        buttonSize = 34.dp,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
        if (!rolled) {
            BlockButton(
                stringResource(R.string.finish),
                onClose,
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                icon = R.drawable.ic_check,
            )
        }
    }

    repeated?.let { fruit ->
        RepeatedSheet(
            fruit = fruit,
            mark = marks[fruit.id] ?: FruitMark(),
            account = account,
            onAnswer = { kept -> onRolled(fruit, kept) },
            onDismiss = { repeated = null },
        )
    }
}
