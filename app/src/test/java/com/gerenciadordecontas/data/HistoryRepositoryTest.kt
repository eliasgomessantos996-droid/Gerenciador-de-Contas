package com.gerenciadordecontas.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Sale
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Seen
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Shop.MIRAGE
import com.gerenciadordecontas.domain.Shop.NORMAL
import com.gerenciadordecontas.domain.ShopHistory
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.Stocks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryRepositoryTest {

    private val database = HistoryDatabase.open(ApplicationProvider.getApplicationContext<TestApp>())

    /** Both shops change at this hour. */
    private val change = 1_000 * NORMAL.cycleMs
    private val hours = 3_600_000L

    private val past = listOf(sale(NORMAL, change - 40 * hours, "dough"), sale(NORMAL, change - 4 * hours, "bomb"))
    private val repository = repository()

    private fun repository() = HistoryRepository(database.history(), loadPast = { past })

    @After
    fun close() = database.close()

    private fun fruits(vararg ids: String) = ids.map { FruitCatalog.find(it)!! }.sortedWith(RarestFirst)
    private fun sale(shop: Shop, at: Long, vararg ids: String) = Sale(shop, at, fruits(*ids))

    /** The site noticed the change of [at] some seconds after the hour. */
    private fun stock(at: Long, vararg ids: String, previous: List<String> = emptyList(), unknown: List<String> = emptyList(), late: Long = 19_000) =
        Stock(at + late, fruits(*ids), fruits(*previous.toTypedArray()), unknown)

    private suspend fun record(vararg shops: Pair<Shop, Stock>, seen: Map<String, Long> = emptyMap(), readAt: Long = change + 60_000) = repository.record(
        Stocks(
            readAt,
            shops = mapOf(*shops).mapValues { (_, stock) -> stock.copy(seenAt = readAt) },
            seen = seen.mapValues { (_, until) -> Seen(until, emptyMap()) },
        ),
    )

    private suspend fun history(): ShopHistory = repository().history.first()

    @Test
    fun `it begins with the past that comes with the app`() = runTest {
        assertEquals(past.sortedByDescending { it.at }, history().of(NORMAL))
        assertTrue(history().of(MIRAGE).isEmpty())
    }

    @Test
    fun `it writes down what each shop has and what it had before`() = runTest {
        record(
            NORMAL to stock(change, "light", "kitsune", previous = listOf("smoke")),
            MIRAGE to stock(change, "blade", previous = listOf("tiger", "ice")),
        )
        // What the phone sees counts more than what others wrote.
        assertEquals(
            listOf(sale(NORMAL, change, "light", "kitsune"), sale(NORMAL, change - 4 * hours, "smoke"), sale(NORMAL, change - 40 * hours, "dough")),
            history().of(NORMAL),
        )
        assertEquals(listOf(sale(MIRAGE, change, "blade"), sale(MIRAGE, change - 2 * hours, "tiger", "ice")), history().of(MIRAGE))
    }

    @Test
    fun `reading the same again changes nothing`() = runTest {
        repeat(3) { record(NORMAL to stock(change, "light", previous = listOf("smoke"), late = -20_000L + it)) }
        assertEquals(listOf(change, change - 4 * hours, change - 40 * hours), history().of(NORMAL).map { it.at })
    }

    @Test
    fun `what a shop brings twice in a row is written down twice`() = runTest {
        record(NORMAL to stock(change, "light"), MIRAGE to stock(change + 2 * hours, "blade"), readAt = change + 3 * hours)
        // The site noticed only the change of the island, so it was working and nothing else was different.
        repeat(2) {
            record(NORMAL to stock(change, "light"), MIRAGE to stock(change + 4 * hours, "bomb"), readAt = change + 4 * hours + 180_000 + it)
        }
        assertEquals(listOf(sale(NORMAL, change + 4 * hours, "light"), sale(NORMAL, change, "light")), history().of(NORMAL).take(2))
    }

    @Test
    fun `what the site goes on showing while it is down is not written down again`() = runTest {
        val old = arrayOf(NORMAL to stock(change, "diamond", "spider"), MIRAGE to stock(change, "flame", "bomb", "blade"))
        for (time in listOf(change, change + 2 * hours, change + 4 * hours, change + 6 * hours)) record(*old, readAt = time + 180_000)
        assertEquals(listOf(change), history().of(MIRAGE).map { it.at })
        assertEquals("nor in the normal shop", change, history().of(NORMAL).first().at)

        // It comes back right when both change, and says that they had until then the last thing that it saw.
        val back = change + 8 * hours
        record(
            NORMAL to stock(back, "light", previous = listOf("spider", "diamond")),
            MIRAGE to stock(back, "kitsune", previous = listOf("blade", "bomb", "flame")),
            readAt = back + 60_000,
        )
        assertEquals("what came in the middle is lost", listOf(back, change), history().of(NORMAL).take(2).map { it.at })
        assertEquals(listOf(back, change), history().of(MIRAGE).map { it.at })
    }

    @Test
    fun `what the phone saw is not replaced by what the site says later`() = runTest {
        record(NORMAL to stock(change - 4 * hours, "light"))
        record(NORMAL to stock(change, "ice", previous = listOf("smoke")))
        assertEquals(sale(NORMAL, change - 4 * hours, "light"), history().of(NORMAL)[1])
    }

    @Test
    fun `when the game changes the shop outside the hours both things were on sale`() = runTest {
        record(MIRAGE to stock(change, "blade"))
        record(MIRAGE to stock(change, "kitsune", "blade", previous = listOf("blade"), late = hours))
        assertEquals("and nobody knows when the previous one was", listOf(sale(MIRAGE, change, "kitsune", "blade")), history().of(MIRAGE))
    }

    @Test
    fun `a fruit that the app does not know keeps its name until it does`() = runTest {
        record(NORMAL to stock(change, "light", unknown = listOf("Phoenix 2", "T-Rex")))
        val sale = history().of(NORMAL).first()
        assertEquals("as if it had come in an update", fruits("light", "t_rex"), sale.fruits)
        assertEquals(listOf("Phoenix 2"), sale.unknown)
    }

    @Test
    fun `it uses what the site saw before the app was there`() = runTest {
        record(
            NORMAL to stock(change, "light"),
            seen = mapOf(
                "kitsune" to change - 30 * hours - 23_000, // The normal shop did not change then, so it was in the island.
                "bomb" to change + 4_000, // Known: the normal shop had it.
                "venom" to change + 4_000, // The normal shop had only a bomb.
                "nobody" to change,
            ),
        )
        val history = history()
        fun times(id: String) = history.times(FruitCatalog.find(id)!!)
        assertEquals(listOf(SaleTime(change - 32 * hours, MIRAGE)), times("kitsune"))
        assertEquals(listOf(SaleTime(change - 4 * hours, NORMAL)), times("bomb"))
        assertEquals(listOf(SaleTime(change - 2 * hours, MIRAGE)), times("venom"))
    }

    @Test
    fun `it does not keep what the phone itself has seen`() = runTest {
        record(MIRAGE to stock(change, "kitsune", "light"))
        record(MIRAGE to stock(change + 2 * hours, "blade"), seen = mapOf("kitsune" to change + 2 * hours + 5_000, "light" to change + 2 * hours + 5_000))
        assertTrue(database.history().observeSightings().first().isEmpty())
        assertEquals(1, history().times(FruitCatalog.find("kitsune")!!).size)
    }

    @Test
    fun `the history grows while somebody looks`() = runTest {
        assertEquals(2, history().of(NORMAL).size)
        record(NORMAL to stock(change, "light"))
        assertEquals(3, repository.history.first { it.of(NORMAL).size > 2 }.of(NORMAL).size)
    }
}
