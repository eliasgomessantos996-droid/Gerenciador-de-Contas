package com.gerenciadordecontas.ui.timer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gerenciadordecontas.alarm.SystemReadyNotices

/**
 * Asks to show notifications, if that is still to be asked. Called when the first countdown starts, which is
 * when the question makes sense; the system itself stops showing it after two refusals.
 *
 * [onAnswer] is told, right away when there is nothing to ask, whether the notices of the [channel] can be shown.
 */
@Composable
fun rememberNoticePermission(channel: String = SystemReadyNotices.CHANNEL_ID, onAnswer: (allowed: Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val answer by rememberUpdatedState { onAnswer(context.canShowNotices(channel)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answer() }
    return remember(launcher) {
        {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                answer()
            }
        }
    }
}

/** Whether a notice would really appear. Checked again whenever the user comes back from the settings. */
@Composable
fun noticesEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(context.canShowNotices(SystemReadyNotices.CHANNEL_ID)) }
    LifecycleResumeEffect(Unit) {
        enabled = context.canShowNotices(SystemReadyNotices.CHANNEL_ID)
        onPauseOrDispose { }
    }
    return enabled
}

private fun Context.canShowNotices(channel: String): Boolean {
    val manager = NotificationManagerCompat.from(this)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannelCompat(channel)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
}

fun Context.openNoticeSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)
