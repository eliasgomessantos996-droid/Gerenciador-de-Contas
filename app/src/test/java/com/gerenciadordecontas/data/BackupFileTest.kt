package com.gerenciadordecontas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupFileTest {

    private val accounts = listOf(
        BackupAccount("farm_01", "s3nh@ çom acento \uD83C\uDF4D", "2ª conta", 3, 1_800_000_000_000, mapOf("kitsune" to 2, "rocket" to 1)),
        BackupAccount("sem_senha"),
    )

    @Test
    fun `comes back the same with the right password`() {
        assertEquals(accounts, BackupFile.read(BackupFile.write(accounts, "abacaxi"), "abacaxi"))
    }

    @Test
    fun `does not open with another password`() {
        val file = BackupFile.write(accounts, "abacaxi")
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(file, "Abacaxi") }
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(file, "") }
    }

    @Test
    fun `nothing about the accounts can be read from the file`() {
        val text = String(BackupFile.write(accounts, "abacaxi"))
        for (secret in listOf("farm_01", "s3nh@", "kitsune", "abacaxi")) assertFalse(secret, text.contains(secret))
    }

    @Test
    fun `other files are refused`() {
        for (other in listOf("", "qualquer coisa", "{}", "[1, 2]", """{"app":"outro","version":1,"iterations":1,"salt":"","iv":"","data":""}""")) {
            assertThrows(other, BackupFile.NotABackup::class.java) { BackupFile.read(other.toByteArray(), "abacaxi") }
        }
    }

    @Test
    fun `a file from a newer version of the app is refused`() {
        val newer = String(BackupFile.write(accounts, "abacaxi")).replace("\"version\":1", "\"version\":2")
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read(newer.toByteArray(), "abacaxi") }
    }

    @Test
    fun `a damaged file is refused`() {
        val file = String(BackupFile.write(accounts, "abacaxi"))
        assertThrows(BackupFile.NotABackup::class.java) { BackupFile.read(file.dropLast(40).toByteArray(), "abacaxi") }
        val start = file.indexOf("\"data\":\"") + 8
        val changed = file.replaceRange(start, start + 1, if (file[start] == 'A') "B" else "A")
        assertThrows(BackupFile.WrongPassword::class.java) { BackupFile.read(changed.toByteArray(), "abacaxi") }
    }
}
