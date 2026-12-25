package com.hisabnest.app.ui.regulars

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.CuedLazyColumn


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.BillEntity
import com.hisabnest.app.data.local.BillOccurrenceEntity
import com.hisabnest.app.data.local.PlannedPaymentEntity
import com.hisabnest.app.domain.BillSchedule
import com.hisabnest.app.domain.BillStatus
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.emi.EmiListContent
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SwitchRow
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.WalletPickerDialog
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.common.rememberNowOnResume
import com.hisabnest.app.ui.dps.DpsListScreen
import com.hisabnest.app.ui.goals.GoalsScreen
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun frequencyLabel(frequency: String): String = stringResource(
    when (frequency) {
        "WEEKLY" -> R.string.frequency_weekly
        "QUARTERLY" -> R.string.frequency_quarterly
        "YEARLY" -> R.string.frequency_yearly
        "CUSTOM" -> R.string.frequency_custom
        else -> R.string.frequency_monthly
    }
)

@Composable
fun billStatusLabel(status: BillStatus, daysUntil: Int): String = when (status) {
    BillStatus.PAID -> stringResource(R.string.paid)
    BillStatus.SKIPPED -> stringResource(R.string.skipped)
    BillStatus.OVERDUE -> stringResource(R.string.overdue)
    BillStatus.DUE -> stringResource(R.string.due_today)
    BillStatus.UPCOMING -> if (daysUntil == 1) {
        stringResource(R.string.due_tomorrow)
    } else {
        stringResource(R.string.due_in_days, daysUntil)
    }
}

@Composable
fun billStatusColors(status: BillStatus): Pair<Color, Color> = when (status) {
    BillStatus.PAID -> HisabColors.Income.copy(alpha = 0.14f) to HisabColors.Income
    BillStatus.SKIPPED ->
        MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    BillStatus.OVERDUE -> HisabColors.Expense.copy(alpha = 0.14f) to HisabColors.Expense
    BillStatus.DUE -> HisabColors.Warning.copy(alpha = 0.16f) to HisabColors.Warning
    BillStatus.UPCOMING ->
        MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
}

@Composable
fun RegularsScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    cycleStartDay: Int,
    onAddBill: () -> Unit,
    onBillDetail: (String) -> Unit,
    onAddPlanned: () -> Unit,
    onPlannedEdit: (String) -> Unit,
    onGoalDetail: (String) -> Unit,
    onAddGoal: (String?, String?) -> Unit,
    onVault: () -> Unit,
    onAddDps: () -> Unit,
    onDpsDetail: (String) -> Unit,
    onMessage: (String) -> Unit,
    onAddEmi: () -> Unit = {},
    onEmiDetail: (String) -> Unit = {},
    onLoanDetail: (String) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    var tab by rememberSaveable { mutableStateOf("BILLS") }
    // One hoisted list state serves every inner tab (bottom-bar
    // reselection scrolls it to top); reset it when the inner tab
    // changes so a scrolled Bills list does not open Goals midway.
    var firstTab by remember { mutableStateOf(true) }
    LaunchedEffect(tab) {
        if (firstTab) firstTab = false
        else listState?.scrollToItem(0)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.tab_regulars))
        Spacer(Modifier.height(12.dp))
        FilterChipRow(
            options = listOf(
                "BILLS" to stringResource(R.string.bills_tab),
                "PLANNED" to stringResource(R.string.planned_tab),
                "GOALS" to stringResource(R.string.goals_title),
                "DPS" to stringResource(R.string.dps_title),
                "EMI" to stringResource(R.string.emi_title),
                "SUBSCRIPTIONS" to
                    stringResource(R.string.subscriptions_tab)
            ),
            selectedKey = tab,
            onSelect = { tab = it },
            scrollable = true
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f)) {
            when (tab) {
                "PLANNED" -> PlannedTab(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    onAddPlanned = onAddPlanned,
                    onPlannedEdit = onPlannedEdit,
                    onMessage = onMessage,
                    listState = listState
                )
                "GOALS" -> GoalsScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    onBack = null,
                    onGoalDetail = onGoalDetail,
                    onAddGoal = onAddGoal,
                    onVault = onVault,
                    onMessage = onMessage,
                    listState = listState
                )
                "EMI" -> EmiListContent(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    onBack = null,
                    onAddEmi = onAddEmi,
                    onOpenEmi = onEmiDetail,
                    onOpenLoan = onLoanDetail,
                    listState = listState
                )
                "SUBSCRIPTIONS" -> SubscriptionsTab(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    cycleStartDay = cycleStartDay,
                    onAddBill = onAddBill,
                    onBillDetail = onBillDetail,
                    listState = listState
                )
                "DPS" -> DpsListScreen(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    onBack = null,
                    onAddDps = onAddDps,
                    onDpsDetail = onDpsDetail,
                    listState = listState
                )
                else -> BillsTab(
                    financeViewModel = financeViewModel,
                    hideBalance = hideBalance,
                    cycleStartDay = cycleStartDay,
                    onAddBill = onAddBill,
                    onBillDetail = onBillDetail,
                    onMessage = onMessage,
                    listState = listState
                )
            }
        }
    }
}

@Composable
private fun BillsTab(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    cycleStartDay: Int,
    onAddBill: () -> Unit,
    onBillDetail: (String) -> Unit,
    onMessage: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val occurrences by financeViewModel.billOccurrences.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val isBangla = isBanglaLocale()
    var payTarget by remember { mutableStateOf<Pair<BillEntity, BillOccurrenceEntity>?>(null) }
    val billPaidMessage = stringResource(R.string.bill_paid_message)
    val failedMessage = stringResource(R.string.action_failed)
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(bills.isNotEmpty())
    val cycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val previousCycle = remember(cycle, cycleStartDay) {
        MonthlyCycle.shift(cycle, cycleStartDay, -1)
    }
    val billsById = remember(bills) { bills.associateBy { it.id } }
    val occurrencesByBill = remember(occurrences) {
        occurrences.groupBy { it.billId }
    }
    val currency = bills.firstOrNull()?.currency ?: "BDT"

    fun occurrenceAmount(occurrence: BillOccurrenceEntity): Long =
        occurrence.paidAmountMinor
            ?: billsById[occurrence.billId]?.amountMinor
            ?: 0L

    val cycleOccurrences = remember(
        occurrences, cycle, billsById, currency
    ) {
        occurrences.filter {
            it.dueDate >= cycle.startMillis &&
                it.dueDate < cycle.endExclusiveMillis &&
                billsById[it.billId]?.currency == currency
        }
    }
    // All cycle totals in one remembered pass.
    val cycleTotals = remember(cycleOccurrences, billsById, now) {
        var expected = 0L
        var paid = 0L
        var unpaid = 0L
        var overdue = 0L
        for (occurrence in cycleOccurrences) {
            val amount = occurrenceAmount(occurrence)
            if (occurrence.status != "SKIPPED") expected += amount
            if (occurrence.status == "PAID") paid += amount
            if (occurrence.status == "UPCOMING") unpaid += amount
            if (BillSchedule.status(
                    occurrence.status, occurrence.dueDate, now
                ) == BillStatus.OVERDUE
            ) {
                overdue += amount
            }
        }
        listOf(expected, paid, unpaid, overdue)
    }
    val expected = cycleTotals[0]
    val paid = cycleTotals[1]
    val unpaid = cycleTotals[2]
    val overdue = cycleTotals[3]
    val previousPaid = remember(
        occurrences, previousCycle, billsById, currency
    ) {
        occurrences
            .filter {
                it.status == "PAID" &&
                    it.dueDate >= previousCycle.startMillis &&
                    it.dueDate < previousCycle.endExclusiveMillis &&
                    billsById[it.billId]?.currency == currency
            }
            .sumOf { occurrenceAmount(it) }
    }
    val completion = if (expected > 0) {
        paid.toDouble() / expected.toDouble() * 100.0
    } else {
        0.0
    }

    // Next unpaid occurrence per bill, overdue first.
    // Occurrences are grouped by bill once, not refiltered
    // twice for every bill on every recomposition.
    val nextByBill = remember(bills, occurrencesByBill, now) {
        bills.mapNotNull { bill ->
            val billOccurrences =
                occurrencesByBill[bill.id].orEmpty()
            val next = billOccurrences
                .filter { it.status == "UPCOMING" }
                .minByOrNull { it.dueDate }
            val lastSettled = billOccurrences
                .filter { it.status != "UPCOMING" }
                .maxByOrNull { it.dueDate }
            val display = next ?: lastSettled
            if (display == null) null else bill to display
        }.sortedWith(
        compareBy(
            { (_, occurrence) ->
                when (BillSchedule.status(occurrence.status, occurrence.dueDate, now)) {
                    BillStatus.OVERDUE -> 0
                    BillStatus.DUE -> 1
                    BillStatus.UPCOMING -> 2
                    BillStatus.PAID -> 3
                    BillStatus.SKIPPED -> 4
                }
            },
            { (_, occurrence) -> occurrence.dueDate }
            )
        )
    }
    val categoryById = remember(categories) {
        categories.associateBy { it.id }
    }
    val byCategory = remember(cycleOccurrences, billsById) {
        cycleOccurrences
            .filter { it.status != "SKIPPED" }
            .groupBy { occurrence ->
                billsById[occurrence.billId]?.categoryId
            }
            .mapValues { (_, items) ->
                items.sumOf { occurrenceAmount(it) }
            }
            .entries
            .sortedByDescending { it.value }
    }

    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Sizes.BottomBarClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.bills_tab),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    modifier = Modifier.size(Sizes.IconButtonSize),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                    IconButton(onClick = onAddBill, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_bill),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
        if (bills.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (bills.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Receipt,
                    title = stringResource(R.string.no_bills_title),
                    message = stringResource(R.string.no_bills_message),
                    cta = stringResource(R.string.add_bill),
                    onCta = onAddBill
                )
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(16.dp)) {
                        Row {
                            Text(
                                text = stringResource(
                                    R.string.bills_cycle_paid_percent,
                                    completion.toInt()
                                ),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(
                                    R.string.bills_remaining,
                                    Money(unpaid, currency).display(hideBalance)
                                ),
                                modifier = Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.bills_paid_of,
                                Money(paid, currency).display(hideBalance),
                                Money(expected, currency).display(hideBalance)
                            ),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        ThinProgressBar(
                            percent = completion,
                            color = HisabColors.Primary
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            InsightStat(
                                label = stringResource(R.string.bills_active_count),
                                value = bills.count { it.active }.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            InsightStat(
                                label = stringResource(R.string.bills_expected),
                                value = Money(expected, currency).display(hideBalance),
                                modifier = Modifier.weight(1f)
                            )
                            InsightStat(
                                label = stringResource(R.string.overdue),
                                value = Money(overdue, currency).display(hideBalance),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.bills_previous_cycle_paid,
                                Money(previousPaid, currency).display(hideBalance)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (byCategory.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.category_breakdown)
                    )
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val maxValue = byCategory.maxOf { it.value }
                                .coerceAtLeast(1L)
                            byCategory.forEach { (categoryId, amount) ->
                                val category = categoryById[categoryId]
                                Column {
                                    Row {
                                        Text(
                                            text = category?.displayName(isBangla)
                                                ?: stringResource(
                                                    R.string.no_category
                                                ),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = Money(amount, currency)
                                                .display(hideBalance),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    ThinProgressBar(
                                        percent = amount.toDouble() /
                                            maxValue.toDouble() * 100.0,
                                        color = HisabColors.Primary,
                                        heightDp = 6
                                    )
                                }
                            }
                        }
                    }
                }
            }
            items(nextByBill, key = { it.first.id }, contentType = { "nextByBill" }) { (bill, occurrence) ->
                BillRow(
                    bill = bill,
                    occurrence = occurrence,
                    hideBalance = hideBalance,
                    now = now,
                    onClick = { onBillDetail(bill.id) },
                    onPay = { payTarget = bill to occurrence }
                )
            }
        }
    }

    val target = payTarget
    if (target != null) {
        PayBillDialog(
            financeViewModel = financeViewModel,
            bill = target.first,
            occurrence = target.second,
            hideBalance = hideBalance,
            onDismiss = { payTarget = null },
            onPaid = {
                payTarget = null
                onMessage(billPaidMessage)
            },
            onError = { onMessage(failedMessage) }
        )
    }
}

@Composable
private fun InsightStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BillRow(
    bill: BillEntity,
    occurrence: BillOccurrenceEntity,
    hideBalance: Boolean,
    now: Long,
    onClick: () -> Unit,
    onPay: () -> Unit
) {
    val status = BillSchedule.status(occurrence.status, occurrence.dueDate, now)
    val daysUntil = BillSchedule.daysUntilDue(occurrence.dueDate, now)
    val (chipContainer, chipContent) = billStatusColors(status)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Receipt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = bill.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = frequencyLabel(bill.frequency) + " · " +
                        formatDate(occurrence.dueDate) +
                        if (!bill.active) {
                            " · " + stringResource(R.string.paused)
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = bill.amountMinor?.let {
                        Money(it, bill.currency).display(hideBalance)
                    } ?: stringResource(R.string.variable_amount),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                StatusChip(
                    text = billStatusLabel(status, daysUntil),
                    container = chipContainer,
                    content = chipContent
                )
            }
            if (occurrence.status == "UPCOMING" && bill.active) {
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onPay,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.pay),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PayBillDialog(
    financeViewModel: FinanceViewModel,
    bill: BillEntity,
    occurrence: BillOccurrenceEntity,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onPaid: () -> Unit,
    onError: () -> Unit = {}
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val visibleWallets = wallets.filter {
        !it.wallet.hidden && it.wallet.currency == bill.currency
    }
    var amountText by rememberSaveable(occurrence.id) {
        mutableStateOf(
            bill.amountMinor?.let { minorToInput(it, bill.currency) } ?: ""
        )
    }
    var walletId by rememberSaveable(occurrence.id) {
        mutableStateOf(
            bill.walletId?.takeIf { id ->
                visibleWallets.any { it.wallet.id == id }
            } ?: visibleWallets.firstOrNull()?.wallet?.id
        )
    }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    // Wallets may arrive after first composition; pick a default then.
    LaunchedEffect(visibleWallets) {
        if (walletId == null) {
            walletId = bill.walletId?.takeIf { id ->
                visibleWallets.any { it.wallet.id == id }
            } ?: visibleWallets.firstOrNull()?.wallet?.id
        }
    }
    val wallet = visibleWallets.firstOrNull { it.wallet.id == walletId }
    val amountMinor = parseAmountMinor(amountText, bill.currency)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.pay_bill_title, bill.name), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.bill_due_date_value,
                        formatDate(occurrence.dueDate)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AmountField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.amount),
                    errorText = if (amountText.isNotBlank() &&
                        amountMinor == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                PickerRow(
                    label = stringResource(R.string.wallet),
                    value = wallet?.let {
                        "${it.wallet.name} · " +
                            Money(it.balanceMinor, it.wallet.currency)
                                .display(hideBalance)
                    } ?: stringResource(R.string.choose_wallet),
                    onClick = { showWalletPicker = true }
                )
                if (visibleWallets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.create_wallet_first),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = walletId
                    if (chosen != null && amountMinor != null && !submitting) {
                        submitting = true
                        financeViewModel.payBillOccurrence(
                            occurrence.id, chosen, amountMinor
                        ) { ok ->
                            submitting = false
                            if (ok) onPaid() else onError()
                        }
                    }
                },
                enabled = walletId != null && amountMinor != null && !submitting,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.pay), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = visibleWallets,
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = { picked ->
                walletId = picked.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@Composable
fun BillDetailScreen(
    financeViewModel: FinanceViewModel,
    billId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    onMessage: (String) -> Unit
) {
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val occurrences by financeViewModel.billOccurrences.collectAsStateWithLifecycle()
    val bill = bills.firstOrNull { it.id == billId }
    var payTarget by remember { mutableStateOf<BillOccurrenceEntity?>(null) }
    var undoTarget by remember { mutableStateOf<BillOccurrenceEntity?>(null) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    val billPaidMessage = stringResource(R.string.bill_paid_message)
    val billSkippedMessage = stringResource(R.string.bill_skipped_message)
    val billSnoozedMessage = stringResource(R.string.bill_snoozed_message)
    val billUndoneMessage = stringResource(R.string.bill_payment_undone)
    val failedMessage = stringResource(R.string.action_failed)
    val doneMessage = stringResource(R.string.done_message)
    val deletedMessage = stringResource(R.string.deleted_message)
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(bill != null)
    var busy by remember { mutableStateOf(false) }
    val billOccurrences = remember(occurrences, billId) {
        occurrences
            .filter { it.billId == billId }
            .sortedByDescending { it.dueDate }
            .take(24)
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = bill?.name ?: stringResource(R.string.bills_tab),
                onBack = onBack
            )
        }
        if (bill == null) {
            item {
                if (!loaded) {
                    LoadingIndicator()
                } else {
                    Text(
                        text = stringResource(R.string.item_not_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@CuedLazyColumn
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = bill.amountMinor?.let {
                            Money(it, bill.currency).display(hideBalance)
                        } ?: stringResource(R.string.variable_amount),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = frequencyLabel(bill.frequency) + " · " +
                            stringResource(
                                if (bill.style == "VARIABLE") {
                                    R.string.bill_variable
                                } else {
                                    R.string.bill_fixed
                                }
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.bill_reminder_value,
                            bill.reminderOffsetsDays,
                            bill.reminderTime
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    SwitchRow(
                        title = stringResource(R.string.bill_active),
                        checked = bill.active,
                        onCheckedChange = { active ->
                            financeViewModel.setBillActive(bill.id, active)
                        }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onEdit(bill.id) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showDelete = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    , maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item { SectionHeader(title = stringResource(R.string.bill_occurrences)) }
        items(billOccurrences, key = { it.id }, contentType = { "billOccurrences" }) { occurrence ->
            val status = BillSchedule.status(occurrence.status, occurrence.dueDate, now)
            val daysUntil = BillSchedule.daysUntilDue(occurrence.dueDate, now)
            val (chipContainer, chipContent) = billStatusColors(status)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = formatDate(occurrence.dueDate),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (occurrence.paidAmountMinor != null) {
                                Text(
                                    text = Money(
                                        occurrence.paidAmountMinor, bill.currency
                                    ).display(hideBalance),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (occurrence.snoozedUntil != null &&
                                occurrence.status == "UPCOMING"
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.bill_snoozed_until,
                                        formatDate(occurrence.snoozedUntil)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        StatusChip(
                            text = billStatusLabel(status, daysUntil),
                            container = chipContainer,
                            content = chipContent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (occurrence.status) {
                            "UPCOMING" -> {
                                Button(
                                    onClick = { payTarget = occurrence },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(stringResource(R.string.pay), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        financeViewModel.skipBillOccurrence(
                                            occurrence.id
                                        ) { ok ->
                                            busy = false
                                            onMessage(
                                                if (ok) billSkippedMessage
                                                else failedMessage
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(stringResource(R.string.skip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        financeViewModel.snoozeBillOccurrence(
                                            occurrence.id
                                        ) { ok ->
                                            busy = false
                                            onMessage(
                                                if (ok) billSnoozedMessage
                                                else failedMessage
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(stringResource(R.string.snooze), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            "PAID" -> {
                                OutlinedButton(
                                    onClick = { undoTarget = occurrence },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(stringResource(R.string.undo_payment), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            "SKIPPED" -> {
                                OutlinedButton(
                                    onClick = {
                                        // No result callback in the VM.
                                        financeViewModel.unskipBillOccurrence(
                                            occurrence.id
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(stringResource(R.string.unskip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    val currentBill = bill
    val target = payTarget
    if (target != null && currentBill != null) {
        PayBillDialog(
            financeViewModel = financeViewModel,
            bill = currentBill,
            occurrence = target,
            hideBalance = hideBalance,
            onDismiss = { payTarget = null },
            onPaid = {
                payTarget = null
                onMessage(billPaidMessage)
            },
            onError = { onMessage(failedMessage) }
        )
    }
    val undo = undoTarget
    if (undo != null) {
        AppAlertDialog(
            onDismissRequest = { undoTarget = null },
            title = { Text(stringResource(R.string.undo_payment), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Text(stringResource(R.string.undo_payment_message)) },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        financeViewModel.undoBillPayment(undo.id) { ok ->
                            busy = false
                            undoTarget = null
                            onMessage(
                                if (ok) billUndoneMessage else failedMessage
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { undoTarget = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    if (showDelete && currentBill != null) {
        AppAlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.delete_bill_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Text(stringResource(R.string.delete_bill_message)) },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        financeViewModel.deleteBill(currentBill.id) { ok ->
                            busy = false
                            showDelete = false
                            if (ok) {
                                onMessage(deletedMessage)
                                onDeleted()
                            } else {
                                onMessage(failedMessage)
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.delete), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
private fun PlannedTab(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onAddPlanned: () -> Unit,
    onPlannedEdit: (String) -> Unit,
    onMessage: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val planned by financeViewModel.plannedPayments.collectAsStateWithLifecycle()
    val confirmedMessage = stringResource(R.string.planned_confirmed_message)
    val skippedMessage = stringResource(R.string.planned_skipped_message)
    val failedMessage = stringResource(R.string.action_failed)
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(planned.isNotEmpty())
    var busyId by remember { mutableStateOf<String?>(null) }
    val dueAsk = remember(planned, now) {
        planned.filter {
            it.active && it.mode == "ASK_CONFIRM" &&
                it.nextDueDate <= now
        }
    }

    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Sizes.BottomBarClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.planned_tab),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    modifier = Modifier.size(Sizes.IconButtonSize),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                    IconButton(onClick = onAddPlanned, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_planned),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
        if (dueAsk.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = HisabColors.Warning.copy(alpha = 0.14f),
        border = cardBorder()
    ) {
                    Text(
                        text = stringResource(
                            R.string.planned_due_count, dueAsk.size
                        ),
                        modifier = Modifier.padding(16.dp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (planned.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (planned.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.DateRange,
                    title = stringResource(R.string.no_planned_title),
                    message = stringResource(R.string.no_planned_message),
                    cta = stringResource(R.string.add_planned),
                    onCta = onAddPlanned
                )
            }
        } else {
            items(planned, key = { it.id }, contentType = { "planned" }) { item ->
                PlannedRow(
                    item = item,
                    hideBalance = hideBalance,
                    now = now,
                    onClick = { onPlannedEdit(item.id) },
                    busy = busyId == item.id,
                    onConfirm = {
                        busyId = item.id
                        financeViewModel.confirmPlannedPayment(item.id) { ok ->
                            busyId = null
                            onMessage(
                                if (ok) confirmedMessage else failedMessage
                            )
                        }
                    },
                    onSkip = {
                        busyId = item.id
                        financeViewModel.skipPlannedPayment(item.id) { ok ->
                            busyId = null
                            onMessage(
                                if (ok) skippedMessage else failedMessage
                            )
                        }
                    },
                    onActiveChange = { active ->
                        financeViewModel.setPlannedActive(item.id, active)
                    }
                )
            }
        }
    }
}

@Composable
private fun PlannedRow(
    item: PlannedPaymentEntity,
    hideBalance: Boolean,
    now: Long,
    onClick: () -> Unit,
    onConfirm: () -> Unit,
    onSkip: () -> Unit,
    onActiveChange: (Boolean) -> Unit,
    busy: Boolean = false
) {
    val due = item.active && item.nextDueDate <= now
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = frequencyLabel(item.frequency) + " · " +
                            stringResource(
                                if (item.mode == "AUTO_CREATE") {
                                    R.string.planned_auto
                                } else {
                                    R.string.planned_ask
                                }
                            ) + " · " + formatDate(item.nextDueDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Money(item.amountMinor, item.currency)
                        .display(hideBalance),
                    modifier = Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Switch(checked = item.active, onCheckedChange = onActiveChange)
            }
            if (due && item.mode == "ASK_CONFIRM") {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConfirm,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onSkip,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.skip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * Subscriptions (kit 10.6): bills whose category is Subscriptions
 * (or a subcategory of it), with the per-cycle total.
 */
@Composable
private fun SubscriptionsTab(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    cycleStartDay: Int,
    onAddBill: () -> Unit,
    onBillDetail: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val occurrences by financeViewModel.billOccurrences
        .collectAsStateWithLifecycle()
    val categories by financeViewModel.categories
        .collectAsStateWithLifecycle()
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(bills.isNotEmpty())
    val cycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val subscriptionCategoryIds = remember(categories) {
        categories.filter {
            it.id == "cat_exp_subscriptions" ||
                it.parentId == "cat_exp_subscriptions"
        }.map { it.id }.toSet()
    }
    val subscriptions = remember(bills, subscriptionCategoryIds) {
        bills.filter { it.categoryId in subscriptionCategoryIds }
    }
    val subscriptionsById = remember(subscriptions) {
        subscriptions.associateBy { it.id }
    }
    val occurrencesByBill = remember(occurrences) {
        occurrences.groupBy { it.billId }
    }
    val currency = subscriptions.firstOrNull()?.currency ?: "BDT"
    val cycleTotal = remember(
        occurrences, cycle, subscriptionsById, currency
    ) {
        occurrences.filter { occurrence ->
            occurrence.dueDate >= cycle.startMillis &&
                occurrence.dueDate < cycle.endExclusiveMillis &&
                occurrence.status != "SKIPPED" &&
                subscriptionsById[occurrence.billId]
                    ?.currency == currency
        }.sumOf { occurrence ->
            occurrence.paidAmountMinor
                ?: subscriptionsById[occurrence.billId]?.amountMinor
                ?: 0L
        }
    }
    val nextByBill = remember(subscriptions, occurrencesByBill) {
        subscriptions.mapNotNull { bill ->
            val billOccurrences =
                occurrencesByBill[bill.id].orEmpty()
            val next = billOccurrences
                .filter { it.status == "UPCOMING" }
                .minByOrNull { it.dueDate }
            val lastSettled = billOccurrences
                .filter { it.status != "UPCOMING" }
                .maxByOrNull { it.dueDate }
            val display = next ?: lastSettled
            if (display == null) null else bill to display
        }.sortedBy { it.second.dueDate }
    }

    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Sizes.BottomBarClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.subscriptions_tab),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    modifier = Modifier.size(Sizes.IconButtonSize),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                    IconButton(onClick = onAddBill, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(
                                R.string.add_bill
                            ),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }
        if (subscriptions.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (subscriptions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Receipt,
                    title = stringResource(
                        R.string.subscriptions_empty_title
                    ),
                    message = stringResource(
                        R.string.subscriptions_empty_message
                    ),
                    cta = stringResource(R.string.add_bill),
                    onCta = onAddBill
                )
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(
                                R.string.subscriptions_monthly_total
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Money(cycleTotal, currency)
                                .display(hideBalance),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            items(nextByBill, key = { it.first.id }, contentType = { "nextByBill" }) { (bill, occurrence) ->
                BillRow(
                    bill = bill,
                    occurrence = occurrence,
                    hideBalance = hideBalance,
                    now = now,
                    onClick = { onBillDetail(bill.id) },
                    onPay = { onBillDetail(bill.id) }
                )
            }
        }
    }
}
