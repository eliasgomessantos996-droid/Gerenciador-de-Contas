package com.gerenciadordecontas.ui.shop

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

internal val Shop.guide: Int
    @StringRes get() = when (this) {
        Shop.NORMAL -> R.string.dealer_guide
        Shop.MIRAGE -> R.string.mirage_guide
    }

private class Tip(@param:DrawableRes val icon: Int, @param:StringRes val title: Int, @param:StringRes val text: Int)

private val dealers = listOf(
    Tip(R.drawable.ic_shop, R.string.dealer_first_sea, R.string.dealer_first_sea_text),
    Tip(R.drawable.ic_shop, R.string.dealer_second_sea, R.string.dealer_second_sea_text),
    Tip(R.drawable.ic_shop, R.string.dealer_third_sea, R.string.dealer_third_sea_text),
    Tip(R.drawable.ic_explore, R.string.dealer_same, R.string.dealer_same_text),
    Tip(R.drawable.ic_danger, R.string.dealer_careful, R.string.dealer_careful_text),
)

private val island = listOf(
    Tip(R.drawable.ic_boat, R.string.mirage_where, R.string.mirage_where_text),
    Tip(R.drawable.ic_crew, R.string.mirage_group, R.string.mirage_group_text),
    Tip(R.drawable.ic_moon, R.string.mirage_when, R.string.mirage_when_text),
    Tip(R.drawable.ic_hourglass, R.string.mirage_stays, R.string.mirage_stays_text),
    Tip(R.drawable.ic_fog, R.string.mirage_dealer, R.string.mirage_dealer_text),
    Tip(R.drawable.ic_shop, R.string.mirage_same, R.string.mirage_same_text),
)

/** Where in the game the fruits of [shop] are sold. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShopGuide(shop: Shop, onDismiss: () -> Unit) {
    AppSheet(onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(shop.guide), style = MaterialTheme.typography.headlineSmall)
            for (tip in if (shop == Shop.NORMAL) dealers else island) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(shop.color.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(tip.icon), null, Modifier.size(23.dp), tint = shop.color) }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(tip.title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(tip.text), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    }
                }
            }
            Text(stringResource(R.string.guide_source), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
        }
    }
}
