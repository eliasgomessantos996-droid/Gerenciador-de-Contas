package com.gerenciadordecontas.ui.shop

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RobuxDeal
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.robuxDeals
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.Bar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.edgeToEdge
import com.gerenciadordecontas.ui.groupedNumber
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.tableText
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

private enum class RobuxKind(@param:StringRes val label: Int) {
    ALL(R.string.values_all),
    FRUITS(R.string.fruits),
    PASSES(R.string.game_passes),
}

private val budgets = listOf(500, 1_000, 2_000)

/** How much trade value each Robux buys, for everything that can be bought with Robux and traded. */
@Composable
fun RobuxScreen(
    marks: Map<String, FruitMark>,
    /** When the table of values was read, as in the [com.gerenciadordecontas.domain.ValueTable]. */
    tableReadAt: Long?,
    now: State<Long>,
    onOpenFruit: (Fruit) -> Unit,
    onBack: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(RobuxKind.ALL) }
    var budget by rememberSaveable { mutableStateOf<Int?>(null) }
    val deals = remember(marks) { marks.robuxDeals() }
    val shown = deals.filter { deal ->
        val limit = budget
        (kind == RobuxKind.ALL || (kind == RobuxKind.FRUITS) == (deal.item is Fruit)) && (limit == null || deal.robux <= limit)
    }
    val longest = shown.firstOrNull()?.let { it.value.toDouble() / it.robux } ?: 1.0

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(stringResource(R.string.shop_robux), onBack, subtitle = stringResource(R.string.robux_subtitle))
        LazyColumn(
            contentPadding = screenPadding(top = 0.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item("help") {
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.robux_help), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    Row(
                        Modifier.edgeToEdge().horizontalScroll(rememberScrollState()).selectableGroup().padding(PaddingValues(horizontal = 16.dp)),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (option in RobuxKind.entries) FilterBlock(stringResource(option.label), option == kind, { kind = option })
                    }
                    Row(
                        Modifier.edgeToEdge().horizontalScroll(rememberScrollState()).padding(PaddingValues(horizontal = 16.dp)),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (option in budgets) {
                            FilterBlock(
                                stringResource(R.string.robux_up_to, groupedNumber(option)),
                                option == budget,
                                { budget = option.takeIf { it != budget } },
                                color = Palette.Sea,
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                item("nothing") {
                    Text(stringResource(R.string.robux_nothing), style = MaterialTheme.typography.bodyLarge, color = Palette.Mist, modifier = Modifier.padding(vertical = 24.dp))
                }
            }
            itemsIndexed(shown, key = { _, deal -> deal.item.id }) { index, deal ->
                DealRow(index + 1, deal, longest, (deal.item as? Fruit)?.let { fruit -> { onOpenFruit(fruit) } }, Modifier.animateItem())
            }
            item("source") {
                Text(
                    tableText(tableReadAt, now.value),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Fog,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DealRow(position: Int, deal: RobuxDeal, longest: Double, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    BlockCard(modifier, onClick, padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ItemImage(deal.item, Modifier.size(46.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.robux_position, position, deal.item.name),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(TradeValue.compact(deal.perRobux), style = MaterialTheme.typography.titleSmall)
                }
                Bar((deal.value.toDouble() / deal.robux / longest).toFloat(), Palette.Gold, height = 8.dp, track = false)
                Text(
                    stringResource(R.string.robux_deal, groupedNumber(deal.robux), TradeValue.compact(deal.value)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Mist,
                )
            }
        }
    }
}
