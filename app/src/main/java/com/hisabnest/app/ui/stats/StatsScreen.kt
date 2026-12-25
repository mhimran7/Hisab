package com.hisabnest.app.ui.stats

import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.horizontalScrollWithEdgeFade

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.dividerColor

import androidx.compose.foundation.layout.wrapContentHeight

import androidx.compose.foundation.lazy.LazyColumn
import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.BudgetUsage
import com.hisabnest.app.domain.CycleRange
import com.hisabnest.app.domain.HealthBand
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.budgets.BudgetProgressBar
import com.hisabnest.app.ui.budgets.budgetDisplayName
import com.hisabnest.app.ui.budgets.budgetStatus
import com.hisabnest.app.ui.budgets.budgetUsedMinor
import com.hisabnest.app.ui.budgets.expenseEntries
import com.hisabnest.app.ui.budgets.expenseMinorIn
import com.hisabnest.app.ui.budgets.formatCycleRange
import com.hisabnest.app.ui.budgets.rememberNowOnResume
import com.hisabnest.app.ui.budgets.homeCurrencyOf
import com.hisabnest.app.ui.budgets.incomeMinorIn
import com.hisabnest.app.ui.budgets.parentMap
import com.hisabnest.app.ui.budgets.startOfDayMillis
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.data.repo.cardSummary
import com.hisabnest.app.data.repo.emiSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.data.repo.monthlyDebtPaymentMinor
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.computeCycleInsights
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.percentText
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.common.AppAlertDialog

private enum class StatsPeriod { THIS_CYCLE, LAST_CYCLE, THIS_MONTH, LAST_3_CYCLES, THIS_YEAR }
private enum class Granularity { DAILY, WEEKLY, MONTHLY }

@Composable
fun StatsScreen(
    financeViewModel: FinanceViewModel,
    cycleStartDay: Int,
    weekendDays: Set<Int>,
    hideBalance: Boolean,
    onBudgets: () -> Unit,
    onRecordDetail: (String) -> Unit,
    onLoans: () -> Unit = {},
    onEmi: () -> Unit = {},
    onCards: () -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val billOccurrences by financeViewModel.billOccurrences
        .collectAsStateWithLifecycle()
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val loanPayments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    val emiPlans by financeViewModel.emiPlans.collectAsStateWithLifecycle()
    val emiInstallments by financeViewModel.emiInstallments
        .collectAsStateWithLifecycle()
    val cardProfiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val currency = homeCurrencyOf(wallets)
    val now = rememberNowOnResume()
    var periodName by rememberSaveable { mutableStateOf(StatsPeriod.THIS_CYCLE.name) }
    val period = StatsPeriod.valueOf(periodName)
    var granularityName by rememberSaveable { mutableStateOf(Granularity.DAILY.name) }
    var drillCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var showHealthInfo by rememberSaveable { mutableStateOf(false) }
    val isBangla = isBanglaLocale()

    val currentCycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val range: CycleRange = remember(period, currentCycle, cycleStartDay, now) {
        when (period) {
            StatsPeriod.THIS_CYCLE -> currentCycle
            StatsPeriod.LAST_CYCLE -> MonthlyCycle.shift(currentCycle, cycleStartDay, -1)
            StatsPeriod.THIS_MONTH -> MonthlyCycle.cycleContaining(now, 1)
            StatsPeriod.LAST_3_CYCLES -> CycleRange(
                MonthlyCycle.shift(currentCycle, cycleStartDay, -2).startMillis,
                currentCycle.endExclusiveMillis
            )
            StatsPeriod.THIS_YEAR -> {
                val cal = Calendar.getInstance()
                cal.timeInMillis = now
                cal.set(Calendar.MONTH, Calendar.JANUARY)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.add(Calendar.YEAR, 1)
                CycleRange(start, cal.timeInMillis)
            }
        }
    }
    val previousRange: CycleRange = remember(period, range, currentCycle, cycleStartDay) {
        when (period) {
            StatsPeriod.THIS_CYCLE -> MonthlyCycle.shift(currentCycle, cycleStartDay, -1)
            StatsPeriod.LAST_CYCLE -> MonthlyCycle.shift(currentCycle, cycleStartDay, -2)
            StatsPeriod.THIS_MONTH -> MonthlyCycle.shift(range, 1, -1)
            StatsPeriod.LAST_3_CYCLES -> CycleRange(
                MonthlyCycle.shift(currentCycle, cycleStartDay, -5).startMillis,
                MonthlyCycle.shift(currentCycle, cycleStartDay, -2).startMillis
            )
            StatsPeriod.THIS_YEAR -> {
                val cal = Calendar.getInstance()
                cal.timeInMillis = range.startMillis
                cal.add(Calendar.YEAR, -1)
                CycleRange(cal.timeInMillis, range.startMillis)
            }
        }
    }
    val historyStart = MonthlyCycle.shift(currentCycle, cycleStartDay, -3).startMillis
    val loadFrom = minOf(historyStart, previousRange.startMillis, range.startMillis)
    val loadTo = maxOf(currentCycle.endExclusiveMillis, range.endExclusiveMillis, now + 1L)
    val recordsFlow = remember(currency, loadFrom, loadTo) {
        financeViewModel.recordsInRange(currency, loadFrom, loadTo)
    }
    val splitsFlow = remember(currency, loadFrom, loadTo) {
        financeViewModel.splitsInRange(currency, loadFrom, loadTo)
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Aggregates are remembered on their inputs: opening a
    // dialog / toggling local UI state must not rescan records.
    val income = remember(records, range) {
        incomeMinorIn(records, range.startMillis, range.endExclusiveMillis)
    }
    val expense = remember(records, range) {
        expenseMinorIn(records, range.startMillis, range.endExclusiveMillis)
    }
    val net = income - expense
    val savingsRate = if (income > 0L) net.toDouble() / income.toDouble() * 100.0 else 0.0
    val daysInRange = range.daysTotal()
    val avgPerDay = if (daysInRange > 0) expense / daysInRange else 0L

    val entries = remember(records, splits, range) {
        expenseEntries(
            records, splits, range.startMillis, range.endExclusiveMillis
        )
    }
    val categoryParents = remember(categories) { parentMap(categories) }
    val byTop = remember(entries, categoryParents) {
        BudgetUsage.spendByTopCategory(entries, categoryParents)
            .entries.sortedByDescending { it.value }
    }
    val categoryById = remember(categories) {
        categories.associateBy { it.id }
    }
    val categoryFallbackLabel = stringResource(R.string.category)
    val otherSliceLabel = stringResource(R.string.other_slice)
    val donutAll = remember(
        byTop, categoryById, isBangla,
        categoryFallbackLabel, otherSliceLabel
    ) {
        val donutItems = byTop.take(6).map { (categoryId, amount) ->
            val category = categoryId?.let { categoryById[it] }
            DonutItem(
                categoryId = categoryId,
                label = category?.displayName(isBangla)
                    ?: categoryFallbackLabel,
                amountMinor = amount,
                color = parseColorHex(category?.colorHex ?: "#667085")
            )
        }
        val otherAmount = byTop.drop(6).sumOf { it.value }
        if (otherAmount > 0L) {
            donutItems + DonutItem(
                null, otherSliceLabel, otherAmount, Color(0xFF98A2B3)
            )
        } else {
            donutItems
        }
    }

    val granularity = Granularity.valueOf(granularityName)
    val effectiveGranularity = if (granularity == Granularity.DAILY && daysInRange > 62) {
        Granularity.WEEKLY
    } else granularity
    val buckets = remember(records, range, effectiveGranularity) {
        buildBuckets(records, range, effectiveGranularity)
    }
    // Tapping either chart selects the same bucket; the detail
    // line under each chart then names that bucket's exact
    // dates. Default: the bucket containing today, else last.
    var tappedBucketIndex by remember(range, effectiveGranularity) {
        mutableStateOf<Int?>(null)
    }
    val selectedBucketIndex = tappedBucketIndex?.takeIf { it in buckets.indices }
        ?: buckets.indexOfFirst { now in it.startMillis until it.endExclusiveMillis }
            .takeIf { it >= 0 }
        ?: buckets.lastIndex.takeIf { it >= 0 }
    val selectedBucket = selectedBucketIndex?.let { buckets[it] }

    val totalBalance = remember(wallets, currency) {
        wallets
            .filter {
                !it.wallet.hidden && !it.wallet.archived &&
                    it.wallet.includeInTotal &&
                    it.wallet.currency == currency
            }
            .sumOf { it.balanceMinor }
    }
    val billsById = remember(bills) { bills.associateBy { it.id } }
    val remainingPlannedBills = remember(
        billOccurrences, billsById, currentCycle, currency
    ) {
        billOccurrences
            .filter { occurrence ->
                occurrence.status == "UPCOMING" &&
                    occurrence.dueDate < currentCycle.endExclusiveMillis &&
                    billsById[occurrence.billId]?.currency == currency &&
                    billsById[occurrence.billId]?.active == true
            }
            .sumOf { billsById[it.billId]?.amountMinor ?: 0L }
    }
    val loanSummaries = remember(loans, loanPayments) {
        loans.map { loanSummary(it, loanPayments) }
    }
    val emiSummaries = remember(emiPlans, emiInstallments) {
        emiPlans.map { emiSummary(it, emiInstallments) }
    }
    val cardSummaries = remember(cardProfiles, wallets, now) {
        cardProfiles.mapNotNull { profile ->
        wallets.firstOrNull { it.wallet.id == profile.walletId }?.let { wallet ->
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
    val lentOutstanding = remember(loanSummaries, currency) {
        loanSummaries
            .filter {
                it.isActive && it.loan.direction == "GIVEN" && it.loan.currency == currency
            }
            .sumOf { it.outstandingPrincipalMinor }
    }
    val oweOutstanding = remember(loanSummaries, currency) {
        loanSummaries
            .filter {
                it.isActive && it.loan.direction == "TAKEN" && it.loan.currency == currency
            }
            .sumOf { it.outstandingPrincipalMinor }
    }
    val cardDues = remember(cardSummaries, currency) {
        cardSummaries
            .filter { it.profile.currency == currency }
            .sumOf { it.usedMinor }
    }
    val emiRemaining = remember(emiSummaries, currency) {
        emiSummaries
            .filter {
                it.plan.status == "ACTIVE" && it.plan.currency == currency
            }
            .sumOf { it.remainingTotalMinor }
    }
    val hasDebt = lentOutstanding > 0 || oweOutstanding > 0 ||
        cardDues > 0 || emiRemaining > 0
    val debtPaidPercent = remember(loanSummaries, emiSummaries, currency) {
        val obligations = loanSummaries
            .filter { it.loan.currency == currency }
            .sumOf { it.totalPaidMinor + it.remainingTotalMinor } +
            emiSummaries
                .filter { it.plan.currency == currency }
                .sumOf { it.paidMinor + it.remainingTotalMinor }
        val paid = loanSummaries
            .filter { it.loan.currency == currency }
            .sumOf { it.totalPaidMinor } +
            emiSummaries
                .filter { it.plan.currency == currency }
                .sumOf { it.paidMinor }
        if (obligations > 0L) {
            paid.toDouble() / obligations.toDouble() * 100.0
        } else {
            0.0
        }
    }
    val emiPlansById = remember(emiPlans) {
        emiPlans.associateBy { it.id }
    }
    val upcomingDebtDues = remember(
        emiInstallments, emiPlansById, loanSummaries,
        currentCycle, currency, now
    ) {
        emiInstallments
        .filter { installment ->
            installment.status == "UPCOMING" &&
                installment.dueDate >= now &&
                installment.dueDate < currentCycle.endExclusiveMillis &&
                emiPlansById[installment.planId]
                    ?.let { it.status == "ACTIVE" && it.currency == currency } == true
        }
        .sumOf { it.principalMinor + it.interestMinor + it.feeMinor } +
        loanSummaries
            .filter { summary ->
                summary.isActive && summary.loan.direction == "TAKEN" &&
                    summary.loan.currency == currency &&
                    summary.nextDueMillis != null &&
                    summary.nextDueMillis >= now &&
                    summary.nextDueMillis < currentCycle.endExclusiveMillis
            }
            .sumOf { it.nextInstallmentMinor }
    }
    val insights = remember(
        records, splits, categories, budgets, wallets, currency,
        currentCycle, cycleStartDay, weekendDays, totalBalance, now,
        remainingPlannedBills, upcomingDebtDues,
        loanSummaries, emiSummaries, cardSummaries, hasDebt
    ) {
        computeCycleInsights(
        records = records,
        splits = splits,
        categories = categories,
        budgets = budgets,
        wallets = wallets,
        currency = currency,
        cycle = currentCycle,
        cycleStartDay = cycleStartDay,
        weekendDays = weekendDays,
        totalBalanceMinor = totalBalance,
        nowMillis = now,
        remainingPlannedBillsMinor = remainingPlannedBills + upcomingDebtDues,
        monthlyDebtPaymentMinor = monthlyDebtPaymentMinor(
            loanSummaries, emiSummaries, cardSummaries, currency
        ),
        hasDebt = hasDebt
        )
    }
    val overallBudget = budgets.firstOrNull {
        it.scope == "OVERALL" && it.periodStart == currentCycle.startMillis && it.currency == currency
    }
    val cycleBudgets = remember(budgets, currentCycle, currency) {
        budgets.filter {
            it.periodStart == currentCycle.startMillis &&
                it.currency == currency
        }
    }
    val prevIncome = remember(records, previousRange) {
        incomeMinorIn(
            records,
            previousRange.startMillis,
            previousRange.endExclusiveMillis
        )
    }
    val prevExpense = remember(records, previousRange) {
        expenseMinorIn(
            records,
            previousRange.startMillis,
            previousRange.endExclusiveMillis
        )
    }

    // Balance trend: start balance derived back from today's total.
    val netFromRangeStartToNow = remember(records, range, now) {
        records
            .filter { it.dateTime >= range.startMillis && it.dateTime <= now }
            .sumOf {
                when (it.type) {
                    "INCOME" -> it.amountMinor
                    "EXPENSE" -> -it.amountMinor
                    else -> 0L
                }
            }
    }
    val trendPoints = remember(records, range, totalBalance, now) {
        buildTrend(records, range, totalBalance - netFromRangeStartToNow, now)
    }

    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = Sizes.BottomBarClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.stats_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        item {
            Row(
                modifier = Modifier.horizontalScrollWithEdgeFade(bleed = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeriodChip(stringResource(R.string.period_this_cycle), period == StatsPeriod.THIS_CYCLE) {
                    periodName = StatsPeriod.THIS_CYCLE.name
                }
                PeriodChip(stringResource(R.string.period_last_cycle), period == StatsPeriod.LAST_CYCLE) {
                    periodName = StatsPeriod.LAST_CYCLE.name
                }
                PeriodChip(stringResource(R.string.period_this_month), period == StatsPeriod.THIS_MONTH) {
                    periodName = StatsPeriod.THIS_MONTH.name
                }
                PeriodChip(stringResource(R.string.period_last_3_cycles), period == StatsPeriod.LAST_3_CYCLES) {
                    periodName = StatsPeriod.LAST_3_CYCLES.name
                }
                PeriodChip(stringResource(R.string.period_this_year), period == StatsPeriod.THIS_YEAR) {
                    periodName = StatsPeriod.THIS_YEAR.name
                }
            }
        }
        item {
            Text(
                text = formatCycleRange(range),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            StatsCard(title = stringResource(R.string.overview)) {
                if (!walletsLoaded) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                } else {
                Row {
                    OverviewStat(stringResource(R.string.income), Money(income, currency).display(hideBalance), HisabColors.Income, Modifier.weight(1f))
                    OverviewStat(stringResource(R.string.expense), Money(expense, currency).display(hideBalance), HisabColors.Expense, Modifier.weight(1f))
                    OverviewStat(stringResource(R.string.net), Money(net, currency).display(hideBalance), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    OverviewStat(
                        stringResource(R.string.savings_rate),
                        "${savingsRate.roundToInt()}%",
                        MaterialTheme.colorScheme.primary,
                        Modifier.weight(1f)
                    )
                    OverviewStat(
                        stringResource(R.string.avg_per_day),
                        Money(avgPerDay, currency).display(hideBalance),
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                    Spacer(Modifier.weight(1f))
                }
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.spending_by_category)) {
                if (!walletsLoaded && (donutAll.isEmpty() || expense == 0L)) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                } else if (donutAll.isEmpty() || expense == 0L) {
                    Text(
                        text = stringResource(R.string.no_spending_period),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val summary = donutAll.joinToString(", ") {
                        "${it.label} ${Money(it.amountMinor, currency).display(hideBalance)}"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(
                            items = donutAll,
                            totalMinor = expense,
                            modifier = Modifier
                                .size(
                                    if (LocalConfiguration.current.screenWidthDp < 360) {
                                        104.dp
                                    } else {
                                        132.dp
                                    }
                                )
                                .semantics {
                                    contentDescription = "Donut chart. $summary"
                                }
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            donutAll.forEachIndexed { index, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Sizes.ListRowHeight)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { drillCategoryId = item.categoryId ?: "__other__" }
                                        .padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(item.color)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item.label,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(item.amountMinor.toDouble() / expense * 100).roundToInt()}%",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (index != donutAll.lastIndex) RowDivider()
                            }
                        }
                    }
                    if (donutAll.any { it.categoryId != null }) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.tap_category_records),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.expense_chart)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (daysInRange <= 62) {
                        PeriodChip(stringResource(R.string.chart_daily), effectiveGranularity == Granularity.DAILY) {
                            granularityName = Granularity.DAILY.name
                        }
                    }
                    PeriodChip(stringResource(R.string.chart_weekly), effectiveGranularity == Granularity.WEEKLY) {
                        granularityName = Granularity.WEEKLY.name
                    }
                    PeriodChip(stringResource(R.string.chart_monthly), effectiveGranularity == Granularity.MONTHLY) {
                        granularityName = Granularity.MONTHLY.name
                    }
                }
                Spacer(Modifier.height(14.dp))
                val maxExpense = buckets.maxOfOrNull { it.expenseMinor } ?: 0L
                BarChart(
                    values = buckets.map { it.expenseMinor },
                    color = HisabColors.ExpenseGraphic,
                    selectedIndex = selectedBucketIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .bucketTap(buckets.size) { tappedBucketIndex = it }
                        .semantics {
                            contentDescription =
                                "Expense bars, highest ${Money(maxExpense, currency).display(hideBalance)}"
                        }
                )
                Spacer(Modifier.height(6.dp))
                ChartAxisLabels(buckets)
                if (selectedBucket != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${selectedBucket.detailLabel} \u00b7 " +
                            "${stringResource(R.string.expense)} " +
                            Money(selectedBucket.expenseMinor, currency)
                                .display(hideBalance),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.cash_flow)) {
                CashFlowChart(
                    buckets = buckets,
                    selectedIndex = selectedBucketIndex,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .bucketTap(buckets.size) { tappedBucketIndex = it }
                        .semantics {
                            contentDescription =
                                "Cash flow. Income ${Money(income, currency).display(hideBalance)}, " +
                                    "expense ${Money(expense, currency).display(hideBalance)}"
                        }
                )
                Spacer(Modifier.height(6.dp))
                ChartAxisLabels(buckets)
                if (selectedBucket != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${selectedBucket.detailLabel} \u00b7 " +
                            "${stringResource(R.string.income)} " +
                            Money(selectedBucket.incomeMinor, currency)
                                .display(hideBalance) +
                            " \u00b7 ${stringResource(R.string.expense)} " +
                            Money(selectedBucket.expenseMinor, currency)
                                .display(hideBalance),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    LegendDot(HisabColors.IncomeGraphic, stringResource(R.string.income))
                    Spacer(Modifier.width(16.dp))
                    LegendDot(HisabColors.ExpenseGraphic, stringResource(R.string.expense))
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.balance_trend)) {
                val first = trendPoints.firstOrNull() ?: totalBalance
                val last = trendPoints.lastOrNull() ?: totalBalance
                TrendChart(
                    points = trendPoints,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .semantics {
                            contentDescription =
                                "Balance trend from ${Money(first, currency).display(hideBalance)} " +
                                    "to ${Money(last, currency).display(hideBalance)}"
                        }
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = Money(first, currency).display(hideBalance),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = Money(last, currency).display(hideBalance),
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Exact dates the first/last trend points cover.
                val trendFmt = remember {
                    SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                }
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = trendFmt.format(Date(range.startMillis)),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = trendFmt.format(
                            Date(minOf(now, range.endExclusiveMillis - 1L))
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.budget_vs_actual) + " · " +
                stringResource(R.string.this_cycle_label)) {
                if (!walletsLoaded && cycleBudgets.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                } else if (cycleBudgets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_budgets_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onBudgets, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.set_budget))
                    }
                } else {
                    cycleBudgets.forEachIndexed { index, budget ->
                        val used = budgetUsedMinor(budget, records, splits, categories)
                        val percent = BudgetMath.percentUsed(used, budget.limitMinor)
                        Row(
                            modifier = Modifier.heightIn(min = Sizes.ListRowHeight)
                                .clip(RoundedCornerShape(10.dp))
                                .pressClickable(onClick = onBudgets)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = budgetDisplayName(budget, categories, isBangla),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.budget_spent_of,
                                    Money(used, currency).display(hideBalance),
                                    Money(budget.limitMinor, currency).display(hideBalance)
                                ),
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BudgetProgressBar(percent, budgetStatus(budget, used))
                        if (index != cycleBudgets.lastIndex) {
                            Spacer(Modifier.height(8.dp))
                            RowDivider()
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onBudgets, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.view_budgets))
                    }
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.forecast) + " · " +
                stringResource(R.string.this_cycle_label)) {
                val forecast = insights.forecast
                Row {
                    OverviewStat(
                        stringResource(R.string.projected_expense),
                        Money(forecast.projectedExpenseMinor, currency).display(hideBalance),
                        HisabColors.Expense,
                        Modifier.weight(1f)
                    )
                    OverviewStat(
                        stringResource(R.string.projected_income),
                        Money(forecast.projectedIncomeMinor, currency).display(hideBalance),
                        HisabColors.Income,
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                OverviewStat(
                    stringResource(R.string.est_cycle_end_balance),
                    Money(forecast.estimatedEndBalanceMinor, currency).display(hideBalance),
                    MaterialTheme.colorScheme.primary,
                    Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        overallBudget == null -> stringResource(R.string.forecast_on_track)
                        forecast.projectedExpenseMinor > overallBudget.limitMinor ->
                            stringResource(
                                R.string.forecast_over_budget,
                                Money(
                                    forecast.projectedExpenseMinor - overallBudget.limitMinor,
                                    currency
                                ).display(hideBalance)
                            )
                        else -> stringResource(
                            R.string.forecast_under_budget,
                            Money(
                                overallBudget.limitMinor - forecast.projectedExpenseMinor,
                                currency
                            ).display(hideBalance)
                        )
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (overallBudget != null &&
                        forecast.projectedExpenseMinor > overallBudget.limitMinor
                    ) HisabColors.Expense else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.forecast_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            StatsCard(title = stringResource(R.string.health_jar) + " · " +
                stringResource(R.string.this_cycle_label)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = insights.hasHealthData) {
                            showHealthInfo = true
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HealthJar(
                        score = if (insights.hasHealthData) {
                            insights.health.score
                        } else {
                            0
                        },
                        modifier = Modifier
                            .size(width = 64.dp, height = 88.dp)
                            .semantics {
                                contentDescription =
                                    if (insights.hasHealthData) {
                                        "Financial health score " +
                                            "${insights.health.score} of 100"
                                    } else {
                                        "Financial health score not " +
                                            "available yet"
                                    }
                            }
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        if (insights.hasHealthData) {
                            Text(
                                text = "${insights.health.score} / 100",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    healthBandRes(insights.health.band)
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.health_how),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.health_no_data_title
                                ),
                                fontSize = 18.sp,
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
        }
        if (insights.weekendCapMinor != null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .pressClickable(onClick = onBudgets),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.weekend_cap_title) + " · " +
                                stringResource(R.string.this_cycle_label),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.weekend_cap_message,
                                Money(insights.weekendDailyAverageMinor, currency).display(hideBalance),
                                Money(insights.weekendCapMinor, currency).display(hideBalance)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }
        item {
            StatsCard(title = stringResource(R.string.compare_previous)) {
                Text(
                    text = stringResource(
                        R.string.compare_income_change,
                        signedChange(income - prevIncome, currency, hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.compare_expense_change,
                        signedChange(expense - prevExpense, currency, hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        item {
            StatsCard(title = stringResource(R.string.debt_overview)) {
                if (!walletsLoaded && !hasDebt) {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                } else if (!hasDebt) {
                    Text(
                        text = stringResource(R.string.no_debts_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.debt_overview_paid,
                            percentText(debtPaidPercent)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    ThinProgressBar(debtPaidPercent, HisabColors.Primary)
                    Spacer(Modifier.height(10.dp))
                    SummaryRow(
                        stringResource(R.string.lent_outstanding),
                        "+ " + moneyText(lentOutstanding, currency, hideBalance)
                    , onClick = onLoans)
                    SummaryRow(
                        stringResource(R.string.owe_outstanding),
                        "− " + moneyText(oweOutstanding, currency, hideBalance)
                    , onClick = onLoans)
                    SummaryRow(
                        stringResource(R.string.card_dues),
                        "− " + moneyText(cardDues, currency, hideBalance)
                    , onClick = onCards)
                    SummaryRow(
                        stringResource(R.string.emi_remaining_total),
                        "− " + moneyText(emiRemaining, currency, hideBalance)
                    , onClick = onEmi)
                    SummaryRow(
                        stringResource(R.string.monthly_debt_payment),
                        moneyText(
                            insights.monthlyDebtPaymentMinor, currency, hideBalance
                        )
                    )
                    Text(
                        text = stringResource(
                            R.string.debt_to_income,
                            percentText(insights.debtToIncomeRatio * 100.0)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.view_loans),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight)
                            .pressClickable(onClick = onLoans)
                            .padding(vertical = 12.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.view_emi),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight)
                            .pressClickable(onClick = onEmi)
                            .padding(vertical = 12.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.view_cards),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight)
                            .pressClickable(onClick = onCards)
                            .padding(vertical = 12.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val drillId = drillCategoryId
    if (drillId != null) {
        val drillCategory = categoryById[drillId]
        val walletNames = remember(wallets) {
            wallets.associate { it.wallet.id to it.wallet.name }
        }
        val splitCounts = remember(splits) {
            splits.groupingBy { it.recordId }.eachCount()
        }
        val otherIds = remember(byTop) {
            byTop.drop(6).map { it.key }.toSet()
        }
        val drillRecords = remember(
            records, splits, range, drillId, otherIds, categoryParents
        ) {
            records.filter { record ->
            record.type == "EXPENSE" &&
                record.dateTime >= range.startMillis &&
                record.dateTime < range.endExclusiveMillis &&
                if (drillId == "__other__") {
                    otherIds.any { id ->
                        BudgetUsage.usedMinor(
                            expenseEntries(listOf(record), splits, range.startMillis, range.endExclusiveMillis),
                            id,
                            categoryParents
                        ) > 0L
                    }
                } else {
                    BudgetUsage.usedMinor(
                        expenseEntries(listOf(record), splits, range.startMillis, range.endExclusiveMillis),
                        drillId,
                        categoryParents
                    ) > 0L
                }
            }.sortedByDescending { it.dateTime }
        }
        AppAlertDialog(
            onDismissRequest = { drillCategoryId = null },
            title = {
                Text(
                    stringResource(
                        R.string.category_records_title,
                        if (drillId == "__other__") stringResource(R.string.other_slice) else drillCategory?.displayName(isBangla) ?: ""
                    ), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp)) {
                    if (drillRecords.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_spending_period),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 380.dp)
                        ) {
                            drillRecords.forEach { record ->
                                item(key = record.id, contentType = "drillRecord") {
                                    val category = record.categoryId?.let { categoryById[it] }
                                    val sub = record.subCategoryId?.let { categoryById[it] }
                                    RecordRow(
                                        row = RecordListRow(
                                            record = record,
                                            walletName = walletNames[record.walletId] ?: "",
                                            toWalletName = record.toWalletId?.let { walletNames[it] },
                                            categoryName = category?.name,
                                            categoryNameBn = category?.nameBn,
                                            subCategoryName = sub?.name,
                                            subCategoryNameBn = sub?.nameBn,
                                            splitCount = splitCounts[record.id] ?: 0
                                        ),
                                        hidden = hideBalance,
                                        onClick = {
                                            drillCategoryId = null
                                            onRecordDetail(record.id)
                                        }
                                    )
                                    HorizontalDivider(color = dividerColor())
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { drillCategoryId = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showHealthInfo) {
        val health = insights.health
        AppAlertDialog(
            onDismissRequest = { showHealthInfo = false },
            title = { Text(stringResource(R.string.health_how), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(stringResource(R.string.health_savings_part, formatPoints(health.savingsPoints)))
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.health_budget_part, formatPoints(health.budgetPoints)))
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.health_debt_part, formatPoints(health.debtPoints)))
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.health_emergency_part, formatPoints(health.emergencyPoints)))
                    if (!insights.hasBudget) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.health_no_budget_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (insights.hasDebt) {
                                R.string.health_debt_note
                            } else {
                                R.string.health_no_debt_note
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (insights.hasDebt) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.monthly_debt_payment) +
                                ": " + moneyText(
                                    insights.monthlyDebtPaymentMinor,
                                    currency, hideBalance
                                ) + " · " + stringResource(
                                    R.string.debt_to_income,
                                    percentText(insights.debtToIncomeRatio * 100.0)
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHealthInfo = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

internal fun healthBandRes(band: HealthBand): Int = when (band) {
    HealthBand.GREAT -> R.string.health_great
    HealthBand.GOOD -> R.string.health_good
    HealthBand.FAIR -> R.string.health_fair
    HealthBand.LOW -> R.string.health_low
    HealthBand.AT_RISK -> R.string.health_at_risk
}

private fun formatPoints(points: Double): String =
    String.format(Locale.US, "%.1f", points)

private fun signedChange(changeMinor: Long, currency: String, hideBalance: Boolean): String {
    val sign = if (changeMinor > 0) "+" else if (changeMinor < 0) "−" else ""
    return sign + Money(kotlin.math.abs(changeMinor), currency).display(hideBalance)
}

@Composable
internal fun StatsCard(title: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(18.dp))
                    .pressClickable(onClick = onClick)
                else Modifier
            ),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
internal fun OverviewStat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = when {
                value.length > 16 -> 11.sp
                value.length > 12 -> 13.sp
                else -> 16.sp
            },
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PeriodChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .heightIn(min = Sizes.ChipHeight)
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Text(
            text = label,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 13.sp,
            maxLines = 1,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        modifier = Modifier.heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal data class DonutItem(
    val categoryId: String?,
    val label: String,
    val amountMinor: Long,
    val color: Color
)

@Composable
internal fun DonutChart(items: List<DonutItem>, totalMinor: Long, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        val stroke = 22.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke)
        )
        if (totalMinor > 0L) {
            var startAngle = -90f
            for (item in items) {
                val sweep = 360f * item.amountMinor.toFloat() / totalMinor.toFloat()
                if (sweep > 0f) {
                    drawArc(
                        color = item.color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                }
                startAngle += sweep
            }
        }
    }
}

internal data class ChartBucket(
    /** Short axis label: the bucket's first day (or month). */
    val label: String,
    /** Exact inclusive date span, e.g. "29\u201331 Dec 2026". */
    val detailLabel: String,
    val startMillis: Long,
    val endExclusiveMillis: Long,
    val incomeMinor: Long,
    val expenseMinor: Long
)

/** First / middle / last bucket labels, aligned to their slots. */
@Composable
private fun ChartAxisLabels(buckets: List<ChartBucket>) {
    if (buckets.isEmpty()) return
    val style = MaterialTheme.typography.labelSmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxWidth()) {
        Text(
            text = buckets.first().label,
            modifier = Modifier.align(Alignment.CenterStart),
            style = style, color = color, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (buckets.size >= 3) {
            Text(
                text = buckets[buckets.size / 2].label,
                modifier = Modifier.align(Alignment.Center),
                style = style, color = color, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (buckets.size >= 2) {
            Text(
                text = buckets.last().label,
                modifier = Modifier.align(Alignment.CenterEnd),
                style = style, color = color, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Tap a chart slot to select that bucket. */
private fun Modifier.bucketTap(count: Int, onSelect: (Int) -> Unit): Modifier =
    if (count <= 0) this else pointerInput(count) {
        detectTapGestures { offset ->
            val index = (offset.x / size.width * count).toInt()
            onSelect(index.coerceIn(0, count - 1))
        }
    }

private fun buildBuckets(
    records: List<com.hisabnest.app.data.local.RecordEntity>,
    range: CycleRange,
    granularity: Granularity
): List<ChartBucket> {
    // Bucket boundaries first (same boundaries/labels as before),
    // then one pass over records instead of rescanning all
    // records for every bucket.
    val starts = mutableListOf<Long>()
    val ends = mutableListOf<Long>()
    var cursor = startOfDayMillis(range.startMillis)
    while (cursor < range.endExclusiveMillis) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = cursor
        // Calendar arithmetic, not fixed 24h steps, so bucket
        // boundaries stay on local midnights across DST changes.
        val bucketEnd = when (granularity) {
            Granularity.DAILY -> {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                cal.timeInMillis
            }
            Granularity.WEEKLY -> {
                cal.add(Calendar.DAY_OF_MONTH, 7)
                cal.timeInMillis
            }
            Granularity.MONTHLY -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, 1)
                cal.timeInMillis
            }
        }
        val end = minOf(bucketEnd, range.endExclusiveMillis)
        starts.add(cursor)
        ends.add(end)
        cursor = end
        if (starts.size > 400) break
    }
    val incomes = LongArray(starts.size)
    val expenses = LongArray(starts.size)
    if (starts.isNotEmpty()) {
        for (record in records) {
            if (record.dateTime < starts.first() ||
                record.dateTime >= ends.last()
            ) {
                continue
            }
            // Last bucket whose start is <= dateTime.
            var index = starts.binarySearch(record.dateTime)
            if (index < 0) index = -index - 2
            if (index < 0 || record.dateTime >= ends[index]) continue
            when (record.type) {
                "INCOME" -> incomes[index] += record.amountMinor
                "EXPENSE" -> expenses[index] += record.amountMinor
            }
        }
    }
    val dayFmt = SimpleDateFormat("d MMM", Locale.getDefault())
    val dayYearFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    val monthFmt = SimpleDateFormat("MMM yyyy", Locale.getDefault())
    return starts.indices.map { index ->
        val start = starts[index]
        val endExclusive = ends[index]
        // Inclusive last day actually inside the bucket: a
        // partial final week/month must say so, not imply a
        // full week/month it does not cover.
        val lastDay = endExclusive - 1L
        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        val lastCal = Calendar.getInstance().apply { timeInMillis = lastDay }
        val sameDay = startCal.get(Calendar.YEAR) == lastCal.get(Calendar.YEAR) &&
            startCal.get(Calendar.DAY_OF_YEAR) == lastCal.get(Calendar.DAY_OF_YEAR)
        val fullMonth = granularity == Granularity.MONTHLY &&
            startCal.get(Calendar.DAY_OF_MONTH) == 1 &&
            lastCal.get(Calendar.DAY_OF_MONTH) ==
            lastCal.getActualMaximum(Calendar.DAY_OF_MONTH) &&
            startCal.get(Calendar.MONTH) == lastCal.get(Calendar.MONTH)
        val detail = when {
            fullMonth -> monthFmt.format(Date(start))
            sameDay -> dayYearFmt.format(Date(start))
            startCal.get(Calendar.YEAR) != lastCal.get(Calendar.YEAR) ->
                "${dayYearFmt.format(Date(start))} \u2013 " +
                    dayYearFmt.format(Date(lastDay))
            startCal.get(Calendar.MONTH) == lastCal.get(Calendar.MONTH) ->
                "${startCal.get(Calendar.DAY_OF_MONTH)}\u2013" +
                    dayYearFmt.format(Date(lastDay))
            else -> "${dayFmt.format(Date(start))} \u2013 " +
                dayYearFmt.format(Date(lastDay))
        }
        ChartBucket(
            label = if (fullMonth) {
                monthFmt.format(Date(start))
            } else {
                dayFmt.format(Date(start))
            },
            detailLabel = detail,
            startMillis = start,
            endExclusiveMillis = endExclusive,
            incomeMinor = incomes[index],
            expenseMinor = expenses[index]
        )
    }
}

private fun buildTrend(
    records: List<com.hisabnest.app.data.local.RecordEntity>,
    range: CycleRange,
    startBalanceMinor: Long,
    nowMillis: Long
): List<Long> {
    val end = minOf(range.endExclusiveMillis, nowMillis + 1L)
    if (end <= range.startMillis) return listOf(startBalanceMinor)
    val days = max(1, ((end - range.startMillis) / (24L * 60 * 60 * 1000)).toInt())
    val stride = max(1, days / 60)
    // One pass: net change per day index, instead of filtering
    // all records again for every day in the range.
    val firstDayStart = startOfDayMillis(range.startMillis)
    val dayCount = max(
        1,
        ((end - firstDayStart + 24L * 60 * 60 * 1000 - 1) /
            (24L * 60 * 60 * 1000)).toInt()
    )
    val dailyNet = LongArray(dayCount)
    for (record in records) {
        if (record.dateTime < firstDayStart || record.dateTime >= end) {
            continue
        }
        val index = ((record.dateTime - firstDayStart) /
            (24L * 60 * 60 * 1000)).toInt()
        if (index !in dailyNet.indices) continue
        when (record.type) {
            "INCOME" -> dailyNet[index] += record.amountMinor
            "EXPENSE" -> dailyNet[index] -= record.amountMinor
        }
    }
    val points = mutableListOf<Long>()
    var balance = startBalanceMinor
    var dayStart = firstDayStart
    var index = 0
    while (dayStart < end) {
        val dayEnd = minOf(dayStart + 24L * 60 * 60 * 1000, end)
        if (index in dailyNet.indices) balance += dailyNet[index]
        if (index % stride == 0 || dayEnd >= end) points.add(balance)
        dayStart = dayEnd
        index++
    }
    return if (points.isEmpty()) listOf(startBalanceMinor) else points
}

@Composable
internal fun BarChart(
    values: List<Long>,
    color: Color,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null
) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val maxValue = max(1L, values.max())
        val gap = 3.dp.toPx()
        val slotWidth = size.width / values.size
        // Cap the bar so Weekly/Monthly (few buckets) don't
        // become huge blocks while Daily stays thin; the bar
        // is centred in its slot either way.
        val barWidth = (slotWidth - gap)
            .coerceIn(2.dp.toPx(), 28.dp.toPx())
        drawLine(
            color = track,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        values.forEachIndexed { index, value ->
            val fraction = value.toFloat() / maxValue.toFloat()
            val barHeight = (size.height * fraction).coerceAtLeast(if (value > 0) 3.dp.toPx() else 0f)
            drawRoundRect(
                color = if (selectedIndex == null || index == selectedIndex) {
                    color
                } else {
                    color.copy(alpha = 0.4f)
                },
                topLeft = Offset(
                    index * slotWidth + (slotWidth - barWidth) / 2f,
                    size.height - barHeight
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
private fun CashFlowChart(
    buckets: List<ChartBucket>,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null
) {
    val incomeColor = HisabColors.IncomeGraphic
    val expenseColor = HisabColors.ExpenseGraphic
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        if (buckets.isEmpty()) return@Canvas
        val maxValue = max(
            1L,
            max(buckets.maxOf { it.incomeMinor }, buckets.maxOf { it.expenseMinor })
        )
        val gap = 4.dp.toPx()
        val slotWidth = size.width / buckets.size
        // Same cap as BarChart: the income+expense pair is at
        // most 48dp wide and centred in its slot, so few-bucket
        // ranges don't fill the whole card.
        val pairWidth = (slotWidth - gap)
            .coerceIn(4.dp.toPx(), 48.dp.toPx())
        val barWidth = (pairWidth - 2.dp.toPx()) / 2f
        drawLine(
            color = track,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        buckets.forEachIndexed { index, bucket ->
            val x = index * slotWidth + (slotWidth - pairWidth) / 2f
            val incomeHeight = size.height * bucket.incomeMinor.toFloat() / maxValue.toFloat()
            val expenseHeight = size.height * bucket.expenseMinor.toFloat() / maxValue.toFloat()
            val dim = selectedIndex != null && index != selectedIndex
            if (incomeHeight > 0f) {
                drawRoundRect(
                    color = if (dim) incomeColor.copy(alpha = 0.4f) else incomeColor,
                    topLeft = Offset(x, size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
            if (expenseHeight > 0f) {
                drawRoundRect(
                    color = if (dim) expenseColor.copy(alpha = 0.4f) else expenseColor,
                    topLeft = Offset(x + barWidth + 2.dp.toPx(), size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun TrendChart(points: List<Long>, color: Color, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val minValue = points.min()
        val maxValue = points.max()
        val span = max(1L, maxValue - minValue)
        fun xFor(index: Int): Float =
            if (points.size == 1) size.width / 2f
            else size.width * index.toFloat() / (points.size - 1).toFloat()
        fun yFor(value: Long): Float {
            val fraction = (value - minValue).toFloat() / span.toFloat()
            return size.height - (fraction * (size.height - 12.dp.toPx()) + 6.dp.toPx())
        }
        drawLine(
            color = track,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
        if (points.size == 1) {
            drawCircle(color, radius = 4.dp.toPx(), center = Offset(xFor(0), yFor(points[0])))
            return@Canvas
        }
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = xFor(index)
            val y = yFor(value)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(
            color,
            radius = 4.dp.toPx(),
            center = Offset(xFor(points.lastIndex), yFor(points.last()))
        )
    }
}

@Composable
internal fun HealthJar(score: Int, modifier: Modifier = Modifier) {
    val fillColor = when {
        score >= 70 -> HisabColors.IncomeGraphic
        score >= 50 -> Color(0xFFC98A3B)
        else -> HisabColors.ExpenseGraphic
    }
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier) {
        val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        val fraction = score.coerceIn(0, 100) / 100f
        val fillHeight = size.height * fraction
        val inset = 1.dp.toPx()
        // Clip the fill to the jar's rounded outline; drawing it
        // as its own full-width round rect spilled past the
        // outline on the sides and bottom corners.
        val jarPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = inset,
                    top = inset,
                    right = size.width - inset,
                    bottom = size.height - inset,
                    cornerRadius = corner
                )
            )
        }
        clipPath(jarPath) {
            drawRect(
                color = fillColor.copy(alpha = 0.85f),
                topLeft = Offset(0f, size.height - fillHeight),
                size = Size(size.width, fillHeight)
            )
        }
        drawRoundRect(
            color = outline,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = corner,
            style = Stroke(width = 2.dp.toPx())
        )
    }
}
