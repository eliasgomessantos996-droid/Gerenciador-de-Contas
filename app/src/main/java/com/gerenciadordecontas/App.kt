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
import com.gerenciadordecontas.data.StockPage
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.widget.AccountWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class App : Application() {

    /** For work that must finish even if the screen that asked for it is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.open(this) }

    val repository: AccountRepository by lazy {
        AccountRepository(database.accounts(), KeystoreVault(), SystemReadyNotices(this))
    }

    val marks: FruitMarkRepository by lazy { FruitMarkRepository(database.fruitMarks()) }

    val stock: StockRepository by lazy { StockRepository(this, ::downloadStock) }

    /** The only thing that comes from the internet. The tests give a page of their own. */
    protected open fun downloadStock(): String = StockPage.download()

    val shop: ShopNotices by lazy { ShopNotices(this, stock) }

    val presents: PresentNotices by lazy { PresentNotices(this) }

    val widgets: AccountWidgets by lazy { AccountWidgets(this, repository.accounts) }

    private val widgetUpdates = scope.launch(start = CoroutineStart.LAZY) { repository.accounts.collect(widgets::draw) }

    override fun onCreate() {
        super.onCreate()
        createNoticeChannels(this)
    }

    /** From now on, any change in the accounts also shows in the widget. With the app closed, the receivers see to it. */
    fun keepWidgetsUpdated() {
        widgetUpdates.start()
    }

    /** Sets again the alarms of what happens in the game at fixed hours. The ones of the accounts are up to [repository]. */
    fun scheduleGameNotices() {
        shop.schedule()
        presents.schedule()
    }
}
