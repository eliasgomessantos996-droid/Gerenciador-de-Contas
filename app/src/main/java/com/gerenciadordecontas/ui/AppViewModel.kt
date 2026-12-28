package com.gerenciadordecontas.ui

import android.content.ContentResolver
import android.content.res.Resources
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.ShopNotices
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.data.BackupAccount
import com.gerenciadordecontas.data.BackupFile
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Fruit
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A short text at the bottom of the screen, with "Desfazer" when there is an [undo].
 *
 * @param rolled the account that has just rolled, to offer registering the fruit that came out.
 */
class Message(val undo: (() -> Unit)? = null, val rolled: Account? = null, val text: (Resources) -> String)

class AppViewModel(
    private val repository: AccountRepository,
    private val shop: ShopNotices,
    private val files: ContentResolver,
) : ViewModel() {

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
            val before = repository.markRolled(account.id)
            sayCooldownChanged(account, before, R.string.counting, rolled = true)
        }
    }

    fun setRemaining(account: Account, remainingMs: Long) {
        viewModelScope.launch {
            val before = repository.setRemaining(account.id, remainingMs)
            sayCooldownChanged(account, before, if (remainingMs == 0L) R.string.released else R.string.time_adjusted)
        }
    }

    private fun sayCooldownChanged(
        account: Account,
        before: AccountRepository.CooldownState?,
        @StringRes text: Int,
        rolled: Boolean = false,
    ) {
        if (before == null) return // The account was deleted in the meantime.
        say(
            undo = { viewModelScope.launch { repository.setCooldown(account.id, before) } },
            rolled = account.takeIf { rolled },
        ) { it.getString(text, account.name) }
    }

    // --- Shop

    /** The changes of the shop that the user wants to hear about, by position in the day. */
    val shopNotices: StateFlow<Set<Int>> = shop.chosen

    fun chooseShopNotices(changes: Set<Int>) = shop.choose(changes)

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

    fun addRolledFruit(account: Account, fruit: Fruit) {
        changeFruit(account.id, fruit, +1)
        say(undo = { changeFruit(account.id, fruit, -1) }) { it.getString(R.string.fruit_added, fruit.name, account.name) }
    }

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
        val done = withContext(Dispatchers.IO) {
            try {
                // "wt" cuts what was in the file before, in case the user chose to overwrite one.
                files.openOutputStream(target, "wt")?.use { it.write(BackupFile.write(accounts, password)) } != null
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
        val accounts: List<BackupAccount> = try {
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
        val added = repository.import(accounts).added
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

    fun say(undo: (() -> Unit)? = null, rolled: Account? = null, text: (Resources) -> String) {
        messageQueue.trySend(Message(undo, rolled, text))
    }
}
