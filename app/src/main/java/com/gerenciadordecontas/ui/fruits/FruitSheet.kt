package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.Stepper
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.launch

/** A fruit of one account, to change how many there are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FruitSheet(
    fruit: Fruit,
    mark: FruitMark,
    account: Account,
    onChange: (Int) -> Unit,
    onOpenFruit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    AppSheet(onDismiss) { sheet ->
        SheetColumn {
            FruitPortrait(fruit, mark)
            BlockCard(Modifier.padding(top = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.quantity_in, account.name),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Stepper(account.quantityOf(fruit.id), onChange, Modifier.width(148.dp), color = fruit.rarity.color)
                }
            }
            SoftButton(
                stringResource(R.string.see_fruit),
                {
                    scope.launch { sheet.hide() }.invokeOnCompletion {
                        onDismiss()
                        onOpenFruit()
                    }
                },
                Modifier.fillMaxWidth().padding(top = 10.dp),
                icon = R.drawable.ic_swords,
            )
        }
    }
}

/** After a roll, when the account already has the fruit that came out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatedSheet(fruit: Fruit, mark: FruitMark, account: Account, onAnswer: (kept: Boolean) -> Unit, onDismiss: () -> Unit) {
    AppSheet(onDismiss) {
        SheetColumn {
            FruitPortrait(fruit, mark)
            Text(
                stringResource(R.string.repeated_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(
                stringResource(R.string.repeated_text, account.name, fruit.name),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            BlockButton(stringResource(R.string.threw_away), { onAnswer(false) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_delete)
            SoftButton(
                stringResource(R.string.kept_anyway),
                { onAnswer(true) },
                Modifier.fillMaxWidth().padding(top = 10.dp),
                icon = R.drawable.ic_check,
            )
        }
    }
}

@Composable
private fun SheetColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun FruitPortrait(fruit: Fruit, mark: FruitMark) {
    val color = fruit.rarity.color
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(196.dp).glow(color, strength = 0.45f, spread = 0.5f), contentAlignment = Alignment.Center) {
            FruitImage(fruit, Modifier.size(156.dp).popIn(fruit.id))
        }
        Text(fruit.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (fruit.portugueseName != fruit.name) {
            Text(fruit.portugueseName, style = MaterialTheme.typography.bodyLarge, color = Palette.Mist)
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag(stringResource(fruit.rarity.label), background = color, ink = Palette.Abyss)
            Tag(stringResource(fruit.type.label))
        }
        if (mark.value != null) {
            Text(
                stringResource(R.string.trade_value) + "  " + TradeValue.compact(mark.value),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Gold,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
internal fun Tag(text: String, background: Color = Palette.HullHigh, ink: Color = Palette.Foam) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = ink,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(background).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}
