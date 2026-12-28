package com.gerenciadordecontas.data

import com.gerenciadordecontas.domain.FruitMark
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** The trade values that the user typed and the fruits they are looking for. */
class FruitMarkRepository(
    private val dao: FruitMarkDao,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** By fruit id. */
    val marks: Flow<Map<String, FruitMark>> = dao.observeAll()
        .map { rows -> rows.associate { it.fruitId to FruitMark(it.value, it.permanentValue, it.valuedAt, it.wished) } }
        .flowOn(dispatcher)

    suspend fun setValues(fruitId: String, value: Long?, permanentValue: Long?) = withContext(dispatcher) {
        dao.change(fruitId) {
            it.copy(value = value, permanentValue = permanentValue, valuedAt = now().takeIf { value != null || permanentValue != null })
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
