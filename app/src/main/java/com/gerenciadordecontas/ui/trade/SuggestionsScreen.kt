package com.gerenciadordecontas.ui.trade

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Suggestion
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.TradeResult
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.domain.suggestionsFor
import com.gerenciadordecontas.domain.worthOf
import com.gerenciadordecontas.ui.accounts.Mascot
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.EmptyState
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.valueText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.Palette
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What each account could give for [theirs], the fruits the user wants. */
@Composable
fun SuggestionsScreen(
    theirs: List<TradeItem>,
    accounts: List<Account>,
    marks: Map<String, FruitMark>,
    onUse: (Suggestion) -> Unit,
    onBack: () -> Unit,
) {
    // Null while it is being worked out, which takes a moment for an account with every fruit.
    val suggestions by produceState<List<Suggestion>?>(null, theirs, accounts, marks) {
        value = withContext(Dispatchers.Default) { suggestionsFor(theirs, accounts, marks) }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(stringResource(R.string.suggestions_title), onBack)
        LazyColumn(
            contentPadding = screenPadding(top = 4.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("wanted") { WantedCard(theirs, marks) }
            val found = suggestions ?: return@LazyColumn
            if (found.isEmpty()) {
                item("none") {
                    EmptyState(
                        title = stringResource(R.string.suggestions_none),
                        text = stringResource(R.string.suggestions_none_text),
                        modifier = Modifier.padding(top = 32.dp),
                        picture = { Mascot(Modifier.popIn(Unit)) },
                    )
                }
            } else {
                item("note") {
                    Text(
                        stringResource(R.string.suggestions_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Mist,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
            items(found, key = { it.account.id }) { SuggestionCard(it, marks, onUse = { onUse(it) }, Modifier.animateItem()) }
        }
    }
}

@Composable
private fun WantedCard(items: List<TradeItem>, marks: Map<String, FruitMark>) {
    BlockCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                SectionTitle(stringResource(R.string.suggestions_wanted), color = Trade.Side.THEIRS.color)
                Text(
                    worthOf(items, marks).valueText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Palette.Gold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Slots(items, marks)
        }
    }
}

@Composable
private fun Slots(items: List<TradeItem>, marks: Map<String, FruitMark>) {
    val names = items.joinToString { it.fruit.name }
    Row(Modifier.semantics { contentDescription = names }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (item in items) {
            TradeSlot(item, item.value(marks), isNext = false, description = null, onClick = {}, modifier = Modifier.size(46.dp))
        }
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion, marks: Map<String, FruitMark>, onUse: () -> Unit, modifier: Modifier = Modifier) {
    val account = suggestion.account
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AccountTile(account.name, account.color, Modifier.size(44.dp))
                Column(Modifier.weight(1f)) {
                    Text(account.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Status(suggestion)
                }
                Text(suggestion.result.mine.valueText, style = MaterialTheme.typography.titleMedium, color = Palette.Gold, maxLines = 1)
            }
            if (suggestion.reach == Suggestion.Reach.REFUSED) {
                Text(stringResource(R.string.suggestions_refused_text), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            }
            // On a very narrow screen the button goes below four fruits.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Slots(suggestion.items, marks)
                val use = stringResource(R.string.suggestions_use)
                val size = Modifier.widthIn(min = 84.dp)
                if (suggestion.isFair) BlockButton(use, onUse, size, compact = true) else SoftButton(use, onUse, size)
            }
        }
    }
}

/** Neither side loses anything worth mentioning, and the game accepts it. */
private val Suggestion.isFair: Boolean
    get() = reach == Suggestion.Reach.ENOUGH && result.verdict == TradeResult.Verdict.FAIR

@Composable
private fun Status(suggestion: Suggestion) {
    val difference = TradeValue.compact(abs(suggestion.lacking))
    val (text, color) = when (suggestion.reach) {
        Suggestion.Reach.SHORT -> stringResource(R.string.suggestions_short, difference) to Palette.Ember
        Suggestion.Reach.REFUSED -> stringResource(R.string.suggestions_refused) to Palette.Ember
        Suggestion.Reach.ENOUGH ->
            if (suggestion.isFair) {
                stringResource(R.string.suggestions_fair) to Palette.Sea
            } else {
                stringResource(R.string.suggestions_over, difference) to Palette.Gold
            }
    }
    StatusLine(text, color, maxLines = 2)
}
