package com.gerenciadordecontas.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** The current time, ticking on every whole second while the app is visible. */
@Composable
fun rememberNow(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(1000 - System.currentTimeMillis() % 1000)
            }
        }
    }
    return now
}

/** Follows [target] second by second, and sweeps when it jumps: a roll was registered, undone or adjusted. */
@Composable
fun rememberSweep(target: () -> Float): State<Float> {
    val latest by rememberUpdatedState(target)
    val value = remember { Animatable(target()) }
    LaunchedEffect(value) {
        snapshotFlow { latest() }.collectLatest {
            if (abs(it - value.value) < 0.01f) {
                value.snapTo(it)
            } else {
                value.animateTo(it, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 38f))
            }
        }
    }
    return value.asState()
}

/** Drives [reveal]. Runs once per screen, the first time there is something to show. */
@Composable
fun rememberReveal(ready: Boolean = true): State<Float> {
    var done by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(ready) {
        if (ready && !done) {
            progress.animateTo(1f, tween(700, easing = LinearEasing))
            done = true
        }
    }
    return progress.asState()
}

/** Items rise into place one after the other. */
fun Modifier.reveal(progress: State<Float>, index: Int): Modifier = graphicsLayer {
    val start = index.coerceAtMost(9) * 0.06f
    val t = FastOutSlowInEasing.transform(((progress.value - start) / 0.45f).coerceIn(0f, 1f))
    alpha = t
    translationY = (1 - t) * 32.dp.toPx()
}

/** Sways in the air, like a fruit that waits to be picked up. */
@Composable
fun Modifier.floating(): Modifier {
    val sway by rememberInfiniteTransition(label = "floating").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2_600, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "sway",
    )
    return graphicsLayer {
        translationY = sway * 5.dp.toPx()
        rotationZ = sway * 1.6f
    }
}

/** Shrinks a little under the finger. */
@Composable
fun Modifier.pressScale(interactions: InteractionSource, pressed: Float = 0.97f): Modifier {
    val isPressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressed else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Set by the navigation, so that an account's block can grow from the list into its own screen. */
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenTransition = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun Modifier.sharedBlock(key: Any): Modifier {
    val shared = LocalSharedTransition.current ?: return this
    val screen = LocalScreenTransition.current ?: return this
    return with(shared) {
        this@sharedBlock.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = screen,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
        )
    }
}

/** The last value that was not null, for something that goes on being shown while it leaves the screen. */
@Composable
fun <T : Any> rememberLast(value: T?): T? {
    val holder = remember { arrayOfNulls<Any>(1) }
    if (value != null) holder[0] = value
    @Suppress("UNCHECKED_CAST")
    return holder[0] as T?
}
