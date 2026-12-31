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
import androidx.annotation.PluralsRes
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
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.either
import com.gerenciadordecontas.ui.groupedNumber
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
        scheduleLastCall()
    }

    fun choose(shop: Shop, changes: Set<Int>) {
        mutableChosen.update { it + (shop to changes) }
        saved.edit { putStringSet(shop.key, changes.mapTo(mutableSetOf()) { it.toString() }) }
        schedule(shop, after = now())
    }

    /** (Re)sets the alarms. Each shop has only one, always for the next chosen change, and the last calls have another. */
    fun schedule() {
        Shop.entries.forEach { schedule(it, after = now()) }
        scheduleLastCall()
    }

    private fun schedule(shop: Shop, after: Long) {
        val next = shop.nextChange(after, chosen.value.getValue(shop))
        if (next == null) alarms.cancel(alarm(shop, change = 0)) else alarms.wakeAt(next + DELAY_MS, alarm(shop, next))
    }

    /**
     * The alarm of a [change] went off. The notice only comes if there is something that the user wants to hear about, among
     * them the [wishes]. When there is no way to know what the shop has, it still says that it has changed, and goes on
     * looking for a while. After some [tries] it may have already [told][hasTold] something without being sure.
     */
    suspend fun deliver(shop: Shop, change: Long, wishes: List<Fruit> = emptyList(), tries: Int = 0, hasTold: Boolean = false) {
        if (shop.position(change) in chosen.value.getValue(shop)) {
            val stocks = stock.refresh()
            val time = maxOf(change, now())
            val next = change + shop.cycleMs
            val onSale = stocks?.current(shop, time)
            val likely = stocks?.likely(shop, time)
            val content = when {
                onSale != null -> news(shop, clock(next), onSale, wishes)
                hasTold -> null
                likely != null -> news(shop, clock(next), likely, wishes, isSure = false)
                tries > 0 -> unknown(shop, clock(next), wishes)
                else -> null // It is still too soon.
            }
            if (content != null) {
                post(shop, content, until = next) { setWhen(change) }
            } else if (onSale != null && hasTold) {
                notifications.cancel(TAG, shop.ordinal) // Now that it knows, there is nothing that the user wants there.
            }
            val again = StockWatch.RETRIES_MS.getOrNull(tries)?.let { now() + it }
            if (onSale == null && again != null && again < next) {
                alarms.wakeAt(again, alarm(shop, change, tries + 1, hasTold || content != null))
                return
            }
        }
        schedule(shop, after = maxOf(change, now()))
    }

    // --- Last call

    private fun scheduleLastCall(after: Long = now() + LAST_CALL_MS) {
        val change = Shop.entries.minOf { it.nextChange(after) }
        if (options.value.lastCall) alarms.wakeAt(change - LAST_CALL_MS, lastCallAlarm(change)) else alarms.cancel(lastCallAlarm(change))
    }

    /** A [change] is about to come, and one of the [wishes] may leave with it. */
    suspend fun deliverLastCall(change: Long, wishes: List<Fruit>) {
        val time = now()
        if (options.value.lastCall && wishes.isNotEmpty() && time < change) {
            val stocks = stock.state.value.stocks?.takeIf { it.isCurrent(time) } ?: stock.refresh()
            val (leaving, staying) = stocks?.current(time).orEmpty().entries.partition { (shop, _) -> shop.nextChange(time) == change }
            // There is no hurry for what the other shop still has, and one notice is enough for what leaves both.
            val covered = staying.flatMapTo(mutableSetOf()) { it.value.fruits }
            for ((shop, onSale) in leaving) {
                val fruits = wishes.filter { it in onSale.fruits && covered.add(it) }
                if (fruits.isNotEmpty()) post(shop, lastCall(shop, change, fruits), until = change) {
                    setWhen(change).setUsesChronometer(true).setChronometerCountDown(true)
                }
            }
        }
        scheduleLastCall(after = maxOf(change, now() + LAST_CALL_MS))
    }

    // --- What they say

    private data class Content(val title: String, val text: String, val fruits: List<Fruit>)

    /** What is worth telling about what has just arrived. Null when nothing is. If not [isSure], it may be what was there before. */
    private fun news(shop: Shop, nextTime: String, onSale: Stock, wishes: List<Fruit>, isSure: Boolean = true): Content? {
        val level = options.value.levelFor(wishes)
        val fruits = onSale.fruits.filter { level.covers(it, wishes) }
        // Nobody knows how rare the ones that are newer than the app are, so they count as rare.
        val unknown = if (level == NoticeLevel.WISHED) emptyList() else onSale.unknown
        val best = fruits.filter { it in wishes }.ifEmpty { if (level == NoticeLevel.EVERYTHING) emptyList() else fruits }
        val others = (fruits - best.toSet()).map { it.name } + unknown
        return when {
            best.isNotEmpty() -> if (isSure) arrived(shop, nextTime, best, others) else maybeStillThere(nextTime, best, others)
            others.isNotEmpty() -> Content(
                title = if (isSure) changed(shop) else context.getString(R.string.mirage_notice_same),
                text = context.resources.and(others) + ".\n" + context.getString(R.string.shop_notice_next, nextTime),
                fruits = fruits,
            )
            else -> null
        }
    }

    /** The [fruits] deserve the title. The [others] are only mentioned. */
    private fun arrived(shop: Shop, nextTime: String, fruits: List<Fruit>, others: List<String>) = Content(
        title = plural(if (shop == Shop.NORMAL) R.plurals.shop_notice_wished else R.plurals.mirage_notice_wished, fruits),
        text = listOfNotNull(
            context.resources.getQuantityString(R.plurals.shop_notice_until, fruits.size, nextTime),
            fruits.singleOrNull()?.let(::price),
            if (others.isEmpty()) null else context.getString(R.string.shop_notice_others, context.resources.and(others)),
        ).joinToString("\n"),
        fruits = fruits,
    )

    /** The same for the island, when it seems to have brought again what it had. */
    private fun maybeStillThere(nextTime: String, fruits: List<Fruit>, others: List<String>) = Content(
        title = plural(R.plurals.mirage_notice_maybe, fruits),
        text = listOfNotNull(
            context.getString(R.string.mirage_notice_same) + ".",
            if (others.isEmpty()) null else context.getString(R.string.shop_notice_others, context.resources.and(others)),
            context.getString(R.string.shop_notice_next, nextTime),
        ).joinToString("\n"),
        fruits = fruits,
    )

    private fun price(fruit: Fruit): String? {
        val beli = fruit.beli ?: return null
        val robux = fruit.robux ?: return null
        return context.getString(R.string.shop_notice_price, TradeValue.compact(beli.toLong()), groupedNumber(robux))
    }

    private fun unknown(shop: Shop, nextTime: String, wishes: List<Fruit>): Content {
        val look = context.getString(R.string.shop_notice_text, nextTime)
        return Content(
            title = changed(shop),
            text = if (wishes.isEmpty()) look else context.getString(R.string.shop_notice_wishes, context.resources.either(wishes.map { it.name })) + "\n" + look,
            fruits = wishes,
        )
    }

    private fun lastCall(shop: Shop, change: Long, fruits: List<Fruit>): Content {
        val minutes = ((change - now() + 59_999) / 60_000).toInt()
        return Content(
            title = context.getString(R.string.last_call_title, context.resources.and(fruits.map { it.name })),
            text = context.resources.getQuantityString(
                if (shop == Shop.NORMAL) R.plurals.last_call_normal else R.plurals.last_call_mirage,
                fruits.size,
                clock(change),
            ) + " " + context.resources.getQuantityString(R.plurals.last_call_minutes, minutes, minutes),
            fruits = fruits,
        )
    }

    private fun changed(shop: Shop) = context.getString(if (shop == Shop.NORMAL) R.string.shop_notice_title else R.string.mirage_notice_title)

    private fun plural(@PluralsRes text: Int, fruits: List<Fruit>) =
        context.resources.getQuantityString(text, fruits.size, context.resources.and(fruits.map { it.name }))

    private fun clock(time: Long): String = DateFormat.getTimeFormat(context).format(Date(time))

    // --- Showing them

    /** Each [shop] has only one notification, the latest. It goes away by itself when it is no longer true. */
    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun post(shop: Shop, content: Content, until: Long, finish: NotificationCompat.Builder.() -> Unit) {
        val validFor = until - now()
        if (validFor <= 0 || !notifications.areNotificationsEnabled()) return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (shop == Shop.NORMAL) R.drawable.ic_shop else R.drawable.ic_mirage)
            .setColor(ContextCompat.getColor(context, if (shop == Shop.NORMAL) R.color.notification_shop else R.color.notification_mirage))
            .setContentTitle(content.title)
            .setContentText(content.text.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(content.text))
            .apply { if (content.fruits.isNotEmpty()) setLargeIcon(picture(content.fruits)) }
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openShop(context))
            .setAutoCancel(true)
            .setTimeoutAfter(validFor)
            .apply(finish)
            .build()
        notifications.notify(TAG, shop.ordinal, notification)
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

    private fun alarm(shop: Shop, change: Long, tries: Int = 0, hasTold: Boolean = false): PendingIntent = PendingIntent.getBroadcast(
        context,
        shop.ordinal,
        Intent(context, ShopReceiver::class.java)
            .putExtra(ShopReceiver.SHOP, shop.ordinal)
            .putExtra(ShopReceiver.CHANGE, change)
            .putExtra(ShopReceiver.TRIES, tries)
            .putExtra(ShopReceiver.TOLD, hasTold),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun lastCallAlarm(change: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, LastCallReceiver::class.java).putExtra(LastCallReceiver.CHANGE, change),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "loja"

        /** Keeps them apart from the notifications of the accounts, which are numbered. */
        private const val TAG = "loja"

        /** The site needs up to half a minute to notice that the shop has changed, and as long again to renew its page. */
        const val DELAY_MS = 75_000L

        /** How long before a fruit leaves its last call comes. */
        const val LAST_CALL_MS = 15 * 60_000L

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
