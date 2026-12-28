package com.gerenciadordecontas.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.gerenciadordecontas.MainActivity
import com.gerenciadordecontas.R

/** Tells the user, with the app closed, that an account can roll again. */
interface ReadyNotices {
    /** Wakes the app at [readyAt] to give the notice of this account. Replaces a previous alarm. */
    fun schedule(accountId: Long, readyAt: Long)

    fun show(accountId: Long, name: String, readyAt: Long)

    /** Removes both the alarm and the notification, if there are any. */
    fun clear(accountId: Long)
}

class SystemReadyNotices(private val context: Context) : ReadyNotices {

    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)

    override fun schedule(accountId: Long, readyAt: Long) {
        val intent = broadcast(CooldownReceiver.ACTION_READY, accountId)
        // "AllowWhileIdle" also fires while the phone sleeps in a pocket.
        if (canBeExact()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, readyAt, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, readyAt, intent)
        }
    }

    /** Only Android 12 lets the user take this away; from 13 on it is granted with the installation. */
    private fun canBeExact() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    override fun show(accountId: Long, name: String, readyAt: Long) {
        if (!notifications.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            0,
            MainActivity.openTimer(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(context.getString(R.string.notice_title, name))
            .setContentText(context.getString(R.string.notice_text))
            .setWhen(readyAt)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(
                R.drawable.ic_check,
                context.getString(R.string.mark_as_done),
                broadcast(CooldownReceiver.ACTION_ROLLED, accountId),
            )
            .build()
        notifications.notify(accountId.toInt(), notification)
    }

    override fun clear(accountId: Long) {
        alarms.cancel(broadcast(CooldownReceiver.ACTION_READY, accountId))
        notifications.cancel(accountId.toInt())
    }

    /** The account goes in the data, not in an extra: extras do not make two pending intents different. */
    private fun broadcast(action: String, accountId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(action, Uri.fromParts(CooldownReceiver.SCHEME, accountId.toString(), null), context, CooldownReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "conta_disponivel"

        fun createChannel(context: Context) {
            val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.channel_name))
                .setDescription(context.getString(R.string.channel_description))
                .setVibrationEnabled(true)
                .build()
            NotificationManagerCompat.from(context).createNotificationChannel(channel)
        }
    }
}
