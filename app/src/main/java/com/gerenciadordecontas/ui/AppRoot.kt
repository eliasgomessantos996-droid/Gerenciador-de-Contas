package com.gerenciadordecontas.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.gerenciadordecontas.MainActivity
import com.gerenciadordecontas.R
import com.gerenciadordecontas.alarm.work
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.Cooldown
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Trade
import com.gerenciadordecontas.domain.byFruit
import com.gerenciadordecontas.domain.wishedInShop
import com.gerenciadordecontas.ui.Message.Next
import com.gerenciadordecontas.ui.accounts.AccountFormScreen
import com.gerenciadordecontas.ui.accounts.AccountScreen
import com.gerenciadordecontas.ui.accounts.AccountsScreen
import com.gerenciadordecontas.ui.components.LocalScreenTransition
import com.gerenciadordecontas.ui.components.LocalSharedTransition
import com.gerenciadordecontas.ui.components.rememberLast
import com.gerenciadordecontas.ui.components.rememberNow
import com.gerenciadordecontas.ui.fruits.AccountFruitsScreen
import com.gerenciadordecontas.ui.fruits.FruitScreen
import com.gerenciadordecontas.ui.fruits.FruitsScreen
import com.gerenciadordecontas.ui.fruits.RolledFruitScreen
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
import com.gerenciadordecontas.ui.shop.shareShops
import com.gerenciadordecontas.ui.spin.rememberGoSpin
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.timer.TimerScreen
import com.gerenciadordecontas.ui.timer.openNoticeSettings
import com.gerenciadordecontas.ui.timer.rememberNoticePermission
import com.gerenciadordecontas.ui.trade.SuggestionsScreen
import com.gerenciadordecontas.ui.trade.TradePickerScreen
import com.gerenciadordecontas.ui.trade.TradeSaver
import com.gerenciadordecontas.ui.trade.TradeScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object AccountsRoute

@Serializable
data object TimerRoute

/** What came out of the gacha, day by day. */
@Serializable
data object RollsRoute

/** Says which fruit came out of a roll that is not the last one of its account. */
@Serializable
data class RollFruitRoute(val rollId: Long)

/** What the shops of the game are selling. */
@Serializable
data object ShopRoute

@Serializable
data object TradeRoute

/** Chooses what goes on the user's side of the trade ([mine]) or on the other one, and maybe goes on to [suggest] what to give. */
@Serializable
data class TradePickerRoute(val mine: Boolean, val suggest: Boolean = false)

/** What the accounts could give for what is on the other side of the trade. */
@Serializable
data object SuggestionsRoute

@Serializable
data object FruitsRoute

/** What the shops have sold, starting from the records or from the search. */
@Serializable
data class HistoryRoute(val records: Boolean = false, val search: Boolean = false)

/** Every time that a fruit came to the shops. */
@Serializable
data class FruitHistoryRoute(val id: String)

/** What each Robux buys. */
@Serializable
data object RobuxRoute

/** Chooses the fruits to look for in the shops. */
@Serializable
data object WishListRoute

@Serializable
data object SettingsRoute

@Serializable
data class AccountRoute(val id: Long)

/** Creates an account when there is no [id]. */
@Serializable
data class AccountFormRoute(val id: Long? = null)

@Serializable
data class FruitRoute(val id: String)

@Serializable
data object ValuesRoute

/** [rolled]: the user is saying which fruit has just come out, so one choice is enough. */
@Serializable
data class FruitPickerRoute(val accountId: Long, val rolled: Boolean)

@Composable
fun AppRoot(viewModel: AppViewModel, requests: Flow<MainActivity.Place>) {
    val nav = rememberNavController()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val marks by viewModel.marks.collectAsStateWithLifecycle()
    val rolls by viewModel.rolls.collectAsStateWithLifecycle()
    val stock by viewModel.stock.collectAsStateWithLifecycle()
    val values by viewModel.values.collectAsStateWithLifecycle()
    val shopNotices by viewModel.shopNotices.collectAsStateWithLifecycle()
    val wishes = remember(marks) { marks.wishedInShop() }
    val presents by viewModel.presents.collectAsStateWithLifecycle()
    val now = rememberNow()
    val onSale by remember(stock.stocks) { derivedStateOf { stock.stocks?.current(now.value)?.byFruit().orEmpty() } }
    val spinning by viewModel.spinning.collectAsStateWithLifecycle()
    val askToNotify = rememberNoticePermission()
    val goSpin = rememberGoSpin(viewModel, accounts.orEmpty())
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current
    val current by nav.currentBackStackEntryAsState()
    val tab = current?.tab()
    val lastTab = rememberLast(tab) ?: Tab.ACCOUNTS
    // They are here, and not in the screens, because the dock and the notifications can ask for the top of a tab.
    val lists = Tab.entries.associateWith { rememberLazyListState() }
    val fruitGrid = rememberLazyGridState()
    var trade by rememberSaveable(stateSaver = TradeSaver) { mutableStateOf(Trade()) }
    val available by remember { derivedStateOf { accounts.orEmpty().count { Cooldown.isReady(it.readyAt, now.value) } } }

    // Almost every screen shows what something is worth.
    WhileVisible { viewModel.followValues() }
    LaunchedEffect(requests) {
        requests.collect { place ->
            val asked = if (place == MainActivity.Place.TIMER) Tab.TIMER else Tab.SHOP
            nav.closeScreens()
            nav.openTab(asked)
            if (place == MainActivity.Place.HISTORY) nav.navigate(HistoryRoute(search = true))
            launch { lists.getValue(asked).scrollToItem(0) } // What the user came to see is at the top.
        }
    }
    LaunchedEffect(viewModel) {
        // "Latest": a new message takes the place of the one on screen instead of waiting for it.
        viewModel.messages.collectLatest { message ->
            val result = snackbar.showSnackbar(
                MessageVisuals(
                    message = message.text(resources),
                    actionLabel = message.undo?.let { resources.getString(R.string.undo) },
                    next = when (val next = message.next) {
                        is Next.WhichFruit -> MessageVisuals.Next(resources.getString(R.string.which_fruit), R.drawable.ic_fruit_fill) {
                            nav.navigate(FruitPickerRoute(next.account.id, rolled = true))
                        }
                        is Next.ThrewAway -> MessageVisuals.Next(resources.getString(R.string.threw_away), R.drawable.ic_delete, next.confirm)
                        is Next.ShopNotice -> MessageVisuals.Next(resources.getString(R.string.wish_turn_on), R.drawable.ic_notifications) {
                            next.turnOn()
                            askToNotify()
                        }
                        Next.TurnOnNotices -> MessageVisuals.Next(resources.getString(R.string.turn_on), R.drawable.ic_notifications) {
                            context.openNoticeSettings()
                        }
                        null -> null
                    },
                ),
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Palette.Deep, 0.4f to Palette.Abyss)),
    ) {
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransition provides this) {
                NavHost(
                    navController = nav,
                    startDestination = AccountsRoute,
                    enterTransition = { enter() },
                    exitTransition = { exit() },
                    popEnterTransition = { fadeIn(tween(240)) },
                    popExitTransition = { fadeOut(tween(180)) + slideOutVertically(tween(240)) { it / 14 } },
                ) {
                    screen<AccountsRoute> {
                        AccountsScreen(
                            accounts = accounts,
                            marks = marks,
                            onSale = onSale,
                            now = now,
                            onOpen = { nav.navigate(AccountRoute(it.id)) },
                            onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                            onAdd = { nav.navigate(AccountFormRoute()) },
                            onOpenValues = { nav.navigate(ValuesRoute) },
                            onSettings = { nav.navigate(SettingsRoute) },
                            list = lists.getValue(Tab.ACCOUNTS),
                        )
                    }
                    screen<TimerRoute> {
                        WhileVisible { viewModel.followStock() }
                        TimerScreen(
                            accounts = accounts,
                            rolls = rolls,
                            now = now,
                            stock = stock,
                            wishes = wishes,
                            expectsShopNotice = shopNotices.values.any { it.isNotEmpty() },
                            onOpenShop = { nav.openTab(Tab.SHOP) },
                            presents = presents,
                            onChoosePresents = {
                                viewModel.choosePresents(it)
                                if (it.slots.isNotEmpty()) askToNotify()
                            },
                            spinning = spinning,
                            onSpin = goSpin,
                            onStopSpin = viewModel::stopSpin,
                            onDone = {
                                viewModel.markRolled(it)
                                askToNotify()
                            },
                            onRegisterFruit = { nav.navigate(FruitPickerRoute(it.id, rolled = true)) },
                            onOpen = { nav.navigate(AccountRoute(it.id)) },
                            onOpenRolls = { nav.navigate(RollsRoute) },
                            onAdd = { nav.navigate(AccountFormRoute()) },
                            list = lists.getValue(Tab.TIMER),
                        )
                    }
                    screen<RollsRoute> { entry ->
                        RollsScreen(
                            rolls = rolls.orEmpty(),
                            accounts = accounts.orEmpty(),
                            marks = marks,
                            now = now,
                            onChoose = { nav.navigate(RollFruitRoute(it.id)) },
                            onKept = viewModel::setFruit,
                            onDelete = viewModel::delete,
                            onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                            onBack = { nav.leave(entry) },
                        )
                    }
                    screen<RollFruitRoute> { entry ->
                        val id = entry.toRoute<RollFruitRoute>().rollId
                        val roll = rememberLast(rolls?.firstOrNull { it.id == id })
                        if (roll != null) {
                            RolledFruitScreen(
                                account = accounts?.firstOrNull { it.id == roll.accountId },
                                roll = roll,
                                marks = marks,
                                onAnswer = { fruit, kept ->
                                    viewModel.setFruit(roll, fruit, kept)
                                    nav.leave(entry)
                                },
                                onClose = { nav.leave(entry) },
                            )
                        }
                    }
                    screen<TradeRoute> {
                        TradeScreen(
                            trade = trade,
                            marks = marks,
                            tableReadAt = values.table.readAt,
                            now = now,
                            onChange = { trade = it },
                            onClear = {
                                val before = trade
                                trade = Trade()
                                viewModel.say(undo = { trade = before }) { it.getString(R.string.trade_cleared) }
                            },
                            onAdd = { nav.navigate(TradePickerRoute(mine = it == Trade.Side.MINE)) },
                            onValues = viewModel::setValues,
                            onOpenValues = { nav.navigate(ValuesRoute) },
                            onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                            onSuggest = {
                                nav.navigate(if (trade.theirs.isEmpty()) TradePickerRoute(mine = false, suggest = true) else SuggestionsRoute)
                            }.takeIf { accounts.orEmpty().any { it.fruits.isNotEmpty() } },
                            list = lists.getValue(Tab.TRADE),
                        )
                    }
                    screen<TradePickerRoute> { entry ->
                        val route = entry.toRoute<TradePickerRoute>()
                        TradePickerScreen(
                            side = if (route.mine) Trade.Side.MINE else Trade.Side.THEIRS,
                            trade = trade,
                            marks = marks,
                            owned = remember(accounts) { accounts.orEmpty().fruitIds() },
                            onChange = { trade = it },
                            onClose = {
                                val goOn = route.suggest && trade.theirs.isNotEmpty() && nav.isOn(entry)
                                nav.leave(entry)
                                if (goOn) nav.navigate(SuggestionsRoute)
                            },
                            action = stringResource(if (route.suggest) R.string.suggestions_see else R.string.ready),
                        )
                    }
                    screen<SuggestionsRoute> { entry ->
                        SuggestionsScreen(
                            theirs = trade.theirs,
                            accounts = accounts.orEmpty(),
                            marks = marks,
                            onUse = { suggestion ->
                                val before = trade
                                trade = trade.copy(mine = suggestion.items)
                                nav.leave(entry)
                                viewModel.say(undo = { trade = before }) { it.getString(R.string.suggestions_used, suggestion.account.name) }
                            },
                            onBack = { nav.leave(entry) },
                        )
                    }
                    screen<ShopRoute> {
                        WhileVisible { viewModel.followStock() }
                        val past by viewModel.shopPast.collectAsStateWithLifecycle()
                        val options by viewModel.shopNoticeOptions.collectAsStateWithLifecycle()
                        val beli by viewModel.beli.collectAsStateWithLifecycle()
                        ShopScreen(
                            now = now,
                            stock = stock,
                            past = past,
                            marks = marks,
                            accounts = accounts.orEmpty(),
                            notices = shopNotices,
                            onChooseNotices = { shop, changes ->
                                viewModel.chooseShopNotices(shop, changes)
                                if (changes.isNotEmpty()) askToNotify()
                            },
                            options = options,
                            onChooseOptions = {
                                viewModel.chooseShopNoticeOptions(it)
                                if (it.lastCall || it.pinned) askToNotify()
                            },
                            beli = beli,
                            onBeli = viewModel::setBeli,
                            links = remember(nav) {
                                ShopLinks(
                                    onFruit = { nav.navigate(FruitRoute(it.id)) },
                                    onPast = { nav.navigate(FruitHistoryRoute(it.id)) },
                                    onSearch = { nav.navigate(HistoryRoute(search = true)) },
                                    onHistory = { nav.navigate(HistoryRoute()) },
                                    onRecords = { nav.navigate(HistoryRoute(records = true)) },
                                    onRobux = { nav.navigate(RobuxRoute) },
                                    onWishes = { nav.navigate(WishListRoute) },
                                )
                            },
                            onRefresh = viewModel::refreshStock,
                            onShare = { scope.launch { context.shareShops(stock.stocks?.current(now.value).orEmpty()) } },
                            onAddWidget = rememberWidgetRequest(viewModel, viewModel::addShopWidget),
                            list = lists.getValue(Tab.SHOP),
                        )
                    }
                    screen<HistoryRoute> { entry ->
                        val route = entry.toRoute<HistoryRoute>()
                        val past by viewModel.shopPast.collectAsStateWithLifecycle()
                        HistoryScreen(
                            past = past,
                            now = now,
                            wishes = wishes,
                            start = if (route.records) HistoryView.RECORDS else HistoryView.LAST,
                            opensKeyboard = route.search,
                            onOpenFruit = { nav.navigate(FruitHistoryRoute(it.id)) },
                            onBack = { nav.leave(entry) },
                        )
                    }
                    screen<FruitHistoryRoute> { entry ->
                        val fruit = FruitCatalog.find(entry.toRoute<FruitHistoryRoute>().id)
                        val past by viewModel.shopPast.collectAsStateWithLifecycle()
                        if (fruit != null) {
                            FruitHistoryScreen(
                                fruit = fruit,
                                wished = marks[fruit.id]?.wished == true,
                                past = past,
                                now = now,
                                onWish = {
                                    viewModel.setWished(fruit, it)
                                    if (it) viewModel.sayWished(fruit)
                                },
                                onOpenFruit = { nav.navigate(FruitRoute(fruit.id)) },
                                onOpenOther = { nav.navigate(FruitHistoryRoute(it.id)) },
                                onBack = { nav.leave(entry) },
                            )
                        }
                    }
                    screen<RobuxRoute> { entry ->
                        RobuxScreen(
                            marks = marks,
                            tableReadAt = values.table.readAt,
                            now = now,
                            onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                            onBack = { nav.leave(entry) },
                        )
                    }
                    screen<FruitsRoute> {
                        WhileVisible { viewModel.followStock() }
                        FruitsScreen(
                            accounts = accounts.orEmpty(),
                            marks = marks,
                            onSale = onSale,
                            onOpen = { nav.navigate(FruitRoute(it.id)) },
                            onOpenValues = { nav.navigate(ValuesRoute) },
                            grid = fruitGrid,
                        )
                    }
                    screen<WishListRoute> { entry ->
                        WishListScreen(
                            marks = marks,
                            owned = remember(accounts) { accounts.orEmpty().fruitIds() },
                            onWish = viewModel::setWished,
                            onClose = { nav.leave(entry) },
                        )
                    }
                    screen<SettingsRoute> { entry ->
                        SettingsScreen(viewModel, hasAccounts = !accounts.isNullOrEmpty(), onBack = { nav.leave(entry) })
                    }
                    screen<AccountRoute> { entry ->
                        val id = entry.toRoute<AccountRoute>().id
                        // Remembered so that the screen does not go blank while it closes after a deletion.
                        val account = rememberLast(accounts?.firstOrNull { it.id == id })
                        if (account != null) {
                            AccountScreen(
                                account = account,
                                marks = marks,
                                now = now,
                                readPassword = { viewModel.password(id) },
                                onBack = { nav.leave(entry) },
                                onEdit = { nav.navigate(AccountFormRoute(id)) },
                                onDelete = {
                                    viewModel.delete(account)
                                    nav.leave(entry)
                                },
                                isSpinning = spinning == id,
                                onSpin = { goSpin(account) },
                                onStopSpin = { viewModel.stopSpin(account) },
                                onDone = {
                                    viewModel.markRolled(account)
                                    askToNotify()
                                },
                                onSetRemaining = { viewModel.setRemaining(account, it) },
                                onRegisterFruit = { nav.navigate(FruitPickerRoute(id, rolled = true)) },
                                onAddFruits = { nav.navigate(FruitPickerRoute(id, rolled = false)) },
                                onChangeFruit = { fruit, delta -> viewModel.changeFruit(id, fruit, delta) },
                                onValues = viewModel::setValues,
                                onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                            )
                        }
                    }
                    screen<AccountFormRoute> { entry ->
                        val id = entry.toRoute<AccountFormRoute>().id
                        val loaded = accounts
                        val account = rememberLast(loaded?.firstOrNull { it.id == id })
                        if (loaded != null && (id == null || account != null)) {
                            AccountFormScreen(
                                account = account,
                                nextColor = loaded.size,
                                readPassword = viewModel::password,
                                save = viewModel::save,
                                onClose = { nav.leave(entry) },
                            )
                        }
                    }
                    screen<FruitRoute> { entry ->
                        val fruit = FruitCatalog.find(entry.toRoute<FruitRoute>().id)
                        val stats by viewModel.rollStats.collectAsStateWithLifecycle()
                        val past by viewModel.shopPast.collectAsStateWithLifecycle()
                        if (fruit != null) {
                            FruitScreen(
                                fruit = fruit,
                                mark = marks[fruit.id] ?: FruitMark(),
                                tableReadAt = values.table.readAt,
                                accounts = accounts.orEmpty(),
                                stats = stats,
                                past = past,
                                now = now,
                                onBack = { nav.leave(entry) },
                                onWish = {
                                    viewModel.setWished(fruit, it)
                                    if (it) viewModel.sayWished(fruit)
                                },
                                onValues = { value, permanent -> viewModel.setValues(fruit, value, permanent) },
                                onOpenPast = { nav.navigate(FruitHistoryRoute(fruit.id)) },
                                onOpenFruit = { nav.navigate(FruitRoute(it.id)) },
                                onOpenAccount = { nav.navigate(AccountRoute(it.id)) },
                            )
                        }
                    }
                    screen<ValuesRoute> { entry ->
                        ValuesScreen(
                            marks = marks,
                            values = values,
                            now = now,
                            onValues = viewModel::setValues,
                            onRefresh = viewModel::refreshValues,
                            onBack = { nav.leave(entry) },
                        )
                    }
                    screen<FruitPickerRoute> { entry ->
                        val route = entry.toRoute<FruitPickerRoute>()
                        val account = rememberLast(accounts?.firstOrNull { it.id == route.accountId })
                        if (account != null) {
                            if (route.rolled) {
                                RolledFruitScreen(
                                    account = account,
                                    roll = account.lastRoll,
                                    marks = marks,
                                    onAnswer = { fruit, kept ->
                                        viewModel.registerFruit(account, fruit, kept)
                                        nav.leave(entry)
                                    },
                                    onClose = { nav.leave(entry) },
                                )
                            } else {
                                AccountFruitsScreen(
                                    account = account,
                                    marks = marks,
                                    onChange = { fruit, delta -> viewModel.changeFruit(account.id, fruit, delta) },
                                    onClose = { nav.leave(entry) },
                                )
                            }
                        }
                    }
                }
            }
        }

        SystemBarShades()

        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(bottom = if (tab == null) 12.dp else DockHeight + 12.dp),
        ) { AppSnackbar(it) }

        AnimatedVisibility(
            visible = tab != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(300, easing = EaseOutCubic)) { it } + fadeIn(),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(),
        ) {
            Dock(
                selected = lastTab,
                available = available,
                onSelect = {
                    when {
                        it != tab -> nav.openTab(it)
                        it == Tab.FRUITS -> scope.launch { fruitGrid.animateScrollToItem(0) }
                        else -> scope.launch { lists.getValue(it).animateScrollToItem(0) }
                    }
                },
            )
        }
    }
}

/** Does the [work] for as long as the screen is visible. */
@Composable
private fun WhileVisible(work: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { work() } }
}

private fun List<Account>.fruitIds(): Set<String> = flatMap { it.fruits }.mapTo(mutableSetOf()) { it.fruit.id }

private inline fun <reified T : Any> NavGraphBuilder.screen(
    crossinline content: @Composable (NavBackStackEntry) -> Unit,
) = composable<T> { entry ->
    CompositionLocalProvider(LocalScreenTransition provides this) { content(entry) }
}

private fun NavBackStackEntry.tab(): Tab? = Tab.entries.firstOrNull { destination.hasRoute(it.route::class) }

/** Tabs slide towards the side they are on; anything else rises over the current screen. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.enter(): EnterTransition {
    val from = initialState.tab()
    val to = targetState.tab()
    if (from != null && to != null) {
        val side = if (to > from) 1 else -1
        return slideInHorizontally(tween(320, easing = EaseOutCubic)) { it / 7 * side } + fadeIn(tween(240, delayMillis = 40))
    }
    return fadeIn(tween(260, delayMillis = 40)) + slideInVertically(tween(320, easing = EaseOutCubic)) { it / 14 }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exit(): ExitTransition {
    val from = initialState.tab()
    val to = targetState.tab()
    if (from != null && to != null) {
        val side = if (to > from) -1 else 1
        return slideOutHorizontally(tween(220)) { it / 10 * side } + fadeOut(tween(120))
    }
    return fadeOut(tween(200))
}

private fun NavHostController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Goes back to the tab under the open screens, or to a form, so that what was typed in it is not lost. */
private fun NavHostController.closeScreens() {
    while (currentBackStackEntry?.let { it.tab() != null || it.destination.hasRoute<AccountFormRoute>() } == false) popBackStack()
}

/** Goes back only if [screen] is still on top, so that two quick taps do not close two screens. */
private fun NavHostController.leave(screen: NavBackStackEntry) {
    if (isOn(screen)) popBackStack()
}

private fun NavHostController.isOn(screen: NavBackStackEntry): Boolean = currentBackStackEntry?.id == screen.id
