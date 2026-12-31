package com.gerenciadordecontas.ui

import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.data.AccountRepository.Password
import com.gerenciadordecontas.data.SiteProblem
import com.gerenciadordecontas.data.StockState
import com.gerenciadordecontas.data.ValuesState
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Demand
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.GamePassCatalog
import com.gerenciadordecontas.domain.ListedValue
import com.gerenciadordecontas.domain.NoticeLevel
import com.gerenciadordecontas.domain.OwnedFruit
import com.gerenciadordecontas.domain.Presents
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.RollStats
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ShopHistory
import com.gerenciadordecontas.domain.ShopNoticeOptions
import com.gerenciadordecontas.domain.ShopPast
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.domain.Stocks
import com.gerenciadordecontas.domain.Tradable
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.TradeItem
import com.gerenciadordecontas.domain.Trend
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.domain.ValueTable
import com.gerenciadordecontas.domain.byFruit
import com.gerenciadordecontas.domain.wishedInShop
import com.gerenciadordecontas.pastSales
import com.gerenciadordecontas.shopPast
import com.gerenciadordecontas.ui.accounts.AccountFormScreen
import com.gerenciadordecontas.ui.accounts.AccountScreen
import com.gerenciadordecontas.ui.accounts.AccountsScreen
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.ItemImages
import com.gerenciadordecontas.ui.fruits.AccountFruitsScreen
import com.gerenciadordecontas.ui.fruits.FruitScreen
import com.gerenciadordecontas.ui.fruits.FruitsScreen
import com.gerenciadordecontas.ui.fruits.RolledFruitScreen
import com.gerenciadordecontas.ui.fruits.ValueSheet
import com.gerenciadordecontas.ui.fruits.ValuesScreen
import com.gerenciadordecontas.ui.fruits.WishListScreen
import com.gerenciadordecontas.ui.rolls.RollsScreen
import com.gerenciadordecontas.ui.settings.SettingsScreen
import com.gerenciadordecontas.ui.shop.FruitHistoryScreen
import com.gerenciadordecontas.ui.shop.HistoryScreen
import com.gerenciadordecontas.ui.shop.HistoryView
import com.gerenciadordecontas.ui.shop.RobuxScreen
import com.gerenciadordecontas.ui.shop.ShopLinks
import com.gerenciadordecontas.ui.shop.ShopScreen
import com.gerenciadordecontas.ui.shop.where
import com.gerenciadordecontas.ui.spin.SpinPanel
import com.gerenciadordecontas.ui.spin.SpinPanelSize
import com.gerenciadordecontas.ui.spin.WindowPermission
import com.gerenciadordecontas.ui.theme.AppTheme
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.TimerScreen
import com.gerenciadordecontas.ui.trade.SuggestionsScreen
import com.gerenciadordecontas.ui.trade.TradePickerScreen
import com.gerenciadordecontas.ui.trade.TradeScreen
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Opens every screen with plenty of data. To look at the pictures, run
 * `./gradlew testDebugUnitTest --tests '*ScreensTest' -Pscreenshots` and open `app/build/screens`.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi")
class ScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val brasilia = ZoneId.of("America/Sao_Paulo")
    private var time = at("2026-12-28T19:47")
    private val minute = 60_000L

    private fun at(time: String) = LocalDateTime.parse(time).atZone(brasilia).toInstant().toEpochMilli()

    @Before
    fun preparePhone() {
        TimeZone.setDefault(TimeZone.getTimeZone(brasilia))
        Settings.System.putString(app.contentResolver, Settings.System.TIME_12_24, "24")
        ItemImages.loadAll(app.resources)
    }

    private fun account(id: Long, name: String, readyIn: Long?, vararg fruits: Pair<String, Int>, notes: String = "") = Account(
        id = id,
        name = name,
        hasPassword = true,
        notes = notes,
        color = id.toInt() - 1,
        readyAt = readyIn?.let { time + it * minute },
        fruits = fruits.map { (fruit, quantity) -> OwnedFruit(FruitCatalog.find(fruit)!!, quantity) }.sortedWith(compareBy(RarestFirst) { it.fruit }),
    )

    private fun roll(id: Long, account: Long?, at: String, fruit: String?, kept: Boolean = true) =
        Roll(id, account, at(at), fruit?.let { FruitCatalog.find(it)!! }, kept)

    /** The latest first. */
    private val rolls = listOf(
        roll(9, 2, "2026-12-28T19:45", "portal"),
        roll(8, 7, "2026-12-28T19:10", "magma", kept = false),
        roll(7, 3, "2026-12-28T18:34", null),
        roll(6, 5, "2026-12-28T17:53", "smoke"),
        roll(5, 1, "2026-12-28T15:02", "light"),
        roll(4, 1, "2026-12-27T23:58", "dough"),
        roll(3, null, "2026-12-27T10:00", "spin", kept = false),
        roll(2, 4, "2026-12-26T09:12", "diamond"),
        roll(1, 6, "2026-12-26T08:00", "ice"),
    )

    private val accounts = listOf(
        account(1, "farm_01", null, "kitsune" to 1, "dough" to 2, "buddha" to 1, "light" to 3, "ice" to 1, "rocket" to 5, "spin" to 2),
        account(2, "farm_02", 118, "dragon_east" to 1, "portal" to 1, notes = "Está no Sea 3, perto do castelo."),
        account(3, "KitsuneHunter_BR2026", 47),
        account(4, "conta reserva", -12, "werewolf" to 1),
        account(5, "nome_de_conta_realmente_muito_comprido", 6, "smoke" to 1),
        account(6, "farm_10", -60 * 26),
        account(7, "zz", 83, "magma" to 1),
    ).map { account -> if (account.readyAt == null) account else account.copy(lastRoll = rolls.first { it.accountId == account.id }) }

    /** As if the site said the same as the list that comes with the app, with the trends of the day and the scrolls. */
    private val table = run {
        fun read(all: Map<String, ListedValue>, vararg trends: Pair<Trend, List<String>>) = all.mapValues { (id, listed) ->
            val trend = trends.firstOrNull { (_, ids) -> id in ids }?.first
            listed.copy(trend = trend, demand = listed.demand ?: Demand.LOW, source = ListedValue.Source.VULCAN)
        }
        val list = ValueList.table
        val scrolls = mapOf("pass_mythical_scrolls" to 1_200_000_000L, "pass_legendary_scrolls" to 480_000_000L)
        list + ValueTable(
            normal = read(
                list.normal,
                Trend.OVERPAID to listOf("dragon_west", "dragon_east", "kitsune", "gas", "pass_double_money"),
                Trend.UNDERPAID to listOf("control"),
                Trend.RISING to listOf("magnet", "dough", "pass_fruit_storage"),
                Trend.FALLING to listOf("venom", "empyrean", "pass_fast_boats"),
                Trend.UNSTABLE to listOf("werewolf"),
            ) + scrolls.mapValues { ListedValue(it.value, demand = Demand.LOW, source = ListedValue.Source.VULCAN) },
            permanent = read(list.permanent, Trend.OVERPAID to listOf("kitsune", "venom"), Trend.UNDERPAID to listOf("dough", "tiger")),
        )
    }

    /** Read 12 minutes ago, like the [stock]. */
    private val values get() = ValuesState(table.copy(readAt = time - 12 * minute))

    private fun listed(id: String) = table.marks.getValue(id)

    /** The table, with two values typed over it and three fruits wished for. */
    private val marks = table.marks +
        mapOf(
            "dragon_east" to listed("dragon_east").copy(value = 2_500_000_000, valuedAt = at("2026-12-01T12:00")),
            "dough" to listed("dough").copy(value = 33_000_000, valuedAt = at("2026-12-25T10:00")),
        ) +
        listOf("kitsune", "light", "portal").associateWith { listed(it).copy(wished = true) }

    /** As when the game has a new fruit and nobody knows yet what it is worth. */
    private fun without(vararg ids: String) = marks + ids.associateWith { FruitMark() }

    private fun fruits(vararg ids: String) = ids.map { FruitCatalog.find(it)!! }

    /** Read 12 minutes ago. In the normal shop there is a fruit the user is looking for, and the island has many. */
    private val stock
        get() = StockState(
            Stocks(
                readAt = time - 12 * minute,
                shops = mapOf(
                    Shop.NORMAL to Stock(Shop.NORMAL.lastChange(time) - 18_000, fruits("kitsune", "light", "spike", "blade"), fruits("quake", "rubber", "smoke")),
                    Shop.MIRAGE to Stock(
                        Shop.MIRAGE.lastChange(time) - 18_000,
                        fruits("dragon_east", "ghost", "magma", "dark", "flame", "spike", "bomb", "smoke"),
                        fruits("eagle", "dark", "sand", "flame", "bomb", "spring"),
                    ),
                ),
            ),
        )

    private val onSale get() = stock.stocks!!.current(time).byFruit()

    private val past get() = shopPast(time, stock.stocks)

    private val stats = RollStats(total = 42, times = mapOf("rocket" to 11, "spin" to 9, "dough" to 1, "flame" to 7, "ice" to 5))

    private fun show(picture: String, tab: Tab? = null, fontScale: Float = 1f, content: @Composable (State<Long>) -> Unit) {
        val now = mutableLongStateOf(time)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AppTheme {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Palette.Deep, 0.4f to Palette.Abyss))) {
                        content(now)
                        if (tab != null) Dock(tab, available = 3, {}, Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
        photograph(picture)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun photograph(name: String) {
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/$name.png")
    }

    @Composable
    private fun Timer(
        accounts: List<Account>,
        now: State<Long>,
        stock: StockState = this.stock,
        presents: Presents.Choice = Presents.Choice(),
        onPresents: (Presents.Choice) -> Unit = {},
        rolls: List<Roll> = this.rolls,
        spinning: Long? = null,
    ) = TimerScreen(accounts, rolls, now, stock, marks.wishedInShop(), false, {}, presents, onPresents, spinning, {}, {}, {}, {}, {}, {}, {})

    // --- Tabs

    @Test
    fun accounts() {
        show("01-contas", Tab.ACCOUNTS) { AccountsScreen(accounts, marks, emptyMap(), it, {}, {}, {}, {}, {}) }
        compose.onNodeWithText("7 contas  ·  3 disponíveis").assertIsDisplayed()
        compose.onNodeWithText("Libera em 1:58:00").assertIsDisplayed()
        compose.onNodeWithText("Tudo guardado").assertIsDisplayed()
        compose.onNodeWithContentDescription("4,24B").assertIsDisplayed()
        compose.onNodeWithText("2,51B").assertIsDisplayed()
    }

    @Test
    fun `accounts with fruits that have no value yet`() {
        show("52-contas-sem-valores", Tab.ACCOUNTS) { AccountsScreen(accounts, without("werewolf", "portal"), emptyMap(), it, {}, {}, {}, {}, {}) }
        compose.onNodeWithContentDescription("3,09B + ?").assertIsDisplayed()
        compose.onNodeWithText("2,5B + ?").assertIsDisplayed()
    }

    @Test
    fun `no accounts`() {
        show("02-contas-vazio", Tab.ACCOUNTS) { AccountsScreen(emptyList(), marks, emptyMap(), it, {}, {}, {}, {}, {}) }
        compose.onNodeWithText("Nenhuma conta por aqui").assertIsDisplayed()
    }

    @Test
    fun `searching for a fruit in the accounts`() {
        val more = accounts.map { if (it.id == 3L) it.copy(fruits = listOf(OwnedFruit(FruitCatalog.find("kitsune")!!, 2))) else it }
        show("80-busca-fruta", Tab.ACCOUNTS) { AccountsScreen(more, marks, onSale, it, {}, {}, {}, {}, {}) }
        compose.onNode(hasSetTextAction()).performTextInput("kitsune")
        photograph("80-busca-fruta")
        compose.onNodeWithText("Mítica  ·  3 guardadas").assertIsDisplayed()
        compose.onNodeWithText("farm_01").assertIsDisplayed()
        // Once for the fruit it has and once for its own name.
        compose.onAllNodesWithText("KitsuneHunter_BR2026").assertCountEquals(2)
        compose.onNodeWithText("farm_02").assertDoesNotExist()

        compose.onNode(hasSetTextAction()).performTextReplacement("dragon")
        photograph("81-busca-dragon")
        compose.onNodeWithText("Dragon (East)").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma conta tem").assertIsDisplayed()
        compose.onNodeWithText("Dragon (West)").assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextReplacement("nada disso")
        compose.onNodeWithText("Nenhuma conta ou fruta com “nada disso”").assertIsDisplayed()
    }

    @Test
    fun timer() {
        show("03-contador", Tab.TIMER) { Timer(accounts, it) }
        compose.onNodeWithText("3 disponíveis  ·  próxima em 6 min").assertIsDisplayed()
        compose.onNodeWithText("há 12 min").assertIsDisplayed()
        compose.onNodeWithText("5 giros hoje").assertIsDisplayed()
    }

    @Test
    fun `timer with everything blocked`() {
        show("04-contador-bloqueadas", Tab.TIMER) { now -> Timer(accounts.filter { !Cooldown.isReady(it.readyAt, time) }, now) }
        compose.onNodeWithText("0:06:00").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma disponível  ·  próxima em 6 min").assertIsDisplayed()
        compose.onNodeWithContentDescription("Saiu Smoke. Corrigir").assertIsDisplayed()
        compose.onNodeWithContentDescription("Registrar a fruta que saiu").assertIsDisplayed()
    }

    @Test
    fun `timer without accounts`() {
        show("05-contador-vazio", Tab.TIMER) { Timer(emptyList(), it, rolls = emptyList()) }
        compose.onNodeWithText("Nada para contar ainda").assertIsDisplayed()
    }

    // --- The shops

    private var notices by mutableStateOf(Shop.entries.associateWith { emptySet<Int>() })
    private var noticeOptions by mutableStateOf(ShopNoticeOptions())
    private var beli by mutableStateOf<Long?>(null)

    /** The last place the user went to. */
    private var opened = ""

    private fun showShop(
        picture: String,
        fontScale: Float = 1f,
        marks: Map<String, FruitMark> = this.marks,
        past: ShopPast? = this.past,
        stock: (now: Long) -> StockState = { this.stock },
    ) = show(picture, Tab.SHOP, fontScale) { now ->
        ShopScreen(
            now = now,
            stock = stock(now.value),
            past = past,
            marks = marks,
            accounts = accounts,
            notices = notices,
            onChooseNotices = { shop, times -> notices = notices + (shop to times) },
            options = noticeOptions,
            onChooseOptions = { noticeOptions = it },
            beli = beli,
            onBeli = { beli = it },
            links = ShopLinks(
                onFruit = { opened = "fruit ${it.id}" },
                onPast = { opened = "past of ${it.id}" },
                onSearch = { opened = "search" },
                onHistory = { opened = "history" },
                onRecords = { opened = "records" },
                onRobux = { opened = "robux" },
                onWishes = { opened = "wishes" },
            ),
            onRefresh = { opened = "refresh" },
            onShare = { opened = "share" },
            onAddWidget = { opened = "widget" },
        )
    }

    @Test
    fun `the shops in the timer`() {
        time = at("2026-12-28T14:20")
        show("23-loja", Tab.TIMER) { Timer(accounts, it) }
        compose.onNodeWithText("2:40:00").assertIsDisplayed()
        compose.onNodeWithText("0:40:00").assertIsDisplayed()
        compose.onNodeWithContentDescription("Kitsune, Light, Spike, Blade").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dragon (East), Ghost, Magma, Dark, Flame, Spike, Bomb, Smoke").assertIsDisplayed()
    }

    @Test
    fun `the shops in the timer when there is no way to know what they have`() {
        time = at("2026-12-28T14:20")
        var stock by mutableStateOf(StockState(problem = SiteProblem.NO_ANSWER))
        show("82-loja-sem-internet", Tab.TIMER) { Timer(accounts, it, stock) }
        compose.onAllNodesWithText("Sem conexão").assertCountEquals(2)
        stock = StockState(isReading = true)
        compose.onAllNodesWithText("Vendo o que tem…").assertCountEquals(2)
        stock = StockState(problem = SiteProblem.NOT_UNDERSTOOD)
        compose.onAllNodesWithText("Estoque indisponível").assertCountEquals(2)
        // What was read before the last change is not on sale any more.
        val old = this.stock.stocks!!
        stock = StockState(old.copy(shops = old.shops + (Shop.MIRAGE to old.shops.getValue(Shop.MIRAGE).copy(changedAt = Shop.MIRAGE.lastChange(time) - 2 * 60 * minute))))
        compose.onAllNodesWithText("Vendo o que tem…").assertCountEquals(1)
        compose.onNodeWithContentDescription("Kitsune, Light, Spike, Blade").assertIsDisplayed()
    }

    @Test
    fun `what the shops are selling`() {
        time = at("2026-12-28T14:20")
        showShop("65-loja-aberta")
        compose.onNodeWithText("Visto há 12 min").assertIsDisplayed()
        // The best of now is the one the user is looking for.
        compose.onNodeWithText("Você quer essa!").assertIsDisplayed()
        compose.onNodeWithText("sai em 2:40:00").assertIsDisplayed()
        compose.onNodeWithText("Você já tem 1, em farm_01.").assertIsDisplayed().performClick()
        assertEquals("fruit kitsune", opened)
        for ((text, place) in listOf("Quando veio? Busque uma fruta" to "search", "Histórico" to "history", "Recordes" to "records", "Vale o Robux?" to "robux")) {
            compose.onNodeWithText(text).assertIsDisplayed().performClick()
            assertEquals(place, opened)
        }
        compose.onNodeWithContentDescription("Compartilhar a loja").performClick()
        assertEquals("share", opened)

        scrollPast("Loja normal", 260)
        photograph("123-loja-normal")
        compose.onNodeWithText("às 17:00").assertIsDisplayed()
        compose.onNodeWithText("$\u00A08M").assertExists()
        compose.onNodeWithContentDescription("Antes: Quake, Rubber, Smoke").assertExists()
        scrollPast("Como achar a Miragem")
        photograph("66-loja-aberta-miragem")
        scrollPast("Mudar a lista")
        photograph("124-loja-desejadas")
        compose.onAllNodesWithText("Na loja normal agora").assertCountEquals(2)
        compose.onNodeWithText("Portal").performClick()
        assertEquals("past of portal", opened)
        scrollPast("Pôr a loja na tela inicial")
        photograph("125-loja-avisos")
        compose.onNodeWithText("Pôr a loja na tela inicial").performClick()
        assertEquals("widget", opened)
    }

    @Test
    fun `what is worth a notice of the shops`() {
        showShop("125-loja-avisos")
        scrollPast("Avisos da loja")
        compose.onNodeWithText("Os sinos das duas lojas estão desligados. Toque em um deles para receber avisos.").assertIsDisplayed()
        notices = Shop.entries.associateWith { it.everyChange }
        scrollPast("Pôr a loja na tela inicial")
        compose.onNodeWithText("Só as que eu quero").assertIsSelected()
        compose.onNodeWithText("Só míticas").performClick()
        compose.onNodeWithText("Última chamada").performClick()
        compose.onNodeWithText("Loja fixa nas notificações").performClick()
        photograph("126-loja-avisos-ligados")
        assertEquals(ShopNoticeOptions(NoticeLevel.MYTHICAL, lastCall = true, pinned = true), noticeOptions)
        compose.onNodeWithText("Última chamada").assertIsOn()
        assertEquals("", opened)
    }

    @Test
    fun `the phone does not let the notices of the shops through`() {
        shadowOf(ApplicationProvider.getApplicationContext<Context>().getSystemService<NotificationManager>()!!).setNotificationsEnabled(false)
        showShop("167-loja-avisos-bloqueados")
        scrollPast("Pôr a loja na tela inicial", 300)
        compose.onNodeWithText("Avisos desligados").assertDoesNotExist()
        compose.onNodeWithText("Loja fixa nas notificações").performClick()
        scrollPast("Avisos desligados")
        photograph("167-loja-avisos-bloqueados")
        compose.onNodeWithText("Avisos desligados").assertIsDisplayed()
    }

    @Test
    fun `a last call needs to know what the user is looking for`() {
        showShop("166-loja-sem-desejos", marks = emptyMap())
        scrollPast("Pôr a loja na tela inicial")
        compose.onNodeWithText("Última chamada").performClick()
        assertTrue(noticeOptions.lastCall)
        assertEquals("wishes", opened)
    }

    @Test
    fun `the beli of the user tells what they can buy`() {
        time = at("2026-12-28T14:20")
        showShop("127-meu-beli")
        scrollPast("Meu beli")
        compose.onNodeWithText("Diga quanto você tem, e o app mostra o que dá para comprar.").performClick()
        compose.onNodeWithContentDescription("Quanto beli você tem").performTextInput("2,5")
        photograph("127-meu-beli")
        compose.onNodeWithText("Salvar").performClick()
        compose.waitForIdle()
        assertEquals(2_500_000L, beli)
        scrollPast("Meu beli")
        photograph("128-meu-beli-pronto")
        compose.onNodeWithText("$\u00A02.500.000").assertIsDisplayed()
        compose.onNodeWithText("Dá para comprar Magma, Ghost, Light, Dark e mais 5. Faltam 5,5M para Kitsune.").assertIsDisplayed()
        beli = 10_000
        compose.onNodeWithText("Ainda não dá para comprar nenhuma das que estão à venda. Faltam 7,99M para Kitsune.").assertIsDisplayed()
        beli = 90_000_000
        compose.onNodeWithText("Dá para comprar qualquer fruta que está à venda.").assertIsDisplayed()
    }

    @Test
    fun `how to find the island`() {
        showShop("129-como-achar-a-miragem")
        scrollPast("Como achar a Miragem")
        compose.onNodeWithText("Como achar a Miragem").performClick()
        photograph("129-como-achar-a-miragem")
        compose.onNodeWithText("Onde procurar").assertIsDisplayed()
    }

    @Test
    fun `where to buy`() {
        showShop("130-onde-comprar")
        scrollPast("Onde comprar")
        compose.onNodeWithText("Onde comprar").performClick()
        photograph("130-onde-comprar")
        compose.onNodeWithText("Cuidado ao comprar").assertIsDisplayed()
    }

    // --- The history of the shops

    private fun showHistory(picture: String, view: HistoryView, fontScale: Float = 1f, past: ShopPast? = this.past, opensKeyboard: Boolean = false) =
        show(picture, fontScale = fontScale) { now ->
            HistoryScreen(past, now, marks.wishedInShop(), view, opensKeyboard, { opened = "past of ${it.id}" }, { opened = "back" })
        }

    @Test
    fun `when each fruit was last in the shops`() {
        showHistory("131-historico", HistoryView.LAST)
        compose.onNodeWithText("Última vez").assertIsSelected()
        compose.onNodeWithText("Dragon (West)").assertIsDisplayed().performClick()
        assertEquals("past of dragon_west", opened)
        compose.onNodeWithText("As mais raras primeiro").performClick()
        photograph("132-historico-sumidas")
        compose.onNodeWithText("As mais sumidas primeiro").performClick()
        photograph("133-historico-recentes")
        compose.onNodeWithText("As mais recentes primeiro").assertIsDisplayed()

        compose.onNode(hasSetTextAction()).performTextInput("venom")
        photograph("134-historico-busca")
        compose.onNodeWithText("Venom").assertIsDisplayed()
        compose.onNodeWithText("Dragon (West)").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextReplacement("rocket")
        compose.onNodeWithText("Rocket está sempre à venda, nas duas lojas.").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("werewolf")
        compose.onNodeWithText("Werewolf é uma mutação, e a loja não vende mutações.").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("xyz")
        compose.onNodeWithText("Nenhuma fruta encontrada").assertIsDisplayed()
    }

    @Test
    fun `everything the normal shop sold`() {
        showHistory("135-historico-loja-normal", HistoryView.NORMAL)
        compose.onNodeWithText("Hoje").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("kitsune")
        photograph("136-historico-loja-kitsune")
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.onNodeWithText("jul").performClick()
        photograph("137-historico-julho")
        compose.onNodeWithText("Recordes").performScrollTo().performClick()
        photograph("138-recordes")
        scrollTo("Maior espera")
        compose.onNodeWithText("Tiger passou 86 dias sem aparecer na loja normal").assertIsDisplayed()
    }

    @Test
    fun `everything the island sold, and an island without a history`() {
        var past by mutableStateOf<ShopPast?>(this.past)
        show("139-historico-miragem") { now -> HistoryScreen(past, now, emptyList(), HistoryView.MIRAGE, false, {}, {}) }
        compose.onNodeWithText("Hoje").assertIsDisplayed()
        past = ShopPast(ShopHistory(pastSales), emptyMap())
        photograph("140-historico-miragem-vazio")
        compose.onNodeWithText("Ainda não tem nada aqui").assertIsDisplayed()
        past = null
        compose.onNodeWithText("Ainda não tem nada aqui").assertDoesNotExist()
        past = ShopPast(ShopHistory(), emptyMap())
        for (view in listOf("Loja", "Última vez", "Recordes")) {
            compose.onNodeWithText(view).performScrollTo().performClick()
            compose.waitForIdle()
        }
        photograph("141-recordes-vazio")
    }

    @Test
    fun `the records of the year`() {
        showHistory("138-recordes", HistoryView.RECORDS)
        compose.onNodeWithText("Recordes").assertIsSelected()
        scrollTo("Quem mais aparece")
        photograph("142-quem-mais-aparece")
        compose.onNode(hasSetTextAction()).performTextInput("dough")
        compose.onNodeWithText("Última vez").assertIsSelected()
        compose.onNodeWithText("Dough").assertIsDisplayed()
    }

    private fun showPast(picture: String, id: String, fontScale: Float = 1f, past: ShopPast? = this.past) {
        var wished by mutableStateOf(marks[id]?.wished == true)
        show(picture, fontScale = fontScale) { now ->
            FruitHistoryScreen(FruitCatalog.find(id)!!, wished, past, now, { wished = it }, { opened = "fruit $id" }, { opened = "past of ${it.id}" }, {})
        }
    }

    @Test
    fun `everything about a fruit in the shops`() {
        time = at("2026-12-28T14:20")
        showPast("143-fruta-na-loja", "kitsune")
        compose.onNodeWithText("Na loja normal agora").assertIsDisplayed()
        compose.onNodeWithText("sai em 2:40:00").assertIsDisplayed()
        compose.onNodeWithText("Ver ficha da fruta").performClick()
        assertEquals("fruit kitsune", opened)
        scrollTo("Todas as vezes")
        photograph("144-fruta-calendario")
    }

    @Test
    fun `a fruit that is away, one that nobody sees any more and one that never came`() {
        var fruit by mutableStateOf("dough")
        val past = shopPast(time, weeks = 0) // Before the app has written down what the island sells.
        show("145-fruta-fora") { now -> FruitHistoryScreen(FruitCatalog.find(fruit)!!, false, past, now, {}, {}, {}, {}) }
        compose.onNodeWithText("Chance de vir").assertIsDisplayed()
        fruit = "venom"
        photograph("146-fruta-sumida")
        compose.onNodeWithText("Parece que saiu da loja", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Só dá para calcular se ela voltar para a loja.").assertIsDisplayed()
        fruit = "dragon_west"
        photograph("147-fruta-que-nunca-veio")
        compose.onNodeWithText("Ainda não apareceu").assertIsDisplayed()
    }

    @Test
    fun `how much each Robux yields`() {
        show("148-vale-o-robux") { now -> RobuxScreen(marks, values.table.readAt, now, { opened = "fruit ${it.id}" }, {}) }
        photograph("148-vale-o-robux")
        compose.onNodeWithText("Gamepasses").performClick()
        photograph("149-vale-o-robux-gamepasses")
        scrollTo("Até 500 Robux")
        compose.onNodeWithText("Até 500 Robux").performClick()
        photograph("150-vale-o-robux-baratos")
    }

    @Test
    fun `when to give notice of the shops`() {
        time = at("2026-12-28T14:20")
        showShop("24-loja-horarios")
        scrollPast("Loja normal")
        compose.onNodeWithContentDescription("Avisar quando a loja normal mudar").performClick()
        compose.onNodeWithContentDescription("Avisar às 05:00").performClick()
        photograph("24-loja-horarios")
        for (hour in listOf("1h", "9h", "13h", "17h", "21h")) compose.onNode(hasText(hour)).assertIsDisplayed().assertIsOn()
        compose.onNodeWithText("5h").assertIsDisplayed().assertIsOff()
        assertEquals(5, notices.getValue(Shop.NORMAL).size)
        assertEquals(0, notices.getValue(Shop.MIRAGE).size)

        scrollPast("Ilha da Miragem")
        compose.onNodeWithContentDescription("Avisar quando a loja da Miragem mudar").performClick()
        photograph("83-loja-horarios-miragem")
        assertEquals(12, notices.getValue(Shop.MIRAGE).size)
    }

    @Test
    fun `the shops without internet`() {
        time = at("2026-12-28T14:20")
        showShop("84-loja-aberta-sem-internet") { StockState(problem = SiteProblem.NO_ANSWER) }
        compose.onNodeWithText("Não deu para ver o estoque").assertIsDisplayed()
        compose.onNodeWithText("Tentar de novo").assertIsDisplayed()
        compose.onNodeWithText("2:40:00").assertIsDisplayed()
    }

    /** The site has just been read, and still shows what each shop had some [changes] before. */
    private fun missed(vararg changes: Pair<Shop, Int>): StockState {
        val stocks = stock.stocks!!
        return StockState(
            stocks.copy(
                shops = stocks.shops.mapValues { (shop, stock) ->
                    stock.copy(changedAt = shop.lastChange(time) - (mapOf(*changes)[shop] ?: 0) * shop.cycleMs + 38_000, seenAt = stocks.readAt)
                },
            ),
        )
    }

    @Test
    fun `when the island may have brought the same again`() {
        time = at("2026-12-28T16:20") // Only the island had to change, at 15:00.
        showShop("170-loja-repetiu") { missed(Shop.MIRAGE to 1) }
        compose.onNodeWithText("Você quer essa!").assertIsDisplayed()
        scrollPast("Ilha da Miragem")
        photograph("170-loja-repetiu")
        val doubt = "O site não viu troca às 15:00: ou vieram as mesmas frutas, ou ele está atrasado. O app continua olhando."
        compose.onNodeWithText(doubt).assertIsDisplayed()
        compose.onNodeWithText("Dragon (East)").assertExists()
        compose.onAllNodesWithText("Vendo o que tem…").assertCountEquals(0)
    }

    @Test
    fun `when a shop brought the same again, and when the site is late`() {
        time = at("2026-12-28T14:20") // Both had to change at 13:00.
        var stock by mutableStateOf(missed(Shop.MIRAGE to 1))
        showShop("171-loja-atrasada") { stock }
        scrollPast("Ilha da Miragem")
        compose.onNodeWithText("Repetiu: às 13:00 vieram as mesmas frutas.").assertIsDisplayed()
        photograph("172-loja-repetiu-com-certeza")
        stock = missed(Shop.NORMAL to 1, Shop.MIRAGE to 1)
        scrollPast("Loja normal")
        photograph("171-loja-atrasada")
        compose.onAllNodesWithText("O site do Vulcan está atrasado e ainda não viu a troca das 13:00. O app continua olhando.").assertCountEquals(2)
        compose.onNodeWithText("Repetiu", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Dragon (East)").assertDoesNotExist()
    }

    @Test
    fun `the shops in the timer when the site notices no change`() {
        time = at("2026-12-28T16:20")
        var stock by mutableStateOf(missed(Shop.MIRAGE to 1))
        show("173-contador-loja-repetiu", Tab.TIMER) { Timer(accounts, it, stock) }
        compose.onNodeWithText("Parece que repetiu").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dragon (East), Ghost, Magma, Dark, Flame, Spike, Bomb, Smoke").assertIsDisplayed()
        stock = missed(Shop.MIRAGE to 2)
        compose.onNodeWithText("Site atrasado").assertIsDisplayed()
        photograph("174-contador-loja-atrasada")
        stock = stock.copy(problem = SiteProblem.NO_ANSWER)
        compose.onNodeWithText("Sem conexão").assertIsDisplayed()
        // The only thing there is newer than the app.
        val shops = this.stock.stocks!!.shops
        stock = StockState(this.stock.stocks!!.copy(shops = shops + (Shop.MIRAGE to shops.getValue(Shop.MIRAGE).copy(fruits = emptyList(), unknown = listOf("Meteor")))))
        compose.onNodeWithText("Meteor").assertIsDisplayed()
    }

    /** A list keeps showing what is at its top, and does not move by itself to what comes before that. */
    @Test
    fun `the notice that there is no internet shows up on a screen that was already open`() {
        time = at("2026-12-28T14:20")
        var stock by mutableStateOf(StockState(isReading = true))
        showShop("84-loja-aberta-sem-internet") { stock }
        compose.onNodeWithText("Não deu para ver o estoque").assertDoesNotExist()
        stock = StockState(problem = SiteProblem.NO_ANSWER)
        photograph("84-loja-aberta-sem-internet")
        compose.onNodeWithText("Não deu para ver o estoque").assertIsDisplayed()
        stock = this.stock
        compose.onNodeWithText("Não deu para ver o estoque").assertDoesNotExist()
        compose.onNodeWithText("Você quer essa!").assertIsDisplayed()
    }

    private val manyWishes = marks + listOf("dough", "tiger", "ice", "werewolf").associateWith { FruitMark(wished = true) }

    @Test
    fun `wish list in the shop`() {
        val sevenWishes = manyWishes + ("venom" to FruitMark(wished = true))
        showShop("67-loja-desejos", marks = sevenWishes) { StockState() }
        compose.onAllNodesWithText("Esperando o estoque novo aparecer no site…").assertCountEquals(2)
        compose.onNodeWithText("Você quer essa!").assertDoesNotExist()
        scrollTo("Mudar a lista")
        photograph("67-loja-desejos")
        for (name in listOf("Kitsune", "Venom", "Tiger", "Dough", "Portal")) compose.onNodeWithText(name).assertExists()
        for (name in listOf("Light", "Ice")) compose.onNodeWithText(name).assertDoesNotExist()
        compose.onNodeWithText("Ver mais 2").performClick()
        for (name in listOf("Light", "Ice")) compose.onNodeWithText(name).assertExists()
        compose.onNodeWithText("Werewolf").assertDoesNotExist() // The shop does not sell mutations.
    }

    @Test
    fun `shop without a wish list, and with a fruit that is new in the game`() {
        val new = stock.stocks!!
        val shops = new.shops + (Shop.NORMAL to new.shops.getValue(Shop.NORMAL).copy(unknown = listOf("Meteor")))
        showShop("85-loja-sem-desejos", marks = marks.mapValues { it.value.copy(wished = false) }) { StockState(new.copy(shops = shops)) }
        // Now it is the turn of the rarest one.
        compose.onNodeWithText("Você quer essa!").assertDoesNotExist()
        compose.onNodeWithText("Melhor de agora").assertIsDisplayed()
        scrollTo("Loja normal")
        compose.onNodeWithText("Também tem Meteor, que esta versão do app ainda não conhece.").assertExists()
        scrollTo("Escolher frutas")
        compose.onNodeWithText("Escolher frutas").assertIsDisplayed()
    }

    @Test
    fun `choosing the wish list`() {
        var marks by mutableStateOf(manyWishes)
        show("68-lista-de-desejos") {
            WishListScreen(marks, setOf("ice"), { fruit, wished -> marks = marks + (fruit.id to FruitMark(wished = wished)) }, {})
        }
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        compose.onNodeWithContentDescription("Venom, Mítica").performClick()
        assertEquals(listOf("venom", "tiger", "dough", "portal", "light", "ice"), marks.wishedInShop().map { it.id })

        // One that is taken out stays in place until the filter changes, in case it was a mistake.
        compose.onNodeWithText("Quero").performClick()
        compose.onNodeWithContentDescription("Kitsune, Mítica").assertDoesNotExist()
        compose.onNodeWithContentDescription("Tiger, Mítica").performClick()
        compose.onNodeWithContentDescription("Tiger, Mítica").assertIsDisplayed()
        photograph("69-lista-de-desejos-quero")
    }

    @Test
    fun `Christmas presents`() {
        var choice by mutableStateOf(Presents.Choice())
        show("26-presentes", Tab.TIMER) { Timer(accounts, it, presents = choice, onPresents = { chosen -> choice = chosen }) }
        compose.onNodeWithText("0:13:00").assertIsDisplayed()
        compose.onNodeWithText("às 20:00").assertIsDisplayed()

        compose.onNodeWithContentDescription("Avisar antes dos presentes").performClick()
        compose.onNodeWithContentDescription("Avisar antes do presente das 02:00").performClick()
        photograph("27-presentes-horarios")
        compose.onNodeWithText("0h").assertIsDisplayed().assertIsOn()
        compose.onNodeWithText("2h").assertIsDisplayed().assertIsOff()
        assertEquals(11, choice.slots.size)
        compose.onNodeWithText("Cai um a cada 2 horas até 30/12 às 2h. Depois, um a cada 4 horas até o evento acabar, em 4/1.").assertIsDisplayed()
    }

    @Test
    fun `Christmas presents in the second part`() {
        time = at("2026-12-31T17:55")
        var choice by mutableStateOf(Presents.Choice(Presents.everySlot))
        show("28-presentes-ajuste", Tab.TIMER) { Timer(accounts, it, presents = choice, onPresents = { chosen -> choice = chosen }) }
        compose.onNodeWithText("Hora de ir para o Polo Norte!").assertIsDisplayed()
        compose.onNodeWithText("Presente cai em").performClick()
        compose.onNodeWithText("18h").assertIsDisplayed().assertIsOn()
        compose.onNodeWithText("1 h depois").performClick()
        photograph("28-presentes-ajuste")
        compose.onNodeWithText("às 19:00").assertIsDisplayed()
        compose.onNodeWithText("19h").assertIsDisplayed().assertIsOn()
        assertEquals(1, choice.shift)
    }

    @Test
    fun `Christmas is over`() {
        time = at("2027-01-04T08:00")
        show("29-sem-presentes", Tab.TIMER) { Timer(accounts, it, presents = Presents.Choice(Presents.everySlot)) }
        compose.onNodeWithText("Presente cai em").assertDoesNotExist()
        compose.onNodeWithText("Miragem").assertIsDisplayed()
    }

    @Test
    fun fruits() {
        show("06-frutas", Tab.FRUITS) { FruitsScreen(accounts, marks, onSale, {}, {}) }
        compose.onNodeWithText("47 frutas  ·  20 nas suas contas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dragon (East), Mítica").assertIsDisplayed()
        compose.onNodeWithText("Quero").performClick()
        photograph("07-frutas-desejos")
        compose.onNodeWithContentDescription("Kitsune, Mítica").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dragon (East), Mítica").assertDoesNotExist()

        // Both shops, one of them, and what is always there.
        compose.onNodeWithText("À venda").performClick()
        photograph("164-frutas-a-venda")
        val signs = mapOf(
            "Kitsune, Mítica" to listOf("À venda na loja normal"),
            "Dragon (East), Mítica" to listOf("À venda na Miragem"),
            "Spike, Comum" to listOf("À venda na loja normal", "À venda na Miragem"),
        )
        for ((fruit, shops) in signs) {
            scrollTo(fruit.substringBefore(','))
            for (shop in shops) compose.onNode(hasContentDescription(fruit) and hasContentDescription(shop)).assertExists()
        }
        compose.onNodeWithContentDescription("Dough, Mítica").assertDoesNotExist()
        scrollTo("Rocket")
        compose.onNode(hasContentDescription("Rocket, Comum") and hasContentDescription("À venda na Miragem")).assertExists()
    }

    @Test
    fun `the fruits when nobody knows what is on sale`() {
        show("165-frutas-loja-desconhecida", Tab.FRUITS) { FruitsScreen(accounts, marks, emptyMap(), {}, {}) }
        compose.onNodeWithText("À venda").performClick()
        compose.onNodeWithText("Ainda não deu para ver o que está à venda agora.").assertIsDisplayed()
    }

    // --- What came out

    private fun showRolls(picture: String, rolls: List<Roll>, fontScale: Float = 1f, onChange: (String) -> Unit = {}) =
        show(picture, fontScale = fontScale) {
            RollsScreen(
                rolls,
                accounts,
                marks,
                it,
                onChoose = { roll -> onChange("choose ${roll.id}") },
                onKept = { roll, fruit, kept -> onChange("${fruit.id} of ${roll.id}: $kept") },
                onDelete = { roll -> onChange("delete ${roll.id}") },
                {},
                {},
            )
        }

    @Test
    fun `rolls day by day`() {
        val changes = mutableListOf<String>()
        showRolls("53-giros", rolls, onChange = changes::add)
        compose.onNodeWithText("Hoje").assertIsDisplayed()
        compose.onNodeWithContentDescription("5").assertIsDisplayed()
        compose.onNodeWithText("10,75M").assertIsDisplayed()
        scrollTo("Sábado, 26 de dezembro")
        photograph("54-giros-dias")
        compose.onNodeWithText("Ontem").assertIsDisplayed()
        compose.onNodeWithText("conta excluída").assertIsDisplayed()

        scrollTo("Magma")
        compose.onNodeWithText("Magma").performClick()
        photograph("55-giro")
        compose.onNodeWithText("Hoje, 19:10", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Guardei").performClick()
        compose.waitUntil(5_000) { changes == listOf("magma of 8: true") }
    }

    @Test
    fun `a roll whose fruit was not written down`() {
        val changes = mutableListOf<String>()
        showRolls("56-giros", rolls, onChange = changes::add)
        scrollTo("Qual fruta saiu?")
        compose.onNodeWithText("Qual fruta saiu?").performClick()
        photograph("57-giro-sem-fruta")
        compose.onNodeWithText("Guardei").assertDoesNotExist()
        compose.onNodeWithText("Registrar a fruta que saiu").performClick()
        compose.waitUntil(5_000) { changes == listOf("choose 7") }
    }

    @Test
    fun `no rolls yet`() {
        showRolls("58-giros-vazio", emptyList())
        compose.onNodeWithText("Nenhum giro anotado").assertIsDisplayed()
    }

    @Test
    fun `no rolls today`() {
        showRolls("58-giros-ontem", rolls.drop(5))
        compose.onNodeWithText("Nenhum giro hoje").assertIsDisplayed()
        compose.onNodeWithText("Ontem").assertIsDisplayed()
    }

    @Test
    fun `large text in the rolls`() {
        showRolls("59-letra-grande-giros", rolls, fontScale = 1.5f)
        compose.onNodeWithText("Hoje").assertIsDisplayed()
    }

    // --- One fruit

    private fun showFruit(picture: String, id: String, mark: FruitMark = marks[id] ?: FruitMark(), fontScale: Float = 1f) =
        show(picture, fontScale = fontScale) {
            FruitScreen(FruitCatalog.find(id)!!, mark, values.table.readAt, accounts, stats, past, it, {}, {}, { _, _ -> }, {}, {}, {})
        }

    private fun scrollTo(text: String) = compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))

    /** Goes on by [dp] after the [text], as when it is behind the dock. */
    private fun scrollPast(text: String, dp: Int = 160) {
        scrollTo(text)
        compose.onNode(hasScrollToNodeAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, dp * compose.density.density) }
        compose.waitForIdle()
    }

    @Test
    fun `everything about a fruit`() {
        showFruit("30-ficha", "dough")
        compose.onNodeWithText("Massa").assertIsDisplayed()
        compose.onNodeWithText("33M").assertIsDisplayed()
        compose.onNodeWithText("anotado há 3 dias").assertIsDisplayed()
        compose.onNodeWithText("na tabela: 30M").assertIsDisplayed()
        compose.onNodeWithText("Permanente: 2,46B").assertIsDisplayed()
        compose.onNodeWithText("procura alta").assertIsDisplayed()
        compose.onNodeWithText("pagam a menos").assertIsDisplayed()
        compose.onNodeWithText("Tabela do Vulcan, atualizada há 12 min").assertIsDisplayed()
        compose.onNodeWithText("$\u00A02.800.000").assertIsDisplayed()
        compose.onNodeWithText("2.400 Robux").assertIsDisplayed()

        scrollTo("Ataques")
        photograph("31-ficha-ataques")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Desperta").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Desperta").performClick()
        scrollTo("farm_01")
        photograph("32-ficha-desperta")
        compose.onNodeWithText("Missile Jab").assertExists()
        compose.onNodeWithText("Despertar tudo custa 18.500 fragmentos nas raids.").assertExists()
        compose.onNodeWithText("farm_01").assertIsDisplayed()
    }

    @Test
    fun `the value of the table, with where it is going`() {
        showFruit("73-ficha-kitsune", "kitsune")
        compose.onNodeWithText("510M").assertIsDisplayed()
        compose.onNodeWithText("Permanente: 4,95B").assertIsDisplayed()
        for (note in listOf("procura alta", "pagam a mais")) compose.onAllNodesWithText(note, useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("Tabela do Vulcan, atualizada há 12 min").assertIsDisplayed()
    }

    /** While there is no internet, the list that comes with the app is there for everything, even when it is already old. */
    @Test
    fun `a cheap fruit, when the app has never read the table`() {
        time = at("2027-02-10T12:00")
        show("74-ficha-rocket") {
            FruitScreen(FruitCatalog.find("rocket")!!, ValueList.table.marks.getValue("rocket"), null, accounts, stats, past, it, {}, {}, { _, _ -> }, {}, {}, {})
        }
        compose.onNodeWithText("5K").assertIsDisplayed()
        compose.onNodeWithText("preço da loja do jogo").assertIsDisplayed()
        compose.onNodeWithText("Permanente: 10M").assertIsDisplayed()
        compose.onNodeWithText("procura baixa").assertIsDisplayed()
        compose.onNodeWithText("Tabela da Blox Fruits Wiki, 28/12/2026. Confira se mudou.").assertIsDisplayed()
    }

    @Test
    fun `a fruit without a value`() {
        showFruit("33-ficha-sem-valor", "werewolf", FruitMark())
        compose.onNodeWithText("Sem valor ainda").assertIsDisplayed()
        compose.onNodeWithText("Mutação de Tiger").assertIsDisplayed()
        compose.onNodeWithText("Na loja do jogo").assertDoesNotExist()
    }

    @Test
    fun `typing the value of a fruit`() {
        var saved: Pair<Long?, Long?>? = null
        show("34-valor") {
            val empty = listed("dough").copy(value = null, permanentValue = null)
            ValueSheet(FruitCatalog.find("dough")!!, empty, { value, permanent -> saved = value to permanent }, {}, FruitCatalog.find("t_rex"))
        }
        compose.onNodeWithText("Vazio, fica o da tabela: 30M").assertExists()
        compose.onNodeWithContentDescription("Fruta normal").performTextInput("1,25")
        compose.onNodeWithText("= 1.250.000  ·  na tabela: 30M").assertExists()
        compose.onAllNodesWithContentDescription("Bilhões").onFirst().performClick()
        compose.onNodeWithText("= 1.250.000.000  ·  na tabela: 30M").assertExists()
        compose.onNodeWithContentDescription("Fruta permanente").performTextInput("7,5x")
        compose.onNodeWithText("Digite só o número, como 7,5, e escolha K, M ou B").assertExists()
        photograph("35-valor-errado")
        compose.onNodeWithText("Salvar e ir para T-Rex").assertIsNotEnabled()

        compose.onNodeWithContentDescription("Fruta permanente").performTextReplacement("")
        compose.onNodeWithText("Salvar e ir para T-Rex").performClick()
        assertEquals(1_250_000_000L to null, saved)
    }

    @Test
    fun `saving does not turn what the table says into something typed`() {
        var saved: Pair<Long?, Long?>? = null
        var mark by mutableStateOf(listed("dough"))
        show("119-valor-tabela") { ValueSheet(FruitCatalog.find("dough")!!, mark, { value, permanent -> saved = value to permanent }, {}) }
        // The table is read again while the sheet is open.
        mark = mark.copy(permanentValue = 2_000_000_000, listedPermanent = ListedValue(2_000_000_000))
        compose.onNodeWithContentDescription("Fruta normal").performTextReplacement("33")
        compose.onNodeWithText("Salvar").performClick()
        assertEquals(33_000_000L to null, saved)
    }

    @Test
    fun `saving keeps what was typed before`() {
        var saved: Pair<Long?, Long?>? = null
        show("120-valor-digitado") {
            ValueSheet(FruitCatalog.find("dough")!!, marks.getValue("dough"), { value, permanent -> saved = value to permanent }, {})
        }
        compose.onNodeWithText("= 33.000.000  ·  na tabela: 30M").assertExists()
        compose.onNodeWithText("Salvar").performClick()
        assertEquals(33_000_000L to null, saved)
    }

    @Test
    fun `a mutation has no permanent version`() {
        show("75-valor-mutacao") { ValueSheet(FruitCatalog.find("werewolf")!!, listed("werewolf"), { _, _ -> }, {}) }
        compose.onNodeWithText("= 1.140.000.000").assertExists()
        compose.onNodeWithContentDescription("Fruta permanente").assertDoesNotExist()
    }

    private fun showValues(
        picture: String,
        marks: Map<String, FruitMark> = this.marks,
        fontScale: Float = 1f,
        onRefresh: () -> Unit = {},
        values: () -> ValuesState = { this.values },
    ) = show(picture, fontScale = fontScale) { ValuesScreen(marks, values(), it, { _, _, _ -> }, onRefresh, {}) }

    @Test
    fun `list of values`() {
        showValues("36-valores")
        compose.onNodeWithText("Atualizados há 12 min").assertIsDisplayed()
        compose.onNodeWithText("Preencher em sequência").assertDoesNotExist()
        fun top(name: String) = compose.onNodeWithText(name).fetchSemanticsNode().positionInRoot.y
        val order = listOf("Empyrean", "Dragon (West)", "Fruit Notifier", "Dragon (East)")
        assertEquals("the most valuable first", order, order.sortedBy(::top))
        compose.onNodeWithText("2 digitados por você").performClick()
        photograph("76-valores-digitados")
        compose.onNodeWithText("Dough").assertIsDisplayed()
        compose.onNodeWithText("na tabela: 30M").assertIsDisplayed()
        compose.onNodeWithText("Kitsune").assertDoesNotExist()
        compose.onNodeWithText("Estes ficam como você digitou. Para um deles voltar a seguir a tabela, toque nele e apague o número.").assertIsDisplayed()
    }

    @Test
    fun `list of values as it comes with the app, before it reads the table for the first time`() {
        var refreshes = 0
        var values by mutableStateOf(ValuesState(problem = SiteProblem.NO_ANSWER))
        showValues("77-valores-sem-internet", ValueList.table.marks, onRefresh = { refreshes++ }) { values }
        compose.onNodeWithText("De 28/12/2026").assertIsDisplayed()
        compose.onNodeWithText("Não deu para atualizar os valores").assertIsDisplayed()
        compose.onNodeWithText("Estes valores vieram com o app. Quando tiver internet, ele troca pela tabela mais nova sozinho.").assertIsDisplayed()
        compose.onNodeWithText("Tentar de novo").performClick()
        compose.onNodeWithContentDescription("Atualizar os valores").performClick()
        assertEquals(2, refreshes)
        values = ValuesState()
        compose.onNodeWithText("Não deu para atualizar os valores").assertDoesNotExist()
    }

    @Test
    fun `the notice that there are no newer values shows up in a list that was already open`() {
        var values by mutableStateOf(ValuesState(isReading = true))
        showValues("77-valores-sem-internet", ValueList.table.marks) { values }
        values = ValuesState(problem = SiteProblem.NO_ANSWER)
        photograph("77-valores-sem-internet")
        compose.onNodeWithText("Não deu para atualizar os valores").assertIsDisplayed()
        values = ValuesState(table)
        compose.onNodeWithText("Não deu para atualizar os valores").assertDoesNotExist()
        compose.onNodeWithText("Tudo").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w320dp-h540dp-xhdpi")
    fun `list of values on a small phone`() {
        showValues("121-valores-celular-pequeno")
        compose.onNodeWithText("Atualizados há 12 min").assertIsDisplayed()
        scrollTo("Dragon (East)")
        photograph("121-valores-celular-pequeno")
        compose.onNodeWithText("na tabela: 2,64B").assertIsDisplayed()
    }

    @Test
    fun `list of values when the site is no longer what it was`() {
        showValues("118-valores-site-mudou") { ValuesState(table.copy(readAt = time - 3 * 24 * 60 * minute), problem = SiteProblem.NOT_UNDERSTOOD) }
        compose.onNodeWithText("Atualizados há 3 dias").assertIsDisplayed()
        compose.onNodeWithText("O site do Vulcan mudou").assertIsDisplayed()
        compose.onNodeWithText("Sem valor").assertDoesNotExist()
    }

    @Test
    fun `the values of the game passes`() {
        showValues("109-valores-gamepasses")
        compose.onNodeWithText("Gamepasses").performClick()
        photograph("109-valores-gamepasses")
        for (pass in GamePassCatalog.all.take(5)) compose.onNodeWithText(pass.name).assertIsDisplayed()
        compose.onNodeWithText("2,88B").assertIsDisplayed()
        compose.onNodeWithText("Empyrean").assertDoesNotExist()
        scrollTo("2x Boss Drops")
        // The search looks at everything, whatever the filter.
        compose.onNode(hasSetTextAction()).performTextInput("dark")
        compose.onNodeWithText("Dark").assertIsDisplayed()
        compose.onNodeWithText("Dark Blade").assertIsDisplayed()
        compose.onNodeWithText("Fruit Notifier").assertDoesNotExist()
    }

    @Test
    fun `typing the value of a game pass`() {
        var saved: Pair<Long?, Long?>? = null
        show("110-valor-gamepass") {
            ValueSheet(Tradable.find("pass_dark_blade")!!, listed("pass_dark_blade"), { value, permanent -> saved = value to permanent }, {})
        }
        compose.onNodeWithText("= 825.000.000").assertExists()
        compose.onNodeWithContentDescription("Fruta permanente").assertDoesNotExist()
        compose.onNodeWithContentDescription("Gamepass").performTextReplacement("900")
        compose.onNodeWithText("= 900.000.000  ·  na tabela: 825M").assertExists()
        compose.onNodeWithText("Salvar").performClick()
        assertEquals(900_000_000L to null, saved)
    }

    @Test
    fun `list of values with some missing`() {
        showValues("37-valores-faltando", without("kitsune", "rocket"))
        compose.onNodeWithText("Sem valor").performClick()
        compose.onNodeWithText("Dough").assertDoesNotExist()
        compose.onNodeWithText("Preencher em sequência").performClick()
        compose.onNodeWithText("Salvar e ir para Rocket").assertIsDisplayed()
    }

    @Test
    fun `large text in the list of values`() {
        showValues("80-letra-grande-valores", fontScale = 1.5f)
        compose.onNodeWithText("2 digitados por você").assertIsDisplayed()
    }

    @Test
    fun `large text in the page of a fruit`() {
        showFruit("38-letra-grande-ficha", "dough", fontScale = 1.5f)
        compose.onNodeWithText("33M").assertExists()
    }

    // --- Trades

    private var trade by mutableStateOf(Trade())

    private fun items(vararg ids: String) =
        ids.map { TradeItem(Tradable.find(it.removeSuffix("+"))!!, permanent = it.endsWith("+")) }

    private fun showTrade(
        picture: String,
        mine: List<TradeItem>,
        theirs: List<TradeItem>,
        fontScale: Float = 1f,
        marks: Map<String, FruitMark> = this.marks,
    ) {
        trade = Trade(mine, theirs)
        show(picture, Tab.TRADE, fontScale) { now -> TradeScreen(trade, marks, values.table.readAt, now, { trade = it }, {}, {}, { _, _, _ -> }, {}, {}, {}) }
    }

    @Test
    fun `an empty trade`() {
        showTrade("41-troca-vazia", items(), items())
        compose.onNodeWithText("Toque em + para montar a troca.").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("Colocar item: Você dá").onFirst().assertIsDisplayed()
        compose.onNodeWithContentDescription("Limpar troca").assertDoesNotExist()
        compose.onNodeWithText("Tabela do Vulcan, atualizada há 12 min").assertExists()
    }

    @Test
    fun `a trade that is worth it`() {
        showTrade("42-troca-boa", items("dough", "buddha"), items("kitsune"))
        compose.onNodeWithText("Vale a pena!").assertIsDisplayed()
        compose.onNodeWithContentDescription("+467M").assertIsDisplayed()
        compose.onNodeWithContentDescription("+1.086%").assertIsDisplayed()
        compose.onNodeWithText("Mas o jogo deve recusar").assertIsDisplayed()
        compose.onNodeWithText("$\u00A08.000.000").assertExists()
        scrollTo("O jogo deve recusar essa troca")
        photograph("43-troca-regra")
        compose.onNodeWithText("A diferença de preço na loja é de 50%, e o limite é 40%. Faltam pelo menos $\u00A0800.000 do seu lado.").assertIsDisplayed()
    }

    @Test
    fun `a trade that is not worth it`() {
        showTrade("44-troca-ruim", items("dough+", "light"), items("dragon_west", "buddha", "rocket", "light"))
        compose.onNodeWithText("Vale a pena!").assertIsDisplayed()
        trade = Trade(items("kitsune", "light", "buddha"), items("dough", "dough", "dough", "dough"))
        photograph("45-troca-perde")
        compose.onNodeWithText("Não vale a pena").assertIsDisplayed()
        compose.onNodeWithContentDescription("−75%").assertIsDisplayed()
        trade = Trade(items("dough"), items("dough"))
        compose.onNodeWithText("Troca justa").assertIsDisplayed()
        compose.onNodeWithText("Os dois lados valem a mesma coisa.").assertIsDisplayed()
    }

    @Test
    fun `a trade with a value missing`() {
        showTrade("46-troca-sem-valor", items("werewolf", "dough"), items("kitsune", "portal"), marks = without("werewolf", "portal"))
        compose.onNodeWithText("Falta o valor de 2 itens").assertIsDisplayed()
        compose.onNodeWithText("33M + ?").assertExists()
        compose.onNodeWithText("Digitar valores").performClick()
        compose.onNodeWithText("Salvar e ir para Portal").assertIsDisplayed()
    }

    @Test
    fun `suggestions of what to give`() {
        show("86-sugestoes") { SuggestionsScreen(items("tiger"), accounts, marks, {}, {}) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Usar").fetchSemanticsNodes().isNotEmpty() }
        photograph("86-sugestoes")
        compose.onNodeWithText("Cada troca sai de uma conta só, com até 4 frutas.").assertIsDisplayed()
        compose.onNodeWithText("Troca justa").assertIsDisplayed()
        compose.onNodeWithText("Para receber").assertIsDisplayed()
    }

    @Test
    fun `suggestions of what to give for a game pass`() {
        show("113-sugestoes-gamepass") { SuggestionsScreen(items("pass_double_mastery"), accounts, marks, {}, {}) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Usar").fetchSemanticsNodes().isNotEmpty() }
        photograph("113-sugestoes-gamepass")
        compose.onNodeWithContentDescription("2x Mastery").assertIsDisplayed()
        compose.onNodeWithText("O jogo deve recusar").assertDoesNotExist()
    }

    @Test
    fun `no fruit to suggest`() {
        show("87-sugestoes-vazio") { SuggestionsScreen(items("kitsune"), accounts.take(0), marks, {}, {}) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Nada para dar em troca").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a fruit of the trade`() {
        showTrade("47-troca", items("dough"), items("kitsune"))
        compose.onNodeWithContentDescription("Dough").performClick()
        photograph("48-troca-fruta")
        compose.onNodeWithText("anotado há 3 dias").assertIsDisplayed()
        compose.onNodeWithText("na tabela: 30M").assertIsDisplayed()
        compose.onNodeWithText("Permanente").performClick()
        assertEquals(items("dough+"), trade.mine)
        compose.onNodeWithText("procura alta").assertIsDisplayed()
        compose.onNodeWithText("Tirar da troca").performClick()
        compose.waitUntil(5_000) { trade.mine.isEmpty() }
    }

    @Test
    fun `choosing fruits for a trade`() {
        var closed = false
        trade = Trade(items("dough"), items())
        show("49-troca-escolher") { TradePickerScreen(Trade.Side.MINE, trade, marks, setOf("dough"), { trade = it }, { closed = true }) }
        compose.onNodeWithText("1 de 4 itens").assertIsDisplayed()
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        compose.onNodeWithText("Permanente").performClick()
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        photograph("50-troca-escolher-permanente")
        assertEquals(items("dough", "kitsune", "kitsune+"), trade.mine)
        compose.onNodeWithContentDescription("Tirar Dough da troca").performClick()
        assertEquals(items("kitsune", "kitsune+"), trade.mine)

        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        assertEquals(false, closed)
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        assertEquals("closes when there is no room for more", true, closed)
    }

    @Test
    fun `a mutation cannot be chosen as permanent`() {
        show("78-troca-mutacao") { TradePickerScreen(Trade.Side.MINE, trade, marks, emptySet(), { trade = it }, {}) }
        compose.onNode(hasSetTextAction()).performTextInput("empyrean")
        compose.onNodeWithContentDescription("Empyrean, Mítica").assertIsDisplayed()
        compose.onNodeWithText("Permanente").performClick()
        compose.onNodeWithContentDescription("Empyrean, Mítica").assertDoesNotExist()
    }

    @Test
    fun `a trade with a game pass`() {
        showTrade("104-troca-gamepass", items("kitsune", "magnet"), items("pass_dark_blade"))
        compose.onNodeWithText("Troca justa").assertIsDisplayed()
        compose.onNodeWithContentDescription("−25M").assertIsDisplayed()
        compose.onAllNodesWithText("825M").assertCountEquals(2)
        compose.onNodeWithText("1.200").assertExists()
        compose.onNodeWithText("–").assertExists() // The dealer does not sell it.
        scrollTo("Limite de preço do jogo")
        compose.onNodeWithText(
            "O jogo recusa trocas com mais de 40% de diferença no preço da loja, mas aceita mais quando há fruta permanente ou gamepass. " +
                "Confira na janela da troca.",
        ).assertIsDisplayed()
        trade = Trade(items("pass_fruit_notifier", "pass_double_money", "pass_fruit_storage", "pass_fast_boats"), items("dragon_west", "kitsune+", "dragon_east", "pass_double_drops"))
        photograph("105-troca-muitos-gamepasses")
    }

    @Test
    fun `a game pass that is going to be received`() {
        showTrade("106-gamepass-receber", items("kitsune", "magnet"), items("pass_dark_blade", "pass_fruit_storage"))
        compose.onNodeWithContentDescription("Dark Blade").performClick()
        photograph("106-gamepass-receber")
        compose.onNodeWithText("procura alta").assertIsDisplayed()
        compose.onNodeWithText("Dá a espada mítica Dark Blade, que ainda pode ser melhorada com uma missão.").assertIsDisplayed()
        compose.onNodeWithText("1.200 Robux na loja do jogo").assertIsDisplayed()
        compose.onNodeWithText("E a conta não pode já ter este gamepass.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Permanente").assertDoesNotExist()
        compose.onNodeWithText("Ver ficha da fruta").assertDoesNotExist()
        compose.onNodeWithText("Tirar da troca").performClick()
        compose.waitUntil(5_000) { trade.theirs == items("pass_fruit_storage") }
        // There is no limit to how many of this one an account can have.
        compose.onNodeWithContentDescription("+1 Fruit Storage").performClick()
        compose.onNodeWithText("O que você recebe entra direto na conta, e não dá para trocar de novo.").assertIsDisplayed()
    }

    @Test
    fun `a game pass that is going to be given`() {
        showTrade("107-gamepass-dar", items("pass_fruit_notifier"), items("dragon_west"))
        compose.onNodeWithContentDescription("Fruit Notifier").performClick()
        photograph("107-gamepass-dar")
        compose.onNodeWithText("Só dá para dar um gamepass que esteja guardado no inventário.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Mudar valor").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("Gamepass").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `choosing game passes for a trade`() {
        trade = Trade(items("dough"), items())
        show("108-escolher-gamepass") { TradePickerScreen(Trade.Side.MINE, trade, marks, setOf("dough"), { trade = it }, {}) }
        compose.onNodeWithContentDescription("Dark Blade, Gamepass").assertDoesNotExist()
        compose.onNodeWithText("Gamepass").performClick()
        for (pass in GamePassCatalog.all) compose.onNodeWithContentDescription("${pass.name}, Gamepass").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dough, Mítica").assertDoesNotExist()
        compose.onNodeWithText("Mítica").assertDoesNotExist()
        compose.onNodeWithText("Só dá para dar um gamepass que esteja guardado no inventário.", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Dark Blade, Gamepass").performClick()
        compose.onNodeWithContentDescription("+1 Fruit Storage, Gamepass").performClick()
        photograph("108-escolher-gamepass")
        assertEquals(items("dough", "pass_dark_blade", "pass_fruit_storage"), trade.mine)
        compose.onNodeWithContentDescription("Tirar Dark Blade da troca").performClick()
        assertEquals(items("dough", "pass_fruit_storage"), trade.mine)
    }

    @Test
    @Config(qualifiers = "pt-rBR-w320dp-h540dp-xhdpi")
    fun `the game passes open from the start on a small phone`() {
        show("115-gamepasses-celular-pequeno") { TradePickerScreen(Trade.Side.THEIRS, trade, marks, emptySet(), { trade = it }, {}) }
        scrollTo("Smoke")
        compose.onNodeWithText("Gamepass").performClick()
        photograph("115-gamepasses-celular-pequeno")
        compose.onNodeWithText("O gamepass que você recebe é ativado na hora", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Fruit Notifier, Gamepass").assertIsDisplayed()
        scrollTo("2x Boss Drops")
        compose.onNodeWithText("Permanente").performClick()
        compose.onNodeWithContentDescription("Dragon (East), Mítica").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w320dp-h540dp-xhdpi")
    fun `a trade with a game pass on a small phone`() {
        showTrade("116-troca-celular-pequeno", items("kitsune", "magnet", "pass_fruit_storage"), items("pass_dark_blade", "dragon_east"))
        compose.onNodeWithText("Vale a pena!").assertIsDisplayed()
        scrollTo("Limite de preço do jogo")
        photograph("117-troca-celular-pequeno-fim")
        scrollTo("Tabela do Vulcan, atualizada há 12 min")
        compose.onNodeWithText("Tabela do Vulcan, atualizada há 12 min").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w320dp-h540dp-xhdpi")
    fun `the scrolls in a trade on a small phone`() {
        showTrade("122-pergaminhos", items("pass_mythical_scrolls", "pass_mythical_scrolls"), items("dragon_east"))
        scrollTo("Limite de preço do jogo") // Clear of the tabs.
        compose.onAllNodesWithContentDescription("Mythical Scrolls").onFirst().performScrollTo().performClick()
        photograph("122-pergaminhos")
        compose.onNodeWithText("São 3 de uma vez.", substring = true).assertExists()
        compose.onNodeWithText("1.500 Robux na loja do jogo").assertExists()
        compose.onNodeWithText("Tirar da troca").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the search of a trade finds fruits and game passes`() {
        trade = Trade()
        show("112-busca-gamepass") { TradePickerScreen(Trade.Side.THEIRS, trade, marks, emptySet(), { trade = it }, {}) }
        compose.onNode(hasSetTextAction()).performTextInput("dark")
        photograph("112-busca-gamepass")
        compose.onNodeWithContentDescription("Dark, Incomum").performClick()
        compose.onNodeWithContentDescription("Dark Blade, Gamepass").performClick()
        compose.onNodeWithText("Permanente").performClick()
        compose.onNodeWithContentDescription("Dark, Incomum").performClick()
        compose.onNodeWithContentDescription("Dark Blade, Gamepass").assertIsDisplayed()
        compose.onNodeWithText("Gamepasses").assertIsDisplayed()
        assertEquals(items("dark", "pass_dark_blade", "dark+"), trade.theirs)
        // With the game passes open it still finds the fruits, as normal ones.
        compose.onNodeWithText("Gamepass").performClick()
        fun top(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode().positionInRoot.y
        assertTrue(top("Dark Blade, Gamepass") < top("Dark, Incomum"))
        compose.onNode(hasSetTextAction()).performTextReplacement("nada disso")
        compose.onNodeWithText("Nada encontrado com esse nome").assertIsDisplayed()
    }

    /** A sheet is a window of its own, which takes the size of the text from the phone. */
    @Test
    @Config(fontScale = 1.5f)
    fun `large text in the sheet of a game pass`() {
        showTrade("114-letra-grande-gamepass-ficha", items("pass_fruit_notifier"), items("dragon_west"), fontScale = 1.5f)
        compose.onNodeWithContentDescription("Fruit Notifier").performScrollTo().performClick()
        photograph("114-letra-grande-gamepass-ficha")
        compose.onNodeWithText("Tirar da troca").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `large text while choosing game passes`() {
        trade = Trade()
        show("111-letra-grande-gamepass", fontScale = 1.5f) { TradePickerScreen(Trade.Side.THEIRS, trade, marks, emptySet(), { trade = it }, {}) }
        compose.onNodeWithText("Gamepass").assertIsDisplayed().performClick()
        photograph("111-letra-grande-gamepass")
        compose.onNodeWithText("Só o +1 Fruit Storage e os pergaminhos podem repetir na mesma conta.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `large text in a trade`() {
        showTrade("51-letra-grande-troca", items("dough", "buddha"), items("kitsune"), fontScale = 1.5f)
        compose.onNodeWithText("Vale a pena!").assertExists()
    }

    // --- Rolling a fruit right now

    @Test
    fun `the account that is rolling`() {
        time = at("2027-01-10T14:20")
        show("90-ir-fazer", Tab.TIMER) { Timer(accounts, it, spinning = 4) }
        compose.onNodeWithText("Rodando agora").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").assertIsDisplayed()
        compose.onAllNodesWithText("Ir fazer").onFirst().assertIsDisplayed()
    }

    @Test
    fun `the page of the account that is rolling`() {
        showAccount("91-ir-fazer-conta", accounts[0], isSpinning = true)
        compose.onNodeWithText("Rodando agora").assertIsDisplayed()
        compose.onNodeWithText("Cancelar").assertIsDisplayed()
        compose.onNodeWithText("Marcar como feito").assertIsDisplayed()
    }

    private val answers = mutableListOf<String>()

    /** The question over something that could be the game. */
    private fun showPanel(picture: String, account: Account = accounts[0], fontScale: Float = 1f) = show(picture, fontScale = fontScale) {
        val sky = Brush.verticalGradient(0f to Color(0xFF7CC6F2), 0.55f to Color(0xFFCDEBFA), 0.55f to Color(0xFF1E7FB8), 1f to Color(0xFF0E4B78))
        BoxWithConstraints(Modifier.fillMaxSize().background(sky), contentAlignment = Alignment.Center) {
            SpinPanel(
                account,
                marks,
                SpinPanelSize.fitting(maxWidth - 24.dp, maxHeight - 24.dp),
                onAnswer = { fruit, kept -> answers += "${fruit.id} $kept" },
                onNotYet = { answers += "not yet" },
                onClose = { answers += "closed" },
                canMove = true,
            )
        }
    }

    private fun choosing() {
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
        compose.onNodeWithText("Ainda não girei").assertIsDisplayed()
        compose.onNodeWithContentDescription("Blade, Comum").assertIsDisplayed()
        compose.onNodeWithContentDescription("Fechar sem anotar a fruta").assertIsDisplayed()
        compose.onNodeWithText("Mítica").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Gravity, Mítica").assertIsDisplayed()
        compose.onNodeWithContentDescription("Blade, Comum").assertDoesNotExist()
        compose.onNodeWithText("Todas").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Rocket, Comum").assertIsDisplayed()
    }

    /** It already has one. */
    private fun repeated(picture: String) {
        compose.onNodeWithContentDescription("Rocket, Comum").performClick()
        photograph(picture)
        compose.onNodeWithText("Veio repetida?").assertIsDisplayed()
        compose.onNodeWithText("Joguei fora").assertIsDisplayed()
        compose.onNodeWithText("Guardei mesmo assim").assertIsDisplayed()
        assertEquals(emptyList<String>(), answers)
        compose.onNodeWithText("Foi outra fruta").performClick()
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
    }

    private fun answered(picture: String) {
        compose.mainClock.autoAdvance = false // Or it would go on until the panel closes by itself.
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        compose.mainClock.advanceTimeBy(1_500)
        photograph(picture)
        compose.onNodeWithText("Blade guardada em farm_01").assertIsDisplayed()
        compose.onNodeWithText("As 2 horas já estão contando.").assertIsDisplayed()
        compose.onNodeWithText("Corrigir").assertIsDisplayed()
        compose.onNodeWithText("Joguei fora").assertIsDisplayed()
        assertEquals(listOf("blade true"), answers)
    }

    @Test
    fun `asking over the game`() {
        showPanel("92-janela")
        choosing()
        repeated("93-janela-repetida")
        answered("94-janela-pronto")
        compose.onNodeWithText("Joguei fora").performClick()
        compose.mainClock.advanceTimeBy(1_500)
        photograph("95-janela-jogada-fora")
        compose.onNodeWithText("Blade jogada fora").assertIsDisplayed()
        compose.onNodeWithText("Joguei fora").assertDoesNotExist()
        assertEquals(listOf("blade true", "blade false"), answers)
    }

    @Test
    @Config(qualifiers = "pt-rBR-w780dp-h360dp-land-xhdpi")
    fun `asking over a game that is played lying down`() {
        showPanel("96-janela-deitada")
        choosing()
        repeated("97-janela-deitada-repetida")
        answered("98-janela-deitada-pronto")
    }

    @Test
    fun `the answer stays for a while and then goes away by itself`() {
        showPanel("92-janela")
        compose.onNodeWithText("Ainda não girei").performClick()
        compose.mainClock.advanceTimeBy(60_000)
        assertEquals("nothing goes away while the question is open", listOf("not yet"), answers)

        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        compose.mainClock.advanceTimeBy(4_000)
        assertEquals(listOf("not yet", "blade true"), answers)
        compose.onNodeWithText("Corrigir").performClick()
        compose.mainClock.advanceTimeBy(10_000)
        assertEquals("the user went back to correct it", listOf("not yet", "blade true"), answers)
        compose.onNodeWithContentDescription("Spin, Comum").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Guardei mesmo assim").performClick()
        compose.mainClock.advanceTimeBy(5_500)
        assertEquals(listOf("not yet", "blade true", "spin true", "closed"), answers)
    }

    @Test
    fun `a double tap does not press what has just appeared under the finger`() {
        showPanel("92-janela")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Joguei fora").performClick()
        compose.mainClock.advanceTimeBy(500)
        assertEquals(listOf("blade true"), answers)
        compose.onNodeWithText("Joguei fora").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals("but it works as soon as the page is there", listOf("blade true", "blade false"), answers)
    }

    @Test
    fun `large text over the game`() {
        showPanel("99-letra-grande-janela", fontScale = 1.5f)
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        photograph("100-letra-grande-janela-pronto")
        compose.onNodeWithText("Corrigir").assertExists()
    }

    @Test
    @Config(qualifiers = "pt-rBR-w640dp-h340dp-land-xhdpi")
    fun `large text over the game on a small phone lying down`() {
        showPanel("101-letra-grande-janela-deitada", fontScale = 1.5f)
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `offering the window over the game`() {
        show("102-janela-permitir") { AppSheet({}) { WindowPermission(false, { answers += "allow" }, {}, { answers += "no" }) } }
        compose.onNodeWithText("Janelinha por cima do jogo").assertIsDisplayed()
        compose.onNodeWithText("Permitir").performClick()
        compose.onNodeWithText("Agora não").performClick()
        assertEquals(listOf("allow", "no"), answers)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `Android does not want to allow the window`() {
        show("103-janela-restrita") { AppSheet({}) { WindowPermission(true, {}, { answers += "details" }, {}) } }
        compose.onNodeWithText("O Android não deixou ativar?").assertIsDisplayed()
        photograph("103-janela-restrita")
        compose.onNodeWithText("Abrir informações do app").performScrollTo().performClick()
        assertEquals(listOf("details"), answers)
    }

    // --- One account

    private fun showAccount(
        picture: String,
        account: Account,
        fontScale: Float = 1f,
        marks: Map<String, FruitMark> = this.marks,
        isSpinning: Boolean = false,
    ) = show(picture, fontScale = fontScale) {
        AccountScreen(
            account, marks, it, { Password.Known("Il1O0-s3nh@") }, {}, {}, {}, isSpinning, {}, {}, {}, {}, {}, {}, { _, _ -> }, { _, _, _ -> }, {},
        )
    }

    @Test
    fun `available account`() {
        showAccount("08-conta-disponivel", accounts[0])
        compose.onNodeWithText("Marcar como feito").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mostrar senha").performClick()
        photograph("09-conta-senha")
        compose.onNodeWithText("Il1O0-s3nh@").assertIsDisplayed()

        scrollTo("588,34M")
        photograph("60-conta-valor")
    }

    @Test
    fun `an account with fruits that have no value yet`() {
        showAccount("61-conta-sem-valores", accounts[0], marks = without("ice", "spin"))
        scrollTo("Digitar os 2 valores que faltam")
        photograph("61-conta-sem-valores")
        compose.onNodeWithText("Digitar os 2 valores que faltam").performClick()
        compose.onNodeWithText("Salvar e ir para Spin").assertIsDisplayed()
    }

    @Test
    fun `blocked account`() {
        showAccount("10-conta-bloqueada", accounts[2])
        compose.onNodeWithContentDescription("0:47:00").assertIsDisplayed()
        compose.onNodeWithText("Ajustar tempo").performClick()
        photograph("11-ajustar-tempo")
        compose.onNodeWithText("Contar a partir daqui").assertIsDisplayed()
    }

    @Test
    fun `just blocked account`() {
        showAccount("12-conta-recem-bloqueada", accounts[1])
        compose.onNodeWithContentDescription("1:58:00").assertIsDisplayed()
        compose.onNodeWithText("Saiu neste giro").assertIsDisplayed()
        compose.onNodeWithContentDescription("Excluir").performClick()
        photograph("13-excluir")
        compose.onNodeWithText("Excluir farm_02?").assertIsDisplayed()
    }

    @Test
    fun form() {
        show("14-nova-conta") { AccountFormScreen(null, 3, { Password.None }, { _, _, _, _, _ -> true }, {}) }
        compose.onNodeWithText("Salvar conta").performClick()
        photograph("15-nova-conta-erro")
        compose.onNodeWithText("Dê um nome para a conta").assertIsDisplayed()
    }

    @Test
    fun `editing an account`() {
        show("16-editar") { AccountFormScreen(accounts[1], 0, { Password.Known("abc123") }, { _, _, _, _, _ -> true }, {}) }
        compose.onNodeWithText("Editar conta").assertIsDisplayed()
        compose.onNodeWithText("farm_02").assertIsDisplayed()
    }

    // --- Choosing fruits

    @Test
    fun `which fruit came out`() {
        var answer: Pair<String, Boolean>? = null
        show("17-qual-fruta") {
            RolledFruitScreen(accounts[0], null, marks, { fruit, kept -> answer = fruit.id to kept }, {})
        }
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        assertEquals("blade" to true, answer)

        // It already has this one.
        compose.onNodeWithContentDescription("Rocket, Comum").performClick()
        photograph("39-repetida")
        compose.onNodeWithText("Veio repetida?").assertIsDisplayed()
        compose.onNodeWithText("Joguei fora").performClick()
        assertEquals("rocket" to false, answer)
    }

    @Test
    fun `correcting the fruit of the last roll does not make it a repeated one`() {
        var answer: Pair<String, Boolean>? = null
        val rocket = FruitCatalog.find("rocket")!!
        val roll = Roll(1, 1, time - 2 * minute, rocket, kept = true)
        val account = account(1, "farm_01", 118, "rocket" to 1).copy(lastRoll = roll)
        show("40-corrigir-fruta") {
            RolledFruitScreen(account, roll, marks, { fruit, kept -> answer = fruit.id to kept }, {})
        }
        compose.onNodeWithContentDescription("Rocket, Comum").performClick()
        assertEquals("rocket" to true, answer)
    }

    @Test
    fun `fruits of an account`() {
        show("18-frutas-da-conta") { AccountFruitsScreen(accounts[0], marks, { _, _ -> }, {}) }
        compose.onNodeWithText("Concluir").assertIsDisplayed()
    }

    // --- Settings, and a user with large text

    @Test
    fun settings() {
        val viewModel = AppViewModel(app)
        show("19-ajustes") { SettingsScreen(viewModel, hasAccounts = true, onBack = {}) }
        compose.onNodeWithText("Salvar cópia").assertIsDisplayed()

        // This home screen does not take requests, so the user is told how to do it.
        compose.onNodeWithText("Widget na tela inicial").performClick()
        compose.waitForIdle()
        val message = runBlocking { viewModel.messages.first() }
        assertTrue(message.text(app.resources).startsWith("Segure um espaço vazio da tela inicial"))

        compose.onNodeWithText("CC BY-SA 3.0", substring = true).performScrollTo()
        photograph("79-ajustes-sobre")
    }

    @Test
    fun `large text`() {
        show("20-letra-grande", Tab.TIMER, fontScale = 1.5f) { Timer(accounts, it) }
        scrollTo("Bloqueadas")
        photograph("20-letra-grande-contas")
        compose.onNodeWithText("farm_10").assertExists()
        compose.onAllNodesWithText("Feito").onFirst().assertExists()
        compose.onAllNodesWithText("Ir fazer").onFirst().assertExists()
    }

    @Test
    fun `large text in the shop`() {
        time = at("2026-12-28T14:20")
        showShop("151-letra-grande-aba-loja", fontScale = 1.5f)
        scrollPast("Loja normal")
        compose.onNodeWithContentDescription("Avisar quando a loja normal mudar").performClick()
        photograph("25-letra-grande-loja")
        compose.onNodeWithText("21h").assertExists().assertIsOn()
        scrollTo("Mudar a lista")
        photograph("71-letra-grande-desejos")
        compose.onNodeWithText("Mudar a lista").assertIsDisplayed()
        scrollTo("Pôr a loja na tela inicial")
        photograph("152-letra-grande-avisos")
    }

    @Test
    fun `large text in the history of the shops`() {
        var fruit by mutableStateOf<String?>(null)
        show("153-letra-grande-historico", fontScale = 1.5f) { now ->
            when (val id = fruit) {
                null -> HistoryScreen(past, now, marks.wishedInShop(), HistoryView.LAST, false, { fruit = it.id }, {})
                else -> FruitHistoryScreen(FruitCatalog.find(id)!!, false, past, now, {}, {}, {}, {})
            }
        }
        for ((view, picture) in listOf("Loja" to "154-letra-grande-historico-loja", "Recordes" to "155-letra-grande-recordes")) {
            compose.onNodeWithText(view).performScrollTo().performClick()
            photograph(picture)
        }
        fruit = "kitsune"
        photograph("156-letra-grande-fruta-na-loja")
        scrollTo("Todas as vezes")
        photograph("157-letra-grande-calendario")
    }

    @Test
    fun `large text in the search and in the suggestions`() {
        var searching by mutableStateOf(true)
        show("88-letra-grande-busca", fontScale = 1.5f) {
            if (searching) AccountsScreen(accounts, marks, emptyMap(), it, {}, {}, {}, {}, {}) else SuggestionsScreen(items("tiger"), accounts, marks, {}, {})
        }
        compose.onNode(hasSetTextAction()).performTextInput("dragon")
        photograph("88-letra-grande-busca")
        compose.onNodeWithText("Mítica  ·  1 guardada").assertIsDisplayed()
        searching = false
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Usar").fetchSemanticsNodes().isNotEmpty() }
        photograph("89-letra-grande-sugestoes")
    }

    @Test
    fun `large text in the account`() {
        showAccount("21-letra-grande-conta", accounts[2], fontScale = 1.5f)
        compose.onNodeWithContentDescription("0:47:00").assertIsDisplayed()
    }
}
