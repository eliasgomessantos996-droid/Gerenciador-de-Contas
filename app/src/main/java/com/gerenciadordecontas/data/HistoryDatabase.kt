package com.gerenciadordecontas.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import com.gerenciadordecontas.domain.Shop
import kotlinx.coroutines.flow.Flow

/** What a shop sold between one change and the next, all of it. */
@Entity(tableName = "sales", primaryKeys = ["shop", "at"])
data class SaleEntity(
    val shop: Shop,
    /** The change that brought it, on the hour. */
    val at: Long,
    /** Separated by commas: the id of each fruit or, if it is newer than this version of the app, its name. */
    val fruits: String,
) {
    val list: List<String> get() = fruits.split(',').filter { it.isNotEmpty() }
}

/** A fruit left the shops at the change of [until], and nobody saw which of the two had it. */
@Entity(tableName = "sightings", primaryKeys = ["fruitId", "until"])
data class SightingEntity(val fruitId: String, val until: Long)

@Dao
abstract class HistoryDao {

    @Query("SELECT * FROM sales")
    abstract fun observeSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sightings")
    abstract fun observeSightings(): Flow<List<SightingEntity>>

    @Query("SELECT * FROM sales WHERE shop = :shop AND at = :at")
    abstract suspend fun find(shop: Shop, at: Long): SaleEntity?

    @Query("SELECT * FROM sales WHERE shop = :shop AND at < :at ORDER BY at DESC LIMIT 1")
    abstract suspend fun findLastBefore(shop: Shop, at: Long): SaleEntity?

    @Upsert
    abstract suspend fun save(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun saveIfNew(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun saveIfNew(sighting: SightingEntity)

    /**
     * Writes down what the shops have [now], what they had [before], and what is known of the ones that nobody looked at.
     * What was seen by this phone stays as it was seen.
     */
    @Transaction
    open suspend fun record(now: List<SaleEntity>, before: List<SaleEntity>, sightings: List<SightingEntity>) {
        for (sale in now) {
            val known = find(sale.shop, sale.at)
            // The game rarely changes a shop outside the usual hours. When it does, both things were on sale at that time.
            val all = if (known == null) sale else sale.copy(fruits = (known.list + sale.list).distinct().joinToString(","))
            if (all != known) save(all)
        }
        for (sale in before) {
            // The same that this phone saw in an older change: the site was down since then, and nobody knows what came next.
            val isOld = findLastBefore(sale.shop, sale.at)?.list?.toSet() == sale.list.toSet()
            if (!isOld) saveIfNew(sale)
        }
        for (sighting in sightings) {
            val isExplained = Shop.entries.any { shop -> sighting.fruitId in find(shop, sighting.until - shop.cycleMs)?.list.orEmpty() }
            if (!isExplained) saveIfNew(sighting)
        }
    }
}

/**
 * The history of the shops, apart from the accounts in [AppDatabase]: it is big, it comes from outside, and nothing that
 * goes wrong here can touch them.
 */
@Database(entities = [SaleEntity::class, SightingEntity::class], version = 1)
abstract class HistoryDatabase : RoomDatabase() {

    abstract fun history(): HistoryDao

    companion object {
        fun open(context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "historico.db").build()
    }
}
