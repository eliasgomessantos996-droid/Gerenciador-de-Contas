package com.gerenciadordecontas.ui.accounts

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.AccountRepository.Password
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.Worth
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.domain.worthOf
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.AdjustTimeSheet
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.BlockDial
import com.gerenciadordecontas.ui.components.ButtonPair
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.ItemTile
import com.gerenciadordecontas.ui.components.RollingText
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.Totals
import com.gerenciadordecontas.ui.components.cooldownColor
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.sharedBlock
import com.gerenciadordecontas.ui.fruits.FruitSheet
import com.gerenciadordecontas.ui.fruits.ValueSheets
import com.gerenciadordecontas.ui.rolls.RollImage
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.spin.SpinButton
import com.gerenciadordecontas.ui.theme.CodeStyle
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    account: Account,
    marks: Map<String, FruitMark>,
    now: State<Long>,
    readPassword: suspend () -> Password,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    isSpinning: Boolean,
    onSpin: () -> Unit,
    onStopSpin: () -> Unit,
    onDone: () -> Unit,
    onSetRemaining: (Long) -> Unit,
    onRegisterFruit: () -> Unit,
    onAddFruits: () -> Unit,
    onChangeFruit: (Fruit, Int) -> Unit,
    onValues: (Tradable, Long?, Long?) -> Unit,
    onOpenFruit: (Fruit) -> Unit,
) {
    val worth = remember(account, marks) { worthOf(account, marks) }
    var typing by remember { mutableStateOf<Tradable?>(null) }
    var adjusting by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var openFruit by remember { mutableStateOf<Fruit?>(null) }
    val haptics = LocalHapticFeedback.current

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(account.name, onBack) {
            IconBlock(R.drawable.ic_edit, stringResource(R.string.edit), onEdit, tint = Palette.Mist, background = Palette.Hull)
            IconBlock(R.drawable.ic_delete, stringResource(R.string.delete), { deleting = true }, tint = Palette.Mist, background = Palette.Hull)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(100.dp),
            contentPadding = screenPadding(top = 8.dp, includeStatusBar = false),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("timer", span = wholeRow) {
                Timer(
                    account = account,
                    now = now,
                    isSpinning = isSpinning,
                    onSpin = onSpin,
                    onStopSpin = onStopSpin,
                    onDone = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDone()
                    },
                    onAdjust = { adjusting = true },
                    onRelease = { onSetRemaining(0) },
                    onRegisterFruit = onRegisterFruit,
                )
            }
            item("login", span = wholeRow) { LoginCard(account, readPassword, Modifier.padding(top = 12.dp)) }
            if (account.notes.isNotBlank()) {
                item("notes", span = wholeRow) {
                    BlockCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.notes), style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
                            Text(account.notes, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            item("fruits", span = wholeRow) {
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(
                        stringResource(R.string.fruits),
                        Modifier.weight(1f),
                        count = account.fruitCount.takeIf { it > 0 },
                        color = Palette.Gold,
                    )
                    if (account.fruits.isNotEmpty()) {
                        SoftButton(stringResource(R.string.add_fruits), onAddFruits, icon = R.drawable.ic_add, color = Palette.Gold)
                    }
                }
            }
            if (account.fruits.isEmpty()) {
                item("no fruits", span = wholeRow) {
                    BlockCard {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.no_fruits_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.no_fruits_text),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.Mist,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
                            )
                            SoftButton(stringResource(R.string.add_fruits), onAddFruits, icon = R.drawable.ic_add, color = Palette.Gold)
                        }
                    }
                }
            }
            if (!worth.isEmpty) {
                item("worth", span = wholeRow) { WorthCard(worth, onTypeValues = { typing = worth.missing.first().what }) }
            }
            items(account.fruits, key = { it.fruit.id }) { (fruit, quantity) ->
                ItemTile(
                    fruit,
                    onClick = { openFruit = fruit },
                    modifier = Modifier.animateItem(),
                    quantity = if (quantity > 1) quantity else 0,
                    value = marks[fruit.id]?.value,
                )
            }
        }
    }

    if (adjusting) {
        AdjustTimeSheet(
            remainingMs = remember { Cooldown.remaining(account.readyAt, now.value) },
            onConfirm = onSetRemaining,
            onDismiss = { adjusting = false },
        )
    }
    openFruit?.let { fruit ->
        FruitSheet(
            fruit = fruit,
            mark = marks[fruit.id] ?: FruitMark(),
            account = account,
            onChange = { onChangeFruit(fruit, it) },
            onOpenFruit = { onOpenFruit(fruit) },
            onDismiss = { openFruit = null },
        )
    }
    ValueSheets(
        typing = typing,
        onType = { typing = it },
        all = account.fruits.map { it.fruit },
        isMissing = { marks[it.id]?.value == null },
        marks = marks,
        onValues = onValues,
    )
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            containerColor = Palette.Hull,
            title = { Text(stringResource(R.string.delete_title, account.name), style = MaterialTheme.typography.headlineSmall) },
            text = { Text(stringResource(R.string.delete_text), style = MaterialTheme.typography.bodyLarge, color = Palette.Mist) },
            confirmButton = {
                TextButton({
                    deleting = false
                    onDelete()
                }) { Text(stringResource(R.string.delete), color = Palette.Danger, style = MaterialTheme.typography.titleSmall) }
            },
            dismissButton = {
                TextButton({ deleting = false }) {
                    Text(stringResource(R.string.cancel), color = Palette.Foam, style = MaterialTheme.typography.titleSmall)
                }
            },
        )
    }
}

private val wholeRow: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

/** What all the fruits of the account add up to. */
@Composable
private fun WorthCard(worth: Worth, onTypeValues: () -> Unit) {
    BlockCard {
        Column {
            Totals(worth)
            if (worth.missing.isNotEmpty()) {
                SoftButton(
                    pluralStringResource(R.plurals.type_missing_values, worth.missing.size, worth.missing.size),
                    onTypeValues,
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    icon = R.drawable.ic_edit,
                    color = Palette.Gold,
                )
            }
        }
    }
}

/** What came out of the last roll. A tap corrects it. */
@Composable
private fun RolledCard(roll: Roll, fruit: Fruit, onClick: () -> Unit) {
    BlockCard(onClick = onClick, padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RollImage(roll, Modifier.size(50.dp).popIn(fruit.id))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.rolled_now), style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
                Text(fruit.name, style = MaterialTheme.typography.titleMedium)
                if (!roll.kept) Text(stringResource(R.string.thrown_away), style = MaterialTheme.typography.labelMedium, color = Palette.Danger)
            }
            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.roll_correct), Modifier.padding(end = 6.dp).size(22.dp), tint = Palette.Gold)
        }
    }
}

@Composable
private fun Timer(
    account: Account,
    now: State<Long>,
    isSpinning: Boolean,
    onSpin: () -> Unit,
    onStopSpin: () -> Unit,
    onDone: () -> Unit,
    onAdjust: () -> Unit,
    onRelease: () -> Unit,
    onRegisterFruit: () -> Unit,
) {
    val ready by remember(account) { derivedStateOf { Cooldown.isReady(account.readyAt, now.value) } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BlockDial(
            progress = { Cooldown.progress(account.readyAt, now.value) },
            modifier = Modifier
                .padding(vertical = 10.dp)
                .size(268.dp)
                .sharedBlock("block ${account.id}")
                .glow(if (ready) Palette.Sea else Palette.Ember, strength = if (ready) 0.24f else 0.12f, spread = 0.56f),
        ) {
            AnimatedContent(
                targetState = ready,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.9f)) },
                contentAlignment = Alignment.Center,
                label = "dial",
            ) { isReady ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AccountTile(account.name, account.color, Modifier.size(52.dp), radius = 15.dp, textSize = 21)
                    if (isReady) ReadyText(account, isSpinning, now) else WaitingText(account, now)
                }
            }
        }
        AnimatedContent(ready, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "actions") { isReady ->
            Column(
                Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isReady) {
                    BlockButton(
                        stringResource(R.string.mark_as_done),
                        onDone,
                        Modifier.fillMaxWidth(),
                        icon = R.drawable.ic_check,
                        color = Palette.Sea,
                        ink = Palette.SeaInk,
                    )
                    ButtonPair(
                        { SpinButton(isSpinning, onSpin, onStopSpin, it) },
                        { SoftButton(stringResource(R.string.adjust_time), onAdjust, it, color = Palette.Mist) },
                    )
                } else {
                    val roll = account.lastRoll
                    if (roll?.fruit == null) {
                        BlockButton(stringResource(R.string.register_fruit), onRegisterFruit, Modifier.fillMaxWidth(), icon = R.drawable.ic_fruit_fill)
                    } else {
                        RolledCard(roll, roll.fruit, onRegisterFruit)
                    }
                    ButtonPair(
                        { SoftButton(stringResource(R.string.adjust_time), onAdjust, it, color = Palette.Mist) },
                        { SoftButton(stringResource(R.string.release_now), onRelease, it, color = Palette.Mist) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadyText(account: Account, isSpinning: Boolean, now: State<Long>) {
    Text(
        stringResource(if (isSpinning) R.string.spin_going else R.string.available),
        style = MaterialTheme.typography.headlineMedium,
        color = if (isSpinning) Palette.Gold else Palette.Sea,
        modifier = Modifier.padding(top = 10.dp),
    )
    account.readyAt?.let {
        Text(agoText(now.value - it), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
    }
}

@Composable
private fun WaitingText(account: Account, now: State<Long>) {
    val readyAt = account.readyAt ?: return
    RollingText(
        formatCountdown(Cooldown.remaining(readyAt, now.value)),
        style = CountdownStyle.copy(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold),
        color = cooldownColor(Cooldown.progress(readyAt, now.value)),
        modifier = Modifier.padding(top = 6.dp),
    )
    Text(stringResource(R.string.ready_at, clockText(readyAt)), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
}

@Composable
private fun LoginCard(account: Account, readPassword: suspend () -> Password, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var shown by remember(account) { mutableStateOf<Password?>(null) }
    // Hidden again as soon as the user leaves, before the recent apps take their picture of the screen.
    LifecycleResumeEffect(Unit) { onPauseOrDispose { shown = null } }

    BlockCard(modifier) {
        Column {
            LoginRow(
                label = stringResource(R.string.account_name),
                value = account.name,
                copyDescription = stringResource(R.string.copy_name),
                onCopy = { context.copy(account.name, secret = false) },
            )
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Palette.Line.copy(alpha = 0.6f))
            val visible = shown
            LoginRow(
                label = stringResource(R.string.field_password),
                value = when {
                    !account.hasPassword -> stringResource(R.string.no_password)
                    visible == Password.Unreadable -> stringResource(R.string.password_unreadable)
                    visible is Password.Known -> visible.value
                    else -> "••••••••"
                },
                valueStyle = if (account.hasPassword && visible != Password.Unreadable) CodeStyle else MaterialTheme.typography.bodyLarge,
                valueColor = if (visible is Password.Known) Palette.Foam else Palette.Mist,
                copyDescription = stringResource(R.string.copy_password),
                onCopy = if (!account.hasPassword) {
                    null
                } else {
                    {
                        val password = readPassword()
                        if (password is Password.Known) context.copy(password.value, secret = true) else shown = password
                        password is Password.Known
                    }
                },
            ) {
                if (account.hasPassword) {
                    IconBlock(
                        icon = if (visible is Password.Known) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                        description = stringResource(if (visible is Password.Known) R.string.hide_password else R.string.show_password),
                        onClick = { if (shown != null) shown = null else scope.launch { shown = readPassword() } },
                        tint = Palette.Mist,
                    )
                }
            }
        }
    }
}

/** [onCopy] returns whether it worked; the button then turns into a check mark for a moment. */
@Composable
private fun LoginRow(
    label: String,
    value: String,
    copyDescription: String,
    onCopy: (suspend () -> Boolean)?,
    valueStyle: TextStyle = CodeStyle,
    valueColor: Color = Palette.Foam,
    extra: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_600)
            copied = false
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
            Text(value, style = valueStyle, color = valueColor)
        }
        extra()
        if (onCopy != null) {
            IconBlock(
                icon = if (copied) R.drawable.ic_check else R.drawable.ic_copy,
                description = if (copied) stringResource(R.string.copied) else copyDescription,
                onClick = {
                    scope.launch {
                        if (onCopy()) {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            copied = true
                        }
                    }
                },
                tint = if (copied) Palette.Sea else Palette.Mist,
            )
        }
    }
}

private fun Context.copy(text: String, secret: Boolean): Boolean {
    val clip = ClipData.newPlainText(null, text)
    if (secret) {
        // Keeps the password out of the preview that Android shows when something is copied.
        val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
        clip.description.extras = PersistableBundle().apply { putBoolean(key, true) }
    }
    getSystemService<ClipboardManager>()?.setPrimaryClip(clip) ?: return false
    return true
}
