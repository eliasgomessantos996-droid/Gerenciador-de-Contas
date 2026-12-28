package com.gerenciadordecontas.widget

import android.app.AlarmManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.IntentFilter
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.App
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.CooldownReceiver
import com.gerenciadordecontas.alarm.SystemReadyNotices
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.turns
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** What is on the home screen. With `-Pscreenshots` it also writes pictures of it to `app/build/screens`. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi")
class AccountsWidgetTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val time = System.currentTimeMillis()
    private val minute = 60_000L
    private val widgets = AccountWidgets(app, flowOf(emptyList())) { time }

    private fun account(id: Long, name: String, readyIn: Long?) =
        Account(id, name, hasPassword = false, notes = "", color = id.toInt() - 1, readyIn?.let { time + it * minute }, fruits = emptyList())

    private val accounts = listOf(
        account(1, "farm_01", null),
        account(2, "farm_02", 118),
        account(3, "KitsuneHunter_BR2026", 47),
        account(4, "conta reserva", -12),
        account(5, "nome_de_conta_realmente_muito_comprido", 6),
        account(6, "farm_10", -60 * 26),
        account(7, "zz", 83),
    )

    private fun texts(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        view is TextView -> listOf(view.text.toString()).filter { it.isNotEmpty() }
        else -> emptyList()
    }

    private fun texts(accounts: List<Account>, width: Int, height: Int) =
        texts(widgets.views(accounts.turns(time), width, height).apply(app, null))

    // --- What it says

    @Test
    fun `the accounts that can roll come first, and then the next ones`() {
        assertEquals(
            listOf(
                "3", "liberadas", "próxima", "06:00",
                "01", "farm_01", "10", "farm_10",
                "CR", "conta reserva", "N", "nome_de_conta_realmente_muito_comprido", "06:00",
                "K", "KitsuneHunter_BR2026", "47:00", "Z", "zz", "1:23:00",
                "02", "farm_02", "1:58:00",
            ),
            texts(accounts, 336, 200),
        )
    }

    @Test
    fun `what does not fit is counted`() {
        assertEquals(
            listOf("3", "liberadas", "próxima", "06:00", "01", "farm_01", "10", "farm_10", "CR", "conta reserva", "mais 4 contas"),
            texts(accounts, 336, 126),
        )
        assertEquals(listOf("3", "liberadas", "06:00", "01", "farm_01"), texts(accounts, 250, 84))
        assertEquals(listOf("3", "liberadas"), texts(accounts, 150, 50))
    }

    @Test
    fun `none, one and all of them`() {
        assertEquals(listOf("Toque para adicionar contas"), texts(emptyList(), 336, 200))
        assertEquals(listOf("Nenhuma liberada", "próxima", "47:00"), texts(listOf(accounts[1], accounts[2]), 336, 60))
        assertEquals(listOf("1", "liberada", "próxima", "47:00"), texts(listOf(accounts[0], accounts[2]), 336, 60))
        assertEquals(listOf("2", "Todas liberadas"), texts(listOf(accounts[0], accounts[3]), 336, 60))
        assertEquals(listOf("1", "liberada"), texts(accounts.take(1), 336, 60))
    }

    @Test
    fun `it opens the time counter`() {
        val view = widgets.views(accounts.turns(time), 336, 200).apply(app, null)
        view.findViewById<View>(android.R.id.background).performClick()
        val intent = shadowOf(app).nextStartedActivity
        assertEquals("com.gerenciadordecontas.OPEN_TIMER", intent.action)
    }

    // --- When it changes

    private val manager = AppWidgetManager.getInstance(app)

    /** The receivers answer in the background, and there the drawing may still be half done. */
    private fun waitFor(widget: Int, vararg expected: String) {
        val countdown = Regex("\\d:\\d\\d:\\d\\d")
        fun current() = runCatching { texts(shadowOf(manager).getViewFor(widget)) }.getOrDefault(emptyList()).map { it.replace(countdown, "h:mm:ss") }
        val limit = System.nanoTime() + 10_000_000_000
        while (current() != expected.toList() && System.nanoTime() < limit) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertEquals(expected.toList(), current())
    }

    @Test
    fun `it follows the accounts with the app closed`() = runBlocking {
        // Robolectric does not deliver to the receivers of the manifest without a filter.
        ContextCompat.registerReceiver(app, CooldownReceiver(), IntentFilter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        val id = app.repository.save(null, "farm_01", "", "", 0)!!
        val widget = shadowOf(manager).createWidget(AccountsWidget::class.java, R.layout.widget)
        waitFor(widget, "1", "liberada", "01", "farm_01")

        // The button of the notification.
        SystemReadyNotices(app).show(id, "farm_01", System.currentTimeMillis())
        shadowOf(app.getSystemService<NotificationManager>()!!).allNotifications.single().actions.single().actionIntent.send()
        waitFor(widget, "Nenhuma liberada", "h:mm:ss", "01", "farm_01", "h:mm:ss")
        val countdown = shadowOf(manager).getViewFor(widget).findViewById<Chronometer>(R.id.widget_account_countdown)
        assertTrue(countdown.isCountDown)
        assertEquals(Cooldown.DURATION_MS.toFloat(), (countdown.base - SystemClock.elapsedRealtime()).toFloat(), 5_000f)

        // The alarm at the end of the wait.
        app.repository.setRemaining(id, 1)
        shadowOf(app.getSystemService<AlarmManager>()!!).scheduledAlarms.single().operation!!.send()
        waitFor(widget, "1", "liberada", "01", "farm_01")
    }

    @Test
    fun `the app asks the home screen to add it, where that is possible`() {
        shadowOf(manager).setRequestPinAppWidgetSupported(false)
        assertFalse(widgets.requestPin())
        shadowOf(manager).setRequestPinAppWidgetSupported(true)
        assertTrue(widgets.requestPin())
    }

    // --- Pictures

    @Composable
    private fun Widget(accounts: List<Account>, width: Int, height: Int) {
        AndroidView({ widgets.views(accounts.turns(time), width, height).apply(it, null) }, Modifier.size(width.dp, height.dp))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun photograph(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            Column(
                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF7C9CC9), Color(0xFFE8B7A0)))).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { content() }
        }
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    @Test
    fun `pictures of every size`() = photograph("61-widget") {
        Widget(accounts, 336, 180)
        Widget(accounts, 336, 84)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Widget(accounts, 150, 180)
            Widget(accounts, 176, 130)
        }
        Widget(accounts, 250, 180)
        Widget(accounts, 336, 50)
    }

    @Test
    fun `pictures of every state`() = photograph("62-widget-estados") {
        Widget(emptyList(), 336, 110)
        Widget(accounts.filter { !Cooldown.isReady(it.readyAt, time) }, 336, 130)
        Widget(accounts.filter { Cooldown.isReady(it.readyAt, time) }, 336, 130)
        Widget(accounts.take(2), 336, 84)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Widget(listOf(accounts[1]), 150, 84)
            Widget(emptyList(), 150, 84)
        }
    }

    /** The one in the list of widgets of the phone, `widget_preview.webp`. */
    @Test
    fun `picture for the list of widgets`() = photograph("64-widget-previa") {
        val sample = listOf(null, 47L, null, 83L, null, 118L).mapIndexed { index, readyIn -> account(index + 1L, "farm_0${index + 1}", readyIn) }
        Widget(sample, 336, 156)
    }

    @Test
    fun `picture with large text`() {
        RuntimeEnvironment.setFontScale(1.5f)
        photograph("63-widget-letra-grande") {
            Widget(accounts, 336, 180)
            Widget(accounts.filter { !Cooldown.isReady(it.readyAt, time) }, 336, 130)
            Widget(accounts, 250, 180)
            Widget(accounts, 150, 130)
        }
    }
}
