package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.ItemTile
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.components.sharedBlock
import com.gerenciadordecontas.ui.edgeToEdge
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.shop.ShopMarks
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** Every fruit of the game, and which ones the user already has. */
@Composable
fun FruitsScreen(
    accounts: List<Account>,
    marks: Map<String, FruitMark>,
    /** Where the fruits are on sale. Empty when nobody knows. */
    onSale: Map<Fruit, List<Shop>>,
    onOpen: (Fruit) -> Unit,
    onOpenValues: () -> Unit,
    grid: LazyGridState = rememberLazyGridState(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FruitFilter.ALL) }
    val owned = remember(accounts) {
        accounts.flatMap { it.fruits }.groupingBy { it.fruit.id }.fold(0) { total, fruit -> total + fruit.quantity }
    }
    val groups = remember(filter, query, owned, marks, onSale) {
        fruitGroups(
            FruitCatalog.all,
            filter,
            query,
            RarestFirst,
            isOwned = { it.id in owned },
            isWished = { marks[it.id]?.wished == true },
            isOnSale = { it in onSale },
        )
    }
    val reveal = rememberReveal()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier.fillMaxSize(),
        state = grid,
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
            ) {
                IconBlock(R.drawable.ic_tag, stringResource(R.string.values_title), onOpenValues, tint = Palette.Gold, background = Palette.Hull)
            }
        }
        item("filters", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                SearchField(query, { query = it }, stringResource(R.string.fruits_search))
                FruitFilters(filter, { filter = it }, Modifier.edgeToEdge(), FruitFilter.entries)
            }
        }
        if (groups.isEmpty()) {
            item("nothing", span = { GridItemSpan(maxLineSpan) }) { NoFruits(filter, query) }
        }
        var index = 0
        groups.forEach { (rarity, fruits) ->
            item(rarity, span = { GridItemSpan(maxLineSpan) }) {
                SectionTitle(stringResource(rarity.label), Modifier.padding(top = 10.dp, bottom = 2.dp), fruits.size, rarity.color)
            }
            val first = index
            items(fruits, key = { it.id }) { fruit ->
                val mark = marks[fruit.id]
                ItemTile(
                    fruit,
                    onClick = { onOpen(fruit) },
                    modifier = Modifier.animateItem().reveal(reveal, first + fruits.indexOf(fruit) / 2 + 1),
                    imageModifier = Modifier.sharedBlock("fruit ${fruit.id}"),
                    quantity = owned[fruit.id] ?: 0,
                    wished = mark?.wished == true,
                    value = mark?.value,
                    badge = onSale[fruit]?.let { shops -> { ShopMarks(shops) } },
                )
            }
            index += fruits.size
        }
    }
}
