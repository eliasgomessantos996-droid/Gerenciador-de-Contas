package com.gerenciadordecontas.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Margins of a scrolling screen: the content goes under the system bars, but starts and ends clear of them. */
@Composable
fun screenPadding(top: Dp = 20.dp, bottom: Dp = 24.dp, includeStatusBar: Boolean = true): PaddingValues {
    val statusBar = if (includeStatusBar) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() else 0.dp
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = 16.dp, end = 16.dp, top = statusBar + top, bottom = navigationBar + bottom)
}

/** Lets a row scroll all the way to the edges of the screen, undoing the side margins around it. */
fun Modifier.edgeToEdge(margin: Dp = 16.dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
