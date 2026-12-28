package com.gerenciadordecontas.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gerenciadordecontas.App
import com.gerenciadordecontas.data.AccountRepository
import kotlinx.coroutines.launch

/** The end of an account's 2 hours, and the "Marcar como feito" button of its notification. */
class CooldownReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { repository ->
        when (intent.action) {
            ACTION_READY -> repository.deliverNotices()
            ACTION_ROLLED -> intent.data?.schemeSpecificPart?.toLongOrNull()?.let { repository.markRolled(it) }
        }
    }

    companion object {
        const val ACTION_READY = "com.gerenciadordecontas.READY"
        const val ACTION_ROLLED = "com.gerenciadordecontas.ROLLED"
        const val SCHEME = "conta"
    }
}

/**
 * Runs when the phone finishes starting, the app is updated or the clock changes. Alarms do not survive a
 * restart, and an account may have become available while the phone was off.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { it.deliverNotices() }
}

/** Keeps the process alive until the database work is done. */
private fun BroadcastReceiver.work(context: Context, block: suspend (AccountRepository) -> Unit) {
    val app = context.applicationContext as App
    val pending = goAsync()
    app.scope.launch {
        try {
            block(app.repository)
        } finally {
            pending.finish()
        }
    }
}
