package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.domain.Shop

/**
 * Reads what the shops have after every change, also with the app closed, so that the history has them all. It gives no
 * notice: that is up to [ShopNotices].
 */
class StockWatch(
    private val context: Context,
    private val stock: StockRepository,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val alarms = context.getSystemService<AlarmManager>()!!

    /** (Re)sets the only alarm: for the next change or, if nobody has read what is on sale now, for a moment from now. */
    fun schedule() = if (isKnown()) waitForTheNext() else set(now() + SOON_MS, tries = 0)

    /** The alarm went off. While nobody knows what is on sale it tries a few more times, and then waits for the next change. */
    suspend fun read(tries: Int) {
        stock.refresh()
        val again = RETRIES_MS.getOrNull(tries)?.let { now() + it }
        if (isKnown() || again == null || again >= nextChange()) waitForTheNext() else set(again, tries + 1)
    }

    private fun isKnown() = stock.state.value.stocks?.isCurrent(now()) == true

    private fun nextChange() = Shop.entries.minOf { it.nextChange(now()) }

    private fun waitForTheNext() = set(nextChange() + DELAY_MS, tries = 0)

    private fun set(time: Long, tries: Int) = alarms.wakeAt(
        time,
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, StockReceiver::class.java).putExtra(StockReceiver.TRIES, tries),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ),
    )

    companion object {
        /** A little after the notices, which leave it with nothing to read. */
        const val DELAY_MS = ShopNotices.DELAY_MS + 15_000L

        /** Gives a phone that has just been turned on the time to find the internet. */
        const val SOON_MS = 60_000L

        /**
         * How long to wait after each attempt that left it without knowing. The site may not have noticed the change yet, or
         * the phone was still connecting after a sleep.
         */
        val RETRIES_MS = listOf(2 * 60_000L, 5 * 60_000L, 20 * 60_000L, 45 * 60_000L)
    }
}
