package com.gerenciadordecontas.data

import com.gerenciadordecontas.alarm.ReadyNotices
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.NaturalOrder
import com.gerenciadordecontas.domain.OwnedFruit
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.RollStats
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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
        .combine(dao.observeLastRolls()) { rows, rolls ->
            val lastRolls = rolls.associateBy { it.accountId }
            rows.map { it.toAccount(lastRolls[it.account.id]) }.sortedWith(compareBy(NaturalOrder()) { it.name })
        }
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

    /** What a change to a countdown replaced, so that it can be undone. */
    data class CooldownChange(
        val readyAt: Long?,
        val notified: Boolean,
        /** The roll that the change wrote down, if any. */
        val rollId: Long? = null,
    )

    /** Starts the 2 hours of an account that has just rolled. */
    suspend fun markRolled(id: Long): CooldownChange? = startWaiting(id, now())

    /** For a roll that was registered late, or an account that was already waiting when it was added. */
    suspend fun setRemaining(id: Long, remainingMs: Long): CooldownChange? = withContext(dispatcher) {
        val account = dao.find(id) ?: return@withContext null
        val remaining = remainingMs.coerceIn(0, Cooldown.DURATION_MS)
        val readyAt = now() + remaining
        when {
            // It was free, so it has rolled in the meantime. If it was waiting, this only corrects the time.
            remaining > 0 && Cooldown.isReady(account.readyAt, now()) -> startWaiting(id, readyAt - Cooldown.DURATION_MS)
            else -> {
                setReadyAt(id, readyAt, notified = remaining == 0L)
                CooldownChange(account.readyAt, account.readyNotified)
            }
        }
    }

    suspend fun undo(id: Long, change: CooldownChange) = withContext(dispatcher) {
        setReadyAt(id, change.readyAt, change.notified)
        change.rollId?.let { dao.deleteRoll(it) }
    }

    private suspend fun startWaiting(id: Long, rolledAt: Long): CooldownChange? = withContext(dispatcher) {
        val before = dao.find(id) ?: return@withContext null
        val readyAt = Cooldown.readyAt(rolledAt)
        val rollId = dao.roll(id, rolledAt, readyAt)
        notices.clear(id)
        notices.schedule(id, readyAt)
        CooldownChange(before.readyAt, before.readyNotified, rollId)
    }

    private suspend fun setReadyAt(id: Long, readyAt: Long?, notified: Boolean) {
        dao.setReadyAt(id, readyAt, notified)
        notices.clear(id)
        if (readyAt != null && !notified) notices.schedule(id, readyAt)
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

    // --- Rolls

    /** The rolls since [from], the latest first. */
    fun rolls(from: Long): Flow<List<Roll>> = dao.observeRolls(from).map { rows -> rows.map { it.toRoll() } }.flowOn(dispatcher)

    val rollStats: Flow<RollStats> = dao.observeRollCounts()
        .map { rows ->
            RollStats(
                total = rows.sumOf { it.times },
                times = rows.mapNotNull { (fruitId, times) -> fruitId?.let { it to times } }.toMap(),
            )
        }
        .flowOn(dispatcher)

    /** Undoes a change to a roll. */
    fun interface RollChange {
        suspend fun undo()
    }

    /**
     * Says which fruit came out of the last roll of an account. The fruit is stored in it, unless it was thrown away.
     * Doing it again for the same roll corrects what was said before.
     */
    suspend fun registerFruit(accountId: Long, fruitId: String, kept: Boolean): RollChange? = withContext(dispatcher) {
        val account = dao.find(accountId) ?: return@withContext null
        val rollId = dao.lastRoll(accountId)?.takeIf { it.isTheOneOf(account) }?.id
            // It was already waiting when the app started to write the rolls down, or the roll was deleted.
            ?: dao.insertRoll(RollEntity(accountId = accountId, at = account.readyAt?.minus(Cooldown.DURATION_MS) ?: now()))
        setFruit(rollId, fruitId, kept)
    }

    /** Null when the roll no longer exists. */
    suspend fun setFruit(rollId: Long, fruitId: String?, kept: Boolean): RollChange? = withContext(dispatcher) {
        val before = dao.setRolledFruit(rollId, fruitId, kept) ?: return@withContext null
        RollChange { withContext(dispatcher) { dao.setRolledFruit(rollId, before.fruitId, before.kept) } }
    }

    /** Takes out a roll that did not happen. The fruit goes out of the account with it. */
    suspend fun deleteRoll(rollId: Long): RollChange? = withContext(dispatcher) {
        val before = dao.deleteRoll(rollId) ?: return@withContext null
        RollChange { withContext(dispatcher) { dao.restoreRoll(before) } }
    }

    // --- Backup

    suspend fun export(): List<BackupAccount> = withContext(dispatcher) {
        val rolls = dao.allRolls().groupBy { it.accountId }
        dao.getAll().map { (account, fruits) ->
            BackupAccount(
                name = account.name,
                password = account.password?.let(vault::decrypt),
                notes = account.notes,
                color = account.color,
                readyAt = account.readyAt,
                fruits = fruits.associate { it.fruitId to it.quantity },
                rolls = rolls[account.id].orEmpty().map { BackupRoll(it.at, it.fruitId, it.kept) },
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
                account.rolls.map { RollEntity(accountId = null, at = it.at, fruitId = it.fruit, kept = it.kept) },
            )
            added++
        }
        deliverNotices(show = false)
        ImportResult(added, accounts.size - added)
    }
}

private fun RollEntity.toRoll() = Roll(id, accountId, at, fruitId?.let(FruitCatalog::find), kept)

/**
 * Whether the last wait of the account started with this roll and not with one before it. The two can be up to one
 * wait apart, because the time left can be corrected by hand.
 */
private fun RollEntity.isTheOneOf(account: AccountEntity) =
    account.readyAt == null || at > account.readyAt - 2 * Cooldown.DURATION_MS

private fun AccountWithFruits.toAccount(lastRoll: RollEntity?) = Account(
    id = account.id,
    name = account.name,
    hasPassword = account.password != null,
    notes = account.notes,
    color = account.color,
    readyAt = account.readyAt,
    fruits = fruits
        .mapNotNull { owned -> FruitCatalog.find(owned.fruitId)?.let { OwnedFruit(it, owned.quantity) } }
        .sortedWith(compareBy(RarestFirst) { it.fruit }),
    lastRoll = lastRoll?.takeIf { it.isTheOneOf(account) }?.toRoll(),
)
