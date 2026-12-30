package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Shop.MIRAGE
import com.gerenciadordecontas.domain.Shop.NORMAL
import com.gerenciadordecontas.shopPast
import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopChancesTest {

    private fun fruit(id: String) = FruitCatalog.find(id)!!
    private fun fruits(vararg ids: String) = ids.map(::fruit)

    private val hour = 3_600_000L
    private val day = 24 * hour
    private val start = 100_000 * NORMAL.cycleMs

    /** 1,800 changes of the normal shop, 300 days, in which each fruit comes every so many of them. Lightning only comes in the second half. */
    private val sales = List(1_800) { index ->
        val fruits = mapOf("blade" to 3, "light" to 4, "dough" to 60, "kitsune" to 200, "tiger" to 300).filterValues { index % it == 0 }.keys +
            setOf("lightning").filter { index >= 900 && index % 60 == 0 }
        Sale(NORMAL, start + index * NORMAL.cycleMs, fruits.map(::fruit).sortedWith(RarestFirst))
    }

    /** The site only watched the last 1,200 of them, and 2,400 of the island. */
    private val seen = mapOf(
        "blade" to (400 to 1_200), "light" to (300 to 800), "dough" to (20 to 80), "kitsune" to (6 to 24), "tiger" to (4 to 7), "lightning" to (15 to 36),
    ).mapValues { (_, times) -> Seen(until = null, mapOf(NORMAL to times.first, MIRAGE to times.second)) }

    private val chances = ShopChances(ShopHistory(sales), seen)

    @Test
    fun `it counts how often each fruit came to the normal shop`() {
        assertEquals(Count(600, 1_800, since = start), chances.count(fruit("blade"), NORMAL))
        assertEquals(1 / 3.0, chances.count(fruit("blade"), NORMAL)!!.share!!, 1e-9)
        assertEquals(12 * hour, chances.everyMs(fruit("blade"), NORMAL))
        assertEquals(Count(0, 1_800, since = start), chances.count(fruit("venom"), NORMAL))
        for (id in listOf("rocket", "spin", "werewolf")) assertNull(id, chances.count(fruit(id), NORMAL))
    }

    @Test
    fun `it finds out how many changes the site has watched`() {
        assertEquals(Count(1_200, 2_400, since = null), chances.count(fruit("blade"), MIRAGE))
        assertEquals(0.01, chances.count(fruit("kitsune"), MIRAGE)!!.share!!, 1e-9)
        assertEquals("every 100 changes of 2 hours", 200 * hour, chances.everyMs(fruit("kitsune"), MIRAGE))
        assertEquals("the site does not know it", 0, chances.count(fruit("dragon_east"), MIRAGE)!!.times)
    }

    @Test
    fun `it adds up the chances of both shops`() {
        assertEquals(1 - Math.pow(1 - 9 / 1_800.0, 6.0) * Math.pow(0.99, 12.0), chances.within(fruit("kitsune"), day)!!, 1e-9)
        assertEquals(1 - Math.pow(0.99, 12.0), chances.within(fruit("kitsune"), day, listOf(MIRAGE))!!, 1e-9)
        assertTrue(chances.within(fruit("blade"), day)!! > 0.999)
    }

    @Test
    fun `a fruit that was away counts since it came back`() {
        val back = sales[900].at
        assertEquals(Count(15, 900, since = back, isBack = true), chances.count(fruit("lightning"), NORMAL))
        assertEquals("the site was already watching before that", Count(36, 1_800, since = null, isBack = true), chances.count(fruit("lightning"), MIRAGE))

        val tooFew = sales.map { sale -> sale.copy(fruits = sale.fruits.filter { it.id != "lightning" || sale.at > sales[1_500].at }) }
        assertEquals("4 times say nothing", Count(4, 1_800, since = start), ShopChances(ShopHistory(tooFew)).count(fruit("lightning"), NORMAL))
    }

    @Test
    fun `a few times are not enough for a chance`() {
        assertEquals(6, chances.count(fruit("tiger"), NORMAL)!!.times)
        assertNull(chances.count(fruit("tiger"), NORMAL)!!.share)
        assertNull(chances.everyMs(fruit("tiger"), MIRAGE))
        assertNull(chances.within(fruit("tiger"), day))
        assertNull(chances.within(fruit("rocket"), day))
    }

    @Test
    fun `without the site it only knows the island after watching it for some weeks`() {
        assertNull(ShopChances(ShopHistory(sales)).count(fruit("blade"), MIRAGE))
        assertNull(ShopChances(ShopHistory(sales)).shareAsGood(MIRAGE, fruits("blade")))

        fun island(changes: Int) = List(changes) { Sale(MIRAGE, start + it * MIRAGE.cycleMs, if (it % 5 == 0) fruits("light") else fruits("blade")) }
        assertNull(ShopChances(ShopHistory(island(200))).count(fruit("light"), MIRAGE))
        assertEquals(Count(60, 300, since = start), ShopChances(ShopHistory(island(300))).count(fruit("light"), MIRAGE))
        assertEquals("the site knows better", 800, ShopChances(ShopHistory(sales + island(300)), seen).count(fruit("light"), MIRAGE)!!.times)
    }

    @Test
    fun `what nobody saw whole does not count`() {
        val half = Sale(NORMAL, start + 1_800 * NORMAL.cycleMs, fruits("kitsune"), isComplete = false)
        assertEquals(Count(9, 1_800, since = start), ShopChances(ShopHistory(sales + half)).count(fruit("kitsune"), NORMAL))
    }

    @Test
    fun `it notices when a fruit was taken out of the shops`() {
        val now = start + 400 * day
        assertTrue("it comes every other day", chances.isGone(fruit("dough"), now - 30 * day, now))
        assertFalse(chances.isGone(fruit("dough"), now - 3 * day, now))
        assertFalse("rare, but not gone", chances.isGone(fruit("kitsune"), now - 30 * day, now))
        assertFalse("nobody knows", chances.isGone(fruit("tiger"), now - 300 * day, now))
    }

    @Test
    fun `there is no chance for a fruit that is gone, until it comes back`() {
        val now = Instant.parse("2026-12-28T17:20:00Z").toEpochMilli()
        val past = shopPast(now, weeks = 0)
        assertTrue(past.isGone(fruit("venom"), now))
        assertNull(past.chance(fruit("venom"), day, now))
        assertFalse("then it was still coming", past.isGone(fruit("venom"), now - 56 * day))
        assertFalse(past.isGone(fruit("dough"), now))
        assertEquals(past.chances.within(fruit("dough"), day), past.chance(fruit("dough"), day, now))
        assertFalse("it never came", past.isGone(fruit("dragon_west"), now))
    }

    @Test
    fun `it says how often a shop is as good as this`() {
        // Kitsune is the best that came, and tiger and dough are the next ones.
        assertEquals(9 / 1_800.0, chances.shareAsGood(NORMAL, fruits("kitsune", "blade"))!!, 1e-9)
        assertEquals(1 - (1 - 9 / 1_800.0) * (1 - 6 / 1_800.0) * (1 - 30 / 1_800.0), chances.shareAsGood(NORMAL, fruits("dough"))!!, 1e-9)
        assertEquals(24 / 2_400.0, chances.shareAsGood(MIRAGE, fruits("kitsune"))!!, 1e-9)
        assertEquals("never seen before", 0.0, chances.shareAsGood(NORMAL, fruits("dragon_east"))!!, 1e-9)
        assertNull(chances.shareAsGood(NORMAL, emptyList()))
    }

    @Test
    fun `the grades tell a good shop from an ordinary one`() {
        val real = ShopChances(ShopHistory(parsePastSales(File("src/main/res/raw/stock_history.txt").readLines().asSequence())))
        fun grade(vararg ids: String) = StockGrade.of(real.shareAsGood(NORMAL, fruits(*ids))!!)

        assertEquals(StockGrade.COMMON, grade("blade", "smoke"))
        assertEquals(StockGrade.COMMON, grade("light", "blade"))
        assertEquals(StockGrade.GOOD, grade("quake", "smoke"))
        assertEquals(StockGrade.GREAT, grade("dough", "blade"))
        assertEquals(StockGrade.RARE, grade("venom"))
        assertEquals(StockGrade.EXTREMELY_RARE, grade("kitsune", "blade"))
    }

    @Test
    fun `the real history knows which fruit was away`() {
        val real = ShopChances(ShopHistory(parsePastSales(File("src/main/res/raw/stock_history.txt").readLines().asSequence())))
        val back = FruitCatalog.rotating.filter { real.count(it, NORMAL)!!.isBack }
        assertEquals(listOf("lightning"), back.map { it.id })
        assertTrue(real.count(fruit("lightning"), NORMAL)!!.since!! in Instant.parse("2026-06-01T00:00:00Z").toEpochMilli()..Instant.parse("2026-07-01T00:00:00Z").toEpochMilli())
        assertEquals("every fruit of the shop is there", FruitCatalog.sold.size - 2, FruitCatalog.rotating.size)
    }
}
