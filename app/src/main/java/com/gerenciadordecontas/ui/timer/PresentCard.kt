package com.gerenciadordecontas.ui.timer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Presents
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.snowfall
import com.gerenciadordecontas.ui.dayText
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.theme.Palette

/** Counts to [next], the next Christmas present. */
@Composable
fun PresentCard(
    next: Presents.Present,
    now: State<Long>,
    choice: Presents.Choice,
    onChoose: (Presents.Choice) -> Unit,
    modifier: Modifier = Modifier,
) {
    ClockCard(
        title = stringResource(R.string.present_next),
        icon = R.drawable.ic_gift,
        color = Palette.Holly,
        next = next.time,
        now = { now.value },
        progress = { Presents.progress(now.value, next) },
        bell = stringResource(R.string.present_notice),
        ringing = Presents.next(now.value, choice.shift, choice.slots) != null,
        onRing = { onChoose(choice.copy(slots = if (it) Presents.everySlot else emptySet())) },
        modifier = modifier,
        backdrop = { Spacer(Modifier.matchParentSize().snowfall()) },
        footnote = {
            AnimatedVisibility(next.time - now.value <= Presents.NOTICE_MS) {
                Text(stringResource(R.string.present_go), style = MaterialTheme.typography.titleSmall, color = Palette.Gold)
            }
        },
    ) {
        Text(stringResource(R.string.present_times), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        ClockTimes(
            Presents.dayOf(next, choice.shift).map { present ->
                ClockTime(
                    time = present.time,
                    isNext = present.slot == next.slot,
                    rings = present.slot in choice.slots,
                    description = stringResource(R.string.present_notice_at, clockText(present.time)),
                    onRing = { onChoose(choice.copy(slots = if (it) choice.slots + present.slot else choice.slots - present.slot)) },
                )
            },
            color = Palette.Holly,
        )
        if (Presents.isFirstPart(next)) {
            Text(
                stringResource(R.string.present_first_part, dayText(Presents.slowdown), hourText(Presents.slowdown), dayText(Presents.end)),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Mist,
            )
        } else {
            Text(stringResource(R.string.present_second_part, dayText(Presents.end)), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(stringResource(R.string.present_earlier), { onChoose(choice.copy(shift = (choice.shift - 1).mod(4))) })
                SoftButton(stringResource(R.string.present_later), { onChoose(choice.copy(shift = (choice.shift + 1).mod(4))) })
            }
        }
    }
}
