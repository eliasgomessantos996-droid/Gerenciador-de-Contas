package com.gerenciadordecontas.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gerenciadordecontas.App
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.wishedInShop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The end of an account's 2 hours, and the "Marcar como feito" button of its notification. */
class CooldownReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        when (intent.action) {
            ACTION_READY -> app.repository.deliverNotices()
            ACTION_ROLLED -> intent.data?.schemeSpecificPart?.toLongOrNull()?.let { app.repository.markRolled(it) }
        }
        app.widgets.refresh()
    }

    companion object {
        const val ACTION_READY = "com.gerenciadordecontas.READY"
        const val ACTION_ROLLED = "com.gerenciadordecontas.ROLLED"
        const val SCHEME = "conta"
    }
}

/** One of the shops has just changed. */
class ShopReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        app.shop.deliver(
            shop = Shop.entries[intent.getIntExtra(SHOP, 0)],
            change = intent.getLongExtra(CHANGE, System.currentTimeMillis()),
            wishes = app.marks.marks.first().wishedInShop(),
            isSecondTry = intent.getBooleanExtra(SECOND_TRY, false),
        )
    }

    companion object {
        const val SHOP = "loja"
        const val CHANGE = "troca"
        const val SECOND_TRY = "segunda"
    }
}

/** It is almost time for a Christmas present. */
class PresentReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        app.presents.deliver(time = intent.getLongExtra(TIME, 0))
    }

    companion object {
        const val TIME = "horario"
    }
}

/**
 * Runs when the phone finishes starting, the app is updated or the clock changes. Alarms do not survive a
 * restart, and an account may have become available while the phone was off.
 */
class RescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        app.scheduleGameNotices()
        app.repository.deliverNotices()
        app.widgets.refresh()
    }
}

/** Keeps the process alive until the work is done. */
internal fun BroadcastReceiver.work(context: Context, block: suspend (App) -> Unit) {
    val app = context.applicationContext as App
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    app.scope.launch {
        try {
            block(app)
        } finally {
            pending?.finish()
        }
    }
}
