package com.gerenciadordecontas.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Shop
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tells the user, with the app closed, that the shop has new fruits. Silent until the user chooses when. */
class ShopNotices(private val context: Context, private val now: () -> Long = System::currentTimeMillis) {

    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)
    private val saved = context.getSharedPreferences("loja", Context.MODE_PRIVATE)

    private val mutableChosen = MutableStateFlow(
        saved.getStringSet(CHOSEN, null).orEmpty().mapNotNullTo(mutableSetOf()) { it.toIntOrNull() }.toSet(),
    )

    /** The changes to give notice of, by their [Shop.position]. */
    val chosen: StateFlow<Set<Int>> = mutableChosen.asStateFlow()

    fun choose(changes: Set<Int>) {
        mutableChosen.value = changes
        saved.edit { putStringSet(CHOSEN, changes.mapTo(mutableSetOf()) { it.toString() }) }
        schedule()
    }

    /** (Re)sets the alarm. There is only one, always for the next chosen change. */
    fun schedule(after: Long = now()) {
        val next = Shop.nextChange(after, chosen.value)
        if (next == null) alarms.cancel(alarm(0)) else alarms.wakeAt(next, alarm(next))
    }

    /** The alarm of [change] went off. */
    fun deliver(change: Long) {
        if (Shop.position(change) in chosen.value) show(change)
        schedule(after = maxOf(change, now()))
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun show(change: Long) {
        val next = change + Shop.CYCLE_MS
        val validFor = next - now()
        if (validFor <= 0 || !notifications.areNotificationsEnabled()) return
        val nextTime = DateFormat.getTimeFormat(context).format(Date(next))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shop)
            .setColor(ContextCompat.getColor(context, R.color.notification_shop))
            .setContentTitle(context.getString(R.string.shop_notice_title))
            .setContentText(context.getString(R.string.shop_notice_text, nextTime))
            .setWhen(change)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openTimer(context))
            .setAutoCancel(true)
            .setTimeoutAfter(validFor) // By then the shop has changed again.
            .build()
        notifications.notify(TAG, 0, notification)
    }

    private fun alarm(change: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ShopReceiver::class.java).putExtra(ShopReceiver.CHANGE, change),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "loja"

        /** Keeps it apart from the notifications of the accounts, which are numbered. */
        private const val TAG = "loja"
        private const val CHOSEN = "avisos"
    }
}
