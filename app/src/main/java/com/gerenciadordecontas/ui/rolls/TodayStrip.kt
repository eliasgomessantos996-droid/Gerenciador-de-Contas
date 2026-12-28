package com.gerenciadordecontas.ui.rolls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.RollDay
import com.gerenciadordecontas.domain.byDay
import com.gerenciadordecontas.ui.components.Strip
import com.gerenciadordecontas.ui.theme.Palette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Changes at midnight. */
@Composable
internal fun rememberToday(now: State<Long>): LocalDate {
    val zone = remember { ZoneId.systemDefault() }
    val today by remember { derivedStateOf { Instant.ofEpochMilli(now.value).atZone(zone).toLocalDate() } }
    return today
}

@Composable
internal fun rememberDays(rolls: List<Roll>): List<RollDay> = remember(rolls) { rolls.byDay(ZoneId.systemDefault()) }

/** How the day is going, in one line: how many rolls and what came out of the last ones. */
@Composable
fun TodayStrip(rolls: List<Roll>, now: State<Long>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val date = rememberToday(now)
    val today = rememberDays(rolls).firstOrNull { it.date == date }?.rolls.orEmpty()
    val images = if (LocalDensity.current.fontScale > 1.25f) 2 else 4
    Strip(
        icon = R.drawable.ic_dice,
        text = if (today.isEmpty()) {
            stringResource(R.string.no_rolls_today)
        } else {
            pluralStringResource(R.plurals.rolls_today, today.size, today.size)
        },
        color = Palette.Orchid,
        onClick = onClick,
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (today.size > images) {
                Text("+${today.size - images}", style = MaterialTheme.typography.labelMedium, color = Palette.Mist)
            }
            // The latest at the end, so that a new one pushes the others.
            today.take(images).reversed().forEach { roll ->
                AnimatedContent(
                    targetState = roll,
                    transitionSpec = {
                        (fadeIn() + scaleIn(spring(dampingRatio = 0.5f, stiffness = 380f), initialScale = 0.4f)) togetherWith fadeOut()
                    },
                    label = "roll",
                ) { RollImage(it, Modifier.size(30.dp)) }
            }
        }
    }
}
