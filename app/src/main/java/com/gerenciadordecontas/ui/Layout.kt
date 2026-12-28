package com.gerenciadordecontas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.ui.theme.Palette

/** Margins of a scrolling screen: the content goes under the system bars, but starts and ends clear of them. */
@Composable
fun screenPadding(top: Dp = 20.dp, bottom: Dp = 24.dp, includeStatusBar: Boolean = true): PaddingValues {
    val statusBar = if (includeStatusBar) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() else 0.dp
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = 16.dp, end = 16.dp, top = statusBar + top, bottom = navigationBar + bottom)
}

/** Dims what scrolls under the system bars, so that the clock and the navigation buttons stay readable. */
@Composable
fun BoxScope.SystemBarShades() {
    val solid = Palette.Abyss.copy(alpha = 0.9f)
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .background(Brush.verticalGradient(0.55f to solid, 1f to Color.Transparent)),
    )
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsBottomHeight(WindowInsets.navigationBars)
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to solid)),
    )
}

/** Lets a row scroll all the way to the edges of the screen, undoing the side margins around it. */
fun Modifier.edgeToEdge(margin: Dp = 16.dp): Modifier = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
