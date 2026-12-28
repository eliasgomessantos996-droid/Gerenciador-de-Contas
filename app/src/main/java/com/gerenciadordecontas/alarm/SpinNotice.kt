package com.gerenciadordecontas.alarm

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.ui.spin.SpinDoneActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The account in which the user is rolling a fruit right now. Its notification waits in the bar while they are in the
 * game, so that they can mark it as done without leaving it. There is only one, because the game plays one at a time.
 */
class SpinNotice(private val context: Context) {

    private val notifications = NotificationManagerCompat.from(context)
    private val saved = context.getSharedPreferences("giro", Context.MODE_PRIVATE)

    private val mutableAccountId = MutableStateFlow(saved.getLong(ACCOUNT, NONE).takeIf { it != NONE })

    /** Null when there is none. */
    val accountId: StateFlow<Long?> = mutableAccountId.asStateFlow()

    fun start(accountId: Long, name: String) {
        mutableAccountId.value = accountId
        saved.edit { putLong(ACCOUNT, accountId) }
        notifications.cancel(accountId.toInt()) // It said that the account was available, and the user is already there.
        notifications.cancel(TAG, ID) // In case it was another one's turn. This way it appears over the screen again.
        show(accountId, name)
    }

    /** The account was marked as done or changed, or the user gave up. Nothing happens if it is another one's turn. */
    fun stop(accountId: Long) {
        if (!mutableAccountId.compareAndSet(accountId, null)) return
        saved.edit { remove(ACCOUNT) }
        notifications.cancel(TAG, ID)
        notifications.cancel(TAG, SUMMARY)
    }

    /** Puts the notification back if the system has dropped it, for example because the phone restarted. */
    fun restore(accounts: List<Account>) {
        val id = accountId.value ?: return
        val account = accounts.firstOrNull { it.id == id }
        if (account == null) stop(id) else show(id, account.name, silent = true)
    }

    @SuppressLint("MissingPermission") // areNotificationsEnabled() covers the permission.
    private fun show(accountId: Long, name: String, silent: Boolean = false) {
        if (!notifications.areNotificationsEnabled()) return
        val done = SpinDoneActivity.open(context, accountId)
        val giveUp = giveUp(accountId)
        val text = context.getString(R.string.spin_notice_text)
        fun builder() = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_gamepad)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(context.getString(R.string.spin_notice_title, name))
            .setContentText(text)
            // The buttons are hidden while the notification is folded, so a tap on it does the same as the first one.
            .setContentIntent(done)
            .setOngoing(true)
            .setShowWhen(false)
            .setGroup(TAG)
        val notification = builder()
            // The same few words, whole. With more of them the buttons do not fit when the phone is lying down.
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(silent)
            .addAction(R.drawable.ic_check, context.getString(R.string.spin_done), done)
            .addAction(R.drawable.ic_close, context.getString(R.string.cancel), giveUp)
            .setDeleteIntent(giveUp) // Since Android 14 it can be swiped away.
            .build()
        notifications.notify(TAG, ID, notification)
        // Android folds the notifications of an app together, and the buttons of this one would not show. It leaves alone the
        // ones with a group of their own and a summary. The summary itself does not appear, because the group has only one.
        notifications.notify(TAG, SUMMARY, builder().setGroupSummary(true).setSilent(true).build())
    }

    private fun giveUp(accountId: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(CooldownReceiver.ACTION_GAVE_UP, Uri.fromParts(CooldownReceiver.SCHEME, accountId.toString(), null), context, CooldownReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_ID = "giro"

        /** Keeps it apart from the notifications of the accounts, which are numbered. */
        private const val TAG = "giro"
        private const val ID = 0
        private const val SUMMARY = 1

        private const val ACCOUNT = "conta"

        /** The database starts to count at 1. */
        private const val NONE = 0L
    }
}
