package com.gerenciadordecontas.ui.spin

import com.gerenciadordecontas.App
import com.gerenciadordecontas.data.AccountRepository.CooldownChange
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitMark
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A roll that was marked as done in a notification and is waiting for the user to say which fruit came out. */
class SpinQuestion private constructor(
    private val app: App,
    /** As it was when the question was asked. */
    val account: Account,
    /** Null when it had already been marked before, so this has nothing to undo. */
    private val change: CooldownChange?,
) {
    /** The account with everything that the answers put in it. */
    val latest: Flow<Account?> = app.repository.accounts.map { all -> all.firstOrNull { it.id == account.id } }

    val marks: Flow<Map<String, FruitMark>> = app.marks.marks

    val canUndo: Boolean get() = change != null

    fun answer(fruit: Fruit, kept: Boolean) = work { app.repository.registerFruit(account.id, fruit.id, kept) }

    /** The user was too quick: the account is available again, and its notification goes back to the bar. */
    fun notYet() = work {
        app.repository.undo(account.id, change ?: return@work)
        app.spin.start(account.id, account.name)
        app.widgets.refresh()
    }

    private var last: Job? = null

    /** One thing after the other, in the order the user did them, and to the end even if the window closes. */
    private fun work(block: suspend () -> Unit) {
        val before = last
        last = app.scope.launch {
            before?.join()
            block()
        }
    }

    companion object {
        private val turn = Mutex()

        /** Marks the account as done. Null when it no longer exists. */
        suspend fun markDone(app: App, accountId: Long): SpinQuestion? = turn.withLock {
            val account = app.repository.accounts.first().firstOrNull { it.id == accountId }
            if (account == null) {
                app.notices.clear(accountId)
                return null
            }
            // A second tap, while the notification was still on its way out, must not start the 2 hours again.
            val isReady = Cooldown.isReady(account.readyAt, System.currentTimeMillis())
            val change = if (isReady) app.repository.markRolled(accountId) else null
            app.widgets.refresh()
            SpinQuestion(app, account, change)
        }
    }
}
