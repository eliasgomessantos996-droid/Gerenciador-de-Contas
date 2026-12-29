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
import com.gerenciadordecontas.data.ValuesState
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.GamePass
import com.gerenciadordecontas.domain.GamePassCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.ItemImage
import com.gerenciadordecontas.ui.components.ProblemNotice
import com.gerenciadordecontas.ui.components.RefreshButton
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.listDateText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** The trade value of every fruit and game pass, all in one list, with how old the [values] are. */
@Composable
fun ValuesScreen(
    marks: Map<String, FruitMark>,
    values: ValuesState,
    now: State<Long>,
    onValues: (Tradable, Long?, Long?) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(Shown.ALL) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    // Before the app reads the table, what has no value is not for the user to fill in: the table brings it.
    fun isMissing(item: Tradable) = values.table.readAt != null && marks[item.id]?.value == null
    // The most valuable first and, after them, the ones that nobody has valued yet.
    val all = remember(marks) {
        (FruitCatalog.all.sortedWith(RarestFirst) + GamePassCatalog.all).sortedByDescending { marks[it.id]?.value ?: 0 }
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
        filter == Shown.PASSES -> all.filter { it is GamePass }
        filter == Shown.MISSING -> missing
        filter == Shown.YOURS -> yours
        else -> all
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            stringResource(R.string.values_title),
            onBack,
            subtitle = values.table.readAt?.let { stringResource(R.string.values_read, agoText(now.value - it)) }
                ?: stringResource(R.string.values_from, listDateText()),
        ) { RefreshButton(R.string.values_refresh, values.isReading, onRefresh) }
        SearchField(query, { query = it }, stringResource(R.string.trade_search), Modifier.padding(horizontal = 16.dp))
        LazyColumn(
            contentPadding = screenPadding(top = 12.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.isBlank()) {
                item("help") {
                    Column(Modifier.padding(bottom = 6.dp)) {
                        // While it tries again, the notice stays: it would only blink.
                        ProblemNotice(
                            values.problem,
                            R.string.values_offline_title,
                            R.string.values_offline_text,
                            R.string.values_unavailable_text,
                            onRefresh,
                        )
                        Text(
                            stringResource(
                                when {
                                    filter == Shown.YOURS -> R.string.values_help_yours
                                    values.table.readAt == null -> R.string.values_help_old
                                    else -> R.string.values_help
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.Mist,
                        )
                        FlowRow(
                            Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterBlock(stringResource(R.string.values_all), filter == Shown.ALL, { chosen = Shown.ALL })
                            FilterBlock(stringResource(R.string.game_passes), filter == Shown.PASSES, { chosen = Shown.PASSES })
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
                        val first = missing.firstOrNull()
                        if (first != null) {
                            SoftButton(
                                stringResource(R.string.values_start),
                                { editing = first.id },
                                Modifier.fillMaxWidth().padding(top = 12.dp),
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
                        stringResource(R.string.trade_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Mist,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(shown, key = { it.id }) { item ->
                ValueRow(item, marks[item.id], now, onClick = { editing = item.id }, modifier = Modifier.animateItem())
            }
        }
    }

    ValueSheets(editing?.let { Tradable.find(it) }, { editing = it?.id }, all, ::isMissing, marks, onValues)
}

private enum class Shown { ALL, PASSES, YOURS, MISSING }

@Composable
private fun ValueRow(item: Tradable, mark: FruitMark?, now: State<Long>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ItemImage(item, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (mark?.value == null) {
                    Text(stringResource(R.string.trade_value_missing), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
                } else {
                    ValueNote(mark, now)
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
                        color = item.color,
                    )
                }
            }
        }
    }
}
