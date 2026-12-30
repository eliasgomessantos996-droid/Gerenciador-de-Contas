package com.gerenciadordecontas.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How much beli the user has in the game, typed by hand, to tell what they can buy. */
class Wallet(context: Context) {
    private val saved = context.getSharedPreferences("loja", Context.MODE_PRIVATE)
    private val mutableBeli = MutableStateFlow(saved.getLong(BELI, 0).takeIf { it > 0 })

    /** Null until the user types it. */
    val beli: StateFlow<Long?> = mutableBeli.asStateFlow()

    fun set(beli: Long?) {
        mutableBeli.value = beli
        saved.edit { if (beli == null) remove(BELI) else putLong(BELI, beli) }
    }

    private companion object {
        const val BELI = "beli"
    }
}
