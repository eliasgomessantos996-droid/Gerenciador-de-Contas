package com.gerenciadordecontas.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Presents
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.domain.turns
import com.gerenciadordecontas.ui.DockHeight
import com.gerenciadordecontas.ui.accounts.Mascot
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.AccountBadge
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.ButtonPair
import com.gerenciadordecontas.ui.components.EmptyState
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.ScreenTitle
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.StatusLine
import com.gerenciadordecontas.ui.components.cooldownColor
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.components.sharedBlock
import com.gerenciadordecontas.ui.durationText
import com.gerenciadordecontas.ui.rolls.RollImage
import com.gerenciadordecontas.ui.rolls.TodayStrip
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.shop.ShopCards
import com.gerenciadordecontas.ui.spin.SpinButton
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette

@Composable
fun TimerScreen(
    accounts: List<Account>?,
    rolls: List<Roll>?,
    now: State<Long>,
    stock: StockState,
    wishes: List<Fruit>,
    expectsShopNotice: Boolean,
    onOpenShop: () -> Unit,
    presents: Presents.Choice,
    onChoosePresents: (Presents.Choice) -> Unit,
    spinning: Long?,
    onSpin: (Account) -> Unit,
    onStopSpin: (Account) -> Unit,
    onDone: (Account) -> Unit,
    onRegisterFruit: (Account) -> Unit,
    onOpen: (Account) -> Unit,
    onOpenRolls: () -> Unit,
    onAdd: () -> Unit,
) {
    val all = accounts.orEmpty()
    // Only changes when an account changes side, not on every tick.
    val turns by remember(all) { derivedStateOf { all.turns(now.value) } }
    val (ready, waiting) = turns
    val reveal = rememberReveal(ready = accounts != null)
    val haptics = LocalHapticFeedback.current
    val nextPresent by remember(presents.shift) { derivedStateOf { Presents.next(now.value, presents.shift) } }
    val expectsNotice = waiting.isNotEmpty() || expectsShopNotice || (nextPresent != null && presents.slots.isNotEmpty())
    val showNoticeWarning = expectsNotice && !noticesEnabled()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = screenPadding(bottom = DockHeight + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("title") {
            ScreenTitle(
                title = stringResource(R.string.tab_timer),
                subtitle = if (all.isEmpty()) null else summary(ready, waiting, now),
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        if (rolls != null && (all.isNotEmpty() || rolls.isNotEmpty())) {
            item("today") { TodayStrip(rolls, now, onOpenRolls, Modifier.animateItem().reveal(reveal, 0)) }
        }
        nextPresent?.let { next ->
            item("present") { PresentCard(next, now, presents, onChoosePresents, Modifier.animateItem().reveal(reveal, 0)) }
        }
        item("shop") { ShopCards(now, stock, wishes, onOpenShop, Modifier.animateItem().reveal(reveal, 0)) }
        if (accounts != null && all.isEmpty()) {
            item("empty") {
                EmptyState(
                    title = stringResource(R.string.timer_empty_title),
                    text = stringResource(R.string.timer_empty_text),
                    modifier = Modifier.padding(top = 32.dp),
                    picture = { Mascot(Modifier.popIn(Unit)) },
                    action = { BlockButton(stringResource(R.string.add_account), onAdd, icon = R.drawable.ic_add) },
                )
            }
        }
        if (showNoticeWarning) item("warning") { NoticeWarning(Modifier.animateItem()) }

        section("available", R.string.section_available, Palette.Sea, ready) { index, account ->
            TimerCard(
                account = account,
                now = now,
                onOpen = { onOpen(account) },
                status = { if (spinning == account.id) StatusLine(stringResource(R.string.spin_going), Palette.Gold) else Ready(account, now) },
                modifier = Modifier.animateItem().reveal(reveal, index + 1),
                actionBelow = true,
            ) {
                ReadyActions(
                    isSpinning = spinning == account.id,
                    onSpin = { onSpin(account) },
                    onStopSpin = { onStopSpin(account) },
                    onDone = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDone(account)
                    },
                )
            }
        }
        section("blocked", R.string.section_blocked, Palette.Ember, waiting) { index, account ->
            TimerCard(
                account = account,
                now = now,
                onOpen = { onOpen(account) },
                status = { Waiting(account, now) },
                modifier = Modifier.animateItem().reveal(reveal, ready.size + index + 2),
                // With large text the button would leave no room for the name.
                actionBelow = LocalDensity.current.fontScale > 1.25f,
            ) { RolledFruit(account.lastRoll) { onRegisterFruit(account) } }
        }
    }
}

private fun LazyListScope.section(
    key: String,
    title: Int,
    color: Color,
    accounts: List<Account>,
    card: @Composable LazyItemScope.(Int, Account) -> Unit,
) {
    if (accounts.isEmpty()) return
    item(key) {
        SectionTitle(stringResource(title), Modifier.animateItem().padding(top = 10.dp, bottom = 2.dp), count = accounts.size, color = color)
    }
    // The key is the account alone, so that its card travels from one section to the other.
    itemsIndexed(accounts, key = { _, account -> account.id }) { index, account -> card(index, account) }
}

@Composable
private fun summary(ready: List<Account>, waiting: List<Account>, now: State<Long>): String {
    val next = waiting.firstOrNull() ?: return stringResource(R.string.timer_all_available)
    val available = if (ready.isEmpty()) {
        stringResource(R.string.timer_none_available)
    } else {
        pluralStringResource(R.plurals.available_count, ready.size, ready.size)
    }
    return available + "  ·  " + stringResource(R.string.timer_next, durationText(Cooldown.remaining(next.readyAt, now.value)))
}

@Composable
private fun NoticeWarning(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    BlockCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_notifications_off), null, Modifier.size(26.dp), tint = Palette.Gold)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.notices_off_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.notices_off_text), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            }
            SoftButton(stringResource(R.string.turn_on), { context.openNoticeSettings() }, color = Palette.Gold)
        }
    }
}

/** An account, its [status] and what can be done with it, at the side or below. */
@Composable
private fun TimerCard(
    account: Account,
    now: State<Long>,
    onOpen: () -> Unit,
    status: @Composable () -> Unit,
    actionBelow: Boolean,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit,
) {
    BlockCard(modifier, onOpen) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AccountBadge(
                    name = account.name,
                    color = account.color,
                    progress = { Cooldown.progress(account.readyAt, now.value) },
                    modifier = Modifier.sharedBlock("block ${account.id}"),
                )
                Column(Modifier.weight(1f)) {
                    Text(account.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    status()
                }
                if (!actionBelow) action()
            }
            if (actionBelow) action()
        }
    }
}

/** "Ir fazer", which the user taps on the way to the game, and "Feito". */
@Composable
private fun ReadyActions(isSpinning: Boolean, onSpin: () -> Unit, onStopSpin: () -> Unit, onDone: () -> Unit) {
    ButtonPair(
        { SpinButton(isSpinning, onSpin, onStopSpin, it) },
        {
            BlockButton(
                stringResource(R.string.done),
                onDone,
                it,
                icon = R.drawable.ic_check,
                color = Palette.Sea,
                ink = Palette.SeaInk,
                compact = true,
            )
        },
    )
}

/** The fruit that came out of the last roll, or a button to say which one it was. */
@Composable
private fun RolledFruit(lastRoll: Roll?, onRegisterFruit: () -> Unit) {
    AnimatedContent(
        targetState = lastRoll?.takeIf { it.fruit != null },
        transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.6f)) },
        contentAlignment = Alignment.CenterEnd,
        label = "fruit",
    ) { roll ->
        if (roll?.fruit != null) {
            val description = stringResource(R.string.rolled_correct, roll.fruit.name)
            RollImage(
                roll,
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(role = Role.Button, onClick = onRegisterFruit)
                    .semantics { contentDescription = description },
            )
        } else {
            IconBlock(R.drawable.ic_fruit, stringResource(R.string.register_fruit), onRegisterFruit, tint = Palette.Gold)
        }
    }
}

@Composable
private fun Ready(account: Account, now: State<Long>) {
    StatusLine(stringResource(R.string.available), Palette.Sea)
    account.readyAt?.let { Text(agoText(now.value - it), style = MaterialTheme.typography.bodySmall, color = Palette.Mist) }
}

@Composable
private fun Waiting(account: Account, now: State<Long>) {
    val readyAt = account.readyAt ?: return
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            formatCountdown(Cooldown.remaining(readyAt, now.value)),
            style = CountdownStyle,
            color = cooldownColor(Cooldown.progress(readyAt, now.value)),
        )
        Text(
            stringResource(R.string.until, clockText(readyAt)),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Mist,
            maxLines = 1,
        )
    }
}
