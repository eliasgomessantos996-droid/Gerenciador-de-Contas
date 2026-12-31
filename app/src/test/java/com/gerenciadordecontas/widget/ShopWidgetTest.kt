package com.gerenciadordecontas.widget

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.R
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.alarm.RescheduleReceiver
import com.gerenciadordecontas.alarm.StockReceiver
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.SiteProblem
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.Stocks
import com.gerenciadordecontas.stockPage
import com.gerenciadordecontas.waitFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/**
 * What the shops have, on the home screen and in the notification bar. With `-Pscreenshots` it also writes pictures of it
 * to `app/build/screens`.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi")
class ShopWidgetTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)
    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)
    private val manager = AppWidgetManager.getInstance(app)

    /** The normal shop changed 46 minutes and 16 seconds ago, and the island with it. */
    private val change = 124_000 * Shop.NORMAL.cycleMs
    private val time = change + 46 * 60_000L + 16_000

    private val board = ShopBoard(app, MutableStateFlow(StockState()), flowOf(emptyMap()), MutableStateFlow(ShopNoticeOptions())) { time }

    private fun fruits(vararg ids: String): List<Fruit> = ids.map { FruitCatalog.find(it)!! }

    private val normal = fruits("kitsune", "dark", "smoke", "blade")
    private val mirage = fruits("dough", "portal", "light", "ice", "spike", "bomb", "blade")

    private fun state(normal: List<Fruit>? = this.normal, mirage: List<Fruit>? = this.mirage, at: Long = change, problem: SiteProblem? = null) = StockState(
        Stocks(at, buildMap {
            normal?.let { put(Shop.NORMAL, Stock(at, it)) }
            mirage?.let { put(Shop.MIRAGE, Stock(at, it)) }
        }),
        problem = problem,
    )

    private fun widget(width: Int, height: Int, state: StockState = state(), wishes: List<Fruit> = emptyList()) =
        board.widget(ShopBoard.Content(state, wishes, time), width, height)

    private fun read(views: RemoteViews) = texts(views.apply(app, null), pictures = true)

    @Before
    fun allowAlarms() = ShadowAlarmManager.setCanScheduleExactAlarms(true)

    // --- What it says

    private val toNormal = "3:13:44"
    private val toMirage = "1:13:44"

    @Test
    fun `both shops with their countdowns`() {
        val expected = listOf(
            "Loja normal", "Loja normal", toNormal, "Kitsune, Dark, Smoke e Blade",
            "Ilha da Miragem", "Ilha da Miragem", toMirage, "Dough, Portal, Light, Ice, Spike, Bomb e Blade",
        )
        assertEquals(expected, read(widget(336, 180)))
        assertEquals("without room for the names", expected.filterIndexed { index, _ -> index % 4 != 1 }, read(widget(150, 180)))
        assertEquals("in one line each", expected.filterIndexed { index, _ -> index % 4 != 1 }.let { listOf(it[0], it[2], it[1], it[3], it[5], it[4]) }, read(widget(336, 84)))
        assertEquals("without room for the clock", listOf(expected[0], expected[3], expected[4], expected[7]), read(widget(150, 84)))
    }

    @Test
    fun `with room for only one shop it is the one that matters more`() {
        assertEquals("Loja normal", read(widget(336, 40, state(fruits("blade"), fruits("spike")))).first())
        assertEquals("Ilha da Miragem", read(widget(336, 40, state(fruits("blade"), fruits("dough")))).first())
        assertEquals("Loja normal", read(widget(336, 40, state(fruits("blade"), fruits("dough")), fruits("blade"))).first())
    }

    @Test
    fun `when a shop has changed it says so until somebody reads it`() {
        val waiting = "Vendo o que tem…"
        assertEquals(listOf("Loja normal", "Loja normal", toNormal, waiting), read(widget(336, 180, state(at = change - 1_000_000))).take(4))
        val half = read(widget(336, 180, state(normal = null)))
        assertEquals(waiting, half[3])
        assertEquals("Dough, Portal, Light, Ice, Spike, Bomb e Blade", half[7])
        val failed = read(widget(336, 180, state(at = change - 1_000_000, problem = SiteProblem.NO_ANSWER)))
        assertEquals("Não deu para ver. Toque aqui.", failed[3])
    }

    /** Two hours after the [time] of the others only the island has to change, and the site shows what was there before. */
    private fun unchanged(width: Int, height: Int): RemoteViews {
        val later = time + Shop.MIRAGE.cycleMs
        val stocks = Stocks(later, state().stocks!!.shops.mapValues { (_, stock) -> stock.copy(seenAt = later) })
        return board.widget(ShopBoard.Content(StockState(stocks), wishes = emptyList(), later), width, height)
    }

    /** Both shops should have changed, and the site did not notice it. */
    private val late = state(at = change - 1_000_000).stocks!!.let { stocks ->
        StockState(stocks.copy(shops = stocks.shops.mapValues { (_, stock) -> stock.copy(seenAt = time) }))
    }

    @Test
    fun `it does not wait forever for what the site does not notice`() {
        val fruits = "Dough, Portal, Light, Ice, Spike, Bomb e Blade"
        assertEquals(listOf("Ilha da Miragem", "Miragem: repetiu?", toMirage, fruits), read(unchanged(336, 180)).drop(4))
        assertEquals("with less room", listOf("Ilha da Miragem", "Miragem", toMirage, fruits), read(unchanged(176, 180)).drop(4))
        assertEquals("the normal one is right", listOf("Loja normal", "Loja normal", "1:13:44", "Kitsune, Dark, Smoke e Blade"), read(unchanged(336, 180)).take(4))
        assertEquals(listOf("Site atrasado", "Site atrasado"), read(widget(336, 180, late)).slice(listOf(3, 7)))
    }

    @Test
    fun `a fruit that is newer than the app goes by its name`() {
        val state = StockState(Stocks(change, mapOf(Shop.NORMAL to Stock(change, emptyList(), unknown = listOf("Nova")))))
        assertEquals("Nova", read(widget(336, 180, state))[3])
    }

    @Test
    fun `it opens the shop`() {
        widget(336, 180).apply(app, null).findViewById<View>(android.R.id.background).performClick()
        assertEquals("com.gerenciadordecontas.OPEN_SHOP", shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun `the fruits get as big as they can`() {
        assertEquals(BlockGrid(4, 1, 40), blockGrid(4, 312, 40, gap = 4, max = 56))
        assertEquals("in two rows they are bigger", BlockGrid(4, 2, 56), blockGrid(7, 312, 116, gap = 4, max = 56))
        assertEquals(BlockGrid(9, 1, 31), blockGrid(9, 312, 40, gap = 4, max = 56))
        assertNull(blockGrid(9, 20, 10, gap = 4, max = 56))
    }

    // --- When it changes

    /** Robolectric does not deliver to the receivers of the manifest without a filter. */
    private fun registerReceivers() {
        for ((receiver, filter) in listOf(
            BoardReceiver() to IntentFilter(),
            StockReceiver() to IntentFilter(),
            RescheduleReceiver() to IntentFilter(Intent.ACTION_BOOT_COMPLETED),
        )) {
            app.packageManager.getReceiverInfo(ComponentName(app, receiver.javaClass), 0) // Fails if the manifest forgot it.
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
    }

    private fun sell(normal: List<String>, mirage: List<String>) {
        val now = System.currentTimeMillis()
        app.stockPage = {
            stockPage(mapOf(Shop.NORMAL to Board(Shop.NORMAL.lastChange(now), normal), Shop.MIRAGE to Board(Shop.MIRAGE.lastChange(now), mirage)))
        }
    }

    private val redraw get() = alarms.alarmsOf<BoardReceiver>().singleOrNull()

    @Test
    fun `the widget follows the shops with the app closed`() {
        registerReceivers()
        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("alarm that reads the shops") { alarms.alarmsOf<StockReceiver>().isNotEmpty() }
        assertNull("nobody is looking", redraw)

        val widget = shadowOf(manager).createWidget(ShopWidget::class.java, R.layout.widget_shops)
        manager.waitFor(widget, "Loja normal", "Vendo o que tem…", "h:mm:ss", "Ilha da Miragem", "Vendo o que tem…", "h:mm:ss", pictures = true)
        waitFor("alarm to draw it again") { redraw != null }
        assertTrue(redraw!!.triggerAtMs - System.currentTimeMillis() in 1..Shop.MIRAGE.cycleMs)
        assertEquals("the phone may go on sleeping", AlarmManager.RTC, redraw!!.type)

        sell(listOf("Kitsune", "Blade"), listOf("Dough"))
        alarms.alarmsOf<StockReceiver>().single().operation!!.send()
        manager.waitFor(widget, "Loja normal", "Kitsune e Blade", "h:mm:ss", "Ilha da Miragem", "Dough", "h:mm:ss", pictures = true)
    }

    @Test
    fun `the app asks the home screen to add it, where that is possible`() {
        shadowOf(manager).setRequestPinAppWidgetSupported(false)
        assertFalse(board.requestPin())
        shadowOf(manager).setRequestPinAppWidgetSupported(true)
        assertTrue(board.requestPin())
    }

    // --- The notification that stays in the bar

    private fun pinned(): Notification? =
        notifications.allNotifications.singleOrNull { NotificationManagerCompat.IMPORTANCE_LOW == channelOf(it) && it.flags and Notification.FLAG_GROUP_SUMMARY == 0 }

    private fun channelOf(notification: Notification) =
        app.getSystemService<NotificationManager>()!!.getNotificationChannel(notification.channelId).importance

    private fun text() = pinned()?.let { shadowOf(it).contentText?.toString() }

    @Test
    fun `the shops stay in the notification bar for as long as the user wants`() {
        registerReceivers()
        sell(listOf("Kitsune", "Blade"), listOf("Dough"))
        runBlocking {
            app.stock.refresh()
            app.board.refresh()
        }
        assertEquals(0, notifications.size())

        app.shop.choose(ShopNoticeOptions(pinned = true))
        runBlocking { app.board.refresh() }
        assertEquals("Loja normal: Kitsune e Blade. Ilha da Miragem: Dough", text())
        assertEquals("À venda agora", shadowOf(pinned()).contentTitle)
        assertTrue(pinned()!!.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertNotNull("it changes with the shops", redraw)
        val views = @Suppress("DEPRECATION") listOf(pinned()!!.contentView, pinned()!!.bigContentView)
        for (view in views) assertEquals(listOf("Kitsune e Blade", "Dough"), read(view).filter { it in setOf("Kitsune e Blade", "Dough") })

        notifications.cancelAllForTest()
        app.sendBroadcast(Intent(Intent.ACTION_BOOT_COMPLETED))
        waitFor("back after the phone restarts") { pinned() != null }

        pinned()!!.actions.single().actionIntent.send()
        waitFor("gone") { notifications.size() == 0 }
        assertFalse(app.shop.options.value.pinned)
        waitFor("nothing to draw") { redraw == null }
    }

    private fun org.robolectric.shadows.ShadowNotificationManager.cancelAllForTest() {
        app.getSystemService<NotificationManager>()!!.cancelAll()
        assertEquals(0, size())
    }

    @Test
    fun `it follows what happens in the app`() {
        app.keepWidgetsUpdated()
        app.shop.choose(ShopNoticeOptions(pinned = true))
        waitFor("shown") { text() == "Vendo o que tem…" }
        sell(listOf("Kitsune", "Blade"), listOf("Dough"))
        runBlocking { app.stock.refresh(askedByUser = true) }
        waitFor("read") { text() == "Loja normal: Kitsune e Blade. Ilha da Miragem: Dough" }
        app.shop.choose(ShopNoticeOptions())
        waitFor("gone") { notifications.size() == 0 }
    }

    // --- Pictures

    @Composable
    private fun Widget(width: Int, height: Int, state: StockState = state(), wishes: List<Fruit> = emptyList()) =
        Drawn(widget(width, height, state, wishes), width, height)

    private val full = state(
        normal = fruits("dough", "portal", "light", "dark", "ice", "smoke", "spike", "bomb", "blade"),
        mirage = fruits("kitsune", "tiger", "mammoth", "shadow", "buddha", "phoenix", "light", "eagle", "ice", "spike", "bomb", "blade"),
    )

    @Test
    fun `pictures of every size`() = compose.photograph("158-widget-loja") {
        Widget(336, 180, wishes = fruits("kitsune", "dough"))
        Widget(336, 84)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Widget(150, 180, wishes = fruits("dough"))
            Widget(176, 130)
        }
        Widget(250, 110, full)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Widget(150, 64)
            Widget(176, 48)
        }
    }

    @Test
    fun `pictures of every state`() = compose.photograph("159-widget-loja-estados") {
        Widget(336, 220, full, wishes = fruits("kitsune", "light"))
        Widget(336, 130, state(at = change - 1_000_000))
        Widget(336, 130, state(at = change - 1_000_000, problem = SiteProblem.NO_ANSWER))
        Widget(336, 64, state(at = change - 1_000_000, problem = SiteProblem.NO_ANSWER))
        Widget(150, 130, state(at = change - 1_000_000, problem = SiteProblem.NO_ANSWER))
    }

    @Test
    fun `pictures of when the site notices no change`() = compose.photograph("169-widget-loja-repetiu") {
        Drawn(unchanged(336, 180), 336, 180)
        Drawn(unchanged(336, 84), 336, 84)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Drawn(unchanged(150, 130), 150, 130)
            Widget(176, 130, late)
        }
        Widget(336, 64, late)
        Drawn(unchanged(210, 130), 210, 130)
    }

    /** The one in the list of widgets of the phone, `widget_shops_preview.webp`. */
    @Test
    fun `picture for the list of widgets`() = compose.photograph("160-widget-loja-previa") {
        Widget(336, 156, state(fruits("dough", "portal", "light", "dark", "spike"), fruits("kitsune", "phoenix", "eagle", "ice", "smoke", "bomb")))
    }

    @Test
    fun `picture with large text`() {
        RuntimeEnvironment.setFontScale(1.5f)
        compose.photograph("161-widget-loja-letra-grande") {
            Widget(336, 180)
            Widget(336, 84)
            Widget(150, 180)
            Widget(336, 130, state(at = change - 1_000_000, problem = SiteProblem.NO_ANSWER))
        }
    }

    /** In the colours of the phone, which are not the ones of the app. */
    private fun notification(name: String, background: Long) = compose.photograph(name, SolidColor(Color(background))) {
        for (state in listOf(full, state(), state(at = change - 1_000_000))) {
            val content = ShopBoard.Content(state, fruits("kitsune", "light"), time)
            Drawn(board.notice(content, R.layout.notice_shop_line, 200, 21), 290, 48)
            Drawn(board.notice(content, R.layout.notice_shop, 270, 40), 290, 150)
        }
    }

    @Test
    fun `picture of the notification in a light bar`() = notification("162-loja-fixa-clara", 0xFFF3F5F8)

    @Test
    fun `picture of the notification in a dark bar`() {
        RuntimeEnvironment.setQualifiers("+night")
        notification("163-loja-fixa-escura", 0xFF22282E)
    }
}
