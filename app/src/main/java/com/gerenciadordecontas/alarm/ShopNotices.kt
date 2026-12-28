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
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.components.FruitImages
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

    /** The alarm of [change] went off. The [wishes] are the fruits to remind the user of, the rarest first. */
    fun deliver(change: Long, wishes: List<Fruit> = emptyList()) {
        if (Shop.position(change) in chosen.value) show(change, wishes)
        schedule(after = maxOf(change, now()))
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun show(change: Long, wishes: List<Fruit>) {
        val next = change + Shop.CYCLE_MS
        val validFor = next - now()
        if (validFor <= 0 || !notifications.areNotificationsEnabled()) return
        val nextTime = context.getString(R.string.shop_notice_text, DateFormat.getTimeFormat(context).format(Date(next)))
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shop)
            .setColor(ContextCompat.getColor(context, R.color.notification_shop))
            .setContentTitle(context.getString(R.string.shop_notice_title))
            .setContentText(nextTime)
            .apply {
                if (wishes.isEmpty()) return@apply
                val question = context.getString(R.string.shop_notice_wishes, either(wishes.map { it.name }))
                setContentText(question)
                setStyle(NotificationCompat.BigTextStyle().bigText("$question\n$nextTime"))
                setLargeIcon(picture(wishes))
            }
            .setWhen(change)
            .setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openTimer(context))
            .setAutoCancel(true)
            .setTimeoutAfter(validFor) // By then the shop has changed again.
            .build()
        notifications.notify(TAG, 0, notification)
    }

    /** "Kitsune, Dough ou Portal". */
    private fun either(names: List<String>): String =
        if (names.size == 1) names.single() else context.getString(R.string.either, names.dropLast(1).joinToString(), names.last())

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
                    val image = FruitImages.load(context.resources, fruit.image).asAndroidBitmap()
                    drawBitmap(image, null, Rect(left, top, left + cell, top + cell), smooth)
                }
            }
        }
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

        /** Side of the picture of the notification, in pixels. */
        private const val PICTURE = 256
    }
}
