package com.hisabnest.app.ui

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.emeraldAura
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.AdaptiveContent
import com.hisabnest.app.ui.common.Motion
import com.hisabnest.app.ui.common.adaptiveContentWidth
import com.hisabnest.app.ui.common.adaptiveSheetSize
import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.rememberReducedMotion

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.navigation.toRoute
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hisabnest.app.R
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.ui.budgets.BudgetDetailScreen
import com.hisabnest.app.ui.budgets.BudgetEditScreen
import com.hisabnest.app.ui.budgets.BudgetsScreen
import com.hisabnest.app.ui.budgets.ClosedBudgetsScreen
import com.hisabnest.app.ui.budgets.SmartBudgetScreen
import com.hisabnest.app.ui.categories.CategoriesScreen
import com.hisabnest.app.ui.history.HistoryScreen
import com.hisabnest.app.ui.home.HomeScreen
import com.hisabnest.app.ui.manage.TemplatesScreen
import com.hisabnest.app.ui.manage.TrashScreen
import com.hisabnest.app.ui.record.RecordDetailScreen
import com.hisabnest.app.ui.record.RecordEditScreen
import com.hisabnest.app.ui.settings.SettingsScreen
import com.hisabnest.app.ui.account.AccountScreen
import com.hisabnest.app.ui.ai.AdvisorScreen
import com.hisabnest.app.ui.ai.AiHubScreen
import com.hisabnest.app.ui.ai.AiReportScreen
import com.hisabnest.app.ui.ai.AiSettingsScreen
import com.hisabnest.app.ui.ai.ReceiptScanScreen
import com.hisabnest.app.ui.ai.TextParserScreen
import com.hisabnest.app.ui.account.AccountViewModel
import com.hisabnest.app.ui.dps.DpsCreateScreen
import com.hisabnest.app.ui.dps.DpsDetailScreen
import com.hisabnest.app.ui.dps.DpsListScreen
import com.hisabnest.app.ui.goals.GoalDetailScreen
import com.hisabnest.app.ui.goals.GoalEditScreen
import com.hisabnest.app.ui.goals.GoalsScreen
import com.hisabnest.app.ui.goals.VaultScreen
import com.hisabnest.app.ui.notifications.NotificationCenterScreen
import com.hisabnest.app.ui.regulars.BillDetailScreen
import com.hisabnest.app.ui.regulars.BillEditScreen
import com.hisabnest.app.ui.regulars.PlannedEditScreen
import com.hisabnest.app.ui.calculators.CalculatorsScreen
import com.hisabnest.app.ui.dataport.BackupScreen
import com.hisabnest.app.ui.dataport.DataPortViewModel
import com.hisabnest.app.ui.dataport.ExportScreen
import com.hisabnest.app.ui.dataport.ImportScreen
import com.hisabnest.app.ui.cards.CardDetailScreen
import com.hisabnest.app.ui.cards.CardEditScreen
import com.hisabnest.app.ui.cards.CardsScreen
import com.hisabnest.app.ui.emi.EmiCreateScreen
import com.hisabnest.app.ui.emi.EmiDetailScreen
import com.hisabnest.app.ui.emi.EmiScreen
import com.hisabnest.app.ui.loans.LoanDetailScreen
import com.hisabnest.app.ui.loans.LoanEditScreen
import com.hisabnest.app.ui.loans.LoanPaymentScreen
import com.hisabnest.app.ui.loans.LoanWizardScreen
import com.hisabnest.app.ui.loans.LoansScreen
import com.hisabnest.app.ui.regulars.RegularsScreen
import com.hisabnest.app.ui.stats.StatsScreen
import com.hisabnest.app.ui.life.ConsumableSettingsScreen
import com.hisabnest.app.ui.life.ConsumablesScreen
import com.hisabnest.app.ui.life.ContactsScreen
import com.hisabnest.app.ui.life.InvestmentAccountScreen
import com.hisabnest.app.ui.life.InvestmentsScreen
import com.hisabnest.app.ui.life.InvoiceDetailScreen
import com.hisabnest.app.ui.life.InvoiceEditScreen
import com.hisabnest.app.ui.life.InvoicesScreen
import com.hisabnest.app.ui.life.LabelsScreen
import com.hisabnest.app.ui.life.LoyaltyCardsScreen
import com.hisabnest.app.ui.life.LoyaltyScanScreen
import com.hisabnest.app.ui.life.OrderEditScreen
import com.hisabnest.app.ui.life.PlacesScreen
import com.hisabnest.app.ui.life.ReceiptsScreen
import com.hisabnest.app.ui.life.ShoppingListScreen
import com.hisabnest.app.ui.life.ShoppingListsScreen
import com.hisabnest.app.ui.life.WarrantyScreen
import com.hisabnest.app.ui.wallets.WalletDetailScreen
import com.hisabnest.app.ui.wallets.WalletEditScreen
import com.hisabnest.app.ui.wallets.WalletsScreen
import com.hisabnest.app.ui.automation.AutomationHubScreen
import com.hisabnest.app.ui.automation.BankSyncScreen
import com.hisabnest.app.ui.automation.GroupDetailScreen
import com.hisabnest.app.ui.automation.GroupsScreen
import com.hisabnest.app.ui.automation.MagicRulesScreen
import com.hisabnest.app.ui.automation.PayTrackScreen
import com.hisabnest.app.domain.LockTimeoutPolicy
import com.hisabnest.app.domain.OnboardingPolicy
import com.hisabnest.app.ui.onboarding.OnboardingScreen
import com.hisabnest.app.ui.security.LockScreen
import com.hisabnest.app.widgets.WidgetUpdater
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private enum class Tab(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector
) {
    Home(HomeRoute, R.string.tab_home, Icons.Filled.Home),
    History(HistoryRoute, R.string.tab_history, Icons.Filled.List),
    Regulars(RegularsRoute, R.string.tab_regulars, Icons.Filled.DateRange),
    Stats(StatsRoute, R.string.tab_stats, Icons.Filled.BarChart)
}

/**
 * ONE page system for the whole app (clean-up 2026-12-22,
 * user video: ghost overlap + page jumping + black bars):
 *
 * 1. Every destination paints its OWN opaque background + aura
 *    full-window (see screen() below), identical on every
 *    page. A page swap therefore cannot show the previous
 *    page through it -- not even for the one frame NavHost
 *    keeps both destinations composed, and not on rapid taps.
 *    The old design (transparent pages over one static aura
 *    behind the NavHost) is exactly what ghosted: two titles
 *    and cards overlapped mid-switch.
 * 2. No enter/exit animation anywhere in navigation: the new
 *    page replaces the old instantly, the same clean replace
 *    Settings group pages use. No fade, no slide, no scale
 *    stacked from different places.
 * 3. No Scaffold. Its padding changed with the bottom bar
 *    (tab page bottom inset 0, inner page nav inset, bar
 *    height in between), so the NavHost resized and the page
 *    jumped on every tab/inner switch. Now the NavHost is
 *    always full-window, every destination insets its content
 *    by the same status/navigation bars, and the pill +
 *    snackbar are plain overlays that never resize the page.
 * 4. The opaque page background runs under the transparent
 *    status/navigation bars (MainActivity owns the bar style,
 *    one place), so top and bottom are the page colour, not
 *    black bars.
 */
/**
 * The one opaque background + soft aura layer. Previously the
 * theme painted this full-screen radial gradient AND every
 * destination painted it again on top: two full-screen gradient
 * fills per frame (three during a transition). Now only this
 * layer exists. drawWithCache builds the gradient shader once
 * per size/colour instead of on every draw.
 */
@Composable
private fun AuraBackground(
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .emeraldAura(),
        contentAlignment = contentAlignment
    ) {
        // Gate/lock/onboarding get the same soft frost
        // behind the navigation buttons as the main shell.
        // Drawn under the content here (unlike the main
        // shell, where it fades scrolling page content
        // under the pill) so bottom buttons like
        // onboarding Next stay crisp on top of the frost.
        NavigationSoftScrim()
        content()
    }
}

/**
 * Soft frost strip behind the system navigation buttons
 * (user 2026-12-22: "transparent kore soft blur add kore
 * dao" -- a solid black background showed behind the
 * buttons). The bars themselves are transparent
 * (MainActivity), but the page background at the very
 * bottom is near-black in dark theme and the aura glow
 * sits at the top, so the button area read as a black
 * band. True backdrop blur of the system bar area is not
 * available to the app without a blur library (size +
 * per-frame cost on low-end phones; the window blur-behind
 * flag blurs what is behind the app window, not the app's
 * own content), so this is the closest soft equivalent.
 * User 2026-12-22 asked for the YouTube look: a tall,
 * strong frosted fade -- content scrolling under the
 * bottom bar and the navigation buttons melts away
 * gradually instead of staying sharp or cutting off,
 * and the button area itself is a near-solid frost so
 * the system buttons stay readable. So the gradient now
 * runs well above the navigation inset (past the pill)
 * with layered stops that build up slowly, then reach
 * a strong, background-tinted frost at the very bottom.
 * The frost colour is the page background with a hint
 * of primary, so dark, light and custom colour all
 * match the page and the buttons keep their contrast.
 * One static gradient fill, no per-frame work, and no
 * pointer input, so it never blocks touches. (Blurring
 * the scrim itself would only soften the gradient, not
 * the content under it, so no blur modifier is used.)
 * The status bar needs no strip: the aura already runs
 * under it as one continuous colour (audited 2026-12-22).
 */
@Composable
private fun BoxScope.NavigationSoftScrim() {
    val colors = MaterialTheme.colorScheme
    val navInset = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val frost = remember(colors) {
        lerp(colors.background, colors.primary, 0.12f)
    }
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(navInset + 76.dp)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.30f to frost.copy(alpha = 0.16f),
                    0.55f to frost.copy(alpha = 0.42f),
                    0.75f to frost.copy(alpha = 0.74f),
                    0.90f to frost.copy(alpha = 0.92f),
                    1f to frost.copy(alpha = 0.97f)
                )
            )
    )
}

/** Shared pill shape: allocating it per tab item per
 * recomposition was pointless churn. */
private val PillShape = RoundedCornerShape(999.dp)

private val TabRouteNames = listOf(
    "HomeRoute", "HistoryRoute", "RegularsRoute", "StatsRoute"
)

private inline fun <reified T : Any> NavGraphBuilder.screen(
    noinline content: @Composable (NavBackStackEntry) -> Unit
) {
    composable<T> { entry ->
        // Opaque page: background + aura full-window, the same
        // on every destination, so a page change can
        // never ghost the previous page (see the page-system
        // note above AuraBackground). Content is inset by the
        // status/navigation bars here, uniformly for tab and
        // inner pages, so geometry never jumps between pages;
        // the background itself runs under both bars.
        val colors = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .emeraldAura()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                AdaptiveContent { content(entry) }
            }
        }
    }
}

@Composable
fun AppShell(
    viewModel: MainViewModel,
    settings: AppSettings,
    deepLink: String? = null,
    onDeepLinkHandled: () -> Unit = {},
    // True while the keyboard is open; read in MainActivity
    // above its consumeWindowInsets(WindowInsets.ime).
    imeVisible: Boolean = false
) {
    val financeViewModel: FinanceViewModel = viewModel()
    val dataPortViewModel: DataPortViewModel = viewModel()
    val navController = rememberNavController()
    val databaseReady by viewModel.databaseReady.collectAsStateWithLifecycle()
    val selectedTabState = rememberSaveable { mutableStateOf(Tab.Home) }
    var selectedTab by selectedTabState
    // Hoisted tab list states: tapping the already-selected bottom
    // tab smooth-scrolls that page back to the top (like MHUSIQ).
    val homeListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val regularsListState = rememberLazyListState()
    val statsListState = rememberLazyListState()
    val showFabSheetState = rememberSaveable { mutableStateOf(false) }
    var showFabSheet by showFabSheetState
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val recordDeletedMessage = stringResource(R.string.record_deleted)
    val recordDeletedPermanentMessage =
        stringResource(R.string.record_deleted_permanent)
    val undoLabel = stringResource(R.string.undo)

    val currentEntryState = navController.currentBackStackEntryAsState()
    // Derived: AppShell only recomposes when tab-ness actually
    // flips, not on every back-stack entry change.
    val showBottomBar by remember(navController) {
        derivedStateOf {
            val route =
                currentEntryState.value?.destination?.route.orEmpty()
            TabRouteNames.any { route.endsWith(it) }
        }
    }

    // ---- M7 gate: settings/wallets must load before deciding ----
    val context = LocalContext.current
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val walletsLoaded by financeViewModel.walletsLoaded
        .collectAsStateWithLifecycle()
    // Only the count is needed at shell level (onboarding gate).
    // Collecting the whole list here recomposed the entire shell
    // (NavHost, bottom bar, every destination lambda) on every
    // balance change; the one screen that needs the list
    // (Settings) collects it inside its own destination.
    val walletCount by remember(financeViewModel) {
        financeViewModel.wallets
            .map { it.size }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = 0)
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val pinLockoutUntil by viewModel.pinLockoutUntil
        .collectAsStateWithLifecycle()

    var locked by rememberSaveable { mutableStateOf(false) }
    var lockInitialized by rememberSaveable { mutableStateOf(false) }
    var backgroundedAt by rememberSaveable { mutableStateOf(0L) }
    // null = not decided yet; latched so creating the first wallet
    // during onboarding does not dismiss onboarding mid-flow.
    var onboardingActive by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }

    LaunchedEffect(settingsLoaded, settings.appLockEnabled, hasPin) {
        if (settingsLoaded && !lockInitialized) {
            locked = settings.appLockEnabled && hasPin
            lockInitialized = true
        }
        if (settingsLoaded && !(settings.appLockEnabled && hasPin)) {
            locked = false
        }
    }
    LaunchedEffect(
        settingsLoaded, walletsLoaded, settings.onboardingDone, walletCount
    ) {
        if (settingsLoaded && walletsLoaded) {
            val shouldShow = OnboardingPolicy.shouldShowOnboarding(
                onboardingDone = settings.onboardingDone,
                walletCount = walletCount
            )
            when {
                onboardingActive == null -> onboardingActive = shouldShow
                // After a reset the wallet list may empty a moment
                // after the callback; onboarding must still appear.
                // (Never true->false here, so creating the first
                // wallet mid-onboarding cannot dismiss it.)
                onboardingActive == false && shouldShow ->
                    onboardingActive = true
            }
        }
    }

    val currentSettings by rememberUpdatedState(settings)
    val currentHasPin by rememberUpdatedState(hasPin)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    backgroundedAt = System.currentTimeMillis()
                    if (currentSettings.lockTimeoutSeconds <= 0 &&
                        currentSettings.appLockEnabled && currentHasPin
                    ) {
                        locked = true
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (LockTimeoutPolicy.shouldLock(
                            lockEnabled = currentSettings.appLockEnabled,
                            hasPin = currentHasPin,
                            backgroundedAt = backgroundedAt,
                            now = System.currentTimeMillis(),
                            timeoutSeconds =
                                currentSettings.lockTimeoutSeconds
                        )
                    ) {
                        locked = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Widgets follow balance/settings changes (kit 5.20).
    // Collected inside the effect so wallet emissions update the
    // widget without recomposing the shell.
    LaunchedEffect(
        walletsLoaded, settings.hideBalance, settings.widgetShowBalance,
        settings.widgetWalletId, settings.widgetTheme,
        settings.mainCurrency
    ) {
        if (!walletsLoaded) return@LaunchedEffect
        financeViewModel.wallets.collect {
            WidgetUpdater.updateAll(context)
        }
    }

    var lastMessageAt by remember { mutableStateOf(0L) }
    var lastMessageText by remember { mutableStateOf("") }
    fun showMessage(message: String) {
        // Dedupe: same message fired twice in a row (e.g. voice
        // error + toast path) shows once, never stacked/queued.
        val now = System.currentTimeMillis()
        if (message == lastMessageText && now - lastMessageAt < 2500) {
            return
        }
        lastMessageText = message
        lastMessageAt = now
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Double-back to exit (user 2026-12-24, like WiStream):
    // only on the four root tabs. First back shows a short
    // snackbar, a second back within 2 seconds exits. Inner
    // pages keep normal back (pop), and dialogs/sheets handle
    // their own back before this (they register later), as
    // does History selection/search. Leaving a root tab
    // resets the timer so a stale first press cannot exit.
    var lastRootBackAt by remember { mutableStateOf(0L) }
    val pressBackAgainMessage =
        stringResource(R.string.press_back_again_to_exit)
    LaunchedEffect(showBottomBar) {
        if (!showBottomBar) lastRootBackAt = 0L
    }
    BackHandler(enabled = showBottomBar && !showFabSheet) {
        val now = System.currentTimeMillis()
        if (now - lastRootBackAt <= 2_000L) {
            (context as? Activity)?.finish()
        } else {
            lastRootBackAt = now
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = pressBackAgainMessage,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }


    fun openDeepLink(link: String) {
        when (link) {
            "regulars" -> {
                selectedTab = Tab.Regulars
                navController.navigate(RegularsRoute) {
                    launchSingleTop = true
                    restoreState = true
                    popUpTo(navController.graph.startDestinationId) {
                        saveState = true
                    }
                }
            }
            "goals" -> navController.navigate(GoalsRoute)
            "loans" -> navController.navigate(LoansRoute)
            "emi" -> navController.navigate(EmiRoute)
            "cards" -> navController.navigate(CardsRoute)
            "dps" -> navController.navigate(DpsListRoute)
            "budgets" -> navController.navigate(BudgetsRoute)
            "notifications" -> navController.navigate(NotificationsRoute)
            "backup" -> navController.navigate(BackupRoute)
            "account" -> navController.navigate(AccountRoute)
            "ai" -> navController.navigate(AiAdvisorRoute)
            "ai_advisor" -> navController.navigate(AiAdvisorRoute)
            "paytrack" -> navController.navigate(PayTrackRoute)
            "warranty" -> navController.navigate(WarrantyRoute)
            "automation" -> navController.navigate(AutomationRoute)
            "add_expense" -> navController.navigate(
                RecordEditRoute(type = "EXPENSE")
            )
            "add_income" -> navController.navigate(
                RecordEditRoute(type = "INCOME")
            )
            "add_transfer" -> navController.navigate(
                RecordEditRoute(type = "TRANSFER")
            )
            else -> {
                selectedTab = Tab.Home
                navController.navigate(HomeRoute) {
                    launchSingleTop = true
                    restoreState = true
                    popUpTo(navController.graph.startDestinationId) {
                        saveState = true
                    }
                }
            }
        }
    }

    // Deep links (notifications, widgets) wait behind the lock and
    // onboarding, then navigate once the user is in.
    LaunchedEffect(deepLink, locked, onboardingActive) {
        if (deepLink != null && !locked && onboardingActive == false) {
            openDeepLink(deepLink)
            onDeepLinkHandled()
        }
    }

    fun showDeletedUndo(trashIds: List<String>) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = recordDeletedMessage,
                actionLabel = undoLabel,
                withDismissAction = true
            )
            if (result == SnackbarResult.ActionPerformed) {
                trashIds.forEach { financeViewModel.restoreTrash(it) }
            }
        }
    }

    val recordSavedMessage = stringResource(R.string.record_saved)
    val recordDuplicatedMessage = stringResource(R.string.record_duplicated)
    val walletSavedMessage = stringResource(R.string.wallet_saved)
    val walletDeletedMessage = stringResource(R.string.wallet_deleted)
    val walletDeleteBlockedMessage = stringResource(R.string.wallet_delete_blocked)
    val balanceAdjustedMessage = stringResource(R.string.balance_adjusted)
    val categorySavedMessage = stringResource(R.string.category_saved)
    val categoryDeletedMessage = stringResource(R.string.category_deleted)
    val categoryChangedMessage = stringResource(R.string.category_changed)
    val labelAddedMessage = stringResource(R.string.label_added)
    val templateDeletedMessage = stringResource(R.string.template_deleted)
    val recordRestoredMessage = stringResource(R.string.record_restored)
    val restoreFailedMessage = stringResource(R.string.restore_failed)
    val permanentlyDeletedMessage = stringResource(R.string.permanently_deleted)
    val balancesRecalculatedMessage = stringResource(R.string.recalculated_ok)
    val balancesMismatchMessage = stringResource(R.string.recalculated_mismatch)
    val actionFailedMessage = stringResource(R.string.action_failed)
    val budgetSavedMessage = stringResource(R.string.budget_saved)
    val budgetDeletedMessage = stringResource(R.string.budget_deleted)
    val budgetsCopiedMessage = stringResource(R.string.budgets_copied)
    val noBudgetsToCopyMessage = stringResource(R.string.no_budgets_to_copy)
    val smartAppliedMessage = stringResource(R.string.smart_applied)
    val billSavedMessage = stringResource(R.string.bill_saved)
    val plannedSavedMessage = stringResource(R.string.planned_saved)
    val goalSavedMessage = stringResource(R.string.goal_saved)
    val goalDeletedMessage = stringResource(R.string.goal_deleted)
    val dpsSavedMessage = stringResource(R.string.dps_saved)
    val dpsDeletedMessage = stringResource(R.string.dps_deleted)
    val loanSavedMessage = stringResource(R.string.loan_saved)
    val emiSavedMessage = stringResource(R.string.emi_saved)

    val gateReady = settingsLoaded && walletsLoaded &&
        onboardingActive != null && lockInitialized
    if (!gateReady) {
        var slow by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(10_000)
            slow = true
        }
        AuraBackground(contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .adaptiveContentWidth(480.dp)
                    // Gate is outside the NavHost screen()
                    // wrapper: inset by both bars like it does.
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.app_logo),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp).clip(RoundedCornerShape(24.dp))
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(16.dp))
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        if (slow) R.string.startup_slow
                        else R.string.startup_loading
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 32.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }
    if (locked) {
        AuraBackground {
        AdaptiveContent {
        LockScreen(
            profileName = settings.profileName,
            pinLength = settings.pinLength,
            biometricEnabled = settings.biometricEnabled,
            deviceCredentialEnabled = settings.deviceCredentialEnabled,
            lockoutUntil = pinLockoutUntil,
            onVerifyPin = viewModel::verifyPin,
            onUnlocked = { locked = false }
        )
        }
        }
        return
    }
    if (onboardingActive == true) {
        AuraBackground {
        AdaptiveContent {
        OnboardingScreen(
            settings = settings,
            mainViewModel = viewModel,
            financeViewModel = financeViewModel,
            onFinished = { onboardingActive = false }
        )
        }
        }
        return
    }

    // Unified page system (see note above AuraBackground):
    // full-window NavHost, WiStream-style page motion
    // (tab-to-tab instant), opaque pages, pill
    // and snackbar as overlays. Nothing here resizes the page
    // when the bottom bar appears or disappears.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.fillMaxSize(),
            // WiStream-style page motion (user-directed
            // 2026-12-25): the leaving page is gone instantly
            // (exit None, so two pages never overlap/ghost)
            // and the new page fades/slides in over ~320ms.
            // Tab-to-tab stays instant replace, as before.
            enterTransition = {
                val fromTab = TabRouteNames.any {
                    initialState.destination.route.orEmpty().endsWith(it)
                }
                val toTab = TabRouteNames.any {
                    targetState.destination.route.orEmpty().endsWith(it)
                }
                if (fromTab && toTab) EnterTransition.None
                else Motion.PageEnterForward
            },
            exitTransition = { ExitTransition.None },
            popEnterTransition = {
                val fromTab = TabRouteNames.any {
                    initialState.destination.route.orEmpty().endsWith(it)
                }
                val toTab = TabRouteNames.any {
                    targetState.destination.route.orEmpty().endsWith(it)
                }
                if (fromTab && toTab) EnterTransition.None
                else Motion.PageEnterBack
            },
            popExitTransition = { ExitTransition.None }
        ) {
            screen<HomeRoute> {
                SideEffect { selectedTab = Tab.Home }
                HomeScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onToggleHideBalance = {
                        viewModel.setHideBalance(!settings.hideBalance)
                    },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                    onManageWallets = { navController.navigate(WalletsRoute) },
                    onWalletDetail = { navController.navigate(WalletDetailRoute(it)) },
                    onAddWallet = { name, type ->
                        navController.navigate(WalletEditRoute(null, name, type))
                    },
                    onAddRecord = { type ->
                        navController.navigate(RecordEditRoute(type = type))
                    },
                    onHistory = {
                        selectedTab = Tab.History
                        navController.navigate(HistoryRoute) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                        }
                    },
                    onRecordDetail = { navController.navigate(RecordDetailRoute(it)) },
                    onShortcut = { key ->
                        when (key) {
                            "calculators" ->
                                navController.navigate(CalculatorsRoute)
                            "import" ->
                                navController.navigate(ImportRoute)
                            "categories" ->
                                navController.navigate(CategoriesRoute)
                            "templates" ->
                                navController.navigate(TemplatesRoute)
                            "contacts" ->
                                navController.navigate(ContactsRoute)
                            "labels" ->
                                navController.navigate(LabelsRoute)
                            "warranty" ->
                                navController.navigate(WarrantyRoute)
                            "trash" ->
                                navController.navigate(TrashRoute)
                            "wallets" ->
                                navController.navigate(WalletsRoute)
                            "budgets" ->
                                navController.navigate(BudgetsRoute)
                            "goals" ->
                                navController.navigate(GoalsRoute)
                            "loans" ->
                                navController.navigate(LoansRoute)
                            "emi" ->
                                navController.navigate(EmiRoute)
                            "cards" ->
                                navController.navigate(CardsRoute)
                            "dps" ->
                                navController.navigate(DpsListRoute)
                            "export" ->
                                navController.navigate(ExportRoute)
                            "backup" ->
                                navController.navigate(BackupRoute)
                            "notifications" ->
                                navController.navigate(NotificationsRoute)
                            "consumables" ->
                                navController.navigate(ConsumablesRoute)
                            "investments" ->
                                navController.navigate(InvestmentsRoute)
                            "shopping" ->
                                navController.navigate(ShoppingListsRoute)
                            "invoices" ->
                                navController.navigate(InvoicesRoute)
                            "loyalty" ->
                                navController.navigate(LoyaltyCardsRoute)
                            "receipts" ->
                                navController.navigate(ReceiptsRoute)
                            "places" ->
                                navController.navigate(PlacesRoute)
                            "ai" ->
                                navController.navigate(AiAdvisorRoute)
                        }
                    },
                    quickShortcuts = settings.quickShortcuts,
                    onQuickShortcutsChange = viewModel::setQuickShortcuts,
                    onAiHub = { navController.navigate(AiAdvisorRoute) },
                    cycleStartDay = settings.cycleStartDay,
                    weekendDays = settings.weekendDays,
                    weekStartDay = settings.weekStartDay,
                    onCycleStartDayChange = viewModel::setCycleStartDay,
                    onWeekStartDayChange = viewModel::setWeekStartDay,
                    dashboardCards = settings.dashboardCards,
                    onDashboardCardsChange = viewModel::setDashboardCards,
                    homeSections = settings.homeSections,
                    onHomeSectionsChange = viewModel::setHomeSections,
                    onBudgets = { navController.navigate(BudgetsRoute) },
                    onStats = {
                        selectedTab = Tab.Stats
                        navController.navigate(StatsRoute) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                        }
                    },
                    onNotifications = {
                        navController.navigate(NotificationsRoute)
                    },
                    onRegulars = {
                        selectedTab = Tab.Regulars
                        navController.navigate(RegularsRoute) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                        }
                    },
                    onGoalDetail = { navController.navigate(GoalDetailRoute(it)) },
                    onGoals = { navController.navigate(GoalsRoute) },
                    onLoans = { navController.navigate(LoansRoute) },
                    onEmi = { navController.navigate(EmiRoute) },
                    onCards = { navController.navigate(CardsRoute) },
                    profileName = settings.profileName,
                    profilePhotoUrl = settings.profilePhotoUrl,
                    mainCurrency = settings.mainCurrency,
                    onConsumables = {
                        navController.navigate(ConsumablesRoute)
                    },
                    onInvestments = {
                        navController.navigate(InvestmentsRoute)
                    },
                    onShopping = {
                        navController.navigate(ShoppingListsRoute)
                    },
                    onWarranty = {
                        navController.navigate(WarrantyRoute)
                    },
                    onMessage = { showMessage(it) },
                    listState = homeListState
                )
            }
            screen<HistoryRoute> {
                SideEffect { selectedTab = Tab.History }
                HistoryScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onRecordClick = { navController.navigate(RecordDetailRoute(it)) },
                    onDeleted = { showDeletedUndo(it) },
                    onDuplicated = { showMessage(recordDuplicatedMessage) },
                    onCategoryChanged = { showMessage(categoryChangedMessage) },
                    onLabelAdded = { showMessage(labelAddedMessage) },
                    onMessage = { showMessage(it) },
                    listState = historyListState
                )
            }
            screen<RegularsRoute> {
                SideEffect { selectedTab = Tab.Regulars }
                RegularsScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    cycleStartDay = settings.cycleStartDay,
                    onAddBill = { navController.navigate(BillEditRoute()) },
                    onBillDetail = { navController.navigate(BillDetailRoute(it)) },
                    onAddPlanned = { navController.navigate(PlannedEditRoute()) },
                    onPlannedEdit = {
                        navController.navigate(PlannedEditRoute(it))
                    },
                    onGoalDetail = { navController.navigate(GoalDetailRoute(it)) },
                    onAddGoal = { name, icon ->
                        navController.navigate(GoalEditRoute(null, name, icon))
                    },
                    onVault = { navController.navigate(VaultRoute) },
                    onAddDps = { navController.navigate(DpsCreateRoute) },
                    onDpsDetail = { navController.navigate(DpsDetailRoute(it)) },
                    onMessage = { showMessage(it) },
                    onAddEmi = { navController.navigate(EmiCreateRoute()) },
                    onEmiDetail = { navController.navigate(EmiDetailRoute(it)) },
                    onLoanDetail = { navController.navigate(LoanDetailRoute(it)) },
                    listState = regularsListState
                )
            }
            screen<StatsRoute> {
                SideEffect { selectedTab = Tab.Stats }
                StatsScreen(
                    financeViewModel = financeViewModel,
                    cycleStartDay = settings.cycleStartDay,
                    weekendDays = settings.weekendDays,
                    hideBalance = settings.hideBalance,
                    onBudgets = { navController.navigate(BudgetsRoute) },
                    onRecordDetail = { navController.navigate(RecordDetailRoute(it)) },
                    onLoans = { navController.navigate(LoansRoute) },
                    onEmi = { navController.navigate(EmiRoute) },
                    onCards = { navController.navigate(CardsRoute) },
                    listState = statsListState
                )
            }
            screen<SettingsRoute> {
                val wallets by financeViewModel.wallets
                    .collectAsStateWithLifecycle()
                SettingsScreen(
                    settings = settings,
                    databaseReady = databaseReady,
                    onBack = { navController.popBackStack() },
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentColorChange = viewModel::setAccentColor,
                    onWallets = { navController.navigate(WalletsRoute) },
                    onCategories = { navController.navigate(CategoriesRoute) },
                    onTemplates = { navController.navigate(TemplatesRoute) },
                    onTrash = { navController.navigate(TrashRoute) },
                    onRecalculate = {
                        financeViewModel.recalculateBalances { result ->
                            showMessage(
                                when (result) {
                                    0 -> balancesRecalculatedMessage
                                    1 -> balancesMismatchMessage
                                    else -> actionFailedMessage
                                }
                            )
                        }
                    },
                    onCycleStartDayChange = viewModel::setCycleStartDay,
                    onWeekStartDayChange = viewModel::setWeekStartDay,
                    onBudgets = { navController.navigate(BudgetsRoute) },
                    onNotifications = {
                        navController.navigate(NotificationsRoute)
                    },
                    onGoals = { navController.navigate(GoalsRoute) },
                    onDps = { navController.navigate(DpsListRoute) },
                    onDailyReminderEnabledChange =
                        viewModel::setDailyReminderEnabled,
                    onDailyReminderTimeChange = viewModel::setDailyReminderTime,
                    onBillRemindersEnabledChange =
                        viewModel::setBillRemindersEnabled,
                    onBudgetAlertsEnabledChange =
                        viewModel::setBudgetAlertsEnabled,
                    onGoalMilestoneEnabledChange =
                        viewModel::setGoalMilestoneEnabled,
                    onNotificationRationaleSeen =
                        viewModel::setNotificationRationaleSeen,
                    onLoans = { navController.navigate(LoansRoute) },
                    onCards = { navController.navigate(CardsRoute) },
                    onEmi = { navController.navigate(EmiRoute) },
                    onCalculators = { navController.navigate(CalculatorsRoute) },
                    onRebateFlatChange = viewModel::setRebateUnearnedFlatInterest,
                    onExport = { navController.navigate(ExportRoute) },
                    onBackup = { navController.navigate(BackupRoute) },
                    onImport = { navController.navigate(ImportRoute) },
                    onAccount = { navController.navigate(AccountRoute) },
                    onAi = { navController.navigate(AiHubRoute) },
                    onConsumables = {
                        navController.navigate(ConsumablesRoute)
                    },
                    onInvestments = {
                        navController.navigate(InvestmentsRoute)
                    },
                    onShopping = {
                        navController.navigate(ShoppingListsRoute)
                    },
                    onInvoices = {
                        navController.navigate(InvoicesRoute)
                    },
                    onLoyalty = {
                        navController.navigate(LoyaltyCardsRoute)
                    },
                    onReceipts = {
                        navController.navigate(ReceiptsRoute)
                    },
                    onContacts = {
                        navController.navigate(ContactsRoute)
                    },
                    onPlaces = { navController.navigate(PlacesRoute) },
                    onLabels = { navController.navigate(LabelsRoute) },
                    onWarranty = {
                        navController.navigate(WarrantyRoute)
                    },
                    onAutomation = {
                        navController.navigate(AutomationRoute)
                    },
                    mainViewModel = viewModel,
                    wallets = wallets,
                    onMessage = { showMessage(it) },
                    onResetDone = {
                        // Back to first-launch state: re-decide
                        // onboarding and go Home.
                        onboardingActive = null
                        lockInitialized = false
                        locked = false
                        selectedTab = Tab.Home
                        navController.navigate(HomeRoute) {
                            launchSingleTop = true
                            popUpTo(navController.graph.startDestinationId) {
                                inclusive = true
                            }
                        }
                    }
                )
            }
            screen<AccountRoute> {
                val accountViewModel: AccountViewModel = androidx.hilt.navigation.compose.hiltViewModel()
                AccountScreen(
                    viewModel = accountViewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onResetDone = {
                        onboardingActive = null
                        lockInitialized = false
                        locked = false
                        selectedTab = Tab.Home
                        navController.navigate(HomeRoute) {
                            launchSingleTop = true
                            popUpTo(navController.graph.startDestinationId) {
                                inclusive = true
                            }
                        }
                    }
                )
            }
            screen<AiHubRoute> {
                AiHubScreen(
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onAdvisor = { navController.navigate(AiAdvisorRoute) },
                    onReport = { navController.navigate(AiReportRoute) },
                    onScan = { navController.navigate(AiReceiptRoute) },
                    onParse = { navController.navigate(AiTextParserRoute) },
                    onAiSettings = { navController.navigate(AiSettingsRoute) }
                )
            }
            screen<AiAdvisorRoute> {
                AdvisorScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onReport = { navController.navigate(AiReportRoute) },
                    onAiSettings = { navController.navigate(AiSettingsRoute) },
                    onMessage = { showMessage(it) }
                )
            }
            screen<AiReportRoute> {
                AiReportScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<AiReceiptRoute> {
                ReceiptScanScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<AiTextParserRoute> {
                TextParserScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<AiSettingsRoute> {
                AiSettingsScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ConsumablesRoute> {
                ConsumablesScreen(
                    settings = settings,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onSettings = {
                        navController.navigate(ConsumableSettingsRoute)
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ConsumableSettingsRoute> {
                ConsumableSettingsScreen(
                    settings = settings,
                    mainViewModel = viewModel,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<InvestmentsRoute> {
                InvestmentsScreen(
                    mainCurrency = settings.mainCurrency,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAccount = {
                        navController.navigate(
                            InvestmentAccountRoute(it)
                        )
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<InvestmentAccountRoute> { entry ->
                val route = entry.toRoute<InvestmentAccountRoute>()
                InvestmentAccountScreen(
                    accountId = route.accountId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ShoppingListsRoute> {
                ShoppingListsScreen(
                    mainCurrency = settings.mainCurrency,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onList = {
                        navController.navigate(ShoppingListRoute(it))
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ShoppingListRoute> { entry ->
                val route = entry.toRoute<ShoppingListRoute>()
                ShoppingListScreen(
                    listId = route.listId,
                    mainCurrency = settings.mainCurrency,
                    hideBalance = settings.hideBalance,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<InvoicesRoute> {
                InvoicesScreen(
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddInvoice = {
                        navController.navigate(InvoiceEditRoute())
                    },
                    onInvoice = {
                        navController.navigate(InvoiceDetailRoute(it))
                    },
                    onAddOrder = {
                        navController.navigate(OrderEditRoute())
                    },
                    onOrder = {
                        navController.navigate(OrderEditRoute(it))
                    }
                )
            }
            screen<InvoiceEditRoute> { entry ->
                val route = entry.toRoute<InvoiceEditRoute>()
                InvoiceEditScreen(
                    invoiceId = route.invoiceId,
                    mainCurrency = settings.mainCurrency,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<InvoiceDetailRoute> { entry ->
                val route = entry.toRoute<InvoiceDetailRoute>()
                InvoiceDetailScreen(
                    invoiceId = route.invoiceId,
                    sellerName = settings.profileName,
                    hideBalance = settings.hideBalance,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onEdit = {
                        navController.navigate(InvoiceEditRoute(it))
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<OrderEditRoute> { entry ->
                val route = entry.toRoute<OrderEditRoute>()
                OrderEditScreen(
                    orderId = route.orderId,
                    mainCurrency = settings.mainCurrency,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<LoyaltyCardsRoute> { entry ->
                // Scan result returns through this entry's
                // savedStateHandle; the loyalty screen consumes it
                // (prefilled editor / duplicate dialog / manual
                // entry) and clears it so it never replays.
                val scannedCode by entry.savedStateHandle
                    .getStateFlow<String?>("loyalty_scan_code", null)
                    .collectAsStateWithLifecycle()
                val scannedFormat by entry.savedStateHandle
                    .getStateFlow<String?>("loyalty_scan_format", null)
                    .collectAsStateWithLifecycle()
                val manualEntry by entry.savedStateHandle
                    .getStateFlow("loyalty_manual_entry", false)
                    .collectAsStateWithLifecycle()
                LoyaltyCardsScreen(
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) },
                    onScan = {
                        navController.navigate(LoyaltyScanRoute)
                    },
                    scannedCode = scannedCode,
                    scannedFormat = scannedFormat,
                    manualEntryRequested = manualEntry,
                    onScanConsumed = {
                        entry.savedStateHandle
                            .set<String?>("loyalty_scan_code", null)
                        entry.savedStateHandle
                            .set<String?>("loyalty_scan_format", null)
                        entry.savedStateHandle
                            .set("loyalty_manual_entry", false)
                    }
                )
            }
            screen<LoyaltyScanRoute> {
                LoyaltyScanScreen(
                    onBack = { navController.popBackStack() },
                    onManualEntry = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set("loyalty_manual_entry", true)
                        navController.popBackStack()
                    },
                    onResult = { code, format ->
                        navController.previousBackStackEntry
                            ?.savedStateHandle?.apply {
                                set("loyalty_scan_code", code)
                                set("loyalty_scan_format", format)
                            }
                        navController.popBackStack()
                    }
                )
            }
            screen<ReceiptsRoute> {
                ReceiptsScreen(
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onRecordDetail = {
                        navController.navigate(RecordDetailRoute(it))
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ContactsRoute> {
                ContactsScreen(
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) },
                    onRecordClick = {
                        navController.navigate(RecordDetailRoute(it))
                    }
                )
            }
            screen<PlacesRoute> {
                PlacesScreen(
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<LabelsRoute> {
                LabelsScreen(
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) },
                    onRecordClick = {
                        navController.navigate(RecordDetailRoute(it))
                    }
                )
            }
            screen<WarrantyRoute> {
                WarrantyScreen(
                    financeViewModel = financeViewModel,
                    settings = settings,
                    hideBalance = settings.hideBalance,
                    mainCurrency = settings.mainCurrency,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<AutomationRoute> {
                AutomationHubScreen(
                    onBack = { navController.popBackStack() },
                    onPayTrack = { navController.navigate(PayTrackRoute) },
                    onRules = { navController.navigate(MagicRulesRoute) },
                    onBank = { navController.navigate(BankSyncRoute) },
                    onGroups = { navController.navigate(GroupsRoute) }
                )
            }
            screen<PayTrackRoute> {
                PayTrackScreen(
                    settings = settings,
                    hideBalance = settings.hideBalance,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<MagicRulesRoute> {
                MagicRulesScreen(
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<BankSyncRoute> {
                BankSyncScreen(
                    hideBalance = settings.hideBalance,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onImport = { navController.navigate(ImportRoute) },
                    onMessage = { showMessage(it) }
                )
            }
            screen<GroupsRoute> {
                GroupsScreen(
                    hideBalance = settings.hideBalance,
                    selfName = settings.profileName,
                    mainCurrency = settings.mainCurrency,
                    onBack = { navController.popBackStack() },
                    onGroup = {
                        navController.navigate(GroupDetailRoute(it))
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<GroupDetailRoute> { entry ->
                val route = entry.toRoute<GroupDetailRoute>()
                GroupDetailScreen(
                    groupId = route.groupId,
                    hideBalance = settings.hideBalance,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<RecordEditRoute> { entry ->
                val route = entry.toRoute<RecordEditRoute>()
                RecordEditScreen(
                    financeViewModel = financeViewModel,
                    initialType = route.type,
                    recordId = route.recordId,
                    templateId = route.templateId,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(recordSavedMessage)
                    },
                    onAddWallet = { navController.navigate(WalletEditRoute()) },
                    onScanReceipt = { navController.navigate(AiReceiptRoute) }
                )
            }
            screen<RecordDetailRoute> { entry ->
                val route = entry.toRoute<RecordDetailRoute>()
                RecordDetailScreen(
                    financeViewModel = financeViewModel,
                    recordId = route.recordId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = {
                        navController.navigate(
                            RecordEditRoute(recordId = route.recordId)
                        )
                    },
                    onDeleted = { trashIds ->
                        navController.popBackStack()
                        if (trashIds.isNotEmpty()) {
                            showDeletedUndo(trashIds)
                        } else {
                            // Managed record deleted permanently
                            // with its linked entry reversed.
                            showMessage(recordDeletedPermanentMessage)
                        }
                    },
                    onDuplicated = { showMessage(recordDuplicatedMessage) },
                    onConvertToEmi = {
                        navController.navigate(EmiCreateRoute(it))
                    },
                    onViewEmi = { navController.navigate(EmiDetailRoute(it)) },
                    onReceipts = {
                        navController.navigate(ReceiptsRoute)
                    }
                )
            }
            screen<WalletsRoute> {
                WalletsScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddWallet = { navController.navigate(WalletEditRoute()) },
                    onWalletClick = { navController.navigate(WalletDetailRoute(it)) },
                    onEditWallet = { navController.navigate(WalletEditRoute(it)) }
                )
            }
            screen<WalletEditRoute> { entry ->
                val route = entry.toRoute<WalletEditRoute>()
                WalletEditScreen(
                    financeViewModel = financeViewModel,
                    walletId = route.walletId,
                    presetName = route.presetName,
                    presetType = route.presetType,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(walletSavedMessage)
                    }
                )
            }
            screen<WalletDetailRoute> { entry ->
                val route = entry.toRoute<WalletDetailRoute>()
                WalletDetailScreen(
                    financeViewModel = financeViewModel,
                    walletId = route.walletId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(WalletEditRoute(route.walletId)) },
                    onRecordClick = { navController.navigate(RecordDetailRoute(it)) },
                    onDeleted = {
                        navController.popBackStack()
                        showMessage(walletDeletedMessage)
                    },
                    onAdjusted = { showMessage(balanceAdjustedMessage) },
                    onMessage = { showMessage(it) },
                    onDeleteBlocked = { showMessage(walletDeleteBlockedMessage) },
                    onCardDetail = { navController.navigate(CardDetailRoute(it)) }
                )
            }
            screen<CategoriesRoute> {
                CategoriesScreen(
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { showMessage(categorySavedMessage) },
                    onDeleted = { showMessage(categoryDeletedMessage) },
                    onMessage = { showMessage(it) }
                )
            }
            screen<TemplatesRoute> {
                TemplatesScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onUseTemplate = { templateId ->
                        navController.navigate(RecordEditRoute(templateId = templateId))
                    },
                    onDeleted = { showMessage(templateDeletedMessage) },
                    onMessage = { showMessage(it) }
                )
            }
            screen<BudgetsRoute> {
                BudgetsScreen(
                    financeViewModel = financeViewModel,
                    cycleStartDay = settings.cycleStartDay,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddBudget = { periodStart ->
                        navController.navigate(BudgetEditRoute(periodStart = periodStart))
                    },
                    onBudgetDetail = { navController.navigate(BudgetDetailRoute(it)) },
                    onClosedBudgets = { navController.navigate(ClosedBudgetsRoute) },
                    onSmartBudget = { navController.navigate(SmartBudgetRoute) },
                    onCopied = { copied ->
                        showMessage(
                            if (copied) budgetsCopiedMessage else noBudgetsToCopyMessage
                        )
                    }
                )
            }
            screen<BudgetDetailRoute> { entry ->
                val route = entry.toRoute<BudgetDetailRoute>()
                BudgetDetailScreen(
                    financeViewModel = financeViewModel,
                    budgetId = route.budgetId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(BudgetEditRoute(budgetId = it)) },
                    onRecordDetail = { navController.navigate(RecordDetailRoute(it)) }
                )
            }
            screen<BudgetEditRoute> { entry ->
                val route = entry.toRoute<BudgetEditRoute>()
                BudgetEditScreen(
                    financeViewModel = financeViewModel,
                    cycleStartDay = settings.cycleStartDay,
                    budgetId = route.budgetId,
                    initialCategoryId = route.categoryId,
                    periodStart = route.periodStart,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(budgetSavedMessage)
                    },
                    onDeleted = {
                        navController.popBackStack()
                        showMessage(budgetDeletedMessage)
                    }
                )
            }
            screen<ClosedBudgetsRoute> {
                ClosedBudgetsScreen(
                    financeViewModel = financeViewModel,
                    cycleStartDay = settings.cycleStartDay,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onBudgetDetail = { navController.navigate(BudgetDetailRoute(it)) }
                )
            }
            screen<SmartBudgetRoute> {
                SmartBudgetScreen(
                    financeViewModel = financeViewModel,
                    cycleStartDay = settings.cycleStartDay,
                    weekendDays = settings.weekendDays,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onApplied = {
                        navController.popBackStack()
                        showMessage(smartAppliedMessage)
                    }
                )
            }
            screen<BillEditRoute> { entry ->
                val route = entry.toRoute<BillEditRoute>()
                BillEditScreen(
                    financeViewModel = financeViewModel,
                    billId = route.billId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(billSavedMessage)
                    }
                )
            }
            screen<BillDetailRoute> { entry ->
                val route = entry.toRoute<BillDetailRoute>()
                BillDetailScreen(
                    financeViewModel = financeViewModel,
                    billId = route.billId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(BillEditRoute(it)) },
                    onDeleted = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<PlannedEditRoute> { entry ->
                val route = entry.toRoute<PlannedEditRoute>()
                PlannedEditScreen(
                    financeViewModel = financeViewModel,
                    plannedId = route.plannedId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(plannedSavedMessage)
                    },
                    onDeleted = { navController.popBackStack() }
                )
            }
            screen<GoalsRoute> {
                GoalsScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onGoalDetail = { navController.navigate(GoalDetailRoute(it)) },
                    onAddGoal = { name, icon ->
                        navController.navigate(GoalEditRoute(null, name, icon))
                    },
                    onVault = { navController.navigate(VaultRoute) },
                    onMessage = { showMessage(it) }
                )
            }
            screen<GoalEditRoute> { entry ->
                val route = entry.toRoute<GoalEditRoute>()
                GoalEditScreen(
                    financeViewModel = financeViewModel,
                    goalId = route.goalId,
                    presetName = route.presetName,
                    presetIcon = route.presetIcon,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(goalSavedMessage)
                    }
                )
            }
            screen<GoalDetailRoute> { entry ->
                val route = entry.toRoute<GoalDetailRoute>()
                GoalDetailScreen(
                    financeViewModel = financeViewModel,
                    goalId = route.goalId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(GoalEditRoute(it)) },
                    onDeleted = {
                        navController.popBackStack()
                        showMessage(goalDeletedMessage)
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<VaultRoute> {
                VaultScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<DpsListRoute> {
                DpsListScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddDps = { navController.navigate(DpsCreateRoute) },
                    onDpsDetail = { navController.navigate(DpsDetailRoute(it)) }
                )
            }
            screen<DpsCreateRoute> {
                DpsCreateScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(dpsSavedMessage)
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<DpsDetailRoute> { entry ->
                val route = entry.toRoute<DpsDetailRoute>()
                DpsDetailScreen(
                    financeViewModel = financeViewModel,
                    planId = route.planId,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onDeleted = {
                        navController.popBackStack()
                        showMessage(dpsDeletedMessage)
                    },
                    onMessage = { showMessage(it) }
                )
            }
            screen<NotificationsRoute> {
                NotificationCenterScreen(
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenDeepLink = { openDeepLink(it) }
                )
            }
            screen<LoansRoute> {
                LoansScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddLoan = { navController.navigate(LoanWizardRoute) },
                    onOpenLoan = { navController.navigate(LoanDetailRoute(it)) }
                )
            }
            screen<LoanWizardRoute> {
                LoanWizardScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    rebateDefault = settings.rebateUnearnedFlatInterest,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(loanSavedMessage)
                    }
                )
            }
            screen<LoanDetailRoute> { entry ->
                val route = entry.toRoute<LoanDetailRoute>()
                LoanDetailScreen(
                    loanId = route.loanId,
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(LoanEditRoute(it)) },
                    onPay = { navController.navigate(LoanPaymentRoute(it)) },
                    onContact = { contactId, name ->
                        navController.navigate(ContactLoansRoute(contactId, name))
                    }
                )
            }
            screen<LoanEditRoute> { entry ->
                val route = entry.toRoute<LoanEditRoute>()
                LoanEditScreen(
                    loanId = route.loanId,
                    financeViewModel = financeViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            screen<LoanPaymentRoute> { entry ->
                val route = entry.toRoute<LoanPaymentRoute>()
                LoanPaymentScreen(
                    loanId = route.loanId,
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() }
                )
            }
            screen<ContactLoansRoute> { entry ->
                val route = entry.toRoute<ContactLoansRoute>()
                LoansScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddLoan = { navController.navigate(LoanWizardRoute) },
                    onOpenLoan = { navController.navigate(LoanDetailRoute(it)) },
                    contactId = route.contactId,
                    contactName = route.contactName
                )
            }
            screen<CardsRoute> {
                CardsScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onOpenCard = { navController.navigate(CardDetailRoute(it)) },
                    onAddWallet = {
                        navController.navigate(
                            WalletEditRoute(null, null, "CARD")
                        )
                    }
                )
            }
            screen<CardDetailRoute> { entry ->
                val route = entry.toRoute<CardDetailRoute>()
                CardDetailScreen(
                    walletId = route.walletId,
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onEditProfile = { navController.navigate(CardEditRoute(it)) }
                )
            }
            screen<CardEditRoute> { entry ->
                val route = entry.toRoute<CardEditRoute>()
                CardEditScreen(
                    walletId = route.walletId,
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() }
                )
            }
            screen<EmiRoute> {
                EmiScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onAddEmi = { navController.navigate(EmiCreateRoute()) },
                    onOpenEmi = { navController.navigate(EmiDetailRoute(it)) },
                    onOpenLoan = { navController.navigate(LoanDetailRoute(it)) }
                )
            }
            screen<EmiCreateRoute> { entry ->
                val route = entry.toRoute<EmiCreateRoute>()
                EmiCreateScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    sourceRecordId = route.sourceRecordId,
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.popBackStack()
                        showMessage(emiSavedMessage)
                    }
                )
            }
            screen<EmiDetailRoute> { entry ->
                val route = entry.toRoute<EmiDetailRoute>()
                EmiDetailScreen(
                    planId = route.planId,
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() }
                )
            }
            screen<CalculatorsRoute> {
                CalculatorsScreen(
                    hideBalance = settings.hideBalance,
                    currency = settings.mainCurrency,
                    onBack = { navController.popBackStack() }
                )
            }
            screen<ExportRoute> {
                ExportScreen(
                    financeViewModel = financeViewModel,
                    dataPortViewModel = dataPortViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<BackupRoute> {
                BackupScreen(
                    dataPortViewModel = dataPortViewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<ImportRoute> {
                ImportScreen(
                    financeViewModel = financeViewModel,
                    dataPortViewModel = dataPortViewModel,
                    onBack = { navController.popBackStack() },
                    onMessage = { showMessage(it) }
                )
            }
            screen<TrashRoute> {
                TrashScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = settings.hideBalance,
                    onBack = { navController.popBackStack() },
                    onRestored = { showMessage(recordRestoredMessage) },
                    onRestoreFailed = { showMessage(restoreFailedMessage) },
                    onPermanentlyDeleted = { showMessage(permanentlyDeletedMessage) },
                    onMessage = { showMessage(it) }
                )
            }
        }
        // Keyboard open: no bottom pill (or its frost) floating
        // above the keyboard (user 2026-12-22, History search).
        // Applies to every tab page, since the pill is shell-
        // level; it returns when the keyboard closes.
        val bottomBarVisible = showBottomBar && !imeVisible
        // Soft frost behind the system navigation buttons,
        // above the page, below the pill and snackbar.
        if (!imeVisible) NavigationSoftScrim()
        if (bottomBarVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                BottomNavigation(
                    selectedTabState = selectedTabState,
                    onTabSelected = { tab ->
                        if (tab == selectedTab && bottomBarVisible) {
                            // Reselection: already on this tab, so
                            // smooth-scroll its page to the top
                            // instead of navigating again.
                            val state = when (tab) {
                                Tab.Home -> homeListState
                                Tab.History -> historyListState
                                Tab.Regulars -> regularsListState
                                Tab.Stats -> statsListState
                            }
                            scope.launch {
                                if (state.firstVisibleItemIndex > 0 ||
                                    state.firstVisibleItemScrollOffset > 0
                                ) {
                                    state.animateScrollToItem(0)
                                }
                            }
                            return@BottomNavigation
                        }
                        selectedTab = tab
                        navController.navigate(tab.route) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                        }
                    },
                    onFabClick = { showFabSheet = true }
                )
            }
        }
        SnackbarHost(
            snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (bottomBarVisible) 86.dp else 16.dp
                )
                .adaptiveContentWidth(Sizes.DialogMaxWidth)
        )
    }

    // Read inside the host composable below, not here, so
    // opening/closing the sheet does not recompose the shell
    // and NavHost underneath it (sheet-open stutter).
    FabSheetHost(showFabSheetState) {
        FabActionSheet(
            onDismiss = { showFabSheet = false },
            onAction = { action ->
                showFabSheet = false
                when (action) {
                    "EXPENSE", "INCOME", "TRANSFER" ->
                        navController.navigate(RecordEditRoute(type = action))
                    "SCAN" -> navController.navigate(AiReceiptRoute)
                    "PASTE" -> navController.navigate(AiTextParserRoute)
                    "QUICK" -> navController.navigate(ConsumablesRoute)
                    "BILL" -> navController.navigate(BillEditRoute())
                    "LOAN" -> navController.navigate(LoanWizardRoute)
                    else -> Unit
                }
            }
        )
    }
}

@Composable
private fun FabSheetHost(
    showState: androidx.compose.runtime.State<Boolean>,
    content: @Composable () -> Unit
) {
    if (showState.value) content()
}

@Composable
private fun BottomNavigation(
    selectedTabState: androidx.compose.runtime.State<Tab>,
    onTabSelected: (Tab) -> Unit,
    onFabClick: () -> Unit
) {
    // Compact glass pill (design 3): a floating, near-opaque glass
    // pill hovering above the system inset, icon + label tabs,
    // selected tab bright on a darker solid oval, round centre
    // FAB raised above the pill on a background ring. There is
    // no backdrop-blur library in the app (size), so the glass
    // look is a layered tinted gradient + hairline border +
    // soft shadow over the aura background. The scaffold strip
    // behind it is transparent and the page runs full-height
    // under the pill (tab lists pad their end by
    // Sizes.BottomBarClearance), so only the pill is visible —
    // no black band.
    // Read here, not in AppShell: a tab tap then recomposes
    // only this bar, not the shell/NavHost/current page, which
    // was a visible hitch at the start of every tab switch.
    val selectedTab = selectedTabState.value
    val navInset = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val pillShape = PillShape
    // Remembered: rebuilding two gradient shaders on every shell
    // recomposition (tab change, settings change) is wasted work;
    // they only depend on the colour scheme. The translucent
    // glass look itself is unchanged.
    // Fully opaque premium glass (alpha 1.0), per user
    // direction 2026-12-22: at 25% transparent the page text
    // scrolling under the pill stayed readable through it and
    // looked messy. Real backdrop blur would need a blur
    // library (size + per-frame cost on low-end phones), so
    // instead the pill is fully opaque with a faint primary
    // tint mixed into each surface stop — the glass sheen,
    // hairline border and shadow keep the premium look, but
    // nothing underneath shows through.
    // Distinct from the page (user 2026-12-22: the pill was
    // blending into the background and hard to make out): the
    // gradient now sits on the brightest container steps
    // (surfaceBright / Highest / High instead of High /
    // Container / Low, which matched the cards behind it),
    // with a slightly stronger primary tint so custom colour
    // shows too. Still fully opaque.
    val glassBrush = remember(colors) {
        Brush.verticalGradient(
            colors = listOf(
                lerp(colors.surfaceBright, colors.primary, 0.07f)
                    .copy(alpha = 1f),
                lerp(colors.surfaceContainerHighest, colors.primary, 0.06f)
                    .copy(alpha = 1f),
                lerp(colors.surfaceContainerHigh, colors.primary, 0.07f)
                    .copy(alpha = 1f)
            )
        )
    }
    // Clearer edge so the pill outline reads against any page
    // content scrolling under it: brighter top highlight,
    // stronger outline at the bottom (drawn at 1.5dp below).
    val glassBorder = remember(colors, dark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (dark) 0.38f else 0.75f),
                colors.outline.copy(alpha = if (dark) 0.85f else 0.65f)
            )
        )
    }
    // Stable per-tab callbacks so tab items can skip
    // recomposition when only the selection changed.
    val currentOnTabSelected = rememberUpdatedState(onTabSelected)
    val homeClick = remember {
        { currentOnTabSelected.value(Tab.Home) }
    }
    val historyClick = remember {
        { currentOnTabSelected.value(Tab.History) }
    }
    val regularsClick = remember {
        { currentOnTabSelected.value(Tab.Regulars) }
    }
    val statsClick = remember {
        { currentOnTabSelected.value(Tab.Stats) }
    }
    val currentOnFabClick = rememberUpdatedState(onFabClick)
    val fabClick = remember { { currentOnFabClick.value() } }
    // Sliding selected oval: one wash that glides between tab
    // cells (Motion.IndicatorSpring) instead of four washes
    // cross-fading in place. Geometry comes from measuring the
    // pill's inner area once per size change; the animation
    // itself is a graphicsLayer translation, so a tab switch
    // redraws only the oval's layer — no layout, no per-frame
    // recomposition of the tab items.
    val reducedMotion = rememberReducedMotion()
    var pillInnerSize by remember { mutableStateOf(IntSize.Zero) }
    val indicatorX = remember { Animatable(0f) }
    var indicatorPlaced by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            // MHUSIQ-like even proportion, not bigger: 10dp FAB
            // raise + 56dp pill + 2dp float margin + system
            // inset. Bounded height: the overlay box measures
            // the bottom bar against the full screen height, so a
            // min-only height let the tab cells (fillMaxSize)
            // stretch the pill into a screen-sized oval with
            // the FAB at the top (device screenshot 46857).
            // The max still leaves room for large-font labels.
            .heightIn(
                min = 68.dp + navInset,
                max = 104.dp + navInset
            )
    ) {
        // Centre FAB keeps its gap, but on a very small phone the
        // tabs get the width back instead of squeezing labels.
        val fabSpacerWidth = if (maxWidth < 340.dp) 50.dp else 56.dp
        // Indicator geometry (MHUSIQ bubble proportion): four
        // equal cells plus the FAB spacer make up the measured
        // inner width, so each cell is (inner - spacer) / 4.
        // The ONE sliding oval is sized once from that cell —
        // same width and height on every tab, never re-measured
        // per tab — and sits centred in its cell with the SAME
        // inset on the x and y axes (balanced cell fill, like
        // MHUSIQ). Inset 1.5dp (was 4dp, user 2026-12-22
        // screenshot: circled Home oval "ektu boro koro"), so
        // the oval fills its cell more (+5dp width and height)
        // while the pill, FAB and positions stay unchanged;
        // with the pill's own 3dp padding there is still a
        // 4.5dp gap to the pill edge, so it never touches it.
        // Before the 4dp step, width had a 2dp inset but
        // height filled the whole inner area (0 inset), so the
        // oval looked wider/taller and off-balance (screenshot
        // 46910: "x,y size shoman na").
        val density = LocalDensity.current
        val spacerPx = with(density) { fabSpacerWidth.toPx() }
        val cellInsetPx = with(density) { 1.5.dp.toPx() }
        val cellWidthPx = ((pillInnerSize.width - spacerPx) / 4f)
            .coerceAtLeast(0f)
        val indicatorWidthPx =
            (cellWidthPx - cellInsetPx * 2f).coerceAtLeast(0f)
        val indicatorHeightPx =
            (pillInnerSize.height - cellInsetPx * 2f)
                .coerceAtLeast(0f)
        val indicatorLtrX = cellInsetPx + when (selectedTab) {
            Tab.Home -> 0f
            Tab.History -> cellWidthPx
            Tab.Regulars -> cellWidthPx * 2f + spacerPx
            Tab.Stats -> cellWidthPx * 3f + spacerPx
        }
        // The Row mirrors itself in RTL (Arabic/Urdu), so the
        // oval's x must mirror too or it would sit under the
        // wrong tab.
        val indicatorTargetX =
            if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                pillInnerSize.width - indicatorLtrX -
                    indicatorWidthPx
            } else {
                indicatorLtrX
            }
        // Width is a key too: starting on Home, the target x is
        // the same before and after first measure, so without it
        // the "placed" flag would never set and the first tab
        // tap would snap instead of glide.
        LaunchedEffect(indicatorTargetX, pillInnerSize.width, reducedMotion) {
            if (!indicatorPlaced || reducedMotion) {
                // First placement (or reduced motion): snap, so
                // the oval never slides in from the left edge on
                // launch / tab restore.
                indicatorX.snapTo(indicatorTargetX)
                if (pillInnerSize.width > 0) indicatorPlaced = true
            } else {
                indicatorX.animateTo(
                    indicatorTargetX,
                    Motion.IndicatorSpring
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // Equal side gaps, explicitly symmetric: one
                // horizontal padding value for both sides, then
                // fill + centred width cap, so left and right
                // gaps can never differ (screenshot 46865/46867).
                .padding(
                    horizontal = 12.dp,
                    vertical = 0.dp
                )
                // Sit close to the system navigation buttons
                // (user 2026-12-22: the gap between the pill
                // and the buttons was too much): only a 2dp
                // separation above the navigation inset, so
                // the pill never overlaps the buttons (the
                // full navInset is still reserved below it)
                // but the excess float gap is gone. Gesture-
                // bar phones get the same 2dp above their
                // (smaller) inset.
                .padding(bottom = navInset + 2.dp)
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = Sizes.ContentMaxWidth)
                .heightIn(min = 56.dp, max = 84.dp)
                .clip(pillShape)
                .background(glassBrush)
                .border(1.5.dp, glassBorder, pillShape)
                .padding(horizontal = 3.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // Only writes when the size actually changes
                    // (rotation, font scale), never per frame.
                    .onSizeChanged { pillInnerSize = it }
            ) {
                // The sliding oval, behind the tab items. Size
                // is explicit from the measured inner area —
                // never fillMaxSize/matchParentSize here: that
                // is what once stretched the pill to screen
                // height (screenshot 46857).
                Box(
                    modifier = Modifier
                        // CentreStart + the x translation below:
                        // vertically centred in the pill, and the
                        // explicit identical width/height (cell
                        // minus the same 1.5dp inset on both axes)
                        // keeps it balanced in every cell.
                        .align(Alignment.CenterStart)
                        .size(
                            width = with(density) {
                                indicatorWidthPx.toDp()
                            },
                            height = with(density) {
                                indicatorHeightPx.toDp()
                            }
                        )
                        .graphicsLayer {
                            // Read in the layer block: the glide
                            // redraws this oval only.
                            translationX = indicatorX.value
                        }
                        .clip(PillShape)
                        // Darker, solid selected oval (user
                        // 2026-12-22): the old 14% primary wash
                        // sat too close to the brightened pill,
                        // so which tab was selected was hard to
                        // make out. Dark mode deepens the primary
                        // container toward black; light mode
                        // deepens it toward primary so it still
                        // stands off the near-white pill. Solid
                        // (no alpha) plus a primary hairline so
                        // the oval edge reads clearly, and the
                        // selected icon/label use the bright
                        // onPrimaryContainer (see BottomTabItem)
                        // for strong contrast on it. Custom
                        // colour flows through primaryContainer.
                        .background(
                            if (dark) {
                                lerp(
                                    colors.primaryContainer,
                                    Color.Black,
                                    0.30f
                                )
                            } else {
                                lerp(
                                    colors.primaryContainer,
                                    colors.primary,
                                    0.28f
                                )
                            }
                        )
                        .border(
                            1.dp,
                            colors.primary.copy(
                                alpha = if (dark) 0.50f else 0.45f
                            ),
                            PillShape
                        )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomTabItem(
                        tab = Tab.Home,
                        selected = selectedTab == Tab.Home,
                        onClick = homeClick,
                        modifier = Modifier.weight(1f)
                    )
                    BottomTabItem(
                        tab = Tab.History,
                        selected = selectedTab == Tab.History,
                        onClick = historyClick,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(fabSpacerWidth))
                    BottomTabItem(
                        tab = Tab.Regulars,
                        selected = selectedTab == Tab.Regulars,
                        onClick = regularsClick,
                        modifier = Modifier.weight(1f)
                    )
                    BottomTabItem(
                        tab = Tab.Stats,
                        selected = selectedTab == Tab.Stats,
                        onClick = statsClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        val fabInteraction = remember { MutableInteractionSource() }
        val fabPressed by fabInteraction.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (fabPressed && !reducedMotion) 0.90f else 1f,
            // Same press springs as everywhere else: firm in,
            // springy back (see Motion).
            animationSpec = if (fabPressed) Motion.PressInSpring
            else Motion.PressOutSpring,
            label = "fabPressScale"
        )
        // No solid disc behind the FAB: a background-colour ring
        // read as a black circle over the page. The 54dp box only
        // centres/scales the 48dp FAB (proportional to the 56dp
        // pill, not oversized); page shows around it. The FAB
        // itself carries a border (below) so it does not blend
        // into same-colour content behind it (user 2026-12-22:
        // over the primary "Add wallet" button the + circle
        // merged into it).
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(54.dp)
                .graphicsLayer {
                    scaleX = fabScale
                    scaleY = fabScale
                },
            contentAlignment = Alignment.Center
        ) {
            FloatingActionButton(
                onClick = fabClick,
                modifier = Modifier
                    .size(48.dp)
                    // Distinct rim (user 2026-12-22): onPrimary-
                    // Container is near-white mint in dark mode
                    // and deep ink in light mode (custom colour
                    // too), so the circle edge reads against
                    // the pill, the page, and same-primary
                    // buttons scrolling behind it. 1.5dp matches
                    // the pill border weight.
                    .border(
                        1.5.dp,
                        colors.onPrimaryContainer.copy(
                            alpha = if (dark) 0.90f else 0.55f
                        ),
                        CircleShape
                    ),
                shape = CircleShape,
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                interactionSource = fabInteraction,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.add_record),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomTabItem(
    tab: Tab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    // Selected tab: bright icon + label on the darker solid
    // sliding oval (drawn by BottomNavigation,
    // gliding between cells); the whole item shrinks slightly
    // under the finger instead of rippling.
    // Instant, not animated: animating the icon/label colour
    // recomposed every tab item on every animation frame. The
    // oval glide carries the motion, and the selected colour
    // snapping on reads as responsive.
    // Selected: bright onPrimaryContainer (near-white mint in
    // dark mode, deep primary ink in light) on the darker solid
    // oval, instead of mid-tone primary on a faint wash — the
    // icon and name read clearly and the selected tab is
    // unmistakable (user 2026-12-22).
    val contentColor = if (selected) colors.onPrimaryContainer
    else colors.onSurfaceVariant
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = if (pressed) Motion.PressInSpring
        else Motion.PressOutSpring,
        label = "tabPressScale"
    )
    // Selected icon sits a touch larger, easing between sizes
    // as the oval arrives/leaves. Layer transform only; the
    // label below does not move.
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = Motion.SelectSpring,
        label = "tabIconScale"
    )
    // Every tab cell is the same size (equal weights) and the
    // selected oval fills its cell evenly on all sides - the
    // MHUSIQ bubble proportion - instead of a small wrap or an
    // oversized ring. Icon and label stay balanced inside it.
    Box(
        modifier = modifier
            .heightIn(min = 50.dp, max = 78.dp)
            .padding(horizontal = 2.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(PillShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // No wash here any more: BottomNavigation draws the one
        // sliding selected oval behind all four cells.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = stringResource(tab.labelRes),
                tint = contentColor,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        // Read in the layer block: no recomposition
                        // of icon/label per animation frame.
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = stringResource(tab.labelRes),
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.Bold
                else FontWeight.SemiBold,
                color = contentColor,
                // Two lines at large font instead of a clipped
                // label; the pill grows (min heights above).
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class FabAction(
    val key: String,
    val labelRes: Int,
    val icon: ImageVector,
    val tint: Color,
    val background: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FabActionSheet(
    onDismiss: () -> Unit,
    onAction: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    // Content enter: title and the eight actions fade/rise in
    // with a short stagger while the sheet itself slides up
    // (Material3 runs the sheet slide; this only layers alpha +
    // translation on the already-composed plain rows, read in
    // graphicsLayer blocks, so opening never recomposes per
    // frame and the rows stay plain — no lazy grid).
    val reducedMotion = rememberReducedMotion()
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                1f,
                tween(300, easing = Motion.Decelerate)
            )
        }
    }
    val risePx = with(LocalDensity.current) { 14.dp.toPx() }
    // Every action gets its own clearly distinct hue at a
    // strength that stands off the sheet in both themes. The
    // old scheme reused surfaceVariant/onSurfaceVariant for
    // Scan/Paste/Bill and muted containers for the rest, so
    // the circles blended into the sheet background and were
    // hard to tell apart (device screenshot 46876). Dark
    // shades are lifted, light shades are saturated pastels;
    // each circle also gets a tinted outline below.
    val actions = remember(dark) { listOf(
        FabAction(
            "EXPENSE", R.string.fab_expense, Icons.Filled.ShoppingCart,
            if (dark) Color(0xFFFFB4A6) else Color(0xFFA62B1F),
            if (dark) Color(0xFF7A2A1E) else Color(0xFFF8CFC8)
        ),
        FabAction(
            "INCOME", R.string.fab_income, Icons.Filled.AttachMoney,
            if (dark) Color(0xFF8FE3B4) else Color(0xFF05603A),
            if (dark) Color(0xFF175C3A) else Color(0xFFBFE8D2)
        ),
        FabAction(
            "TRANSFER", R.string.fab_transfer, Icons.Filled.SwapHoriz,
            if (dark) Color(0xFF9CC2FF) else Color(0xFF2456A6),
            if (dark) Color(0xFF1E3A5F) else Color(0xFFC7DCF7)
        ),
        FabAction(
            "SCAN", R.string.fab_scan_receipt, Icons.Filled.CameraAlt,
            if (dark) Color(0xFFC9BFFF) else Color(0xFF5438B8),
            if (dark) Color(0xFF3D2E63) else Color(0xFFDCD2F7)
        ),
        FabAction(
            "PASTE", R.string.fab_paste_text, Icons.Filled.ContentPaste,
            if (dark) Color(0xFF8FD8E8) else Color(0xFF146B7D),
            if (dark) Color(0xFF23444D) else Color(0xFFC4E6EE)
        ),
        FabAction(
            "QUICK", R.string.fab_quick_consumable, Icons.Filled.Coffee,
            if (dark) Color(0xFFF5C66B) else Color(0xFF8A5A00),
            if (dark) Color(0xFF6B4A12) else Color(0xFFF7DFB2)
        ),
        FabAction(
            "BILL", R.string.fab_add_bill, Icons.Filled.Receipt,
            if (dark) Color(0xFFE8A9E0) else Color(0xFF8A2F7D),
            if (dark) Color(0xFF4A2E4F) else Color(0xFFF0D2EC)
        ),
        FabAction(
            "LOAN", R.string.fab_add_loan, Icons.Filled.AccountBalance,
            if (dark) Color(0xFF7FE0CE) else Color(0xFF0B6355),
            if (dark) Color(0xFF14524A) else Color(0xFFBFE6DE)
        )
    ) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.adaptiveSheetSize(),
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // One container step above the page surface so the
        // sheet itself separates from the background behind
        // it (was colors.surface, nearly the page tone).
        containerColor = colors.surfaceContainerHigh,
        tonalElevation = Depth.DialogElevation
    ) {
        Column(
            modifier = Modifier
                .adaptiveContentWidth(Sizes.SheetMaxWidth)
                // Scrollable so a short landscape window can
                // never clip the action rows off the bottom.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = stringResource(R.string.add_record),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = enterProgress.value
                        alpha = p
                        translationY = (1f - p) * risePx * 0.6f
                    },
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(16.dp))
            // Eight fixed actions: plain rows, not a lazy grid.
            // A LazyVerticalGrid + BoxWithConstraints measured
            // and composed during the sheet's opening animation
            // and made it stutter; rows of four compose in one
            // pass. Labels wrap to two lines on small phones.
            actions.chunked(4).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEachIndexed { columnIndex, action ->
                        val actionIndex = rowIndex * 4 + columnIndex
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Sizes.IconButtonSize)
                                .graphicsLayer {
                                    // Stagger: each action starts
                                    // 6% of the enter after the
                                    // previous and takes 58% to
                                    // settle; the last lands exactly
                                    // as the enter ends.
                                    val p = ((enterProgress.value -
                                        actionIndex * 0.06f) / 0.58f)
                                        .coerceIn(0f, 1f)
                                    alpha = p
                                    translationY = (1f - p) * risePx
                                }
                                // Press-scale, no ripple — same
                                // feedback as the rest of the app
                                // (was plain clickable).
                                .pressClickable(pressedScale = 0.94f) {
                                    onAction(action.key)
                                },
                            horizontalAlignment =
                                Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(action.background)
                                    // Tinted outline so the circle
                                    // edge reads against the sheet
                                    // even where hues are close.
                                    .border(
                                        width = 1.dp,
                                        color = action.tint.copy(
                                            alpha = if (dark) 0.55f else 0.40f
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription =
                                        stringResource(action.labelRes),
                                    tint = action.tint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(action.labelRes),
                                modifier = Modifier.fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    // Keep a short last row aligned to the grid.
                    repeat(4 - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
