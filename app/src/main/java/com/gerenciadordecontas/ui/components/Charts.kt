package com.gerenciadordecontas.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/**
 * A bar as long as [share], which goes from 0 to 1. What it says also has to be written beside it. With a [track], it
 * is a part of something; without one, only its length matters, next to the other bars.
 */
@Composable
fun Bar(share: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp, track: Boolean = true) {
    val grown = remember { Animatable(0f) }
    LaunchedEffect(share) { grown.animateTo(share.coerceIn(0f, 1f), tween(600, easing = EaseOutCubic)) }
    Spacer(
        modifier.fillMaxWidth().height(height).drawBehind {
            val radius = CornerRadius(4.dp.toPx())
            if (track) drawRoundRect(Palette.HullHigh, cornerRadius = radius)
            // Even almost nothing is something.
            val width = if (share > 0) (size.width * grown.value).coerceAtLeast(3.dp.toPx()) else 0f
            if (width > 0) drawRoundRect(color, size = Size(width, size.height), cornerRadius = radius)
        },
    )
}

/** A square of the [color] of a series and what it is. */
@Composable
fun LegendItem(color: Color, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(text, style = MaterialTheme.typography.bodySmall, color = Palette.Mist)
    }
}
