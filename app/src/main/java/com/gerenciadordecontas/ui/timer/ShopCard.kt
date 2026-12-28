package com.gerenciadordecontas.ui.timer

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.theme.Palette

/** Counts to the next change of the shop. */
@Composable
fun ShopCard(now: State<Long>, notices: Set<Int>, onChooseNotices: (Set<Int>) -> Unit, modifier: Modifier = Modifier) {
    val next by remember { derivedStateOf { Shop.nextChange(now.value) } }
    ClockCard(
        title = stringResource(R.string.shop_changes_in),
        icon = R.drawable.ic_shop,
        color = Palette.Tide,
        next = next,
        now = { now.value },
        progress = { Shop.progress(now.value) },
        bell = stringResource(R.string.shop_notice),
        ringing = notices.isNotEmpty(),
        onRing = { onChooseNotices(if (it) Shop.everyChange else emptySet()) },
        modifier = modifier,
    ) {
        Text(stringResource(R.string.shop_times), style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
        ClockTimes(
            Shop.nextDay(next - 1).map { change ->
                val position = Shop.position(change)
                ClockTime(
                    time = change,
                    isNext = change == next,
                    rings = position in notices,
                    description = stringResource(R.string.shop_notice_at, clockText(change)),
                    onRing = { onChooseNotices(if (it) notices + position else notices - position) },
                )
            },
            color = Palette.Tide,
        )
    }
}
