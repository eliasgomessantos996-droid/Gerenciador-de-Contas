package com.gerenciadordecontas.ui.spin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.SpinNotice
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.ui.AppViewModel
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.rememberNoticePermission

/** "Ir fazer", or "Cancelar" once the account is in the notification bar. */
@Composable
fun SpinButton(isSpinning: Boolean, onSpin: () -> Unit, onStopSpin: () -> Unit, modifier: Modifier = Modifier) {
    if (isSpinning) {
        SoftButton(stringResource(R.string.cancel), onStopSpin, modifier, icon = R.drawable.ic_close, color = Palette.Mist)
    } else {
        SoftButton(stringResource(R.string.spin_go), onSpin, modifier, icon = R.drawable.ic_gamepad)
    }
}

/** What "Ir fazer" does: it puts the account in the notification bar. The first time it also offers the window over the game. */
@Composable
fun rememberGoSpin(viewModel: AppViewModel, accounts: List<Account>): (Account) -> Unit {
    // Saveable, because the screen can turn while Android asks about the notifications or is in the settings.
    var goingTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var offering by rememberSaveable { mutableStateOf(false) }
    val account = accounts.firstOrNull { it.id == goingTo }

    val start = rememberNoticePermission(SpinNotice.CHANNEL_ID) { allowed ->
        // Read again, because the choice may have been made a moment ago.
        val chosen = accounts.firstOrNull { it.id == goingTo }
        when {
            chosen == null -> Unit
            !allowed -> viewModel.sayNoticesNeeded()
            else -> {
                viewModel.startSpin(chosen)
                if (viewModel.spinWindow.isOffered) offering = true else viewModel.saySpinStarted(chosen)
            }
        }
    }
    if (offering) {
        WindowPermissionSheet(
            viewModel.spinWindow,
            onAllowed = {
                offering = false
                viewModel.say { it.getString(R.string.window_allowed) }
            },
            onDismiss = {
                offering = false
                viewModel.spinWindow.stopOffering()
                if (account != null) viewModel.saySpinStarted(account)
            },
        )
    }
    return {
        goingTo = it.id
        start()
    }
}
