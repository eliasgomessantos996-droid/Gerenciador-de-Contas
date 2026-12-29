package com.gerenciadordecontas.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.domain.ValueTable
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Immutable
data class ValuesState(
    /** The last one that was read, or the one that comes with the app while there is no other. */
    val table: ValueTable = ValueList.table,
    val isReading: Boolean = false,
    /** Why the last attempt gave nothing. */
    val problem: SiteProblem? = null,
)

/** What everything is worth among players. The last table that was read stays on the phone, to be there without internet. */
class ValueRepository(
    context: Context,
    private val download: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val saved = context.getSharedPreferences("valores", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(ValuesState(saved.getString(SAVED, null)?.let(::read) ?: ValueList.table))
    val state: StateFlow<ValuesState> = mutableState.asStateFlow()

    private val oneAtATime = Mutex()

    /** Reads the page, unless the table is still good. */
    suspend fun refresh(askedByUser: Boolean = false) {
        oneAtATime.withLock {
            val known = state.value
            val goodFor = if (askedByUser || known.problem != null) MIN_INTERVAL_MS else GOOD_FOR_MS
            if (known.table.readAt != null && now() - known.table.readAt in 0 until goodFor) return
            mutableState.update { it.copy(isReading = true) }
            var result = known
            try {
                result = withContext(dispatcher) { attempt(known.table) }
            } finally {
                mutableState.value = result.copy(isReading = false) // Also when the screen that asked for it is closed halfway.
            }
        }
    }

    private fun attempt(known: ValueTable): ValuesState = try {
        val table = ValuesPage.parse(download(), readAt = now())
        if (table == null) {
            ValuesState(known, problem = SiteProblem.NOT_UNDERSTOOD)
        } else {
            saved.edit { putString(SAVED, write(table)) }
            ValuesState(ValueList.table + table)
        }
    } catch (_: IOException) {
        ValuesState(known, problem = SiteProblem.NO_ANSWER)
    } catch (_: SecurityException) { // Some systems let the user take the internet away from an app.
        ValuesState(known, problem = SiteProblem.NO_ANSWER)
    }

    /** Keeps the table up to date for as long as somebody is using the app. */
    suspend fun follow() {
        var misses = 0
        while (true) {
            refresh()
            val (table, _, problem) = state.value
            if (problem == null && table.readAt != null) {
                misses = 0
                val goodFor = (table.readAt + GOOD_FOR_MS - now()).coerceIn(MIN_INTERVAL_MS, GOOD_FOR_MS)
                // In the meantime, the user may ask for it and get nothing.
                withTimeoutOrNull(goodFor) { state.first { it.problem != null } } ?: continue
            }
            delay(retries[misses.coerceAtMost(retries.lastIndex)])
            misses++
        }
    }

    // --- What stays on the phone

    @Serializable
    private data class Saved(val readAt: Long, val normal: Map<String, SavedValue>, val permanent: Map<String, SavedValue>)

    @Serializable
    private data class SavedValue(val value: Long, val trend: Trend? = null, val demand: Demand? = null)

    private fun write(table: ValueTable): String {
        fun values(all: Map<String, ListedValue>) = all.mapValues { (_, listed) -> SavedValue(listed.value, listed.trend, listed.demand) }
        return Json.encodeToString(Saved(checkNotNull(table.readAt), values(table.normal), values(table.permanent)))
    }

    private fun read(text: String): ValueTable? = try {
        val content = Json.decodeFromString<Saved>(text)
        fun values(all: Map<String, SavedValue>) =
            all.mapValues { (_, saved) -> ListedValue(saved.value, saved.trend, saved.demand, ListedValue.Source.VULCAN) }
        ValueList.table + ValueTable(values(content.normal), values(content.permanent), content.readAt)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        private const val SAVED = "lido"

        /** The site renews the page twice an hour. */
        const val GOOD_FOR_MS = 30 * 60_000L

        private const val MIN_INTERVAL_MS = 15_000L

        /** How long to wait after each attempt that brought nothing. */
        private val retries = listOf(30_000L, 60_000L, 2 * 60_000L, 5 * 60_000L, 10 * 60_000L)
    }
}
