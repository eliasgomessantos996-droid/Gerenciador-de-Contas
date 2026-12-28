package com.gerenciadordecontas.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.ui.durationText
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MINUTE_MS = 60_000L
private const val MAX_MINUTES = (Cooldown.DURATION_MS / MINUTE_MS).toInt()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable (sheet: SheetState) -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = Palette.Deep,
        contentColor = Palette.Foam,
        scrimColor = Palette.Abyss.copy(alpha = 0.72f),
    ) { content(sheet) }
}

/** Sets by hand how long an account still has to wait. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustTimeSheet(remainingMs: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    val initial = if (remainingMs == 0L) MAX_MINUTES else ((remainingMs + MINUTE_MS - 1) / MINUTE_MS).toInt()
    var minutes by rememberSaveable { mutableIntStateOf(initial.coerceIn(1, MAX_MINUTES)) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    fun set(value: Int) {
        val next = value.coerceIn(1, MAX_MINUTES)
        if (next == minutes) return
        if (next / 5 != minutes / 5) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        minutes = next
    }

    AppSheet(onDismiss) { sheet ->
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.adjust_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.adjust_text),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconBlock(R.drawable.ic_remove, stringResource(R.string.less_5), { set(minutes - 5) })
                Text(
                    durationText(minutes * MINUTE_MS),
                    style = CountdownStyle.copy(fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.ExtraBold),
                    color = cooldownColor(1f - minutes / MAX_MINUTES.toFloat()),
                )
                IconBlock(R.drawable.ic_add, stringResource(R.string.more_5), { set(minutes + 5) })
            }
            Slider(
                value = minutes.toFloat(),
                onValueChange = { set(it.roundToInt()) },
                valueRange = 1f..MAX_MINUTES.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Palette.Gold,
                    activeTrackColor = Palette.Gold,
                    inactiveTrackColor = Palette.HullHigh,
                ),
            )
            BlockButton(
                stringResource(R.string.start_counting),
                {
                    onConfirm(minutes * MINUTE_MS)
                    scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
                },
                Modifier.fillMaxWidth().padding(top = 16.dp),
                icon = R.drawable.ic_timer,
            )
        }
    }
}
