package com.gerenciadordecontas.domain

import java.time.YearMonth

/**
 * How often each fruit shows up in the shop, counted in the history kept by the Blox Fruits Wiki (Module:Stock
 * History): 1,873 changes of the shop from 28 December 2025 to 28 December 2026. The game does not publish the odds.
 */
object ShopOdds {

    sealed interface Odds {
        /** Rocket and Spin, which the shop never lacks. */
        data object Always : Odds

        /** Mutations, which the shop does not sell. */
        data object NotSold : Odds

        /** Seen [times] times in the [changes] recorded since the month of [since]. */
        data class Seen(val times: Int, val changes: Int, val since: YearMonth) : Odds {
            /** Null when it was seen too few times for the number to mean anything. */
            val share: Double? get() = if (times < MIN_TIMES) null else times.toDouble() / changes

            /** On average, how long passes between one time and the next. */
            val everyMs: Long? get() = share?.let { (Shop.NORMAL.cycleMs / it).toLong() }
        }
    }

    private const val MIN_TIMES = 8
    private const val CHANGES = 1_873
    private val start = YearMonth.of(2025, 12)

    private val seen = mapOf(
        "blade" to 665, "flame" to 570, "smoke" to 472, "light" to 389, "spring" to 386, "bomb" to 316, "dark" to 300,
        "ice" to 287, "sand" to 286, "rubber" to 266, "spike" to 255, "eagle" to 212, "magma" to 182, "creation" to 162,
        "diamond" to 162, "ghost" to 136, "quake" to 110, "love" to 103, "buddha" to 101, "spider" to 80, "portal" to 59,
        "phoenix" to 55, "sound" to 48, "pain" to 44, "gravity" to 36, "t_rex" to 30, "blizzard" to 28, "mammoth" to 28,
        "dough" to 27, "shadow" to 23, "venom" to 20, "spirit" to 16, "gas" to 13, "yeti" to 11, "tiger" to 8,
        "kitsune" to 8, "magnet" to 0,
    ).mapValues { (_, times) -> Odds.Seen(times, CHANGES, start) }

    /** These were away from the shop for months, so only what came after their return counts. */
    private val returned = Odds.Seen(1, 116, YearMonth.of(2026, 12)).let { dragon ->
        mapOf(
            "lightning" to Odds.Seen(10, 916, YearMonth.of(2026, 6)),
            "control" to Odds.Seen(4, 765, YearMonth.of(2026, 8)),
            "dragon_east" to dragon,
            "dragon_west" to dragon,
        )
    }

    fun of(fruit: Fruit): Odds = when {
        fruit.id == "rocket" || fruit.id == "spin" -> Odds.Always
        fruit.mutationOf != null -> Odds.NotSold
        else -> returned[fruit.id] ?: seen.getValue(fruit.id)
    }
}
