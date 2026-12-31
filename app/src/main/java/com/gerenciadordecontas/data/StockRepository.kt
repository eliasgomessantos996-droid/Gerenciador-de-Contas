package com.gerenciadordecontas.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import com.gerenciadordecontas.domain.Freshness
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Seen
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.Stocks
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
data class StockState(
    /** The last thing that was read, which may be from hours ago. */
    val stocks: Stocks? = null,
    val isReading: Boolean = false,
    /** Why the last attempt gave nothing. */
    val problem: SiteProblem? = null,
) {
    fun freshness(shop: Shop, now: Long): Freshness = stocks?.freshness(shop, now) ?: Freshness.UNKNOWN
}

/** What the shops of the game are selling. The last thing that was read stays on the phone, to be there without internet. */
class StockRepository(
    context: Context,
    private val download: () -> String,
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Gets everything that is read, and only what is read. */
    private val onRead: suspend (Stocks) -> Unit = {},
) {
    private val saved = context.getSharedPreferences("estoque", Context.MODE_PRIVATE)
    private val mutableState = MutableStateFlow(StockState(saved.getString(SAVED, null)?.let(::read)))
    val state: StateFlow<StockState> = mutableState.asStateFlow()

    private val oneAtATime = Mutex()

    /** Reads the page, unless what is known is still good. The answer is the best there is, which may be old. */
    suspend fun refresh(askedByUser: Boolean = false): Stocks? = oneAtATime.withLock {
        val known = state.value.stocks
        if (known != null) {
            // Without the counts of the site, what is known was read by a version of the app that did not look at them.
            val isGood = known.isCurrent(now()) && known.seen.isNotEmpty() && state.value.problem == null
            val goodFor = if (isGood && !askedByUser) GOOD_FOR_MS else MIN_INTERVAL_MS
            if (now() - known.readAt in 0 until goodFor) return known
        }
        mutableState.update { it.copy(isReading = true) }
        var result = state.value
        try {
            result = withContext(dispatcher) { attempt(known) }
        } finally {
            mutableState.value = result.copy(isReading = false) // Also when the screen that asked for it is closed halfway.
        }
        return result.stocks
    }

    private suspend fun attempt(known: Stocks?): StockState = try {
        val page = download()
        val readAt = now()
        val shops = StockPage.parse(page).mapValues { (_, stock) -> stock.copy(seenAt = readAt) }
        val read = Stocks(readAt, shops, seen = StockPage.seen(page))
        if (read.shops.isEmpty()) {
            StockState(known, problem = SiteProblem.NOT_UNDERSTOOD)
        } else {
            onRead(read)
            val stocks = read.copy(shops = known?.shops.orEmpty() + read.shops, seen = read.seen.ifEmpty { known?.seen.orEmpty() })
            saved.edit { putString(SAVED, write(stocks)) }
            StockState(stocks, problem = SiteProblem.NOT_UNDERSTOOD.takeIf { read.shops.size < Shop.entries.size })
        }
    } catch (_: IOException) {
        StockState(known, problem = SiteProblem.NO_ANSWER)
    } catch (_: SecurityException) { // Some systems let the user take the internet away from an app.
        StockState(known, problem = SiteProblem.NO_ANSWER)
    }

    /** Keeps the stock up to date for as long as somebody is looking at it: reads it now and after each change. */
    suspend fun follow() {
        var misses = 0
        while (true) {
            if (refresh()?.isCurrent(now()) == true && state.value.problem == null) {
                misses = 0
                val goodFor = (Shop.entries.minOf { it.nextChange(now()) } + SETTLE_MS - now()).coerceAtMost(GOOD_FOR_MS)
                // In the meantime, the user may ask for it and get nothing.
                withTimeoutOrNull(goodFor) { state.first { it.problem != null } } ?: continue
            }
            delay(retries[misses.coerceAtMost(retries.lastIndex)])
            misses++
        }
    }

    // --- What stays on the phone

    @Serializable
    private data class Saved(
        val readAt: Long,
        val shops: Map<Shop, SavedStock>,
        /** Not there in what was saved before version 1.5.0. */
        val seen: Map<String, SavedSeen> = emptyMap(),
    )

    @Serializable
    private data class SavedStock(
        val changedAt: Long,
        val fruits: List<String>,
        val previous: List<String>,
        val unknown: List<String>,
        /** Not there in what was saved before version 1.5.1. */
        val seenAt: Long = changedAt,
    )

    @Serializable
    private data class SavedSeen(val until: Long?, val times: Map<Shop, Int>)

    private fun write(stocks: Stocks): String = Json.encodeToString(
        Saved(
            stocks.readAt,
            stocks.shops.mapValues { (_, stock) ->
                SavedStock(stock.changedAt, stock.fruits.map { it.id }, stock.previous.map { it.id }, stock.unknown, stock.seenAt)
            },
            stocks.seen.mapValues { (_, seen) -> SavedSeen(seen.until, seen.times) },
        ),
    )

    private fun read(text: String): Stocks? = try {
        val content = Json.decodeFromString<Saved>(text)
        Stocks(
            content.readAt,
            content.shops.mapValues { (_, stock) ->
                Stock(
                    stock.changedAt,
                    fruits = stock.fruits.mapNotNull(FruitCatalog::find),
                    previous = stock.previous.mapNotNull(FruitCatalog::find),
                    unknown = stock.unknown,
                    seenAt = stock.seenAt,
                )
            },
            content.seen.mapValues { (_, seen) -> Seen(seen.until, seen.times) },
        )
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        private const val SAVED = "lido"

        /** The site needs a moment to notice that the shop has changed. */
        const val SETTLE_MS = 20_000L

        /** The site itself only looks at the game twice a minute. */
        private const val MIN_INTERVAL_MS = 15_000L

        /** The game rarely changes the shop outside the usual hours, but it has happened. */
        private const val GOOD_FOR_MS = 30 * 60_000L

        /** How long to wait after each attempt that brought nothing new. */
        private val retries = listOf(20_000L, 20_000L, 40_000L, 60_000L, 120_000L)
    }
}
