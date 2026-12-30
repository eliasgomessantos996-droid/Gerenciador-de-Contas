package com.gerenciadordecontas.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.IdRes
import androidx.core.os.BundleCompat

/** The size a widget is added with, in dp, if the home screen does not tell. */
private const val DEFAULT_WIDTH = 250
private const val DEFAULT_HEIGHT = 110

/** Asks the home screen to add a widget. False if it does not take requests. */
internal fun AppWidgetManager?.requestPin(provider: ComponentName): Boolean =
    this != null && isRequestPinAppWidgetSupported && requestPinAppWidget(provider, null, null)

/** [draw]s it for each size it can have, in dp: it changes when the phone is turned on its side. */
internal fun forEachSize(options: Bundle, draw: (width: Int, height: Int) -> RemoteViews): RemoteViews {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        if (!sizes.isNullOrEmpty()) return RemoteViews(sizes.associateWith { draw(it.width.toInt(), it.height.toInt()) })
    }
    fun size(key: String, default: Int) = options.getInt(key).takeIf { it > 0 } ?: default
    return RemoteViews(
        draw( // On its side.
            size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, DEFAULT_WIDTH),
            size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, DEFAULT_HEIGHT),
        ),
        draw( // Upright.
            size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, DEFAULT_WIDTH),
            size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, DEFAULT_HEIGHT),
        ),
    )
}

/** Counts down to [time], or is not there when it is null. It runs by itself wherever it is. */
internal fun RemoteViews.setCountdown(@IdRes id: Int, time: Long?, now: Long) {
    setViewVisibility(id, if (time == null) View.GONE else View.VISIBLE)
    setChronometerCountDown(id, true)
    setChronometer(id, SystemClock.elapsedRealtime() + ((time ?: now) - now), null, time != null)
}
