package com.gerenciadordecontas.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.Worth
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.theme.Palette

/** "40M", or "40M + ?" when something has no value yet. */
val Worth.valueText: String get() = sum(TradeValue.compact(value), missing.isNotEmpty())

private fun sum(text: String, hasUnknown: Boolean) = if (hasUnknown) "$text + ?" else text

/** A dash when nothing is sold for that money, as with a game pass and the dealer. */
@Composable
private fun price(total: Long, worth: Worth, text: @Composable (String) -> String): String {
    val hasUnknown = worth.unpriced.isNotEmpty()
    return if (total == 0L && !hasUnknown) "–" else sum(text(groupedNumber(total)), hasUnknown)
}

/** What a group of fruits and game passes is worth in a trade, bigger and in its own colour, and what it costs in the game. */
@Composable
fun Totals(worth: Worth, modifier: Modifier = Modifier) {
    Column(modifier) {
        Total(
            stringResource(R.string.total_value),
            if (worth.isEmpty) "–" else worth.valueText,
            MaterialTheme.typography.titleLarge,
            Palette.Gold,
        )
        Total(
            stringResource(R.string.total_shop),
            price(worth.beli, worth) { stringResource(R.string.price_beli, it) },
            MaterialTheme.typography.titleSmall,
            Palette.Sea,
        )
        Total(
            stringResource(R.string.total_robux),
            price(worth.robux, worth) { it },
            MaterialTheme.typography.titleSmall,
            Palette.Foam,
        )
    }
}

@Composable
private fun Total(label: String, amount: String, style: TextStyle, color: Color) {
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        AnimatedContent(
            targetState = amount,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.CenterEnd,
            label = "total",
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        ) {
            Text(
                it,
                style = style,
                color = color,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
