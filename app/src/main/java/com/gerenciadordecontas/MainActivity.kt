package com.gerenciadordecontas

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gerenciadordecontas.ui.AppRoot
import com.gerenciadordecontas.ui.AppViewModel
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.theme.AppTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels { viewModelFactory { initializer { AppViewModel(application as App) } } }

    /** Where a notification, a widget or a shortcut can lead to. */
    enum class Place(internal val action: String) {
        TIMER("com.gerenciadordecontas.OPEN_TIMER"),
        SHOP("com.gerenciadordecontas.OPEN_SHOP"),

        /** The search of the history of the shops. */
        HISTORY("com.gerenciadordecontas.OPEN_HISTORY"),
    }

    /** One event per tap on one of them. */
    private val requests = Channel<Place>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { viewModel.accounts.value == null || viewModel.marks.value.isEmpty() }

        val app = application as App
        app.scope.launch { ItemImages.loadAll(resources) }
        app.keepWidgetsUpdated()
        if (savedInstanceState == null) {
            // Recovers the alarms if the system had dropped them, for example after a forced stop.
            app.scope.launch {
                app.restoreNotices()
                app.repository.deliverNotices(show = false)
            }
            handle(intent)
        }

        setContent {
            AppTheme { AppRoot(viewModel, requests.receiveAsFlow()) }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as App).spinWindow.close() // The app itself asks the same, and the window would be in the way.
    }

    override fun onResume() {
        super.onResume()
        val app = application as App
        app.scope.launch { app.board.refresh() } // The user may have just let the app show notifications.
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        Place.entries.firstOrNull { it.action == intent.action }?.let { requests.trySend(it) }
    }

    companion object {
        fun openTimer(context: Context): Intent = open(context, Place.TIMER)

        fun openShop(context: Context): Intent = open(context, Place.SHOP)

        private fun open(context: Context, place: Place) = Intent(place.action, null, context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
