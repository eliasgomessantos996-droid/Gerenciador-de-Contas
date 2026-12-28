package com.gerenciadordecontas.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.App
import com.gerenciadordecontas.data.AccountRepository.Password
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.OwnedFruit
import com.gerenciadordecontas.domain.RarestFirst
import com.gerenciadordecontas.ui.accounts.AccountFormScreen
import com.gerenciadordecontas.ui.accounts.AccountScreen
import com.gerenciadordecontas.ui.accounts.AccountsScreen
import com.gerenciadordecontas.ui.components.FruitImages
import com.gerenciadordecontas.ui.fruits.FruitPickerScreen
import com.gerenciadordecontas.ui.fruits.FruitsScreen
import com.gerenciadordecontas.ui.settings.SettingsScreen
import com.gerenciadordecontas.ui.theme.AppTheme
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.TimerScreen
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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

    private val app = ApplicationProvider.getApplicationContext<App>()
    private val brasilia = ZoneId.of("America/Sao_Paulo")
    private val time = LocalDateTime.parse("2026-12-28T19:47").atZone(brasilia).toInstant().toEpochMilli()
    private val minute = 60_000L

    @Before
    fun preparePhone() {
        TimeZone.setDefault(TimeZone.getTimeZone(brasilia))
        Settings.System.putString(app.contentResolver, Settings.System.TIME_12_24, "24")
        FruitImages.loadAll(app.resources)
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

    private val accounts = listOf(
        account(1, "farm_01", null, "kitsune" to 1, "dough" to 2, "buddha" to 1, "light" to 3, "ice" to 1, "rocket" to 5, "spin" to 2),
        account(2, "farm_02", 118, "dragon_east" to 1, "portal" to 1, notes = "Está no Sea 3, perto do castelo."),
        account(3, "KitsuneHunter_BR2026", 47),
        account(4, "conta reserva", -12, "werewolf" to 1),
        account(5, "nome_de_conta_realmente_muito_comprido", 6, "smoke" to 1),
        account(6, "farm_10", -60 * 26),
        account(7, "zz", 83, "magma" to 1),
    )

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

    // --- Tabs

    @Test
    fun accounts() {
        show("01-contas", Tab.ACCOUNTS) { AccountsScreen(accounts, it, {}, {}, {}) }
        compose.onNodeWithText("7 contas  ·  3 disponíveis").assertIsDisplayed()
        compose.onNodeWithText("Libera em 1:58:00").assertIsDisplayed()
    }

    @Test
    fun `no accounts`() {
        show("02-contas-vazio", Tab.ACCOUNTS) { AccountsScreen(emptyList(), it, {}, {}, {}) }
        compose.onNodeWithText("Nenhuma conta por aqui").assertIsDisplayed()
    }

    @Test
    fun timer() {
        show("03-contador", Tab.TIMER) { TimerScreen(accounts, it, emptySet(), {}, {}, {}, {}, {}) }
        compose.onNodeWithText("3 disponíveis  ·  próxima em 6 min").assertIsDisplayed()
        compose.onNodeWithText("há 12 min").assertIsDisplayed()
    }

    @Test
    fun `timer with everything blocked`() {
        show("04-contador-bloqueadas", Tab.TIMER) { now -> TimerScreen(accounts.filter { !Cooldown.isReady(it.readyAt, time) }, now, emptySet(), {}, {}, {}, {}, {}) }
        compose.onNodeWithText("0:06:00").assertIsDisplayed()
        compose.onNodeWithText("Nenhuma disponível  ·  próxima em 6 min").assertIsDisplayed()
    }

    @Test
    fun `timer without accounts`() {
        show("05-contador-vazio", Tab.TIMER) { TimerScreen(emptyList(), it, emptySet(), {}, {}, {}, {}, {}) }
        compose.onNodeWithText("Nada para contar ainda").assertIsDisplayed()
    }

    @Test
    fun `clock of the shop`() {
        var notices by mutableStateOf(emptySet<Int>())
        show("23-loja", Tab.TIMER) { TimerScreen(accounts, it, notices, { chosen -> notices = chosen }, {}, {}, {}, {}) }
        compose.onNodeWithText("1:13:00").assertIsDisplayed()
        compose.onNodeWithText("às 21:00").assertIsDisplayed()

        compose.onNodeWithContentDescription("Avisar quando a loja atualizar").performClick()
        compose.onNodeWithContentDescription("Avisar às 05:00").performClick()
        photograph("24-loja-horarios")
        for (hour in listOf("1h", "9h", "13h", "17h", "21h")) compose.onNode(hasText(hour)).assertIsDisplayed().assertIsOn()
        compose.onNodeWithText("5h").assertIsDisplayed().assertIsOff()
        assertEquals(5, notices.size)
    }

    @Test
    fun fruits() {
        show("06-frutas", Tab.FRUITS) { FruitsScreen(accounts) {} }
        compose.onNodeWithText("47 frutas  ·  20 nas suas contas").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dragon (East), Mítica").performClick()
        photograph("07-fruta")
        compose.onNodeWithText("Dragão do Leste").assertIsDisplayed()
        compose.onNodeWithText("Quem tem").assertIsDisplayed()
    }

    // --- One account

    private fun showAccount(picture: String, account: Account, fontScale: Float = 1f) =
        show(picture, fontScale = fontScale) { AccountScreen(account, it, { Password.Known("Il1O0-s3nh@") }, {}, {}, {}, {}, {}, {}, {}, { _, _ -> }) }

    @Test
    fun `available account`() {
        showAccount("08-conta-disponivel", accounts[0])
        compose.onNodeWithText("Marcar como feito").assertIsDisplayed()
        compose.onNodeWithContentDescription("Mostrar senha").performClick()
        photograph("09-conta-senha")
        compose.onNodeWithText("Il1O0-s3nh@").assertIsDisplayed()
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
        show("17-qual-fruta") { FruitPickerScreen(accounts[0], rolled = true, {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Qual fruta saiu?").assertIsDisplayed()
        compose.onNodeWithText("Rocket").assertIsDisplayed()
    }

    @Test
    fun `fruits of an account`() {
        show("18-frutas-da-conta") { FruitPickerScreen(accounts[0], rolled = false, {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Concluir").assertIsDisplayed()
    }

    // --- Settings, and a user with large text

    @Test
    fun settings() {
        val viewModel = AppViewModel(app.repository, app.shop, app.contentResolver)
        show("19-ajustes") { SettingsScreen(viewModel, hasAccounts = true, onBack = {}) }
        compose.onNodeWithText("Salvar cópia").assertIsDisplayed()
    }

    @Test
    fun `large text`() {
        show("20-letra-grande", Tab.TIMER, fontScale = 1.5f) { TimerScreen(accounts, it, emptySet(), {}, {}, {}, {}, {}) }
        compose.onAllNodesWithText("Feito").onFirst().assertIsDisplayed()
    }

    @Test
    fun `large text in the shop`() {
        show("25-letra-grande-loja", Tab.TIMER, fontScale = 1.5f) { TimerScreen(accounts, it, setOf(0), {}, {}, {}, {}, {}) }
        compose.onNodeWithText("Loja atualiza em").performClick()
        photograph("25-letra-grande-loja")
        compose.onNodeWithText("21h").assertIsDisplayed().assertIsOn()
    }

    @Test
    fun `large text in the account`() {
        showAccount("21-letra-grande-conta", accounts[2], fontScale = 1.5f)
        compose.onNodeWithContentDescription("0:47:00").assertIsDisplayed()
    }
}
