package com.gerenciadordecontas.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** Squares of [size] in [columns] and [rows]. */
internal data class BlockGrid(val columns: Int, val rows: Int, val size: Int)

/** The biggest squares, up to [max], with which [count] of them fit in the [width] and the [height]. Null when not even dots would. */
internal fun blockGrid(count: Int, width: Int, height: Int, gap: Int, max: Int): BlockGrid? =
    (1..count).map { rows ->
        val columns = (count + rows - 1) / rows
        BlockGrid(columns, rows, minOf((width - gap * (columns - 1)) / columns, (height - gap * (rows - 1)) / rows, max))
    }.filter { it.size > 0 }.maxByOrNull { it.size }

/**
 * The [fruits] side by side as in the app, each on the colour of its rarity, for where there is no Compose. The [wishes] of
 * the user come first and in a frame. If they would get too small to recognise, only the first ones are there, and the
 * number of the others. The [width] and the [height] are in dp.
 */
internal fun Context.fruitBlocks(fruits: List<Fruit>, wishes: Collection<Fruit>, width: Int, height: Int, max: Int): Bitmap? {
    val sorted = fruits.sortedByDescending { it in wishes }
    val places = (sorted.size downTo 1).firstOrNull { (blockGrid(it, width, height, GAP, max)?.size ?: 0) >= MIN_SIZE } ?: return null
    val grid = blockGrid(places, width, height, GAP, max) ?: return null
    val shown = if (places == sorted.size) sorted else sorted.take(places - 1)

    val density = resources.displayMetrics.density
    val size = grid.size * density
    val step = size + GAP * density
    fun length(count: Int) = (count * step - GAP * density).toInt()
    return createBitmap(length(grid.columns), length(grid.rows)).applyCanvas {
        for (place in 0 until places) {
            val left = place % grid.columns * step
            val top = place / grid.columns * step
            val block = RectF(left, top, left + size, top + size)
            val fruit = shown.getOrNull(place)
            if (fruit != null) drawFruit(this@fruitBlocks, fruit, fruit in wishes, block) else drawRest(sorted.size - shown.size, block)
        }
    }
}

private const val GAP = 4
private const val MIN_SIZE = 18

private fun Canvas.drawFruit(context: Context, fruit: Fruit, isWished: Boolean, block: RectF) {
    val radius = block.width() * 0.27f
    val color = if (isWished) Palette.Heart else fruit.rarity.color
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.color = lerp(Palette.Hull, color, 0.26f).toArgb()
    drawRoundRect(block, radius, radius, paint)
    val inset = block.width() * 0.08f
    val image = ItemImages.load(context.resources, fruit.image).asAndroidBitmap()
    drawBitmap(image, null, RectF(block.left + inset, block.top + inset, block.right - inset, block.bottom - inset), paint)
    if (isWished) {
        paint.color = color.toArgb()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = block.width() * 0.05f
        val half = paint.strokeWidth / 2
        drawRoundRect(RectF(block.left + half, block.top + half, block.right - half, block.bottom - half), radius - half, radius - half, paint)
    }
}

/** How many more there are. */
private fun Canvas.drawRest(count: Int, block: RectF) {
    val radius = block.width() * 0.27f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Palette.HullHigh.toArgb()
    drawRoundRect(block, radius, radius, paint)
    paint.color = Palette.Mist.toArgb()
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    paint.textSize = block.width() * 0.42f
    drawText("+$count", block.centerX(), block.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
}
