package com.gerenciadordecontas.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.gerenciadordecontas.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [ask]s the home screen to add a widget and, when nothing comes out of it, tells the user how to do it by hand. */
@Composable
fun rememberWidgetRequest(viewModel: AppViewModel, ask: () -> Boolean): () -> Unit {
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return {
        scope.launch {
            // The home screen asks for a confirmation, in front of the app. Some phones block it and say nothing.
            if (ask()) delay(1_500)
            if (lifecycle.currentState == Lifecycle.State.RESUMED) viewModel.say { it.getString(R.string.widget_add_by_hand) }
        }
    }
}
