package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.domain.FruitMark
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
    fun `values are saved with the date`() = runTest {
        marks.setValues("dough", 30_000_000, null)
        assertEquals(FruitMark(30_000_000, null, valuedAt = 1_000), mark("dough"))
        clock = 2_000
        marks.setValues("dough", 31_000_000, 200_000_000)
        assertEquals(FruitMark(31_000_000, 200_000_000, valuedAt = 2_000), mark("dough"))
        marks.setValues("dough", null, null)
        assertEquals(FruitMark(), mark("dough"))
    }

    @Test
    fun `wishing for a fruit does not touch its value`() = runTest {
        marks.setValues("dough", 30_000_000, null)
        marks.setWished("dough", true)
        clock = 5_000
        marks.setWished("ice", true)
        assertEquals(FruitMark(30_000_000, null, valuedAt = 1_000, wished = true), mark("dough"))
        assertEquals(FruitMark(wished = true), mark("ice"))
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
        assertEquals(FruitMark(30, null, 5_000, wished = true), mark("dough"))
        assertEquals(FruitMark(8, 80, 6_000, wished = true), mark("ice"))
        assertEquals(FruitMark(1, null, 1), mark("spin"))
        assertEquals(3, marks.export().size)
    }
}
