package com.gerenciadordecontas.ui.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.StoredFruit
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.FruitChip
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.shop.ShopMarks
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** A fruit that was searched for and, below it, every account that has it. */
@Composable
internal fun StoredFruitCard(
    stored: StoredFruit,
    value: Long?,
    shops: List<Shop>,
    onOpenFruit: (Fruit) -> Unit,
    onOpenAccount: (Account) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fruit = stored.fruit
    BlockCard(modifier, padding = PaddingValues(0.dp)) {
        Column {
            Row(
                Modifier.clickable(role = Role.Button) { onOpenFruit(fruit) }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                FruitBlock(fruit, 52.dp)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            fruit.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (shops.isNotEmpty()) ShopMarks(shops)
                    }
                    StatusLine(
                        stringResource(fruit.rarity.label) + "  ·  " + pluralStringResource(R.plurals.search_stored, stored.quantity, stored.quantity),
                        fruit.rarity.color,
                        maxLines = 2,
                    )
                }
                if (value != null) Text(TradeValue.compact(value), style = MaterialTheme.typography.titleSmall, color = Palette.Gold, maxLines = 1)
            }
            for (account in stored.owners) {
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Palette.Line.copy(alpha = 0.5f))
                Owner(account, fruit, onClick = { onOpenAccount(account) })
            }
        }
    }
}

@Composable
private fun Owner(account: Account, fruit: Fruit, onClick: () -> Unit) {
    Row(
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AccountTile(account.name, account.color, Modifier.size(38.dp), radius = 12.dp, textSize = 14)
        Text(
            account.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(R.string.quantity_badge, account.quantityOf(fruit.id)),
            style = MaterialTheme.typography.titleSmall,
            color = fruit.rarity.color,
        )
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Palette.Fog)
    }
}

/** What was searched for and is in no account. */
@Composable
internal fun NotStoredCard(fruits: List<Fruit>, onSale: Map<Fruit, List<Shop>>, onOpenFruit: (Fruit) -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.search_nobody), style = MaterialTheme.typography.titleSmall, color = Palette.Mist)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (fruit in fruits) {
                    FruitChip(fruit, onClick = { onOpenFruit(fruit) }, badge = onSale[fruit]?.let { shops -> { ShopMarks(shops) } })
                }
            }
        }
    }
}
