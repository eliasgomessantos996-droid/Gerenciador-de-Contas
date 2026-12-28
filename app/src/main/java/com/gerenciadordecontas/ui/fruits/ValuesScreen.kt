package com.gerenciadordecontas.ui.fruits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.res.pluralStringResource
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
import com.gerenciadordecontas.ui.listDateText
import com.gerenciadordecontas.ui.oldListDays
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** The trade value of every fruit, all in one list, to be kept up to date. */
@Composable
fun ValuesScreen(marks: Map<String, FruitMark>, now: State<Long>, onValues: (Fruit, Long?, Long?) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(Shown.ALL) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    fun isMissing(fruit: Fruit) = marks[fruit.id]?.value == null
    // The most valuable first and, before them, the ones that nobody has valued yet.
    val all = remember(marks) {
        FruitCatalog.all.sortedWith(compareByDescending<Fruit> { marks[it.id]?.value ?: Long.MAX_VALUE }.then(RarestFirst))
    }
    val missing = all.filter(::isMissing)
    val yours = all.filter { marks[it.id]?.valuedAt != null }
    // The last one of a filter takes the filter with it.
    val filter = when {
        chosen == Shown.MISSING && missing.isEmpty() -> Shown.ALL
        chosen == Shown.YOURS && yours.isEmpty() -> Shown.ALL
        else -> chosen
    }
    val shown = when {
        query.isNotBlank() -> all.filter { it.matches(query) }
        filter == Shown.MISSING -> missing
        filter == Shown.YOURS -> yours
        else -> all
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            stringResource(R.string.values_title),
            onBack,
            subtitle = listDateText(),
        )
        SearchField(query, { query = it }, stringResource(R.string.fruits_search), Modifier.padding(horizontal = 16.dp))
        LazyColumn(
            contentPadding = screenPadding(top = 12.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.isBlank()) {
                item("help") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        Text(
                            oldListDays(now.value)?.let { pluralStringResource(R.plurals.values_help_old, it, it) } ?: stringResource(R.string.values_help),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Mist,
                        )
                        if (missing.isNotEmpty() || yours.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterBlock(stringResource(R.string.filter_all), filter == Shown.ALL, { chosen = Shown.ALL })
                                if (yours.isNotEmpty()) {
                                    FilterBlock(
                                        pluralStringResource(R.plurals.values_yours, yours.size, yours.size),
                                        filter == Shown.YOURS,
                                        { chosen = Shown.YOURS },
                                    )
                                }
                                if (missing.isNotEmpty()) {
                                    FilterBlock(stringResource(R.string.values_missing_filter), filter == Shown.MISSING, { chosen = Shown.MISSING })
                                }
                            }
                        }
                        val first = missing.firstOrNull()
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
                        stringResource(R.string.fruits_not_found),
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

    ValueSheets(editing?.let(FruitCatalog::find), { editing = it?.id }, all, ::isMissing, marks, onValues)
}

private enum class Shown { ALL, YOURS, MISSING }

@Composable
private fun ValueRow(fruit: Fruit, mark: FruitMark?, now: State<Long>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FruitImage(fruit, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(fruit.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mark?.value == null) {
                    Text(stringResource(R.string.trade_value_missing), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
                } else {
                    ValueNote(fruit, mark, now)
                }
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
