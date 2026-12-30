package com.gerenciadordecontas.ui.shop

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Count
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.domain.SaleTime
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.StockGrade
import com.gerenciadordecontas.ui.agoText
import com.gerenciadordecontas.ui.dayText
import com.gerenciadordecontas.ui.everyText
import com.gerenciadordecontas.ui.fullDayText
import com.gerenciadordecontas.ui.hourText
import com.gerenciadordecontas.ui.percentText
import com.gerenciadordecontas.ui.theme.color
import kotlin.math.roundToInt

val Shop.title: Int
    @StringRes get() = when (this) {
        Shop.NORMAL -> R.string.shop_normal_section
        Shop.MIRAGE -> R.string.shop_mirage_section
    }

/** The colour of the marks of a chart. The ones of the cards look the same to who does not see red or green. */
val Shop.mark: Color
    get() = when (this) {
        Shop.NORMAL -> Color(0xFF3AA5E5)
        Shop.MIRAGE -> Color(0xFF8A55D8)
    }

internal const val DAY_MS = 24 * 60 * 60 * 1000L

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

/** For a fruit that is in none of the shops: the [last] time it was, and whether it still comes. */
@Composable
internal fun awayText(fruit: Fruit, last: SaleTime?, past: ShopPast, now: Long): String = when {
    last == null -> stringResource(R.string.past_never)
    past.isGone(fruit, now) -> stringResource(R.string.past_gone, agoText(now - last.until))
    else -> lastTimeText(last, now)
}

/** Which of the shops have it right now. */
internal val Set<Shop>.whereNow: Int
    @StringRes get() = when {
        size > 1 -> R.string.past_now_both
        Shop.MIRAGE in this -> R.string.past_now_mirage
        else -> R.string.past_now_normal
    }

/** Null when it was one of the two. */
internal val Shop?.where: Int
    @StringRes get() = when (this) {
        Shop.NORMAL -> R.string.in_normal
        Shop.MIRAGE -> R.string.in_mirage
        null -> R.string.in_either
    }

/** "28/12, 13h". */
@Composable
internal fun momentText(time: Long, now: Long): String = stringResource(R.string.moment, dateText(time, now), hourText(time))

/** "28/12" or, when the year is no longer obvious, "28/12/25". */
internal fun dateText(time: Long, now: Long): String = if (now - time < OBVIOUS_YEAR_DAYS * DAY_MS) dayText(time) else fullDayText(time)

private const val OBVIOUS_YEAR_DAYS = 300

internal val StockGrade.label: Int
    @StringRes get() = when (this) {
        StockGrade.COMMON -> R.string.grade_common
        StockGrade.GOOD -> R.string.grade_good
        StockGrade.GREAT -> R.string.grade_great
        StockGrade.RARE -> R.string.grade_rare
        StockGrade.EXTREMELY_RARE -> R.string.grade_extremely_rare
    }

/** The colours of the game, from the most ordinary to the rarest. */
internal val StockGrade.color: Color get() = Rarity.entries[ordinal].color

/** "Só 1 em cada 140 trocas traz algo assim". The [share] goes from 0 to 1. */
@Composable
internal fun gradeText(share: Double): String {
    val oneIn = if (share > 0) (1 / share).roundToInt() else 0
    return when {
        oneIn == 0 -> stringResource(R.string.grade_never)
        oneIn == 1 -> stringResource(R.string.grade_most)
        share < 0.05 -> stringResource(R.string.grade_only_one_in, oneIn)
        else -> stringResource(R.string.grade_one_in, oneIn)
    }
}
