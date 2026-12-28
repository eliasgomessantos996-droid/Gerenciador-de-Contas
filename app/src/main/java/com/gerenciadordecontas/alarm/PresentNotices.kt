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
import com.gerenciadordecontas.domain.Presents
import java.util.Date
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Calls the user to the North Pole, with the app closed, in time for the next Christmas present. */
class PresentNotices(private val context: Context, private val now: () -> Long = System::currentTimeMillis) {

    private val alarms = context.getSystemService<AlarmManager>()!!
    private val notifications = NotificationManagerCompat.from(context)
    private val saved = context.getSharedPreferences("natal", Context.MODE_PRIVATE)

    private val mutableChoice = MutableStateFlow(
        Presents.Choice(
            slots = saved.getStringSet(SLOTS, null).orEmpty().mapNotNullTo(mutableSetOf()) { it.toIntOrNull() }.toSet(),
            shift = saved.getInt(SHIFT, 0),
        ),
    )

    /** Silent until the user chooses when. */
    val choice: StateFlow<Presents.Choice> = mutableChoice.asStateFlow()

    fun choose(choice: Presents.Choice) {
        mutableChoice.value = choice
        saved.edit {
            putStringSet(SLOTS, choice.slots.mapTo(mutableSetOf()) { it.toString() })
            putInt(SHIFT, choice.shift)
        }
        schedule()
    }

    /** (Re)sets the alarm. There is only one, always for the next chosen present. */
    fun schedule(after: Long = now()) {
        val next = next(after + Presents.NOTICE_MS)
        if (next == null) alarms.cancel(alarm(0)) else alarms.wakeAt(next - Presents.NOTICE_MS, alarm(next))
    }

    /** The alarm of the present that falls at [time] went off. */
    fun deliver(time: Long) {
        if (next(time - 1) == time) show(time)
        schedule(after = maxOf(time - Presents.NOTICE_MS, now()))
    }

    private fun next(after: Long): Long? = Presents.next(after, choice.value.shift, choice.value.slots)?.time

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun show(time: Long) {
        val remaining = time - now()
        if (remaining <= 0 || !notifications.areNotificationsEnabled()) return
        val minutes = ((remaining + 59_999) / 60_000).toInt()
        val clock = DateFormat.getTimeFormat(context).format(Date(time))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_gift)
            .setColor(ContextCompat.getColor(context, R.color.notification_present))
            .setContentTitle(context.resources.getQuantityString(R.plurals.present_notice_title, minutes, minutes))
            .setContentText(context.getString(R.string.present_notice_text, clock))
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.present_notice_details, clock)))
            .setWhen(time)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openTimer(context))
            .setAutoCancel(true)
            .setTimeoutAfter(remaining)
            .build()
        notifications.notify(TAG, 0, notification)
    }

    private fun alarm(time: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, PresentReceiver::class.java).putExtra(PresentReceiver.TIME, time),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "natal"

        private const val TAG = "natal"
        private const val SLOTS = "avisos"
        private const val SHIFT = "ajuste"
    }
}
