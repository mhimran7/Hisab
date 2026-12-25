package com.hisabnest.app.ui.home

import com.hisabnest.app.ui.theme.Depth
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.dividerColor

import com.hisabnest.app.ui.common.CuedLazyColumn
import com.hisabnest.app.ui.common.ProfileAvatar
import com.hisabnest.app.ui.profiles.HomeProfileSwitcher
import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.animatedMinor
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.data.local.ConsumableItemEntity
import com.hisabnest.app.domain.InvestmentMath
import com.hisabnest.app.domain.ShoppingMath
import com.hisabnest.app.ui.life.ConsumableQuantityDialog
import com.hisabnest.app.ui.life.ConsumableTileGrid
import com.hisabnest.app.ui.life.LifeViewModel
import com.hisabnest.app.ui.life.rememberConsumableLogHandler
import com.hisabnest.app.data.local.WarrantyEntity
import com.hisabnest.app.domain.WarrantyMath
import com.hisabnest.app.domain.WarrantyStatus
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.life.WarrantyClaimDialog
import com.hisabnest.app.ui.life.WarrantyPhotoDialog
import com.hisabnest.app.ui.life.WarrantyStatusChip
import com.hisabnest.app.ui.life.resolveShopContact
import com.hisabnest.app.ui.life.warrantyDaysText
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.ui.common.walletIcon
import com.hisabnest.app.ui.common.walletCardColor
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.data.prefs.DEFAULT_HOME_SECTIONS
import com.hisabnest.app.data.prefs.normalizeHomeSections
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.BudgetUsage
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.ui.budgets.BudgetProgressBar
import com.hisabnest.app.ui.budgets.rememberNowOnResume
import com.hisabnest.app.ui.budgets.formatCycleRange
import com.hisabnest.app.ui.settings.CycleSettingsDialog
import com.hisabnest.app.ui.budgets.budgetStatus
import com.hisabnest.app.ui.budgets.budgetStatusColor
import com.hisabnest.app.ui.budgets.budgetUsedMinor
import com.hisabnest.app.ui.budgets.expenseEntries
import com.hisabnest.app.ui.budgets.parentMap
import com.hisabnest.app.data.repo.cardSummary
import com.hisabnest.app.data.repo.emiSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.data.repo.monthlyDebtPaymentMinor
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.computeCycleInsights
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.stats.HealthJar
import com.hisabnest.app.ui.stats.OverviewStat
import com.hisabnest.app.ui.stats.StatsCard
import com.hisabnest.app.ui.stats.healthBandRes
import com.hisabnest.app.ui.theme.HisabColors
import java.util.Calendar
import com.hisabnest.app.ui.common.AppAlertDialog

// Shared card shapes for the hot Home surfaces, hoisted so
// recomposition does not allocate a fresh shape per card.
private val HeroCardShape = RoundedCornerShape(26.dp)
private val HomeCardShape = RoundedCornerShape(18.dp)
private val TileShape = RoundedCornerShape(14.dp)
private val InnerPanelShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(999.dp)

@Composable
fun HomeScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    onOpenSettings: () -> Unit,
    onManageWallets: () -> Unit,
    onWalletDetail: (String) -> Unit,
    onAddWallet: (String?, String?) -> Unit,
    onAddRecord: (String) -> Unit,
    onHistory: () -> Unit,
    onRecordDetail: (String) -> Unit,
    onShortcut: (String) -> Unit = {},
    quickShortcuts: List<String> = com.hisabnest.app.data.prefs.DEFAULT_QUICK_SHORTCUTS,
    onQuickShortcutsChange: (List<String>) -> Unit = {},
    onAiHub: () -> Unit,
    cycleStartDay: Int = 1,
    weekendDays: Set<Int> = setOf(6, 7),
    weekStartDay: Int = 1,
    onCycleStartDayChange: (Int) -> Unit = {},
    onWeekStartDayChange: (Int) -> Unit = {},
    dashboardCards: List<String> = emptyList(),
    onDashboardCardsChange: (List<String>) -> Unit = {},
    homeSections: List<String> = DEFAULT_HOME_SECTIONS,
    onHomeSectionsChange: (List<String>) -> Unit = {},
    onBudgets: () -> Unit = {},
    onStats: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onRegulars: () -> Unit = {},
    onGoalDetail: (String) -> Unit = {},
    onGoals: () -> Unit = {},
    onLoans: () -> Unit = {},
    onEmi: () -> Unit = {},
    onCards: () -> Unit = {},
    profileName: String = "",
    profilePhotoUrl: String = "",
    mainCurrency: String = "BDT",
    onConsumables: () -> Unit = {},
    onInvestments: () -> Unit = {},
    onShopping: () -> Unit = {},
    onWarranty: () -> Unit = {},
    onMessage: (String) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState? = null,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val recent by financeViewModel.recentRecords.collectAsStateWithLifecycle()
    val consumableItems by lifeViewModel.consumableItems
        .collectAsStateWithLifecycle()
    val consumableLogs by lifeViewModel.consumableLogs
        .collectAsStateWithLifecycle()
    val enabledConsumables = remember(consumableItems) {
        consumableItems.filter { it.enabled }
    }
    var consumableQuantityTarget by remember {
        mutableStateOf<ConsumableItemEntity?>(null)
    }
    val logConsumable = rememberConsumableLogHandler(
        lifeViewModel, onMessage
    )
    // Derivations are remembered on their inputs: Home collects
    // ~18 flows at the top, so any emission (a consumable log, a
    // notification count) recomposes this body; without remember
    // every filter/summary/insight below reran each time.
    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    }
    val includedWallets = remember(visibleWallets) {
        visibleWallets.filter { it.wallet.includeInTotal }
    }
    // M7: prefer the profile main currency when a wallet uses it;
    // otherwise keep the previous first-wallet behaviour.
    val homeCurrency = remember(includedWallets, mainCurrency) {
        when {
            includedWallets.any { it.wallet.currency == mainCurrency } ->
                mainCurrency
            else -> includedWallets.firstOrNull()?.wallet?.currency
                ?: mainCurrency
        }
    }
    val totalMinor = remember(includedWallets, homeCurrency) {
        includedWallets
            .filter { it.wallet.currency == homeCurrency }
            .sumOf { it.balanceMinor }
    }
    val hasOtherCurrencies = remember(includedWallets, homeCurrency) {
        includedWallets.any { it.wallet.currency != homeCurrency }
    }
    val homeWalletCount = remember(includedWallets, homeCurrency) {
        includedWallets.count { it.wallet.currency == homeCurrency }
    }

    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val goals by financeViewModel.goals.collectAsStateWithLifecycle()
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val billOccurrences by financeViewModel.billOccurrences
        .collectAsStateWithLifecycle()
    val unreadNotifications by financeViewModel.unreadNotificationCount
        .collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val loanPayments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    val emiPlans by financeViewModel.emiPlans.collectAsStateWithLifecycle()
    val emiInstallments by financeViewModel.emiInstallments
        .collectAsStateWithLifecycle()
    val cardProfiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val now = rememberNowOnResume()
    val cycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val historyStart = remember(cycle, cycleStartDay) {
        MonthlyCycle.shift(cycle, cycleStartDay, -3).startMillis
    }
    val incomeFlow = remember(homeCurrency, cycle) {
        financeViewModel.incomeMinor(homeCurrency, cycle.startMillis, cycle.endInclusiveMillis)
    }
    val expenseFlow = remember(homeCurrency, cycle) {
        financeViewModel.expenseMinor(homeCurrency, cycle.startMillis, cycle.endInclusiveMillis)
    }
    val monthIncome by incomeFlow.collectAsStateWithLifecycle(initialValue = 0L)
    val monthExpense by expenseFlow.collectAsStateWithLifecycle(initialValue = 0L)
    val recordsFlow = remember(homeCurrency, historyStart, cycle) {
        financeViewModel.recordsInRange(homeCurrency, historyStart, cycle.endExclusiveMillis)
    }
    val splitsFlow = remember(homeCurrency, historyStart, cycle) {
        financeViewModel.splitsInRange(homeCurrency, historyStart, cycle.endExclusiveMillis)
    }
    val cycleRecords by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val cycleSplits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val overallBudget = remember(budgets, cycle, homeCurrency) {
        budgets.firstOrNull {
            it.scope == "OVERALL" &&
                it.periodStart == cycle.startMillis &&
                it.currency == homeCurrency
        }
    }
    val overallUsed = remember(
        overallBudget, cycleRecords, cycleSplits, categories
    ) {
        overallBudget?.let {
            budgetUsedMinor(it, cycleRecords, cycleSplits, categories)
        } ?: 0L
    }
    val daysLeft = remember(cycle, now) { cycle.daysLeftInclusive(now) }
    val billsById = remember(bills) { bills.associateBy { it.id } }
    val remainingPlannedBills = remember(
        billOccurrences, billsById, cycle, homeCurrency
    ) {
        billOccurrences
            .filter { occurrence ->
                occurrence.status == "UPCOMING" &&
                    occurrence.dueDate < cycle.endExclusiveMillis &&
                    billsById[occurrence.billId]?.currency ==
                        homeCurrency &&
                    billsById[occurrence.billId]?.active == true
            }
            .sumOf { billsById[it.billId]?.amountMinor ?: 0L }
    }
    val upcomingBill = remember(billOccurrences, billsById, now) {
        billOccurrences
            .filter { occurrence ->
                occurrence.status == "UPCOMING" &&
                    billsById[occurrence.billId]?.active == true &&
                    occurrence.dueDate <=
                        now + 7L * 24 * 60 * 60 * 1000
            }
            .minByOrNull { it.dueDate }
    }
    val loanSummaries = remember(loans, loanPayments) {
        loans.map { loanSummary(it, loanPayments) }
    }
    val emiSummaries = remember(emiPlans, emiInstallments) {
        emiPlans.map { emiSummary(it, emiInstallments) }
    }
    val cardSummaries = remember(cardProfiles, wallets, now) {
        val walletsById = wallets.associateBy { it.wallet.id }
        cardProfiles.mapNotNull { profile ->
            walletsById[profile.walletId]?.let { wallet ->
                cardSummary(
                    profile = profile,
                    walletName = wallet.wallet.name,
                    balanceMinor = wallet.balanceMinor,
                    computedStatementMinor =
                        kotlin.math.max(0L, -wallet.balanceMinor),
                    nowMillis = now
                )
            }
        }
    }
    val lentOutstanding = remember(loanSummaries, homeCurrency) {
        loanSummaries
            .filter {
                it.isActive && it.loan.direction == "GIVEN" &&
                    it.loan.currency == homeCurrency
            }
            .sumOf { it.outstandingPrincipalMinor }
    }
    val oweOutstanding = remember(loanSummaries, homeCurrency) {
        loanSummaries
            .filter {
                it.isActive && it.loan.direction == "TAKEN" &&
                    it.loan.currency == homeCurrency
            }
            .sumOf { it.outstandingPrincipalMinor }
    }
    val cardDues = remember(cardSummaries, homeCurrency) {
        cardSummaries
            .filter { it.profile.currency == homeCurrency }
            .sumOf { it.usedMinor }
    }
    val emiRemaining = remember(emiSummaries, homeCurrency) {
        emiSummaries
            .filter {
                it.plan.status == "ACTIVE" &&
                    it.plan.currency == homeCurrency
            }
            .sumOf { it.remainingTotalMinor }
    }
    val hasDebt = lentOutstanding > 0 || oweOutstanding > 0 ||
        cardDues > 0 || emiRemaining > 0
    val upcomingDebtDues = remember(
        emiInstallments, emiPlans, loanSummaries, cycle,
        homeCurrency, now
    ) {
        val emiPlansById = emiPlans.associateBy { it.id }
        emiInstallments
            .filter { installment ->
                installment.status == "UPCOMING" &&
                    installment.dueDate >= now &&
                    installment.dueDate < cycle.endExclusiveMillis &&
                    emiPlansById[installment.planId]
                        ?.let {
                            it.status == "ACTIVE" &&
                                it.currency == homeCurrency
                        } == true
            }
            .sumOf {
                it.principalMinor + it.interestMinor + it.feeMinor
            } +
            loanSummaries
                .filter { summary ->
                    summary.isActive &&
                        summary.loan.direction == "TAKEN" &&
                        summary.loan.currency == homeCurrency &&
                        summary.nextDueMillis != null &&
                        summary.nextDueMillis >= now &&
                        summary.nextDueMillis <
                            cycle.endExclusiveMillis
                }
                .sumOf { it.nextInstallmentMinor }
    }
    // The single most expensive derivation on Home (several
    // passes over four cycles of records); previously it reran
    // on every recomposition from any of the collected flows.
    val insights = remember(
        cycleRecords, cycleSplits, categories, budgets, wallets,
        homeCurrency, cycle, cycleStartDay, weekendDays, totalMinor,
        now, remainingPlannedBills, upcomingDebtDues,
        loanSummaries, emiSummaries, cardSummaries, hasDebt
    ) {
        computeCycleInsights(
        records = cycleRecords,
        splits = cycleSplits,
        categories = categories,
        budgets = budgets,
        wallets = wallets,
        currency = homeCurrency,
        cycle = cycle,
        cycleStartDay = cycleStartDay,
        weekendDays = weekendDays,
        totalBalanceMinor = totalMinor,
        nowMillis = now,
        remainingPlannedBillsMinor = remainingPlannedBills + upcomingDebtDues,
        monthlyDebtPaymentMinor = monthlyDebtPaymentMinor(
            loanSummaries, emiSummaries, cardSummaries, homeCurrency
        ),
            hasDebt = hasDebt
        )
    }
    // Computed once here; previously topCategorySpend ran inside
    // every dashboard card item, once per card.
    val topCategories = remember(
        cycleRecords, cycleSplits, categories, cycle
    ) {
        topCategorySpend(cycleRecords, cycleSplits, categories, cycle)
    }
    var showArrange by rememberSaveable { mutableStateOf(false) }
    var showShortcutMore by rememberSaveable { mutableStateOf(false) }
    var showCycleSettings by rememberSaveable { mutableStateOf(false) }
    // One combined list: Home sections and dashboard cards
    // together (legacy stored values expand in normalize).
    val arrangedSections = remember(homeSections, dashboardCards) {
        normalizeHomeSections(homeSections.joinToString(","), dashboardCards)
    }
    val hideWalletMessage = stringResource(R.string.hide_wallet)
    // Tablet / landscape: cap the content column at 840dp and centre
    // it with side padding instead of stretching cards edge to edge.
    val homeSidePadding = maxOf(
        18, (LocalConfiguration.current.screenWidthDp - 840) / 2
    ).dp

    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = homeSidePadding, end = homeSidePadding,
            top = 16.dp, bottom = Sizes.BottomBarClearance
        ),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item(key = "home_header", contentType = "home_header") {
            HomeHeader(
                nowMillis = now,
                onOpenSettings = onOpenSettings,
                unreadNotifications = unreadNotifications,
                onNotifications = onNotifications,
                profileName = profileName,
                profilePhotoUrl = profilePhotoUrl,
                onAiHub = onAiHub,
                financeViewModel = financeViewModel,
                onMessage = onMessage
            )
        }
        arrangedSections.forEach { entry ->
            val sectionKey = entry.substringBefore("=")
            val sectionVisible = entry.substringAfter("=", "1") != "0"
            if (sectionVisible) {
                when (sectionKey) {
                    "balance" -> {
                            item(key = "section_balance", contentType = "section_balance") {
                                if (!walletsLoaded) {
                                    Box(
                                        Modifier.fillMaxWidth().height(120.dp),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator() }
                                } else BalanceCard(
                                    totalMinor = totalMinor,
                                    currency = homeCurrency,
                                    walletCount = homeWalletCount,
                                    monthIncome = monthIncome,
                                    monthExpense = monthExpense,
                                    hasOtherCurrencies = hasOtherCurrencies,
                                    hideBalance = hideBalance,
                                    onToggleHideBalance = onToggleHideBalance,
                                    overallBudget = overallBudget,
                                    overallUsedMinor = overallUsed,
                                    daysLeft = daysLeft,
                                    onBudgetClick = onBudgets,
                                    onTotalClick = onManageWallets,
                                    onIncomeClick = onHistory,
                                    onExpenseClick = onHistory,
                                    cycle = cycle,
                                    cycleStartDay = cycleStartDay,
                                    onCycleClick = { showCycleSettings = true }
                                )
                            }
                    }
                    "wallets" -> {
                            item(key = "section_wallets_header", contentType = "section_wallets_header") {
                                HomeSectionHeader(
                                    title = stringResource(R.string.home_my_wallets),
                                    action = stringResource(R.string.manage_arrow),
                                    onAction = onManageWallets
                                )
                            }
                            item(key = "section_wallets", contentType = "section_wallets") {
                                if (!walletsLoaded && visibleWallets.isEmpty()) {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator() }
                                } else if (visibleWallets.isEmpty()) {
                                    EmptyWallets(onAddWallet = onAddWallet)
                                } else {
                                    WalletStack(
                                        wallets = visibleWallets,
                                        hideBalance = hideBalance,
                                        onWalletDetail = onWalletDetail,
                                        onManageWallets = onManageWallets,
                                        onHideWallet = { item ->
                                            financeViewModel.setWalletHidden(item.wallet, true)
                                            onMessage(hideWalletMessage + ": " + item.wallet.name)
                                        }
                                    )
                                }
                            }
                    }
                    "quick_actions" -> {
                            item(key = "section_quick_actions", contentType = "section_quick_actions") { QuickActions(onAddRecord = onAddRecord) }
                    }
                    "quick_log" -> {
                            if (enabledConsumables.isNotEmpty()) {
                                item(key = "section_quick_log_header", contentType = "section_quick_log_header") {
                                    HomeSectionHeader(
                                        title = stringResource(R.string.home_consumables),
                                        action = stringResource(R.string.view_all),
                                        onAction = onConsumables
                                    )
                                }
                                item(key = "section_quick_log", contentType = "section_quick_log") {
                                    ConsumableTileGrid(
                                        items = enabledConsumables,
                                        logs = consumableLogs,
                                        hideBalance = hideBalance,
                                        onTap = { logConsumable(it, 1000L) },
                                        onLongPress = { consumableQuantityTarget = it }
                                    )
                                }
                            }
                    }
                    "bills" -> {
                            if (upcomingBill != null) {
                                val bill = billsById[upcomingBill.billId]
                                if (bill != null) {
                                    item(key = "section_bills", contentType = "section_bills") {
                                        val daysUntil = com.hisabnest.app.domain.BillSchedule
                                            .daysUntilDue(upcomingBill.dueDate, now)
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .pressClickable(onClick = onRegulars),
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface,
                            border = cardBorder()
                        ) {
                                            Row(
                                                modifier = Modifier.padding(
                                                    horizontal = 16.dp, vertical = 12.dp
                                                ),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            HisabColors.Warning.copy(alpha = 0.16f)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "!",
                                                        fontWeight = FontWeight.Bold,
                                                        color = HisabColors.Warning
                                                    )
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = bill.name + " " + (bill.amountMinor?.let {
                                                            Money(it, bill.currency)
                                                                .display(hideBalance)
                                                        } ?: ""),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = when {
                                                            daysUntil < 0 ->
                                                                stringResource(R.string.overdue)
                                                            daysUntil == 0 ->
                                                                stringResource(R.string.due_today)
                                                            daysUntil == 1 ->
                                                                stringResource(R.string.due_tomorrow)
                                                            else -> stringResource(
                                                                R.string.due_in_days, daysUntil
                                                            )
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme
                                                            .onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), onClick = onRegulars,
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = Sizes.ButtonPadding
                                                ) {
                                                    Text(
                                                        stringResource(R.string.pay),
                                                        modifier = Modifier.widthIn(max = 110.dp),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                    "goals" -> {
                            if (goals.isNotEmpty()) {
                                item(key = "section_goals_header", contentType = "section_goals_header") {
                                    HomeSectionHeader(
                                        title = stringResource(R.string.goals_title),
                                        action = stringResource(R.string.view_all),
                                        onAction = onGoals
                                    )
                                }
                                item(key = "section_goals", contentType = "section_goals") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        goals.take(2).forEach { item ->
                                            val percent = com.hisabnest.app.domain.GoalMath
                                                .progressPercent(item.savedMinor, item.goal.targetMinor)
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable { onGoalDetail(item.goal.id) },
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surface,
                            border = cardBorder()
                        ) {
                                                Column(Modifier.padding(14.dp)) {
                                                    Text(
                                                        text = item.goal.name,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = stringResource(
                                                            R.string.goal_saved_of,
                                                            Money(item.savedMinor, item.goal.currency)
                                                                .display(hideBalance),
                                                            Money(
                                                                item.goal.targetMinor,
                                                                item.goal.currency
                                                            ).display(hideBalance)
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme
                                                            .onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(Modifier.height(8.dp))
                                                    com.hisabnest.app.ui.common.ThinProgressBar(
                                                        percent = percent,
                                                        color = parseColorHex(item.goal.colorHex)
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(
                                                        text = "${percent.toInt()}%",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme
                                                            .onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        if (goals.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                    }
                    "debts" -> {
                            if (hasDebt) {
                                item(key = "section_debts", contentType = "section_debts") {
                                    DebtsSummaryCard(
                                        currency = homeCurrency,
                                        hideBalance = hideBalance,
                                        lentOutstanding = lentOutstanding,
                                        oweOutstanding = oweOutstanding,
                                        cardDues = cardDues,
                                        emiRemaining = emiRemaining,
                                        onLoans = onLoans,
                                        onEmi = onEmi,
                                        onCards = onCards
                                    )
                                }
                            }
                    }
                    "recent" -> {
                            item(key = "section_recent_header", contentType = "section_recent_header") {
                                HomeSectionHeader(
                                    title = stringResource(R.string.recent),
                                    action = stringResource(R.string.history_arrow),
                                    onAction = onHistory
                                )
                            }
                            item(key = "section_recent", contentType = "section_recent") {
                                if (!walletsLoaded && recent.isEmpty()) {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator() }
                                } else if (recent.isEmpty()) {
                                    EmptyStateCard(
                                        icon = Icons.Filled.Receipt,
                                        title = stringResource(R.string.no_records_title),
                                        message = stringResource(R.string.no_records_message),
                                        cta = stringResource(R.string.history_empty_cta),
                                        onCta = { onAddRecord("EXPENSE") }
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                            border = cardBorder()
                        ) {
                                        Column {
                                            recent.forEachIndexed { index, row ->
                                                RecordRow(
                                                    row = row,
                                                    hidden = hideBalance,
                                                    onClick = { onRecordDetail(row.record.id) }
                                                )
                                                if (index != recent.lastIndex) {
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(start = 66.dp, end = 14.dp),
                                                        color = dividerColor()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                    "shortcuts" -> {
                            item(key = "section_shortcuts", contentType = "section_shortcuts") {
                                QuickShortcutsSection(
                                    selectedKeys = quickShortcuts,
                                    onShortcut = onShortcut,
                                    onMore = { showShortcutMore = true }
                                )
                            }
                    }
                    else -> {
                            // Dashboard cards live in the same
                            // combined list as the sections now.
                            if (sectionKey.startsWith("card_")) {
                                val cardKey = sectionKey.removePrefix("card_")
                                item(key = "dashboard_$cardKey", contentType = "dashboard_$cardKey") {
                                    DashboardCard(
                                        cardKey = cardKey,
                                        currency = homeCurrency,
                                        hideBalance = hideBalance,
                                        monthIncome = monthIncome,
                                        monthExpense = monthExpense,
                                        overallBudget = overallBudget,
                                        overallUsedMinor = overallUsed,
                                        daysLeft = daysLeft,
                                        insights = insights,
                                        topCategories = topCategories,
                                        categories = categories,
                                        onBudgets = onBudgets,
                                        onStats = onStats,
                                        lentOutstanding = lentOutstanding,
                                        oweOutstanding = oweOutstanding,
                                        cardDues = cardDues,
                                        emiRemaining = emiRemaining,
                                        onLoans = onLoans,
                                        onEmi = onEmi,
                                        onCards = onCards,
                                        lifeViewModel = lifeViewModel,
                                        onConsumables = onConsumables,
                                        onInvestments = onInvestments,
                                        onShopping = onShopping,
                                        onWarranty = onWarranty,
                                        financeViewModel = financeViewModel,
                                        onMessage = onMessage
                                    )
                                }
                            }
                    }
                }
            }
        }
        item(key = "home_arrange", contentType = "home_arrange") {
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .pressClickable(onClick = { showArrange = true }),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = cardBorder()
            ) {
                Row(
                    modifier = Modifier.heightIn(min = Sizes.RowHeight).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.arrange_home),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

    }

    consumableQuantityTarget?.let { item ->
        ConsumableQuantityDialog(
            item = item,
            onDismiss = { consumableQuantityTarget = null },
            onConfirm = { quantity ->
                consumableQuantityTarget = null
                logConsumable(item, quantity)
            }
        )
    }
    if (showCycleSettings) {
        CycleSettingsDialog(
            cycleStartDay = cycleStartDay,
            weekStartDay = weekStartDay,
            weekendDays = weekendDays,
            onCycleStartDayChange = onCycleStartDayChange,
            onWeekStartDayChange = onWeekStartDayChange,
            onDismiss = { showCycleSettings = false }
        )
    }
    if (showArrange) {
        ArrangeHomeDialog(
            sections = arrangedSections,
            dashboardCards = dashboardCards,
            onDismiss = { showArrange = false },
            onSectionsChange = onHomeSectionsChange,
            onDashboardCardsChange = onDashboardCardsChange
        )
    }
    if (showShortcutMore) {
        QuickShortcutsMoreDialog(
            selectedKeys = quickShortcuts,
            onDismiss = { showShortcutMore = false },
            onSelectedChange = onQuickShortcutsChange,
            onShortcut = { key ->
                showShortcutMore = false
                onShortcut(key)
            }
        )
    }
}

/**
 * Original Home header, premium finish: greeting over the profile
 * name on the left; AI (sparkles) and notification bell glass
 * buttons on the right. Name opens Settings (profile lives there).
 */
@Composable
private fun HomeHeader(
    nowMillis: Long = System.currentTimeMillis(),
    onOpenSettings: () -> Unit,
    unreadNotifications: Int = 0,
    onNotifications: () -> Unit = {},
    profileName: String = "",
    profilePhotoUrl: String = "",
    onAiHub: () -> Unit = {},
    financeViewModel: FinanceViewModel? = null,
    onMessage: (String) -> Unit = {}
) {
    val hour = remember(nowMillis) {
        Calendar.getInstance()
            .apply { timeInMillis = nowMillis }
            .get(Calendar.HOUR_OF_DAY)
    }
    val greetingRes = when (hour) {
        in 4..11 -> R.string.good_morning
        in 12..16 -> R.string.good_afternoon
        in 17..21 -> R.string.good_evening
        else -> R.string.good_night
    }
    // Time-of-day icon beside the greeting: morning sun,
    // afternoon sun, evening sunset, night moon.
    val greetingIcon = when (hour) {
        in 4..16 -> Icons.Filled.WbSunny
        in 17..21 -> Icons.Filled.WbTwilight
        else -> Icons.Filled.DarkMode
    }
    val greetingIconTint = when (hour) {
        in 4..11 -> Color(0xFFF2A93B)
        in 12..16 -> Color(0xFFF97316)
        in 17..21 -> Color(0xFFFF7A59)
        else -> Color(0xFF8FA8FF)
    }
    val displayName = profileName.ifBlank {
        stringResource(R.string.set_your_name)
    }
    Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Profile photo beside the name (Google picture when signed
        // in, initial-letter fallback otherwise); tap opens Settings.
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pressClickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            ProfileAvatar(
                photoUrl = profilePhotoUrl,
                name = displayName,
                size = 46.dp,
                cornerRadius = 23.dp,
                fallbackBackground = MaterialTheme.colorScheme.primary,
                fallbackTextColor = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Column(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .pressClickable(onClick = onOpenSettings)
                .padding(vertical = 2.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = greetingIcon,
                    contentDescription = null,
                    tint = greetingIconTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(greetingRes),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = displayName,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
          }
        }
        HeaderIconButton(
            Icons.Filled.AutoAwesome,
            stringResource(R.string.ai_home_card_title),
            onAiHub
        )
        Spacer(Modifier.width(8.dp))
        Box {
            HeaderIconButton(
                Icons.Filled.Notifications,
                stringResource(R.string.notifications),
                onNotifications
            )
            if (unreadNotifications > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unreadNotifications > 9) {
                            "9+"
                        } else {
                            unreadNotifications.toString()
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onError,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
    if (financeViewModel != null) {
        Spacer(Modifier.height(8.dp))
        // Active-profile switcher chip (Personal/Business/...), full
        // width row so the profile name is never squeezed out.
        HomeProfileSwitcher(
            financeViewModel = financeViewModel,
            onMessage = onMessage
        )
    }
    }
}

@Composable
private fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(Sizes.IconButtonSize).pressClickable(onClick = onClick),
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Compact Home section header: title left, action as a small tinted
 * pill with its text centred (chip centering kept app-wide).
 */
@Composable
private fun HomeSectionHeader(
    title: String,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (action != null) {
            val headerColors = MaterialTheme.colorScheme
            val actionBorder = remember(headerColors) {
                BorderStroke(
                    1.dp,
                    headerColors.primary.copy(alpha = 0.35f)
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = Sizes.ChipHeight)
                    .clip(PillShape)
                    .background(headerColors.primaryContainer)
                    .border(actionBorder, PillShape)
                    .pressClickable(onClick = onAction)
                    .padding(Sizes.ChipPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = action,
                    modifier = Modifier.widthIn(max = 150.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Balance card (original design, premium glass finish): soft teal
 * tint over the surface in both themes, total balance, this cycle's income /
 * expense / safe-today, and the overall budget bar (or the
 * set-a-budget prompt). Eye toggles hide-balance; budget area opens
 * Budgets, exactly as before.
 */
@Composable
private fun BalanceCard(
    totalMinor: Long,
    currency: String,
    walletCount: Int,
    monthIncome: Long,
    monthExpense: Long,
    hasOtherCurrencies: Boolean,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    overallBudget: com.hisabnest.app.data.local.BudgetEntity? = null,
    overallUsedMinor: Long = 0L,
    daysLeft: Int = 0,
    onBudgetClick: () -> Unit = {},
    onTotalClick: () -> Unit = {},
    onIncomeClick: () -> Unit = {},
    onExpenseClick: () -> Unit = {},
    cycle: com.hisabnest.app.domain.CycleRange? = null,
    cycleStartDay: Int = 1,
    onCycleClick: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    // Emerald Glass: a richer emerald wash at the top-left
    // sheening down through the glass surface to a soft tint at
    // the bottom-right. Every stop is pre-blended opaque with
    // lerp from the theme tokens, so a custom accent colour
    // flows through automatically and no translucent layer
    // forces alpha blending of the whole card while scrolling.
    val heroGradient = remember(colors) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to lerp(colors.primaryContainer, colors.primary, 0.18f),
                0.42f to lerp(colors.primaryContainer, colors.surface, 0.38f),
                0.78f to colors.surface,
                1f to lerp(colors.secondaryContainer, colors.surface, 0.55f)
            )
        )
    }
    // Glass edge: outline warmed toward the accent so the card
    // rim reads as tinted glass, not a grey hairline.
    val heroBorder = remember(colors) {
        BorderStroke(1.dp, lerp(colors.outline, colors.primary, 0.38f))
    }
    val innerPanelColor = remember(colors) {
        lerp(colors.primaryContainer, colors.surface, 0.45f)
    }
    val innerPanelBorder = remember(colors) {
        BorderStroke(1.dp, lerp(colors.outline, colors.primary, 0.28f))
    }
    // Formatted once per cycle / amount change, not on every
    // recomposition of the card.
    val cycleRangeText = remember(cycle) {
        cycle?.let { formatCycleRange(it) } ?: ""
    }
    val incomeText = remember(monthIncome, currency, hideBalance) {
        Money(monthIncome, currency).display(hideBalance)
    }
    val expenseText = remember(monthExpense, currency, hideBalance) {
        Money(monthExpense, currency).display(hideBalance)
    }
    val safeTodayText = remember(
        overallBudget, overallUsedMinor, daysLeft, currency, hideBalance
    ) {
        if (overallBudget != null) {
            Money(
                BudgetMath.dailyAllowanceMinor(
                    overallUsedMinor,
                    overallBudget.limitMinor,
                    daysLeft
                ),
                currency
            ).display(hideBalance)
        } else {
            "—"
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = colors.surface,
        contentColor = colors.onSurface,
        border = heroBorder
    ) {
        Box(Modifier.background(heroGradient)) {
            // Soft glass sheen circles, top-right, kept subtle.
            val sheenStrong = remember(colors) {
                colors.primary.copy(alpha = 0.13f)
            }
            val sheenSoft = remember(colors) {
                colors.primary.copy(alpha = 0.08f)
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-46).dp)
                    .size(128.dp)
                    .clip(CircleShape)
                    .background(sheenStrong)
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = (-30).dp)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(sheenSoft)
            )
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (cycle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .pressClickable(onClick = onCycleClick)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (cycleStartDay == 1) {
                                stringResource(R.string.calendar_month) + " · " +
                                    cycleRangeText
                            } else {
                                stringResource(R.string.custom_cycle) + " · " +
                                    cycleRangeText
                            },
                            // Weighted but not filling: the date
                            // takes only its natural width (wrapping
                            // within the space left after the
                            // chevron and days-left text on narrow
                            // screens), so the chevron + days-left
                            // sit right beside the date with no
                            // extra gap between them. Same 12sp
                            // as the Total balance label below.
                            modifier = Modifier.weight(1f, fill = false),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = stringResource(R.string.cycle_settings),
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = if (daysLeft == 1) stringResource(R.string.day_left_one)
                            else stringResource(R.string.days_left_count, daysLeft),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.total_balance) + " · " +
                            stringResource(if (walletCount == 1) R.string.wallet_count_one else R.string.wallets_count, walletCount),
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    // Compact eye: 40dp tap target, smaller
                    // 30dp visual circle + 16dp icon inside.
                    Box(
                        modifier = Modifier
                            .size(Sizes.IconButtonSize)
                            .pressClickable(onClick = onToggleHideBalance),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.primaryContainer)
                                .border(innerPanelBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hideBalance) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = stringResource(
                                    if (hideBalance) {
                                        R.string.show_balance
                                    } else {
                                        R.string.hide_balance
                                    }
                                ),
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                AnimatedTotalText(
                    totalMinor = totalMinor,
                    currency = currency,
                    hideBalance = hideBalance,
                    onClick = onTotalClick
                )
                if (hasOtherCurrencies) {
                    Text(
                        text = stringResource(R.string.other_currencies_note),
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                // This-cycle stats in a glass inner panel.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(InnerPanelShape)
                        .background(innerPanelColor)
                        .border(innerPanelBorder, InnerPanelShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.this_cycle),
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth()) {
                        BalanceStat(
                            stringResource(R.string.income),
                            incomeText,
                            HisabColors.Income,
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .pressClickable(onClick = onIncomeClick)
                                .padding(vertical = 4.dp)
                        )
                        BalanceStat(
                            stringResource(R.string.expense),
                            expenseText,
                            HisabColors.Expense,
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .pressClickable(onClick = onExpenseClick)
                                .padding(vertical = 4.dp)
                        )
                        BalanceStat(
                            stringResource(R.string.safe_today),
                            safeTodayText,
                            HisabColors.Warning,
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .pressClickable(onClick = onBudgetClick)
                                .padding(vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (overallBudget != null) {
                    val percent = BudgetMath.percentUsed(
                        overallUsedMinor, overallBudget.limitMinor
                    )
                    val status = budgetStatus(overallBudget, overallUsedMinor)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .pressClickable(onClick = onBudgetClick)
                            .padding(vertical = 2.dp)
                    ) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(
                                    R.string.budget_percent_used, percent.toInt()
                                ),
                                modifier = Modifier.weight(1f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (status ==
                                    com.hisabnest.app.domain.BudgetStatus.OVER
                                ) {
                                    stringResource(
                                        R.string.budget_over_by,
                                        Money(
                                            BudgetMath.overspentByMinor(
                                                overallUsedMinor,
                                                overallBudget.limitMinor
                                            ),
                                            currency
                                        ).display(hideBalance)
                                    )
                                } else {
                                    stringResource(
                                        R.string.budget_left,
                                        Money(
                                            BudgetMath.remainingMinor(
                                                overallUsedMinor,
                                                overallBudget.limitMinor
                                            ),
                                            currency
                                        ).display(hideBalance)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            val fractionTarget = (percent / 100.0)
                                .coerceIn(0.0, 1.0).toFloat()
                            val fraction by animateFloatAsState(
                                targetValue = fractionTarget,
                                animationSpec = tween(350),
                                label = "budgetProgress"
                            )
                            // Width, not graphicsLayer scaleX:
                            // scaling also squashed the corner
                            // radius (4dp * 0.11 at 11% used),
                            // so the fill's left end looked
                            // square/clipped instead of rounded.
                            if (fraction > 0f) Box(
                                Modifier
                                    .fillMaxWidth(fraction)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (status ==
                                            com.hisabnest.app.domain
                                                .BudgetStatus.OVER
                                        ) {
                                            HisabColors.ExpenseGraphic
                                        } else {
                                            colors.primary
                                        }
                                    )
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TileShape)
                            .background(innerPanelColor)
                            .border(innerPanelBorder, TileShape)
                            .pressClickable(onClick = onBudgetClick)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.set_budget),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.set_budget_message
                                ),
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.primary)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.add),
                                modifier = Modifier.widthIn(max = 96.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Isolated so the count animation recomposes only this text,
 * not the whole balance card, on every animation frame.
 */
@Composable
private fun AnimatedTotalText(
    totalMinor: Long,
    currency: String,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val animatedTotal = animatedMinor(totalMinor)
    val totalText = Money(
        if (hideBalance) totalMinor else animatedTotal, currency
    ).display(hideBalance)
    Text(
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .pressClickable(onClick = onClick),
        text = totalText,
        fontSize = when {
            totalText.length > 20 -> 24.sp
            totalText.length > 15 -> 30.sp
            totalText.length > 11 -> 36.sp
            else -> 40.sp
        },
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun BalanceStat(
    label: String,
    amount: String,
    dotColor: Color,
    modifier: Modifier
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = amount,
            fontSize = when {
                amount.length > 16 -> 11.sp
                amount.length > 12 -> 13.sp
                else -> 15.sp
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActions(onAddRecord: (String) -> Unit) {
    val currentOnAddRecord = rememberUpdatedState(onAddRecord)
    val onExpense = remember {
        { currentOnAddRecord.value("EXPENSE") }
    }
    val onIncome = remember {
        { currentOnAddRecord.value("INCOME") }
    }
    val onTransfer = remember {
        { currentOnAddRecord.value("TRANSFER") }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickActionTile(
            Icons.Filled.ShoppingCart,
            stringResource(R.string.fab_expense),
            HisabColors.ExpenseGraphic,
            onExpense,
            Modifier.weight(1f)
        )
        QuickActionTile(
            Icons.Filled.AttachMoney,
            stringResource(R.string.fab_income),
            HisabColors.IncomeGraphic,
            onIncome,
            Modifier.weight(1f)
        )
        QuickActionTile(
            Icons.Filled.SwapHoriz,
            stringResource(R.string.fab_transfer),
            HisabColors.Transfer,
            onTransfer,
            Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val tileSurface = MaterialTheme.colorScheme.surface
    val tileDark = HisabColors.dark
    val tileGradient = remember(tint, tileSurface, tileDark) {
        Brush.linearGradient(
            listOf(
                lerp(tint, tileSurface, if (tileDark) 0.72f else 0.86f),
                lerp(tint, tileSurface, if (tileDark) 0.86f else 0.94f)
            )
        )
    }
    val tileBorder = remember(tint) {
        BorderStroke(1.dp, tint.copy(alpha = 0.38f))
    }
    Surface(
        modifier = modifier
            .heightIn(min = Sizes.ButtonHeight)
            .clip(TileShape)
            .pressClickable(onClick = onClick),
        shape = TileShape,
        color = tileSurface,
        border = tileBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(tileGradient)
                .heightIn(min = Sizes.ButtonHeight)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false)
                    .padding(vertical = 6.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** One feature that can sit in the Quick shortcuts box. */
private data class QuickShortcutItem(
    val key: String,
    val icon: ImageVector,
    val labelRes: Int
)

private val QUICK_SHORTCUT_ITEMS = listOf(
    QuickShortcutItem("calculators", Icons.Filled.Calculate, R.string.calculators),
    QuickShortcutItem("import", Icons.Filled.FileUpload, R.string.import_title),
    QuickShortcutItem("categories", Icons.Filled.Category, R.string.categories),
    QuickShortcutItem("templates", Icons.Filled.ContentCopy, R.string.templates),
    QuickShortcutItem("contacts", Icons.Filled.Person, R.string.life_contacts),
    QuickShortcutItem("labels", Icons.Filled.Label, R.string.life_labels),
    QuickShortcutItem("warranty", Icons.Filled.VerifiedUser, R.string.life_warranty),
    QuickShortcutItem("trash", Icons.Filled.Delete, R.string.trash),
    QuickShortcutItem("wallets", Icons.Filled.AccountBalanceWallet, R.string.wallets),
    QuickShortcutItem("budgets", Icons.Filled.BarChart, R.string.budgets),
    QuickShortcutItem("goals", Icons.Filled.EmojiEvents, R.string.goals_title),
    QuickShortcutItem("loans", Icons.Filled.Handshake, R.string.loans_title),
    QuickShortcutItem("emi", Icons.Filled.ReceiptLong, R.string.emi_title),
    QuickShortcutItem("cards", Icons.Filled.CreditCard, R.string.credit_cards),
    QuickShortcutItem("dps", Icons.Filled.Savings, R.string.dps_title),
    QuickShortcutItem("export", Icons.Filled.FileDownload, R.string.export_title),
    QuickShortcutItem("backup", Icons.Filled.Backup, R.string.backup_title),
    QuickShortcutItem("notifications", Icons.Filled.Notifications, R.string.notification_center),
    QuickShortcutItem("consumables", Icons.Filled.Coffee, R.string.life_consumables),
    QuickShortcutItem("investments", Icons.Filled.ShowChart, R.string.life_investments),
    QuickShortcutItem("shopping", Icons.Filled.ShoppingCart, R.string.life_shopping),
    QuickShortcutItem("invoices", Icons.Filled.ReceiptLong, R.string.life_invoices),
    QuickShortcutItem("loyalty", Icons.Filled.CardMembership, R.string.life_loyalty),
    QuickShortcutItem("receipts", Icons.Filled.Receipt, R.string.life_receipts),
    QuickShortcutItem("places", Icons.Filled.Place, R.string.life_places),
    QuickShortcutItem("ai", Icons.Filled.AutoAwesome, R.string.ai_advisor)
)

/**
 * Colour pair for a shortcut icon, matching the centre +
 * menu: every feature gets its own distinct hue (lifted
 * tint on a deep shade in dark theme, saturated tint on a
 * pastel in light) inside a tinted circle, instead of every
 * icon sharing the theme primary. The default seven plus
 * More are all different colours, as in the + menu.
 */
private fun quickShortcutColors(
    key: String,
    dark: Boolean
): Pair<Color, Color> = when (key) {
    "calculators", "ai" ->
        if (dark) Color(0xFFC9BFFF) to Color(0xFF3D2E63)
        else Color(0xFF5438B8) to Color(0xFFDCD2F7)
    "import", "export", "backup" ->
        if (dark) Color(0xFF8FD8E8) to Color(0xFF23444D)
        else Color(0xFF146B7D) to Color(0xFFC4E6EE)
    "categories", "shopping", "consumables" ->
        if (dark) Color(0xFFF5C66B) to Color(0xFF6B4A12)
        else Color(0xFF8A5A00) to Color(0xFFF7DFB2)
    "templates", "invoices", "receipts", "emi" ->
        if (dark) Color(0xFFE8A9E0) to Color(0xFF4A2E4F)
        else Color(0xFF8A2F7D) to Color(0xFFF0D2EC)
    "contacts", "places", "notifications" ->
        if (dark) Color(0xFF9CC2FF) to Color(0xFF1E3A5F)
        else Color(0xFF2456A6) to Color(0xFFC7DCF7)
    "labels", "loyalty", "loans" ->
        if (dark) Color(0xFF7FE0CE) to Color(0xFF14524A)
        else Color(0xFF0B6355) to Color(0xFFBFE6DE)
    "warranty", "goals", "dps", "investments" ->
        if (dark) Color(0xFF8FE3B4) to Color(0xFF175C3A)
        else Color(0xFF05603A) to Color(0xFFBFE8D2)
    // trash, wallets, budgets, cards and More: warm coral,
    // the eighth + menu hue, so More differs from neighbours.
    else ->
        if (dark) Color(0xFFFFB4A6) to Color(0xFF7A2A1E)
        else Color(0xFFA62B1F) to Color(0xFFF8CFC8)
}

/**
 * Quick shortcuts box: 4 columns x 2 rows. The first seven
 * chosen features fill the box in the user's order and More
 * is always the last tile of the second row; More opens every
 * feature plus add/arrange. Empty slots keep More in place
 * when fewer than seven are chosen. Shown/hidden and moved
 * as one section from Arrange Home ("shortcuts").
 */
@Composable
private fun QuickShortcutsSection(
    selectedKeys: List<String>,
    onShortcut: (String) -> Unit,
    onMore: () -> Unit
) {
    val byKey = remember { QUICK_SHORTCUT_ITEMS.associateBy { it.key } }
    val shown = selectedKeys.mapNotNull { byKey[it] }.take(7)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HomeSectionHeader(title = stringResource(R.string.section_shortcuts))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = HomeCardShape,
            color = MaterialTheme.colorScheme.surface,
            border = cardBorder()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Row 1: first four chosen features.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (slot in 0 until 4) {
                        val item = shown.getOrNull(slot)
                        if (item != null) {
                            ShortcutTile(
                                colorKey = item.key,
                                icon = item.icon,
                                label = stringResource(item.labelRes),
                                onClick = { onShortcut(item.key) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f).height(64.dp))
                        }
                    }
                }
                // Row 2: next three, then More last.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (slot in 4 until 7) {
                        val item = shown.getOrNull(slot)
                        if (item != null) {
                            ShortcutTile(
                                colorKey = item.key,
                                icon = item.icon,
                                label = stringResource(item.labelRes),
                                onClick = { onShortcut(item.key) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f).height(64.dp))
                        }
                    }
                    ShortcutTile(
                        colorKey = "more",
                        icon = Icons.Filled.MoreHoriz,
                        label = stringResource(R.string.quick_shortcuts_more),
                        onClick = onMore,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * More: every feature in one place. Chosen features are listed
 * first in their Home order - tap opens, arrows arrange which
 * comes after which, X removes from the box. The rest follow
 * with a + to add them. Changes save per profile at once.
 */
@Composable
private fun QuickShortcutsMoreDialog(
    selectedKeys: List<String>,
    onDismiss: () -> Unit,
    onSelectedChange: (List<String>) -> Unit,
    onShortcut: (String) -> Unit
) {
    val byKey = remember { QUICK_SHORTCUT_ITEMS.associateBy { it.key } }
    // Local copy first: the change callback persists
    // asynchronously, so rapid taps reading stale props would
    // overwrite the previous move (same as Arrange Home).
    var localSelected by remember {
        mutableStateOf(
            com.hisabnest.app.data.prefs.normalizeQuickShortcuts(
                selectedKeys.joinToString(",")
            )
        )
    }
    fun updateSelected(next: List<String>) {
        localSelected = next
        onSelectedChange(next)
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.section_shortcuts),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScrollWithCue(showScrollbar = false)
                    .animateContentSize(tween(200))
            ) {
                Text(
                    text = stringResource(R.string.quick_shortcuts_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.quick_shortcuts_on_home),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (localSelected.isEmpty()) {
                    Text(
                        text = stringResource(R.string.quick_shortcuts_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                localSelected.forEachIndexed { index, key ->
                    val item = byKey[key] ?: return@forEachIndexed
                    val label = stringResource(item.labelRes)
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = Sizes.RowHeight)
                            .pressClickable(onClick = { onShortcut(key) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickShortcutIcon(item)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val next = localSelected.toMutableList()
                                    val moved = next.removeAt(index)
                                    next.add(index - 1, moved)
                                    updateSelected(next)
                                }
                            },
                            enabled = index > 0,
                            modifier = Modifier.size(Sizes.IconButtonSize)
                        ) {
                            Icon(
                                Icons.Filled.ExpandLess,
                                contentDescription = stringResource(R.string.move_up)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < localSelected.lastIndex) {
                                    val next = localSelected.toMutableList()
                                    val moved = next.removeAt(index)
                                    next.add(index + 1, moved)
                                    updateSelected(next)
                                }
                            },
                            enabled = index < localSelected.lastIndex,
                            modifier = Modifier.size(Sizes.IconButtonSize)
                        ) {
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = stringResource(R.string.move_down)
                            )
                        }
                        IconButton(
                            onClick = {
                                updateSelected(localSelected - key)
                            },
                            modifier = Modifier.size(Sizes.IconButtonSize)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(
                                    R.string.quick_shortcuts_remove_action, label
                                )
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.quick_shortcuts_add),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                QUICK_SHORTCUT_ITEMS
                    .filter { it.key !in localSelected }
                    .forEach { item ->
                        val label = stringResource(item.labelRes)
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .heightIn(min = Sizes.RowHeight)
                                .pressClickable(
                                    onClick = { onShortcut(item.key) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickShortcutIcon(item)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = {
                                    updateSelected(localSelected + item.key)
                                },
                                modifier = Modifier.size(Sizes.IconButtonSize)
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = stringResource(
                                        R.string.quick_shortcuts_add_action, label
                                    ),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(
                    stringResource(R.string.arrange_done),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

/** Coloured icon circle for a shortcut row in More. */
@Composable
private fun QuickShortcutIcon(item: QuickShortcutItem) {
    val (iconTint, iconBackground) =
        quickShortcutColors(item.key, HisabColors.dark)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(iconBackground)
            .border(
                width = 1.dp,
                color = iconTint.copy(
                    alpha = if (HisabColors.dark) 0.55f else 0.40f
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ShortcutTile(
    colorKey: String,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val shortcutColors = MaterialTheme.colorScheme
    val shortcutGradient = remember(shortcutColors) {
        Brush.linearGradient(
            listOf(
                lerp(
                    shortcutColors.primaryContainer,
                    shortcutColors.surface, 0.35f
                ),
                shortcutColors.surface
            )
        )
    }
    val shortcutBorder = remember(shortcutColors) {
        BorderStroke(
            1.dp,
            lerp(shortcutColors.outline, shortcutColors.primary, 0.30f)
        )
    }
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(InnerPanelShape)
            .pressClickable(onClick = onClick),
        shape = InnerPanelShape,
        color = shortcutColors.surface,
        border = shortcutBorder
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(shortcutGradient)
                .heightIn(min = 64.dp)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val (iconTint, iconBackground) =
                quickShortcutColors(colorKey, HisabColors.dark)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconBackground)
                    .border(
                        width = 1.dp,
                        color = iconTint.copy(
                            alpha = if (HisabColors.dark) 0.55f else 0.40f
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmptyWallets(onAddWallet: (String?, String?) -> Unit) {
    val suggestions = remember { listOf(
        Triple(R.string.suggest_cash, "Cash", "CASH"),
        Triple(R.string.suggest_bkash, "bKash", "MFS"),
        Triple(R.string.suggest_nagad, "Nagad", "MFS"),
        Triple(R.string.suggest_rocket, "Rocket", "MFS"),
        Triple(R.string.suggest_bank, "Bank account", "BANK"),
        Triple(R.string.suggest_savings, "Savings", "SAVINGS"),
        Triple(R.string.suggest_card, "Credit card", "CARD")
    ) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EmptyStateCard(
            icon = Icons.Filled.AccountBalanceWallet,
            title = stringResource(R.string.no_wallets_title),
            message = stringResource(R.string.no_wallets_message),
            cta = stringResource(R.string.add_wallet),
            onCta = { onAddWallet(null, null) }
        )
        Text(
            text = stringResource(R.string.quick_add),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // Compact chips, 3 per row on phones (4 on wide windows):
        // small 36dp pills, single-line label, so the seven wallet
        // suggestions take three short rows instead of tall cards.
        // Each pill carries its wallet family's soft tint + edge
        // (Cash emerald, bKash rose, Nagad orange, Rocket violet,
        // Bank blue, Savings teal, Credit indigo) with the icon
        // and label left-aligned, as before.
        val suggestionColumns =
            if (LocalConfiguration.current.screenWidthDp >= 600) 4 else 3
        val pillSurface = MaterialTheme.colorScheme.surface
        val pillDark = HisabColors.dark
        // Rows, tints and borders computed once, not per
        // recomposition of the empty state.
        val suggestionRows = remember(
            suggestions, suggestionColumns, pillSurface, pillDark
        ) {
            suggestions.chunked(suggestionColumns).map { rowItems ->
                rowItems.map { suggestion ->
                    val accent = walletCardColor(
                        suggestion.second, suggestion.third, null
                    )
                    suggestion to Triple(
                        // Icon tint lightened in dark theme so
                        // it stays readable on the tinted pill.
                        if (pillDark) {
                            lerp(accent, Color.White, 0.45f)
                        } else {
                            accent
                        },
                        lerp(
                            accent, pillSurface,
                            if (pillDark) 0.78f else 0.90f
                        ),
                        BorderStroke(1.dp, accent.copy(alpha = 0.42f))
                    )
                }
            }
        }
        suggestionRows.forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { (suggestion, pillStyle) ->
                    val (labelRes, presetName, presetType) = suggestion
                    val (pillAccent, pillColor, pillBorder) = pillStyle
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .clip(PillShape)
                            .clickable { onAddWallet(presetName, presetType) },
                        shape = PillShape,
                        color = pillColor,
                        border = pillBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .padding(start = 12.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = pillAccent
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = stringResource(labelRes),
                                modifier = Modifier.weight(1f, fill = false),
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(suggestionColumns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * My Wallets: stacked colourful cards, each in its own shade
 * (known mobile-banking brands keep a muted brand shade, otherwise
 * the wallet's chosen colour, lightly shifted per position so even
 * same-colour wallets separate). Stepped sides, bright edge and
 * shadow keep every card readable as its own card. Tapping a back
 * card (or See more) expands the stack into full cards; tapping the
 * front / an expanded card opens wallet detail; long-press keeps
 * the detail / hide-wallet actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WalletStack(
    wallets: List<WalletWithBalance>,
    hideBalance: Boolean,
    onWalletDetail: (String) -> Unit,
    onManageWallets: () -> Unit,
    onHideWallet: (WalletWithBalance) -> Unit
) {
    var actionWallet by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shown = remember(wallets, expanded) {
        if (expanded) wallets else wallets.take(5)
    }
    val extraCount = (wallets.size - shown.size).coerceAtLeast(0)
    // Visible strip per back card so each wallet reads as its own card.
    val strip = 44
    val fontScale = LocalDensity.current.fontScale
    val cardHeight = (112 * fontScale.coerceIn(1f, 1.8f)).toInt()
    Column(Modifier.animateContentSize(tween(200))) {
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                wallets.forEachIndexed { index, item ->
                    WalletCard(
                        item = item,
                        index = index,
                        hideBalance = hideBalance,
                        full = true,
                        expandedMode = true,
                        onClick = { onWalletDetail(item.wallet.id) },
                        onLongClick = { actionWallet = item.wallet.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            val stackHeight = if (shown.size <= 1) {
                cardHeight
            } else {
                strip * (shown.size - 1) + cardHeight
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stackHeight.dp)
            ) {
                shown.forEachIndexed { index, item ->
                    val isFront = index == shown.lastIndex
                    val depthFromFront = shown.lastIndex - index
                    WalletCard(
                        item = item,
                        index = index,
                        hideBalance = hideBalance,
                        full = isFront,
                        expandedMode = false,
                        onClick = {
                            if (isFront) {
                                onWalletDetail(item.wallet.id)
                            } else {
                                expanded = true
                            }
                        },
                        onLongClick = { actionWallet = item.wallet.id },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight.dp)
                            .padding(horizontal = (depthFromFront * 7).dp)
                            .offset(y = (index * strip).dp)
                    )
                }
            }
        }
        if (wallets.size > 1) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = Sizes.ChipHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { expanded = !expanded }
                        .padding(Sizes.ChipPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (expanded) {
                            Icons.Filled.ExpandLess
                        } else {
                            Icons.Filled.ExpandMore
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            if (expanded) {
                                R.string.home_see_less
                            } else {
                                R.string.home_see_more
                            }
                        ),
                        modifier = Modifier.widthIn(max = 220.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (extraCount > 0) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.more_wallets, extraCount),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight)
                        .pressClickable(onClick = onManageWallets)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    val selected = wallets.firstOrNull { it.wallet.id == actionWallet }
    if (selected != null) {
        AppAlertDialog(
            onDismissRequest = { actionWallet = null },
            title = {
                Text(
                    selected.wallet.name,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column {
                    TextButton(contentPadding = Sizes.ButtonPadding, onClick = {
                            actionWallet = null
                            onWalletDetail(selected.wallet.id)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) {
                        Text(
                            stringResource(R.string.wallet_detail),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(contentPadding = Sizes.ButtonPadding, onClick = {
                            actionWallet = null
                            onHideWallet(selected)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) {
                        Text(
                            stringResource(R.string.hide_wallet),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { actionWallet = null }) {
                    Text(
                        stringResource(R.string.cancel),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WalletCard(
    item: WalletWithBalance,
    index: Int,
    hideBalance: Boolean,
    full: Boolean,
    expandedMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wallet = item.wallet
    val shade = remember(item, index) { walletShade(item, index) }
    // Richer glass gradient in the wallet's own shade: light
    // sheen at the top-left deepening to the bottom-right.
    val gradient = remember(shade) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to lerp(shade, Color.White, 0.24f),
                0.45f to shade,
                1f to lerp(shade, Color.Black, 0.30f)
            )
        )
    }
    val cardBorderStroke = remember(full) {
        BorderStroke(
            1.5.dp,
            Color.White.copy(alpha = if (full) 0.60f else 0.42f)
        )
    }
    val iconChipColor = remember {
        Color.White.copy(alpha = 0.22f)
    }
    val iconChipBorder = remember {
        BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
    }
    val sheenColor = remember { Color.White.copy(alpha = 0.12f) }
    val amount = remember(item.balanceMinor, wallet.currency, hideBalance) {
        Money(item.balanceMinor, wallet.currency).display(hideBalance)
    }
    val cardHeight = (112 * LocalDensity.current.fontScale
        .coerceIn(1f, 1.8f)).dp
    Surface(
        modifier = modifier
            .height(cardHeight)
            .clip(HomeCardShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = HomeCardShape,
        color = shade,
        contentColor = Color.White,
        border = cardBorderStroke,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(gradient)
        ) {
            // Soft sheen, top-right, like light on glass.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 26.dp, y = (-38).dp)
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(sheenColor)
            )
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconChipColor)
                        .border(iconChipBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = walletTypeIcon(item),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = wallet.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (full) {
                        Text(
                            text = stringResource(
                                walletTypeLabelRes(wallet.type)
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (full) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                } else {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = amount,
                        modifier = Modifier.widthIn(max = 150.dp),
                        fontSize = if (amount.length > 16) 11.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                }
            }
            if (full) {
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = amount,
                        modifier = Modifier.weight(1f),
                        fontSize = when {
                            amount.length > 20 -> 15.sp
                            amount.length > 15 -> 18.sp
                            else -> 21.sp
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        lineHeight = 26.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = wallet.currency,
                            modifier = Modifier.widthIn(max = 72.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }
    }
}

/** Each wallet's own shade from the shared palette (Cash
 * emerald, bKash rose, Nagad orange, Rocket violet, Bank blue,
 * Savings teal, Credit indigo; a user-picked colour is
 * honoured), shifted a little by position so neighbouring
 * same-family cards never merge into one block. */
private fun walletShade(item: WalletWithBalance, index: Int): Color {
    val base = walletCardColor(
        item.wallet.name, item.wallet.type, item.wallet.colorHex
    )
    return when (index % 3) {
        1 -> lerp(base, Color.White, 0.07f)
        2 -> lerp(base, Color.Black, 0.07f)
        else -> base
    }
}

private fun walletTypeIcon(item: WalletWithBalance): ImageVector {
    val name = item.wallet.name.lowercase()
    if ("bkash" in name || "nagad" in name || "rocket" in name ||
        "upay" in name
    ) {
        return Icons.Filled.PhoneAndroid
    }
    return when (item.wallet.type) {
        "CASH" -> Icons.Filled.Payments
        "BANK" -> Icons.Filled.AccountBalance
        "MFS" -> Icons.Filled.PhoneAndroid
        "CARD" -> Icons.Filled.CreditCard
        "SAVINGS" -> Icons.Filled.Savings
        "INVESTMENT" -> Icons.Filled.TrendingUp
        else -> walletIcon(item.wallet.icon)
    }
}

private fun walletTypeLabelRes(type: String): Int = when (type) {
    "CASH" -> R.string.wallet_type_cash
    "BANK" -> R.string.wallet_type_bank
    "MFS" -> R.string.wallet_mobile
    "CARD" -> R.string.wallet_type_card
    "SAVINGS" -> R.string.wallet_savings
    "INVESTMENT" -> R.string.wallet_investment
    else -> R.string.wallet_other
}

private data class HomeFeatureTile(
    val icon: ImageVector,
    val labelRes: Int,
    val tint: Color,
    val onClick: () -> Unit
)

private fun topCategorySpend(
    records: List<com.hisabnest.app.data.local.RecordEntity>,
    splits: List<com.hisabnest.app.data.local.RecordSplitEntity>,
    categories: List<com.hisabnest.app.data.local.CategoryEntity>,
    cycle: com.hisabnest.app.domain.CycleRange
): List<Pair<String?, Long>> {
    val entries = expenseEntries(records, splits, cycle.startMillis, cycle.endExclusiveMillis)
    return BudgetUsage.spendByTopCategory(entries, parentMap(categories))
        .entries.sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }
}

@Composable
private fun DashboardCard(
    cardKey: String,
    currency: String,
    hideBalance: Boolean,
    monthIncome: Long,
    monthExpense: Long,
    overallBudget: com.hisabnest.app.data.local.BudgetEntity?,
    overallUsedMinor: Long,
    daysLeft: Int,
    insights: com.hisabnest.app.ui.common.CycleInsights,
    topCategories: List<Pair<String?, Long>>,
    categories: List<com.hisabnest.app.data.local.CategoryEntity>,
    onBudgets: () -> Unit,
    onStats: () -> Unit,
    lentOutstanding: Long = 0L,
    oweOutstanding: Long = 0L,
    cardDues: Long = 0L,
    emiRemaining: Long = 0L,
    onLoans: () -> Unit = {},
    onEmi: () -> Unit = {},
    onCards: () -> Unit = {},
    lifeViewModel: LifeViewModel? = null,
    onConsumables: () -> Unit = {},
    onInvestments: () -> Unit = {},
    onShopping: () -> Unit = {},
    onWarranty: () -> Unit = {},
    financeViewModel: FinanceViewModel? = null,
    onMessage: (String) -> Unit = {}
) {
    val isBangla = isBanglaLocale()
    val categoriesById = remember(categories) {
        categories.associateBy { it.id }
    }
    when (cardKey) {
        "budget" -> StatsCard(title = stringResource(R.string.card_budget)) {
            if (overallBudget == null) {
                Text(
                    text = stringResource(R.string.set_budget_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onBudgets,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        stringResource(R.string.set_budget),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val percent = BudgetMath.percentUsed(overallUsedMinor, overallBudget.limitMinor)
                val status = budgetStatus(overallBudget, overallUsedMinor)
                Row {
                    OverviewStat(
                        stringResource(R.string.used_amount),
                        Money(overallUsedMinor, currency).display(hideBalance),
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                    OverviewStat(
                        stringResource(R.string.remaining_amount),
                        Money(
                            BudgetMath.remainingMinor(overallUsedMinor, overallBudget.limitMinor),
                            currency
                        ).display(hideBalance),
                        budgetStatusColor(status),
                        Modifier.weight(1f)
                    )
                    OverviewStat(
                        stringResource(R.string.daily_allowance),
                        Money(
                            BudgetMath.dailyAllowanceMinor(
                                overallUsedMinor, overallBudget.limitMinor, daysLeft
                            ),
                            currency
                        ).display(hideBalance),
                        MaterialTheme.colorScheme.primary,
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                BudgetProgressBar(percent, status)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.view_budgets),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight)
                        .pressClickable(onClick = onBudgets)
                        .padding(vertical = 2.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        "forecast" -> StatsCard(title = stringResource(R.string.card_forecast), onClick = onStats) {
            Row {
                OverviewStat(
                    stringResource(R.string.projected_expense),
                    Money(insights.forecast.projectedExpenseMinor, currency).display(hideBalance),
                    HisabColors.Expense,
                    Modifier.weight(1f)
                )
                OverviewStat(
                    stringResource(R.string.est_cycle_end_balance),
                    Money(insights.forecast.estimatedEndBalanceMinor, currency).display(hideBalance),
                    MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (overallBudget != null &&
                    insights.forecast.projectedExpenseMinor > overallBudget.limitMinor
                ) {
                    stringResource(
                        R.string.forecast_over_budget,
                        Money(
                            insights.forecast.projectedExpenseMinor - overallBudget.limitMinor,
                            currency
                        ).display(hideBalance)
                    )
                } else stringResource(R.string.forecast_on_track),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        "health" -> StatsCard(title = stringResource(R.string.card_health)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .pressClickable(onClick = onStats)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthJar(
                    score = if (insights.hasHealthData) {
                        insights.health.score
                    } else {
                        0
                    },
                    modifier = Modifier.size(width = 44.dp, height = 60.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    if (insights.hasHealthData) {
                        Text(
                            text = "${insights.health.score} / 100",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                healthBandRes(insights.health.band)
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(
                                R.string.health_no_data_title
                            ),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.health_no_data_message
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
        }
        "top_categories" -> StatsCard(title = stringResource(R.string.card_top_categories)) {
            if (topCategories.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_spending_period),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxAmount = topCategories.maxOf { it.second }.coerceAtLeast(1L)
                topCategories.forEachIndexed { index, (categoryId, amount) ->
                    val category = categoriesById[categoryId]
                    Row(
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                            .pressClickable(onClick = onStats)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = category?.displayName(isBangla)
                                ?: stringResource(R.string.category),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = Money(amount, currency).display(hideBalance),
                            modifier = Modifier.widthIn(max = 150.dp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                    }
                    BudgetProgressBar(
                        amount.toDouble() / maxAmount.toDouble() * 100.0,
                        com.hisabnest.app.domain.BudgetStatus.SAFE
                    )
                    if (index != topCategories.lastIndex) {
                        Spacer(Modifier.height(8.dp))
                        RowDivider()
                        Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
        "cash_flow" -> StatsCard(title = stringResource(R.string.card_cash_flow), onClick = onStats) {
            Row {
                OverviewStat(
                    stringResource(R.string.income),
                    Money(monthIncome, currency).display(hideBalance),
                    HisabColors.Income,
                    Modifier.weight(1f)
                )
                OverviewStat(
                    stringResource(R.string.expense),
                    Money(monthExpense, currency).display(hideBalance),
                    HisabColors.Expense,
                    Modifier.weight(1f)
                )
                OverviewStat(
                    stringResource(R.string.net),
                    Money(monthIncome - monthExpense, currency).display(hideBalance),
                    MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            val rate = if (monthIncome > 0L) {
                (monthIncome - monthExpense).toDouble() / monthIncome.toDouble() * 100.0
            } else 0.0
            Text(
                text = stringResource(R.string.savings_rate) + ": " + rate.toInt() + "%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        "debts" -> DebtsSummaryCard(
            currency = currency,
            hideBalance = hideBalance,
            lentOutstanding = lentOutstanding,
            oweOutstanding = oweOutstanding,
            cardDues = cardDues,
            emiRemaining = emiRemaining,
            onLoans = onLoans,
            onEmi = onEmi,
            onCards = onCards
        )
        "consumables" -> {
            if (lifeViewModel != null) {
                HomeConsumablesCard(
                    lifeViewModel = lifeViewModel,
                    hideBalance = hideBalance,
                    onConsumables = onConsumables,
                    onMessage = onMessage
                )
            }
        }
        "investments" -> {
            if (lifeViewModel != null) {
                HomeInvestmentsCard(
                    lifeViewModel = lifeViewModel,
                    currency = currency,
                    hideBalance = hideBalance,
                    onInvestments = onInvestments
                )
            }
        }
        "shopping" -> {
            if (lifeViewModel != null) {
                HomeShoppingCard(
                    lifeViewModel = lifeViewModel,
                    currency = currency,
                    hideBalance = hideBalance,
                    onShopping = onShopping
                )
            }
        }
        "warranty" -> {
            if (lifeViewModel != null && financeViewModel != null) {
                HomeWarrantyCard(
                    lifeViewModel = lifeViewModel,
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    onWarranty = onWarranty,
                    onMessage = onMessage
                )
            }
        }
        "weekend_cap" -> StatsCard(title = stringResource(R.string.card_weekend_cap), onClick = onBudgets) {
            val cap = insights.weekendCapMinor
            if (cap != null) {
                Text(
                    text = stringResource(
                        R.string.weekend_cap_message,
                        Money(insights.weekendDailyAverageMinor, currency).display(hideBalance),
                        Money(cap, currency).display(hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Text(
                    text = stringResource(R.string.budget_on_track),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DebtsSummaryCard(
    currency: String,
    hideBalance: Boolean,
    lentOutstanding: Long,
    oweOutstanding: Long,
    cardDues: Long,
    emiRemaining: Long,
    onLoans: () -> Unit,
    onEmi: () -> Unit,
    onCards: () -> Unit
) {
    StatsCard(title = stringResource(R.string.debts_title)) {
        if (lentOutstanding == 0L && oweOutstanding == 0L &&
            cardDues == 0L && emiRemaining == 0L
        ) {
            Text(
                text = stringResource(R.string.no_debts_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            if (lentOutstanding > 0) {
                SummaryRow(
                    stringResource(R.string.lent_outstanding),
                    "+ " + moneyText(lentOutstanding, currency, hideBalance)
                , onClick = onLoans)
            }
            if (oweOutstanding > 0) {
                SummaryRow(
                    stringResource(R.string.owe_outstanding),
                    "− " + moneyText(oweOutstanding, currency, hideBalance)
                , onClick = onLoans)
            }
            if (cardDues > 0) {
                SummaryRow(
                    stringResource(R.string.card_dues),
                    "− " + moneyText(cardDues, currency, hideBalance)
                , onClick = onCards)
            }
            if (emiRemaining > 0) {
                SummaryRow(
                    stringResource(R.string.emi_remaining_total),
                    "− " + moneyText(emiRemaining, currency, hideBalance)
                , onClick = onEmi)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.view_loans),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight)
                    .pressClickable(onClick = onLoans)
                    .padding(vertical = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.view_emi),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight)
                    .pressClickable(onClick = onEmi)
                    .padding(vertical = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.view_cards),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight)
                    .pressClickable(onClick = onCards)
                    .padding(vertical = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeConsumablesCard(
    lifeViewModel: LifeViewModel,
    hideBalance: Boolean,
    onConsumables: () -> Unit,
    onMessage: (String) -> Unit
) {
    val items by lifeViewModel.consumableItems
        .collectAsStateWithLifecycle()
    val logs by lifeViewModel.consumableLogs
        .collectAsStateWithLifecycle()
    val enabled = remember(items) { items.filter { it.enabled } }
    var quantityTarget by remember {
        mutableStateOf<ConsumableItemEntity?>(null)
    }
    val logConsumable = rememberConsumableLogHandler(
        lifeViewModel, onMessage
    )
    StatsCard(title = stringResource(R.string.home_consumables)) {
        if (enabled.isEmpty()) {
            Text(
                text = stringResource(R.string.consumables_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            ConsumableTileGrid(
                items = enabled,
                logs = logs,
                hideBalance = hideBalance,
                onTap = { logConsumable(it, 1000L) },
                onLongPress = { quantityTarget = it }
            )
        }
        Spacer(Modifier.height(8.dp))
        TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onConsumables) {
            Text(
                stringResource(R.string.view_all),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
    quantityTarget?.let { item ->
        ConsumableQuantityDialog(
            item = item,
            onDismiss = { quantityTarget = null },
            onConfirm = { quantity ->
                quantityTarget = null
                logConsumable(item, quantity)
            }
        )
    }
}

@Composable
private fun HomeInvestmentsCard(
    lifeViewModel: LifeViewModel,
    currency: String,
    hideBalance: Boolean,
    onInvestments: () -> Unit
) {
    val accounts by lifeViewModel.investmentAccounts
        .collectAsStateWithLifecycle()
    val holdings by lifeViewModel.holdings.collectAsStateWithLifecycle()
    StatsCard(title = stringResource(R.string.dashboard_investments)) {
        if (accounts.isEmpty()) {
            Text(
                text = stringResource(R.string.investments_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val figures = remember(accounts, holdings) {
                val holdingsByAccount =
                    holdings.groupBy { it.accountId }
                accounts.map { account ->
                    InvestmentMath.accountFigures(
                        holdings = holdingsByAccount[account.id]
                            .orEmpty()
                            .map {
                                InvestmentMath.holdingFigures(
                                    it.quantityMicro,
                                    it.avgCostMinor,
                                    it.lastPriceMinor
                                )
                            },
                        cashMinor = account.cashMinor
                    )
                }
            }
            val total = figures.sumOf { it.totalValueMinor }
            val profit = figures.sumOf { it.profitMinor }
            Row {
                OverviewStat(
                    stringResource(R.string.investments_total_value),
                    Money(total, currency).display(hideBalance),
                    MaterialTheme.colorScheme.onSurface,
                    Modifier.weight(1f)
                )
                OverviewStat(
                    stringResource(R.string.investments_profit_loss),
                    Money(profit, currency).display(hideBalance),
                    if (profit >= 0) {
                        HisabColors.Income
                    } else {
                        HisabColors.Expense
                    },
                    Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onInvestments) {
            Text(
                stringResource(R.string.view_all),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HomeShoppingCard(
    lifeViewModel: LifeViewModel,
    currency: String,
    hideBalance: Boolean,
    onShopping: () -> Unit
) {
    val lists by lifeViewModel.shoppingLists
        .collectAsStateWithLifecycle()
    val items by lifeViewModel.shoppingItems
        .collectAsStateWithLifecycle()
    StatsCard(title = stringResource(R.string.dashboard_shopping)) {
        if (lists.isEmpty()) {
            Text(
                text = stringResource(R.string.shopping_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val totals = remember(lists, items) {
                val activeIds = lists.filter { !it.archived }
                    .map { it.id }.toSet()
                ShoppingMath.totals(
                    items.filter { it.listId in activeIds }.map {
                        Triple(
                            it.quantityMilli, it.estPriceMinor,
                            it.checked
                        )
                    }
                )
            }
            Row {
                OverviewStat(
                    stringResource(R.string.shopping_total_estimate),
                    Money(totals.allMinor, currency)
                        .display(hideBalance),
                    MaterialTheme.colorScheme.onSurface,
                    Modifier.weight(1f)
                )
                OverviewStat(
                    stringResource(R.string.shopping_checked_estimate),
                    Money(totals.checkedMinor, currency)
                        .display(hideBalance),
                    MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onShopping) {
            Text(
                stringResource(R.string.view_all),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Compact warranty status on Home: every product with a remaining-
 * time bar, exact days left and expiry date, status-coloured
 * (active / expiring soon / expired). Header tap opens the Warranty
 * screen; a product tap opens its details + claim helper dialog.
 */
@Composable
private fun HomeWarrantyCard(
    lifeViewModel: LifeViewModel,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onWarranty: () -> Unit,
    onMessage: (String) -> Unit
) {
    val warranties by lifeViewModel.warranties
        .collectAsStateWithLifecycle()
    val loaded by lifeViewModel.warrantiesLoaded
        .collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts
        .collectAsStateWithLifecycle()
    val places by lifeViewModel.places.collectAsStateWithLifecycle()
    val recent by remember(financeViewModel) {
        financeViewModel.recentRecordsList(200)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val recentExpenses = remember(recent) {
        recent.filter { it.record.type == "EXPENSE" }
    }
    var detailTarget by remember { mutableStateOf<WarrantyEntity?>(null) }
    var viewingPhoto by remember { mutableStateOf<WarrantyEntity?>(null) }
    val now = remember(warranties) { System.currentTimeMillis() }

    fun expiryOf(warranty: WarrantyEntity): Long =
        WarrantyMath.expiryDate(
            warranty.purchaseDate, warranty.warrantyMonths
        )

    // Soonest expiry first; expired products last (newest expiry
    // first among them), same order as the Warranty screen.
    // Expiry computed once per warranty (the comparator version
    // recomputed it on every comparison). Same order: soonest
    // expiry first, expired last with newest expiry first.
    val sorted = remember(warranties, now) {
        warranties.sortedBy { warranty ->
            val expiry = expiryOf(warranty)
            if (WarrantyMath.status(expiry, now) ==
                WarrantyStatus.EXPIRED
            ) {
                Long.MAX_VALUE / 2 - expiry
            } else {
                expiry
            }
        }
    }
    val summary = remember(warranties, now) {
        WarrantyMath.summarize(
            warranties.map { warranty ->
                WarrantyMath.SummaryInput(
                    expiryMillis = expiryOf(warranty),
                    priceMinor = warranty.priceMinor,
                    currency = warranty.currency
                )
            },
            now
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .pressClickable(onClick = onWarranty)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dashboard_warranty),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (loaded && warranties.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.warranty_summary_counts,
                                summary.activeCount,
                                summary.expiringSoonCount,
                                summary.expiredCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = stringResource(R.string.view_all),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            when {
                !loaded -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = stringResource(R.string.loading),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                sorted.isEmpty() -> {
                    Text(
                        text = stringResource(
                            R.string.warranty_dashboard_empty
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onWarranty) {
                        Text(
                            stringResource(R.string.warranty_add),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    sorted.forEachIndexed { index, warranty ->
                        val expiry = expiryOf(warranty)
                        val daysLeft = WarrantyMath.daysLeft(expiry, now)
                        val status = WarrantyMath.status(expiry, now)
                        val percent = WarrantyMath.remainingPercent(
                            warranty.purchaseDate, expiry, now
                        )
                        val statusColor = when (status) {
                            WarrantyStatus.ACTIVE ->
                                MaterialTheme.colorScheme.primary
                            WarrantyStatus.EXPIRING_SOON ->
                                MaterialTheme.colorScheme.tertiary
                            WarrantyStatus.EXPIRED ->
                                MaterialTheme.colorScheme.error
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .pressClickable(
                                    onClick = { detailTarget = warranty }
                                )
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Text(
                                    text = warranty.productName,
                                    style = MaterialTheme.typography
                                        .titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme
                                        .onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                WarrantyStatusChip(status)
                            }
                            val sub = listOf(
                                warranty.brandModel, warranty.shopName
                            ).filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            com.hisabnest.app.ui.common.ThinProgressBar(
                                percent = percent,
                                color = statusColor
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                // Days + percent as ONE weighted text
                                // and expiry as weighted end text, so
                                // neither squeezes the other mid-word.
                                Text(
                                    text = warrantyDaysText(daysLeft) +
                                        " · " + stringResource(
                                            R.string.warranty_time_left_percent,
                                            percent.toInt()
                                        ),
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.warranty_expiry_label,
                                        formatDate(expiry)
                                    ),
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(
                                        1f, fill = false
                                    )
                                )
                            }
                        }
                        if (index != sorted.lastIndex) {
                            RowDivider()
                        }
                    }
                }
            }
        }
    }

    detailTarget?.let { warranty ->
        val linked = recentExpenses.firstOrNull {
            it.record.id == warranty.recordId
        }
        WarrantyClaimDialog(
            warranty = warranty,
            now = now,
            hideBalance = hideBalance,
            photoFile = lifeViewModel.warrantyPhotoFile(warranty),
            shopContact = resolveShopContact(warranty, linked, contacts),
            shopPlace = places.firstOrNull { place ->
                WarrantyMath.normalizeKey(place.name).isNotEmpty() &&
                    WarrantyMath.normalizeKey(place.name) ==
                    WarrantyMath.normalizeKey(warranty.shopName)
            },
            onViewPhoto = {
                detailTarget = null
                viewingPhoto = warranty
            },
            onMessage = onMessage,
            onDismiss = { detailTarget = null }
        )
    }
    viewingPhoto?.let { warranty ->
        val file = lifeViewModel.warrantyPhotoFile(warranty)
        if (file != null) {
            WarrantyPhotoDialog(
                title = warranty.productName,
                file = file,
                onMessage = onMessage,
                onDismiss = { viewingPhoto = null }
            )
        }
    }
}

@Composable
private fun ArrangeRow(
    label: String,
    checked: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ListRowHeight).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            modifier = Modifier.size(Sizes.IconButtonSize)
        ) {
            Icon(
                Icons.Filled.ExpandLess,
                contentDescription = stringResource(R.string.move_up)
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            modifier = Modifier.size(Sizes.IconButtonSize)
        ) {
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = stringResource(R.string.move_down)
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Arrange Home: ONE combined list of everything on Home - the
 * Home sections and the dashboard cards together, no separate
 * Dashboard cards group. Every item reorders and toggles in the
 * same list. The combined order/visibility persists per profile
 * in homeSections (card_ prefixed entries); the visible cards
 * are also written to dashboardCards so existing stored values
 * (backup/sync/onboarding) stay in step. Legacy stored values
 * expand into this list in normalizeHomeSections, preserving
 * the user's order and toggles.
 */
@Composable
private fun ArrangeHomeDialog(
    sections: List<String>,
    dashboardCards: List<String>,
    onDismiss: () -> Unit,
    onSectionsChange: (List<String>) -> Unit,
    onDashboardCardsChange: (List<String>) -> Unit
) {
    val itemLabels = mapOf(
        "balance" to stringResource(R.string.total_balance),
        "wallets" to stringResource(R.string.home_my_wallets),
        "quick_actions" to stringResource(R.string.quick_actions),
        "quick_log" to stringResource(R.string.home_consumables),
        "bills" to stringResource(R.string.bills_tab),
        "goals" to stringResource(R.string.goals_title),
        "debts" to stringResource(R.string.debts_title),
        "card_budget" to stringResource(R.string.card_budget),
        "card_forecast" to stringResource(R.string.card_forecast),
        "card_health" to stringResource(R.string.card_health),
        "card_top_categories" to
            stringResource(R.string.card_top_categories),
        "card_cash_flow" to stringResource(R.string.card_cash_flow),
        "card_weekend_cap" to stringResource(R.string.card_weekend_cap),
        "card_investments" to
            stringResource(R.string.dashboard_investments),
        "card_shopping" to stringResource(R.string.dashboard_shopping),
        "card_warranty" to stringResource(R.string.dashboard_warranty),
        "recent" to stringResource(R.string.recent),
        "shortcuts" to stringResource(R.string.section_shortcuts)
    )
    // Local copy first: the change callbacks persist
    // asynchronously, so rapid taps reading stale props would
    // overwrite the previous move.
    var localItems by remember {
        mutableStateOf(
            normalizeHomeSections(sections.joinToString(","), dashboardCards)
        )
    }
    fun updateItems(next: List<String>) {
        localItems = next
        onSectionsChange(next)
        onDashboardCardsChange(
            next.filter {
                it.startsWith("card_") &&
                    it.substringAfter("=", "1") != "0"
            }.map { it.substringBefore("=").removePrefix("card_") }
        )
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.arrange_home),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScrollWithCue(showScrollbar = false)
                    .animateContentSize(tween(200))
            ) {
                Text(
                    text = stringResource(R.string.arrange_home_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                localItems.forEachIndexed { index, entry ->
                    val key = entry.substringBefore("=")
                    val visible = entry.substringAfter("=", "1") != "0"
                    ArrangeRow(
                        label = itemLabels[key] ?: key,
                        checked = visible,
                        canMoveUp = index > 0,
                        canMoveDown = index < localItems.lastIndex,
                        onMoveUp = {
                            if (index > 0) {
                                val next = localItems.toMutableList()
                                val moved = next.removeAt(index)
                                next.add(index - 1, moved)
                                updateItems(next)
                            }
                        },
                        onMoveDown = {
                            if (index < localItems.lastIndex) {
                                val next = localItems.toMutableList()
                                val moved = next.removeAt(index)
                                next.add(index + 1, moved)
                                updateItems(next)
                            }
                        },
                        onCheckedChange = { checked ->
                            updateItems(localItems.mapIndexed { i, item ->
                                if (i == index) {
                                    key + "=" + if (checked) "1" else "0"
                                } else item
                            })
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(
                    stringResource(R.string.arrange_done),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                updateItems(DEFAULT_HOME_SECTIONS)
            }) {
                Text(
                    stringResource(R.string.arrange_reset_default),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
