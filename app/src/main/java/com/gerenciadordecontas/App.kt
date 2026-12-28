package com.gerenciadordecontas

import android.app.Application
import com.gerenciadordecontas.alarm.ShopNotices
import com.gerenciadordecontas.alarm.SystemReadyNotices
import com.gerenciadordecontas.alarm.createNoticeChannels
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.data.AppDatabase
import com.gerenciadordecontas.data.KeystoreVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class App : Application() {

    /** For work that must finish even if the screen that asked for it is closed. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository: AccountRepository by lazy {
        AccountRepository(AppDatabase.open(this).accounts(), KeystoreVault(), SystemReadyNotices(this))
    }

    val shop: ShopNotices by lazy { ShopNotices(this) }

    override fun onCreate() {
        super.onCreate()
        createNoticeChannels(this)
    }
}
