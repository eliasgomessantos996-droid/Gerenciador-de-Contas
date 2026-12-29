package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.FruitMark
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * The trade values and the fruits that the user is looking for. Only what the user typed is stored here: the rest comes
 * from the table in [values], which changes by itself.
 */
class FruitMarkRepository(
    private val dao: FruitMarkDao,
    private val values: StateFlow<ValuesState>,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** By id, for every fruit and game pass. */
    val marks: Flow<Map<String, FruitMark>> =
        combine(dao.observeAll(), values.map { it.table.marks }.distinctUntilChanged()) { rows, listed ->
            listed + rows.associate { it.fruitId to it.over(listed[it.fruitId] ?: FruitMark()) }
        }.flowOn(dispatcher)

    private fun FruitMarkEntity.over(listed: FruitMark) = listed.copy(
        value = value ?: listed.value,
        permanentValue = permanentValue ?: listed.permanentValue,
        valuedAt = valuedAt,
        wished = wished,
    )

    /** Without a value, or with the same one, [id] goes back to the table. */
    suspend fun setValues(id: String, value: Long?, permanentValue: Long?) = withContext(dispatcher) {
        val listed = values.value.table.marks[id]
        val own = value.takeIf { it != listed?.value }
        val ownPermanent = permanentValue.takeIf { it != listed?.permanentValue }
        dao.change(id) {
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
