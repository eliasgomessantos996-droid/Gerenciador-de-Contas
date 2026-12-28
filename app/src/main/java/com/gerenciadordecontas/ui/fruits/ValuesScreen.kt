package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import com.gerenciadordecontas.ui.valuedText

/** The trade value of every fruit, all in one list, to be filled in and kept up to date. */
@Composable
fun ValuesScreen(marks: Map<String, FruitMark>, now: State<Long>, onValues: (Fruit, Long?, Long?) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyMissing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    fun isMissing(fruit: Fruit) = marks[fruit.id]?.valuedAt == null
    val all = remember { FruitCatalog.all.sortedWith(RarestFirst) }
    val shown = remember(query, onlyMissing, marks) {
        all.filter { if (query.isBlank()) !onlyMissing || isMissing(it) else it.matches(query) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            stringResource(R.string.values_title),
            onBack,
            subtitle = stringResource(R.string.values_count, all.count { !isMissing(it) }, all.size),
        )
        SearchField(query, { query = it }, stringResource(R.string.fruits_search), Modifier.padding(horizontal = 16.dp))
        LazyColumn(
            contentPadding = screenPadding(top = 12.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.isBlank()) {
                item("help") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        Text(stringResource(R.string.values_help), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterBlock(stringResource(R.string.filter_all), !onlyMissing, { onlyMissing = false })
                            FilterBlock(stringResource(R.string.values_missing_filter), onlyMissing, { onlyMissing = true })
                        }
                        val first = all.firstOrNull(::isMissing)
                        if (first != null) {
                            SoftButton(
                                stringResource(R.string.values_start),
                                { editing = first.id },
                                Modifier.fillMaxWidth(),
                                icon = R.drawable.ic_edit,
                                color = Palette.Gold,
                            )
                        }
                    }
                }
            }
            if (shown.isEmpty()) {
                item("nothing") {
                    Text(
                        stringResource(if (query.isBlank()) R.string.values_all_done else R.string.fruits_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Mist,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { fruit ->
                ValueRow(fruit, marks[fruit.id], now, onClick = { editing = fruit.id }, modifier = Modifier.animateItem())
            }
        }
    }

    editing?.let(FruitCatalog::find)?.let { fruit ->
        val next = nextToFill(all, fruit, ::isMissing)
        ValueSheet(
            fruit = fruit,
            mark = marks[fruit.id] ?: FruitMark(),
            onSave = { value, permanent -> onValues(fruit, value, permanent) },
            onDismiss = { editing = null },
            next = next,
            onNext = { editing = next?.id },
        )
    }
}

/** The next fruit without a value after [current], going back to the start of the list if needed. */
private fun nextToFill(all: List<Fruit>, current: Fruit, isMissing: (Fruit) -> Boolean): Fruit? {
    val at = all.indexOf(current)
    return (all.drop(at + 1) + all.take(at)).firstOrNull(isMissing)
}

@Composable
private fun ValueRow(fruit: Fruit, mark: FruitMark?, now: State<Long>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FruitImage(fruit, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(fruit.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (mark?.valuedAt == null) stringResource(R.string.trade_value_missing) else valuedText(now.value - mark.valuedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (mark?.valuedAt == null) Palette.Fog else Palette.Mist,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                mark?.value?.let {
                    Text(TradeValue.compact(it), style = MaterialTheme.typography.titleMedium, color = Palette.Gold, textAlign = TextAlign.End)
                }
                mark?.permanentValue?.let {
                    Text(
                        stringResource(R.string.trade_value_permanent_short, TradeValue.compact(it)),
                        style = MaterialTheme.typography.labelMedium,
                        color = fruit.rarity.color,
                    )
                }
            }
        }
    }
}
