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
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Shop
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowLooper

/** The notice of the shop, which has to come with the app closed. */
@RunWith(AndroidJUnit4::class)
class ShopNoticesTest {

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    private var time = 100 * Shop.CYCLE_MS + 5_000
    private val shop = ShopNotices(app) { time }
    private val next = Shop.nextChange(time)

    /** Robolectric does not deliver to the receivers of the manifest, so they are registered here as well. */
    @Before
    fun preparePhone() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        for ((receiver, filter) in listOf(ShopReceiver() to IntentFilter(), RescheduleReceiver() to IntentFilter(Intent.ACTION_BOOT_COMPLETED))) {
            app.packageManager.getReceiverInfo(ComponentName(app, receiver.javaClass), 0) // Fails if the manifest forgot it.
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        val limit = System.nanoTime() + 10_000_000_000
        while (!condition() && System.nanoTime() < limit) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        assertTrue(what, condition())
    }

    @Test
    fun `it stays silent until the user asks`() {
        shop.schedule()
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun `the alarm is exact and there is only one`() {
        shop.choose(Shop.everyChange)
        shop.choose(Shop.everyChange - Shop.position(next))
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(next + Shop.CYCLE_MS, alarm.triggerAtMs)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)

        shop.choose(emptySet())
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun `it gives notice of a change and waits for the next one`() {
        shop.choose(Shop.everyChange)
        time = next + 40
        shop.deliver(next)
        assertEquals("A loja de frutas atualizou", shadowOf(notifications.allNotifications.single()).contentTitle)
        assertEquals(next + Shop.CYCLE_MS, alarms.scheduledAlarms.single().triggerAtMs)
    }

    private fun textFor(vararg wishes: String): String {
        time = next + 40
        shop.deliver(next, wishes.map { FruitCatalog.find(it)!! })
        return shadowOf(notifications.allNotifications.single()).contentText.toString()
    }

    @Test
    fun `it names the fruits the user is looking for`() {
        shop.choose(Shop.everyChange)
        assertTrue(textFor().startsWith("Dá uma olhada no jogo. A próxima troca é às "))
        assertNull(notifications.allNotifications.single().getLargeIcon())

        assertEquals("Será que veio Kitsune?", textFor("kitsune"))
        assertEquals("Será que veio Kitsune ou Dough?", textFor("kitsune", "dough"))
        assertEquals("Será que veio Kitsune, Dough, Portal, Light ou Ice?", textFor("kitsune", "dough", "portal", "light", "ice"))
        val notification = notifications.allNotifications.single()
        assertNotNull(notification.getLargeIcon())
        val everything = shadowOf(notification).bigText.toString()
        assertTrue(everything, everything.startsWith("Será que veio Kitsune, Dough, Portal, Light ou Ice?\nDá uma olhada no jogo."))
    }

    @Test
    fun `an alarm a moment too early does not ring twice`() {
        shop.choose(Shop.everyChange)
        time = next - 300 // The phone corrected its clock just before.
        shop.deliver(next)
        assertEquals(next + Shop.CYCLE_MS, alarms.scheduledAlarms.single().triggerAtMs)
    }

    @Test
    fun `it says nothing at a time that was left out, or when the shop has already changed again`() {
        shop.choose(Shop.everyChange - Shop.position(next))
        time = next
        shop.deliver(next)
        shop.choose(Shop.everyChange)
        time = next + Shop.CYCLE_MS
        shop.deliver(next)
        assertEquals(0, notifications.size())
    }

    @Test
    fun `the choice is remembered`() {
        shop.choose(setOf(1, 4))
        assertEquals(setOf(1, 4), ShopNotices(app).chosen.value)
    }

    @Test
    fun `the whole path with the app closed, also after the phone restarts`() {
        runBlocking { for (fruit in listOf("dough", "kitsune", "werewolf")) app.marks.setWished(fruit, true) }
        app.shop.choose(Shop.everyChange)
        val change = alarms.scheduledAlarms.single().triggerAtMs
        shop.choose(emptySet()) // Drops the alarm, as the system does when it turns off.
        assertTrue(alarms.scheduledAlarms.isEmpty())

        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("alarm back") { alarms.scheduledAlarms.isNotEmpty() }
        assertEquals(change, alarms.scheduledAlarms.single().triggerAtMs)

        alarms.scheduledAlarms.single().operation!!.send()
        waitFor("notification") { notifications.size() == 1 }
        // The rarest first, and not the mutation, which the shop does not sell.
        assertEquals("Será que veio Kitsune ou Dough?", shadowOf(notifications.allNotifications.single()).contentText)
        waitFor("following alarm") { alarms.scheduledAlarms.singleOrNull()?.triggerAtMs == change + Shop.CYCLE_MS }
    }
}
