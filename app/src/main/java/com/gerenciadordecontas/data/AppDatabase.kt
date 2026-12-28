package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Encrypted by [PasswordVault]; null when the account has no password saved. */
    val password: String?,
    val notes: String,
    val color: Int,
    /** Wall-clock time at which the next roll is allowed; null if a roll was never registered. */
    val readyAt: Long? = null,
    /** True once the "available" notification for the current [readyAt] was dealt with. */
    val readyNotified: Boolean = true,
)

@Entity(
    tableName = "account_fruits",
    primaryKeys = ["accountId", "fruitId"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class AccountFruitEntity(
    val accountId: Long,
    /** A [com.gerenciadordecontas.domain.Fruit.id]. */
    val fruitId: String,
    val quantity: Int,
)

/** A fruit taken from the gacha, written down when the user marks an account as done. */
@Entity(
    tableName = "rolls",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("accountId"), Index("at")],
)
data class RollEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null when the account was deleted; the roll still counts. */
    val accountId: Long?,
    val at: Long,
    /** Null until the user says which fruit came out. */
    val fruitId: String? = null,
    /** False when the fruit was thrown away, usually because the account already had one. */
    val kept: Boolean = true,
)

/** What the user wrote down about a fruit of the game, whether or not an account has it, or about a game pass. */
@Entity(tableName = "fruit_marks")
data class FruitMarkEntity(
    /** The id of the fruit or of the game pass. */
    @PrimaryKey val fruitId: String,
    val value: Long? = null,
    val permanentValue: Long? = null,
    /** When the values were typed. */
    val valuedAt: Long? = null,
    val wished: Boolean = false,
)

data class AccountWithFruits(
    @Embedded val account: AccountEntity,
    @Relation(parentColumn = "id", entityColumn = "accountId") val fruits: List<AccountFruitEntity>,
)

@Dao
abstract class AccountDao {

    @Transaction
    @Query("SELECT * FROM accounts")
    abstract fun observeAll(): Flow<List<AccountWithFruits>>

    @Transaction
    @Query("SELECT * FROM accounts")
    abstract suspend fun getAll(): List<AccountWithFruits>

    @Query("SELECT * FROM accounts WHERE id = :id")
    abstract suspend fun find(id: Long): AccountEntity?

    @Query("SELECT id, name FROM accounts")
    abstract suspend fun names(): List<AccountName>

    @Insert
    abstract suspend fun insert(account: AccountEntity): Long

    @Query("UPDATE accounts SET name = :name, password = :password, notes = :notes, color = :color WHERE id = :id")
    abstract suspend fun updateDetails(id: Long, name: String, password: String?, notes: String, color: Int)

    @Query("DELETE FROM accounts WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("UPDATE accounts SET readyAt = :readyAt, readyNotified = :notified WHERE id = :id")
    abstract suspend fun setReadyAt(id: Long, readyAt: Long?, notified: Boolean)

    /** Accounts whose "available" notification is still to be given. */
    @Query("SELECT * FROM accounts WHERE readyAt IS NOT NULL AND readyNotified = 0")
    abstract suspend fun awaitingNotice(): List<AccountEntity>

    /** [readyAt] is part of the condition so that a roll registered in the meantime is not marked by mistake. */
    @Query("UPDATE accounts SET readyNotified = 1 WHERE id = :id AND readyAt = :readyAt")
    abstract suspend fun markNotified(id: Long, readyAt: Long)

    @Query("SELECT quantity FROM account_fruits WHERE accountId = :accountId AND fruitId = :fruitId")
    abstract suspend fun fruitQuantity(accountId: Long, fruitId: String): Int?

    @Upsert
    abstract suspend fun upsertFruit(fruit: AccountFruitEntity)

    @Query("DELETE FROM account_fruits WHERE accountId = :accountId AND fruitId = :fruitId")
    abstract suspend fun deleteFruit(accountId: Long, fruitId: String)

    @Transaction
    open suspend fun changeFruit(accountId: Long, fruitId: String, delta: Int) {
        val quantity = (fruitQuantity(accountId, fruitId) ?: 0) + delta
        if (quantity > 0) {
            upsertFruit(AccountFruitEntity(accountId, fruitId, quantity))
        } else {
            deleteFruit(accountId, fruitId)
        }
    }

    // --- Rolls

    @Insert
    abstract suspend fun insertRoll(roll: RollEntity): Long

    @Insert
    abstract suspend fun insertRolls(rolls: List<RollEntity>)

    @Query("SELECT * FROM rolls WHERE id = :id")
    abstract suspend fun findRoll(id: Long): RollEntity?

    @Query("SELECT * FROM rolls WHERE accountId = :accountId ORDER BY id DESC LIMIT 1")
    abstract suspend fun lastRoll(accountId: Long): RollEntity?

    /** The last roll of each account. */
    @Query("SELECT * FROM rolls WHERE id IN (SELECT MAX(id) FROM rolls WHERE accountId IS NOT NULL GROUP BY accountId)")
    abstract fun observeLastRolls(): Flow<List<RollEntity>>

    @Query("SELECT * FROM rolls WHERE at >= :from ORDER BY at DESC, id DESC")
    abstract fun observeRolls(from: Long): Flow<List<RollEntity>>

    @Query("SELECT fruitId, COUNT(*) AS times FROM rolls GROUP BY fruitId")
    abstract fun observeRollCounts(): Flow<List<RollCount>>

    @Query("SELECT * FROM rolls WHERE accountId IS NOT NULL ORDER BY id")
    abstract suspend fun allRolls(): List<RollEntity>

    @Query("UPDATE rolls SET fruitId = :fruitId, kept = :kept WHERE id = :id")
    abstract suspend fun updateRoll(id: Long, fruitId: String?, kept: Boolean)

    @Query("DELETE FROM rolls WHERE id = :id")
    abstract suspend fun removeRoll(id: Long)

    /** Blocks the account and writes the roll down. Returns the id of the roll. */
    @Transaction
    open suspend fun roll(accountId: Long, at: Long, readyAt: Long): Long {
        setReadyAt(accountId, readyAt, notified = false)
        return insertRoll(RollEntity(accountId = accountId, at = at))
    }

    /**
     * Says what came out of a roll. The fruits stored in the account follow: the one that was there before goes out
     * and the new one goes in, unless it was thrown away. Returns the roll as it was, to be able to go back.
     */
    @Transaction
    open suspend fun setRolledFruit(rollId: Long, fruitId: String?, kept: Boolean): RollEntity? {
        val before = findRoll(rollId) ?: return null
        if (before.accountId != null) {
            if (before.fruitId != null && before.kept) changeFruit(before.accountId, before.fruitId, -1)
            if (fruitId != null && kept) changeFruit(before.accountId, fruitId, +1)
        }
        updateRoll(rollId, fruitId, kept)
        return before
    }

    /** Takes the roll out, and its fruit out of the account. Returns the roll as it was. */
    @Transaction
    open suspend fun deleteRoll(rollId: Long): RollEntity? {
        val before = setRolledFruit(rollId, fruitId = null, kept = true) ?: return null
        removeRoll(rollId)
        return before
    }

    /** Puts back a roll taken out by [deleteRoll]. */
    @Transaction
    open suspend fun restoreRoll(roll: RollEntity) {
        insertRoll(roll.copy(fruitId = null, kept = true))
        setRolledFruit(roll.id, roll.fruitId, roll.kept)
    }

    // --- Backup

    @Transaction
    open suspend fun insertWithFruits(account: AccountEntity, fruits: Map<String, Int>, rolls: List<RollEntity>): Long {
        val id = insert(account)
        fruits.forEach { (fruitId, quantity) -> upsertFruit(AccountFruitEntity(id, fruitId, quantity)) }
        insertRolls(rolls.map { it.copy(accountId = id) })
        return id
    }
}

@Dao
interface FruitMarkDao {

    @Query("SELECT * FROM fruit_marks")
    fun observeAll(): Flow<List<FruitMarkEntity>>

    @Query("SELECT * FROM fruit_marks")
    suspend fun getAll(): List<FruitMarkEntity>

    @Query("SELECT * FROM fruit_marks WHERE fruitId = :fruitId")
    suspend fun find(fruitId: String): FruitMarkEntity?

    @Upsert
    suspend fun upsert(mark: FruitMarkEntity)

    /** Changes one mark, starting from an empty one when there is none. Returns it as it was. */
    @Transaction
    suspend fun change(fruitId: String, change: (FruitMarkEntity) -> FruitMarkEntity): FruitMarkEntity {
        val before = find(fruitId) ?: FruitMarkEntity(fruitId)
        upsert(change(before))
        return before
    }
}

data class AccountName(val id: Long, val name: String)

/** [fruitId] is null for the rolls whose fruit was not registered. */
data class RollCount(val fruitId: String?, val times: Int)

/**
 * To change the tables: raise the version and add a migration, or the accounts of everyone who updates the app are
 * lost. Version 2 added the rolls and the marks of the fruits.
 */
@Database(
    entities = [AccountEntity::class, AccountFruitEntity::class, RollEntity::class, FruitMarkEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun accounts(): AccountDao

    abstract fun fruitMarks(): FruitMarkDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "contas.db").build()
    }
}
