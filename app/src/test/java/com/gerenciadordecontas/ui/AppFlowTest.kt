package com.gerenciadordecontas.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gerenciadordecontas.Board
import com.gerenciadordecontas.MainActivity
import com.gerenciadordecontas.Price
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.alarm.CooldownReceiver
import com.gerenciadordecontas.alarm.ShopNotices
import com.gerenciadordecontas.alarm.ShopReceiver
import com.gerenciadordecontas.alarm.openTimer
import com.gerenciadordecontas.alarmsOf
import com.gerenciadordecontas.data.ValueRepository
import com.gerenciadordecontas.data.Wallet
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.ValueList
import com.gerenciadordecontas.domain.wishedInShop
import com.gerenciadordecontas.stockPage
import com.gerenciadordecontas.valuesPage
import com.gerenciadordecontas.waitFor
import com.gerenciadordecontas.widget.BoardReceiver
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowSettings

/** Uses the whole app the way the user does, from the first launch. */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi")
class AppFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val alarms = shadowOf(app.getSystemService<AlarmManager>()!!)

    @Before
    fun allow() {
        shadowOf(app as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    private fun account() = runBlocking { app.repository.accounts.first().single() }

    private fun mark(fruit: String) = runBlocking { app.marks.marks.first() }.getValue(fruit)

    private fun waitUntilGone(text: String) = compose.waitUntilDoesNotExist(hasText(text), timeoutMillis = 5_000)

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 5_000)

    private fun tap(text: String) {
        compose.waitUntilAtLeastOneExists(hasText(text) and hasClickAction(), timeoutMillis = 5_000)
        compose.onNode(hasText(text) and hasClickAction()).performClick()
    }

    private fun addAccount(name: String) {
        tap("Adicionar conta")
        compose.onNode(hasText("Nome da conta") and hasSetTextAction()).performTextInput(name)
        tap("Salvar conta")
        waitFor("$name foi salva")
    }

    @Test
    fun `add an account, mark it as done and register the fruit`() {
        addAccount("farm_01")
        tap("Contador de tempo")
        waitFor("Disponíveis")

        val before = System.currentTimeMillis()
        tap("Feito")
        waitFor("2 horas contando em farm_01")
        waitFor("Bloqueadas")
        captureScreenRoboImage("build/screens/22-feito.png")
        val readyAt = account().readyAt!!
        assertTrue(readyAt in before + Cooldown.DURATION_MS..System.currentTimeMillis() + Cooldown.DURATION_MS)
        assertEquals(readyAt, alarms.alarmsOf<CooldownReceiver>().single().triggerAtMs)

        tap("Qual fruta saiu?")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Rocket, Comum"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Rocket, Comum").performClick()
        waitFor("Rocket guardada em farm_01")
        assertEquals(1, account().quantityOf("rocket"))
        tap("Joguei fora")
        waitFor("Giro anotado: Rocket jogada fora em farm_01")
        assertEquals(0, account().quantityOf("rocket"))
        tap("Desfazer")
        compose.waitUntil(5_000) { account().quantityOf("rocket") == 1 }
    }

    @Test
    fun `correcting a roll in the summary of the day`() {
        addAccount("farm_01")
        tap("Contador de tempo")
        waitFor("Nenhum giro hoje")
        tap("Feito")
        tap("Qual fruta saiu?")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Rocket, Comum"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Rocket, Comum").performClick()
        waitFor("Rocket guardada em farm_01")

        tap("1 giro hoje")
        waitFor("Resumo dos giros")
        tap("Rocket")
        // The message behind the sheet offers the same.
        compose.waitUntilAtLeastOneExists(hasText("Joguei fora") and isSelectable(), timeoutMillis = 5_000)
        compose.onNode(hasText("Joguei fora") and isSelectable()).performClick()
        waitFor("Giro corrigido")
        compose.waitUntil(5_000) { account().quantityOf("rocket") == 0 }
        waitFor("jogada fora")
        tap("Desfazer")
        compose.waitUntil(5_000) { account().quantityOf("rocket") == 1 }

        tap("Rocket")
        tap("Corrigir a fruta")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Blade, Comum"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Blade, Comum").performClick()
        compose.waitUntil(5_000) { account().quantityOf("blade") == 1 && account().quantityOf("rocket") == 0 }

        tap("Blade")
        tap("Apagar giro")
        waitFor("Nenhum giro anotado")
        assertEquals(0, account().fruitCount)
        assertTrue("the countdown goes on", account().readyAt!! > System.currentTimeMillis())
    }

    @Test
    fun `the value typed for a fruit shows up everywhere`() {
        tap("Frutas")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Kitsune, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        waitFor("pagam a mais")
        compose.onNodeWithContentDescription("Quero essa fruta").performClick()
        tap("Valor de troca")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Fruta normal"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Fruta normal").performTextReplacement("615")
        tap("Salvar")
        waitFor("na tabela: 510M")
        assertEquals(615_000_000L, mark("kitsune").value)
        assertTrue(mark("kitsune").wished)

        compose.onNodeWithContentDescription("Voltar").performClick()
        waitFor("615M")
        compose.onNodeWithContentDescription("Valores de troca").performClick()

        // And back to the table.
        tap("1 digitado por você")
        tap("Kitsune")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Fruta normal"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Fruta normal").performTextClearance()
        waitFor("Vazio, fica o da tabela: 510M")
        tap("Salvar")
        compose.waitUntil(5_000) { mark("kitsune") == ValueList.table.marks.getValue("kitsune").copy(wished = true) }
        compose.waitUntilDoesNotExist(hasText("1 digitado por você"), timeoutMillis = 5_000)
    }

    @Test
    fun `the table of values renews itself as soon as there is internet`() {
        tap("Frutas")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Valores de troca"), timeoutMillis = 5_000)
        runBlocking { app.marks.setValues("dragon_east", 2_000_000_000, null) }
        compose.onNodeWithContentDescription("Valores de troca").performClick()
        waitFor("De 28/12/2026")
        waitFor("Não deu para atualizar os valores")
        waitFor("8,71B")
        assertEquals("nobody knows yet what they are worth", null, mark("pass_mythical_scrolls").value)

        app.valuesPage = {
            valuesPage(
                prices = mapOf(
                    "dragon-east" to Price(9_990_000_000),
                    "dragon-west" to Price(9_000_000_000, demand = 10, trend = "rising"),
                    "mythical-scrolls" to Price(8_000_000_000, demand = 4),
                ),
                permanent = mapOf("dragon-west" to Price(9_500_000_000)),
            )
        }
        tap("Tentar de novo")
        waitFor("Atualizados agora mesmo")
        waitUntilGone("Não deu para atualizar os valores")
        waitFor("9B")
        waitFor("subindo")
        waitFor("8B")
        assertEquals("what the user typed stays", 2_000_000_000L, mark("dragon_east").value)
        waitFor("na tabela: 9,99B")

        // The other screens have it as well, and it is still there without internet.
        app.valuesPage = { throw IOException() }
        compose.onNodeWithContentDescription("Voltar").performClick()
        tap("Trocas")
        waitFor("Tabela do Vulcan, atualizada agora mesmo")
        assertEquals(9_000_000_000L, ValueRepository(app, { error("no need") }).state.value.table.normal["dragon_west"]?.value)
    }

    @Test
    fun `a trade is still there when the app comes back`() {
        tap("Trocas")
        waitFor("Toque em + para montar a troca.")
        compose.onAllNodesWithContentDescription("Colocar item: Você dá").onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Kitsune, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        tap("Pronto")
        waitFor("Agora coloque o que você recebe.")
        compose.onAllNodesWithContentDescription("Colocar item: Você recebe").onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), timeoutMillis = 5_000)
        compose.onNode(hasSetTextAction()).performTextInput("dough")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Dough, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithText("Permanente").performClick()
        repeat(4) { compose.onNodeWithContentDescription("Dough, Mítica").performClick() }
        waitFor("Vale a pena!")

        compose.activityRule.scenario.recreate()
        waitFor("Vale a pena!")
        compose.onAllNodesWithContentDescription("Dough, Permanente").assertCountEquals(4)

        compose.onNodeWithContentDescription("Kitsune").performClick()
        tap("Mudar valor")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Fruta normal"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Fruta normal").performTextReplacement("20 B")
        tap("Salvar")
        waitFor("Não vale a pena")
        assertEquals(20_000_000_000L, mark("kitsune").value)
        compose.onNodeWithContentDescription("Limpar troca").performClick()
        waitFor("Troca apagada")
        tap("Desfazer")
        waitFor("Não vale a pena")
    }

    @Test
    fun `a game pass goes into a trade and keeps the value that was typed`() {
        tap("Trocas")
        waitFor("Toque em + para montar a troca.")
        compose.onAllNodesWithContentDescription("Colocar item: Você recebe").onFirst().performClick()
        waitFor("Gamepass")
        compose.onNodeWithText("Gamepass").performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("2x Money, Gamepass"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("2x Money, Gamepass").performClick()
        // The screen comes back as it was, with the game passes open.
        compose.activityRule.scenario.recreate()
        waitFor("1 de 4 itens")
        compose.onNodeWithContentDescription("2x Money, Gamepass").assertExists()
        tap("Pronto")
        waitFor("Agora coloque o que você dá.")
        compose.onAllNodesWithContentDescription("Colocar item: Você dá").onFirst().performClick()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), timeoutMillis = 5_000)
        compose.onNode(hasSetTextAction()).performTextInput("magnet")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Magnet, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Magnet, Mítica").performClick()
        tap("Pronto")
        waitFor("Não vale a pena") // 340 for 300 million.

        compose.onNodeWithContentDescription("2x Money").performClick()
        tap("Mudar valor")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Gamepass"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Gamepass").performTextReplacement("400")
        tap("Salvar")
        waitFor("Vale a pena!")
        assertEquals(400_000_000L, mark("pass_double_money").value)

        compose.activityRule.scenario.recreate()
        waitFor("Vale a pena!")
        compose.onNodeWithContentDescription("2x Money").assertExists()
        compose.onNodeWithContentDescription("Valores de troca").performClick()
        waitFor("1 digitado por você")
        compose.onNodeWithText("1 digitado por você").performClick()
        waitFor("400M")
        compose.onNodeWithText("2x Money").assertIsDisplayed()
    }

    @Test
    fun `done by mistake can be undone from the message`() {
        addAccount("farm_01")
        tap("Contador de tempo")
        tap("Feito")
        waitFor("Bloqueadas")
        tap("Desfazer")
        waitFor("Disponíveis")
        assertEquals(null, account().readyAt)
        assertTrue(alarms.alarmsOf<CooldownReceiver>().isEmpty())
    }

    private val notifications = shadowOf(app.getSystemService<NotificationManager>()!!)

    /** What Android opened for the app, such as one of its settings. */
    private fun opened(): String? = shadowOf(app as Application).nextStartedActivity?.action

    @Test
    fun `going to roll a fruit in the game`() {
        ShadowSettings.setCanDrawOverlays(false)
        addAccount("farm_01")
        tap("Contador de tempo")
        tap("Ir fazer")

        // The first time it offers the window over the game.
        waitFor("Janelinha por cima do jogo")
        assertEquals("Rodando em farm_01", shadowOf(notifications.allNotifications.first()).contentTitle)
        tap("Agora não")
        waitFor("Vá girar em farm_01. Depois, puxe as notificações e toque em Marcar feito.")
        waitUntilGone("Janelinha por cima do jogo")
        waitFor("Rodando agora")
        assertEquals("nothing starts to count yet", null, account().readyAt)

        tap("farm_01")
        tap("Cancelar")
        waitFor("Tudo bem, farm_01 continua disponível")
        assertEquals(0, notifications.size())

        tap("Ir fazer")
        waitFor("Vá girar em farm_01. Depois, puxe as notificações e toque em Marcar feito.")
        compose.onNodeWithText("Janelinha por cima do jogo").assertDoesNotExist()
        tap("Marcar como feito")
        waitFor("2 horas contando em farm_01")
        assertEquals(0, notifications.size())
    }

    @Test
    fun `turning on the window over the game`() {
        ShadowSettings.setCanDrawOverlays(false)
        addAccount("farm_01")
        tap("Contador de tempo")
        tap("Ir fazer")
        tap("Permitir")
        compose.waitUntil(5_000) { opened() == Settings.ACTION_MANAGE_OVERLAY_PERMISSION }

        ShadowSettings.setCanDrawOverlays(true)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("Pronto! A pergunta vai abrir por cima do jogo.")
        waitUntilGone("Janelinha por cima do jogo")
        waitFor("Rodando agora")
    }

    @Test
    fun `going to roll a fruit needs the notifications`() {
        shadowOf(app.getSystemService<NotificationManager>()!!).setNotificationsEnabled(false)
        addAccount("farm_01")
        tap("Contador de tempo")
        tap("Ir fazer")
        waitFor("O “Ir fazer” funciona pelas notificações. Ative para usar.")
        compose.onNodeWithText("Rodando agora").assertDoesNotExist()
        compose.onAllNodes(hasText("Ativar") and hasClickAction()).onFirst().performClick()
        compose.waitUntil(5_000) { opened() == Settings.ACTION_APP_NOTIFICATION_SETTINGS }
    }

    @Test
    fun `releasing an account by hand and deleting it`() {
        addAccount("farm_01")
        tap("farm_01")
        tap("Marcar como feito")
        tap("Liberar agora")
        waitFor("farm_01 está liberada")
        compose.onNodeWithText("Disponível").assertIsDisplayed()

        compose.onNodeWithContentDescription("Excluir").performClick()
        tap("Excluir")
        waitFor("Nenhuma conta por aqui")
        assertTrue(runBlocking { app.repository.accounts.first() }.isEmpty())
    }

    private fun openShop() {
        tap("Loja")
        waitFor("Quando veio? Busque uma fruta")
    }

    /** And a little further, because the end of the screen is behind the dock. */
    private fun scrollTo(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text)).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 300f) }
        compose.waitForIdle()
    }

    @Test
    fun `the shop gives notice only at the chosen times`() {
        openShop()
        scrollTo("Loja normal")
        assertTrue(alarms.alarmsOf<ShopReceiver>().isEmpty())

        compose.onNodeWithContentDescription("Avisar quando a loja normal mudar").performClick()
        waitFor("Toque nos horários em que você quer ser avisado")
        val next = alarms.alarmsOf<ShopReceiver>().single().triggerAtMs - ShopNotices.DELAY_MS
        assertEquals(Shop.NORMAL.nextChange(System.currentTimeMillis()), next)

        // Leaving out the next change moves the alarm to the one after it.
        val time = DateFormat.getTimeFormat(app).format(Date(next))
        compose.onNodeWithContentDescription("Avisar às $time").performClick()
        compose.waitUntil(5_000) { alarms.alarmsOf<ShopReceiver>().single().triggerAtMs == next + Shop.NORMAL.cycleMs + ShopNotices.DELAY_MS }

        compose.onNodeWithContentDescription("Avisar quando a loja normal mudar").performClick()
        compose.waitUntil(5_000) { alarms.alarmsOf<ShopReceiver>().isEmpty() }
    }

    @Test
    fun `the timer shows what the shops are selling as soon as there is internet`() {
        tap("Contador de tempo")
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Sem conexão").fetchSemanticsNodes().size == 2 }
        tap("Miragem") // Leads to the tab of the shops.
        waitFor("Não deu para ver o estoque")

        val now = System.currentTimeMillis()
        app.stockPage = {
            stockPage(
                mapOf(
                    Shop.NORMAL to Board(Shop.NORMAL.lastChange(now), listOf("Blade", "Kitsune"), listOf("Quake")),
                    Shop.MIRAGE to Board(Shop.MIRAGE.lastChange(now), listOf("Bomb", "Dough")),
                ),
            )
        }
        tap("Tentar de novo")
        waitFor("Visto agora mesmo")
        waitFor("Melhor de agora")
        compose.onNodeWithText("Melhor de agora").performClick()
        waitFor("Valor de troca")

        compose.onNodeWithContentDescription("Voltar").performClick()
        waitFor("Melhor de agora")
        scrollTo("Onde comprar")
        compose.onNodeWithContentDescription("Antes: Quake").assertExists()
        tap("Contador de tempo")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Kitsune, Blade"), timeoutMillis = 5_000)
        compose.waitUntilAtLeastOneExists(hasContentDescription("Dough, Bomb"), timeoutMillis = 5_000)
    }

    @Test
    fun `the history keeps what the shops sell and tells when a fruit was last there`() {
        val now = System.currentTimeMillis()
        app.stockPage = {
            stockPage(
                mapOf(
                    Shop.NORMAL to Board(Shop.NORMAL.lastChange(now), listOf("Blade", "Kitsune")),
                    Shop.MIRAGE to Board(Shop.MIRAGE.lastChange(now), listOf("Bomb", "Dough")),
                ),
            )
        }
        openShop()
        waitFor("Visto agora mesmo")
        tap("Quando veio? Busque uma fruta")
        waitFor("Histórico das lojas")
        // The keyboard is already open to type.
        compose.waitUntilAtLeastOneExists(hasSetTextAction() and isFocused(), timeoutMillis = 5_000)
        compose.onNode(hasSetTextAction()).performTextInput("dough")
        compose.waitUntilAtLeastOneExists(hasText("À venda até", substring = true), timeoutMillis = 5_000)
        waitUntilGone("Kitsune")
        tap("Miragem")
        waitFor("Veio 1 vez na Miragem")
        waitFor("Hoje")

        tap("Dough")
        waitFor("Na Miragem agora")
        waitFor("Chance de vir")
        compose.onNodeWithContentDescription("Quero essa fruta").performClick()
        waitFor("Dough entrou na lista de desejos. Quer um aviso quando chegar na loja?")
        assertTrue(mark("dough").wished)
        tap("Ver ficha da fruta")
        waitFor("Valor de troca")
        for (screen in listOf("Chance de vir", "Histórico das lojas", "Você quer essa!")) {
            compose.onNodeWithContentDescription("Voltar").performClick()
            waitFor(screen)
        }
        compose.onNodeWithContentDescription("Compartilhar a loja").performClick()
        compose.waitUntil(5_000) { opened() == Intent.ACTION_CHOOSER }
    }

    @Test
    fun `the beli of the user is remembered and tells what it buys`() {
        val now = System.currentTimeMillis()
        app.stockPage = { stockPage(mapOf(Shop.NORMAL to Board(Shop.NORMAL.lastChange(now), listOf("Blade", "Kitsune")))) }
        openShop()
        waitFor("Visto agora mesmo")
        scrollTo("Meu beli")
        tap("Meu beli")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Quanto beli você tem"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Quanto beli você tem").performTextInput("3")
        tap("Salvar")
        waitFor("Dá para comprar Blade. Faltam 5M para Kitsune.")
        assertEquals(3_000_000L, Wallet(app).beli.value)

        compose.activityRule.scenario.recreate()
        waitFor("Dá para comprar Blade. Faltam 5M para Kitsune.")
    }

    @Test
    fun `the shops stay in the notification bar and on the home screen`() {
        val now = System.currentTimeMillis()
        app.stockPage = { stockPage(Shop.entries.associateWith { Board(it.lastChange(now), listOf("Kitsune", "Light")) }) }
        ContextCompat.registerReceiver(app, BoardReceiver(), IntentFilter(), ContextCompat.RECEIVER_NOT_EXPORTED)
        openShop()
        scrollTo("Pôr a loja na tela inicial")
        tap("Loja fixa nas notificações")
        compose.waitUntil(5_000) { notifications.allNotifications.any { shadowOf(it).contentTitle == "À venda agora" } }
        compose.onNodeWithText("Loja fixa nas notificações").assertIsOn()

        notifications.allNotifications.first { !it.actions.isNullOrEmpty() }.actions.single().actionIntent.send()
        waitFor("the notification to go away") { notifications.size() == 0 }
        compose.waitForIdle()
        compose.onNodeWithText("Loja fixa nas notificações").assertIsOff()

        // This home screen does not take requests, so the user is told how to do it.
        tap("Pôr a loja na tela inicial")
        waitFor("Segure um espaço vazio da tela inicial, toque em Widgets e procure o Gerenciador de Contas.")
    }

    @Test
    fun `searching for a fruit tells which accounts have it`() {
        for (name in listOf("farm_01", "farm_02")) addAccount(name)
        val ids = runBlocking { app.repository.accounts.first() }.associate { it.name to it.id }
        runBlocking { app.repository.changeFruit(ids.getValue("farm_02"), "kitsune", 1) }

        compose.onNode(hasText("Buscar conta ou fruta")).performTextInput("kits")
        waitFor("Mítica  ·  1 guardada")
        waitUntilGone("farm_01")
        tap("farm_02")
        waitFor("Marcar como feito")
        compose.onNodeWithContentDescription("Voltar").performClick()

        compose.onNode(hasSetTextAction()).performTextReplacement("dough")
        waitFor("Nenhuma conta tem")
        tap("Dough")
        waitFor("Valor de troca")
        compose.onNodeWithContentDescription("Voltar").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("xyz")
        waitFor("Nenhuma conta ou fruta com “xyz”")
        compose.onNodeWithContentDescription("Limpar busca").performClick()
        waitFor("farm_01")
    }

    @Test
    fun `the calculator suggests what to give for a fruit`() {
        addAccount("farm_01")
        addAccount("farm_02")
        val ids = runBlocking { app.repository.accounts.first() }.associate { it.name to it.id }
        runBlocking {
            for ((fruit, value) in listOf("kitsune" to 200L, "dough" to 100L, "buddha" to 20L)) app.marks.setValues(fruit, value * 1_000_000, null)
            app.repository.changeFruit(ids.getValue("farm_01"), "buddha", 1)
            app.repository.changeFruit(ids.getValue("farm_02"), "dough", 2)
        }
        tap("Trocas")
        tap("Sugerir com minhas frutas")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Kitsune, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        tap("Ver sugestões")

        waitFor("Troca justa")
        waitFor("Faltam 180M")
        compose.onAllNodesWithText("Usar").onFirst().performClick()
        waitFor("Troca montada com as frutas de farm_02")
        waitFor("Os dois lados valem a mesma coisa.")
        compose.onAllNodesWithContentDescription("Dough").assertCountEquals(2)
        tap("Desfazer")
        waitFor("Agora coloque o que você dá.")
        tap("Sugerir com minhas frutas")
        waitFor("Troca justa") // Without asking for the fruit again.
    }

    @Test
    fun `the wish list and the notice of the shop go together`() {
        tap("Frutas")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Kitsune, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        waitFor("Valor de troca")
        compose.onNodeWithContentDescription("Quero essa fruta").performClick()
        waitFor("Kitsune entrou na lista de desejos. Quer um aviso quando chegar na loja?")
        captureScreenRoboImage("build/screens/72-desejo-aviso.png")
        tap("Quero o aviso")
        compose.waitUntil(5_000) { alarms.alarmsOf<ShopReceiver>().size == 2 }
        assertEquals(Shop.entries.associateWith { it.everyChange }, app.shop.chosen.value)

        compose.onNodeWithContentDescription("Voltar").performClick()
        openShop()
        scrollTo("Mudar a lista")
        waitFor("Kitsune")
        tap("Mudar a lista")
        compose.waitUntilAtLeastOneExists(hasContentDescription("Dough, Mítica"), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Dough, Mítica").performClick()
        compose.onNodeWithContentDescription("Kitsune, Mítica").performClick()
        compose.waitUntil(5_000) { runBlocking { app.marks.marks.first() }.wishedInShop().map { it.id } == listOf("dough") }
        tap("Concluir")
        tap("Dough")
        waitFor("Chance de vir")
    }

    /** What a tap on a notification or on the widget does while the app is open. */
    private fun openFromOutside(intent: (Context) -> Intent) = compose.activityRule.scenario.onActivity { activity ->
        InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity, intent(activity))
    }

    private fun openTimerFromOutside() = openFromOutside(MainActivity::openTimer)

    @Test
    fun `the notification of the shop leads to what it is selling`() {
        addAccount("farm_01")
        tap("farm_01")
        waitFor("Marcar como feito")
        openFromOutside(MainActivity::openShop)
        waitFor("Quando veio? Busque uma fruta")
        tap("Contas")
        waitFor("Minhas contas") // And not the account that was open before.
    }

    @Test
    fun `a notification and the tab that is already open go to the top`() {
        openShop()
        scrollTo("Pôr a loja na tela inicial")
        compose.onNodeWithText("Quando veio? Busque uma fruta").assertDoesNotExist()
        openFromOutside(MainActivity::openShop)
        waitFor("Quando veio? Busque uma fruta")

        scrollTo("Pôr a loja na tela inicial")
        tap("Loja")
        waitFor("Quando veio? Busque uma fruta")

        // The other tabs stay where they were, unless they are asked for again.
        tap("Frutas")
        waitFor("Buscar fruta")
        scrollTo("Rocket")
        tap("Loja")
        waitFor("Quando veio? Busque uma fruta")
        tap("Frutas")
        waitFor("Rocket")
        compose.onNodeWithText("Buscar fruta").assertDoesNotExist()
        tap("Frutas")
        waitFor("Buscar fruta")
    }

    @Test
    fun `the icon of the app leads straight to the search in the history`() {
        openFromOutside { Intent("com.gerenciadordecontas.OPEN_HISTORY").setClass(it, MainActivity::class.java) }
        waitFor("Histórico das lojas")
        compose.waitUntilAtLeastOneExists(hasSetTextAction() and isFocused(), timeoutMillis = 5_000)
        compose.onNodeWithContentDescription("Voltar").performClick()
        waitFor("Quando veio? Busque uma fruta")
    }

    @Test
    fun `a notification leads to the time counter, whatever was open`() {
        addAccount("farm_01")
        tap("farm_01")
        waitFor("Marcar como feito")
        openTimerFromOutside()
        waitFor("Miragem")
        tap("Contas")
        waitFor("Minhas contas") // And not the account that was open before.

        tap("Contador de tempo")
        tap("farm_01")
        waitFor("Marcar como feito")
        openTimerFromOutside()
        waitFor("Miragem")

        // What was being typed is still there.
        tap("Contas")
        tap("Adicionar conta")
        compose.onNode(hasText("Nome da conta") and hasSetTextAction()).performTextInput("farm_02")
        openTimerFromOutside()
        waitFor("Miragem")
        tap("Contas")
        waitFor("farm_02")
    }

    @Test
    fun `a name that is already taken is refused`() {
        addAccount("farm_01")
        tap("Adicionar conta")
        compose.onNode(hasText("Nome da conta") and hasSetTextAction()).performTextInput("FARM_01")
        tap("Salvar conta")
        waitFor("Você já tem uma conta com esse nome")
    }
}
