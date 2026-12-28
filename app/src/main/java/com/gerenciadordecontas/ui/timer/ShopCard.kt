package com.gerenciadordecontas.ui.timer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.formatCountdown
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.IconBlock
import com.gerenciadordecontas.ui.components.blockRing
import com.gerenciadordecontas.ui.components.pressScale
import com.gerenciadordecontas.ui.components.rememberSweep
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId

/**
 * Counts to the next change of the shop. Opens to show the times of the day, each one with its own notice, so
 * that the user can leave out the ones in the middle of the night.
 */
@Composable
fun ShopCard(now: State<Long>, notices: Set<Int>, onChooseNotices: (Set<Int>) -> Unit, modifier: Modifier = Modifier) {
    val next by remember { derivedStateOf { Shop.nextChange(now.value) } }
    var open by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val choose = { chosen: Set<Int> ->
        haptics.performHapticFeedback(if (chosen.size > notices.size) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        onChooseNotices(chosen)
    }

    BlockCard(modifier, onClick = { open = !open }) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ShopBadge(progress = { Shop.progress(now.value) })
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.shop_changes_in),
                            Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val turn by animateFloatAsState(if (open) 90f else 0f, label = "chevron")
                        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp).rotate(turn), tint = Palette.Fog)
                    }
                    FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(formatCountdown(next - now.value), style = CountdownStyle, color = Palette.Tide)
                        Text(stringResource(R.string.at_time, clockText(next)), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    }
                }
                Bell(
                    on = notices.isNotEmpty(),
                    onToggle = { on ->
                        choose(if (on) Shop.everyChange else emptySet())
                        if (on) open = true // Shows which times it will ring at.
                    },
                )
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Times(next, notices, choose)
            }
        }
    }
}

@Composable
private fun ShopBadge(progress: () -> Float) {
    val sweep by rememberSweep(progress)
    Box(
        Modifier.size(58.dp).blockRing({ sweep }, stroke = 4.dp, radius = 19.dp, color = { Palette.Tide }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().padding(7.dp).clip(RoundedCornerShape(12.dp)).background(Palette.Tide.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_shop), null, Modifier.size(24.dp), tint = Palette.Tide) }
    }
}

@Composable
private fun Bell(on: Boolean, onToggle: (Boolean) -> Unit) {
    val state = stringResource(if (on) R.string.on else R.string.off)
    IconBlock(
        icon = if (on) R.drawable.ic_notifications else R.drawable.ic_notifications_off,
        description = stringResource(R.string.shop_notice),
        onClick = { onToggle(!on) },
        modifier = Modifier.semantics { stateDescription = state },
        tint = if (on) Palette.Tide else Palette.Mist,
    )
}

@Composable
private fun Times(next: Long, chosen: Set<Int>, onChoose: (Set<Int>) -> Unit) {
    // In the order of the clock on the wall, wherever the user is.
    val changes = remember(next) { Shop.nextDay(next - 1).sortedBy { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime() } }
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.shop_times), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.25f) 3 else 6,
        ) {
            for (change in changes) {
                val position = Shop.position(change)
                Time(
                    change = change,
                    isNext = change == next,
                    selected = position in chosen,
                    onToggle = { onChoose(if (it) chosen + position else chosen - position) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Time(change: Long, isNext: Boolean, selected: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val background by animateColorAsState(if (selected) Palette.Tide else Palette.HullHigh, label = "time")
    val ink by animateColorAsState(if (selected) Palette.Abyss else Palette.Mist, label = "timeInk")
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(13.dp)
    val description = stringResource(R.string.shop_notice_at, clockText(change))
    Box(
        modifier
            .pressScale(interactions, pressed = 0.92f)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(background)
            .border(2.dp, if (isNext && !selected) Palette.Tide.copy(alpha = 0.7f) else Color.Transparent, shape)
            .toggleable(selected, interactions, ripple(), role = Role.Checkbox, onValueChange = onToggle)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(hourText(change), style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1, softWrap = false)
    }
}
