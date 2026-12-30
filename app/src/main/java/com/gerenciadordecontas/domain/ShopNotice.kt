package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable

/** Which fruits are worth a notice when a shop changes. Those the user is looking for always are. */
enum class NoticeLevel(private val from: Rarity?) {
    EVERYTHING(Rarity.COMMON),
    LEGENDARY(Rarity.LEGENDARY),
    MYTHICAL(Rarity.MYTHICAL),
    WISHED(null);

    fun covers(fruit: Fruit, wishes: Collection<Fruit>): Boolean = fruit in wishes || from != null && fruit.rarity >= from
}

/** How the user wants to follow the shops with the app closed. */
@Immutable
data class ShopNoticeOptions(
    val level: NoticeLevel = NoticeLevel.WISHED,
    /** Another notice, a little before a fruit the user is looking for leaves the shop. */
    val lastCall: Boolean = false,
    /** What the shops have stays in the notification bar, to be seen from inside the game. */
    val pinned: Boolean = false,
) {
    /** Who is looking for nothing hears about everything. */
    fun levelFor(wishes: Collection<Fruit>): NoticeLevel =
        if (level == NoticeLevel.WISHED && wishes.isEmpty()) NoticeLevel.EVERYTHING else level
}
