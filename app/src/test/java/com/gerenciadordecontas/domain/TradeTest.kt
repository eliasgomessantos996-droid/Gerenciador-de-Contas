package com.gerenciadordecontas.domain

import com.gerenciadordecontas.domain.Trade.Side
import com.gerenciadordecontas.domain.TradeResult.GameRule
import com.gerenciadordecontas.domain.TradeResult.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TradeTest {

    private val marks = mapOf(
        "dough" to FruitMark(value = 30_000_000, permanentValue = 500_000_000),
        "kitsune" to FruitMark(value = 200_000_000),
        "buddha" to FruitMark(value = 10_000_000),
        "light" to FruitMark(value = 1_000_000),
        "ice" to FruitMark(wished = true),
        "pass_dark_blade" to FruitMark(value = 800_000_000),
        "pass_fruit_storage" to FruitMark(value = 270_000_000),
    )

    private fun fruit(id: String) = FruitCatalog.find(id)!!
    private fun item(id: String) = TradeItem(Tradable.find(id.removeSuffix("+"))!!, permanent = id.endsWith("+"))
    private fun trade(mine: String, theirs: String): Trade {
        fun side(ids: String) = ids.split(" ").filter { it.isNotEmpty() }.map(::item)
        return Trade(side(mine), side(theirs))
    }

    private fun result(mine: String, theirs: String) = TradeResult(trade(mine, theirs), marks)

    @Test
    fun `says whether it is worth it, with the difference`() {
        val good = result(mine = "buddha buddha", theirs = "dough")
        assertEquals(Verdict.GOOD, good.verdict)
        assertEquals(10_000_000, good.gain)
        assertEquals(0.5, good.gainShare!!, 1e-9)

        val bad = result(mine = "dough", theirs = "buddha buddha")
        assertEquals(Verdict.BAD, bad.verdict)
        assertEquals(-10_000_000, bad.gain)
        assertEquals(-1.0 / 3, bad.gainShare!!, 1e-9)
    }

    @Test
    fun `a small difference is a fair trade`() {
        assertEquals(Verdict.FAIR, result("dough", "dough").verdict)
        assertEquals("one in thirty", Verdict.FAIR, result("dough", "buddha buddha buddha light").verdict)
        assertEquals("one in ten", Verdict.GOOD, result("buddha", "buddha light").verdict)
    }

    @Test
    fun `there is no verdict while something is missing`() {
        assertNull(result("dough", "").verdict)
        assertNull(result("", "").verdict)
        val missing = result("dough ice", "kitsune+ ice")
        assertNull(missing.verdict)
        assertEquals(listOf(item("ice"), item("kitsune+")), missing.missing)
    }

    @Test
    fun `a permanent fruit has a value of its own`() {
        assertEquals(500_000_000, result("dough+", "dough").mine.value)
        assertEquals(30_000_000, result("dough+", "dough").theirs.value)
    }

    @Test
    fun `the scale leans to the side that is worth more`() {
        assertEquals(0f, result("", "").tilt)
        assertEquals(-1f, result("dough", "").tilt)
        assertEquals(1f, result("", "dough").tilt)
        assertEquals(0.95f, result("buddha", "kitsune").tilt, 0.001f)
        assertEquals(0f, result("dough", "dough").tilt)
    }

    @Test
    fun `adds up the prices of the shop`() {
        val worth = result("dough buddha werewolf", "").mine
        assertEquals(3, worth.items)
        assertEquals(2_800_000L + 1_200_000, worth.beli)
        assertEquals(2_400L + 1_650, worth.robux)
        assertEquals(listOf("werewolf"), worth.unpriced.map { it.id })
    }

    @Test
    fun `a game pass has a value and a price in Robux, but none at the dealer`() {
        val trade = result(mine = "pass_dark_blade", theirs = "kitsune kitsune kitsune kitsune")
        assertEquals(Verdict.FAIR, trade.verdict)
        assertEquals(800_000_000, trade.mine.value)
        assertEquals(1_200, trade.mine.robux)
        assertEquals(0, trade.mine.beli)
        assertEquals("the fruits without a price are something else", emptyList<Fruit>(), trade.mine.unpriced)

        val both = result("pass_fruit_storage pass_fruit_storage dough", "").mine
        assertEquals(570_000_000, both.value)
        assertEquals(2_800_000, both.beli)
        assertEquals(400L + 400 + 2_400, both.robux)
    }

    @Test
    fun `the game refuses when the prices are more than 40 percent apart`() {
        // 1,200,000 and 2,800,000: 57% apart. It takes 60% of the higher one.
        val far = result("buddha", "dough").gameRule as GameRule.Gap
        assertTrue(far.isRefused)
        assertEquals(0.571, far.share, 0.001)
        assertEquals(1_680_000L - 1_200_000, far.lacking)
        assertEquals(Side.MINE, far.side)
        assertEquals(Side.THEIRS, (result("dough", "buddha").gameRule as GameRule.Gap).side)

        val near = result("dough", "buddha buddha").gameRule as GameRule.Gap
        assertFalse(near.isRefused)
        assertEquals(0L, near.lacking)
    }

    @Test
    fun `exactly 40 percent is still accepted`() {
        // Diamond costs 600,000 and Quake 1,000,000.
        val limit = result("diamond", "quake").gameRule as GameRule.Gap
        assertEquals(0.4, limit.share, 1e-9)
        assertFalse(limit.isRefused)
    }

    @Test
    fun `the limit does not apply or cannot be checked with some fruits`() {
        assertNull(result("dough", "").gameRule)
        assertEquals(GameRule.Raised, result("rocket+", "dough").gameRule)
        assertEquals(GameRule.Raised, result("rocket", "pass_dark_blade").gameRule)
        assertEquals(GameRule.Raised, result("rocket pass_dark_blade", "werewolf").gameRule)
        assertEquals(listOf("werewolf"), (result("rocket", "werewolf").gameRule as GameRule.Unknown).fruits.map { it.id })
    }

    @Test
    fun `each side holds four items`() {
        val full = trade("rocket rocket rocket rocket", "")
        assertEquals(full, full.add(Side.MINE, item("ice")))
        val changed = full.remove(Side.MINE, 1).add(Side.MINE, item("ice")).replace(Side.MINE, 0, item("dough+")).add(Side.THEIRS, item("spin"))
        assertEquals(trade("dough+ rocket rocket ice", "spin"), changed)
    }

    @Test
    fun `an account is worth what is stored in it`() {
        val account = Account(
            1, "farm_01", false, "", 0, null,
            fruits = listOf(OwnedFruit(fruit("dough"), 2), OwnedFruit(fruit("ice"), 3)),
        )
        val worth = worthOf(account, marks)
        assertEquals(5, worth.items)
        assertEquals(60_000_000, worth.value)
        assertEquals(listOf(item("ice")), worth.missing)
        assertEquals(2 * 2_800_000L + 3 * 350_000, worth.beli)
    }
}
