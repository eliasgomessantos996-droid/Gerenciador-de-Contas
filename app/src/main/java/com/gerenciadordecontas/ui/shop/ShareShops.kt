package com.gerenciadordecontas.ui.shop

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.drawText
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.io.File
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Offers what is [onSale] to the other apps of the phone: a picture and the same in words. */
suspend fun Context.shareShops(onSale: Map<Shop, Stock>) {
    if (onSale.isEmpty()) return
    val send = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, inWords(onSale)).setType("text/plain")
    val picture = withContext(Dispatchers.IO) { savePicture(ShopPicture(this@shareShops).draw(onSale)) }
    if (picture != null) {
        send.setType("image/png").putExtra(Intent.EXTRA_STREAM, picture).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, picture) // The system shows it before the user chooses the app.
    }
    startActivity(Intent.createChooser(send, null))
}

/** Null when there is no room for it. */
private fun Context.savePicture(picture: Bitmap): Uri? = try {
    // The only folder that the other apps can be let into, always with the same single file.
    val folder = File(cacheDir, "compartilhar").apply { mkdirs() }
    val file = File(folder, "loja.png")
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    FileProvider.getUriForFile(this, "$packageName.arquivos", file)
} catch (_: IOException) {
    null
}

/** "Loja normal (até 21:00): Kitsune, Dark e Smoke". */
internal fun Context.inWords(onSale: Map<Shop, Stock>): String = onSale.map { (shop, stock) ->
    getString(R.string.share_shop, getString(shop.title), untilText(shop, stock), resources.and(stock.fruits.map { it.name } + stock.unknown))
}.joinToString("\n")

private fun Context.untilText(shop: Shop, stock: Stock): String =
    getString(R.string.share_until, DateFormat.getTimeFormat(this).format(Date(shop.lastChange(stock.changedAt) + shop.cycleMs)))

/** Draws the shops with the looks of the app. The measures are in pixels, whatever the phone. */
internal class ShopPicture(private val context: Context) {

    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val shape = Paint(Paint.ANTI_ALIAS_FLAG)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val bold = ResourcesCompat.getFont(context, R.font.rubik_bold)
    private val plain = ResourcesCompat.getFont(context, R.font.rubik_medium)

    fun draw(onSale: Map<Shop, Stock>): Bitmap {
        val height = MARGIN + TITLE + onSale.values.sumOf { SECTION + rows(it.fruits) * (TILE_HEIGHT + GAP) } + FOOTER
        return createBitmap(WIDTH, height).applyCanvas {
            shape.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), Palette.Hull.toArgb(), Palette.Abyss.toArgb(), Shader.TileMode.CLAMP)
            drawRect(0f, 0f, WIDTH.toFloat(), height.toFloat(), shape)
            shape.shader = null
            var y = MARGIN
            write(context.getString(R.string.share_title), MARGIN.toFloat(), y + 56f, 58f, Palette.Foam, bold)
            y += TITLE
            for ((shop, stock) in onSale) {
                section(shop, stock, y)
                y += SECTION
                stock.fruits.chunked(COLUMNS).forEach { row ->
                    row.forEachIndexed { column, fruit -> tile(fruit, MARGIN + column * (tileWidth + GAP), y) }
                    y += TILE_HEIGHT + GAP
                }
            }
            text.textAlign = Paint.Align.CENTER
            write(context.getString(R.string.share_credit), WIDTH / 2f, height - 44f, 28f, Palette.Fog, plain)
            text.textAlign = Paint.Align.LEFT
        }
    }

    private fun rows(fruits: List<Fruit>) = (fruits.size + COLUMNS - 1) / COLUMNS

    private fun Canvas.section(shop: Shop, stock: Stock, top: Int) {
        ContextCompat.getDrawable(context, shop.icon)?.mutate()?.run {
            setTint(shop.color.toArgb())
            setBounds(MARGIN, top + 14, MARGIN + 48, top + 62)
            draw(this@section)
        }
        write(context.getString(shop.title), MARGIN + 62f, top + 53f, 42f, shop.color, bold)
        text.textAlign = Paint.Align.RIGHT
        write(context.untilText(shop, stock), (WIDTH - MARGIN).toFloat(), top + 53f, 36f, Palette.Mist, plain)
        text.textAlign = Paint.Align.LEFT
    }

    private fun Canvas.tile(fruit: Fruit, left: Int, top: Int) {
        val color = fruit.rarity.color
        val box = RectF(left.toFloat(), top.toFloat(), (left + tileWidth).toFloat(), (top + TILE_HEIGHT).toFloat())
        shape.color = lerp(Palette.Hull, color, 0.2f).toArgb()
        drawRoundRect(box, 34f, 34f, shape)
        shape.color = color.copy(alpha = 0.5f).toArgb()
        shape.style = Paint.Style.STROKE
        shape.strokeWidth = 3f
        drawRoundRect(box, 34f, 34f, shape)
        shape.style = Paint.Style.FILL
        val image = ItemImages.load(context.resources, fruit.image).asAndroidBitmap()
        val side = 150
        val x = left + (tileWidth - side) / 2
        drawBitmap(image, null, Rect(x, top + 14, x + side, top + 14 + side), smooth)
        text.textAlign = Paint.Align.CENTER
        write(fruit.name, box.centerX(), top + 204f, 32f, Palette.Foam, bold, tileWidth - 20f)
        fruit.beli?.let {
            write(context.getString(R.string.price_beli, TradeValue.compact(it.toLong())), box.centerX(), top + 244f, 28f, Palette.Sea, plain, tileWidth - 20f)
        }
        text.textAlign = Paint.Align.LEFT
    }

    /** Gets smaller when it does not fit in [maxWidth]. */
    private fun Canvas.write(value: String, x: Float, baseline: Float, size: Float, color: Color, font: Typeface?, maxWidth: Float = Float.MAX_VALUE) {
        text.typeface = font
        text.color = color.toArgb()
        text.textSize = size
        val width = text.measureText(value)
        if (width > maxWidth) text.textSize = size * maxWidth / width
        drawText(value, x, baseline, text)
    }

    private companion object {
        const val WIDTH = 1080
        const val MARGIN = 48
        const val GAP = 18
        const val COLUMNS = 4
        const val TITLE = 90
        const val SECTION = 84
        const val TILE_HEIGHT = 264
        const val FOOTER = 88
        const val tileWidth = (WIDTH - 2 * MARGIN - (COLUMNS - 1) * GAP) / COLUMNS
    }
}
