package com.gerenciadordecontas.ui.timer

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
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
 * Counts to the next time something happens in the game at a fixed hour. It has a bell and opens to show the
 * [details], such as each time of the day with its own notice. Below them comes the [content], which is always there.
 */
@Composable
fun ClockCard(
    title: String,
    @DrawableRes icon: Int,
    color: Color,
    next: Long,
    now: () -> Long,
    progress: () -> Float,
    bell: String,
    ringing: Boolean,
    onRing: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: @Composable BoxScope.() -> Unit = {},
    footnote: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
    details: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    BlockCard(modifier, onClick = { open = !open }, padding = PaddingValues(0.dp)) {
        backdrop()
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ClockBadge(icon, color, progress)
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                        val turn by animateFloatAsState(if (open) 90f else 0f, label = "chevron")
                        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp).rotate(turn), tint = Palette.Fog)
                    }
                    FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(formatCountdown(next - now()), style = CountdownStyle, color = color)
                        Text(stringResource(R.string.at_time, clockText(next)), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    }
                    footnote()
                }
                val state = stringResource(if (ringing) R.string.on else R.string.off)
                IconBlock(
                    icon = if (ringing) R.drawable.ic_notifications else R.drawable.ic_notifications_off,
                    description = bell,
                    onClick = {
                        haptics.performHapticFeedback(if (ringing) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                        onRing(!ringing)
                        if (!ringing) open = true // Shows which times it will ring at.
                    },
                    modifier = Modifier.semantics { stateDescription = state },
                    tint = if (ringing) color else Palette.Mist,
                )
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = details)
            }
            content()
        }
    }
}

/** An icon with the time running around it. */
@Composable
internal fun ClockBadge(@DrawableRes icon: Int, color: Color, progress: () -> Float, size: Dp = 58.dp) {
    val sweep by rememberSweep(progress)
    Box(
        Modifier.size(size).blockRing({ sweep }, stroke = size * 0.07f, radius = size * 0.33f, color = { color }),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().padding(size * 0.12f).clip(RoundedCornerShape(size * 0.21f)).background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(icon), null, Modifier.size(size * 0.42f), tint = color) }
    }
}

/** A time of the day that can ring. */
data class ClockTime(val time: Long, val isNext: Boolean, val rings: Boolean, val description: String, val onRing: (Boolean) -> Unit)

/** The [times] in the order of the clock on the wall, wherever the user is. */
@Composable
fun ClockTimes(times: List<ClockTime>, color: Color) {
    val haptics = LocalHapticFeedback.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.25f) 3 else 6,
    ) {
        for (time in times.sortedBy { Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalTime() }) {
            TimeBlock(
                time,
                color,
                onToggle = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    time.onRing(it)
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TimeBlock(time: ClockTime, color: Color, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val background by animateColorAsState(if (time.rings) color else Palette.HullHigh, label = "time")
    val ink by animateColorAsState(if (time.rings) Palette.Abyss else Palette.Mist, label = "timeInk")
    val interactions = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier
            .pressScale(interactions, pressed = 0.92f)
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(background)
            .border(2.dp, if (time.isNext && !time.rings) color.copy(alpha = 0.7f) else Color.Transparent, shape)
            .toggleable(time.rings, interactions, ripple(), role = Role.Checkbox, onValueChange = onToggle)
            .semantics { contentDescription = time.description },
        contentAlignment = Alignment.Center,
    ) {
        Text(hourText(time.time), style = MaterialTheme.typography.titleSmall, color = ink, maxLines = 1, softWrap = false)
    }
}
