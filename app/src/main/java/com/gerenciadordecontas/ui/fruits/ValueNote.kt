package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.valuedText

/**
 * What to know about a value: how much players look for the item or, when the user typed another one, how long ago
 * that was and what the list says. Nothing while there is no value.
 */
@Composable
internal fun ValueNote(item: Tradable, mark: FruitMark, now: State<Long>, modifier: Modifier = Modifier, permanent: Boolean = false) {
    val value = (if (permanent) mark.permanentValue else mark.value) ?: return
    val listed = remember(item, permanent) { ValueList.of(item, permanent) }
    val style = MaterialTheme.typography.bodySmall
    when {
        value != listed?.value -> FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mark.valuedAt != null) Text(valuedText(now.value - mark.valuedAt), style = style, color = Palette.Mist)
            if (listed != null && !listed.isShopPrice) {
                Text(stringResource(R.string.value_listed, TradeValue.compact(listed.value)), style = style, color = Palette.Fog)
            }
        }
        listed.isShopPrice -> Text(stringResource(R.string.value_shop_price), modifier, style = style, color = Palette.Mist)
        listed.demand != null ->
            StatusLine(stringResource(listed.demand.label), listed.demand.color, modifier, MaterialTheme.typography.labelMedium, maxLines = 2)
    }
}
