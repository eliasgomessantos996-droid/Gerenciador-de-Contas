package com.gerenciadordecontas.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.Price
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.ListedValue.Source
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.valuesPage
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
class ValueRepositoryTest {

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val start = 1_800_000_000_000L
    private val minutes = 60_000L

    private var reads = 0
    private var answer: () -> String = { kitsune(600_000_000) }

    private fun kitsune(value: Long?) = valuesPage(
        prices = mapOf("kitsune" to Price(value, demand = 9, trend = "rising")),
        permanent = mapOf("kitsune" to Price(5_000_000_000, demand = 7)),
    )

    /** Its clock goes with the one of the test. */
    private fun TestScope.repository() = ValueRepository(
        app,
        download = {
            reads++
            answer()
        },
        now = { start + currentTime },
        dispatcher = StandardTestDispatcher(testScheduler),
    )

    private val ValueRepository.kitsune get() = state.value.table.normal["kitsune"]?.value

    @Test
    fun `it starts with the list of the app and changes it for the table of the site`() = runTest {
        val values = repository()
        assertEquals(ValuesState(ValueList.table), values.state.value)
        assertEquals(510_000_000L, values.kitsune)
        values.refresh()
        val table = values.state.value.table
        assertEquals(start, table.readAt)
        assertEquals(ListedValue(600_000_000, Trend.RISING, Demand.HIGH, Source.VULCAN), table.normal["kitsune"])
        assertEquals(ListedValue(5_000_000_000, null, Demand.MEDIUM, Source.VULCAN), table.permanent["kitsune"])
        assertFalse(values.state.value.isReading)
        assertNull(values.state.value.problem)
    }

    @Test
    fun `it reads once and does not ask again for half an hour`() = runTest {
        val values = repository()
        values.refresh()
        advanceTimeBy(29 * minutes)
        values.refresh()
        assertEquals(1, reads)
        values.refresh(askedByUser = true)
        assertEquals("the user asked", 2, reads)
        values.refresh(askedByUser = true)
        assertEquals("but not twice in a row", 2, reads)
        answer = { kitsune(700_000_000) }
        advanceTimeBy(30 * minutes)
        values.refresh()
        assertEquals(3, reads)
        assertEquals(700_000_000L, values.kitsune)
    }

    @Test
    fun `what was read is still there after the app closes`() = runTest {
        answer = { kitsune(null) }
        val before = repository()
        before.refresh()
        advanceTimeBy(5 * minutes)
        val again = repository()
        assertEquals(before.state.value, again.state.value)
        assertEquals("the site has no value for it", ValueList.table.normal["kitsune"], again.state.value.table.normal["kitsune"])
        again.refresh()
        assertEquals("and it is still good", 1, reads)
    }

    @Test
    fun `what was saved by another version does no harm`() = runTest {
        for (text in listOf("", "{}", "not json", """{"readAt":1,"normal":{"kitsune":{"value":1,"trend":"SIDEWAYS"}},"permanent":{}}""")) {
            app.getSharedPreferences("valores", 0).edit().putString("lido", text).commit()
            assertEquals(text, ValueList.table, repository().state.value.table)
        }
    }

    @Test
    fun `without an answer it keeps the last table and says why`() = runTest {
        val values = repository()
        answer = { throw IOException() }
        values.refresh()
        assertEquals(ValuesState(ValueList.table, problem = SiteProblem.NO_ANSWER), values.state.value)
        answer = { throw SecurityException("the user took the internet away") }
        values.refresh()
        assertEquals(SiteProblem.NO_ANSWER, values.state.value.problem)

        answer = { kitsune(600_000_000) }
        values.refresh()
        assertNull(values.state.value.problem)
        advanceTimeBy(31 * minutes)
        answer = { "<html>new design</html>" }
        values.refresh()
        assertEquals(SiteProblem.NOT_UNDERSTOOD, values.state.value.problem)
        assertEquals(600_000_000L, values.kitsune)
        assertEquals("the age is the one of the table", start, values.state.value.table.readAt)
    }

    @Test
    fun `while the app is open it reads again every half hour`() = runTest {
        val values = repository()
        val looking = launch { values.follow() }
        advanceTimeBy(1)
        assertEquals(1, reads)
        answer = { kitsune(700_000_000) }
        advanceTimeBy(30 * minutes)
        assertEquals(700_000_000L, values.kitsune)
        advanceTimeBy(150 * minutes)
        assertEquals("at the start and every half hour of the three", 7, reads)

        looking.cancel()
        advanceTimeBy(300 * minutes)
        assertEquals("nobody is looking", 7, reads)
    }

    @Test
    fun `with the site down it does not insist too much`() = runTest {
        answer = { throw IOException() }
        val values = repository()
        val looking = launch { values.follow() }
        advanceTimeBy(60 * minutes)
        assertTrue("$reads reads in an hour", reads in 8..12)
        // It is back.
        answer = { kitsune(600_000_000) }
        advanceTimeBy(10 * minutes)
        assertEquals(600_000_000L, values.kitsune)
        looking.cancel()
    }

    @Test
    fun `when the user asks without internet it goes on trying by itself`() = runTest {
        val values = repository()
        val looking = launch { values.follow() }
        advanceTimeBy(5 * minutes)
        answer = { throw IOException() }
        values.refresh(askedByUser = true)
        assertEquals(SiteProblem.NO_ANSWER, values.state.value.problem)
        assertEquals(2, reads)
        // It is back.
        answer = { kitsune(700_000_000) }
        advanceTimeBy(31_000)
        assertNull(values.state.value.problem)
        assertEquals(700_000_000L, values.kitsune)
        advanceTimeBy(29 * minutes)
        assertEquals("and then there is no hurry again", 3, reads)
        advanceTimeBy(minutes)
        assertEquals(4, reads)
        looking.cancel()
    }

    @Test
    fun `a screen that closes halfway does not leave it reading forever`() = runTest {
        val values = repository()
        val looking = launch { values.refresh() }
        testScheduler.runCurrent()
        looking.cancel()
        testScheduler.runCurrent()
        assertFalse(values.state.value.isReading)
    }
}
