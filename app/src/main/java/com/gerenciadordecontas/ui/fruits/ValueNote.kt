package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.icon
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.valuedText

/**
 * What to know about a value: how much players look for the item and where the value is going or, when the user typed
 * another one, how long ago that was and what the table says. Nothing while there is no value.
 */
@Composable
internal fun ValueNote(mark: FruitMark, now: State<Long>, modifier: Modifier = Modifier, permanent: Boolean = false) {
    val own = if (permanent) mark.ownPermanentValue else mark.ownValue
    val listed = if (permanent) mark.listedPermanent else mark.listed
    val style = MaterialTheme.typography.bodySmall
    when {
        own != null -> FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (mark.valuedAt != null) Text(valuedText(now.value - mark.valuedAt), style = style, color = Palette.Mist)
            if (listed != null && listed.source != ListedValue.Source.SHOP) {
                Text(stringResource(R.string.value_listed, TradeValue.compact(listed.value)), style = style, color = Palette.Fog)
            }
        }
        listed == null -> Unit
        listed.source == ListedValue.Source.SHOP ->
            Text(stringResource(R.string.value_shop_price), modifier, style = style, color = Palette.Mist)
        else -> FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listed.demand?.let { StatusLine(stringResource(it.label), it.color, style = MaterialTheme.typography.labelMedium, maxLines = 2) }
            listed.trend?.let { TrendLine(it) }
        }
    }
}

@Composable
private fun TrendLine(trend: Trend) {
    // As wide as the dot of a StatusLine with its margin, for when one ends up below the other.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(painterResource(trend.icon), null, Modifier.size(13.dp), tint = trend.color)
        Text(stringResource(trend.label), style = MaterialTheme.typography.labelMedium, color = trend.color)
    }
}
