package com.gerenciadordecontas.ui.rolls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.RollDay
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.accounts.Mascot
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.EmptyState
import com.gerenciadordecontas.ui.components.RollingText
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.components.rememberReveal
import com.gerenciadordecontas.ui.components.reveal
import com.gerenciadordecontas.ui.components.valueText
import com.gerenciadordecontas.ui.longDayText
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import java.time.LocalDate

/** Everything that came out of the gacha lately, day by day, to look back at and to correct. */
@Composable
fun RollsScreen(
    /** The latest first. */
    rolls: List<Roll>,
    accounts: List<Account>,
    marks: Map<String, FruitMark>,
    now: State<Long>,
    onChoose: (Roll) -> Unit,
    onKept: (Roll, Fruit, Boolean) -> Unit,
    onDelete: (Roll) -> Unit,
    onOpenFruit: (Fruit) -> Unit,
    onBack: () -> Unit,
) {
    var open by remember { mutableStateOf<Roll?>(null) }
    val today = rememberToday(now)
    val days = rememberDays(rolls)
    val names = remember(accounts) { accounts.associateBy { it.id } }
    val reveal = rememberReveal()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(stringResource(R.string.rolls_title), onBack)
        LazyColumn(
            contentPadding = screenPadding(top = 6.dp, includeStatusBar = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (rolls.isNotEmpty()) {
                item("today") {
                    TodayCard(days.firstOrNull { it.date == today } ?: RollDay(today), marks, Modifier.padding(bottom = 4.dp).reveal(reveal, 0))
                }
            } else {
                item("empty") {
                    EmptyState(
                        title = stringResource(R.string.rolls_empty_title),
                        text = stringResource(R.string.rolls_empty_text),
                        modifier = Modifier.padding(top = 48.dp),
                        picture = { Mascot(Modifier.popIn(Unit)) },
                    )
                }
            }
            for (day in days) {
                // Today has a card of its own at the top.
                if (day.date != today) item("day ${day.date}") { DayHeader(day, today, marks, Modifier.animateItem()) }
                items(day.rolls, key = { it.id }) { roll ->
                    RollCard(roll, names[roll.accountId], marks, onClick = { open = roll }, modifier = Modifier.animateItem().reveal(reveal, 1))
                }
            }
            if (rolls.isNotEmpty()) {
                item("end") {
                    Text(
                        stringResource(R.string.rolls_end),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.Fog,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }

    open?.let { roll ->
        RollSheet(
            roll = roll,
            account = names[roll.accountId],
            marks = marks,
            today = today,
            onChoose = { onChoose(roll) },
            onKept = { kept -> roll.fruit?.let { onKept(roll, it, kept) } },
            onDelete = { onDelete(roll) },
            onOpenFruit = { roll.fruit?.let(onOpenFruit) },
            onDismiss = { open = null },
        )
    }
}

@Composable
private fun TodayCard(day: RollDay, marks: Map<String, FruitMark>, modifier: Modifier = Modifier) {
    BlockCard(modifier, padding = PaddingValues(16.dp)) {
        Column {
            Text(stringResource(R.string.today), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (day.rolls.isEmpty()) {
                Text(stringResource(R.string.no_rolls_today), style = MaterialTheme.typography.bodyLarge, color = Palette.Mist)
            } else {
                FlowRow(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Count(day.rolls.size, pluralStringResource(R.plurals.rolls, day.rolls.size), Palette.Foam)
                    if (day.kept > 0) Count(day.kept, pluralStringResource(R.plurals.rolls_kept, day.kept), Palette.Sea)
                    if (day.thrownAway > 0) Count(day.thrownAway, pluralStringResource(R.plurals.rolls_thrown_away, day.thrownAway), Palette.Danger)
                    if (day.unknown > 0) Count(day.unknown, stringResource(R.string.rolls_unknown), Palette.Fog)
                }
            }
            if (day.kept > 0) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Palette.Line.copy(alpha = 0.6f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.rolls_worth),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Mist,
                        modifier = Modifier.weight(1f),
                    )
                    Text(day.worth(marks).valueText, style = MaterialTheme.typography.titleLarge, color = Palette.Gold)
                }
            }
        }
    }
}

@Composable
private fun Count(count: Int, label: String, color: Color) {
    val size = MaterialTheme.typography.displaySmall
    Column {
        RollingText(count.toString(), CountdownStyle.copy(fontSize = size.fontSize, lineHeight = size.lineHeight), color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
    }
}

@Composable
private fun DayHeader(day: RollDay, today: LocalDate, marks: Map<String, FruitMark>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(dayTitle(day.date, today), style = MaterialTheme.typography.titleMedium)
            Text(
                pluralStringResource(R.plurals.rolls_count, day.rolls.size, day.rolls.size),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Mist,
            )
        }
        val worth = day.worth(marks)
        if (worth.value > 0) Text(worth.valueText, style = MaterialTheme.typography.titleSmall, color = Palette.Gold)
    }
}

/** "Hoje", "Ontem" or "Sábado, 26 de dezembro". */
@Composable
internal fun dayTitle(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.today)
    today.minusDays(1) -> stringResource(R.string.yesterday)
    else -> longDayText(date)
}

@Composable
private fun RollCard(roll: Roll, account: Account?, marks: Map<String, FruitMark>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier, onClick, padding = PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RollImage(roll, Modifier.size(46.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    roll.fruit?.name ?: stringResource(R.string.which_fruit),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (roll.fruit == null) Palette.Gold else Palette.Foam,
                )
                AccountAndTime(account, clockText(roll.at))
            }
            val value = roll.fruit?.let { marks[it.id]?.value }
            if (roll.fruit != null && !roll.kept) {
                Text(stringResource(R.string.thrown_away), style = MaterialTheme.typography.labelMedium, color = Palette.Danger)
            } else if (value != null) {
                Text(TradeValue.compact(value), style = MaterialTheme.typography.titleSmall, color = Palette.Gold)
            }
        }
    }
}

/** The colour and the name of the account, and [time]. */
@Composable
internal fun AccountAndTime(account: Account?, time: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .padding(end = 6.dp)
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (account == null) Palette.Fog else Palette.account(account.color)),
        )
        Text(
            account?.name ?: stringResource(R.string.deleted_account),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Mist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text("  ·  $time", style = MaterialTheme.typography.bodySmall, color = Palette.Mist, maxLines = 1)
    }
}
