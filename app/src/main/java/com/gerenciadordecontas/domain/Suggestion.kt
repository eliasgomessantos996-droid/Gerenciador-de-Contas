package com.gerenciadordecontas.domain

import androidx.compose.runtime.Immutable
import kotlin.math.abs

/** The best that one [account] can give in a trade, using only what it has stored. */
@Immutable
data class Suggestion(val account: Account, val items: List<TradeItem>, val result: TradeResult) {

    /** From the best to the worst. */
    enum class Reach {
        /** Worth what the other side is asking for. */
        ENOUGH,

        /** Worth it for the players, but the difference in price is more than the game accepts. */
        REFUSED,

        /** Everything the account can put in a trade is still worth less. */
        SHORT,
    }

    val reach: Reach = when {
        result.verdict == TradeResult.Verdict.GOOD -> Reach.SHORT
        (result.gameRule as? TradeResult.GameRule.Gap)?.isRefused == true -> Reach.REFUSED
        else -> Reach.ENOUGH
    }

    /** How much is missing, or how much it goes over when negative. */
    val lacking: Long get() = result.gain
}

/**
 * What to give for [theirs], one suggestion for each account that has something to offer, the best first. A trade is made
 * from inside one account, so fruits of different accounts are never put together.
 */
fun suggestionsFor(theirs: List<TradeItem>, accounts: List<Account>, marks: Map<String, FruitMark>): List<Suggestion> {
    val wanted = worthOf(theirs, marks)
    if (wanted.isEmpty || wanted.missing.isNotEmpty()) return emptyList()
    val hasPermanent = theirs.any { it.permanent }
    return accounts
        .mapNotNull { account ->
            val offers = account.fruits.mapNotNull { (fruit, quantity) ->
                val value = marks[fruit.id]?.value
                // Giving a fruit to get the same one makes no sense.
                if (value == null || TradeItem(fruit) in theirs) null else Offer(fruit, value, quantity.coerceAtMost(Trade.MAX_ITEMS))
            }
            val items = BestOffer(offers, wanted, knowsPrices = !hasPermanent && wanted.unpriced.isEmpty()).find() ?: return@mapNotNull null
            Suggestion(account, items, TradeResult(Trade(mine = items, theirs = theirs), marks))
        }
        .sortedWith(compareBy<Suggestion> { it.reach }.thenBy { abs(it.lacking) })
}

private class Offer(val fruit: Fruit, val value: Long, val quantity: Int)

/** Tries every way to fill the four places of a trade with the [offers], which are never too many: an account has a few dozen fruits. */
private class BestOffer(private val offers: List<Offer>, private val wanted: Worth, private val knowsPrices: Boolean) {

    private val counts = IntArray(offers.size)
    private var best: IntArray? = null
    private var bestReach = Suggestion.Reach.SHORT
    private var bestDistance = Long.MAX_VALUE
    private var bestSize = 0

    fun find(): List<TradeItem>? {
        fill(from = 0, size = 0, value = 0, beli = 0, isPriced = true)
        return best?.flatMapIndexed { index, count -> List(count) { TradeItem(offers[index].fruit) } }
            ?.sortedWith(compareBy(RarestFirst) { it.fruit })
    }

    private fun fill(from: Int, size: Int, value: Long, beli: Long, isPriced: Boolean) {
        if (size > 0) compare(size, value, beli, isPriced)
        if (size == Trade.MAX_ITEMS) return
        for (index in from until offers.size) {
            val offer = offers[index]
            if (counts[index] == offer.quantity) continue
            counts[index]++
            fill(index, size + 1, value + offer.value, beli + (offer.fruit.beli ?: 0), isPriced && offer.fruit.beli != null)
            counts[index]--
        }
    }

    private fun compare(size: Int, value: Long, beli: Long, isPriced: Boolean) {
        val reach = when {
            wanted.value - value > value * TradeResult.FAIR_SHARE -> Suggestion.Reach.SHORT
            knowsPrices && isPriced && TradeResult.lackingBeli(beli, wanted.beli) > 0 -> Suggestion.Reach.REFUSED
            else -> Suggestion.Reach.ENOUGH
        }
        val distance = abs(wanted.value - value)
        val isBetter = when {
            best == null -> true
            reach != bestReach -> reach < bestReach
            distance != bestDistance -> distance < bestDistance
            else -> size < bestSize
        }
        if (isBetter) {
            best = counts.copyOf()
            bestReach = reach
            bestDistance = distance
            bestSize = size
        }
    }
}
