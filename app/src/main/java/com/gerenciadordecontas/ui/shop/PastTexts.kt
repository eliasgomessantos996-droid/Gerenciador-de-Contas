package com.gerenciadordecontas.ui.shop

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Count
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.everyText
import com.gerenciadordecontas.ui.percentText

val Shop.title: Int
    @StringRes get() = when (this) {
        Shop.NORMAL -> R.string.shop_normal_section
        Shop.MIRAGE -> R.string.shop_mirage_section
    }

/** "Aparece em 4,2% das trocas, mais ou menos uma vez a cada 4 dias", or why there is no such number. */
@Composable
fun chanceText(count: Count, shop: Shop): String {
    val share = count.share
    return when {
        share != null -> stringResource(R.string.chance_shop_share, percentText(share), everyText((shop.cycleMs / share).toLong()))
        count.times == 0 -> stringResource(R.string.chance_shop_never)
        else -> pluralStringResource(R.plurals.chance_shop_too_rare, count.times, count.times)
    }
}

/** "Na loja agora" or "Última vez há 9 dias". */
@Composable
fun lastTimeText(last: SaleTime, now: Long): String =
    if (now < last.until) stringResource(R.string.past_now) else stringResource(R.string.past_last, agoText(now - last.until))
