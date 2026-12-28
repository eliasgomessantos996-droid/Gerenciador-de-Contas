package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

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
)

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
