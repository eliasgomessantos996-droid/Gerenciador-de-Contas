package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/** A fruit or a game pass that somebody puts in a trade. */
@Immutable
data class TradeItem(val what: Tradable, val permanent: Boolean = false) {

    /** Somebody paid Robux for it, which the game takes into account. */
    val isPremium: Boolean get() = permanent || what is GamePass

    fun value(marks: Map<String, FruitMark>): Long? =
        marks[what.id]?.let { if (permanent) it.permanentValue else it.value }
}

/** What a group of fruits and game passes adds up to. What is not known is counted apart, instead of passing for zero. */
@Immutable
data class Worth(
    val items: Int,
    /** Sum of the trade values. */
    val value: Long,
    /** The ones without a trade value, once each. */
    val missing: List<TradeItem>,
    /** Sum of the prices at the dealer. */
    val beli: Long,
    /** Sum of the prices of the permanent versions and of the game passes. */
    val robux: Long,
    /** The fruits that the shop does not sell, once each. */
    val unpriced: List<Fruit>,
) {
    val isEmpty: Boolean get() = items == 0
}

fun worthOf(items: List<TradeItem>, marks: Map<String, FruitMark>) = Worth(
    items = items.size,
    value = items.sumOf { it.value(marks) ?: 0 },
    missing = items.filter { it.value(marks) == null }.distinct(),
    beli = items.sumOf { it.what.beli?.toLong() ?: 0 },
    robux = items.sumOf { it.what.robux?.toLong() ?: 0 },
    unpriced = items.mapNotNull { it.what as? Fruit }.filter { it.beli == null }.distinct(),
)

/** Everything stored in an account. */
fun worthOf(account: Account, marks: Map<String, FruitMark>): Worth = worthOf(account.items(), marks)

/** Everything stored in all the [accounts]. */
fun worthOfAll(accounts: List<Account>, marks: Map<String, FruitMark>): Worth = worthOf(accounts.flatMap { it.items() }, marks)

private fun Account.items() = fruits.flatMap { (fruit, quantity) -> List(quantity) { TradeItem(fruit) } }

@Immutable
data class Trade(val mine: List<TradeItem> = emptyList(), val theirs: List<TradeItem> = emptyList()) {

    enum class Side { MINE, THEIRS }

    val isEmpty: Boolean get() = mine.isEmpty() && theirs.isEmpty()

    operator fun get(side: Side): List<TradeItem> = if (side == Side.MINE) mine else theirs

    private fun with(side: Side, items: List<TradeItem>) = if (side == Side.MINE) copy(mine = items) else copy(theirs = items)

    /** Unchanged when the side is full. */
    fun add(side: Side, item: TradeItem): Trade = if (this[side].size >= MAX_ITEMS) this else with(side, this[side] + item)

    fun replace(side: Side, index: Int, item: TradeItem): Trade =
        with(side, this[side].mapIndexed { i, old -> if (i == index) item else old })

    fun remove(side: Side, index: Int): Trade = with(side, this[side].filterIndexed { i, _ -> i != index })

    companion object {
        /** How many items the game lets each player offer. */
        const val MAX_ITEMS = 4
    }
}

/** Compares what goes with what comes. */
class TradeResult(trade: Trade, marks: Map<String, FruitMark>) {

    enum class Verdict { GOOD, FAIR, BAD }

    val mine: Worth = worthOf(trade.mine, marks)
    val theirs: Worth = worthOf(trade.theirs, marks)

    /** What has no value yet. While there is something, saying who wins would be a guess. */
    val missing: List<TradeItem> = (mine.missing + theirs.missing).distinct()

    /** What the user gains, or loses when negative. */
    val gain: Long = theirs.value - mine.value

    /** [gain] in relation to what the user gives. */
    val gainShare: Double? = if (mine.value == 0L) null else gain.toDouble() / mine.value

    /** Null until both sides have something and all of it has a value. */
    val verdict: Verdict? = if (mine.isEmpty || theirs.isEmpty || missing.isNotEmpty()) {
        null
    } else {
        val share = gainShare ?: 0.0
        when {
            abs(share) <= FAIR_SHARE -> Verdict.FAIR
            share > 0 -> Verdict.GOOD
            else -> Verdict.BAD
        }
    }

    /** From -1, all the weight on the user's side, to 1, all on the other. */
    val tilt: Float = maxOf(mine.value, theirs.value).let { most -> if (most == 0L) 0f else (gain.toDouble() / most).toFloat() }

    /**
     * What the game does with the prices of its own shop, whatever things are worth among players. It is not
     * official: it is what the Blox Fruits Wiki and other guides say.
     */
    val gameRule: GameRule? = when {
        trade.mine.isEmpty() || trade.theirs.isEmpty() -> null
        (trade.mine + trade.theirs).any { it.isPremium } -> GameRule.Raised
        mine.unpriced.isNotEmpty() || theirs.unpriced.isNotEmpty() -> GameRule.Unknown((mine.unpriced + theirs.unpriced).distinct())
        else -> {
            val most = maxOf(mine.beli, theirs.beli)
            GameRule.Gap(
                share = abs(mine.beli - theirs.beli).toDouble() / most,
                lacking = lackingBeli(mine.beli, theirs.beli),
                side = if (mine.beli < theirs.beli) Trade.Side.MINE else Trade.Side.THEIRS,
            )
        }
    }

    sealed interface GameRule {
        /** Difference between the two sides, in relation to the more expensive one. */
        data class Gap(
            val share: Double,
            /** What is missing on the cheaper [side] for the game to accept; 0 when it already does. */
            val lacking: Long,
            val side: Trade.Side,
        ) : GameRule {
            val isRefused: Boolean get() = lacking > 0
        }

        /** With a permanent fruit or a game pass in the trade the limit goes up. */
        data object Raised : GameRule

        /** Some fruit has no price in the shop. */
        data class Unknown(val fruits: List<Fruit>) : GameRule
    }

    companion object {
        /** Up to this difference, neither side is really winning. */
        const val FAIR_SHARE = 0.05

        /** The largest difference in price that the game accepts. */
        const val MAX_GAP_PERCENT = 40

        /** What is missing on the cheaper side for the game to accept a trade between these prices; 0 when it already does. */
        fun lackingBeli(mine: Long, theirs: Long): Long =
            ((maxOf(mine, theirs) * (100 - MAX_GAP_PERCENT) + 99) / 100 - minOf(mine, theirs)).coerceAtLeast(0)
    }
}
