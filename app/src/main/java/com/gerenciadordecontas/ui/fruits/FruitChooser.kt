package com.gerenciadordecontas.ui.fruits

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.GamePassCatalog
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import kotlinx.coroutines.flow.drop

/** The game passes of a [FruitChooser]. */
internal class PassShelf(
    /** Shows them in the place of the fruits. Otherwise only the search finds them. */
    val isOpen: Boolean,
    /** What to know before choosing one. */
    val note: String,
    val tile: @Composable LazyGridItemScope.(GamePass) -> Unit,
)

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
    /** Null when only fruits can be chosen. */
    passes: PassShelf? = null,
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
    val isSearching = query.isNotBlank()
    val passesOnly = passes?.isOpen == true && !isSearching
    // A search looks at everything, whatever is on the screen.
    val shownGroups = if (passesOnly) emptyMap() else groups
    val shownPasses = remember(query, isSearching, passes?.isOpen) {
        if (passes != null && (passes.isOpen || isSearching)) GamePassCatalog.all.filter { it.matches(query) } else emptyList()
    }

    // Another list starts from the top.
    val isShelfOpen by rememberUpdatedState(passes?.isOpen)
    LaunchedEffect(Unit) { snapshotFlow { Triple(filter, query, isShelfOpen) }.drop(1).collect { grid.scrollToItem(0) } }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(title, onClose, subtitle = subtitle, icon = R.drawable.ic_close)
        above()
        SearchField(
            query,
            { query = it },
            stringResource(if (passes == null) R.string.fruits_search else R.string.trade_search),
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        )
        AnimatedVisibility(passes?.isOpen != true) { FruitFilters(filter, { filter = it }, Modifier.padding(bottom = 12.dp)) }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            state = grid,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            fun passGroup() {
                if (passes == null || shownPasses.isEmpty()) return
                item("passes", span = wholeRow) {
                    if (passesOnly) {
                        Text(passes.note, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    } else {
                        SectionTitle(stringResource(R.string.game_passes), Modifier.padding(top = 6.dp, bottom = 2.dp), shownPasses.size, Palette.Gold)
                    }
                }
                items(shownPasses, key = { it.id }) { passes.tile(this, it) }
            }
            if (shownGroups.isEmpty() && shownPasses.isEmpty()) {
                item("nothing", span = wholeRow) {
                    NoFruits(filter, query, notFound = if (passes == null) R.string.fruits_not_found else R.string.trade_not_found)
                }
            }
            if (passes?.isOpen == true) passGroup()
            shownGroups.forEach { (rarity, fruits) ->
                item(rarity, span = wholeRow) {
                    SectionTitle(stringResource(rarity.label), Modifier.padding(top = 6.dp, bottom = 2.dp), fruits.size, rarity.color)
                }
                items(fruits, key = { it.id }) { tile(it) }
            }
            if (passes?.isOpen == false) passGroup()
        }
        below()
    }
}

private val wholeRow: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
