package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.ValueList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FruitMarkRepositoryTest {

    private var clock = 1_000L
    private val database =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    private val marks = FruitMarkRepository(database.fruitMarks(), now = { clock })

    private suspend fun mark(fruit: String) = marks.marks.first()[fruit]

    @After
    fun close() = database.close()

    @Test
    fun `the list fills in what the user did not type`() = runTest {
        assertEquals(ValueList.marks, marks.marks.first())
        marks.setValues("dough", 33_000_000, null)
        assertEquals(FruitMark(33_000_000, DOUGH_PERMANENT, valuedAt = 1_000), mark("dough"))
        clock = 2_000
        marks.setValues("dough", null, 2_000_000_000)
        assertEquals(FruitMark(DOUGH, 2_000_000_000, valuedAt = 2_000), mark("dough"))
        assertEquals("nothing else changes", ValueList.marks - "dough", marks.marks.first() - "dough")
    }

    @Test
    fun `a fruit goes back to the list without a value or with the same one`() = runTest {
        marks.setValues("dough", 33_000_000, 2_000_000_000)
        marks.setValues("dough", null, null)
        assertEquals(ValueList.marks["dough"], mark("dough"))

        marks.setValues("dough", 33_000_000, DOUGH_PERMANENT)
        assertEquals("only what is different is stored", BackupMark("dough", 33_000_000, null, 1_000), marks.export().single())
        marks.setValues("dough", DOUGH, DOUGH_PERMANENT)
        assertEquals(ValueList.marks["dough"], mark("dough"))
        assertEquals(BackupMark("dough"), marks.export().single())
    }

    @Test
    fun `wishing for a fruit does not touch its value`() = runTest {
        marks.setValues("dough", 33_000_000, null)
        marks.setWished("dough", true)
        clock = 5_000
        marks.setWished("ice", true)
        assertEquals(FruitMark(33_000_000, DOUGH_PERMANENT, valuedAt = 1_000, wished = true), mark("dough"))
        assertEquals(ValueList.marks.getValue("ice").copy(wished = true), mark("ice"))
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
        assertEquals(FruitMark(30, DOUGH_PERMANENT, 5_000, wished = true), mark("dough"))
        assertEquals(FruitMark(8, 80, 6_000, wished = true), mark("ice"))
        assertEquals(ValueList.marks.getValue("spin").copy(value = 1, valuedAt = 1), mark("spin"))
        assertEquals(3, marks.export().size)
    }

    @Test
    fun `the value of a game pass is kept like the one of a fruit`() = runTest {
        marks.setValues("pass_dark_blade", 900_000_000, null)
        assertEquals(FruitMark(900_000_000, valuedAt = 1_000), mark("pass_dark_blade"))
        val copy = marks.export()
        assertEquals(listOf(BackupMark("pass_dark_blade", 900_000_000, null, 1_000)), copy)

        marks.setValues("pass_dark_blade", null, null)
        assertEquals(ValueList.marks["pass_dark_blade"], mark("pass_dark_blade"))
        marks.import(copy)
        assertEquals(FruitMark(900_000_000, valuedAt = 1_000), mark("pass_dark_blade"))
    }

    private companion object {
        /** What the list says. */
        const val DOUGH = 30_000_000L
        const val DOUGH_PERMANENT = 2_460_000_000L
    }
}
