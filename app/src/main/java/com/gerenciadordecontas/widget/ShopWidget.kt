package com.gerenciadordecontas.widget

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.openShop
import com.gerenciadordecontas.alarm.whenAwakeAt
import com.gerenciadordecontas.alarm.work
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.best
import com.gerenciadordecontas.domain.wishedInShop
import com.gerenciadordecontas.ui.and
import com.gerenciadordecontas.ui.shop.color
import com.gerenciadordecontas.ui.shop.icon
import com.gerenciadordecontas.ui.shop.label
import com.gerenciadordecontas.ui.shop.mark
import com.gerenciadordecontas.ui.shop.title
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** On the home screen: what both shops have, and how long until they change. */
class ShopWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) { it.board.refresh() }

    /** The user made it bigger or smaller. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        work(context) { it.board.refresh() }
}

/** A shop has just changed, or the user no longer wants them in the notification bar. */
class BoardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        if (intent.action == ACTION_UNPIN) app.shop.choose(app.shop.options.value.copy(pinned = false))
        app.board.refresh()
    }

    companion object {
        const val ACTION_UNPIN = "com.gerenciadordecontas.UNPIN"
    }
}

/**
 * What both shops have, outside the app: in the widget of the home screen and in the notification that stays in the bar. The
 * countdowns run by themselves there, so it only has to be drawn again when a shop changes and when somebody reads what it has.
 */
class ShopBoard(
    private val context: Context,
    private val stock: StateFlow<StockState>,
    private val marks: Flow<Map<String, FruitMark>>,
    private val options: StateFlow<ShopNoticeOptions>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Null on the few devices that have no widgets. */
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val provider = ComponentName(context, ShopWidget::class.java)
    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)
    private val oneAtATime = Mutex()

    /** Asks the home screen to add the widget, which it confirms with the user. False if it does not take requests. */
    fun requestPin(): Boolean = manager.requestPin(provider)

    /** Follows everything that can change it, until it is cancelled. */
    suspend fun follow() =
        combine(stock.map { it.copy(isReading = false) }, marks.map { it.wishedInShop() }, options.map { it.pinned }, ::Triple)
            .distinctUntilChanged()
            .collect { refresh() }

    /** Draws it again wherever it is, and once more when the next shop changes. */
    suspend fun refresh() = oneAtATime.withLock {
        val widgets = manager?.getAppWidgetIds(provider) ?: IntArray(0)
        val isPinned = options.value.pinned
        if (!isPinned) unpin()
        if (widgets.isEmpty() && !isPinned) return alarms.cancel(alarm())
        val content = Content(stock.value, wishes = marks.first().wishedInShop(), time = now())
        for (id in widgets) {
            manager?.updateAppWidget(id, forEachSize(manager.getAppWidgetOptions(id)) { width, height -> widget(content, width, height) })
        }
        if (isPinned) pin(content)
        alarms.whenAwakeAt(Shop.entries.minOf { it.nextChange(content.time) }, alarm())
    }

    private fun alarm() = broadcast(action = null)

    private fun broadcast(action: String?) = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, BoardReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** What there is to draw at [time]. */
    internal class Content(private val stock: StockState, val wishes: List<Fruit>, val time: Long) {
        val onSale: Map<Shop, Stock> = buildMap { for (shop in Shop.entries) stock.stocks?.likely(shop, time)?.let { put(shop, it) } }
        val hasProblem: Boolean = stock.problem != null

        fun freshness(shop: Shop): Freshness = stock.freshness(shop, time)

        /** When there is only room for one of them. */
        val bestShop: Shop = onSale.best(wishes)?.shop ?: Shop.NORMAL
    }

    // --- The widget

    /** [width] and [height] in dp. */
    internal fun widget(content: Content, width: Int, height: Int): RemoteViews {
        val padding = if (height < LOW) SMALL_PADDING else PADDING
        val across = width - 2 * padding
        val down = height - 2 * padding
        val views = RemoteViews(context.packageName, R.layout.widget_shops)
        views.setOnClickPendingIntent(android.R.id.background, openShop(context))
        padding.px.let { views.setViewPadding(android.R.id.background, it, it, it, it) }
        views.removeAllViews(R.id.shops) // The home screen may be drawing over what it already has.

        val shops = if (down >= 2 * MIN_LINE + LINE_GAP) Shop.entries else listOf(content.bestShop)
        fun share(gap: Int) = (down - (shops.size - 1) * gap) / shops.size
        val hasHeaders = share(GAP) >= header + MIN_BLOCKS
        val gap = if (hasHeaders) GAP else LINE_GAP
        shops.forEachIndexed { index, shop ->
            val line = if (hasHeaders) section(shop, content, across, share(gap)) else line(shop, content, across, share(gap))
            line.setViewPadding(R.id.shop, 0, if (index > 0) gap.px else 0, 0, 0)
            views.addView(R.id.shops, line)
        }
        return views
    }

    /** The fruits under the name and the countdown. */
    private fun section(shop: Shop, content: Content, width: Int, height: Int): RemoteViews {
        val hasLongName = width >= LONG_NAMES_FROM * textScale
        val views = shop(R.layout.widget_shop, shop, content, width, minOf(height - header, MAX_BLOCKS), MAX_BLOCK, hasLongName = hasLongName)
        // Without the name, the icon and its colour have to be enough.
        views.setViewVisibility(R.id.shop_name, if (width >= NAMES_FROM * textScale) View.VISIBLE else View.GONE)
        views.setInt(R.id.shop_note, "setMaxLines", if (height >= header + TWO_LINES * textScale) 2 else 1)
        return views
    }

    /** The fruits between the icon and the countdown. */
    private fun line(shop: Shop, content: Content, width: Int, height: Int): RemoteViews {
        val hasClock = width >= CLOCK_FROM * textScale
        val room = width - LINE_ICON - if (hasClock) (LINE_CLOCK * textScale).toInt() else 0
        val views = shop(R.layout.widget_shop_line, shop, content, room, height, MAX_LINE)
        if (!hasClock) views.setCountdown(R.id.shop_countdown, null, content.time)
        return views
    }

    // --- The notification

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun pin(content: Content) {
        if (!notifications.areNotificationsEnabled()) return
        val summary = Shop.entries.mapNotNull { shop ->
            val stock = content.onSale[shop] ?: return@mapNotNull null
            context.getString(R.string.pinned_shop, context.getString(shop.title), stock.names)
        }
        fun builder() = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shop)
            .setColor(ContextCompat.getColor(context, R.color.notification_shop))
            .setContentTitle(context.getString(R.string.pinned_title))
            .setContentText(summary.joinToString(". ").ifEmpty { context.getString(note(Shop.NORMAL, content)) })
            .setContentIntent(openShop(context))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setGroup(TAG)
        val notification = builder()
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(notice(content, R.layout.notice_shop_line, NOTICE_LINE_WIDTH, NOTICE_LINE))
            .setCustomBigContentView(notice(content, R.layout.notice_shop, NOTICE_WIDTH, NOTICE_BLOCK))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .addAction(R.drawable.ic_close, context.getString(R.string.pinned_off), broadcast(BoardReceiver.ACTION_UNPIN))
            .build()
        notifications.notify(TAG, ID, notification)
        // Android folds the notifications of an app together. It leaves alone the ones with a group of their own and a summary,
        // which does not appear, because the group has only one.
        notifications.notify(TAG, SUMMARY, builder().setGroupSummary(true).build())
    }

    private fun unpin() {
        notifications.cancel(TAG, ID)
        notifications.cancel(TAG, SUMMARY)
    }

    /** Both shops, with the text in the colours that the phone uses in the bar. */
    internal fun notice(content: Content, @LayoutRes layout: Int, width: Int, block: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notice_shops)
        views.removeAllViews(R.id.shops)
        for (shop in Shop.entries) views.addView(R.id.shops, shop(layout, shop, content, width, block, block, shop.mark))
        return views
    }

    // --- One shop

    /** What a [shop] has, in a [layout] with the views for it. The fruits get [width] by [height], and each of them [max] at most. */
    private fun shop(
        @LayoutRes layout: Int,
        shop: Shop,
        content: Content,
        width: Int,
        height: Int,
        max: Int,
        color: Color = shop.color,
        hasLongName: Boolean = true,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layout)
        views.setImageViewResource(R.id.shop_icon, shop.icon)
        views.setInt(R.id.shop_icon, "setColorFilter", color.toArgb())
        views.setContentDescription(R.id.shop_icon, context.getString(shop.title))
        val name = context.getString(if (hasLongName) shop.title else shop.label)
        val mayHaveRepeated = hasLongName && content.freshness(shop) == Freshness.UNCHANGED
        views.setTextViewText(R.id.shop_name, if (mayHaveRepeated) context.getString(R.string.board_unchanged, context.getString(shop.label)) else name)
        views.setCountdown(R.id.shop_countdown, shop.nextChange(content.time), content.time)

        val stock = content.onSale[shop]
        val picture = stock?.let { context.fruitBlocks(it.fruits, content.wishes, width, height, max) }
        views.setViewVisibility(R.id.shop_fruits, if (picture == null) View.GONE else View.VISIBLE)
        views.setViewVisibility(R.id.shop_note, if (picture == null) View.VISIBLE else View.GONE)
        if (picture != null) {
            views.setImageViewBitmap(R.id.shop_fruits, picture)
            views.setContentDescription(R.id.shop_fruits, stock.names)
        } else {
            views.setTextViewText(R.id.shop_note, stock?.names ?: context.getString(note(shop, content)))
        }
        return views
    }

    private val Stock.names: String get() = context.resources.and(fruits.map { it.name } + unknown)

    /** Why there is nothing to show. */
    private fun note(shop: Shop, content: Content) = when {
        content.hasProblem -> R.string.board_failed
        content.freshness(shop) == Freshness.LATE -> R.string.shop_late_short
        else -> R.string.shop_reading
    }

    /** Large text needs more room for the same words. */
    private val textScale: Float get() = context.resources.configuration.fontScale.coerceAtLeast(1f)

    /** The name and the countdown of a shop, with the space under them. */
    private val header: Int get() = (HEADER * textScale).toInt() + HEADER_GAP

    private val Int.px: Int get() = (this * context.resources.displayMetrics.density).toInt()

    companion object {
        const val CHANNEL_ID = "loja_fixa"

        /** Keeps it apart from the notifications of the accounts, which are numbered. */
        private const val TAG = "loja_fixa"
        private const val ID = 0
        private const val SUMMARY = 1

        // The measures of the layouts, in dp.
        private const val PADDING = 12
        private const val SMALL_PADDING = 8
        private const val GAP = 8
        private const val LINE_GAP = 4
        private const val HEADER = 22
        private const val HEADER_GAP = 4
        private const val TWO_LINES = 36
        private const val LINE_ICON = 26
        private const val LINE_CLOCK = 60

        /** Under this height the widget needs all the room it can get. */
        private const val LOW = 90

        /** The least that a shop needs in a line, and under its header. */
        private const val MIN_LINE = 22
        private const val MIN_BLOCKS = 22

        /** The most that the fruits of a shop can take, and each of them. */
        private const val MAX_BLOCKS = 116
        private const val MAX_BLOCK = 56
        private const val MAX_LINE = 40

        // The widths that have room for each thing.
        private const val NAMES_FROM = 130
        private const val LONG_NAMES_FROM = 200
        private const val CLOCK_FROM = 170

        // The bar of the smallest phones. Where there is more room, it just stays empty.
        private const val NOTICE_LINE_WIDTH = 200
        private const val NOTICE_LINE = 21
        private const val NOTICE_WIDTH = 270
        private const val NOTICE_BLOCK = 40
    }
}
