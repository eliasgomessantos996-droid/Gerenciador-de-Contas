package com.gerenciadordecontas.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.text.format.DateFormat
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.NoticeLevel
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.either
import com.gerenciadordecontas.ui.theme.color
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Tells the user, with the app closed, what the shops have just put on sale. Silent until the user chooses when. */
class ShopNotices(
    private val context: Context,
    private val stock: StockRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)
    private val saved = context.getSharedPreferences("loja", Context.MODE_PRIVATE)

    private val mutableChosen = MutableStateFlow(
        Shop.entries.associateWith { shop -> saved.getStringSet(shop.key, null).orEmpty().mapNotNull { it.toIntOrNull() }.toSet() },
    )

    /** The changes of each shop to give notice of, by their [Shop.position]. */
    val chosen: StateFlow<Map<Shop, Set<Int>>> = mutableChosen.asStateFlow()

    private val mutableOptions = MutableStateFlow(
        ShopNoticeOptions(
            level = NoticeLevel.entries.firstOrNull { it.name == saved.getString(LEVEL, null) } ?: NoticeLevel.WISHED,
            lastCall = saved.getBoolean(LAST_CALL, false),
            pinned = saved.getBoolean(PINNED, false),
        ),
    )

    val options: StateFlow<ShopNoticeOptions> = mutableOptions.asStateFlow()

    fun choose(options: ShopNoticeOptions) {
        mutableOptions.value = options
        saved.edit {
            putString(LEVEL, options.level.name)
            putBoolean(LAST_CALL, options.lastCall)
            putBoolean(PINNED, options.pinned)
        }
    }

    fun choose(shop: Shop, changes: Set<Int>) {
        mutableChosen.update { it + (shop to changes) }
        saved.edit { putStringSet(shop.key, changes.mapTo(mutableSetOf()) { it.toString() }) }
        schedule(shop, after = now())
    }

    /** (Re)sets the alarms. Each shop has only one, always for the next chosen change. */
    fun schedule() = Shop.entries.forEach { schedule(it, after = now()) }

    private fun schedule(shop: Shop, after: Long) {
        val next = shop.nextChange(after, chosen.value.getValue(shop))
        if (next == null) alarms.cancel(alarm(shop, change = 0)) else alarms.wakeAt(next + DELAY_MS, alarm(shop, next))
    }

    /**
     * The alarm of a [change] went off. With [wishes], the fruits the user is looking for, the notice only comes if one
     * of them is there. When there is no way to know what the shop has, it still says that it has changed.
     */
    suspend fun deliver(shop: Shop, change: Long, wishes: List<Fruit> = emptyList(), isSecondTry: Boolean = false) {
        if (shop.position(change) in chosen.value.getValue(shop)) {
            val onSale = stock.refresh()?.current(shop, maxOf(change, now()))
            if (onSale == null && !isSecondTry) {
                // The site may not have noticed the change yet, or the phone was still connecting after a sleep.
                alarms.wakeAt(now() + RETRY_MS, alarm(shop, change, isSecondTry = true))
                return
            }
            show(shop, change, onSale, wishes)
        }
        schedule(shop, after = maxOf(change, now()))
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun show(shop: Shop, change: Long, onSale: Stock?, wishes: List<Fruit>) {
        val next = change + shop.cycleMs
        val validFor = next - now()
        if (validFor <= 0 || !notifications.areNotificationsEnabled()) return
        val nextTime = DateFormat.getTimeFormat(context).format(Date(next))
        val (title, text, fruits) = when {
            onSale == null -> unknown(shop, nextTime, wishes)
            wishes.isEmpty() -> everything(shop, nextTime, onSale)
            else -> wished(shop, nextTime, wishes.filter { it in onSale.fruits }) ?: return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (shop == Shop.NORMAL) R.drawable.ic_shop else R.drawable.ic_mirage)
            .setColor(ContextCompat.getColor(context, if (shop == Shop.NORMAL) R.color.notification_shop else R.color.notification_mirage))
            .setContentTitle(title)
            .setContentText(text.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .apply { if (fruits.isNotEmpty()) setLargeIcon(picture(fruits)) }
            .setWhen(change)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openShop(context))
            .setAutoCancel(true)
            .setTimeoutAfter(validFor) // By then the shop has changed again.
            .build()
        notifications.notify(TAG, shop.ordinal, notification)
    }

    private data class Content(val title: String, val text: String, val fruits: List<Fruit>)

    private fun everything(shop: Shop, nextTime: String, onSale: Stock) = Content(
        title = context.getString(if (shop == Shop.NORMAL) R.string.shop_notice_title else R.string.mirage_notice_title),
        text = context.resources.and(onSale.fruits.map { it.name } + onSale.unknown) + ".\n" + context.getString(R.string.shop_notice_next, nextTime),
        fruits = onSale.fruits,
    )

    /** Null when there is nothing to tell. */
    private fun wished(shop: Shop, nextTime: String, fruits: List<Fruit>): Content? {
        if (fruits.isEmpty()) return null
        return Content(
            title = context.resources.getQuantityString(
                if (shop == Shop.NORMAL) R.plurals.shop_notice_wished else R.plurals.mirage_notice_wished,
                fruits.size,
                context.resources.and(fruits.map { it.name }),
            ),
            text = context.resources.getQuantityString(R.plurals.shop_notice_until, fruits.size, nextTime),
            fruits = fruits,
        )
    }

    private fun unknown(shop: Shop, nextTime: String, wishes: List<Fruit>): Content {
        val look = context.getString(R.string.shop_notice_text, nextTime)
        return Content(
            title = context.getString(if (shop == Shop.NORMAL) R.string.shop_notice_title else R.string.mirage_notice_title),
            text = if (wishes.isEmpty()) look else context.getString(R.string.shop_notice_wishes, context.resources.either(wishes.map { it.name })) + "\n" + look,
            fruits = wishes,
        )
    }

    /** Up to four [fruits] together, to be recognised at a glance. */
    private fun picture(fruits: List<Fruit>): Bitmap {
        val rows = fruits.take(4).chunked(2)
        val cell = if (fruits.size == 1) PICTURE else PICTURE / 2
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
        return createBitmap(PICTURE, PICTURE).applyCanvas {
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, fruit ->
                    val left = (PICTURE - row.size * cell) / 2 + x * cell
                    val top = (PICTURE - rows.size * cell) / 2 + y * cell
                    val image = ItemImages.load(context.resources, fruit.image).asAndroidBitmap()
                    drawBitmap(image, null, Rect(left, top, left + cell, top + cell), smooth)
                }
            }
        }
    }

    private fun alarm(shop: Shop, change: Long, isSecondTry: Boolean = false): PendingIntent = PendingIntent.getBroadcast(
        context,
        shop.ordinal,
        Intent(context, ShopReceiver::class.java)
            .putExtra(ShopReceiver.SHOP, shop.ordinal)
            .putExtra(ShopReceiver.CHANGE, change)
            .putExtra(ShopReceiver.SECOND_TRY, isSecondTry),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "loja"

        /** Keeps them apart from the notifications of the accounts, which are numbered. */
        private const val TAG = "loja"

        /** The site needs up to half a minute to notice that the shop has changed, and as long again to renew its page. */
        const val DELAY_MS = 75_000L

        const val RETRY_MS = 2 * 60_000L

        /** Side of the picture of the notification, in pixels. */
        private const val PICTURE = 256

        // Where the options are saved.
        private const val LEVEL = "avisar_de"
        private const val LAST_CALL = "ultima_chamada"
        private const val PINNED = "fixa"

        /** Where the choice is saved. The normal shop came first and keeps the name it had. */
        private val Shop.key: String get() = if (this == Shop.NORMAL) "avisos" else "avisos_miragem"
    }
}
