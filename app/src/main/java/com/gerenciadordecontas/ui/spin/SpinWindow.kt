package com.gerenciadordecontas.ui.spin

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.gerenciadordecontas.App
import com.gerenciadordecontas.R
import com.gerenciadordecontas.ui.theme.AppTheme
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Asks which fruit came out in a small window over whatever is on the screen. The game goes on behind it: it keeps the
 * focus and gets every touch outside the window. To be used only from the main thread.
 */
class SpinWindow(private val app: App) {

    /** Whether the user lets this app draw over the others. */
    val isAllowed: Boolean get() = Settings.canDrawOverlays(app)

    /** The simplest phones do not let any app do it. */
    val isPossible: Boolean get() = Build.VERSION.SDK_INT < 29 || app.getSystemService<ActivityManager>()?.isLowRamDevice != true

    private val saved = app.getSharedPreferences("janela", Context.MODE_PRIVATE)

    /** Whether to offer it to a user who goes to roll a fruit. Not after they said "Agora não". */
    val isOffered: Boolean get() = isPossible && !isAllowed && !saved.getBoolean(REFUSED, false)

    fun stopOffering() = saved.edit { putBoolean(REFUSED, true) }

    private var shown: Shown? = null

    fun show(question: SpinQuestion) {
        val before = shown?.question
        if (before != null && before.account.id == question.account.id && !question.canUndo) return // A second tap.
        close()
        val window = Shown(question)
        try {
            window.open()
            shown = window
        } catch (_: WindowManager.BadTokenException) {
            // The permission was taken back a moment ago. The page of the account still asks which fruit came out.
        }
    }

    fun close() {
        shown?.close()
        shown = null
    }

    private inner class Shown(val question: SpinQuestion) : SavedStateRegistryOwner {

        // Compose expects to live inside an activity, which would give it these two.
        override val lifecycle = LifecycleRegistry(this)
        private val savedState = SavedStateRegistryController.create(this).apply { performRestore(null) }
        override val savedStateRegistry get() = savedState.savedStateRegistry

        private val context: Context = if (Build.VERSION.SDK_INT >= 30) {
            app.createDisplayContext(app.getSystemService<DisplayManager>()!!.getDisplay(Display.DEFAULT_DISPLAY))
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else {
            app
        }
        private val windows = context.getSystemService<WindowManager>()!!
        private var screen = context.resources.configuration
        private var size by mutableStateOf(screen.panelSize())

        private val params = WindowManager.LayoutParams(
            size.width.toPx(),
            size.height.toPx(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            windowAnimations = R.style.Animation_SpinWindow
            title = context.getString(R.string.which_fruit)
        }

        private val root = Root(context).apply {
            setViewTreeLifecycleOwner(this@Shown)
            setViewTreeSavedStateRegistryOwner(this@Shown)
            addView(
                ComposeView(context).apply {
                    setContent {
                        AppTheme { SpinPanel(question, size, onClose = { if (shown === this@Shown) this@SpinWindow.close() }, canMove = true) }
                    }
                },
            )
        }

        fun open() {
            windows.addView(root, params)
            lifecycle.currentState = Lifecycle.State.RESUMED
        }

        fun close() {
            lifecycle.currentState = Lifecycle.State.DESTROYED
            windows.removeView(root)
        }

        private fun Configuration.panelSize() = SpinPanelSize.fitting(screenWidthDp.dp - 24.dp, screenHeightDp.dp - 24.dp)

        private fun Dp.toPx(): Int = (value * screen.densityDpi / 160f).roundToInt()

        /** Follows the screen when it turns, and the finger when the user pulls the window by its top. */
        @SuppressLint("ViewConstructor")
        private inner class Root(context: Context) : FrameLayout(context) {

            private val slop = ViewConfiguration.get(context).scaledTouchSlop
            private var isPulling = false

            // Where the finger was in relation to the middle of the window.
            private var grabX = 0f
            private var grabY = 0f

            override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        grabX = event.rawX - params.x
                        grabY = event.rawY - params.y
                        isPulling = event.y < SpinPanelSize.TOP.toPx()
                    }
                    MotionEvent.ACTION_MOVE ->
                        if (isPulling && hypot(event.rawX - grabX - params.x, event.rawY - grabY - params.y) > slop) return true
                }
                return false
            }

            @SuppressLint("ClickableViewAccessibility") // There is nothing to click here, only to pull.
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (isPulling && event.actionMasked == MotionEvent.ACTION_MOVE) moveTo(event.rawX - grabX, event.rawY - grabY)
                return true
            }

            override fun onConfigurationChanged(newConfig: Configuration) {
                super.onConfigurationChanged(newConfig)
                if (newConfig.panelSize() == size && newConfig.densityDpi == screen.densityDpi) return
                screen = newConfig
                size = newConfig.panelSize()
                params.width = size.width.toPx()
                params.height = size.height.toPx()
                moveTo(0f, 0f)
            }

            /** Measured from the middle of the screen, which the window does not leave. */
            private fun moveTo(x: Float, y: Float) {
                val maxX = (screen.screenWidthDp.dp.toPx() - params.width).coerceAtLeast(0) / 2f
                val maxY = (screen.screenHeightDp.dp.toPx() - params.height).coerceAtLeast(0) / 2f
                params.x = x.coerceIn(-maxX, maxX).roundToInt()
                params.y = y.coerceIn(-maxY, maxY).roundToInt()
                if (isAttachedToWindow) windows.updateViewLayout(this, params)
            }
        }
    }

    private companion object {
        const val REFUSED = "recusada"
    }
}
