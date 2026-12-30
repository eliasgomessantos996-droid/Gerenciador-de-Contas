package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.gerenciadordecontas.MainActivity
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Presents
import com.gerenciadordecontas.widget.ShopBoard

/** Fires [intent] at [time], also with the app closed and the phone asleep in a pocket. */
internal fun AlarmManager.wakeAt(time: Long, intent: PendingIntent) {
    // Only Android 12 lets the user take exact alarms away; from 13 on they are granted with the installation.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()) {
        setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
    } else {
        setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
    }
}

/** Fires [intent] at [time] or, if nobody is using the phone, as soon as somebody does. */
internal fun AlarmManager.whenAwakeAt(time: Long, intent: PendingIntent) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms()) {
        setExact(AlarmManager.RTC, time, intent)
    } else {
        set(AlarmManager.RTC, time, intent)
    }
}

/** What a tap on a notification about the accounts does. */
internal fun openTimer(context: Context): PendingIntent = open(context, MainActivity.openTimer(context))

/** What a tap on a notification about the shops does. */
internal fun openShop(context: Context): PendingIntent = open(context, MainActivity.openShop(context))

private fun open(context: Context, intent: Intent): PendingIntent =
    PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

/** One channel for each kind of notice, so that the phone's settings can give them different sounds. */
fun createNoticeChannels(context: Context) {
    val account = NotificationChannelCompat.Builder(SystemReadyNotices.CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
        .setName(context.getString(R.string.channel_name))
        .setDescription(context.getString(R.string.channel_description))
        .setVibrationEnabled(true)
        .build()
    // Less insistent: it can come many times a day and nothing is waiting for it.
    val shop = NotificationChannelCompat.Builder(ShopNotices.CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
        .setName(context.getString(R.string.shop_channel_name))
        .setDescription(context.getString(R.string.shop_channel_description))
        .build()
    // Waits at the bottom of the bar for somebody to look at it.
    val pinned = NotificationChannelCompat.Builder(ShopBoard.CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
        .setName(context.getString(R.string.pinned_channel_name))
        .setDescription(context.getString(R.string.pinned_channel_description))
        .setShowBadge(false)
        .build()
    // Appears over the screen when the user asks for it, and stays at the top of the bar. Never makes a sound.
    val spin = NotificationChannelCompat.Builder(SpinNotice.CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
        .setName(context.getString(R.string.spin_channel_name))
        .setDescription(context.getString(R.string.spin_channel_description))
        .setSound(null, null)
        .setVibrationEnabled(false)
        .setShowBadge(false)
        .build()
    val notifications = NotificationManagerCompat.from(context)
    notifications.createNotificationChannelsCompat(listOf(account, spin, shop, pinned))

    if (Presents.next(System.currentTimeMillis()) == null) {
        notifications.deleteNotificationChannel(PresentNotices.CHANNEL_ID) // Christmas is over.
    } else {
        // Insistent, because there are only a few minutes to get there.
        val presents = NotificationChannelCompat.Builder(PresentNotices.CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.getString(R.string.present_channel_name))
            .setDescription(context.getString(R.string.present_channel_description))
            .setVibrationEnabled(true)
            .build()
        notifications.createNotificationChannel(presents)
    }
}
