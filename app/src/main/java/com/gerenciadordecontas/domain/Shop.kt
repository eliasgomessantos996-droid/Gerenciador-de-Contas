package com.gerenciadordecontas.domain

/**
 * The fruit shop of the game (Blox Fruit Dealer).
 *
 * Its stock changes every 4 hours, at the same moment in every server, so the clock alone tells when the next
 * change is: 0:00, 4:00, 8:00... in UTC, which in Brasília is 1:00, 5:00, 9:00, 13:00, 17:00 and 21:00.
 */
object Shop {

    const val CYCLE_MS = 4 * 60 * 60 * 1000L

    private const val CHANGES_PER_DAY = 6

    /** Every change of the day, by [position]. */
    val everyChange: Set<Int> = (0 until CHANGES_PER_DAY).toSet()

    /** Which change of the day this is. Counted in UTC, so that it stays the same if the user travels. */
    fun position(change: Long): Int = change.floorDiv(CYCLE_MS).mod(CHANGES_PER_DAY)

    /** The first change after [now]. At the very moment of a change, it is the following one. */
    fun nextChange(now: Long): Long = (now.floorDiv(CYCLE_MS) + 1) * CYCLE_MS

    /** The first change after [now] whose position is in [chosen], or null if none is. */
    fun nextChange(now: Long, chosen: Set<Int>): Long? = nextDay(now).firstOrNull { position(it) in chosen }

    /** The changes of the next 24 hours. */
    fun nextDay(now: Long): List<Long> = List(CHANGES_PER_DAY) { nextChange(now) + it * CYCLE_MS }

    /** 0 right after a change, almost 1 just before the next. */
    fun progress(now: Long): Float = now.mod(CYCLE_MS).toFloat() / CYCLE_MS
}
