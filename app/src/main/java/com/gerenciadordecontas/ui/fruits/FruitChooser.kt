package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.flow.drop

/** What the screens for choosing a fruit have in common: search, filters and the grid. */
@Composable
internal fun FruitChooser(
    title: String,
    subtitle: String?,
    marks: Map<String, FruitMark>,
    /** Ids of the fruits that the "Tenho" filter shows. */
    owned: Set<String>,
    order: Comparator<Fruit>,
    onClose: () -> Unit,
    fruits: List<Fruit> = FruitCatalog.all,
    above: @Composable () -> Unit = {},
    below: @Composable () -> Unit = {},
    tile: @Composable LazyGridItemScope.(Fruit) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FruitFilter.ALL) }
    // Read only when the filter changes: a fruit taken out by mistake must not vanish from under the finger.
    val ownedAtStart = remember(filter) { owned }
    val wishedAtStart = remember(filter, marks.isEmpty()) { marks.filterValues { it.wished }.keys }
    val groups = remember(fruits, filter, query, order, ownedAtStart, wishedAtStart) {
        fruitGroups(fruits, filter, query, order, isOwned = { it.id in ownedAtStart }, isWished = { it.id in wishedAtStart })
    }
    val grid = rememberLazyGridState()

    LaunchedEffect(Unit) { snapshotFlow { filter to query }.drop(1).collect { grid.scrollToItem(0) } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(title, onClose, subtitle = subtitle, icon = R.drawable.ic_close)
        above()
        SearchField(query, { query = it }, stringResource(R.string.fruits_search), Modifier.padding(horizontal = 16.dp))
        FruitFilters(filter, { filter = it }, Modifier.padding(vertical = 12.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            state = grid,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (groups.isEmpty()) {
                item("nothing", span = { GridItemSpan(maxLineSpan) }) { NoFruits(filter, query) }
            }
            groups.forEach { (rarity, fruits) ->
                item(rarity, span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(stringResource(rarity.label), Modifier.padding(top = 6.dp, bottom = 2.dp), fruits.size, rarity.color)
                }
                items(fruits, key = { it.id }) { tile(it) }
            }
        }
        below()
    }
}
