package com.gerenciadordecontas.ui.spin

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Rarity
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.FruitBlock
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.theme.Palette

/** Whether the question can open over the game. Checked again whenever the user comes back from the settings. */
@Composable
fun isAllowed(window: SpinWindow): Boolean {
    var allowed by remember { mutableStateOf(window.isAllowed) }
    LifecycleResumeEffect(window) {
        allowed = window.isAllowed
        onPauseOrDispose { }
    }
    return allowed
}

/** Says what the window over the game is for and how to turn it on. [onAllowed]: the user came back with it turned on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WindowPermissionSheet(window: SpinWindow, onAllowed: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var hasTried by rememberSaveable { mutableStateOf(false) }
    var cameBack by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(window) {
        if (window.isAllowed) onAllowed() else cameBack = hasTried
        onPauseOrDispose { }
    }
    AppSheet(onDismiss) {
        WindowPermission(
            // Android 15 and later keep this away from the apps that did not come from a shop.
            mayBeRestricted = cameBack && Build.VERSION.SDK_INT >= 35,
            onAllow = {
                hasTried = true
                context.openWindowSettings()
            },
            onOpenDetails = { context.openAppDetails() },
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun WindowPermission(mayBeRestricted: Boolean, onAllow: () -> Unit, onOpenDetails: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // By then the user has seen it, and the help needs the room.
        AnimatedVisibility(!mayBeRestricted) { GamePicture(Modifier.widthIn(max = 280.dp).fillMaxWidth().padding(bottom = 8.dp)) }
        Text(stringResource(R.string.window_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.window_ask),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Mist,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        BlockCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // From Android 11 on, the settings always open in the list of all the apps.
                HowTo(1, stringResource(if (Build.VERSION.SDK_INT >= 30) R.string.window_step_1 else R.string.window_step_1_direct))
                HowTo(2, stringResource(R.string.window_step_2))
            }
        }
        AnimatedVisibility(mayBeRestricted) {
            BlockCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(stringResource(R.string.window_restricted_title), style = MaterialTheme.typography.titleSmall, color = Palette.Gold)
                        Text(stringResource(R.string.window_restricted_text), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    }
                    // The menu of the second step only has that option after the first one.
                    HowTo(1, stringResource(R.string.window_restricted_step_1))
                    HowTo(2, stringResource(R.string.window_restricted_step_2))
                    HowTo(3, stringResource(R.string.window_restricted_step_3))
                    SoftButton(
                        stringResource(R.string.window_restricted_open),
                        onOpenDetails,
                        Modifier.fillMaxWidth(),
                        color = Palette.Gold,
                    )
                }
            }
        }
        BlockButton(stringResource(R.string.window_allow), onAllow, Modifier.fillMaxWidth().padding(top = 6.dp), icon = R.drawable.ic_window)
        SoftButton(stringResource(R.string.window_not_now), onDismiss, Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.window_without),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.Fog,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun HowTo(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(Palette.Gold.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) { Text(number.toString(), style = MaterialTheme.typography.titleSmall, color = Palette.Gold) }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** The game on a phone lying down, sea and island, with the window in the middle. */
@Composable
private fun GamePicture(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .aspectRatio(1.9f)
            .clip(shape)
            .background(Brush.verticalGradient(0f to lerp(Palette.Deep, Palette.Tide, 0.3f), 0.6f to lerp(Palette.Deep, Palette.Tide, 0.6f), 0.6f to lerp(Palette.Abyss, Palette.Tide, 0.35f), 1f to lerp(Palette.Abyss, Palette.Tide, 0.15f)))
            .border(5.dp, Palette.HullHigh, shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .popIn(Unit)
                .clip(RoundedCornerShape(12.dp))
                .background(Palette.Abyss)
                .border(1.dp, Palette.Line, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.width(54.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(Palette.Fog))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (rarity in listOf(Rarity.UNCOMMON, Rarity.LEGENDARY, Rarity.MYTHICAL)) FruitBlock(FruitCatalog.all.last { it.rarity == rarity }, 32.dp)
            }
        }
    }
}

/** Where Android lets the user choose which apps can draw over the others. */
fun Context.openWindowSettings() = try {
    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
} catch (_: ActivityNotFoundException) {
    openAppDetails()
}

private fun Context.openAppDetails() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
