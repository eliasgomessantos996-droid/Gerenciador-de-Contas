package com.gerenciadordecontas.data

import com.gerenciadordecontas.Price
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.GamePassCatalog
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.ListedValue.Source
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.valuesPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValuesPageTest {

    private fun parse(page: String) = ValuesPage.parse(page, readAt = 1_000)

    @Test
    fun `finds every fruit and game pass of the app, whatever the site calls it`() {
        val table = parse(valuesPage())!!
        assertEquals((FruitCatalog.all + GamePassCatalog.all).map { it.id }.toSet(), table.normal.keys)
        assertEquals(FruitCatalog.all.filter { it.hasPermanent }.map { it.id }.toSet(), table.permanent.keys)
        assertEquals(1_000L, table.readAt)
    }

    @Test
    fun `reads the value, the demand and the trend of each version`() {
        val table = parse(
            valuesPage(
                prices = mapOf(
                    "venom" to Price(120_000_000, demand = 6, trend = "declining"),
                    "empyrean-kitsune" to Price(8_710_000_000, demand = 8, trend = "recovering"),
                    "galaxy-empyrean-kitsune" to Price(1, demand = 1),
                    "spin" to Price(7_500, demand = 1),
                    "1-fruit-storage" to Price(270_000_000, demand = 10, trend = "overpaid"),
                ),
                permanent = mapOf("venom" to Price(4_200_000_000, demand = 10, trend = "overpaid")),
            ),
        )!!
        assertEquals(ListedValue(120_000_000, Trend.FALLING, Demand.MEDIUM, Source.VULCAN), table.normal["venom"])
        assertEquals(ListedValue(4_200_000_000, Trend.OVERPAID, Demand.HIGH, Source.VULCAN), table.permanent["venom"])
        assertEquals("not the skin", ListedValue(8_710_000_000, Trend.RISING, Demand.HIGH, Source.VULCAN), table.normal["empyrean"])
        assertEquals(ListedValue(7_500, null, Demand.LOW, Source.VULCAN), table.normal["spin"])
        assertEquals(ListedValue(270_000_000, Trend.OVERPAID, Demand.HIGH, Source.VULCAN), table.normal["pass_fruit_storage"])
    }

    @Test
    fun `knows the words and the grades of the site`() {
        fun trend(word: String?) = parse(valuesPage(mapOf("dough" to Price(1, trend = word))))!!.normal.getValue("dough").trend
        val words = mapOf(
            "overpaid" to Trend.OVERPAID, "underpaid" to Trend.UNDERPAID, "rising" to Trend.RISING, "doing-well" to Trend.RISING,
            "recovering" to Trend.RISING, "declining" to Trend.FALLING, "lowering" to Trend.FALLING, "fluctuating" to Trend.UNSTABLE,
            "unstable" to Trend.UNSTABLE, "stable" to null, "some-new-word" to null, null to null,
        )
        for ((word, trend) in words) assertEquals(word, trend, trend(word))

        fun demand(grade: Int?) = parse(valuesPage(mapOf("dough" to Price(1, demand = grade))))!!.normal.getValue("dough").demand
        assertEquals(listOf(Demand.LOW, Demand.LOW, Demand.MEDIUM, Demand.MEDIUM, Demand.HIGH, Demand.HIGH), listOf(1, 4, 5, 7, 8, 10).map(::demand))
        assertEquals(listOf(null, null, null), listOf(null, 0, 11).map(::demand))
    }

    @Test
    fun `without a value, or with one that makes no sense, a fruit is left out`() {
        val table = parse(
            valuesPage(
                prices = mapOf("dough" to Price(null), "ice" to Price(0), "light" to Price(-5), "dark" to Price(Long.MAX_VALUE)),
                permanent = mapOf("dough" to Price(3_000_000_000), "ice" to Price(null)),
            ),
        )!!
        for (id in listOf("dough", "ice", "light", "dark")) assertNull(id, table.normal[id])
        assertEquals(3_000_000_000L, table.permanent["dough"]?.value)
        assertNull(table.permanent["ice"])
        assertNotNull(table.permanent["light"])
    }

    @Test
    fun `a page that changed gives nothing instead of something wrong`() {
        val page = valuesPage()
        assertNull(parse(""))
        assertNull(parse("<html><body>Just a moment...</body></html>"))
        assertNull(parse(page.replace("data-val=", "data-value=")))
        assertNull(parse(page.replace("class=\"vcard", "class=\"card")))
        assertNull(parse(page.replace("/values/", "/item?id=")))
        assertNull("written for people", parse(page.replace("data-val=\"1000000\"", "data-val=\"1M\"")))
        assertNull("cut in the middle", parse(page.take(page.length / 4)))
    }
}
