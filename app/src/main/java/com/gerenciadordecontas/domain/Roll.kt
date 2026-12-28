package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A turn of the fruit gacha. */
@Immutable
data class Roll(
    val id: Long,
    /** Null when the account no longer exists. */
    val accountId: Long?,
    val at: Long,
    /** Null until the user says what came out. */
    val fruit: Fruit?,
    /** False when the fruit was thrown away. */
    val kept: Boolean,
) {
    fun date(zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
}

/** The rolls of one day, from midnight to midnight on the clock of the phone. */
@Immutable
data class RollDay(val date: LocalDate, val rolls: List<Roll> = emptyList()) {
    val kept: Int = rolls.count { it.fruit != null && it.kept }
    val thrownAway: Int = rolls.count { it.fruit != null && !it.kept }
    val unknown: Int = rolls.count { it.fruit == null }

    /** What the fruits that were stored are worth. */
    fun worth(marks: Map<String, FruitMark>): Worth =
        worthOf(rolls.filter { it.kept }.mapNotNull { it.fruit }.map { TradeItem(it) }, marks)
}

/** Keeps the order of the rolls, which come with the latest first. */
fun List<Roll>.byDay(zone: ZoneId): List<RollDay> = groupBy { it.date(zone) }.map { (date, rolls) -> RollDay(date, rolls) }

/** Everything that came out of the gacha so far. */
@Immutable
data class RollStats(
    val total: Int = 0,
    /** By fruit id. */
    val times: Map<String, Int> = emptyMap(),
) {
    /** Rolls whose fruit was registered, the only ones that say something about luck. */
    val registered: Int = times.values.sum()
}
