package com.gerenciadordecontas.domain

import java.time.Instant

/**
 * The free fruits of the 2026 Christmas event: a big present falls at the North Pole of the game and breaks into
 * small ones, one for each player who is there.
 *
 * One falls every 2 hours until 30 December and every 4 hours from then on. The game announced the two intervals,
 * but not the hours of the second: here they are counted from the moment it starts, as it was with the first, and
 * the user can shift them to match the board at the North Pole. Once the event ends nothing of this is shown.
 */
object Presents {

    /** @property slot which present of the day it is, in steps of 2 hours. The first is at 5:00 UTC, 2:00 in Brasília. */
    data class Present(val time: Long, val slot: Int)

    /**
     * @property slots the presents to give notice of.
     * @property shift how many hours later than expected the presents of the second part fall, from 0 to 3.
     */
    data class Choice(val slots: Set<Int> = emptySet(), val shift: Int = 0)

    private const val HOUR_MS = 60 * 60 * 1000L
    private const val SLOT_MS = 2 * HOUR_MS
    private const val SLOTS_PER_DAY = 12

    private val start = Instant.parse("2026-12-27T05:00:00Z").toEpochMilli()

    /** From here on there are 4 hours between one present and the next. */
    val slowdown = Instant.parse("2026-12-30T05:00:00Z").toEpochMilli()
    val end = Instant.parse("2027-01-04T05:00:00Z").toEpochMilli()

    /** How long before the present the notice comes. The trip can take over 2 minutes, and the present is gone in seconds. */
    const val NOTICE_MS = 10 * 60 * 1000L

    val everySlot: Set<Int> = (0 until SLOTS_PER_DAY).toSet()

    private fun all(shift: Int): Sequence<Present> =
        falling(start until slowdown step SLOT_MS) + falling(slowdown until end step 2 * SLOT_MS, delay = shift * HOUR_MS)

    private fun falling(times: LongProgression, delay: Long = 0) = times.asSequence()
        .map { Present(it + delay, ((it - start) / SLOT_MS).mod(SLOTS_PER_DAY)) }
        .filter { it.time < end }

    /** The first present after [now], out of the [slots], or null if there are no more. */
    fun next(now: Long, shift: Int = 0, slots: Set<Int> = everySlot): Present? =
        all(shift).firstOrNull { it.time > now && it.slot in slots }

    /** One day of the part of the event that [present] belongs to, to choose the hours from. */
    fun dayOf(present: Present, shift: Int): List<Present> =
        if (isFirstPart(present)) all(shift).take(SLOTS_PER_DAY).toList() else all(shift).filterNot(::isFirstPart).take(SLOTS_PER_DAY / 2).toList()

    fun isFirstPart(present: Present): Boolean = present.time < slowdown

    /** 0 right after a present, almost 1 just before [next]. */
    fun progress(now: Long, next: Present): Float {
        val interval = if (isFirstPart(next)) SLOT_MS else 2 * SLOT_MS
        return (1f - (next.time - now).toFloat() / interval).coerceIn(0f, 1f)
    }
}
