package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import kotlin.math.pow
import kotlin.math.roundToInt

/** A fruit came [times] times in the [changes] of a shop that somebody watched. */
@Immutable
data class Count(
    val times: Int,
    val changes: Int,
    /** The first of the changes. Null when nobody knows. */
    val since: Long?,
    /** The fruit was away from the shops before that, and only what came after its return counts. */
    val isBack: Boolean = false,
) {
    /** How likely it is to come at each change, from 0 to 1. Null when it came too few times for the number to mean anything. */
    val share: Double? get() = if (times < MIN_TIMES) null else times.toDouble() / changes

    companion object {
        const val MIN_TIMES = 8
    }
}

/**
 * How likely each fruit is to come to each shop, judging by the past: what is in the [ShopHistory] and what the site has
 * [Seen]. The game does not publish the odds. Each change is a new draw, whatever came before.
 */
@Immutable
class ShopChances(history: ShopHistory = ShopHistory(), seen: Map<String, Seen> = emptyMap()) {

    /** By the id of the fruit. Empty when too little is known about the shop. */
    private val counts: Map<Shop, Map<String, Count>>

    init {
        val own = Shop.entries.associateWith { shop -> count(shop, history.of(shop)) }
        // The site has watched the island for much longer than this phone.
        counts = own + (Shop.MIRAGE to countSeen(seen, own.getValue(Shop.NORMAL)).ifEmpty { own.getValue(Shop.MIRAGE) })
    }

    private fun count(shop: Shop, sales: List<Sale>): Map<String, Count> {
        val changes = sales.filter { it.isComplete }.sortedBy { it.at }
        if (changes.size * shop.cycleMs < ENOUGH_MS) return emptyMap()
        val times = mutableMapOf<String, Int>()
        val first = mutableMapOf<String, Int>()
        changes.forEachIndexed { index, sale ->
            for (fruit in sale.fruits) {
                times.merge(fruit.id, 1, Int::plus)
                first.putIfAbsent(fruit.id, index)
            }
        }
        return FruitCatalog.rotating.associate { fruit ->
            val all = Count(times[fruit.id] ?: 0, changes.size, changes.first().at)
            val before = first[fruit.id] ?: 0
            val sinceReturn = Count(all.times, all.changes - before, changes[before].at, isBack = true)
            val wasAway = sinceReturn.share?.let { (1 - it).pow(before) < UNLIKELY } == true
            fruit.id to if (wasAway) sinceReturn else all
        }
    }

    /**
     * The site says how many times it saw each fruit, but not in how many changes. The most common fruits of the [normal]
     * shop give that away, because how often they come is well known.
     */
    private fun countSeen(seen: Map<String, Seen>, normal: Map<String, Count>): Map<String, Count> {
        val common = normal.mapNotNull { (id, count) ->
            val times = seen[id]?.times?.get(Shop.NORMAL)
            if (times == null || count.times < COMMON_TIMES) null else times to count.times.toDouble() / count.changes
        }
        if (common.isEmpty()) return emptyMap()
        val watched = (common.sumOf { it.first } / common.sumOf { it.second }).roundToInt()
        if (watched * Shop.NORMAL.cycleMs < ENOUGH_MS) return emptyMap()
        return normal.mapValues { (id, count) ->
            val times = seen[id]?.times?.get(Shop.MIRAGE) ?: 0
            val changes = (if (count.isBack) minOf(watched, count.changes) else watched) * (Shop.NORMAL.cycleMs / Shop.MIRAGE.cycleMs).toInt()
            Count(times, changes.coerceAtLeast(times), since = null, count.isBack)
        }
    }

    /** Null for the fruits that are always or never on sale, and when too little is known about the shop. */
    fun count(fruit: Fruit, shop: Shop): Count? = counts.getValue(shop)[fruit.id]

    /** On average, how long passes between one time and the next. Null when that is not known. */
    fun everyMs(fruit: Fruit, shop: Shop): Long? = count(fruit, shop)?.share?.let { (shop.cycleMs / it).toLong() }

    /**
     * The chance of coming at least once in the next [ms], to any of the [shops] whose odds are known. Null when none is.
     */
    fun within(fruit: Fruit, ms: Long, shops: Collection<Shop> = Shop.entries): Double? {
        val shares = shops.mapNotNull { shop -> count(fruit, shop)?.share?.let { shop to it } }
        return if (shares.isEmpty()) null else 1 - shares.fold(1.0) { none, (shop, share) -> none * (1 - share).pow(ms.toDouble() / shop.cycleMs) }
    }

    /** Whether it has been away for so long that it was probably taken out of the shops, which the game does now and then. */
    fun isGone(fruit: Fruit, lastSeen: Long, now: Long): Boolean = within(fruit, now - lastSeen)?.let { 1 - it < UNLIKELY } == true

    /**
     * How often a change of [shop] brings something as good as the best of the [fruits], or better, from 0 to 1. Null
     * when too little is known about the shop.
     */
    fun shareAsGood(shop: Shop, fruits: List<Fruit>): Double? {
        val best = fruits.minWithOrNull(RarestFirst) ?: return null
        val known = counts.getValue(shop).ifEmpty { return null }
        val asGood = FruitCatalog.rotating.filter { RarestFirst.compare(it, best) <= 0 }.mapNotNull { known[it.id] }
        return 1 - asGood.fold(1.0) { none, count -> none * (1 - count.times.toDouble() / count.changes) }
    }

    private companion object {
        /** What makes a fruit common enough to count by. */
        const val COMMON_TIMES = 200

        /** Less than three weeks of a shop say nothing about it. */
        const val ENOUGH_MS = 21 * 24 * 60 * 60 * 1000L

        /** One absence in a thousand lasts that long by chance. */
        const val UNLIKELY = 0.001
    }
}

/** Everything that the past of the shops can tell. */
@Immutable
class ShopPast(val history: ShopHistory = ShopHistory(), seen: Map<String, Seen> = emptyMap()) {
    val chances = ShopChances(history, seen)
    val records = ShopRecords(history)

    /** Whether the [fruit] was probably taken out of the shops. */
    fun isGone(fruit: Fruit, now: Long): Boolean {
        val until = history.last(fruit).latest?.until ?: return false
        return until <= now && chances.isGone(fruit, until, now)
    }

    /** The chance of coming to one of the shops in the next [ms]. Null for one that does not come any more, or when it is not known. */
    fun chance(fruit: Fruit, ms: Long, now: Long): Double? = if (isGone(fruit, now)) null else chances.within(fruit, ms)
}

/** How good what a shop has is, by how often it gets something like that. */
enum class StockGrade {
    COMMON, GOOD, GREAT, RARE, EXTREMELY_RARE;

    companion object {
        /** [share]: see [ShopChances.shareAsGood]. */
        fun of(share: Double): StockGrade = when {
            share < 0.01 -> EXTREMELY_RARE
            share < 0.05 -> RARE
            share < 0.2 -> GREAT
            share < 0.5 -> GOOD
            else -> COMMON
        }
    }
}
