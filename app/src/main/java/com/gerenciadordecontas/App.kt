package com.gerenciadordecontas

import android.app.Application
import com.gerenciadordecontas.alarm.PresentNotices
import com.gerenciadordecontas.alarm.ShopNotices
import com.gerenciadordecontas.alarm.SpinNotice
import com.gerenciadordecontas.alarm.StockWatch
import com.gerenciadordecontas.alarm.SystemReadyNotices
import com.gerenciadordecontas.alarm.createNoticeChannels
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.data.AppDatabase
import com.gerenciadordecontas.data.FruitMarkRepository
import com.gerenciadordecontas.data.HistoryDatabase
import com.gerenciadordecontas.data.HistoryRepository
import com.gerenciadordecontas.data.KeystoreVault
import com.gerenciadordecontas.data.StockPage
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.data.ValueRepository
import com.gerenciadordecontas.data.ValuesPage
import com.gerenciadordecontas.data.VulcanSite
import com.gerenciadordecontas.data.Wallet
import com.gerenciadordecontas.domain.parsePastSales
import com.gerenciadordecontas.ui.spin.SpinWindow
import com.gerenciadordecontas.widget.AccountWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

open class App : Application() {

    /** For work that must finish even if the screen that asked for it is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val database by lazy { AppDatabase.open(this) }

    val spin: SpinNotice by lazy { SpinNotice(this) }

    /** Asks over the game which fruit came out. */
    val spinWindow: SpinWindow by lazy { SpinWindow(this) }

    val notices: SystemReadyNotices by lazy { SystemReadyNotices(this, spin) }

    val repository: AccountRepository by lazy { AccountRepository(database.accounts(), KeystoreVault(), notices) }

    val values: ValueRepository by lazy { ValueRepository(this, { download(ValuesPage.ADDRESS) }) }

    val marks: FruitMarkRepository by lazy { FruitMarkRepository(database.fruitMarks(), values.state) }

    val history: HistoryRepository by lazy {
        HistoryRepository(
            HistoryDatabase.open(this).history(),
            loadPast = { resources.openRawResource(R.raw.stock_history).bufferedReader().useLines(::parsePastSales) },
        )
    }

    val stock: StockRepository by lazy { StockRepository(this, { download(StockPage.ADDRESS) }, onRead = history::record) }

    /** Everything that comes from the internet. The tests give pages of their own. */
    protected open fun download(address: String): String = VulcanSite.download(address)

    val shop: ShopNotices by lazy { ShopNotices(this, stock) }

    val wallet: Wallet by lazy { Wallet(this) }

    val watch: StockWatch by lazy { StockWatch(this, stock) }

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

    /** Puts back what the system may have dropped. The alarms of the accounts are up to [repository]. */
    suspend fun restoreNotices() {
        shop.schedule()
        watch.schedule()
        presents.schedule()
        spin.restore(repository.accounts.first())
    }
}
