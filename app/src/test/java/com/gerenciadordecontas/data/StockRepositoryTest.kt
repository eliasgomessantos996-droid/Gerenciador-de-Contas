package com.gerenciadordecontas.data

import androidx.compose.runtime.getValue
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.stockPage
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class StockRepositoryTest {

    private val app = ApplicationProvider.getApplicationContext<TestApp>()

    /** Both shops change at this hour. */
    private val start = 1_000 * Shop.NORMAL.cycleMs
    private val minutes = 60_000L

    private var reads = 0
    private var answer: () -> String = { page("Light") }

    private fun page(normal: String, mirage: String = "Bomb", at: Long = start) =
        stockPage(mapOf(Shop.NORMAL to Board(at, listOf(normal)), Shop.MIRAGE to Board(at, listOf(mirage))))

    /** Its clock goes with the one of the test, from a minute after the change on. */
    private fun TestScope.repository() = StockRepository(
        app,
        download = {
            reads++
            answer()
        },
        now = { start + minutes + currentTime },
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun StockRepository.normal(now: Long) = state.value.stocks?.current(Shop.NORMAL, now)?.fruits?.map { it.id }

    @Test
    fun `it reads once and does not ask again while nothing changes`() = runTest {
        val stock = repository()
        assertNull(stock.state.value.stocks)
        stock.refresh()
        assertEquals(listOf("light"), stock.normal(start + minutes))
        assertFalse(stock.state.value.isReading)
        assertNull(stock.state.value.problem)

        advanceTimeBy(10 * minutes)
        stock.refresh()
        assertEquals(1, reads)
        stock.refresh(askedByUser = true)
        assertEquals("the user asked", 2, reads)
        stock.refresh(askedByUser = true)
        assertEquals("but not twice in a row", 2, reads)

        advanceTimeBy(110 * minutes) // The one of the island has changed.
        stock.refresh()
        assertEquals(3, reads)
    }

    @Test
    fun `what was read is still there after the app closes`() = runTest {
        answer = { stockPage(mapOf(Shop.NORMAL to Board(start, listOf("Light", "New One"), listOf("Quake")))) }
        repository().refresh()
        val again = repository()
        val stock = again.state.value.stocks!!.shops.getValue(Shop.NORMAL)
        assertEquals(listOf("light"), stock.fruits.map { it.id })
        assertEquals(listOf("quake"), stock.previous.map { it.id })
        assertEquals(listOf("New One"), stock.unknown)
        assertEquals(start, stock.changedAt)
        assertEquals(start + minutes, stock.seenAt)
    }

    @Test
    fun `what was saved before the app wrote down when it saw each shop is still good`() = runTest {
        val text = """{"readAt":${start + minutes},"shops":{"MIRAGE":{"changedAt":$start,"fruits":["bomb"],"previous":[],"unknown":[]}}}"""
        app.getSharedPreferences("estoque", 0).edit().putString("lido", text).commit()
        val state = repository().state.value
        assertEquals(Freshness.NEW, state.freshness(Shop.MIRAGE, start + 2 * minutes))
        assertEquals(Freshness.UNKNOWN, state.freshness(Shop.MIRAGE, start + 125 * minutes))
    }

    @Test
    fun `what was saved by another version does no harm`() = runTest {
        for (text in listOf("", "{}", "not json", """{"readAt":1,"shops":{"MOON":{"changedAt":1,"fruits":[],"previous":[],"unknown":[]}}}""")) {
            app.getSharedPreferences("estoque", 0).edit().putString("lido", text).commit()
            assertNull(text, repository().state.value.stocks)
        }
    }

    @Test
    fun `without an answer it keeps what it knew and says why`() = runTest {
        val stock = repository()
        answer = { throw IOException() }
        stock.refresh()
        assertEquals(StockState(problem = SiteProblem.NO_ANSWER), stock.state.value)
        answer = { throw SecurityException("the user took the internet away") }
        stock.refresh()
        assertEquals(SiteProblem.NO_ANSWER, stock.state.value.problem)

        answer = { page("Light") }
        stock.refresh()
        assertNull(stock.state.value.problem)
        advanceTimeBy(minutes)
        answer = { "<html>new design</html>" }
        stock.refresh(askedByUser = true)
        assertEquals(SiteProblem.NOT_UNDERSTOOD, stock.state.value.problem)
        assertEquals(listOf("light"), stock.normal(start + 2 * minutes))
    }

    @Test
    fun `half a page is better than none`() = runTest {
        answer = { stockPage(mapOf(Shop.NORMAL to Board(start, listOf("Light")))) }
        val stock = repository()
        stock.refresh()
        assertEquals(listOf("light"), stock.normal(start + minutes))
        assertEquals(SiteProblem.NOT_UNDERSTOOD, stock.state.value.problem)
    }

    @Test
    fun `a shop that is no longer in the page did not bring the same again`() = runTest {
        val stock = repository()
        stock.refresh()
        advanceTimeBy(125 * minutes) // The one of the island has changed.
        answer = { stockPage(mapOf(Shop.NORMAL to Board(start, listOf("Light")))) }
        stock.refresh()
        assertEquals(2, reads)
        assertEquals(Freshness.UNKNOWN, stock.state.value.freshness(Shop.MIRAGE, start + 126 * minutes))
    }

    @Test
    fun `while the island may have brought the same again it goes on looking, without hurry`() = runTest {
        val stock = repository()
        val looking = launch { stock.follow() }
        fun freshness() = stock.state.value.freshness(Shop.MIRAGE, start + minutes + currentTime)
        advanceTimeBy(121 * minutes) // Two after the change of the island, which the site does not notice.
        assertEquals(Freshness.UNKNOWN, freshness())
        advanceTimeBy(minutes)
        assertEquals(Freshness.UNCHANGED, freshness())
        val before = reads
        advanceTimeBy(30 * minutes)
        assertEquals(Freshness.UNCHANGED, freshness())
        assertTrue("${reads - before} reads in half an hour", reads - before in 14..16)

        // It was only late.
        answer = { page("Light", "Kitsune", at = start + 150 * minutes) }
        advanceTimeBy(2 * minutes + 1)
        assertEquals(Freshness.NEW, freshness())
        val total = reads
        advanceTimeBy(20 * minutes)
        assertEquals("now it can rest", total, reads)
        looking.cancel()
    }

    @Test
    fun `while somebody looks it reads again soon after each change, and insists until the site has it`() = runTest {
        val stock = repository()
        val looking = launch { stock.follow() }
        advanceTimeBy(1)
        assertEquals(1, reads)

        // The site takes a minute and a half to notice the change of the island, two hours later.
        val change = start + 2 * 60 * minutes
        advanceTimeBy(119 * minutes)
        val before = reads
        assertTrue("$before reads in two hours", before <= 5)
        answer = { if (currentTime >= 119 * minutes + 90_000) page("Light", "Kitsune", at = change) else page("Light") }
        advanceTimeBy(20_000 + 1)
        assertEquals("20 seconds after the change", before + 1, reads)
        advanceTimeBy(100_000)
        assertEquals(listOf("kitsune"), stock.state.value.stocks!!.current(Shop.MIRAGE, change + 2 * minutes)!!.fruits.map { it.id })
        assertTrue("${reads - before} reads for a change", reads - before <= 5)

        looking.cancel()
        val total = reads
        advanceTimeBy(300 * minutes)
        assertEquals("nobody is looking", total, reads)
    }

    @Test
    fun `with the site down it does not insist too much`() = runTest {
        answer = { throw IOException() }
        val stock = repository()
        val looking = launch { stock.follow() }
        advanceTimeBy(60 * minutes)
        assertTrue("$reads reads in an hour", reads in 25..35)
        looking.cancel()
    }

    @Test
    fun `when the user asks without internet it goes on trying by itself`() = runTest {
        val stock = repository()
        val looking = launch { stock.follow() }
        advanceTimeBy(5 * minutes)
        answer = { throw IOException() }
        stock.refresh(askedByUser = true)
        assertEquals(SiteProblem.NO_ANSWER, stock.state.value.problem)
        assertEquals("what it knows is still right", listOf("light"), stock.normal(start + 6 * minutes))
        assertEquals(2, reads)
        // It is back.
        answer = { page("Light") }
        advanceTimeBy(21_000)
        assertNull(stock.state.value.problem)
        advanceTimeBy(29 * minutes)
        assertEquals("and then there is no hurry again", 3, reads)
        looking.cancel()
    }

    @Test
    fun `a screen that closes halfway does not leave it reading forever`() = runTest {
        val stock = repository()
        val looking = launch { stock.refresh() }
        testScheduler.runCurrent()
        looking.cancel()
        testScheduler.runCurrent()
        assertFalse(stock.state.value.isReading)
    }
}
