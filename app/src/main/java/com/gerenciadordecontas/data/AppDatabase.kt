package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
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

    @Transaction
    open suspend fun insertWithFruits(account: AccountEntity, fruits: Map<String, Int>): Long {
        val id = insert(account)
        fruits.forEach { (fruitId, quantity) -> upsertFruit(AccountFruitEntity(id, fruitId, quantity)) }
        return id
    }
}

data class AccountName(val id: Long, val name: String)

@Database(entities = [AccountEntity::class, AccountFruitEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {

    abstract fun accounts(): AccountDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "contas.db").build()
    }
}
