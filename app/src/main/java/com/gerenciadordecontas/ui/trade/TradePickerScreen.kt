package com.gerenciadordecontas.ui.trade

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.gerenciadordecontas.ui.components.ItemTile
import com.gerenciadordecontas.ui.fruits.FruitChooser
import com.gerenciadordecontas.ui.fruits.PassShelf
import com.gerenciadordecontas.ui.theme.Palette

/** What there is to choose from. A fruit is worth very different things as a normal one and as a permanent one. */
internal enum class Kind(@param:StringRes val label: Int, val color: Color) {
    NORMAL(R.string.kind_normal, Palette.Foam),
    PERMANENT(R.string.kind_permanent, Palette.Gold),
    PASS(R.string.game_pass, Palette.Gold),
}

/** Puts fruits and game passes on one side of a trade, up to four. It closes by itself when the side is full. */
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
    var kind by rememberSaveable { mutableStateOf(Kind.NORMAL) }
    val items = trade[side]
    val haptics = LocalHapticFeedback.current

    @Composable
    fun LazyGridItemScope.Tile(item: TradeItem) = ItemTile(
        item.what,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            val changed = trade.add(side, item)
            onChange(changed)
            if (changed[side].size == Trade.MAX_ITEMS) onClose()
        },
        modifier = Modifier.animateItem(),
        quantity = items.count { it.what == item.what },
        wished = marks[item.what.id]?.wished == true,
        value = item.value(marks),
    )

    FruitChooser(
        title = stringResource(side.title),
        subtitle = stringResource(R.string.trade_count, items.size, Trade.MAX_ITEMS),
        marks = marks,
        owned = owned,
        order = RarestFirst,
        onClose = onClose,
        fruits = remember(kind) { if (kind == Kind.PERMANENT) FruitCatalog.all.filter { it.hasPermanent } else FruitCatalog.all },
        passes = PassShelf(
            isOpen = kind == Kind.PASS,
            note = stringResource(if (side == Trade.Side.MINE) R.string.passes_give else R.string.passes_receive),
            tile = { Tile(TradeItem(it)) },
        ),
        above = { Kinds(kind, { kind = it }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) },
        below = {
            // The button only goes below when its longest word does not fit next to the slots.
            FlowRow(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(Trade.MAX_ITEMS) { index ->
                        val item = items.getOrNull(index)
                        TradeSlot(
                            item = item,
                            value = item?.value(marks),
                            isNext = false,
                            description = item?.let { stringResource(R.string.trade_remove_one, it.what.name) },
                            onClick = { if (item != null) onChange(trade.remove(side, index)) },
                            modifier = Modifier.size(46.dp),
                        )
                    }
                }
                BlockButton(action, onClose, Modifier.weight(1f), compact = true)
            }
        },
    ) { Tile(TradeItem(it, permanent = kind == Kind.PERMANENT)) }
}

@Composable
internal fun Kinds(selected: Kind, onSelect: (Kind) -> Unit, modifier: Modifier = Modifier, kinds: List<Kind> = Kind.entries) {
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (kind in kinds) FilterBlock(stringResource(kind.label), kind == selected, { onSelect(kind) }, color = kind.color)
    }
}
