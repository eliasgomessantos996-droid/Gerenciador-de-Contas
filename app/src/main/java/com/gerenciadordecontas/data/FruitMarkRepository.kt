package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.ValueList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The trade values and the fruits that the user is looking for. Only what the user typed is stored: the rest comes from
 * the [ValueList], so that a new version of the app can bring newer values.
 */
class FruitMarkRepository(
    private val dao: FruitMarkDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** By fruit id, for every fruit of the game. */
    val marks: Flow<Map<String, FruitMark>> = dao.observeAll()
        .map { rows -> ValueList.marks + rows.associate { it.fruitId to it.toMark() } }
        .flowOn(dispatcher)

    private fun FruitMarkEntity.toMark(): FruitMark {
        val listed = ValueList.marks[fruitId]
        return FruitMark(value ?: listed?.value, permanentValue ?: listed?.permanentValue, valuedAt, wished)
    }

    /** Without a value, or with the same one, the fruit goes back to the [ValueList]. */
    suspend fun setValues(fruitId: String, value: Long?, permanentValue: Long?) = withContext(dispatcher) {
        val listed = ValueList.marks[fruitId]
        val own = value.takeIf { it != listed?.value }
        val ownPermanent = permanentValue.takeIf { it != listed?.permanentValue }
        dao.change(fruitId) {
            it.copy(value = own, permanentValue = ownPermanent, valuedAt = now().takeIf { own != null || ownPermanent != null })
        }
    }

    suspend fun setWished(fruitId: String, wished: Boolean) = withContext(dispatcher) {
        dao.change(fruitId) { it.copy(wished = wished) }
    }

    // --- Backup

    suspend fun export(): List<BackupMark> = withContext(dispatcher) {
        dao.getAll().map { BackupMark(it.fruitId, it.value, it.permanentValue, it.valuedAt, it.wished) }
    }

    /** The newest values win, and what was wished for in either place stays wished for. */
    suspend fun import(marks: List<BackupMark>) = withContext(dispatcher) {
        for (mark in marks) {
            dao.change(mark.fruit) { here ->
                val isNewer = (mark.valuedAt ?: 0) > (here.valuedAt ?: 0)
                FruitMarkEntity(
                    fruitId = mark.fruit,
                    value = if (isNewer) mark.value else here.value,
                    permanentValue = if (isNewer) mark.permanentValue else here.permanentValue,
                    valuedAt = if (isNewer) mark.valuedAt else here.valuedAt,
                    wished = here.wished || mark.wished,
                )
            }
        }
    }
}
