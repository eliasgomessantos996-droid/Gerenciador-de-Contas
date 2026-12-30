package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.App
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.AccountRepository.CooldownChange
import com.gerenciadordecontas.domain.Cooldown
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowLooper

/** The path the app takes while it is closed: system alarm, receiver, database, notification. */
@RunWith(AndroidJUnit4::class)
class ReadyNoticesTest {

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    private suspend fun add(name: String) = app.repository.save(null, name, "", "", 0)!!

    /** Robolectric does not deliver to the receivers of the manifest, so they are registered here as well. */
    @Before
    fun preparePhone() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        for ((receiver, filter) in listOf(CooldownReceiver() to IntentFilter(), RescheduleReceiver() to IntentFilter(Intent.ACTION_BOOT_COMPLETED))) {
            app.packageManager.getReceiverInfo(ComponentName(app, receiver.javaClass), 0) // Fails if the manifest forgot it.
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    /** The receivers answer in the background. */
    private fun waitFor(what: String, condition: () -> Boolean) {
        val limit = System.nanoTime() + 10_000_000_000
        while (!condition() && System.nanoTime() < limit) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertTrue(what, condition())
    }

    @Test
    fun `the alarm is exact, wakes the phone and works while it sleeps`() {
        app.notices.schedule(1, 1_900_000_000_000)
        val alarm = alarms.alarmsOf<CooldownReceiver>().single()
        assertEquals(1_900_000_000_000, alarm.triggerAtMs)
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType())
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun `there is one alarm for each account`() {
        val notices = app.notices
        notices.schedule(1, 1_900_000_000_000)
        notices.schedule(2, 1_900_000_500_000)
        notices.schedule(1, 1_900_000_900_000)
        assertEquals(listOf(1_900_000_500_000, 1_900_000_900_000), alarms.alarmsOf<CooldownReceiver>().map { it.triggerAtMs }.sorted())
        notices.clear(2)
        assertEquals(listOf(1_900_000_900_000), alarms.alarmsOf<CooldownReceiver>().map { it.triggerAtMs })
    }

    @Test
    fun `without permission for exact alarms it still sets one`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        app.notices.schedule(1, 1_900_000_000_000)
        assertTrue(alarms.alarmsOf<CooldownReceiver>().single().isAllowWhileIdle)
    }

    @Test
    fun `when the alarm fires the notification appears and its button starts the next two hours`() = runBlocking {
        val id = add("farm_01")
        app.repository.undo(id, CooldownChange(System.currentTimeMillis(), notified = false))
        alarms.alarmsOf<CooldownReceiver>().single().operation!!.send()
        waitFor("notification") { notifications.size() == 1 }

        val notification = notifications.allNotifications.single()
        assertEquals("farm_01 está disponível", shadowOf(notification).contentTitle)
        assertEquals("Marcar como feito", notification.actions.single().title)

        val before = System.currentTimeMillis()
        notification.actions.single().actionIntent.send()
        waitFor("notification gone") { notifications.size() == 0 }
        waitFor("next alarm") { alarms.alarmsOf<CooldownReceiver>().isNotEmpty() }
        val readyAt = app.repository.accounts.first().single().readyAt!!
        assertTrue(readyAt in before + Cooldown.DURATION_MS..System.currentTimeMillis() + Cooldown.DURATION_MS)
        assertEquals(readyAt, alarms.alarmsOf<CooldownReceiver>().single().triggerAtMs)
    }

    @Test
    fun `the alarms come back after the phone restarts`() = runBlocking {
        val id = add("farm_02")
        app.repository.markRolled(id)
        val readyAt = alarms.alarmsOf<CooldownReceiver>().single().triggerAtMs
        app.notices.clear(id) // What the system does when it turns off.
        assertTrue(alarms.alarmsOf<CooldownReceiver>().isEmpty())

        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("alarm back") { alarms.alarmsOf<CooldownReceiver>().isNotEmpty() }
        assertEquals(readyAt, alarms.alarmsOf<CooldownReceiver>().single().triggerAtMs)
    }
}
