package com.gerenciadordecontas.ui.trade

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.TradeResult
import com.gerenciadordecontas.domain.TradeResult.Verdict
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.components.glow
import com.gerenciadordecontas.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

val Verdict?.color: Color
    get() = when (this) {
        Verdict.GOOD -> Palette.Sea
        Verdict.FAIR -> Palette.Gold
        Verdict.BAD -> Palette.Danger
        null -> Palette.Fog
    }

val Trade.Side.color: Color get() = if (this == Trade.Side.MINE) Palette.Tide else Palette.Orchid

private val ScaleHeight = 206.dp
private val PivotY = 44.dp
private val Rope = 98.dp
private val PlateWidth = 116.dp
private val PileHeight = 100.dp
private const val MAX_LEAN = 15f

/** How far the scale leans, in degrees: positive when the other side weighs more. */
private fun lean(trade: Trade, result: TradeResult): Float = when {
    trade.isEmpty -> 0f
    trade.mine.isEmpty() -> MAX_LEAN
    trade.theirs.isEmpty() -> -MAX_LEAN
    result.verdict == null -> 0f
    // Small differences would hardly show if the angle just followed the number.
    else -> sign(result.tilt) * abs(result.tilt).pow(0.6f) * MAX_LEAN
}

/** The two sides on a scale. It swings until it rests, and does not settle while a value is missing. */
@Composable
fun TradeScale(trade: Trade, result: TradeResult, modifier: Modifier = Modifier) {
    val rest by animateFloatAsState(lean(trade, result), spring(dampingRatio = 0.28f, stiffness = 55f), label = "lean")
    val sway by rememberInfiniteTransition(label = "sway").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_700, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "sway",
    )
    val undecided = result.verdict == null && trade.mine.isNotEmpty() && trade.theirs.isNotEmpty()
    val unrest by animateFloatAsState(if (undecided) 2.2f else 0f, label = "unrest")
    val color by animateColorAsState(result.verdict.color, tween(500), label = "verdict")
    val angle = { rest + sway * unrest }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(ScaleHeight)
            .glow(color, strength = if (result.verdict == null) 0.05f else 0.2f, spread = 0.7f)
            .confetti(result.verdict == Verdict.GOOD, trade)
            .clearAndSetSemantics { },
    ) {
        val arm = min(maxWidth * 0.3f, 130.dp)
        Canvas(Modifier.fillMaxSize()) {
            drawStand()
            for (side in Trade.Side.entries) drawPlate(plate(side, angle(), size.width, arm), side.color)
            drawBeam(angle(), arm, color)
        }
        for (side in Trade.Side.entries) {
            val width = constraints.maxWidth.toFloat()
            Pile(
                trade[side],
                Modifier.graphicsLayer {
                    val plate = plate(side, angle(), width, arm)
                    translationX = plate.x - PlateWidth.toPx() / 2
                    translationY = plate.y - PileHeight.toPx()
                },
            )
        }
    }
}

/** The end of the beam that holds the plate of [side]. */
private fun Density.beamEnd(side: Trade.Side, degrees: Float, width: Float, arm: Dp): Offset {
    val radians = degrees * PI.toFloat() / 180
    val reach = arm.toPx() * if (side == Trade.Side.MINE) -1 else 1
    return Offset(width / 2 + cos(radians) * reach, PivotY.toPx() + sin(radians) * reach)
}

/** The middle of the plate, which hangs straight down whatever the angle of the beam. */
private fun Density.plate(side: Trade.Side, degrees: Float, width: Float, arm: Dp): Offset =
    beamEnd(side, degrees, width, arm) + Offset(0f, Rope.toPx())

private fun DrawScope.drawStand() {
    val post = 14.dp.toPx()
    val foot = Size(104.dp.toPx(), 16.dp.toPx())
    drawRoundRect(
        Palette.HullHigh,
        Offset((size.width - post) / 2, PivotY.toPx()),
        Size(post, size.height - PivotY.toPx() - foot.height / 2),
        CornerRadius(5.dp.toPx()),
    )
    val at = Offset((size.width - foot.width) / 2, size.height - foot.height - 4.dp.toPx())
    drawRoundRect(lerp(Palette.HullHigh, Color.Black, 0.35f), at + Offset(0f, 4.dp.toPx()), foot, CornerRadius(7.dp.toPx()))
    drawRoundRect(Palette.HullHigh, at, foot, CornerRadius(7.dp.toPx()))
}

private fun DrawScope.drawPlate(plate: Offset, color: Color) {
    val half = PlateWidth.toPx() / 2
    val end = plate - Offset(0f, Rope.toPx())
    for (edge in listOf(-half + 8.dp.toPx(), half - 8.dp.toPx())) {
        drawLine(Palette.Line, end, plate + Offset(edge, 0f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
    val dish = Size(PlateWidth.toPx(), 12.dp.toPx())
    val at = plate - Offset(half, 0f)
    drawRoundRect(lerp(color, Color.Black, 0.5f), at + Offset(0f, 4.dp.toPx()), dish, CornerRadius(6.dp.toPx()))
    drawRoundRect(lerp(Palette.HullHigh, color, 0.6f), at, dish, CornerRadius(6.dp.toPx()))
}

private fun DrawScope.drawBeam(degrees: Float, arm: Dp, color: Color) {
    val pivot = Offset(size.width / 2, PivotY.toPx())
    val beam = Size((arm * 2 + 14.dp).toPx(), 11.dp.toPx())
    rotate(degrees, pivot) {
        val at = pivot - Offset(beam.width / 2, beam.height / 2)
        drawRoundRect(lerp(color, Color.Black, 0.45f), at + Offset(0f, 3.dp.toPx()), beam, CornerRadius(5.dp.toPx()))
        drawRoundRect(color, at, beam, CornerRadius(5.dp.toPx()))
        val knob = 28.dp.toPx()
        drawRoundRect(lerp(color, Color.White, 0.25f), pivot - Offset(knob / 2, knob / 2), Size(knob, knob), CornerRadius(9.dp.toPx()))
        val hole = 10.dp.toPx()
        drawRoundRect(Palette.Abyss, pivot - Offset(hole / 2, hole / 2), Size(hole, hole), CornerRadius(3.dp.toPx()))
    }
}

/** Where each fruit of a pile goes: its size, and how far from the middle and from the plate it is. */
private class Spot(val size: Dp, val x: Dp, val y: Dp)

private fun spot(index: Int, count: Int): Spot = when (count) {
    1 -> Spot(74.dp, 0.dp, 0.dp)
    2 -> Spot(56.dp, (if (index == 0) -27 else 27).dp, 0.dp)
    3 -> if (index < 2) Spot(50.dp, (if (index == 0) -25 else 25).dp, 0.dp) else Spot(50.dp, 0.dp, 40.dp)
    else -> Spot(50.dp, (if (index % 2 == 0) -24 else 24).dp, if (index < 2) 0.dp else 41.dp)
}

@Composable
private fun Pile(items: List<TradeItem>, modifier: Modifier = Modifier) {
    Box(modifier.size(PlateWidth, PileHeight)) {
        items.forEachIndexed { index, item ->
            key(index, item.fruit.id) {
                val spot = spot(index, items.size)
                val size by animateDpAsState(spot.size, label = "size")
                val x by animateDpAsState(spot.x, label = "x")
                val y by animateDpAsState(spot.y, label = "y")
                val fall = remember { Animatable(0f) }
                LaunchedEffect(Unit) { fall.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 190f - 25f * index)) }
                FruitImage(
                    item.fruit,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(x.roundToPx(), (3.dp - y).roundToPx()) }
                        .graphicsLayer {
                            translationY = (fall.value - 1) * 90.dp.toPx()
                            alpha = (fall.value * 2).coerceIn(0f, 1f)
                        }
                        .size(size),
                )
            }
        }
    }
}

private class Piece(val direction: Float, val speed: Float, val side: Float, val spin: Float, val color: Color)

private val pieces = Random(7).run {
    val colors = listOf(Palette.Sea, Palette.Gold, Palette.Foam, Palette.Tide)
    List(34) {
        // Upwards, in a fan.
        Piece(PI.toFloat() * (1.08f + 0.84f * nextFloat()), 150f + 230f * nextFloat(), 4f + 5f * nextFloat(), nextFloat() * 720 - 360, colors[it % colors.size])
    }
}

/** Blocks thrown from the top of the scale when the trade is [good], again for each [trade]. */
@Composable
private fun Modifier.confetti(good: Boolean, trade: Any): Modifier {
    val time = remember { Animatable(1f) }
    LaunchedEffect(good, trade) {
        if (good) {
            time.snapTo(0f)
            time.animateTo(1f, tween(1_500, easing = LinearEasing))
        }
    }
    return drawWithContent {
        drawContent()
        val t = time.value
        if (t == 1f) return@drawWithContent
        for (piece in pieces) {
            val x = size.width / 2 + cos(piece.direction) * piece.speed.dp.toPx() * t
            val y = PivotY.toPx() + (sin(piece.direction) * piece.speed * t + 300 * t * t).dp.toPx()
            val side = piece.side.dp.toPx()
            rotate(piece.spin * t, Offset(x, y)) {
                drawRoundRect(
                    piece.color,
                    Offset(x - side / 2, y - side / 2),
                    Size(side, side),
                    CornerRadius(side * 0.28f),
                    alpha = ((1 - t) * 2).coerceIn(0f, 1f),
                )
            }
        }
    }
}
