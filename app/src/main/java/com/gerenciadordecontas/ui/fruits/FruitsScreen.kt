package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.components.FruitTile
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.edgeToEdge
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** Every fruit of the game, and which ones the user already has. */
@Composable
fun FruitsScreen(accounts: List<Account>, onOpenAccount: (Account) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FruitFilter.ALL) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val owned = remember(accounts) {
        accounts.flatMap { it.fruits }.groupingBy { it.fruit.id }.fold(0) { total, fruit -> total + fruit.quantity }
    }
    val groups = remember(filter, query, owned) { fruitGroups(filter, query, RarestFirst) { it.id in owned } }
    val reveal = rememberReveal()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenPadding(bottom = DockHeight + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("title", span = { GridItemSpan(maxLineSpan) }) {
            val total = owned.values.sum()
            ScreenTitle(
                title = stringResource(R.string.fruits_title),
                subtitle = pluralStringResource(R.plurals.fruits_count, FruitCatalog.all.size, FruitCatalog.all.size) + "  ·  " +
                    pluralStringResource(R.plurals.fruits_owned, total, total),
            )
        }
        item("filters", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                SearchField(query, { query = it }, stringResource(R.string.fruits_search))
                FruitFilters(filter, { filter = it }, Modifier.edgeToEdge())
            }
        }
        if (groups.isEmpty()) {
            item("nothing", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(if (query.isBlank()) R.string.no_fruits_title else R.string.fruits_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Palette.Mist,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        var index = 0
        groups.forEach { (rarity, fruits) ->
            item(rarity, span = { GridItemSpan(maxLineSpan) }) {
                SectionTitle(stringResource(rarity.label), Modifier.padding(top = 10.dp, bottom = 2.dp), fruits.size, rarity.color)
            }
            val first = index
            items(fruits, key = { it.id }) { fruit ->
                val quantity = owned[fruit.id] ?: 0
                FruitTile(
                    fruit,
                    onClick = { openId = fruit.id },
                    modifier = Modifier.animateItem().reveal(reveal, first + fruits.indexOf(fruit) / 2 + 1),
                    quantity = quantity,
                )
            }
            index += fruits.size
        }
    }

    openId?.let(FruitCatalog::find)?.let { fruit ->
        FruitOwnersSheet(
            fruit = fruit,
            accounts = accounts,
            onOpenAccount = onOpenAccount,
            onDismiss = { openId = null },
        )
    }
}
