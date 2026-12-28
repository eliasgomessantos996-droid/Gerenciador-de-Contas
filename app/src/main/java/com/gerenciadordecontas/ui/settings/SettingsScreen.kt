package com.gerenciadordecontas.ui.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gerenciadordecontas.BuildConfig
import com.gerenciadordecontas.R
import com.gerenciadordecontas.ui.AppViewModel
import com.gerenciadordecontas.ui.AppViewModel.BackupState
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockCard
import com.gerenciadordecontas.ui.components.SectionTitle
import com.gerenciadordecontas.ui.screenPadding
import com.gerenciadordecontas.ui.spin.WindowPermissionSheet
import com.gerenciadordecontas.ui.spin.isAllowed
import com.gerenciadordecontas.ui.spin.openWindowSettings
import com.gerenciadordecontas.ui.theme.CodeStyle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.noticesEnabled
import com.gerenciadordecontas.ui.timer.openNoticeSettings
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MIN_BACKUP_PASSWORD = 6

@Composable
fun SettingsScreen(viewModel: AppViewModel, hasAccounts: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val noticesOn = noticesEnabled()
    val windowOn = isAllowed(viewModel.spinWindow)
    var offeringWindow by rememberSaveable { mutableStateOf(false) }
    var unrestricted by remember { mutableStateOf(context.isBatteryUnrestricted()) }
    LifecycleResumeEffect(Unit) {
        unrestricted = context.isBatteryUnrestricted()
        onPauseOrDispose { }
    }

    // The file is chosen first and the password asked next. Saveable: the file picker is another app.
    var exportTo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var importFrom by rememberSaveable { mutableStateOf<Uri?>(null) }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { exportTo = it }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importFrom = it }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        BackBar(stringResource(R.string.settings), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(screenPadding(top = 8.dp, includeStatusBar = false)),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle(stringResource(R.string.section_notices), Modifier.padding(vertical = 4.dp), color = Palette.Sea)
            SettingCard(
                icon = if (noticesOn) R.drawable.ic_notifications else R.drawable.ic_notifications_off,
                title = stringResource(R.string.notices),
                text = stringResource(if (noticesOn) R.string.on else R.string.notices_blocked),
                color = if (noticesOn) Palette.Sea else Palette.Gold,
                onClick = { context.openNoticeSettings() },
            )
            SettingCard(
                icon = R.drawable.ic_battery,
                title = stringResource(R.string.battery),
                text = stringResource(if (unrestricted) R.string.battery_ok else R.string.battery_restricted),
                color = if (unrestricted) Palette.Sea else Palette.Gold,
                onClick = { context.askForUnrestrictedBattery() },
            )
            if (noticesOn) {
                val testName = stringResource(R.string.notice_test_name)
                SettingCard(
                    icon = R.drawable.ic_timer_fill,
                    title = stringResource(R.string.notice_test),
                    text = stringResource(R.string.notice_test_text),
                    onClick = { viewModel.testNotice(testName) },
                )
            }
            if (viewModel.spinWindow.isPossible) {
                SettingCard(
                    icon = R.drawable.ic_window,
                    title = stringResource(R.string.window_title),
                    text = stringResource(if (windowOn) R.string.window_on else R.string.window_off),
                    color = if (windowOn) Palette.Sea else Palette.Foam,
                    onClick = { if (windowOn) context.openWindowSettings() else offeringWindow = true },
                )
            }
            SettingCard(
                icon = R.drawable.ic_widget,
                title = stringResource(R.string.widget_add),
                text = stringResource(R.string.widget_add_text),
                onClick = {
                    scope.launch {
                        // The home screen asks for a confirmation, in front of the app. Some phones block it and say nothing.
                        if (viewModel.addWidget()) delay(1_500)
                        if (lifecycle.currentState == Lifecycle.State.RESUMED) {
                            viewModel.say { it.getString(R.string.widget_add_by_hand) }
                        }
                    }
                },
            )
            if (Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")) {
                Text(
                    stringResource(R.string.autostart_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.Mist,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            SectionTitle(stringResource(R.string.section_backup), Modifier.padding(top = 16.dp, bottom = 4.dp), color = Palette.Gold)
            Text(
                stringResource(R.string.backup_text),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Mist,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            SettingCard(
                icon = R.drawable.ic_backup_export,
                title = stringResource(R.string.backup_export),
                text = stringResource(R.string.backup_export_text),
                onClick = {
                    if (hasAccounts) {
                        createFile.launch("contas-${LocalDate.now()}.json")
                    } else {
                        viewModel.say { it.getString(R.string.backup_nothing) }
                    }
                },
            )
            SettingCard(
                icon = R.drawable.ic_backup_import,
                title = stringResource(R.string.backup_import),
                text = stringResource(R.string.backup_import_text),
                // Any type: some file managers do not know that the copy is JSON and would show it greyed out.
                onClick = { openFile.launch(arrayOf("*/*")) },
            )

            SectionTitle(stringResource(R.string.section_about), Modifier.padding(top = 16.dp, bottom = 4.dp), color = Palette.Fog)
            BlockCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Mist,
                    )
                    Text(stringResource(R.string.about_offline), style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
                    Text(stringResource(R.string.about_credits), style = MaterialTheme.typography.bodySmall, color = Palette.Fog)
                }
            }
        }
    }

    if (offeringWindow) {
        WindowPermissionSheet(
            viewModel.spinWindow,
            onAllowed = {
                offeringWindow = false
                viewModel.say { it.getString(R.string.window_allowed) }
            },
            onDismiss = { offeringWindow = false },
        )
    }

    val state by viewModel.backupState.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        if (state == BackupState.Done) {
            exportTo = null
            importFrom = null
            viewModel.resetBackupState()
        }
    }
    exportTo?.let { target ->
        BackupPasswordDialog(
            title = stringResource(R.string.backup_password_new),
            text = stringResource(R.string.backup_password_new_text),
            action = stringResource(R.string.save),
            isNew = true,
            state = state,
            onConfirm = { viewModel.exportBackup(target, it) },
            onDismiss = { exportTo = null },
        )
    }
    importFrom?.let { source ->
        BackupPasswordDialog(
            title = stringResource(R.string.backup_password_ask),
            text = stringResource(R.string.backup_password_ask_text),
            action = stringResource(R.string.restore),
            isNew = false,
            state = state,
            onConfirm = { viewModel.importBackup(source, it) },
            onDismiss = {
                importFrom = null
                viewModel.resetBackupState()
            },
        )
    }
}

@Composable
private fun SettingCard(@DrawableRes icon: Int, title: String, text: String, onClick: () -> Unit, color: Color = Palette.Foam) {
    BlockCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), null, Modifier.size(24.dp), tint = color) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Mist)
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(22.dp), tint = Palette.Fog)
        }
    }
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    text: String,
    action: String,
    isNew: Boolean,
    state: BackupState,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(isNew) }
    var tooShort by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val working = state == BackupState.Working
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun confirm() {
        if (working) return
        if (isNew && password.length < MIN_BACKUP_PASSWORD) tooShort = true else onConfirm(password)
    }

    val error = when {
        tooShort -> R.string.backup_password_short
        state == BackupState.WrongPassword -> R.string.backup_wrong_password
        else -> null
    }
    AlertDialog(
        onDismissRequest = { if (!working) onDismiss() },
        containerColor = Palette.Hull,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = Palette.Mist)
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        tooShort = false
                    },
                    enabled = !working,
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(stringResource(it)) } },
                    textStyle = CodeStyle,
                    shape = RoundedCornerShape(15.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    trailingIcon = {
                        IconButton({ visible = !visible }) {
                            Icon(
                                painterResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                stringResource(if (visible) R.string.hide_password else R.string.show_password),
                                tint = Palette.Mist,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = {
            if (working) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = Palette.Gold, strokeWidth = 3.dp)
            } else {
                TextButton({ confirm() }) { Text(action, style = MaterialTheme.typography.titleSmall, color = Palette.Gold) }
            }
        },
        dismissButton = {
            if (!working) {
                TextButton(onDismiss) {
                    Text(stringResource(R.string.cancel), style = MaterialTheme.typography.titleSmall, color = Palette.Foam)
                }
            }
        },
    )
}

private fun Context.isBatteryUnrestricted(): Boolean =
    getSystemService<PowerManager>()?.isIgnoringBatteryOptimizations(packageName) ?: true

@SuppressLint("BatteryLife") // Play Store policy; this app is installed by hand and depends on punctual alarms.
private fun Context.askForUnrestrictedBattery() {
    val ask = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", packageName, null))
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    try {
        startActivity(if (isBatteryUnrestricted()) list else ask)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
