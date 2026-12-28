package com.gerenciadordecontas.ui.spin

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.gerenciadordecontas.App
import com.gerenciadordecontas.alarm.CooldownReceiver
import com.gerenciadordecontas.ui.theme.AppTheme
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * "Marcar feito" in a notification. It is an activity, and not a receiver, because only an activity makes the bar with
 * the notifications close by itself.
 *
 * With permission to draw over other apps, it leaves before it is ever drawn and the [SpinWindow] asks which fruit came
 * out, with the game running behind it. Without the permission, the same question appears here, in front of the game.
 */
class SpinDoneActivity : ComponentActivity() {

    private val app get() = application as App
    private var question by mutableStateOf<SpinQuestion?>(null)
    private val visible = MutableTransitionState(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        // Android closed the app while it was asking. The page of the account still asks which fruit came out.
        if (savedInstanceState != null) return finish()

        handle(intent)
        if (isFinishing) return
        setContent {
            AppTheme {
                AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
                    BoxWithConstraints(
                        Modifier.fillMaxSize().background(Palette.Abyss.copy(alpha = 0.6f)).safeDrawingPadding().padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        question?.let {
                            SpinPanel(it, SpinPanelSize.fitting(maxWidth, maxHeight), ::close, Modifier.animateEnterExit(enter = scaleIn(initialScale = 0.9f)))
                        }
                    }
                }
                if (question != null && visible.isIdle && !visible.currentState) LaunchedEffect(Unit) { finish() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val accountId = intent.data?.schemeSpecificPart?.toLongOrNull() ?: return finish()
        // In the scope of the app, because it has to be done even if this closes in the meantime.
        val marking = app.scope.async { SpinQuestion.markDone(app, accountId) }
        if (app.spinWindow.isAllowed) {
            app.scope.launch(Dispatchers.Main) { marking.await()?.let(app.spinWindow::show) }
            finish()
        } else {
            lifecycleScope.launch {
                question = marking.await() ?: return@launch finish()
                visible.targetState = true
            }
        }
    }

    private fun close() {
        visible.targetState = false
    }

    /** It is not in the list of recent apps, so there would be no way back to it. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    companion object {
        /** For the button of a notification. */
        fun open(context: Context, accountId: Long): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent(context, accountId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun intent(context: Context, accountId: Long): Intent =
            Intent(Intent.ACTION_VIEW, Uri.fromParts(CooldownReceiver.SCHEME, accountId.toString(), null), context, SpinDoneActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                )
    }
}
