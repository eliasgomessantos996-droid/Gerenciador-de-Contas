package com.gerenciadordecontas.ui.rolls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.ui.components.FruitImage
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color

/** What came out of a roll: faded and with an x if it was thrown away, a question mark if it was not written down. */
@Composable
fun RollImage(roll: Roll, modifier: Modifier = Modifier) {
    val fruit = roll.fruit
    val color = fruit?.rarity?.color ?: Palette.Mist
    Box(
        modifier
            .clip(RoundedCornerShape(percent = 30))
            .background(lerp(Palette.Hull, color, if (roll.kept) 0.2f else 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        if (fruit == null) {
            Text("?", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Palette.Mist)
        } else {
            FruitImage(fruit, Modifier.fillMaxSize().padding(3.dp), alpha = if (roll.kept) 1f else 0.35f)
            if (!roll.kept) {
                Icon(painterResource(R.drawable.ic_close), null, Modifier.align(Alignment.BottomEnd).fillMaxSize(0.5f), tint = Palette.Danger)
            }
        }
    }
}
