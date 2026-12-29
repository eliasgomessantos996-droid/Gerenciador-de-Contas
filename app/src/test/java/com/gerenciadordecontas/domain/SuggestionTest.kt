package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Suggestion.Reach
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionTest {

    private fun fruit(id: String) = FruitCatalog.find(id)!!

    private var ids = 0L
    private fun account(name: String, vararg fruits: Pair<String, Int>) = Account(
        id = ++ids,
        name = name,
        hasPassword = false,
        notes = "",
        color = 0,
        readyAt = null,
        fruits = fruits.map { (id, quantity) -> OwnedFruit(fruit(id), quantity) },
    )

    /** In the shop: dough 2.8M, buddha 1.2M, portal 1.9M, light 650K, ice 750K, kitsune 8M, rocket 5K. */
    private val marks = mapOf(
        "kitsune" to FruitMark(value = 200_000_000, permanentValue = 900_000_000),
        "dough" to FruitMark(value = 60_000_000),
        "portal" to FruitMark(value = 30_000_000),
        "buddha" to FruitMark(value = 20_000_000),
        "ice" to FruitMark(value = 5_000_000),
        "light" to FruitMark(value = 1_000_000),
        "rocket" to FruitMark(value = 5_000),
        "spider" to FruitMark(wished = true),
        "pass_fast_boats" to FruitMark(value = 180_000_000),
    )

    private fun wanted(vararg ids: String) = ids.map { TradeItem(Tradable.find(it.removeSuffix("+"))!!, permanent = it.endsWith("+")) }

    private fun suggest(theirs: List<TradeItem>, vararg accounts: Account) = suggestionsFor(theirs, accounts.toList(), marks)

    private fun Suggestion.ids() = items.map { it.what.id }

    @Test
    fun `adds up fruits of the account to reach the value`() {
        val found = suggest(wanted("dough"), account("a", "portal" to 1, "buddha" to 2, "ice" to 3, "light" to 1)).single()
        assertEquals(Reach.ENOUGH, found.reach)
        // 30 + 20 + 5 + 5 = 60, exactly.
        assertEquals(listOf("portal", "buddha", "ice", "ice"), found.ids())
        assertEquals(0L, found.lacking)
    }

    @Test
    fun `a little less is still a fair trade, and fewer fruits win a draw`() {
        val close = suggest(wanted("portal"), account("a", "buddha" to 1, "ice" to 2, "light" to 4)).single()
        assertEquals(listOf("buddha", "ice", "ice"), close.ids())
        val draw = suggest(wanted("dough"), account("a", "buddha" to 3, "portal" to 2)).single()
        assertEquals(listOf("portal", "portal"), draw.ids())
        // 29 for 30 is within the 5% that the app calls fair.
        val less = suggest(wanted("portal"), account("a", "buddha" to 1, "ice" to 1, "light" to 4)).single()
        assertEquals(Reach.SHORT, less.reach)
        assertEquals(3_000_000L, less.lacking)
    }

    @Test
    fun `it never offers more than there is, nor more than four`() {
        val found = suggest(wanted("kitsune"), account("a", "buddha" to 9)).single()
        assertEquals(List(4) { "buddha" }, found.ids())
        assertEquals(Reach.SHORT, found.reach)
        assertEquals(120_000_000L, found.lacking)
        assertEquals(listOf("buddha"), suggest(wanted("dough"), account("a", "buddha" to 1)).single().ids())
    }

    @Test
    fun `it does not mix accounts and shows the best one first`() {
        val short = account("short", "ice" to 1)
        val exact = account("exact", "portal" to 2)
        val over = account("over", "kitsune" to 1)
        val nothing = account("nothing")
        val found = suggest(wanted("dough"), short, nothing, over, exact)
        assertEquals(listOf("exact", "over", "short"), found.map { it.account.name })
        assertEquals(listOf(Reach.ENOUGH, Reach.REFUSED, Reach.SHORT), found.map { it.reach })
        assertEquals(-140_000_000L, found[1].lacking)
    }

    @Test
    fun `it prefers what the game accepts, even if it is a little farther`() {
        // Three rockets and a dough are worth the same, but the light one costs too little in the shop.
        val prices = marks + ("rocket" to FruitMark(value = 60_000_000)) + ("portal" to FruitMark(value = 62_000_000))
        val found = suggestionsFor(wanted("dough"), listOf(account("a", "rocket" to 1, "portal" to 1)), prices).single()
        assertEquals(listOf("portal"), found.ids())
        assertEquals(Reach.ENOUGH, found.reach)
        // With nothing else to give, it says that the game will refuse.
        val refused = suggestionsFor(wanted("dough"), listOf(account("b", "rocket" to 1)), prices).single()
        assertEquals(Reach.REFUSED, refused.reach)
    }

    @Test
    fun `it finds what to give for a game pass`() {
        val found = suggest(wanted("pass_fast_boats"), account("a", "dough" to 2, "portal" to 2, "ice" to 1)).single()
        assertEquals(listOf("dough", "dough", "portal", "portal"), found.ids())
        assertEquals("the game accepts a larger difference in price", Reach.ENOUGH, found.reach)
        // The most expensive fruit of the shop and one of the cheapest, together with a pass: nobody can say that the game refuses.
        val cheap = suggestionsFor(wanted("pass_fast_boats", "kitsune"), listOf(account("b", "rocket" to 1)), marks + ("rocket" to FruitMark(value = 380_000_000)))
        assertEquals(Reach.ENOUGH, cheap.single().reach)
    }

    @Test
    fun `it leaves out the same fruit, and what has no value`() {
        assertTrue(suggest(wanted("dough"), account("a", "dough" to 2)).isEmpty())
        assertTrue(suggest(wanted("dough"), account("a", "spider" to 2)).isEmpty())
        // But a normal one can go for its permanent version.
        assertEquals(listOf("kitsune"), suggest(wanted("kitsune+"), account("a", "kitsune" to 1)).single().ids())
    }

    @Test
    fun `without the value of what is wanted there is nothing to suggest`() {
        assertTrue(suggest(emptyList(), account("a", "portal" to 1)).isEmpty())
        assertTrue(suggest(wanted("spider"), account("a", "portal" to 1)).isEmpty())
        assertTrue(suggest(wanted("dough", "spider"), account("a", "portal" to 1)).isEmpty())
    }

    /** Compares it with the slowest and simplest way of doing the same. */
    @Test
    fun `no other choice is better, whatever is stored`() {
        val random = Random(20261228)
        val sold = FruitCatalog.all
        repeat(300) { round ->
            val stored = sold.shuffled(random).take(random.nextInt(1, 7)).map { OwnedFruit(it, random.nextInt(1, 6)) }
            val prices = sold.associate { it.id to FruitMark(value = random.nextLong(1, 60) * 1_000_000) }
            val theirs = List(random.nextInt(1, 4)) { TradeItem(sold.random(random)) }
            val account = Account(1, "a", false, "", 0, null, stored)
            val found = suggestionsFor(theirs, listOf(account), prices).singleOrNull()

            val offers = stored.filter { TradeItem(it.fruit) !in theirs }.flatMap { (fruit, quantity) -> List(minOf(quantity, 4)) { TradeItem(fruit) } }
            val every = (1 until (1 shl offers.size)).asSequence()
                .filter { it.countOneBits() <= Trade.MAX_ITEMS }
                .map { bits -> Suggestion(account, offers.filterIndexed { i, _ -> bits and (1 shl i) != 0 }, resultOf(offers, bits, theirs, prices)) }
            val best = every.minWithOrNull(compareBy<Suggestion> { it.reach }.thenBy { abs(it.lacking) }.thenBy { it.items.size })
            assertEquals("round $round", best?.let { Triple(it.reach, abs(it.lacking), it.items.size) }, found?.let { Triple(it.reach, abs(it.lacking), it.items.size) })
        }
    }

    private fun resultOf(offers: List<TradeItem>, bits: Int, theirs: List<TradeItem>, prices: Map<String, FruitMark>) =
        TradeResult(Trade(offers.filterIndexed { i, _ -> bits and (1 shl i) != 0 }, theirs), prices)

    @Test(timeout = 5_000)
    fun `an account with every fruit does not keep anybody waiting`() {
        val everything = account("a", *FruitCatalog.all.map { it.id to 4 }.toTypedArray())
        val prices = FruitCatalog.all.associate { it.id to FruitMark(value = ValueList.table.of(it)?.value ?: 1_000_000) }
        repeat(10) { suggestionsFor(wanted("kitsune"), listOf(everything), prices) }
    }
}
