package com.gerenciadordecontas.domain

/**
 * The two shops of the game that sell fruits. What they have changes at the same moment in every server, so the clock
 * alone tells when the next change is.
 */
enum class Shop(hours: Int) {

    /** The Blox Fruit Dealer: 0:00, 4:00, 8:00... in UTC, which in Brasília is 1:00, 5:00, 9:00, 13:00, 17:00 and 21:00. */
    NORMAL(hours = 4),

    /** The dealer of Mirage Island: every even hour in UTC, which in Brasília is every odd one. */
    MIRAGE(hours = 2);

    val cycleMs: Long = hours * 60 * 60 * 1000L

    /** Every change of the day, by [position]. */
    val everyChange: Set<Int> = (0 until 24 / hours).toSet()

    /** Which change of the day this is. Counted in UTC, so that it stays the same if the user travels. */
    fun position(change: Long): Int = change.floorDiv(cycleMs).mod(everyChange.size)

    /** The change that brought what is on sale at [now]. */
    fun lastChange(now: Long): Long = now.floorDiv(cycleMs) * cycleMs

    /**
     * The change that somebody saw at [time], which can be a little before the hour: the site notices it some seconds
     * early, and the clock of the phone may be a little off.
     */
    fun changeSeenAt(time: Long): Long = lastChange(time + EARLY_MS)

    /** The first change after [now]. At the very moment of a change, it is the following one. */
    fun nextChange(now: Long): Long = lastChange(now) + cycleMs

    /** The first change after [now] whose position is in [chosen], or null if none is. */
    fun nextChange(now: Long, chosen: Set<Int>): Long? = nextDay(now).firstOrNull { position(it) in chosen }

    /** The changes of the next 24 hours. */
    fun nextDay(now: Long): List<Long> = List(everyChange.size) { nextChange(now) + it * cycleMs }

    /** 0 right after a change, almost 1 just before the next. */
    fun progress(now: Long): Float = now.mod(cycleMs).toFloat() / cycleMs

    private companion object {
        const val EARLY_MS = 5 * 60 * 1000L
    }
}
