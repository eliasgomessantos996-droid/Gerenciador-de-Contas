package com.gerenciadordecontas.ui.fruits

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.label
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** What the grid shows. An enum so that it survives a rotation without any extra work. */
enum class FruitFilter(val rarity: Rarity? = null) {
    ALL,
    OWNED,
    WISHED,
    ON_SALE,
    MYTHICAL(Rarity.MYTHICAL),
    LEGENDARY(Rarity.LEGENDARY),
    RARE(Rarity.RARE),
    UNCOMMON(Rarity.UNCOMMON),
    COMMON(Rarity.COMMON);

    companion object {
        /** For choosing a fruit, whatever the shops have. */
        val withoutShops: List<FruitFilter> = entries - ON_SALE
    }
}

/** The [fruits] to show, grouped by rarity. A search looks at all of them, whatever the filter. */
fun fruitGroups(
    fruits: List<Fruit>,
    filter: FruitFilter,
    query: String,
    order: Comparator<Fruit>,
    isOwned: (Fruit) -> Boolean,
    isWished: (Fruit) -> Boolean,
    isOnSale: (Fruit) -> Boolean = { false },
): Map<Rarity, List<Fruit>> = fruits
    .filter { fruit ->
        when {
            query.isNotBlank() -> fruit.matches(query)
            filter == FruitFilter.OWNED -> isOwned(fruit)
            filter == FruitFilter.WISHED -> isWished(fruit)
            filter == FruitFilter.ON_SALE -> isOnSale(fruit)
            else -> filter.rarity == null || fruit.rarity == filter.rarity
        }
    }
    .sortedWith(order)
    .groupBy { it.rarity }

@Composable
fun FruitFilters(
    selected: FruitFilter,
    onSelect: (FruitFilter) -> Unit,
    modifier: Modifier = Modifier,
    filters: List<FruitFilter> = FruitFilter.withoutShops,
) {
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(PaddingValues(horizontal = 16.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { filter ->
            val text = when (filter) {
                FruitFilter.ALL -> R.string.filter_all
                FruitFilter.OWNED -> R.string.filter_owned
                FruitFilter.WISHED -> R.string.filter_wished
                FruitFilter.ON_SALE -> R.string.filter_on_sale
                else -> filter.rarity!!.label
            }
            FilterBlock(
                stringResource(text),
                selected = filter == selected,
                onClick = { onSelect(filter) },
                color = when (filter) {
                    FruitFilter.WISHED -> Palette.Heart
                    FruitFilter.ON_SALE -> Palette.Tide
                    else -> filter.rarity?.color ?: Palette.Foam
                },
            )
        }
    }
}

/** What a grid says when there is nothing in it. */
@Composable
internal fun NoFruits(filter: FruitFilter, query: String, @StringRes notFound: Int = R.string.fruits_not_found) {
    Text(
        stringResource(
            when {
                query.isNotBlank() -> notFound
                filter == FruitFilter.WISHED -> R.string.no_wishes
                filter == FruitFilter.ON_SALE -> R.string.shop_not_known
                else -> R.string.no_fruits_title
            },
        ),
        style = MaterialTheme.typography.bodyLarge,
        color = Palette.Mist,
        modifier = Modifier.padding(vertical = 24.dp),
    )
}
