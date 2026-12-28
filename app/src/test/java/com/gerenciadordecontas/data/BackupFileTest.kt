package com.gerenciadordecontas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupFileTest {

    private val backup = Backup(
        accounts = listOf(
            BackupAccount(
                "farm_01", "s3nh@ çom acento \uD83C\uDF4D", "2ª conta", 3, 1_800_000_000_000,
                fruits = mapOf("kitsune" to 2, "rocket" to 1),
                rolls = listOf(BackupRoll(1_799_992_800_000, "rocket", kept = false), BackupRoll(1_799_992_900_000)),
            ),
            BackupAccount("sem_senha"),
        ),
        marks = listOf(BackupMark("dough", 30_000_000, null, 1_800_000_000_000, wished = true)),
    )

    @Test
    fun `comes back the same with the right password`() {
        assertEquals(backup, BackupFile.read(BackupFile.write(backup, "abacaxi"), "abacaxi"))
    }

    @Test
    fun `does not open with another password`() {
        val file = BackupFile.write(backup, "abacaxi")
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(file, "Abacaxi") }
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(file, "") }
    }

    @Test
    fun `nothing about the accounts can be read from the file`() {
        val text = String(BackupFile.write(backup, "abacaxi"))
        for (secret in listOf("farm_01", "s3nh@", "kitsune", "abacaxi")) assertFalse(secret, text.contains(secret))
    }

    @Test
    fun `other files are refused`() {
        for (other in listOf("", "qualquer coisa", "{}", "[1, 2]", """{"app":"outro","version":1,"iterations":1,"salt":"","iv":"","data":""}""")) {
            assertThrows(other, BackupFile.NotABackup::class.java) { BackupFile.read(other.toByteArray(), "abacaxi") }
        }
    }

    /** Made on a phone with version 1.0.0, which used another hash. */
    @Test
    fun `a copy made by the first version of the app still opens`() {
        val file = javaClass.getResource("/copia-da-versao-1.0.0.json")!!.readBytes()
        val (accounts, marks) = BackupFile.read(file, "copia123")
        val account = accounts.single()
        assertEquals("farm_01", account.name)
        assertEquals("s3nh4Il1v", account.password)
        assertEquals(mapOf("rocket" to 1), account.fruits)
        assertEquals(emptyList<BackupRoll>(), account.rolls)
        assertEquals(emptyList<BackupMark>(), marks)
    }

    @Test
    fun `a file from a newer version of the app is refused`() {
        val newer = String(BackupFile.write(backup, "abacaxi")).replace("\"version\":2", "\"version\":3")
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read(newer.toByteArray(), "abacaxi") }
    }

    @Test
    fun `a damaged file is refused`() {
        val file = String(BackupFile.write(backup, "abacaxi"))
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read(file.dropLast(40).toByteArray(), "abacaxi") }
        val start = file.indexOf("\"data\":\"") + 8
        val changed = file.replaceRange(start, start + 1, if (file[start] == 'A') "B" else "A")
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(changed.toByteArray(), "abacaxi") }
    }
}
