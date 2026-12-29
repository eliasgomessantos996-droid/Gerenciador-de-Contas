package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.domain.ValueTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FruitMarkRepositoryTest {

    private var clock = 1_000L
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    private val values = MutableStateFlow(ValuesState())
    private val marks = FruitMarkRepository(database.fruitMarks(), values, now = { clock })

    private suspend fun mark(id: String) = marks.marks.first()[id]

    private fun listed(id: String) = ValueList.table.marks.getValue(id)

    private fun table(vararg normal: Pair<String, Long>, permanent: Map<String, Long> = emptyMap(), readAt: Long = 9_000): ValuesState {
        fun read(all: Map<String, Long>) = all.mapValues { ListedValue(it.value, source = ListedValue.Source.VULCAN) }
        return ValuesState(ValueList.table + ValueTable(read(mapOf(*normal)), read(permanent), readAt))
    }

    @After
    fun close() = database.close()

    @Test
    fun `the list fills in what the user did not type`() = runTest {
        assertEquals(ValueList.table.marks, marks.marks.first())
        marks.setValues("dough", 33_000_000, null)
        assertEquals(listed("dough").copy(value = 33_000_000, valuedAt = 1_000), mark("dough"))
        clock = 2_000
        marks.setValues("dough", null, 2_000_000_000)
        assertEquals(listed("dough").copy(permanentValue = 2_000_000_000, valuedAt = 2_000), mark("dough"))
        assertEquals("nothing else changes", ValueList.table.marks - "dough", marks.marks.first() - "dough")
    }

    @Test
    fun `a fruit goes back to the list without a value or with the same one`() = runTest {
        marks.setValues("dough", 33_000_000, 2_000_000_000)
        marks.setValues("dough", null, null)
        assertEquals(listed("dough"), mark("dough"))

        marks.setValues("dough", 33_000_000, DOUGH_PERMANENT)
        assertEquals("only what is different is stored", BackupMark("dough", 33_000_000, null, 1_000), marks.export().single())
        marks.setValues("dough", DOUGH, DOUGH_PERMANENT)
        assertEquals(listed("dough"), mark("dough"))
        assertEquals(BackupMark("dough"), marks.export().single())
    }

    @Test
    fun `wishing for a fruit does not touch its value`() = runTest {
        marks.setValues("dough", 33_000_000, null)
        marks.setWished("dough", true)
        clock = 5_000
        marks.setWished("ice", true)
        assertEquals(listed("dough").copy(value = 33_000_000, valuedAt = 1_000, wished = true), mark("dough"))
        assertEquals(listed("ice").copy(wished = true), mark("ice"))
        marks.setWished("dough", false)
        assertEquals(false, mark("dough")!!.wished)
    }

    @Test
    fun `restoring keeps the newest value and every wish`() = runTest {
        clock = 5_000
        marks.setValues("dough", 30, null)
        marks.setValues("ice", 7, null)
        marks.setWished("ice", true)
        marks.import(
            listOf(
                BackupMark("dough", value = 99, valuedAt = 4_000, wished = true),
                BackupMark("ice", value = 8, permanentValue = 80, valuedAt = 6_000),
                BackupMark("spin", value = 1, valuedAt = 1),
            ),
        )
        assertEquals(listed("dough").copy(value = 30, valuedAt = 5_000, wished = true), mark("dough"))
        assertEquals(listed("ice").copy(value = 8, permanentValue = 80, valuedAt = 6_000, wished = true), mark("ice"))
        assertEquals(listed("spin").copy(value = 1, valuedAt = 1), mark("spin"))
        assertEquals(3, marks.export().size)
    }

    @Test
    fun `the value of a game pass is kept like the one of a fruit`() = runTest {
        marks.setValues("pass_dark_blade", 900_000_000, null)
        assertEquals(listed("pass_dark_blade").copy(value = 900_000_000, valuedAt = 1_000), mark("pass_dark_blade"))
        val copy = marks.export()
        assertEquals(listOf(BackupMark("pass_dark_blade", 900_000_000, null, 1_000)), copy)

        marks.setValues("pass_dark_blade", null, null)
        assertEquals(listed("pass_dark_blade"), mark("pass_dark_blade"))
        marks.import(copy)
        assertEquals(listed("pass_dark_blade").copy(value = 900_000_000, valuedAt = 1_000), mark("pass_dark_blade"))
    }

    @Test
    fun `when the table changes, only what the user did not type changes with it`() = runTest {
        marks.setValues("dough", 33_000_000, null)
        marks.setWished("ice", true)
        values.value = table("dough" to 40_000_000, "ice" to 600_000, permanent = mapOf("dough" to 2_500_000_000))

        val dough = mark("dough")!!
        assertEquals(33_000_000L, dough.value)
        assertEquals("the permanent one follows the table", 2_500_000_000L, dough.permanentValue)
        assertEquals("and the screen can say what the table has", 40_000_000L, dough.listed?.value)
        assertEquals(33_000_000L, dough.ownValue)
        assertNull(dough.ownPermanentValue)
        assertEquals(600_000L, mark("ice")!!.value)
        assertTrue(mark("ice")!!.wished)

        marks.setValues("dough", null, null)
        assertEquals(40_000_000L, mark("dough")!!.value)
        assertNull(mark("dough")!!.valuedAt)
    }

    @Test
    fun `typing the value of the new table is the same as following it`() = runTest {
        values.value = table("dough" to 40_000_000)
        marks.setValues("dough", 40_000_000, DOUGH_PERMANENT)
        assertEquals(BackupMark("dough"), marks.export().single())
        marks.setValues("dough", DOUGH, DOUGH_PERMANENT)
        assertEquals("the old one is no longer the one of the table", DOUGH, mark("dough")!!.ownValue)
    }

    /** Otherwise everything on the screen would be drawn again every half hour. */
    @Test
    fun `a table that says the same changes nothing`() = runTest {
        val seen = mutableListOf<Map<String, FruitMark>>()
        val looking = launch { marks.marks.collect { seen += it } }
        for (readAt in listOf(1_000L, 2_000L, 3_000L)) {
            values.value = table("dough" to 40_000_000, readAt = readAt)
            withContext(Dispatchers.IO) { delay(100) }
        }
        looking.cancel()
        assertEquals(seen.distinct(), seen)
        assertEquals(40_000_000L, seen.last().getValue("dough").value)
    }

    private companion object {
        /** What the list says. */
        const val DOUGH = 30_000_000L
        const val DOUGH_PERMANENT = 2_460_000_000L
    }
}
