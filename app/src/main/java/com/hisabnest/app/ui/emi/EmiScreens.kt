package com.hisabnest.app.ui.emi

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.EmiPlanEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.repo.EmiSummary
import com.hisabnest.app.data.repo.emiSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.ConfirmDialog
import com.hisabnest.app.ui.common.DebtCard
import com.hisabnest.app.ui.common.DebtDatePickerDialog
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.NumberField
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.PrimaryButton
import com.hisabnest.app.ui.common.SchedulePreview
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.TextFieldRow
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.ToggleRow
import com.hisabnest.app.ui.common.WalletPickerDialog
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.parsePercentX100
import com.hisabnest.app.ui.common.percentText
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun EmiScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAddEmi: () -> Unit,
    onOpenEmi: (String) -> Unit,
    onOpenLoan: (String) -> Unit
) {
    EmiListContent(
        financeViewModel = financeViewModel,
        hideBalance = hideBalance,
        onBack = onBack,
        onAddEmi = onAddEmi,
        onOpenEmi = onOpenEmi,
        onOpenLoan = onOpenLoan
    )
}

/** EMI tab content; also used as the standalone EMI screen. */
@Composable
fun EmiListContent(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: (() -> Unit)? = null,
    onAddEmi: () -> Unit,
    onOpenEmi: (String) -> Unit,
    onOpenLoan: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val plans by financeViewModel.emiPlans.collectAsStateWithLifecycle()
    val installments by financeViewModel.emiInstallments.collectAsStateWithLifecycle()
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val loanPayments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    val summaries = remember(plans, installments) {
        plans.map { emiSummary(it, installments) }
    }
    val activeLoans = remember(loans, loanPayments) {
        loans.filter { it.status == "ACTIVE" && it.months > 0 }
            .map { loanSummary(it, loanPayments) }
    }
    CuedLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp, top = 16.dp,
            // Embedded in Regulars (no back): clear the pill.
            bottom = if (onBack == null) Sizes.BottomBarClearance
            else 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.emi_title),
                onBack = onBack,
                actionIcon = {
                    Surface(
                        modifier = Modifier.size(Sizes.IconButtonSize),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                        IconButton(onClick = onAddEmi, modifier = Modifier.size(Sizes.IconButtonSize)) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.add_emi),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        }
        if (summaries.isEmpty() && activeLoans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CreditCard,
                    title = stringResource(R.string.no_emi_title),
                    message = stringResource(R.string.no_emi_message),
                    cta = stringResource(R.string.add_emi),
                    onCta = onAddEmi
                )
            }
        }
        if (summaries.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.emi_plans)) }
            items(summaries, key = { it.plan.id }, contentType = { "summaries" }) { summary ->
                EmiRow(summary, hideBalance) { onOpenEmi(summary.plan.id) }
            }
        }
        if (activeLoans.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.loan_schedules)) }
            items(activeLoans, key = { "loan-" + it.loan.id }, contentType = { "activeLoans" }) { summary ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLoan(summary.loan.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = summary.loan.counterpartyName,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusChip(
                                text = stringResource(R.string.loans_title),
                                container = MaterialTheme.colorScheme.surfaceVariant,
                                content = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.monthly_installment) + ": " +
                                moneyText(
                                    summary.schedule?.monthlyEmiMinor ?: 0L,
                                    summary.loan.currency, hideBalance
                                ) + " · " + stringResource(R.string.outstanding) + ": " +
                                moneyText(
                                    summary.outstandingPrincipalMinor,
                                    summary.loan.currency, hideBalance
                                ),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        summary.nextDueMillis?.let { due ->
                            Text(
                                text = stringResource(R.string.next_due) + ": " +
                                    formatDate(due),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmiRow(
    summary: EmiSummary,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val plan = summary.plan
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = plan.planName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = moneyText(plan.monthlyEmiMinor, plan.currency, hideBalance) +
                            " · " + stringResource(
                                R.string.emi_paid_count,
                                summary.paidCount, plan.tenureMonths
                            ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(
                    text = stringResource(
                        when (plan.status) {
                            "CLOSED" -> R.string.emi_status_closed
                            "SETTLED_EARLY" -> R.string.emi_status_settled
                            else -> R.string.emi_status_active
                        }
                    ),
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    content = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            ThinProgressBar(summary.percentPaid, HisabColors.Purple)
            Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    text = stringResource(R.string.emi_remaining) + ": " +
                        moneyText(summary.remainingTotalMinor, plan.currency, hideBalance),
                    modifier = Modifier.weight(1f),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                summary.nextInstallment?.let { next ->
                    Text(
                        text = stringResource(R.string.next_due) + ": " +
                            formatDate(next.dueDate),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun EmiCreateScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    sourceRecordId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    var sourceRecord by remember { mutableStateOf<RecordEntity?>(null) }
    LaunchedEffect(sourceRecordId) {
        if (sourceRecordId != null) {
            sourceRecord = financeViewModel.getRecordBundle(sourceRecordId)?.record
        }
    }
    var name by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var tenureText by rememberSaveable { mutableStateOf("12") }
    var rateText by rememberSaveable { mutableStateOf("") }
    var interestType by rememberSaveable { mutableStateOf("REDUCING") }
    var feeText by rememberSaveable { mutableStateOf("") }
    var feeInFirstBill by rememberSaveable { mutableStateOf(false) }
    var walletId by rememberSaveable { mutableStateOf<String?>(null) }
    var startDate by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val invalidText = stringResource(R.string.invalid_values)

    val payWallet = wallets.firstOrNull { it.wallet.id == walletId }
        ?: wallets.firstOrNull { !it.wallet.hidden && it.wallet.type != "CARD" }
        ?: wallets.firstOrNull { !it.wallet.hidden }
    val currency = sourceRecord?.currency ?: payWallet?.wallet?.currency ?: "BDT"
    val amountMinor = sourceRecord?.amountMinor
        ?: parseAmountMinor(amountText, currency)
    val tenure = tenureText.toIntOrNull()?.coerceIn(1, 360) ?: 0
    val rateX100 = parsePercentX100(rateText.ifBlank { "0" }) ?: 0
    val feeMinor = if (feeText.isBlank()) 0L else {
        parseAmountMinor(feeText, currency) ?: 0L
    }
    val schedule = if (amountMinor != null && tenure > 0) {
        LoanMath.schedule(
            principalMinor = amountMinor,
            annualRatePercentX100 = rateX100,
            months = tenure,
            interestType = LoanMath.interestTypeOf(interestType),
            processingFeeMinor = feeMinor,
            feeInFirstBill = feeInFirstBill
        )
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = stringResource(
                if (sourceRecordId != null) R.string.convert_to_emi else R.string.add_emi
            ),
            onBack = onBack
        )
        TextFieldRow(name, { name = it }, stringResource(R.string.emi_name))
        if (sourceRecord != null) {
            DebtCard {
                SummaryRow(
                    stringResource(R.string.emi_amount),
                    moneyText(sourceRecord!!.amountMinor, currency, hideBalance),
                    bold = true
                )
                if (sourceRecord!!.note.isNotBlank()) {
                    Text(
                        text = sourceRecord!!.note,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            AmountField(
                amountText, { amountText = it },
                stringResource(R.string.emi_amount) + " (" + currency + ")"
            )
        }
        NumberField(
            tenureText, { tenureText = it.filter { c -> c.isDigit() } },
            stringResource(R.string.tenure_months)
        )
        Text(
            text = stringResource(R.string.interest_type),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        FilterChipRow(
            options = listOf(
                "FLAT" to stringResource(R.string.interest_flat),
                "REDUCING" to stringResource(R.string.interest_reducing)
            ),
            selectedKey = interestType,
            onSelect = { interestType = it }
        )
        NumberField(rateText, { rateText = it }, stringResource(R.string.annual_rate))
        AmountField(
            feeText, { feeText = it },
            stringResource(R.string.processing_fee) + " (" + currency + ")"
        )
        if (feeMinor > 0) {
            ToggleRow(
                title = stringResource(R.string.fee_in_first_bill),
                caption = stringResource(R.string.fee_upfront_caption),
                checked = feeInFirstBill,
                onCheckedChange = { feeInFirstBill = it }
            )
        }
        PickerRow(
            label = stringResource(R.string.pay_from_wallet),
            value = payWallet?.wallet?.name ?: stringResource(R.string.select_wallet_first),
            onClick = { showWalletPicker = true }
        )
        PickerRow(
            label = stringResource(R.string.start_date),
            value = formatDate(startDate),
            onClick = { showDatePicker = true }
        )
        if (schedule != null) {
            DebtCard {
                SectionHeader(stringResource(R.string.loan_preview))
                SummaryRow(
                    stringResource(R.string.monthly_installment),
                    moneyText(schedule.monthlyEmiMinor, currency, hideBalance),
                    bold = true
                )
                SummaryRow(
                    stringResource(R.string.total_interest),
                    moneyText(schedule.totalInterestMinor, currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.total_payable),
                    moneyText(schedule.totalPayableMinor, currency, hideBalance),
                    bold = true
                )
                Spacer(Modifier.height(8.dp))
                SectionHeader(stringResource(R.string.schedule))
                SchedulePreview(schedule, startDate, currency, hideBalance)
            }
        }
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        PrimaryButton(text = stringResource(R.string.save)) {
            when {
                name.isBlank() -> error = invalidText
                amountMinor == null -> error = invalidText
                tenure <= 0 -> error = invalidText
                payWallet == null -> error = invalidText
                sourceRecordId != null && sourceRecord == null -> error = invalidText
                else -> {
                    error = null
                    val now = System.currentTimeMillis()
                    financeViewModel.createEmiPlan(
                        EmiPlanEntity(
                            id = "",
                            planName = name.trim(),
                            cardWalletId = sourceRecord?.walletId,
                            walletId = payWallet.wallet.id,
                            totalAmountMinor = amountMinor,
                            currency = currency,
                            tenureMonths = tenure,
                            annualRatePercentX100 = rateX100,
                            interestType = interestType,
                            processingFeeMinor = feeMinor,
                            feeInFirstBill = feeInFirstBill,
                            monthlyEmiMinor = schedule?.monthlyEmiMinor ?: 0L,
                            sourceRecordId = sourceRecordId,
                            sourceType = if (sourceRecordId != null) "CARD" else "MANUAL",
                            startDate = startDate,
                            createdAt = now,
                            updatedAt = now
                        )
                    ) { ok -> if (ok) onSaved() else error = invalidText }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = wallets.filter { !it.wallet.hidden },
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                walletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
    if (showDatePicker) {
        DebtDatePickerDialog(
            initialMillis = startDate,
            onDismiss = { showDatePicker = false },
            onPick = {
                startDate = it
                showDatePicker = false
            }
        )
    }
}

@Composable
fun EmiDetailScreen(
    planId: String,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit
) {
    val plans by financeViewModel.emiPlans.collectAsStateWithLifecycle()
    val installments by financeViewModel.emiInstallments.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val plan = plans.firstOrNull { it.id == planId }
    var payWalletId by rememberSaveable(planId) { mutableStateOf<String?>(null) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showSettle by remember { mutableStateOf(false) }
    var showUnlink by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val invalidText = stringResource(R.string.invalid_values)
    if (plan == null) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            ScreenHeader(title = stringResource(R.string.emi_detail), onBack = onBack)
        }
        return
    }
    val summary = remember(plan, installments) { emiSummary(plan, installments) }
    val payWallet = wallets.firstOrNull {
        it.wallet.id == (payWalletId ?: plan.walletId)
    } ?: wallets.firstOrNull { !it.wallet.hidden }
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader(title = plan.planName, onBack = onBack) }
        item {
            DebtCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = moneyText(plan.monthlyEmiMinor, plan.currency, hideBalance),
                        modifier = Modifier.weight(1f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusChip(
                        text = stringResource(
                            when (plan.status) {
                                "CLOSED" -> R.string.emi_status_closed
                                "SETTLED_EARLY" -> R.string.emi_status_settled
                                else -> R.string.emi_status_active
                            }
                        ),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                ThinProgressBar(summary.percentPaid, HisabColors.Purple)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.percent_paid, percentText(summary.percentPaid)
                    ) + " · " + stringResource(
                        R.string.emi_paid_count, summary.paidCount, plan.tenureMonths
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                SummaryRow(
                    stringResource(R.string.emi_amount),
                    moneyText(plan.totalAmountMinor, plan.currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.emi_remaining),
                    moneyText(summary.remainingTotalMinor, plan.currency, hideBalance),
                    bold = true
                )
                SummaryRow(
                    stringResource(R.string.total_paid),
                    moneyText(summary.paidMinor, plan.currency, hideBalance)
                )
                summary.nextInstallment?.let { next ->
                    SummaryRow(
                        stringResource(R.string.next_due),
                        formatDate(next.dueDate)
                    )
                }
                if (plan.sourceRecordId != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.emi_linked_banner),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (plan.status == "ACTIVE") {
            item {
                PickerRow(
                    label = stringResource(R.string.pay_from_wallet),
                    value = payWallet?.wallet?.name
                        ?: stringResource(R.string.select_wallet_first),
                    onClick = { showWalletPicker = true }
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showSettle = true },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.early_settlement)) }
                    if (plan.sourceRecordId != null && summary.paidCount == 0) {
                        OutlinedButton(
                            onClick = { showUnlink = true },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.unlink_emi)) }
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { showDelete = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (error != null) {
            item {
                Text(
                    text = error ?: "",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        item { SectionHeader(stringResource(R.string.schedule)) }
        items(summary.installments, key = { it.id }, contentType = { "summary_installments" }) { installment ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.installment_number, installment.no
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatDate(installment.dueDate) + " · " +
                                stringResource(R.string.principal_part) + " " +
                                moneyText(
                                    installment.principalMinor, plan.currency, hideBalance
                                ) + " · " + stringResource(R.string.interest_part) + " " +
                                moneyText(
                                    installment.interestMinor, plan.currency, hideBalance
                                ) +
                                if (installment.feeMinor > 0) {
                                    " · " + stringResource(R.string.fee_part) + " " +
                                        moneyText(
                                            installment.feeMinor,
                                            plan.currency, hideBalance
                                        )
                                } else {
                                    ""
                                },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = moneyText(
                                installment.principalMinor + installment.interestMinor +
                                    installment.feeMinor,
                                plan.currency, hideBalance
                            ),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    when (installment.status) {
                        "PAID" -> {
                            Column(horizontalAlignment = Alignment.End) {
                                StatusChip(
                                    text = stringResource(R.string.paid),
                                    container = HisabColors.Income.copy(alpha = 0.15f),
                                    content = HisabColors.Income
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        financeViewModel.undoEmiInstallment(installment.id)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) { Text(stringResource(R.string.undo)) }
                            }
                        }
                        "CANCELLED" -> StatusChip(
                            text = stringResource(R.string.cancelled),
                            container = MaterialTheme.colorScheme.surfaceVariant,
                            content = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> {
                            if (plan.status == "ACTIVE") {
                                OutlinedButton(
                                    onClick = {
                                        val wallet = payWallet
                                        if (wallet == null) {
                                            error = invalidText
                                        } else {
                                            error = null
                                            financeViewModel.payEmiInstallment(
                                                installment.id, wallet.wallet.id
                                            ) { ok -> if (!ok) error = invalidText }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) { Text(stringResource(R.string.mark_paid)) }
                            } else {
                                StatusChip(
                                    text = stringResource(R.string.upcoming),
                                    container = MaterialTheme.colorScheme.surfaceVariant,
                                    content = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = wallets.filter { !it.wallet.hidden },
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                payWalletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
    if (showUnlink) {
        ConfirmDialog(
            title = stringResource(R.string.unlink_emi_title),
            message = stringResource(R.string.unlink_emi_message),
            confirmText = stringResource(R.string.unlink_emi),
            onDismiss = { showUnlink = false },
            onConfirm = {
                showUnlink = false
                financeViewModel.unlinkEmiPlan(plan.id) { ok ->
                    if (ok) onBack() else error = invalidText
                }
            }
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_emi_title),
            message = stringResource(R.string.delete_emi_message),
            confirmText = stringResource(R.string.delete),
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                financeViewModel.deleteEmiPlan(plan.id) { ok ->
                    if (ok) onBack() else error = invalidText
                }
            }
        )
    }
    if (showSettle) {
        EmiSettleDialog(
            plan = plan,
            financeViewModel = financeViewModel,
            payWalletId = payWallet?.wallet?.id,
            hideBalance = hideBalance,
            onDismiss = { showSettle = false },
            onDone = { showSettle = false }
        )
    }
}

@Composable
private fun EmiSettleDialog(
    plan: EmiPlanEntity,
    financeViewModel: FinanceViewModel,
    payWalletId: String?,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    var feeFixedText by rememberSaveable { mutableStateOf("") }
    var feePercentText by rememberSaveable { mutableStateOf("") }
    var quote by remember { mutableStateOf<LoanMath.EarlySettlement?>(null) }
    val feeFixed = if (feeFixedText.isBlank()) 0L else {
        parseAmountMinor(feeFixedText, plan.currency) ?: 0L
    }
    val feePercent = parsePercentX100(feePercentText.ifBlank { "0" }) ?: 0
    LaunchedEffect(plan.id, feeFixed, feePercent) {
        quote = financeViewModel.emiSettlementQuote(plan.id, feeFixed, feePercent)
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settle_emi_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.remaining_installments_cancelled),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AmountField(
                    feeFixedText, { feeFixedText = it },
                    stringResource(R.string.fee_fixed_amount)
                )
                NumberField(
                    feePercentText, { feePercentText = it },
                    stringResource(R.string.fee_percent)
                )
                quote?.let { q ->
                    SectionHeader(stringResource(R.string.settle_summary))
                    SummaryRow(
                        stringResource(R.string.remaining_principal),
                        moneyText(q.principalMinor, plan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.prorated_interest),
                        moneyText(q.interestMinor, plan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.settlement_fee),
                        moneyText(q.feeMinor, plan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.settlement_total),
                        moneyText(q.totalMinor, plan.currency, hideBalance),
                        bold = true
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    val walletId = payWalletId
                    if (walletId != null) {
                        financeViewModel.settleEmiEarly(
                            plan.id, walletId, feeFixed, feePercent
                        ) { ok -> if (ok) onDone() }
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.confirm_settlement)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
