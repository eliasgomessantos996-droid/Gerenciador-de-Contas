package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.stockPage
import java.io.IOException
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

/** The notice of the shops, which has to come with the app closed. */
@RunWith(AndroidJUnit4::class)
class ShopNoticesTest {

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    /** What the site answers. Nothing, to begin with. */
    private var page: () -> String = { throw IOException() }
    private var time = 100 * Shop.NORMAL.cycleMs + 5_000
    private val next = Shop.NORMAL.nextChange(time)
    private val shop = ShopNotices(app, StockRepository(app, download = { page() }, now = { time })) { time }

    private fun sell(shop: Shop, vararg fruits: String, at: Long = next) {
        page = { stockPage(mapOf(shop to Board(at, fruits.toList()))) }
    }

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

    private fun alarmTime() = alarms.alarmsOf<ShopReceiver>().single().triggerAtMs
    private fun notification(): Notification = notifications.allNotifications.single()
    private fun title() = shadowOf(notification()).contentTitle.toString()
    private fun text() = shadowOf(notification()).bigText.toString()

    /** The alarm of the change at [next] goes off a moment later. */
    private fun deliver(vararg wishes: String, to: Shop = Shop.NORMAL, isSecondTry: Boolean = false) {
        time = next + ShopNotices.DELAY_MS
        runBlocking { shop.deliver(to, next, wishes.map { FruitCatalog.find(it)!! }, isSecondTry) }
    }

    // --- When

    @Test
    fun `it stays silent until the user asks`() {
        shop.schedule()
        assertTrue(alarms.alarmsOf<ShopReceiver>().isEmpty())
    }

    @Test
    fun `the alarm is exact and each shop has only one`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange - Shop.NORMAL.position(next))
        val alarm = alarms.alarmsOf<ShopReceiver>().single()
        assertEquals("a moment after the change, for the site to notice it", next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarm.triggerAtMs)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)

        shop.choose(Shop.MIRAGE, Shop.MIRAGE.everyChange)
        assertEquals(2, alarms.alarmsOf<ShopReceiver>().size)
        assertEquals(Shop.MIRAGE.nextChange(time) + ShopNotices.DELAY_MS, alarms.alarmsOf<ShopReceiver>().minOf { it.triggerAtMs })

        shop.choose(Shop.NORMAL, emptySet())
        assertEquals(1, alarms.alarmsOf<ShopReceiver>().size)
        shop.choose(Shop.MIRAGE, emptySet())
        assertTrue(alarms.alarmsOf<ShopReceiver>().isEmpty())
    }

    @Test
    fun `it says nothing at a time that was left out, or when the shop has already changed again`() {
        sell(Shop.NORMAL, "Light")
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange - Shop.NORMAL.position(next))
        deliver()
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        time = next + Shop.NORMAL.cycleMs
        runBlocking { shop.deliver(Shop.NORMAL, next, isSecondTry = true) }
        assertEquals(0, notifications.size())
    }

    @Test
    fun `an alarm a moment too early does not ring twice`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Light", at = next - 18_000)
        time = next - 300 // The phone corrected its clock just before.
        runBlocking { shop.deliver(Shop.NORMAL, next) }
        assertEquals("A loja atualizou", title())
        assertEquals(next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `the choice is remembered, also the one made before there were two shops`() {
        app.getSharedPreferences("loja", 0).edit().putStringSet("avisos", setOf("1", "4")).commit()
        val updated = ShopNotices(app, app.stock)
        assertEquals(mapOf(Shop.NORMAL to setOf(1, 4), Shop.MIRAGE to emptySet()), updated.chosen.value)
        updated.choose(Shop.MIRAGE, setOf(11))
        assertEquals(mapOf(Shop.NORMAL to setOf(1, 4), Shop.MIRAGE to setOf(11)), ShopNotices(app, app.stock).chosen.value)
    }

    // --- What

    @Test
    fun `without a wish list it tells everything that arrived, and waits for the next change`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Blade", "Light", "Spike")
        deliver()
        assertEquals("A loja atualizou", title())
        assertTrue(text(), text().startsWith("Light, Spike e Blade.\nA próxima troca é às "))
        assertEquals("Light, Spike e Blade.", shadowOf(notification()).contentText)
        assertNotNull(notification().getLargeIcon())
        assertEquals(next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `with a wish list it only comes when one of them is there`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Blade", "Light", "Spike")
        deliver("kitsune", "dough")
        assertEquals(0, notifications.size())
        assertEquals("but it goes on", next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `it names the fruits that the user was looking for`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Blade", "Kitsune", "Spike")
        deliver("kitsune", "dough")
        assertEquals("Kitsune está na loja!", title())
        assertTrue(text(), text().startsWith("Fica à venda até as "))
        assertNotNull(notification().getLargeIcon())
    }

    @Test
    fun `the island has a notice of its own`() {
        shop.choose(Shop.MIRAGE, Shop.MIRAGE.everyChange)
        sell(Shop.MIRAGE, "Bomb", "Kitsune", "Dough")
        deliver("kitsune", "dough", to = Shop.MIRAGE)
        assertEquals("Kitsune e Dough estão na Miragem!", title())
        assertTrue(text(), text().startsWith("Ficam à venda até as "))
        assertEquals(next + Shop.MIRAGE.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `both shops can have a notification at the same time`() {
        for (each in Shop.entries) shop.choose(each, each.everyChange)
        page = { stockPage(Shop.entries.associateWith { Board(next, listOf("Kitsune")) }) }
        deliver("kitsune")
        deliver("kitsune", to = Shop.MIRAGE)
        assertEquals(setOf("Kitsune está na loja!", "Kitsune está na Miragem!"), notifications.allNotifications.map { shadowOf(it).contentTitle }.toSet())
    }

    // --- When the site does not help

    @Test
    fun `it tries once more a little later when the site has not noticed the change`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Kitsune", at = next - Shop.NORMAL.cycleMs) // What it had before.
        deliver("kitsune")
        assertEquals(0, notifications.size())
        assertEquals(next + ShopNotices.DELAY_MS + ShopNotices.RETRY_MS, alarmTime())

        sell(Shop.NORMAL, "Kitsune")
        time = alarmTime()
        runBlocking { shop.deliver(Shop.NORMAL, next, listOf(FruitCatalog.find("kitsune")!!), isSecondTry = true) }
        assertEquals("Kitsune está na loja!", title())
        assertEquals(next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    private fun textWithoutTheSite(vararg wishes: String): String {
        deliver(*wishes, isSecondTry = true)
        assertEquals("A loja atualizou", title())
        return shadowOf(notification()).contentText.toString()
    }

    @Test
    fun `without internet it still says that the shop has changed, and names what the user is looking for`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        assertTrue(textWithoutTheSite().startsWith("Dá uma olhada no jogo. A próxima troca é às "))
        assertNull(notification().getLargeIcon())

        assertEquals("Tem Kitsune?", textWithoutTheSite("kitsune"))
        assertEquals("Tem Kitsune ou Dough?", textWithoutTheSite("kitsune", "dough"))
        assertEquals("Tem Kitsune, Dough, Portal, Light ou Ice?", textWithoutTheSite("kitsune", "dough", "portal", "light", "ice"))
        assertNotNull(notification().getLargeIcon())
        assertTrue(text(), text().startsWith("Tem Kitsune, Dough, Portal, Light ou Ice?\nDá uma olhada no jogo."))
    }

    // --- Everything together

    @Test
    fun `the whole path with the app closed, also after the phone restarts`() {
        runBlocking { for (fruit in listOf("dough", "kitsune", "werewolf")) app.marks.setWished(fruit, true) }
        app.shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        val first = alarmTime()
        val change = first - ShopNotices.DELAY_MS
        shop.choose(Shop.NORMAL, emptySet()) // Drops the alarm, as the system does when it turns off.
        assertTrue(alarms.alarmsOf<ShopReceiver>().isEmpty())

        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("alarm back") { alarms.alarmsOf<ShopReceiver>().isNotEmpty() }
        assertEquals(first, alarmTime())

        app.stockPage = { stockPage(mapOf(Shop.NORMAL to Board(change, listOf("Blade", "Dough", "Kitsune", "Light")))) }
        alarms.alarmsOf<ShopReceiver>().single().operation!!.send()
        waitFor("notification") { notifications.size() == 1 }
        // The rarest first, and not the mutation, which the shop does not sell.
        assertEquals("Kitsune e Dough estão na loja!", title())
        waitFor("following alarm") { alarms.alarmsOf<ShopReceiver>().singleOrNull()?.triggerAtMs == change + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS }
    }
}
