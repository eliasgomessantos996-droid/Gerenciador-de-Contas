package com.gerenciadordecontas.domain

/**
 * The wait between two rolls at the Blox Fruit Gacha.
 *
 * Only the moment the account becomes available ([readyAt], wall clock) is ever stored. Nothing has to keep
 * running to "count": the time left is worked out from the current time whenever someone looks, so it is
 * right with the app closed, killed or after the phone restarts.
 */
object Cooldown {

    const val DURATION_MS = 2 * 60 * 60 * 1000L

    fun readyAt(rolledAt: Long): Long = rolledAt + DURATION_MS

    /** Never more than the full wait, even if the phone's clock was moved back in the meantime. */
    fun remaining(readyAt: Long?, now: Long): Long =
        if (readyAt == null) 0 else (readyAt - now).coerceIn(0, DURATION_MS)

    fun isReady(readyAt: Long?, now: Long): Boolean = remaining(readyAt, now) == 0L

    /** 0 right after a roll, 1 when the account is available. */
    fun progress(readyAt: Long?, now: Long): Float = 1f - remaining(readyAt, now).toFloat() / DURATION_MS
}

/** `h:mm:ss`, rounding up so that it starts at 2:00:00 and only shows 0:00:00 when it is really over. */
fun formatCountdown(remainingMs: Long): String {
    val seconds = (remainingMs + 999) / 1000
    return "%d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
}
