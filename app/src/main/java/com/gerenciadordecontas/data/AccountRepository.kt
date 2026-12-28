package com.gerenciadordecontas.data

import com.gerenciadordecontas.alarm.ReadyNotices
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.NaturalOrder
import com.gerenciadordecontas.domain.OwnedFruit
import com.gerenciadordecontas.domain.RarestFirst
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** The single door to the accounts: whatever changes a countdown here also updates its alarm and notification. */
class AccountRepository(
    private val dao: AccountDao,
    private val vault: PasswordVault,
    private val notices: ReadyNotices,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val accounts: Flow<List<Account>> = dao.observeAll()
        .map { rows -> rows.map { it.toAccount() }.sortedWith(compareBy(NaturalOrder()) { it.name }) }
        .flowOn(dispatcher)

    // --- Account details

    sealed interface Password {
        data class Known(val value: String) : Password
        data object None : Password

        /** Saved, but the key that opens it no longer exists on this phone. */
        data object Unreadable : Password
    }

    suspend fun password(id: Long): Password = withContext(dispatcher) {
        val encrypted = dao.find(id)?.password ?: return@withContext Password.None
        vault.decrypt(encrypted)?.let(Password::Known) ?: Password.Unreadable
    }

    /** Creates the account, or updates it when there is an [id]. Null when another account already has the name. */
    suspend fun save(id: Long?, name: String, password: String, notes: String, color: Int): Long? =
        withContext(dispatcher) {
            val cleanName = name.trim()
            if (dao.names().any { it.id != id && it.name.equals(cleanName, ignoreCase = true) }) return@withContext null
            val encrypted = password.takeIf { it.isNotEmpty() }?.let(vault::encrypt)
            if (id == null) {
                dao.insert(AccountEntity(name = cleanName, password = encrypted, notes = notes.trim(), color = color))
            } else {
                dao.updateDetails(id, cleanName, encrypted, notes.trim(), color)
                id
            }
        }

    suspend fun delete(id: Long) = withContext(dispatcher) {
        notices.clear(id)
        dao.delete(id)
    }

    suspend fun changeFruit(id: Long, fruitId: String, delta: Int) = withContext(dispatcher) {
        dao.changeFruit(id, fruitId, delta)
    }

    // --- Countdown

    /** Every change to a countdown returns the one it replaced, so that it can be undone. */
    data class CooldownState(val readyAt: Long?, val notified: Boolean)

    /** Starts the 2 hours of an account that has just rolled. */
    suspend fun markRolled(id: Long): CooldownState? =
        setCooldown(id, CooldownState(Cooldown.readyAt(rolledAt = now()), notified = false))

    /** For a roll that was registered late, or an account that was already waiting when it was added. */
    suspend fun setRemaining(id: Long, remainingMs: Long): CooldownState? {
        val remaining = remainingMs.coerceIn(0, Cooldown.DURATION_MS)
        return setCooldown(id, CooldownState(now() + remaining, notified = remaining == 0L))
    }

    suspend fun setCooldown(id: Long, state: CooldownState): CooldownState? = withContext(dispatcher) {
        val before = dao.find(id) ?: return@withContext null
        dao.setReadyAt(id, state.readyAt, state.notified)
        notices.clear(id)
        if (state.readyAt != null && !state.notified) notices.schedule(id, state.readyAt)
        CooldownState(before.readyAt, before.readyNotified)
    }

    /**
     * Gives the notice of every account whose wait is over and (re)sets the alarm of the ones still waiting.
     * It looks at all accounts, whatever woke it up, so a lost or late alarm fixes itself at the next one.
     *
     * [show] is false when the user has just opened the app and can already see which accounts are available.
     */
    suspend fun deliverNotices(show: Boolean = true) = withContext(dispatcher) {
        for (account in dao.awaitingNotice()) {
            val readyAt = account.readyAt ?: continue
            if (readyAt > now()) {
                notices.schedule(account.id, readyAt)
            } else {
                if (show) notices.show(account.id, account.name, readyAt)
                dao.markNotified(account.id, readyAt)
            }
        }
    }

    // --- Backup

    suspend fun export(): List<BackupAccount> = withContext(dispatcher) {
        dao.getAll().map { (account, fruits) ->
            BackupAccount(
                name = account.name,
                password = account.password?.let(vault::decrypt),
                notes = account.notes,
                color = account.color,
                readyAt = account.readyAt,
                fruits = fruits.associate { it.fruitId to it.quantity },
            )
        }
    }

    data class ImportResult(val added: Int, val alreadyHere: Int)

    /** Only adds what is missing: an account that already exists here is never overwritten. */
    suspend fun import(accounts: List<BackupAccount>): ImportResult = withContext(dispatcher) {
        val names = dao.names().mapTo(mutableSetOf()) { it.name.lowercase() }
        var added = 0
        for (account in accounts) {
            if (!names.add(account.name.trim().lowercase())) continue
            val waiting = !Cooldown.isReady(account.readyAt, now())
            dao.insertWithFruits(
                AccountEntity(
                    name = account.name.trim(),
                    password = account.password?.takeIf { it.isNotEmpty() }?.let(vault::encrypt),
                    notes = account.notes,
                    color = account.color,
                    readyAt = account.readyAt,
                    readyNotified = !waiting,
                ),
                account.fruits.filterValues { it > 0 },
            )
            added++
        }
        deliverNotices(show = false)
        ImportResult(added, accounts.size - added)
    }
}

private fun AccountWithFruits.toAccount() = Account(
    id = account.id,
    name = account.name,
    hasPassword = account.password != null,
    notes = account.notes,
    color = account.color,
    readyAt = account.readyAt,
    fruits = fruits
        .mapNotNull { owned -> FruitCatalog.find(owned.fruitId)?.let { OwnedFruit(it, owned.quantity) } }
        .sortedWith(compareBy(RarestFirst) { it.fruit }),
)
