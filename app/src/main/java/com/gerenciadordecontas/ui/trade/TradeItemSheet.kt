package com.gerenciadordecontas.ui.trade

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.fruits.ValueNote
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.launch

/** One fruit or game pass of the trade: to say that it is permanent, change its value or take it out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeItemSheet(
    item: TradeItem,
    side: Trade.Side,
    marks: Map<String, FruitMark>,
    now: State<Long>,
    onChange: (TradeItem) -> Unit,
    onEditValue: () -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val what = item.what
    val value = item.value(marks)
    AppSheet(onDismiss) { sheet ->
        fun closeAnd(action: () -> Unit) {
            scope.launch { sheet.hide() }.invokeOnCompletion {
                onDismiss()
                action()
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ItemImage(what, Modifier.size(92.dp).popIn(what.id))
                Column {
                    Text(what.name, style = MaterialTheme.typography.headlineSmall)
                    AnimatedContent(value, label = "value") {
                        Text(
                            if (it == null) stringResource(R.string.trade_value_missing) else TradeValue.compact(it),
                            style = if (it == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                            color = if (it == null) Palette.Fog else Palette.Gold,
                        )
                    }
                    marks[what.id]?.let { ValueNote(what, it, now, permanent = item.permanent) }
                }
            }
            if (what is GamePass) PassText(what, side, Modifier.padding(bottom = 6.dp))
            if (what.hasPermanent) {
                Kinds(
                    if (item.permanent) Kind.PERMANENT else Kind.NORMAL,
                    { onChange(item.copy(permanent = it == Kind.PERMANENT)) },
                    Modifier.padding(bottom = 6.dp),
                    kinds = listOf(Kind.NORMAL, Kind.PERMANENT),
                )
            }
            BlockButton(
                stringResource(if (value == null) R.string.trade_value_type else R.string.trade_value_edit),
                { closeAnd(onEditValue) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_edit,
            )
            if (what is Fruit) {
                SoftButton(stringResource(R.string.see_fruit), { closeAnd { onOpenFruit(what) } }, Modifier.fillMaxWidth(), icon = R.drawable.ic_swords)
            }
            SoftButton(
                stringResource(R.string.trade_remove),
                { closeAnd(onRemove) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_delete,
                color = Palette.Danger,
            )
        }
    }
}

/** What a game pass does, what it costs and what the game asks for to trade it. */
@Composable
private fun PassText(pass: GamePass, side: Trade.Side, modifier: Modifier = Modifier) {
    val rule = when {
        side == Trade.Side.MINE -> R.string.passes_give
        pass.isRepeatable -> R.string.pass_receive_repeatable
        else -> R.string.passes_receive
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(pass.text), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.pass_price, groupedNumber(pass.robux)), style = MaterialTheme.typography.bodyMedium, color = Palette.Gold)
        Text(stringResource(rule), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
    }
}
