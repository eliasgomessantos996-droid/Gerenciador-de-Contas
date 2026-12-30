package com.gerenciadordecontas.widget

import android.appwidget.AppWidgetManager
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** What can be read in it, in order. With [pictures], also what they say to who cannot see them. */
internal fun texts(view: View, pictures: Boolean = false): List<String> = when {
    view.visibility != View.VISIBLE -> emptyList()
    view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it), pictures) }
    view is TextView -> listOf(view.text.toString()).filter { it.isNotEmpty() }
    view is ImageView && pictures -> listOfNotNull(view.contentDescription?.toString())
    else -> emptyList()
}

/** The receivers answer in the background, and there the drawing may still be half done. A countdown is always "h:mm:ss". */
internal fun AppWidgetManager.waitFor(widget: Int, vararg expected: String, pictures: Boolean = false) {
    val countdown = Regex("(\\d:)?\\d\\d:\\d\\d")
    fun current() = runCatching { texts(shadowOf(this).getViewFor(widget), pictures) }.getOrDefault(emptyList()).map { it.replace(countdown, "h:mm:ss") }
    val limit = System.nanoTime() + 10_000_000_000
    while (current() != expected.toList() && System.nanoTime() < limit) {
        ShadowLooper.idleMainLooper()
        Thread.sleep(10)
    }
    assertEquals(expected.toList(), current())
}

/** As the home screen or the notification bar would show it. */
@Composable
internal fun Drawn(views: RemoteViews, width: Int, height: Int) = AndroidView({ views.apply(it, null) }, Modifier.size(width.dp, height.dp))

private val wallpaper = Brush.linearGradient(listOf(Color(0xFF7C9CC9), Color(0xFFE8B7A0)))

@OptIn(ExperimentalRoborazziApi::class)
internal fun ComposeContentTestRule.photograph(name: String, behind: Brush = wallpaper, content: @Composable ColumnScope.() -> Unit) {
    setContent {
        Column(Modifier.fillMaxSize().background(behind).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
    waitForIdle()
    captureScreenRoboImage("build/screens/$name.png")
}
