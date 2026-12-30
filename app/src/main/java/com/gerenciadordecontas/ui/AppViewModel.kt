package com.gerenciadordecontas.ui

import android.content.res.Resources
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gerenciadordecontas.App
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.work
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.data.Backup
import com.gerenciadordecontas.data.BackupFile
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.data.ValuesState
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Presents
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.RollStats
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.ui.spin.SpinWindow
import com.gerenciadordecontas.ui.theme.color
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A short text at the bottom of the screen, with "Desfazer" when there is an [undo], and maybe what to do [next]. */
class Message(val undo: (() -> Unit)? = null, val next: Next? = null, val text: (Resources) -> String) {

    sealed interface Next {
        /** To say which fruit the account got. */
        data class WhichFruit(val account: Account) : Next

        /** To say that the fruit was not stored after all. */
        class ThrewAway(val confirm: () -> Unit) : Next

        /** To be told when a fruit gets to one of the shops. */
        class ShopNotice(val turnOn: () -> Unit) : Next

        /** To let the app show notifications. */
        data object TurnOnNotices : Next
    }
}

class AppViewModel(app: App) : ViewModel() {

    private val repository = app.repository
    private val fruitMarks = app.marks
    private val stockReader = app.stock
    private val valueReader = app.values
    private val shop = app.shop
    private val wallet = app.wallet
    private val presentNotices = app.presents
    private val readyNotices = app.notices
    private val spin = app.spin
    private val widgets = app.widgets
    private val shopBoard = app.board
    private val files = app.contentResolver

    /**
     * Null until the database answers; the splash screen stays until then. It is read right away, without waiting
     * for a screen to ask for it, because no screen is drawn before the splash is gone.
     */
    val accounts: StateFlow<List<Account>?> = repository.accounts.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val messageQueue = Channel<Message>(Channel.BUFFERED)
    val messages: Flow<Message> = messageQueue.receiveAsFlow()

    // --- Countdown

    fun markRolled(account: Account) {
        viewModelScope.launch {
            val change = repository.markRolled(account.id)
            sayCooldownChanged(account, change, R.string.counting, Message.Next.WhichFruit(account))
        }
    }

    fun setRemaining(account: Account, remainingMs: Long) {
        viewModelScope.launch {
            val change = repository.setRemaining(account.id, remainingMs)
            sayCooldownChanged(account, change, if (remainingMs == 0L) R.string.released else R.string.time_adjusted)
        }
    }

    private fun sayCooldownChanged(
        account: Account,
        change: AccountRepository.CooldownChange?,
        @StringRes text: Int,
        next: Message.Next? = null,
    ) {
        if (change == null) return // The account was deleted in the meantime.
        say({ viewModelScope.launch { repository.undo(account.id, change) } }, next) { it.getString(text, account.name) }
    }

    // --- Rolling a fruit right now

    /** The account that is waiting in the notification bar to be marked as done, by id. */
    val spinning: StateFlow<Long?> = spin.accountId

    val spinWindow: SpinWindow = app.spinWindow

    fun startSpin(account: Account) = spin.start(account.id, account.name)

    fun saySpinStarted(account: Account) = say { it.getString(R.string.spin_started, account.name) }

    fun sayNoticesNeeded() = say(next = Message.Next.TurnOnNotices) { it.getString(R.string.spin_needs_notices) }

    fun stopSpin(account: Account) {
        spin.stop(account.id)
        say { it.getString(R.string.spin_stopped, account.name) }
    }

    // --- Rolls

    val rollStats: StateFlow<RollStats> = repository.rollStats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RollStats())

    /** The rolls of the last [ROLL_DAYS] days, the latest first. Null until the database answers. */
    val rolls: StateFlow<List<Roll>?> = repository.rolls(from = System.currentTimeMillis() - ROLL_DAYS * DAY_MS)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The answer to "which fruit came out?" for the last roll of the account. */
    fun registerFruit(account: Account, fruit: Fruit, kept: Boolean) {
        viewModelScope.launch {
            val change = repository.registerFruit(account.id, fruit.id, kept) ?: return@launch
            val next = Message.Next.ThrewAway { registerFruit(account, fruit, kept = false) }.takeIf { kept }
            say({ undo(change) }, next) {
                it.getString(if (kept) R.string.fruit_added else R.string.fruit_thrown_away, fruit.name, account.name)
            }
        }
    }

    fun setFruit(roll: Roll, fruit: Fruit, kept: Boolean) {
        viewModelScope.launch {
            val change = repository.setFruit(roll.id, fruit.id, kept) ?: return@launch
            say({ undo(change) }) { it.getString(R.string.roll_changed) }
        }
    }

    fun delete(roll: Roll) {
        viewModelScope.launch {
            val change = repository.deleteRoll(roll.id) ?: return@launch
            say({ undo(change) }) { it.getString(R.string.roll_deleted) }
        }
    }

    private fun undo(change: AccountRepository.RollChange) {
        viewModelScope.launch { change.undo() }
    }

    // --- Shop

    /** What the shops were selling the last time somebody looked. */
    val stock: StateFlow<StockState> = stockReader.state

    /** Keeps [stock] up to date until it is cancelled. */
    suspend fun followStock() = stockReader.follow()

    fun refreshStock() {
        viewModelScope.launch { stockReader.refresh(askedByUser = true) }
    }

    /** What the shops have sold and what to expect from them. Null until it is all read. */
    val shopPast: StateFlow<ShopPast?> =
        combine(app.history.history, stockReader.state.map { it.stocks?.seen.orEmpty() }.distinctUntilChanged(), ::ShopPast)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The changes of each shop that the user wants to hear about, by position in the day. */
    val shopNotices: StateFlow<Map<Shop, Set<Int>>> = shop.chosen

    fun chooseShopNotices(shop: Shop, changes: Set<Int>) = this.shop.choose(shop, changes)

    val shopNoticeOptions: StateFlow<ShopNoticeOptions> = shop.options

    fun chooseShopNoticeOptions(options: ShopNoticeOptions) = shop.choose(options)

    /** How much beli the user has in the game. Null if they never typed it. */
    val beli: StateFlow<Long?> = wallet.beli

    fun setBeli(beli: Long?) = wallet.set(beli)

    // --- Christmas presents

    val presents: StateFlow<Presents.Choice> = presentNotices.choice

    fun choosePresents(choice: Presents.Choice) = presentNotices.choose(choice)

    // --- Accounts

    suspend fun password(id: Long): AccountRepository.Password = repository.password(id)

    /** False when another account already has this name. */
    suspend fun save(id: Long?, name: String, password: String, notes: String, color: Int): Boolean {
        repository.save(id, name, password, notes, color) ?: return false
        say { it.getString(R.string.account_saved, name.trim()) }
        return true
    }

    fun delete(account: Account) {
        viewModelScope.launch {
            repository.delete(account.id)
            say { it.getString(R.string.account_deleted, account.name) }
        }
    }

    // --- Fruits

    fun changeFruit(accountId: Long, fruit: Fruit, delta: Int) {
        viewModelScope.launch { repository.changeFruit(accountId, fruit.id, delta) }
    }

    /** The table of trade values, the last time somebody looked. */
    val values: StateFlow<ValuesState> = valueReader.state

    /** Keeps [values] up to date until it is cancelled. */
    suspend fun followValues() = valueReader.follow()

    fun refreshValues() {
        viewModelScope.launch { valueReader.refresh(askedByUser = true) }
    }

    /** What each fruit is worth and whether the user wants it, by id. Empty until the database answers, as [accounts]. */
    val marks: StateFlow<Map<String, FruitMark>> = fruitMarks.marks.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setValues(item: Tradable, value: Long?, permanentValue: Long?) {
        viewModelScope.launch { fruitMarks.setValues(item.id, value, permanentValue) }
    }

    fun setWished(fruit: Fruit, wished: Boolean) {
        viewModelScope.launch { fruitMarks.setWished(fruit.id, wished) }
    }

    /** What the heart is for. A mutation gets none of this, because the shop has none. */
    fun sayWished(fruit: Fruit) {
        when {
            fruit !in FruitCatalog.sold -> Unit
            shopNotices.value.values.any { it.isNotEmpty() } -> say { it.getString(R.string.wish_reminder, fruit.name) }
            else -> say(next = Message.Next.ShopNotice { Shop.entries.forEach { shop.choose(it, it.everyChange) } }) {
                it.getString(R.string.wish_reminder_off, fruit.name)
            }
        }
    }

    /** Asks the home screen to add the widget of the shops. False when it has to be added there by hand. */
    fun addShopWidget(): Boolean = shopBoard.requestPin()

    // --- Settings

    /** Shows the notification of an account that does not exist. */
    fun testNotice(name: String) = readyNotices.show(accountId = 0, name, System.currentTimeMillis())

    /** Asks the home screen to add the widget. False when it has to be added there by hand. */
    fun addWidget(): Boolean = widgets.requestPin()

    // --- Backup

    sealed interface BackupState {
        data object Idle : BackupState
        data object Working : BackupState
        data object WrongPassword : BackupState
        data object Done : BackupState
    }

    private val mutableBackupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = mutableBackupState.asStateFlow()

    fun resetBackupState() {
        mutableBackupState.value = BackupState.Idle
    }

    fun exportBackup(target: Uri, password: String) = backup {
        val accounts = repository.export()
        val content = Backup(accounts, fruitMarks.export())
        val done = withContext(Dispatchers.IO) {
            try {
                // "wt" cuts what was in the file before, in case the user chose to overwrite one.
                files.openOutputStream(target, "wt")?.use { it.write(BackupFile.write(content, password)) } != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        if (done) {
            say { it.getQuantityString(R.plurals.backup_saved, accounts.size, accounts.size) }
        } else {
            say { it.getString(R.string.backup_failed) }
        }
        BackupState.Done
    }

    fun importBackup(source: Uri, password: String) = backup {
        val content = try {
            withContext(Dispatchers.IO) {
                val file = files.openInputStream(source)?.use { it.readBytes() } ?: throw IOException()
                BackupFile.read(file, password)
            }
        } catch (_: BackupFile.WrongPassword) {
            return@backup BackupState.WrongPassword
        } catch (_: BackupFile.NotABackup) {
            say { it.getString(R.string.backup_not_valid) }
            return@backup BackupState.Done
        } catch (_: IOException) {
            say { it.getString(R.string.backup_read_failed) }
            return@backup BackupState.Done
        } catch (_: SecurityException) {
            say { it.getString(R.string.backup_read_failed) }
            return@backup BackupState.Done
        }
        fruitMarks.import(content.marks)
        val added = repository.import(content.accounts).added
        say {
            if (added == 0) it.getString(R.string.backup_nothing_new)
            else it.getQuantityString(R.plurals.backup_restored, added, added)
        }
        BackupState.Done
    }

    private fun backup(work: suspend () -> BackupState) {
        if (mutableBackupState.value == BackupState.Working) return
        mutableBackupState.value = BackupState.Working
        viewModelScope.launch { mutableBackupState.value = work() }
    }

    fun say(undo: (() -> Unit)? = null, next: Message.Next? = null, text: (Resources) -> String) {
        messageQueue.trySend(Message(undo, next, text))
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val ROLL_DAYS = 31
    }
}
