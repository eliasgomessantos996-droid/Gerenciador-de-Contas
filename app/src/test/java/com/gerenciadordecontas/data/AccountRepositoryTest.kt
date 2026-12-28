package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.alarm.ReadyNotices
import com.gerenciadordecontas.data.AccountRepository.Password
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.RollStats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

private const val HOUR = 3_600_000L

@RunWith(AndroidJUnit4::class)
class AccountRepositoryTest {

    private var clock = 1_800_000_000_000L
    private val phone = Phone()
    private val repository get() = phone.repository
    private val notices get() = phone.notices

    /** A database with its own encryption key, like a real phone. */
    private inner class Phone(key: Int = 7) {
        val database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
        val notices = FakeNotices()
        val vault = FakeVault(key)
        val repository = open(notices)

        /** What the app builds when its process starts. */
        fun open(notices: ReadyNotices) = AccountRepository(database.accounts(), vault, notices, now = { clock })
    }

    private class FakeNotices : ReadyNotices {
        val alarms = mutableMapOf<Long, Long>()
        val shown = mutableListOf<String>()

        override fun schedule(accountId: Long, readyAt: Long) {
            alarms[accountId] = readyAt
        }

        override fun show(accountId: Long, name: String, readyAt: Long) {
            shown += name
        }

        override fun clear(accountId: Long) {
            alarms -= accountId
        }
    }

    private class FakeVault(private val key: Int) : PasswordVault {
        override fun encrypt(password: String) = "$key:" + password.map { it + key }.joinToString("")
        override fun decrypt(encrypted: String) =
            encrypted.removePrefix("$key:").takeIf { it != encrypted }?.map { it - key }?.joinToString("")
    }

    private suspend fun add(name: String, password: String = "") = repository.save(null, name, password, "", 0)!!

    private suspend fun account(id: Long): Account = repository.accounts.first().first { it.id == id }

    @After
    fun close() = phone.database.close()

    // --- Accounts

    @Test
    fun `accounts are listed in natural order`() = runTest {
        listOf("farm_10", "Farm_2", "farm_1", "Água").forEach { add(it) }
        assertEquals(listOf("Água", "farm_1", "Farm_2", "farm_10"), repository.accounts.first().map { it.name })
    }

    @Test
    fun `the password is stored encrypted and read back`() = runTest {
        val id = add("farm_01", "s3nha")
        assertEquals("7:z:uoh", phone.database.accounts().find(id)!!.password)
        assertEquals(Password.Known("s3nha"), repository.password(id))
        assertTrue(account(id).hasPassword)
    }

    @Test
    fun `an account may have no password`() = runTest {
        val id = add("farm_01")
        assertEquals(Password.None, repository.password(id))
        assertNull(phone.database.accounts().find(id)!!.password)
    }

    @Test
    fun `a password from another phone is reported as unreadable`() = runTest {
        val id = add("farm_01", "s3nha")
        phone.database.accounts().updateDetails(id, "farm_01", FakeVault(3).encrypt("s3nha"), "", 0)
        assertEquals(Password.Unreadable, repository.password(id))
    }

    @Test
    fun `two accounts cannot have the same name`() = runTest {
        val id = add("farm_01")
        assertNull(repository.save(null, " FARM_01 ", "", "", 0))
        val other = add("farm_02")
        assertNull(repository.save(other, "farm_01", "", "", 0))
        assertEquals(id, repository.save(id, "Farm_01", "", "", 0))
    }

    @Test
    fun `editing keeps the countdown and the fruits`() = runTest {
        val id = add("farm_01", "velha")
        repository.markRolled(id)
        repository.changeFruit(id, "kitsune", +1)
        repository.save(id, "farm_novo", "nova", "nota", 4)
        val account = account(id)
        assertEquals("farm_novo", account.name)
        assertEquals("nota", account.notes)
        assertEquals(4, account.color)
        assertEquals(clock + 2 * HOUR, account.readyAt)
        assertEquals(1, account.quantityOf("kitsune"))
        assertEquals(Password.Known("nova"), repository.password(id))
    }

    @Test
    fun `deleting takes the fruits and the alarm along`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        repository.changeFruit(id, "kitsune", +1)
        repository.delete(id)
        assertTrue(repository.accounts.first().isEmpty())
        assertNull(phone.database.accounts().fruitQuantity(id, "kitsune"))
        assertTrue(notices.alarms.isEmpty())
    }

    // --- Fruits

    @Test
    fun `fruits add up, go away at zero and are listed from the rarest`() = runTest {
        val id = add("farm_01")
        repository.changeFruit(id, "rocket", +1)
        repository.changeFruit(id, "kitsune", +1)
        repository.changeFruit(id, "kitsune", +1)
        repository.changeFruit(id, "light", +1)
        assertEquals(listOf("kitsune" to 2, "light" to 1, "rocket" to 1), account(id).fruits.map { it.fruit.id to it.quantity })
        assertEquals(4, account(id).fruitCount)
        repository.changeFruit(id, "light", -1)
        repository.changeFruit(id, "light", -1)
        assertEquals(0, account(id).quantityOf("light"))
    }

    // --- Countdown

    @Test
    fun `done blocks the account for two hours from that moment`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        assertEquals(clock + 2 * HOUR, account(id).readyAt)
        assertEquals(mapOf(id to clock + 2 * HOUR), notices.alarms)
    }

    @Test
    fun `done can be undone`() = runTest {
        val id = add("farm_01")
        val never = repository.markRolled(id)!!
        repository.undo(id, never)
        assertNull(account(id).readyAt)
        assertTrue(notices.alarms.isEmpty())

        repository.markRolled(id)
        val first = clock + 2 * HOUR
        clock += HOUR
        val waiting = repository.markRolled(id)!!
        assertEquals(clock + 2 * HOUR, account(id).readyAt)
        repository.undo(id, waiting)
        assertEquals(first, account(id).readyAt)
        assertEquals(mapOf(id to first), notices.alarms)
    }

    @Test
    fun `the notice is given once, when the time comes`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        clock += 2 * HOUR - 1
        repository.deliverNotices()
        assertTrue(notices.shown.isEmpty())
        clock += 1
        repository.deliverNotices()
        repository.deliverNotices()
        assertEquals(listOf("farm_01"), notices.shown)
    }

    @Test
    fun `each account has its own countdown`() = runTest {
        val first = add("farm_01")
        val second = add("farm_02")
        repository.markRolled(first)
        clock += HOUR
        repository.markRolled(second)
        clock += HOUR
        repository.deliverNotices()
        assertEquals(listOf("farm_01"), notices.shown)
        assertEquals(clock + HOUR, notices.alarms[second])
        clock += HOUR
        repository.deliverNotices()
        assertEquals(listOf("farm_01", "farm_02"), notices.shown)
    }

    @Test
    fun `after a restart the alarm comes back at the original time`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        val readyAt = clock + 2 * HOUR
        clock += HOUR / 2
        val afterBoot = FakeNotices()
        phone.open(afterBoot).deliverNotices()
        assertEquals(mapOf(id to readyAt), afterBoot.alarms)
        assertTrue(afterBoot.shown.isEmpty())
    }

    @Test
    fun `an account that got ready with the phone off is announced at the restart`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        clock += 5 * HOUR
        val afterBoot = FakeNotices()
        phone.open(afterBoot).deliverNotices()
        assertEquals(listOf("farm_01"), afterBoot.shown)
        assertTrue(Cooldown.isReady(account(id).readyAt, clock))
    }

    @Test
    fun `opening the app does not announce what is already on screen`() = runTest {
        repository.markRolled(add("farm_01"))
        clock += 3 * HOUR
        repository.deliverNotices(show = false)
        repository.deliverNotices()
        assertTrue(notices.shown.isEmpty())
    }

    @Test
    fun `the time left can be adjusted or skipped`() = runTest {
        val id = add("farm_01")
        repository.setRemaining(id, 35 * 60_000)
        assertEquals(clock + 35 * 60_000, account(id).readyAt)
        assertEquals(mapOf(id to clock + 35 * 60_000), notices.alarms)

        repository.setRemaining(id, 0)
        assertTrue(Cooldown.isReady(account(id).readyAt, clock))
        assertTrue(notices.alarms.isEmpty())
        repository.deliverNotices()
        assertTrue("released by hand, there is nothing to announce", notices.shown.isEmpty())
    }

    @Test
    fun `releasing by mistake can be undone`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        val readyAt = clock + 2 * HOUR
        repository.undo(id, repository.setRemaining(id, 0)!!)
        assertEquals(readyAt, account(id).readyAt)
        assertEquals(mapOf(id to readyAt), notices.alarms)
    }

    // --- Rolls

    private suspend fun rolls() = repository.rolls(from = 0).first()

    @Test
    fun `done writes the roll down, and undoing takes it out`() = runTest {
        val id = add("farm_01")
        val done = repository.markRolled(id)!!
        assertEquals(clock, rolls().single().at)
        assertEquals(id, rolls().single().accountId)
        assertNull(rolls().single().fruit)
        repository.undo(id, done)
        assertTrue(rolls().isEmpty())
    }

    @Test
    fun `a roll registered late counts from when it happened`() = runTest {
        val id = add("farm_01")
        repository.setRemaining(id, HOUR / 2)
        assertEquals(clock - 3 * HOUR / 2, rolls().single().at)

        // Now it is waiting, so another adjustment only corrects the time.
        repository.setRemaining(id, HOUR)
        repository.setRemaining(id, 0)
        assertEquals(1, rolls().size)
    }

    @Test
    fun `the fruit that came out is stored in the account`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        val change = repository.registerFruit(id, "flame", kept = true)!!
        assertEquals("flame", account(id).lastRoll!!.fruit!!.id)
        assertEquals(1, account(id).quantityOf("flame"))

        change.undo()
        assertNull(account(id).lastRoll!!.fruit)
        assertEquals(0, account(id).quantityOf("flame"))
    }

    @Test
    fun `a fruit thrown away counts as a roll but is not stored`() = runTest {
        val id = add("farm_01")
        repository.changeFruit(id, "rocket", +1)
        repository.markRolled(id)
        repository.registerFruit(id, "rocket", kept = false)
        assertEquals(1, account(id).quantityOf("rocket"))
        assertEquals(RollStats(total = 1, times = mapOf("rocket" to 1)), repository.rollStats.first())
        assertEquals(false, rolls().single().kept)
    }

    @Test
    fun `saying it again corrects the same roll`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        repository.registerFruit(id, "flame", kept = true)
        repository.registerFruit(id, "ice", kept = true)
        assertEquals(listOf("ice" to 1), account(id).fruits.map { it.fruit.id to it.quantity })
        repository.registerFruit(id, "ice", kept = false)
        assertTrue(account(id).fruits.isEmpty())
        assertEquals("ice", rolls().single().fruit!!.id)
    }

    @Test
    fun `an account blocked before the rolls existed gets one when the fruit is registered`() = runTest {
        val id = add("farm_01")
        phone.database.accounts().setReadyAt(id, clock + HOUR, notified = false)
        repository.registerFruit(id, "spin", kept = true)
        assertEquals(clock - HOUR, rolls().single().at)
        assertEquals(1, account(id).quantityOf("spin"))
    }

    @Test
    fun `a roll can be deleted and brought back`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        repository.registerFruit(id, "dough", kept = true)
        val roll = rolls().single()
        val change = repository.deleteRoll(roll.id)!!
        assertTrue(rolls().isEmpty())
        assertEquals(0, account(id).quantityOf("dough"))
        change.undo()
        assertEquals(roll, rolls().single())
        assertEquals(1, account(id).quantityOf("dough"))
    }

    @Test
    fun `the rolls stay when the account goes`() = runTest {
        val id = add("farm_01")
        repository.markRolled(id)
        repository.registerFruit(id, "dough", kept = true)
        repository.delete(id)
        assertNull(rolls().single().accountId)
        assertEquals(1, repository.rollStats.first().registered)
        assertNotNull("changing it later must not fail", repository.setFruit(rolls().single().id, "ice", kept = true))
    }

    // --- Backup

    @Test
    fun `a backup restores everything on another phone`() = runTest {
        val id = add("farm_01", "s3nha")
        repository.changeFruit(id, "kitsune", +2)
        repository.markRolled(id)
        repository.registerFruit(id, "rocket", kept = false)
        val old = add("farm_02")
        repository.markRolled(old)
        repository.setRemaining(old, 60_000)
        clock += HOUR

        val other = Phone(key = 11)
        val file = BackupFile.write(Backup(repository.export()), "abacaxi")
        val result = other.repository.import(BackupFile.read(file, "abacaxi").accounts)
        assertEquals(AccountRepository.ImportResult(added = 2, alreadyHere = 0), result)

        val (restored, second) = other.repository.accounts.first()
        assertEquals("farm_01", restored.name)
        assertEquals(Password.Known("s3nha"), other.repository.password(restored.id))
        assertEquals(2, restored.quantityOf("kitsune"))
        assertEquals(clock + HOUR, restored.readyAt)
        assertEquals("only the one still waiting needs an alarm", mapOf(restored.id to clock + HOUR), other.notices.alarms)
        assertNotNull(second.readyAt)
        assertTrue(other.notices.shown.isEmpty())
        assertEquals(RollStats(total = 2, times = mapOf("rocket" to 1)), other.repository.rollStats.first())
        assertEquals("rocket", restored.lastRoll!!.fruit!!.id)
        assertEquals(clock - HOUR, restored.lastRoll.at)
        assertEquals(false, restored.lastRoll.kept)
        assertEquals(0, restored.quantityOf("rocket"))
        other.database.close()
    }

    @Test
    fun `restoring never overwrites an account`() = runTest {
        val id = add("farm_01", "atual")
        val backup = listOf(BackupAccount("FARM_01", "antiga"), BackupAccount("farm_02", "x"), BackupAccount("farm_02", "repetida"))
        assertEquals(AccountRepository.ImportResult(added = 1, alreadyHere = 2), repository.import(backup))
        assertEquals(Password.Known("atual"), repository.password(id))
        assertEquals(listOf("farm_01", "farm_02"), repository.accounts.first().map { it.name })
    }
}
