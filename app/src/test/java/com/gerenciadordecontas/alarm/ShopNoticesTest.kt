package com.gerenciadordecontas.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.layout.size
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.NoticeLevel
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.stockPage
import com.gerenciadordecontas.waitFor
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

/** The notice of the shops, which has to come with the app closed. */
@RunWith(AndroidJUnit4::class)
class ShopNoticesTest {

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    /** What the site answers. Nothing, to begin with. */
    private var page: () -> String = { throw IOException() }
    private var time = 100 * Shop.NORMAL.cycleMs + 5_000
    private var next = Shop.NORMAL.nextChange(time)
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

    private fun alarmTime() = alarms.alarmsOf<ShopReceiver>().single().triggerAtMs
    private fun notification(): Notification = notifications.allNotifications.single()
    private fun title() = shadowOf(notification()).contentTitle.toString()
    private fun text() = shadowOf(notification()).bigText.toString()

    /** The same time of the following day, with nothing in the notification bar. */
    private fun tomorrow() {
        next += 24 * 3_600_000L
        time = next - 60_000
        app.getSystemService<NotificationManager>()!!.cancelAll()
    }

    /** The alarm of the change at [next] goes off a moment later. */
    private fun deliver(vararg wishes: String, to: Shop = Shop.NORMAL, tries: Int = 0) {
        time = next + ShopNotices.DELAY_MS
        runBlocking { shop.deliver(to, next, wishes.map { FruitCatalog.find(it)!! }, tries) }
    }

    /** The only alarm goes off, with everything that it brings. */
    private fun ring(vararg wishes: String) {
        val alarm = alarms.alarmsOf<ShopReceiver>().single()
        val extras = shadowOf(alarm.operation).savedIntent.extras!!
        time = alarm.triggerAtMs
        runBlocking {
            shop.deliver(
                Shop.entries[extras.getInt(ShopReceiver.SHOP)],
                extras.getLong(ShopReceiver.CHANGE),
                wishes.map { FruitCatalog.find(it)!! },
                extras.getInt(ShopReceiver.TRIES),
                extras.getBoolean(ShopReceiver.TOLD),
            )
        }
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
        runBlocking { shop.deliver(Shop.NORMAL, next, tries = 1) }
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
        assertTrue(text(), Regex("Fica à venda até as .*\\.\nCusta 8M de beli ou 4\\.000 Robux\\.").matches(text()))
        assertNotNull(notification().getLargeIcon())
    }

    @Test
    fun `it can tell only about what is rare, and always about what the user is looking for`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        shop.choose(ShopNoticeOptions(level = NoticeLevel.LEGENDARY))
        sell(Shop.NORMAL, "Blade", "Light", "Spike")
        deliver("dough")
        assertEquals(0, notifications.size())

        tomorrow()
        sell(Shop.NORMAL, "Blade", "Light", "Portal", "Phoenix")
        deliver("dough")
        assertEquals("Portal e Phoenix estão na loja!", title())
        assertTrue(text(), Regex("Ficam à venda até as .*\\.").matches(text()))

        tomorrow()
        sell(Shop.NORMAL, "Blade", "Light", "Portal", "Phoenix")
        deliver("light")
        assertEquals("Light está na loja!", title())
        assertTrue(text(), text().endsWith("\nTambém tem Portal e Phoenix."))

        tomorrow()
        sell(Shop.NORMAL, "Blade", "Light", "Portal", "Phoenix")
        shop.choose(ShopNoticeOptions(level = NoticeLevel.MYTHICAL))
        deliver()
        assertEquals("none of them is mythical", 0, notifications.size())
    }

    @Test
    fun `it can tell everything also to who is looking for a fruit`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        shop.choose(ShopNoticeOptions(level = NoticeLevel.EVERYTHING))
        sell(Shop.NORMAL, "Blade", "Light", "Spike")
        deliver("light", "dough")
        assertEquals("Light está na loja!", title())
        assertTrue(text(), text().endsWith("\nTambém tem Spike e Blade."))

        tomorrow()
        sell(Shop.NORMAL, "Blade", "Light", "Spike")
        deliver("dough")
        assertEquals("A loja atualizou", title())
        assertTrue(text(), text().startsWith("Light, Spike e Blade.\n"))
    }

    @Test
    fun `a fruit that is newer than the app is worth a notice, but not to who only wants another`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Blade", "Nova")
        deliver("dough")
        assertEquals(0, notifications.size())

        tomorrow()
        sell(Shop.NORMAL, "Blade", "Nova")
        shop.choose(ShopNoticeOptions(level = NoticeLevel.MYTHICAL))
        deliver("dough")
        assertEquals("A loja atualizou", title())
        assertTrue(text(), text().startsWith("Nova.\nA próxima troca é às "))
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

    // --- Last call

    private val lastCall get() = alarms.alarmsOf<LastCallReceiver>().single()

    /** The alarm before [change] goes off. */
    private fun lastCall(change: Long, vararg wishes: String) {
        time = change - ShopNotices.LAST_CALL_MS
        runBlocking { shop.deliverLastCall(change, wishes.map { FruitCatalog.find(it)!! }) }
    }

    @Test
    fun `there is a last call before every change, if the user asks for it`() {
        shop.schedule()
        assertTrue(alarms.alarmsOf<LastCallReceiver>().isEmpty())
        shop.choose(ShopNoticeOptions(lastCall = true))
        val change = Shop.MIRAGE.nextChange(time)
        assertEquals(change - ShopNotices.LAST_CALL_MS, lastCall.triggerAtMs)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, lastCall.windowLengthMs)
        assertTrue(lastCall.isAllowWhileIdle)

        lastCall(change)
        assertEquals("and then before the following one", next - ShopNotices.LAST_CALL_MS, lastCall.triggerAtMs)
        time = next - ShopNotices.LAST_CALL_MS + 60_000
        shop.schedule()
        assertEquals("there is no time for this one", next + Shop.MIRAGE.cycleMs - ShopNotices.LAST_CALL_MS, lastCall.triggerAtMs)

        assertEquals("it is remembered", ShopNoticeOptions(lastCall = true), ShopNotices(app, app.stock).options.value)
        shop.choose(ShopNoticeOptions())
        assertTrue(alarms.alarmsOf<LastCallReceiver>().isEmpty())
    }

    @Test
    fun `the last call names what is about to leave, and takes the place of the notice of when it came`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        shop.choose(ShopNoticeOptions(lastCall = true))
        sell(Shop.NORMAL, "Kitsune", "Dough", "Light")
        deliver("kitsune", "dough", "tiger")
        assertEquals("Kitsune e Dough estão na loja!", title())

        lastCall(next + Shop.MIRAGE.cycleMs, "kitsune", "dough", "tiger")
        assertEquals("only the island is about to change", "Kitsune e Dough estão na loja!", title())
        lastCall(next + Shop.NORMAL.cycleMs, "kitsune", "dough", "tiger")
        assertEquals("Última chamada: Kitsune e Dough", title())
        assertTrue(text(), Regex("Saem da loja às .*\\. Faltam 15 minutos\\.").matches(text()))
        assertTrue(notification().extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(next + Shop.NORMAL.cycleMs, notification().`when`)
        assertEquals(ShopNotices.LAST_CALL_MS, notification().timeoutAfter)
    }

    @Test
    fun `there is no hurry for what the other shop still has, and what leaves both is told once`() {
        shop.choose(ShopNoticeOptions(lastCall = true))
        page = { stockPage(mapOf(Shop.NORMAL to Board(next, listOf("Kitsune")), Shop.MIRAGE to Board(Shop.MIRAGE.lastChange(time), listOf("Kitsune", "Dough")))) }
        lastCall(next + Shop.MIRAGE.cycleMs, "kitsune")
        assertEquals(0, notifications.size())
        lastCall(next + Shop.MIRAGE.cycleMs, "kitsune", "dough")
        assertEquals("Última chamada: Dough", title())
        assertTrue(text(), text().startsWith("Sai da Miragem às "))
        app.getSystemService<NotificationManager>()!!.cancelAll()
        lastCall(next + Shop.NORMAL.cycleMs, "kitsune")
        assertEquals("Última chamada: Kitsune", title())
        assertTrue(text(), text().startsWith("Sai da loja às "))
    }

    @Test
    fun `a last call that comes too late says nothing`() {
        shop.choose(ShopNoticeOptions(lastCall = true))
        sell(Shop.NORMAL, "Kitsune")
        time = next + Shop.NORMAL.cycleMs + 1_000
        runBlocking { shop.deliverLastCall(next + Shop.NORMAL.cycleMs, listOf(FruitCatalog.find("kitsune")!!)) }
        assertEquals(0, notifications.size())
        time = next + Shop.NORMAL.cycleMs - 50_000 // The phone was saving battery.
        runBlocking { shop.deliverLastCall(next + Shop.NORMAL.cycleMs, listOf(FruitCatalog.find("kitsune")!!)) }
        assertTrue(text(), text().endsWith(" Falta 1 minuto."))
    }

    // --- When the site does not help

    @Test
    fun `it tries again a little later when the site has not noticed the change`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        sell(Shop.NORMAL, "Kitsune", at = next - Shop.NORMAL.cycleMs) // What it had before.
        deliver("kitsune")
        assertEquals(0, notifications.size())
        assertEquals(next + ShopNotices.DELAY_MS + StockWatch.RETRIES_MS.first(), alarmTime())

        sell(Shop.NORMAL, "Kitsune")
        ring("kitsune")
        assertEquals("Kitsune está na loja!", title())
        assertEquals(next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    /** Only the island changes [alone], two hours after both. */
    private val alone get() = next + Shop.MIRAGE.cycleMs

    /** The site shows the normal shop as it was at [next], and what the island has since [at]. */
    private fun sellInTheIsland(vararg fruits: String, at: Long) {
        page = { stockPage(mapOf(Shop.NORMAL to Board(next, listOf("Light")), Shop.MIRAGE to Board(at, fruits.toList()))) }
    }

    private fun seen() = app.getSystemService<NotificationManager>()!!.cancelAll()

    @Test
    fun `when the island may have brought the same again it asks, only once, and goes on looking`() {
        shop.choose(Shop.MIRAGE, setOf(Shop.MIRAGE.position(alone)))
        sellInTheIsland("Kitsune", "Blade", at = next)
        ring("kitsune")
        assertEquals("the site may be about to notice the change", 0, notifications.size())
        ring("kitsune")
        assertEquals("Kitsune ainda está na Miragem?", title())
        assertTrue(text(), text().startsWith("Parece que a Miragem repetiu as frutas.\nA próxima troca é às "))
        assertNotNull(notification().getLargeIcon())
        seen()
        ring("kitsune")
        assertEquals(0, notifications.size())

        // The site was only late.
        sellInTheIsland("Kitsune", "Dough", at = alone + 5 * 60_000)
        ring("kitsune", "dough")
        assertEquals("Kitsune e Dough estão na Miragem!", title())
        assertEquals("the same time of the following day", alone + 24 * 3_600_000L + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `what it asked goes away when the answer is no`() {
        shop.choose(Shop.MIRAGE, setOf(Shop.MIRAGE.position(alone)))
        sellInTheIsland("Kitsune", at = next)
        repeat(2) { ring("kitsune") }
        assertEquals("Kitsune ainda está na Miragem?", title())
        sellInTheIsland("Blade", at = alone)
        ring("kitsune")
        assertEquals(0, notifications.size())
        assertEquals(alone + 24 * 3_600_000L + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `without a wish list it tells what may have come again`() {
        shop.choose(Shop.MIRAGE, setOf(Shop.MIRAGE.position(alone)))
        sellInTheIsland("Kitsune", "Blade", at = next)
        repeat(2) { ring() }
        assertEquals("Parece que a Miragem repetiu as frutas", title())
        assertTrue(text(), text().startsWith("Kitsune e Blade.\nA próxima troca é às "))
        // Who only wants to hear about what is rare gets the rare ones in the title.
        seen()
        shop.choose(ShopNoticeOptions(level = NoticeLevel.MYTHICAL))
        runBlocking { shop.deliver(Shop.MIRAGE, alone) }
        assertEquals("Kitsune ainda está na Miragem?", title())
    }

    @Test
    fun `when only the other shop changes there is no doubt that this one brought the same again`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        page = { stockPage(mapOf(Shop.NORMAL to Board(next - Shop.NORMAL.cycleMs, listOf("Kitsune")), Shop.MIRAGE to Board(next, listOf("Blade")))) }
        ring("kitsune")
        assertEquals(0, notifications.size())
        ring("kitsune")
        assertEquals("Kitsune está na loja!", title())
        assertEquals(next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    @Test
    fun `it tells what came when the internet is back, and gives up after a while`() {
        shop.choose(Shop.NORMAL, Shop.NORMAL.everyChange)
        repeat(3) { ring("kitsune") }
        assertEquals("A loja atualizou", title())
        sell(Shop.NORMAL, "Kitsune")
        ring("kitsune")
        assertEquals("Kitsune está na loja!", title())

        page = { throw IOException() }
        val change = next + Shop.NORMAL.cycleMs
        repeat(StockWatch.RETRIES_MS.size) { ring("kitsune") }
        assertTrue("still trying", alarmTime() < change + 2 * 3_600_000L)
        ring("kitsune")
        assertEquals(change + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS, alarmTime())
    }

    private fun textWithoutTheSite(vararg wishes: String): String {
        deliver(*wishes, tries = 1)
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
