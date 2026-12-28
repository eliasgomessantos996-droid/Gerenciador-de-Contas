package com.gerenciadordecontas.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.App
import com.gerenciadordecontas.MainActivity
import com.gerenciadordecontas.data.AccountRepository.CooldownChange
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.ui.spin.SpinDoneActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

/** "Ir fazer": from the notification in the bar to the fruit in the account, with the app closed all the time. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi", sdk = [29, 36]) // Before Android 11 the window is made in another way.
class SpinNoticeTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)
    private var id = 0L

    @Before
    fun preparePhone() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.mainClock.autoAdvance = false // The panel closes by itself after a while, which should not happen all at once.
        ContextCompat.registerReceiver(app, CooldownReceiver(), IntentFilter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(app, RescheduleReceiver(), IntentFilter(Intent.ACTION_BOOT_COMPLETED), ContextCompat.RECEIVER_NOT_EXPORTED)
        id = add("farm_01")
    }

    private fun add(name: String) = runBlocking { app.repository.save(null, name, "", "", 0)!! }

    private fun account(id: Long = this.id): Account = runBlocking { app.repository.accounts.first() }.first { it.id == id }

    /** The receivers and the database answer in the background, and the screen goes on frame by frame. */
    private fun waitFor(what: String, condition: () -> Boolean) {
        val limit = System.nanoTime() + 10_000_000_000
        while (!condition() && System.nanoTime() < limit) {
            ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeByFrame()
            Thread.sleep(5)
        }
        assertTrue(what, condition())
    }

    private fun waitForText(text: String) {
        waitFor(text) { compose.onAllNodesWithText(text).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.mainClock.advanceTimeBy(500) // A page ignores the touches until it is all there.
    }

    /** Those that the phone shows. The summary of a group with a single notification is not one of them. */
    private val shown: List<Notification> get() = notifications.allNotifications.filterNot(NotificationCompat::isGroupSummary)
    private val notification: Notification get() = shown.single()

    private fun tap(button: String) = notification.actions.first { it.title == button }.actionIntent.send()

    /** What the system does with a button that opens something. */
    private fun open(accountId: Long = id): ActivityScenario<SpinDoneActivity> = ActivityScenario.launch(
        Intent(app, SpinDoneActivity::class.java).setData(Uri.fromParts(CooldownReceiver.SCHEME, accountId.toString(), null)),
    )

    private fun ActivityScenario<SpinDoneActivity>.isClosed(): Boolean {
        var isClosed = state == Lifecycle.State.DESTROYED
        if (!isClosed) onActivity { isClosed = it.isFinishing }
        return isClosed
    }

    /** The window over the other apps, if there is one. */
    private fun window() = WindowInspector.getGlobalWindowViews()
        .map { it.layoutParams as WindowManager.LayoutParams }
        .singleOrNull { it.type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY }

    @Test
    fun `the account waits in the bar until it is done`() {
        runBlocking { app.repository.undo(id, CooldownChange(System.currentTimeMillis() - 1000, notified = false)) }
        runBlocking { app.repository.deliverNotices() }
        assertEquals("farm_01 está disponível", shadowOf(notification).contentTitle)

        app.spin.start(id, "farm_01")
        assertEquals(id, app.spin.accountId.value)
        assertEquals("the other one is gone", "Rodando em farm_01", shadowOf(notification).contentTitle)
        assertEquals("Girou? Toque aqui para marcar feito.", shadowOf(notification).contentText)
        assertEquals(listOf("Marcar feito", "Cancelar"), notification.actions.map { it.title })
        assertEquals("a tap anywhere on it does the same", notification.actions[0].actionIntent, notification.contentIntent)
        assertTrue("it cannot be swept away with the others", notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        val summary = notifications.allNotifications.single(NotificationCompat::isGroupSummary)
        assertEquals("nor folded together with the ones of the accounts", notification.group, summary.group)
        assertEquals("and only one of the two appears over the screen", Notification.GROUP_ALERT_CHILDREN, summary.groupAlertBehavior)
        val channel = app.getSystemService<NotificationManager>()!!.getNotificationChannel(notification.channelId)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertNull("it never makes a sound", channel.sound)

        // Only an activity makes the bar close by itself.
        tap("Marcar feito")
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(SpinDoneActivity::class.java.name, opened.component!!.className)
        assertEquals(id.toString(), opened.data!!.schemeSpecificPart)
    }

    @Test
    fun `there is only one at a time`() {
        val other = add("farm_02")
        app.spin.start(id, "farm_01")
        app.spin.start(other, "farm_02")
        assertEquals("Rodando em farm_02", shadowOf(notification).contentTitle)
        app.spin.stop(id)
        assertEquals("it was not the turn of this one", other, app.spin.accountId.value)
    }

    @Test
    fun `giving up from the notification`() {
        app.spin.start(id, "farm_01")
        tap("Cancelar")
        waitFor("notification gone") { notifications.size() == 0 }
        assertNull(app.spin.accountId.value)
        assertNull(SpinNotice(app).accountId.value)
        assertNull(account().readyAt)
    }

    @Test
    fun `the notification comes back after the phone restarts`() {
        app.spin.start(id, "farm_01")
        app.getSystemService<NotificationManager>()!!.cancelAll()
        assertEquals("it is written down", id, SpinNotice(app).accountId.value)

        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("notification back") { shown.size == 1 }
        assertEquals("Rodando em farm_01", shadowOf(notification).contentTitle)
    }

    @Test
    fun `it goes away when the account is done, changed or deleted in the app`() {
        val changes = listOf<suspend () -> Unit>(
            { app.repository.markRolled(id) },
            { app.repository.setRemaining(id, 0) },
            { app.repository.delete(id) },
        )
        for (change in changes) {
            app.spin.start(id, "farm_01")
            runBlocking { change() }
            assertEquals(0, notifications.size())
            assertNull(app.spin.accountId.value)
        }
    }

    @Test
    fun `done, and the question opens in front of the game`() {
        ShadowSettings.setCanDrawOverlays(false)
        app.spin.start(id, "farm_01")
        val before = System.currentTimeMillis()
        open().use { screen ->
            waitForText("Qual fruta saiu?")
            assertNull(window())
            assertEquals(0, notifications.size())
            val readyAt = account().readyAt!!
            assertTrue(readyAt in before + Cooldown.DURATION_MS..System.currentTimeMillis() + Cooldown.DURATION_MS)

            compose.onNodeWithContentDescription("Rocket, Comum").performClick()
            waitForText("Rocket guardada em farm_01")
            waitFor("fruit in the account") { account().quantityOf("rocket") == 1 }
            compose.onNodeWithText("Joguei fora").performClick()
            waitForText("Rocket jogada fora")
            waitFor("fruit thrown away") { account().quantityOf("rocket") == 0 && account().lastRoll?.kept == false }
            assertEquals("the time does not start again", readyAt, account().readyAt)
            waitFor("closed by itself") { screen.isClosed() }
        }
    }

    @Test
    fun `done, and the question opens over the game`() {
        ShadowSettings.setCanDrawOverlays(true)
        app.spin.start(id, "farm_01")
        open().use { screen ->
            assertEquals("it leaves the game alone right away", Lifecycle.State.DESTROYED, screen.state)
        }
        waitForText("Qual fruta saiu?")
        val window = window()!!
        assertTrue("the game keeps the focus", window.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue("and the touches around it", window.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
        val readyAt = account().readyAt!!

        // A second tap on the button, before the notification went away.
        open().close()
        waitFor("the second one was dealt with") { app.spin.accountId.value == null }
        assertEquals("the 2 hours do not start again", readyAt, account().readyAt)
        compose.onNodeWithText("Ainda não girei").assertIsDisplayed()

        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        waitForText("Blade guardada em farm_01")
        waitFor("fruit in the account") { account().quantityOf("blade") == 1 }
        compose.onNodeWithText("Corrigir").performClick()
        waitForText("Qual fruta saiu?")
        compose.onNodeWithContentDescription("Spin, Comum").performClick()
        waitFor("the other fruit") { account().quantityOf("blade") == 0 && account().quantityOf("spin") == 1 }
        waitFor("closed by itself") { window() == null }
    }

    @Test
    fun `tapped before rolling`() {
        ShadowSettings.setCanDrawOverlays(true)
        app.spin.start(id, "farm_01")
        open().close()
        waitForText("Ainda não girei")
        assertNotNull(account().readyAt)

        compose.onNodeWithText("Ainda não girei").performClick()
        waitFor("window closed") { window() == null }
        waitFor("notification back") { shown.size == 1 }
        assertEquals("Rodando em farm_01", shadowOf(notification).contentTitle)
        assertNull(account().readyAt)
        assertNull(account().lastRoll)
    }

    @Test
    fun `the account no longer exists`() {
        for (allowed in listOf(true, false)) {
            ShadowSettings.setCanDrawOverlays(allowed)
            open(accountId = 99).use { screen -> waitFor("closed") { screen.isClosed() } }
            assertNull(window())
        }
    }

    @Test
    fun `the notification that says it is available asks for the fruit too`() {
        ShadowSettings.setCanDrawOverlays(true)
        app.notices.show(id, "farm_01", System.currentTimeMillis())
        tap("Marcar como feito")
        assertEquals(SpinDoneActivity::class.java.name, shadowOf(app).nextStartedActivity.component!!.className)
    }

    @Test
    fun `the window goes away when the app opens, because it asks the same`() {
        ShadowSettings.setCanDrawOverlays(true)
        open().close()
        waitForText("Ainda não girei")
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("window closed") { window() == null }
        }
    }
}
