package com.gerenciadordecontas.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.SiteProblem
import com.gerenciadordecontas.ui.theme.Palette

/** Reads a page of the site again, and turns for as long as that takes. */
@Composable
fun RefreshButton(@StringRes description: Int, isReading: Boolean, onRefresh: () -> Unit) {
    val turn = if (isReading) {
        rememberInfiniteTransition(label = "refresh")
            .animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn").value
    } else {
        0f
    }
    IconBlock(
        R.drawable.ic_refresh,
        stringResource(description),
        onRefresh,
        tint = Palette.Mist,
        background = Palette.Hull,
        iconModifier = Modifier.rotate(turn),
    )
}

/**
 * Says why there is nothing new from the site, for as long as there is a [problem]. It goes inside the first item of a
 * list: as an item of its own, it would only be seen by who scrolls up from what was already on the screen. The space
 * below it comes and goes with it.
 */
@Composable
fun ColumnScope.ProblemNotice(
    problem: SiteProblem?,
    @StringRes offlineTitle: Int,
    @StringRes offlineText: Int,
    @StringRes changedText: Int,
    onRetry: () -> Unit,
) {
    val last = rememberLast(problem)
    AnimatedVisibility(problem != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val space = Modifier.padding(bottom = 12.dp)
        when (last) {
            null -> Unit
            SiteProblem.NO_ANSWER -> ProblemCard(offlineTitle, offlineText, onRetry, space)
            SiteProblem.NOT_UNDERSTOOD -> ProblemCard(R.string.site_changed, changedText, onRetry, space)
        }
    }
}

@Composable
private fun ProblemCard(@StringRes title: Int, @StringRes text: Int, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    BlockCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(painterResource(R.drawable.ic_offline), null, Modifier.size(26.dp), tint = Palette.Gold)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                }
            }
            SoftButton(stringResource(R.string.try_again), onRetry, Modifier.fillMaxWidth(), icon = R.drawable.ic_refresh, color = Palette.Gold)
        }
    }
}
