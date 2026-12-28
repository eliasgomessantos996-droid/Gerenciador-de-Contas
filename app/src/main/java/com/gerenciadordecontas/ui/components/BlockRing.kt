package com.gerenciadordecontas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gerenciadordecontas.domain.monogram
import com.gerenciadordecontas.ui.theme.CountdownStyle
import com.gerenciadordecontas.ui.theme.Palette

/** From "just blocked" to "available": the colour alone says how far along the wait is. */
fun cooldownColor(progress: Float): Color = when {
    progress >= 1f -> Palette.Sea
    progress < 0.6f -> lerp(Palette.Ember, Palette.Gold, progress / 0.6f)
    else -> lerp(Palette.Gold, Palette.Sea, (progress - 0.6f) / 0.4f)
}

/** A rounded square that starts in the middle of the top edge and runs clockwise, like a clock hand. */
private fun blockPath(size: Size, inset: Float, radius: Float) = Path().apply {
    val area = Rect(inset, inset, size.width - inset, size.height - inset)
    val d = radius * 2
    moveTo(area.center.x, area.top)
    lineTo(area.right - radius, area.top)
    arcTo(Rect(area.right - d, area.top, area.right, area.top + d), -90f, 90f, false)
    lineTo(area.right, area.bottom - radius)
    arcTo(Rect(area.right - d, area.bottom - d, area.right, area.bottom), 0f, 90f, false)
    lineTo(area.left + radius, area.bottom)
    arcTo(Rect(area.left, area.bottom - d, area.left + d, area.bottom), 90f, 90f, false)
    lineTo(area.left, area.top + radius)
    arcTo(Rect(area.left, area.top, area.left + d, area.top + d), 180f, 90f, false)
    close()
}

/** A wait drawn around a block. [progress] is only read while drawing, so a tick is cheap. */
fun Modifier.blockRing(
    progress: () -> Float,
    stroke: Dp,
    radius: Dp,
    color: (Float) -> Color = ::cooldownColor,
): Modifier = drawWithCache {
    val width = stroke.toPx()
    val outline = blockPath(size, width / 2, radius.toPx() - width / 2)
    val measure = PathMeasure().apply { setPath(outline, false) }
    val lit = Path()
    onDrawBehind {
        val value = progress().coerceIn(0f, 1f)
        drawPath(outline, Palette.Line, style = Stroke(width))
        if (value > 0f) {
            lit.rewind()
            measure.getSegment(0f, measure.length * value, lit, true)
            drawPath(lit, color(value), style = Stroke(width, cap = StrokeCap.Round))
        }
    }
}

/** How many blocks make the big dial. Each one is worth 5 minutes of the 2 hours. */
private const val DIAL_BLOCKS = 24

/** The big version: the 2 hours split in blocks of 5 minutes that light up one by one. */
fun Modifier.blockDial(progress: () -> Float, stroke: Dp, radius: Dp, gap: Dp = 5.dp): Modifier = drawWithCache {
    val width = stroke.toPx()
    val outline = blockPath(size, width / 2, radius.toPx() - width / 2)
    val measure = PathMeasure().apply { setPath(outline, false) }
    val step = measure.length / DIAL_BLOCKS
    val margin = (gap.toPx() + width) / 2 // The rounded ends stick out half the width on each side.
    val blocks = List(DIAL_BLOCKS) { index ->
        Path().also { measure.getSegment(index * step + margin, (index + 1) * step - margin, it, true) }
    }
    val style = Stroke(width, cap = StrokeCap.Round)
    onDrawBehind {
        val value = progress().coerceIn(0f, 1f)
        val lit = value * DIAL_BLOCKS
        blocks.forEachIndexed { index, block ->
            drawPath(block, Palette.HullHigh, style = style)
            val alpha = (lit - index).coerceIn(0f, 1f)
            if (alpha > 0f) drawPath(block, dialColor(index, value), alpha = alpha, style = style)
        }
    }
}

private fun dialColor(index: Int, progress: Float): Color =
    if (progress >= 1f) Palette.Sea else cooldownColor((index + 1f) / DIAL_BLOCKS * 0.94f)

/** Soft light behind something. */
fun Modifier.glow(color: Color, strength: Float = 0.35f, spread: Float = 0.62f): Modifier = drawBehind {
    val radius = size.maxDimension * spread
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = strength),
            1f to Color.Transparent,
            center = Offset(size.width / 2, size.height / 2),
            radius = radius,
        ),
        radius = radius,
    )
}

/** The face of an account: its number or initials on a coloured block. */
@Composable
fun AccountTile(name: String, color: Int, modifier: Modifier = Modifier, radius: Dp = 13.dp, textSize: Int = 18) {
    val accent = Palette.account(color)
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Brush.verticalGradient(listOf(lerp(Palette.Hull, accent, 0.34f), lerp(Palette.Hull, accent, 0.18f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = monogram(name),
            style = CountdownStyle.copy(fontSize = textSize.sp, lineHeight = textSize.sp, fontWeight = FontWeight.ExtraBold),
            color = lerp(accent, Color.White, 0.25f),
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** [AccountTile] with its countdown running around it. */
@Composable
fun AccountBadge(
    name: String,
    color: Int,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
) {
    val sweep by rememberSweep(progress)
    Box(
        modifier
            .size(size)
            .blockRing({ sweep }, stroke = 4.dp, radius = 19.dp),
        contentAlignment = Alignment.Center,
    ) {
        AccountTile(name, color, Modifier.fillMaxSize().padding(7.dp), radius = 12.dp)
    }
}

/** The big dial of the account screen. */
@Composable
fun BlockDial(progress: () -> Float, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val sweep by rememberSweep(progress)
    Box(
        modifier.blockDial({ sweep }, stroke = 13.dp, radius = 74.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
