package com.gerenciadordecontas.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Updating the app must never lose an account. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The database as an older version of the app left it, made from the schema saved in the repository. */
    private fun create(version: Int, fill: SQLiteDatabase.() -> Unit) {
        val schema = File("schemas/${AppDatabase::class.java.name}/$version.json").readText()
        val database = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject
        val file = context.getDatabasePath("contas.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in database.getValue("entities").jsonArray) {
                val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
                fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                run(entity.jsonObject.getValue("createSql").jsonPrimitive.content)
                entity.jsonObject["indices"]?.jsonArray?.forEach { run(it.jsonObject.getValue("createSql").jsonPrimitive.content) }
            }
            for (query in database.getValue("setupQueries").jsonArray) db.execSQL(query.jsonPrimitive.content)
            db.version = version
            db.fill()
        }
    }

    @Test
    fun `accounts of version 1 are all there after the update`() = runTest {
        create(version = 1) {
            execSQL("INSERT INTO accounts VALUES (1, 'farm_01', 'cifrada', 'Sea 3', 2, 1800000000000, 0)")
            execSQL("INSERT INTO accounts VALUES (7, 'farm_02', NULL, '', 0, NULL, 1)")
            execSQL("INSERT INTO account_fruits VALUES (1, 'kitsune', 2), (1, 'rocket', 1)")
        }

        val database = AppDatabase.open(context)
        val (first, second) = database.accounts().getAll().sortedBy { it.account.id }
        assertEquals(AccountEntity(1, "farm_01", "cifrada", "Sea 3", 2, 1_800_000_000_000, false), first.account)
        assertEquals(mapOf("kitsune" to 2, "rocket" to 1), first.fruits.associate { it.fruitId to it.quantity })
        assertEquals("farm_02", second.account.name)

        // What is new starts empty and works.
        assertTrue(database.fruitMarks().observeAll().first().isEmpty())
        val roll = database.accounts().roll(accountId = 7, at = 5, readyAt = 10)
        database.accounts().setRolledFruit(roll, "spin", kept = true)
        assertEquals("spin", database.accounts().lastRoll(7)!!.fruitId)
        assertNull(database.accounts().lastRoll(1))
        database.close()
    }
}
