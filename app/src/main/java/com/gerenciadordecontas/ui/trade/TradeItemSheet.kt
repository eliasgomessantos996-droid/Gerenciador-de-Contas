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
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.fruits.ValueNote
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.launch

/** One fruit of the trade: to say that it is permanent, change its value or take it out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeItemSheet(
    item: TradeItem,
    marks: Map<String, FruitMark>,
    now: State<Long>,
    onChange: (TradeItem) -> Unit,
    onEditValue: () -> Unit,
    onOpenFruit: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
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
                FruitImage(item.fruit, Modifier.size(92.dp).popIn(item.fruit.id))
                Column {
                    Text(item.fruit.name, style = MaterialTheme.typography.headlineSmall)
                    AnimatedContent(value, label = "value") {
                        Text(
                            if (it == null) stringResource(R.string.trade_value_missing) else TradeValue.compact(it),
                            style = if (it == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                            color = if (it == null) Palette.Fog else Palette.Gold,
                        )
                    }
                    marks[item.fruit.id]?.let { ValueNote(item.fruit, it, now, permanent = item.permanent) }
                }
            }
            if (item.fruit.hasPermanent) {
                Kinds(item.permanent, { onChange(item.copy(permanent = it)) }, Modifier.padding(bottom = 6.dp))
            }
            BlockButton(
                stringResource(if (value == null) R.string.trade_value_type else R.string.trade_value_edit),
                { closeAnd(onEditValue) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_edit,
            )
            SoftButton(stringResource(R.string.see_fruit), { closeAnd(onOpenFruit) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_swords)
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
