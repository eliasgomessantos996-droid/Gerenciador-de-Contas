package com.gerenciadordecontas.ui.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.fruits.FruitChooser
import com.gerenciadordecontas.ui.theme.Palette

/** Puts fruits on one side of a trade, up to four. It closes by itself when the side is full. */
@Composable
fun TradePickerScreen(
    side: Trade.Side,
    trade: Trade,
    marks: Map<String, FruitMark>,
    owned: Set<String>,
    onChange: (Trade) -> Unit,
    onClose: () -> Unit,
    /** What the button at the end says. */
    action: String = stringResource(R.string.ready),
) {
    var permanent by rememberSaveable { mutableStateOf(false) }
    val items = trade[side]
    val haptics = LocalHapticFeedback.current
    FruitChooser(
        title = stringResource(side.title),
        subtitle = stringResource(R.string.trade_count, items.size, Trade.MAX_ITEMS),
        marks = marks,
        owned = owned,
        order = RarestFirst,
        onClose = onClose,
        fruits = remember(permanent) { if (permanent) FruitCatalog.all.filter { it.hasPermanent } else FruitCatalog.all },
        above = { Kinds(permanent, { permanent = it }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) },
        below = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(Trade.MAX_ITEMS) { index ->
                    val item = items.getOrNull(index)
                    TradeSlot(
                        item = item,
                        value = item?.value(marks),
                        isNext = false,
                        description = item?.let { stringResource(R.string.trade_remove_one, it.fruit.name) },
                        onClick = { if (item != null) onChange(trade.remove(side, index)) },
                        modifier = Modifier.size(46.dp),
                    )
                }
                BlockButton(action, onClose, Modifier.weight(1f).padding(start = 6.dp), compact = true)
            }
        },
    ) { fruit ->
        val mark = marks[fruit.id]
        FruitTile(
            fruit,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                val changed = trade.add(side, TradeItem(fruit, permanent))
                onChange(changed)
                if (changed[side].size == Trade.MAX_ITEMS) onClose()
            },
            modifier = Modifier.animateItem(),
            quantity = items.count { it.fruit == fruit },
            wished = mark?.wished == true,
            value = if (permanent) mark?.permanentValue else mark?.value,
        )
    }
}

/** Normal or permanent, which are worth very different things. */
@Composable
internal fun Kinds(permanent: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterBlock(stringResource(R.string.kind_normal), !permanent, { onSelect(false) })
        FilterBlock(stringResource(R.string.kind_permanent), permanent, { onSelect(true) }, color = Palette.Gold)
    }
}
