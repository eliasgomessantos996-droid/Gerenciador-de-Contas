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
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.StockRepository
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.stockPage
import com.gerenciadordecontas.waitFor
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

/** What fills the history with the app closed. */
@RunWith(AndroidJUnit4::class)
class StockWatchTest {

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val minutes = 60_000L

    /** Both shops have just changed. */
    private val change = 1_000 * Shop.NORMAL.cycleMs
    private var time = change + 10 * minutes
    private var reads = 0
    private var page: () -> String = { throw IOException() }
    private val watch = StockWatch(app, StockRepository(app, download = { reads++; page() }, now = { time })) { time }

    private fun sell(vararg fruits: String, at: Long) {
        page = { stockPage(Shop.entries.associateWith { Board(it.lastChange(at), fruits.toList()) }) }
    }

    private fun alarm() = alarms.alarmsOf<StockReceiver>().single()

    /** The alarm goes off: gives its attempt to the watch. */
    private fun ring() {
        time = alarm().triggerAtMs
        val tries = shadowOf(alarm().operation).savedIntent.getIntExtra(StockReceiver.TRIES, -1)
        runBlocking { watch.read(tries) }
    }

    @Before
    fun allowAlarms() = ShadowAlarmManager.setCanScheduleExactAlarms(true)

    @Test
    fun `it reads after every change, when the site already has it`() {
        sell("Light", at = time)
        watch.schedule()
        assertEquals("nobody has read this one yet", time + StockWatch.SOON_MS, alarm().triggerAtMs)
        ring()
        assertEquals(1, reads)
        val next = change + Shop.MIRAGE.cycleMs
        assertEquals(next + StockWatch.DELAY_MS, alarm().triggerAtMs)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm().windowLengthMs)
        assertTrue(alarm().isAllowWhileIdle)

        time += 30 * minutes
        watch.schedule()
        assertEquals("opening the app does not change that", next + StockWatch.DELAY_MS, alarm().triggerAtMs)

        sell("Bomb", at = next)
        ring()
        assertEquals(2, reads)
        assertEquals(next + Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS, alarm().triggerAtMs)
    }

    @Test
    fun `it comes after the notices, so that both make do with one read`() {
        assertTrue(StockWatch.DELAY_MS in ShopNotices.DELAY_MS + 5_000 until ShopNotices.DELAY_MS + StockWatch.RETRIES_MS.first())
    }

    @Test
    fun `without internet it tries a few times and then waits for the next change`() {
        watch.schedule()
        ring()
        for (wait in StockWatch.RETRIES_MS) {
            assertEquals(time + wait, alarm().triggerAtMs)
            ring()
        }
        assertEquals(1 + StockWatch.RETRIES_MS.size, reads)
        assertEquals("the page still tells what this one had", change + Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS, alarm().triggerAtMs)
        sell("Light", at = alarm().triggerAtMs)
        ring()
        assertEquals("and begins again", change + 2 * Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS, alarm().triggerAtMs)
    }

    @Test
    fun `when the site has not noticed the change yet it comes back later`() {
        sell("Light", at = change - 1)
        watch.schedule()
        ring()
        assertEquals(time + StockWatch.RETRIES_MS.first(), alarm().triggerAtMs)
    }

    @Test
    fun `when the island may have brought the same again it goes on looking for a while`() {
        time = change + Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS
        page = { stockPage(Shop.entries.associateWith { Board(change, listOf("Light")) }) }
        watch.schedule()
        ring()
        for (wait in StockWatch.RETRIES_MS) {
            assertEquals(time + wait, alarm().triggerAtMs)
            ring()
        }
        assertEquals(change + 2 * Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS, alarm().triggerAtMs)
    }

    @Test
    fun `it does not try again when the next change comes first`() {
        time = change + Shop.MIRAGE.cycleMs - 2 * minutes
        watch.schedule()
        ring()
        assertEquals(change + Shop.MIRAGE.cycleMs + StockWatch.DELAY_MS, alarm().triggerAtMs)
    }

    // --- Everything together

    @Test
    fun `with the app closed each change goes to the history, also after the phone restarts`() {
        for ((receiver, filter) in listOf(StockReceiver() to IntentFilter(), RescheduleReceiver() to IntentFilter(Intent.ACTION_BOOT_COMPLETED))) {
            app.packageManager.getReceiverInfo(ComponentName(app, receiver.javaClass), 0) // Fails if the manifest forgot it.
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("alarm") { alarms.alarmsOf<StockReceiver>().isNotEmpty() }

        val now = System.currentTimeMillis()
        app.stockPage = { stockPage(Shop.entries.associateWith { Board(it.lastChange(now), listOf("Kitsune", "Light"), listOf("Dough")) }) }
        alarm().operation!!.send()
        for (shop in Shop.entries) {
            fun sales() = runBlocking { app.history.history.first() }.of(shop)
            waitFor("in the history of $shop") { sales().any { it.at == shop.lastChange(now) } }
            assertEquals(listOf(listOf("kitsune", "light"), listOf("dough")), sales().take(2).map { sale -> sale.fruits.map { it.id } })
        }
        waitFor("alarm for the next one") { alarm().triggerAtMs == Shop.MIRAGE.nextChange(now) + StockWatch.DELAY_MS }
        assertEquals("it gives no notice", 0, shadowOf(app.getSystemService<NotificationManager>()!!).size())
    }
}
