package com.gerenciadordecontas.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** All in fractions of the space, except [side]. [falls] is how many times it crosses it in one loop. */
private class Flake(val column: Float, val start: Float, val side: Int, val falls: Int)

private val flakes = Random(24).run { List(22) { Flake(nextFloat(), nextFloat(), side = nextInt(2, 6), falls = nextInt(1, 3)) } }

/** Blocks of snow drifting down. Only the drawing is redone at each frame. */
@Composable
fun Modifier.snowfall(): Modifier {
    val time by rememberInfiniteTransition(label = "snow")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "snow")
    return drawBehind {
        for (flake in flakes) {
            val side = flake.side.dp.toPx()
            // Whole falls only, so that the end of the loop meets its beginning.
            val fall = flake.start + time * flake.falls
            val y = fall.mod(1f) * (size.height + side) - side
            val x = flake.column * size.width + sin(fall * 2 * PI.toFloat()) * 7.dp.toPx()
            drawRoundRect(Color.White, Offset(x, y), Size(side, side), CornerRadius(side * 0.3f), alpha = 0.06f + 0.04f * flake.side)
        }
    }
}
