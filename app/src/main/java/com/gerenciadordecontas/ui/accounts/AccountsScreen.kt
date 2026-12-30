package com.gerenciadordecontas.ui.accounts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Worth
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.domain.search
import com.gerenciadordecontas.domain.worthOf
import com.gerenciadordecontas.domain.worthOfAll
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.components.AccountBadge
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.EmptyState
import com.gerenciadordecontas.ui.components.FruitRow
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.RollingText
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SearchField
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.Strip
import com.gerenciadordecontas.ui.components.cooldownColor
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.components.sharedBlock
import com.gerenciadordecontas.ui.components.valueText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette

@Composable
fun AccountsScreen(
    accounts: List<Account>?,
    marks: Map<String, FruitMark>,
    /** Where the fruits are on sale. Empty when nobody knows. */
    onSale: Map<Fruit, List<Shop>>,
    now: State<Long>,
    onOpen: (Account) -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    onAdd: () -> Unit,
    onOpenValues: () -> Unit,
    onSettings: () -> Unit,
    list: LazyListState = rememberLazyListState(),
) {
    val all = accounts.orEmpty()
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(all, query) { if (query.isBlank()) null else all.search(query) }
    val available by remember(all) { derivedStateOf { all.count { Cooldown.isReady(it.readyAt, now.value) } } }
    val worth = remember(all, marks) { worthOfAll(all, marks) }
    val reveal = rememberReveal(ready = accounts != null)

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = screenPadding(bottom = DockHeight + if (all.isEmpty()) 16.dp else 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("title") {
                ScreenTitle(
                    title = stringResource(R.string.accounts_title),
                    subtitle = if (all.isEmpty()) {
                        null
                    } else {
                        pluralStringResource(R.plurals.accounts_count, all.size, all.size) + "  ·  " +
                            pluralStringResource(R.plurals.available_count, available, available)
                    },
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    IconBlock(R.drawable.ic_settings, stringResource(R.string.settings), onSettings, tint = Palette.Mist, background = Palette.Hull)
                }
            }
            if (!worth.isEmpty) item("worth") { WorthStrip(worth, onOpenValues, Modifier.reveal(reveal, 0)) }
            if (all.isNotEmpty()) {
                item("search") {
                    SearchField(query, { query = it }, stringResource(R.string.search_all), Modifier.padding(bottom = 4.dp).reveal(reveal, 0))
                }
            }
            if (accounts != null && all.isEmpty()) {
                item("empty") {
                    EmptyState(
                        title = stringResource(R.string.accounts_empty_title),
                        text = stringResource(R.string.accounts_empty_text),
                        modifier = Modifier.padding(top = 48.dp),
                        picture = { Mascot(Modifier.popIn(Unit)) },
                        action = { BlockButton(stringResource(R.string.add_account), onAdd, icon = R.drawable.ic_add) },
                    )
                }
            }
            if (found?.isEmpty == true) {
                item("not found") {
                    Text(
                        stringResource(R.string.search_nothing, query.trim()),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Palette.Mist,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(found?.stored.orEmpty(), key = { it.fruit.id }) {
                StoredFruitCard(it, marks[it.fruit.id]?.value, onSale[it.fruit].orEmpty(), onOpenFruit, onOpen, Modifier.animateItem())
            }
            itemsIndexed(found?.accounts ?: all, key = { _, account -> account.id }) { index, account ->
                AccountCard(account, marks, now, { onOpen(account) }, Modifier.animateItem().reveal(reveal, index + 1))
            }
            found?.notStored?.ifEmpty { null }?.let { item("nobody") { NotStoredCard(it, onSale, onOpenFruit, Modifier.animateItem()) } }
        }
        AnimatedVisibility(
            visible = all.isNotEmpty(),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = DockHeight + 12.dp),
            enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 300f)) { it } + scaleIn(initialScale = 0.8f),
        ) {
            BlockButton(stringResource(R.string.add_account), onAdd, icon = R.drawable.ic_add)
        }
    }
}

/** The fruit from the app icon. */
@Composable
fun Mascot(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier.size(168.dp))
}

/** What everything adds up to. */
@Composable
private fun WorthStrip(worth: Worth, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Strip(R.drawable.ic_tag, stringResource(R.string.worth_all), Palette.Gold, onClick, modifier) {
        RollingText(worth.valueText, CountdownStyle.copy(fontSize = 20.sp, lineHeight = 26.sp), Palette.Gold)
    }
}

@Composable
private fun AccountCard(
    account: Account,
    marks: Map<String, FruitMark>,
    now: State<Long>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val worth = remember(account, marks) { worthOf(account, marks) }
    BlockCard(modifier, onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            AccountBadge(
                name = account.name,
                color = account.color,
                progress = { Cooldown.progress(account.readyAt, now.value) },
                modifier = Modifier.sharedBlock("block ${account.id}"),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        account.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (worth.value > 0) Text(worth.valueText, style = MaterialTheme.typography.titleSmall, color = Palette.Gold, maxLines = 1)
                }
                AccountStatus(account, now)
                if (account.fruits.isNotEmpty()) FruitRow(account.fruits.map { it.fruit }, Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** On its own so that only this text is redone every second. */
@Composable
private fun AccountStatus(account: Account, now: State<Long>) {
    val remaining = Cooldown.remaining(account.readyAt, now.value)
    if (remaining == 0L) {
        StatusLine(stringResource(R.string.available), Palette.Sea)
    } else {
        StatusLine(
            stringResource(R.string.ready_in, formatCountdown(remaining)),
            cooldownColor(Cooldown.progress(account.readyAt, now.value)),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}
