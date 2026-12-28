package com.gerenciadordecontas

import android.app.Application
import com.gerenciadordecontas.alarm.PresentNotices
import com.gerenciadordecontas.alarm.ShopNotices
import com.gerenciadordecontas.alarm.SystemReadyNotices
import com.gerenciadordecontas.alarm.createNoticeChannels
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.data.AppDatabase
import com.gerenciadordecontas.data.FruitMarkRepository
import com.gerenciadordecontas.data.KeystoreVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {

    /** For work that must finish even if the screen that asked for it is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.open(this) }

    val repository: AccountRepository by lazy {
        AccountRepository(database.accounts(), KeystoreVault(), SystemReadyNotices(this))
    }

    val marks: FruitMarkRepository by lazy { FruitMarkRepository(database.fruitMarks()) }

    val shop: ShopNotices by lazy { ShopNotices(this) }

    val presents: PresentNotices by lazy { PresentNotices(this) }

    override fun onCreate() {
        super.onCreate()
        createNoticeChannels(this)
    }

    /** Sets again the alarms of what happens in the game at fixed hours. The ones of the accounts are up to [repository]. */
    fun scheduleGameNotices() {
        shop.schedule()
        presents.schedule()
    }
}
