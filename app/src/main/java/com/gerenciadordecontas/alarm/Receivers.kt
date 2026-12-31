package com.gerenciadordecontas.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.gerenciadordecontas.App
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.wishedInShop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The end of an account's 2 hours, and the buttons of its notifications that do not open anything. */
class CooldownReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        val id = intent.data?.schemeSpecificPart?.toLongOrNull()
        when (intent.action) {
            ACTION_READY -> app.repository.deliverNotices()
            // Without the account, which is the case of the notification that the settings show as an example, it just goes away.
            ACTION_ROLLED -> if (id != null && app.repository.markRolled(id) == null) app.notices.clear(id)
            ACTION_GAVE_UP -> if (id != null) app.spin.stop(id)
        }
        app.widgets.refresh()
    }

    companion object {
        const val ACTION_READY = "com.gerenciadordecontas.READY"
        const val ACTION_ROLLED = "com.gerenciadordecontas.ROLLED"
        const val ACTION_GAVE_UP = "com.gerenciadordecontas.GAVE_UP"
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
            tries = intent.getIntExtra(TRIES, 0),
            hasTold = intent.getBooleanExtra(TOLD, false),
        )
        app.board.refresh()
    }

    companion object {
        const val SHOP = "loja"
        const val CHANGE = "troca"
        const val TRIES = "tentativas"
        const val TOLD = "avisou"
    }
}

/** A fruit that the user is looking for may be about to leave the shops. */
class LastCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        app.shop.deliverLastCall(change = intent.getLongExtra(CHANGE, 0), wishes = app.marks.marks.first().wishedInShop())
    }

    companion object {
        const val CHANGE = "troca"
    }
}

/** The shops have changed, whether or not the user wants to hear about it. */
class StockReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) = work(context) { app ->
        app.watch.read(tries = intent.getIntExtra(TRIES, 0))
        app.board.refresh()
    }

    companion object {
        const val TRIES = "tentativas"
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
        app.restoreNotices()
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
