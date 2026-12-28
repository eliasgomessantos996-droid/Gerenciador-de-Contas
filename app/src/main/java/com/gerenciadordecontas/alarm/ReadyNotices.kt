package com.gerenciadordecontas.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.gerenciadordecontas.R
import com.gerenciadordecontas.ui.spin.SpinDoneActivity

/** Tells the user, with the app closed, that an account can roll again. */
interface ReadyNotices {
    /** Wakes the app at [readyAt] to give the notice of this account. Replaces a previous alarm. */
    fun schedule(accountId: Long, readyAt: Long)

    fun show(accountId: Long, name: String, readyAt: Long)

    /** Removes the alarm and the notifications of the account, if there are any. */
    fun clear(accountId: Long)
}

class SystemReadyNotices(private val context: Context, private val spin: SpinNotice) : ReadyNotices {

    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)

    override fun schedule(accountId: Long, readyAt: Long) {
        alarms.wakeAt(readyAt, broadcast(CooldownReceiver.ACTION_READY, accountId))
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    override fun show(accountId: Long, name: String, readyAt: Long) {
        if (!notifications.areNotificationsEnabled()) return
        // With permission for the window over the game, it also asks which fruit came out. Without it, it only marks.
        val done = if (Settings.canDrawOverlays(context)) {
            SpinDoneActivity.open(context, accountId)
        } else {
            broadcast(CooldownReceiver.ACTION_ROLLED, accountId)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(context.getString(R.string.notice_title, name))
            .setContentText(context.getString(R.string.notice_text))
            .setWhen(readyAt)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openTimer(context))
            .setAutoCancel(true)
            .addAction(R.drawable.ic_check, context.getString(R.string.mark_as_done), done)
            .build()
        notifications.notify(accountId.toInt(), notification)
    }

    override fun clear(accountId: Long) {
        alarms.cancel(broadcast(CooldownReceiver.ACTION_READY, accountId))
        notifications.cancel(accountId.toInt())
        spin.stop(accountId)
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
    }
}
