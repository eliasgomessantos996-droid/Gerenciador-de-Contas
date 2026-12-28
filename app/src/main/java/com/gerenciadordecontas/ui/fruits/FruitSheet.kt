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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.Stepper
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.launch

/** A fruit of one account, to change how many there are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FruitSheet(fruit: Fruit, account: Account, onChange: (Int) -> Unit, onDismiss: () -> Unit) {
    AppSheet(onDismiss) {
        SheetColumn {
            FruitPortrait(fruit)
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
        }
    }
}

/** A fruit of the catalogue, with the accounts that have it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FruitOwnersSheet(fruit: Fruit, accounts: List<Account>, onOpenAccount: (Account) -> Unit, onDismiss: () -> Unit) {
    val owners = accounts.filter { it.quantityOf(fruit.id) > 0 }
    val scope = rememberCoroutineScope()
    AppSheet(onDismiss) { sheet ->
        SheetColumn {
            FruitPortrait(fruit)
            SectionTitle(
                stringResource(R.string.who_has_it),
                Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
                count = owners.size.takeIf { it > 0 },
                color = fruit.rarity.color,
            )
            if (owners.isEmpty()) {
                Text(
                    stringResource(R.string.nobody_has_it),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.Mist,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                owners.forEach { account ->
                    BlockCard(
                        onClick = {
                            scope.launch { sheet.hide() }.invokeOnCompletion {
                                onDismiss()
                                onOpenAccount(account)
                            }
                        },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AccountTile(account.name, account.color, Modifier.size(40.dp), radius = 12.dp, textSize = 15)
                            Text(
                                account.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                stringResource(R.string.quantity_badge, account.quantityOf(fruit.id)),
                                style = MaterialTheme.typography.titleMedium,
                                color = fruit.rarity.color,
                            )
                        }
                    }
                }
            }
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
private fun FruitPortrait(fruit: Fruit) {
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
        val original = fruit.mutationOf?.let(FruitCatalog::find)
        val details = when {
            original != null -> stringResource(R.string.mutation_of, original.name)
            fruit.beli != null && fruit.robux != null ->
                stringResource(R.string.price_beli, groupedNumber(fruit.beli)) + "  ·  " +
                    stringResource(R.string.price_robux, groupedNumber(fruit.robux))
            else -> null
        }
        if (details != null) {
            Text(details, style = MaterialTheme.typography.titleSmall, color = Palette.Mist, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun Tag(text: String, background: Color = Palette.HullHigh, ink: Color = Palette.Foam) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = ink,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(background).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}
