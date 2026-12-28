package com.gerenciadordecontas.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.os.BundleCompat
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.openTimer
import com.gerenciadordecontas.alarm.work
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Turns
import com.gerenciadordecontas.domain.monogram
import com.gerenciadordecontas.domain.turns
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** On the home screen: which accounts can roll now, and how long the others still have to wait. */
class AccountsWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = work(context) { it.widgets.refresh() }

    /** The user made it bigger or smaller. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        work(context) { it.widgets.refresh() }
}

/**
 * Draws the copies of the widget that are on the home screen. The countdowns run by themselves there, so it only has
 * to be drawn again when an account changes or its wait is over.
 */
class AccountWidgets(
    private val context: Context,
    private val accounts: Flow<List<Account>>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Null on the few devices that have no widgets. */
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val provider = ComponentName(context, AccountsWidget::class.java)

    /** Asks the home screen to add one, which it confirms with the user. False if it does not take requests. */
    fun requestPin(): Boolean =
        manager != null && manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(provider, null, null)

    suspend fun refresh() = draw(accounts.first())

    fun draw(accounts: List<Account>) {
        val ids = manager?.getAppWidgetIds(provider) ?: return
        if (ids.isEmpty()) return
        val turns = accounts.turns(now())
        for (id in ids) manager.updateAppWidget(id, views(turns, manager.getAppWidgetOptions(id)))
    }

    /** One drawing for each size the widget can have: it changes when the phone is turned on its side. */
    private fun views(turns: Turns, options: Bundle): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            if (!sizes.isNullOrEmpty()) return RemoteViews(sizes.associateWith { views(turns, it.width.toInt(), it.height.toInt()) })
        }
        fun size(key: String, default: Int) = options.getInt(key).takeIf { it > 0 } ?: default
        return RemoteViews(
            views( // On its side.
                turns,
                size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, DEFAULT_WIDTH),
                size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, DEFAULT_HEIGHT),
            ),
            views( // Upright.
                turns,
                size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_WIDTH),
                size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, DEFAULT_HEIGHT),
            ),
        )
    }

    /** [width] and [height] in dp. */
    internal fun views(turns: Turns, width: Int, height: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget)
        views.setOnClickPendingIntent(android.R.id.background, openTimer(context))
        val lines = ((height - 2 * MIN_PADDING) / LINE_HEIGHT - 1).coerceAtLeast(0) // Besides the header.
        val vertical = ((height - (lines + 1) * LINE_HEIGHT) / 2).coerceIn(0, PADDING)
        views.setViewPadding(android.R.id.background, PADDING.px, vertical.px, PADDING.px, vertical.px)

        // Large text needs more width for the same words.
        val room = (width / context.resources.configuration.fontScale.coerceAtLeast(1f)).toInt()
        header(views, turns, room)

        val columns = if (room >= TWO_COLUMNS_FROM) 2 else 1
        val places = lines * columns
        val all = turns.ready.map { it to true } + turns.waiting.map { it to false }
        // When they do not all fit, the last place says how many are missing; with a single line it is not worth it.
        val shown = if (all.size > places && lines > 1) places - 1 else places
        val cells = all.take(shown).map { (account, isReady) -> cell(account, isReady, hasRoomForName = room >= NAMES_FROM) }.toMutableList()
        if (cells.size < all.size && lines > 1) cells += more(all.size - cells.size)

        views.removeAllViews(R.id.widget_lines) // The home screen may be drawing over what it already has.
        for (line in cells.chunked(columns)) {
            val lineViews = RemoteViews(context.packageName, R.layout.widget_line)
            lineViews.removeAllViews(R.id.widget_line)
            for (cell in line) lineViews.addView(R.id.widget_line, cell)
            repeat(columns - line.size) { lineViews.addView(R.id.widget_line, RemoteViews(context.packageName, R.layout.widget_more)) }
            views.addView(R.id.widget_lines, lineViews)
        }
        return views
    }

    private fun header(views: RemoteViews, turns: Turns, room: Int) {
        val ready = turns.ready.size
        views.setViewVisibility(R.id.widget_count, if (ready > 0) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.widget_count, ready.toString())
        views.setTextViewText(
            R.id.widget_title,
            when {
                ready == 0 -> context.getString(if (turns.waiting.isEmpty()) R.string.widget_empty else R.string.widget_none_ready)
                turns.waiting.isEmpty() && ready > 1 -> context.getString(R.string.widget_all_ready)
                else -> context.resources.getQuantityString(R.plurals.widget_ready, ready)
            },
        )
        val next = turns.waiting.firstOrNull()?.readyAt
        views.setViewVisibility(R.id.widget_next_label, if (next != null && room >= NEXT_LABEL_FROM) View.VISIBLE else View.GONE)
        countdown(views, R.id.widget_next, next.takeIf { room >= NEXT_FROM })
    }

    /** Without [hasRoomForName], the coloured block has to be enough to tell which one is waiting. */
    private fun cell(account: Account, isReady: Boolean, hasRoomForName: Boolean) =
        RemoteViews(context.packageName, R.layout.widget_account).apply {
            val color = Palette.account(account.color)
            setInt(R.id.widget_account, "setBackgroundResource", if (isReady) R.drawable.widget_account_ready else 0)
            setInt(R.id.widget_account_block, "setColorFilter", lerp(Palette.Hull, color, 0.3f).toArgb())
            setTextViewText(R.id.widget_account_monogram, monogram(account.name))
            setTextColor(R.id.widget_account_monogram, color.toArgb())
            setTextViewText(R.id.widget_account_name, account.name.takeIf { isReady || hasRoomForName })
            setTextColor(R.id.widget_account_name, context.getColor(if (isReady) R.color.widget_text else R.color.widget_text_quiet))
            setViewVisibility(R.id.widget_account_ready, if (isReady) View.VISIBLE else View.GONE)
            countdown(this, R.id.widget_account_countdown, account.readyAt.takeIf { !isReady })
        }

    private fun more(count: Int) = RemoteViews(context.packageName, R.layout.widget_more).apply {
        setTextViewText(R.id.widget_more, context.resources.getQuantityString(R.plurals.widget_more, count, count))
    }

    /** Counts down to [time], or is not there when it is null. */
    private fun countdown(views: RemoteViews, id: Int, time: Long?) {
        views.setViewVisibility(id, if (time == null) View.GONE else View.VISIBLE)
        views.setChronometerCountDown(id, true)
        views.setChronometer(id, SystemClock.elapsedRealtime() + ((time ?: now()) - now()), null, time != null)
    }

    private val Int.px: Int get() = (this * context.resources.displayMetrics.density).toInt()

    private companion object {
        /** The size it is added with, if the home screen does not tell. */
        const val DEFAULT_WIDTH = 250
        const val DEFAULT_HEIGHT = 110

        // As in the layouts.
        const val PADDING = 12
        const val MIN_PADDING = 6
        const val LINE_HEIGHT = 34

        // The widths that have room for each thing.
        const val NAMES_FROM = 185
        const val NEXT_FROM = 215
        const val NEXT_LABEL_FROM = 270
        const val TWO_COLUMNS_FROM = 310
    }
}
