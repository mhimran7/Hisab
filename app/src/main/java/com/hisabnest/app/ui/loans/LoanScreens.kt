package com.hisabnest.app.ui.loans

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Handshake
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.LoanEntity
import com.hisabnest.app.data.repo.LoanSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.ConfirmDialog
import com.hisabnest.app.ui.common.DebtCard
import com.hisabnest.app.ui.common.DebtDatePickerDialog
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.NumberField
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.PrimaryButton
import com.hisabnest.app.ui.common.PrincipalInterestBar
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
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.parsePercentX100
import com.hisabnest.app.ui.common.percentText
import com.hisabnest.app.ui.common.percentX100ToInput
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun LoansScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAddLoan: () -> Unit,
    onOpenLoan: (String) -> Unit,
    contactId: String? = null,
    contactName: String? = null
) {
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val payments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf("GIVEN") }
    val loaded = rememberLoadedGrace(loans.isNotEmpty())
    val summaries = remember(loans, payments) {
        loans.map { loanSummary(it, payments) }
    }
    val visible = remember(summaries, tab, contactId, contactName) {
        summaries.filter { summary ->
        val loan = summary.loan
        val contactOk = contactId == null || loan.contactId == contactId ||
            loan.counterpartyName.equals(contactName, ignoreCase = true)
        val tabOk = when (tab) {
            "GIVEN" -> loan.direction == "GIVEN" && loan.status == "ACTIVE"
            "TAKEN" -> loan.direction == "TAKEN" && loan.status == "ACTIVE"
            else -> loan.status != "ACTIVE"
        }
        contactOk && tabOk
        }
    }
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = if (contactName != null) {
                    stringResource(R.string.loans_for_contact, contactName)
                } else {
                    stringResource(R.string.loans_title)
                },
                onBack = onBack,
                actionIcon = {
                    Surface(
                        modifier = Modifier.size(Sizes.IconButtonSize),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                        IconButton(onClick = onAddLoan, modifier = Modifier.size(Sizes.IconButtonSize)) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.add_loan),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        }
        item {
            FilterChipRow(
                options = listOf(
                    "GIVEN" to stringResource(R.string.loan_given),
                    "TAKEN" to stringResource(R.string.loan_taken),
                    "PAID" to stringResource(R.string.loan_paid_tab)
                ),
                selectedKey = tab,
                onSelect = { tab = it }
            )
        }
        if (visible.isEmpty() && loans.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (visible.isEmpty() && summaries.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.none_in_filter),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (visible.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Handshake,
                    title = stringResource(R.string.no_loans_title),
                    message = stringResource(R.string.no_loans_message),
                    cta = stringResource(R.string.add_loan),
                    onCta = onAddLoan
                )
            }
        }
        items(visible, key = { it.loan.id }, contentType = { "visible" }) { summary ->
            LoanRow(summary, hideBalance) { onOpenLoan(summary.loan.id) }
        }
    }
}

@Composable
private fun LoanRow(
    summary: LoanSummary,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val loan = summary.loan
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
                        text = loan.counterpartyName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            if (loan.direction == "GIVEN") {
                                R.string.loan_i_gave
                            } else {
                                R.string.loan_i_took
                            }
                        ) + " · " + formatDate(loan.startDate),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (!loan.affectsWallet) {
                    StatusChip(
                        text = stringResource(R.string.record_only),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                }
                StatusChip(
                    text = stringResource(
                        when (loan.status) {
                            "PAID" -> R.string.loan_status_paid
                            "SETTLED" -> R.string.loan_status_settled
                            else -> R.string.loan_status_active
                        }
                    ),
                    container = if (loan.status == "ACTIVE") {
                        HisabColors.Warning.copy(alpha = 0.15f)
                    } else {
                        HisabColors.Income.copy(alpha = 0.15f)
                    },
                    content = if (loan.status == "ACTIVE") {
                        HisabColors.Warning
                    } else {
                        HisabColors.Income
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.outstanding),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = (if (loan.direction == "GIVEN") "+ " else "− ") +
                            moneyText(
                                summary.outstandingPrincipalMinor,
                                loan.currency, hideBalance
                            ),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (loan.direction == "GIVEN") {
                            HisabColors.Income
                        } else {
                            HisabColors.Expense
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.percent_paid, percentText(summary.percentPaid)
                    ),
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            ThinProgressBar(summary.percentPaid, HisabColors.Primary)
            summary.nextDueMillis?.let { due ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.next_due) + ": " + formatDate(due) +
                        " · " + moneyText(
                            summary.nextInstallmentMinor, loan.currency, hideBalance
                        ),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun LoanWizardScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    rebateDefault: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    var direction by rememberSaveable { mutableStateOf("TAKEN") }
    var name by rememberSaveable { mutableStateOf("") }
    var counterpartyType by rememberSaveable { mutableStateOf("PERSON") }
    var bankName by rememberSaveable { mutableStateOf("") }
    var principalText by rememberSaveable { mutableStateOf("") }
    var interestType by rememberSaveable { mutableStateOf("REDUCING") }
    var rateText by rememberSaveable { mutableStateOf("") }
    var monthsText by rememberSaveable { mutableStateOf("12") }
    var feeText by rememberSaveable { mutableStateOf("") }
    var feeInFirstBill by rememberSaveable { mutableStateOf(false) }
    var affectsWallet by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable { mutableStateOf<String?>(null) }
    var startDate by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf("") }
    var rebate by rememberSaveable { mutableStateOf(rebateDefault) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showTypePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val invalidText = stringResource(R.string.invalid_values)
    val failedMessage = stringResource(R.string.action_failed)
    val monthsRangeMessage = stringResource(R.string.months_range_error)

    val wallet = wallets.firstOrNull { it.wallet.id == walletId }
        ?: wallets.firstOrNull { !it.wallet.hidden }
    val currency = wallet?.wallet?.currency ?: "BDT"
    val principalMinor = parseAmountMinor(principalText, currency)
    // No silent coercion: invalid rate/fee/months are errors, not 0/clamped.
    val rateParsed = if (rateText.isBlank()) 0 else parsePercentX100(rateText)
    val rateValid = rateParsed != null && rateParsed <= 10_000
    val rateX100 = if (rateValid) rateParsed ?: 0 else 0
    val monthsParsed = monthsText.toIntOrNull()
    val monthsValid = monthsParsed != null && monthsParsed in 1..360
    val months = if (monthsValid) monthsParsed ?: 0 else 0
    val feeParsed = if (feeText.isBlank()) 0L else {
        parseAmountMinor(feeText, currency)
    }
    val feeValid = feeParsed != null
    val feeMinor = feeParsed ?: 0L
    val schedule = if (principalMinor != null && monthsValid &&
        rateValid && feeValid
    ) {
        LoanMath.schedule(
            principalMinor = principalMinor,
            annualRatePercentX100 = rateX100,
            months = months,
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
        ScreenHeader(title = stringResource(R.string.add_loan), onBack = onBack)
        Text(
            text = stringResource(R.string.loan_direction),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        FilterChipRow(
            options = listOf(
                "GIVEN" to stringResource(R.string.loan_i_gave),
                "TAKEN" to stringResource(R.string.loan_i_took)
            ),
            selectedKey = direction,
            onSelect = { direction = it }
        )
        TextFieldRow(name, { name = it }, stringResource(R.string.counterparty_name))
        PickerRow(
            label = stringResource(R.string.counterparty_type),
            value = stringResource(
                when (counterpartyType) {
                    "SHOP" -> R.string.cp_shop
                    "BANK" -> R.string.cp_bank
                    "MFS" -> R.string.cp_mfs
                    else -> R.string.cp_person
                }
            ),
            onClick = { showTypePicker = true }
        )
        if (counterpartyType == "BANK" || counterpartyType == "MFS") {
            TextFieldRow(
                bankName, { bankName = it },
                stringResource(R.string.bank_mfs_name)
            )
        }
        AmountField(
            principalText, { principalText = it },
            stringResource(R.string.principal_amount) + " (" + currency + ")",
            errorText = if (principalText.isNotBlank() &&
                principalMinor == null
            ) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        Text(
            text = stringResource(R.string.interest_type),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        FilterChipRow(
            options = listOf(
                "NONE" to stringResource(R.string.interest_none),
                "FLAT" to stringResource(R.string.interest_flat),
                "REDUCING" to stringResource(R.string.interest_reducing)
            ),
            selectedKey = interestType,
            onSelect = { interestType = it }
        )
        if (interestType != "NONE") {
            NumberField(
                rateText, { rateText = it },
                stringResource(R.string.annual_rate),
                errorText = if (!rateValid) {
                    stringResource(R.string.invalid_number)
                } else {
                    null
                }
            )
        }
        NumberField(
            monthsText, { monthsText = it.filter { c -> c.isDigit() } },
            stringResource(R.string.duration_months),
            errorText = if (!monthsValid) {
                stringResource(R.string.months_range_error)
            } else {
                null
            }
        )
        AmountField(
            feeText, { feeText = it },
            stringResource(R.string.processing_fee) + " (" + currency + ")",
            errorText = if (!feeValid) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        if (feeMinor > 0) {
            ToggleRow(
                title = stringResource(R.string.fee_in_first_bill),
                caption = stringResource(R.string.fee_upfront_caption),
                checked = feeInFirstBill,
                onCheckedChange = { feeInFirstBill = it }
            )
        }
        ToggleRow(
            title = stringResource(R.string.affects_wallet),
            caption = stringResource(R.string.affects_wallet_caption),
            checked = affectsWallet,
            onCheckedChange = { affectsWallet = it }
        )
        if (affectsWallet) {
            PickerRow(
                label = stringResource(R.string.wallet),
                value = wallet?.wallet?.name ?: stringResource(R.string.select_wallet_first),
                onClick = { showWalletPicker = true }
            )
        }
        PickerRow(
            label = stringResource(R.string.start_date),
            value = formatDate(startDate),
            onClick = { showDatePicker = true }
        )
        TextFieldRow(note, { note = it }, stringResource(R.string.note))
        ToggleRow(
            title = stringResource(R.string.rebate_flat_interest),
            caption = stringResource(R.string.rebate_flat_caption),
            checked = rebate,
            onCheckedChange = { rebate = it }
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
                    stringResource(
                        if (direction == "GIVEN") {
                            R.string.total_receivable
                        } else {
                            R.string.total_payable
                        }
                    ),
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
                style = MaterialTheme.typography.bodyMedium
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = !submitting
        ) {
            when {
                name.isBlank() -> error = invalidText
                principalMinor == null -> error = invalidText
                !monthsValid -> error =
                    monthsRangeMessage
                !rateValid || !feeValid -> error = invalidText
                affectsWallet && wallet == null -> error = invalidText
                else -> {
                    error = null
                    submitting = true
                    val now = System.currentTimeMillis()
                    financeViewModel.createLoan(
                        LoanEntity(
                            id = "",
                            direction = direction,
                            counterpartyName = name.trim(),
                            counterpartyType = counterpartyType,
                            bankOrMfsName = bankName.trim().ifBlank { null },
                            principalMinor = principalMinor,
                            currency = currency,
                            annualRatePercentX100 = rateX100,
                            interestType = interestType,
                            months = months,
                            processingFeeMinor = feeMinor,
                            feeInFirstBill = feeInFirstBill,
                            startDate = startDate,
                            walletId = if (affectsWallet) wallet?.wallet?.id else null,
                            affectsWallet = affectsWallet,
                            note = note.trim(),
                            rebateUnearnedFlatInterest = rebate,
                            createdAt = now,
                            updatedAt = now
                        )
                    ) { ok ->
                        submitting = false
                        if (ok) onSaved() else error = failedMessage
                    }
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
    if (showTypePicker) {
        val options = listOf(
            "PERSON" to stringResource(R.string.cp_person),
            "SHOP" to stringResource(R.string.cp_shop),
            "BANK" to stringResource(R.string.cp_bank),
            "MFS" to stringResource(R.string.cp_mfs)
        )
        PickerDialog(
            title = stringResource(R.string.counterparty_type),
            items = options,
            itemLabel = { it.second },
            onDismiss = { showTypePicker = false },
            onPick = {
                counterpartyType = it.first
                showTypePicker = false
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
fun LoanDetailScreen(
    loanId: String,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onPay: (String) -> Unit,
    onContact: (String?, String) -> Unit
) {
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val payments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val loan = loans.firstOrNull { it.id == loanId }
    var showDelete by remember { mutableStateOf(false) }
    var showAddMore by remember { mutableStateOf(false) }
    var showSettle by remember { mutableStateOf(false) }
    // No onMessage channel from AppShell: report inline.
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var messageIsError by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    val doneMessage = stringResource(R.string.done_message)
    val loaded = rememberLoadedGrace(loan != null)
    if (loan == null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(title = stringResource(R.string.loans_title), onBack = onBack)
            if (!loaded) {
                LoadingIndicator()
            } else {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    val summary = remember(loan, payments) { loanSummary(loan, payments) }
    val ownPayments = payments.filter { it.loanId == loan.id }
        .sortedBy { it.dateTime }
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(title = loan.counterpartyName, onBack = onBack)
        }
        if (message != null) {
            item {
                Text(
                    text = message ?: "",
                    color = if (messageIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        HisabColors.Income
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            DebtCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            if (loan.direction == "GIVEN") {
                                R.string.loan_i_gave
                            } else {
                                R.string.loan_i_took
                            }
                        ),
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!loan.affectsWallet) {
                        StatusChip(
                            text = stringResource(R.string.record_only),
                            container = MaterialTheme.colorScheme.surfaceVariant,
                            content = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    StatusChip(
                        text = stringResource(
                            when (loan.status) {
                                "PAID" -> R.string.loan_status_paid
                                "SETTLED" -> R.string.loan_status_settled
                                else -> R.string.loan_status_active
                            }
                        ),
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                loan.bankOrMfsName?.let { bank ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bank,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.outstanding),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = (if (loan.direction == "GIVEN") "+ " else "− ") +
                        moneyText(
                            summary.outstandingPrincipalMinor,
                            loan.currency, hideBalance
                        ),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (loan.direction == "GIVEN") {
                        HisabColors.Income
                    } else {
                        HisabColors.Expense
                    }
                )
                Spacer(Modifier.height(8.dp))
                ThinProgressBar(summary.percentPaid, HisabColors.Primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.percent_paid, percentText(summary.percentPaid)
                    ),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.principal_vs_interest),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                PrincipalInterestBar(loan.principalMinor, summary.totalInterestMinor)
                Spacer(Modifier.height(12.dp))
                SummaryRow(
                    stringResource(R.string.principal_amount),
                    moneyText(loan.principalMinor, loan.currency, hideBalance)
                )
                if (summary.addedMoreMinor > 0) {
                    SummaryRow(
                        stringResource(R.string.added_more),
                        moneyText(summary.addedMoreMinor, loan.currency, hideBalance)
                    )
                }
                SummaryRow(
                    stringResource(R.string.total_interest),
                    moneyText(summary.totalInterestMinor, loan.currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.total_paid),
                    moneyText(summary.totalPaidMinor, loan.currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.interest_paid),
                    moneyText(summary.interestPaidMinor, loan.currency, hideBalance)
                )
                summary.schedule?.let { schedule ->
                    SummaryRow(
                        stringResource(R.string.monthly_installment),
                        moneyText(schedule.monthlyEmiMinor, loan.currency, hideBalance)
                    )
                }
                summary.nextDueMillis?.let { due ->
                    SummaryRow(
                        stringResource(R.string.next_due),
                        formatDate(due) + " · " + moneyText(
                            summary.nextInstallmentMinor, loan.currency, hideBalance
                        )
                    )
                }
                if (loan.note.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = loan.note,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (loan.status == "ACTIVE") {
            item {
                PrimaryButton(text = stringResource(R.string.add_payment)) {
                    onPay(loan.id)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showAddMore = true },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.add_more)) }
                    OutlinedButton(
                        onClick = { showSettle = true },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.early_settlement)) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onEdit(loan.id) },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.edit)) }
                OutlinedButton(
                    onClick = { onContact(loan.contactId, loan.counterpartyName) },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.contact_loans)) }
                OutlinedButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        item { SectionHeader(stringResource(R.string.loan_timeline)) }
        item {
            DebtCard {
                TimelineRow(
                    title = stringResource(R.string.initial_loan),
                    subtitle = formatDate(loan.startDate),
                    amount = if (loan.affectsWallet) {
                        (if (loan.direction == "GIVEN") "− " else "+ ") +
                            moneyText(
                                loan.principalMinor, loan.currency, hideBalance
                            )
                    } else {
                        moneyText(loan.principalMinor, loan.currency, hideBalance)
                    },
                    amountColor = if (!loan.affectsWallet) {
                        MaterialTheme.colorScheme.onSurface
                    } else if (loan.direction == "GIVEN") {
                        HisabColors.Expense
                    } else {
                        HisabColors.Income
                    },
                    badge = if (loan.affectsWallet) null else {
                        stringResource(R.string.record_only)
                    }
                )
                ownPayments.forEach { payment ->
                    Spacer(Modifier.height(10.dp))
                    TimelineRow(
                        title = stringResource(
                            when (payment.kind) {
                                "ADD_MORE" -> R.string.added_more
                                "SETTLEMENT" -> R.string.settlement_event
                                else -> R.string.payment_event
                            }
                        ),
                        subtitle = formatDate(payment.dateTime) +
                            if (payment.kind != "ADD_MORE") {
                                " · " + stringResource(R.string.principal_part) + " " +
                                    moneyText(
                                        payment.principalPartMinor,
                                        loan.currency, hideBalance
                                    ) + " · " +
                                    stringResource(R.string.interest_part) + " " +
                                    moneyText(
                                        payment.interestPartMinor,
                                        loan.currency, hideBalance
                                    ) +
                                    if (payment.feePartMinor > 0) {
                                        " · " + stringResource(R.string.fee_part) + " " +
                                            moneyText(
                                                payment.feePartMinor,
                                                loan.currency, hideBalance
                                            )
                                    } else {
                                        ""
                                    }
                            } else {
                                ""
                            } + if (payment.note.isNotBlank()) {
                                " · " + payment.note
                            } else {
                                ""
                            },
                        amount = if (!loan.affectsWallet) {
                            moneyText(
                                payment.amountMinor, loan.currency, hideBalance
                            )
                        } else if (payment.kind == "ADD_MORE") {
                            (if (loan.direction == "GIVEN") "− " else "+ ") +
                                moneyText(
                                    payment.amountMinor,
                                    loan.currency, hideBalance
                                )
                        } else {
                            (if (loan.direction == "GIVEN") "+ " else "− ") +
                                moneyText(
                                    payment.amountMinor,
                                    loan.currency, hideBalance
                                )
                        },
                        amountColor = if (!loan.affectsWallet) {
                            MaterialTheme.colorScheme.onSurface
                        } else if (
                            (payment.kind == "ADD_MORE") ==
                            (loan.direction == "GIVEN")
                        ) {
                            HisabColors.Expense
                        } else {
                            HisabColors.Income
                        },
                        badge = if (loan.affectsWallet) null else {
                            stringResource(R.string.record_only)
                        }
                    )
                }
            }
        }
        summary.schedule?.let { schedule ->
            item { SectionHeader(stringResource(R.string.schedule)) }
            item {
                DebtCard {
                    SchedulePreview(schedule, loan.startDate, loan.currency, hideBalance)
                }
            }
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_loan_title),
            message = stringResource(R.string.delete_loan_message),
            confirmText = stringResource(R.string.delete),
            confirmEnabled = !deleting,
            onDismiss = { showDelete = false },
            onConfirm = {
                deleting = true
                financeViewModel.deleteLoan(loan.id) { ok ->
                    deleting = false
                    showDelete = false
                    if (ok) {
                        onBack()
                    } else {
                        message = failedMessage
                        messageIsError = true
                    }
                }
            }
        )
    }
    if (showAddMore) {
        AddMoreDialog(
            loan = loan,
            wallets = wallets,
            hideBalance = hideBalance,
            onDismiss = { showAddMore = false },
            onConfirm = { amount, walletId, note, onResult ->
                financeViewModel.addMoreLoan(loan.id, amount, walletId, note) { ok ->
                    onResult(ok)
                    if (ok) {
                        showAddMore = false
                        message = doneMessage
                        messageIsError = false
                    }
                }
            }
        )
    }
    if (showSettle) {
        LoanSettleDialog(
            loan = loan,
            financeViewModel = financeViewModel,
            wallets = wallets,
            hideBalance = hideBalance,
            onDismiss = { showSettle = false },
            onDone = {
                showSettle = false
                message = doneMessage
                messageIsError = false
            }
        )
    }
}

@Composable
private fun TimelineRow(
    title: String,
    subtitle: String,
    amount: String,
    badge: String?,
    amountColor: androidx.compose.ui.graphics.Color? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    StatusChip(
                        text = badge,
                        container = MaterialTheme.colorScheme.surfaceVariant,
                        content = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = amount,
            modifier = Modifier.weight(1f, fill = false),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = amountColor ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddMoreDialog(
    loan: LoanEntity,
    wallets: List<com.hisabnest.app.data.local.WalletWithBalance>,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String?, String, (Boolean) -> Unit) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var walletId by rememberSaveable { mutableStateOf(loan.walletId) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    // Only same-currency wallets can fund this loan.
    val eligibleWallets = wallets.filter {
        !it.wallet.hidden && it.wallet.currency == loan.currency
    }
    LaunchedEffect(eligibleWallets) {
        if (eligibleWallets.none { it.wallet.id == walletId }) {
            walletId = eligibleWallets.firstOrNull()?.wallet?.id
        }
    }
    val wallet = eligibleWallets.firstOrNull { it.wallet.id == walletId }
    val amountMinor = parseAmountMinor(amountText, loan.currency)
    val valid = amountMinor != null &&
        (!loan.affectsWallet || walletId != null)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_more)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AmountField(
                    amountText, { amountText = it },
                    stringResource(R.string.add_more_amount),
                    errorText = if (amountText.isNotBlank() &&
                        amountMinor == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                if (loan.affectsWallet) {
                    PickerRow(
                        label = stringResource(R.string.wallet),
                        value = wallet?.wallet?.name
                            ?: stringResource(R.string.select_wallet_first),
                        onClick = { showWalletPicker = true }
                    )
                }
                TextFieldRow(note, { note = it }, stringResource(R.string.note))
                if (error != null) {
                    Text(
                        text = error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = valid && !submitting,
                onClick = {
                    val amount = amountMinor
                    if (amount != null && !submitting) {
                        submitting = true
                        error = null
                        onConfirm(amount, walletId, note) { ok ->
                            submitting = false
                            if (!ok) error = failedMessage
                        }
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = eligibleWallets,
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                walletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@Composable
private fun LoanSettleDialog(
    loan: LoanEntity,
    financeViewModel: FinanceViewModel,
    wallets: List<com.hisabnest.app.data.local.WalletWithBalance>,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    var feeFixedText by rememberSaveable { mutableStateOf("") }
    var feePercentText by rememberSaveable {
        mutableStateOf(percentX100ToInput(loan.earlySettleFeePercentX100))
    }
    var walletId by rememberSaveable { mutableStateOf(loan.walletId) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var quote by remember { mutableStateOf<LoanMath.EarlySettlement?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    val eligibleWallets = wallets.filter {
        !it.wallet.hidden && it.wallet.currency == loan.currency
    }
    LaunchedEffect(eligibleWallets) {
        if (eligibleWallets.none { it.wallet.id == walletId }) {
            walletId = eligibleWallets.firstOrNull()?.wallet?.id
        }
    }
    // Invalid fee input is an error, not silently 0.
    val feeFixedParsed = if (feeFixedText.isBlank()) 0L else {
        parseAmountMinor(feeFixedText, loan.currency)
    }
    val feePercentParsed = if (feePercentText.isBlank()) 0 else {
        parsePercentX100(feePercentText)
    }
    val feesValid = feeFixedParsed != null &&
        feePercentParsed != null && feePercentParsed <= 10_000
    val feeFixed = feeFixedParsed ?: 0L
    val feePercent = feePercentParsed ?: 0
    LaunchedEffect(loan.id, feeFixed, feePercent, feesValid) {
        quote = if (feesValid) {
            financeViewModel.loanSettlementQuote(loan.id, feeFixed, feePercent)
        } else {
            null
        }
    }
    val wallet = eligibleWallets.firstOrNull { it.wallet.id == walletId }
    val valid = feesValid && quote != null &&
        (!loan.affectsWallet || walletId != null)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settle_loan_title)) },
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
                    stringResource(R.string.fee_fixed_amount),
                    errorText = if (feeFixedParsed == null) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                NumberField(
                    feePercentText, { feePercentText = it },
                    stringResource(R.string.fee_percent),
                    errorText = if (feePercentParsed == null ||
                        feePercentParsed > 10_000
                    ) {
                        stringResource(R.string.invalid_number)
                    } else {
                        null
                    }
                )
                if (loan.affectsWallet) {
                    PickerRow(
                        label = stringResource(R.string.wallet),
                        value = wallet?.wallet?.name
                            ?: stringResource(R.string.select_wallet_first),
                        onClick = { showWalletPicker = true }
                    )
                }
                quote?.let { q ->
                    SectionHeader(stringResource(R.string.settle_summary))
                    SummaryRow(
                        stringResource(R.string.remaining_principal),
                        moneyText(q.principalMinor, loan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.prorated_interest),
                        moneyText(q.interestMinor, loan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.settlement_fee),
                        moneyText(q.feeMinor, loan.currency, hideBalance)
                    )
                    SummaryRow(
                        stringResource(R.string.settlement_total),
                        moneyText(q.totalMinor, loan.currency, hideBalance),
                        bold = true
                    )
                }
                if (error != null) {
                    Text(
                        text = error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = valid && !submitting,
                onClick = {
                    submitting = true
                    error = null
                    financeViewModel.settleLoanEarly(
                        loan.id, walletId, feeFixed, feePercent
                    ) { ok ->
                        submitting = false
                        if (ok) onDone() else error = failedMessage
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
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = eligibleWallets,
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                walletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@Composable
fun LoanPaymentScreen(
    loanId: String,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit
) {
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val payments by financeViewModel.loanPayments.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val loan = loans.firstOrNull { it.id == loanId }
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var walletId by rememberSaveable { mutableStateOf<String?>(null) }
    var adjust by rememberSaveable { mutableStateOf(false) }
    var principalText by rememberSaveable { mutableStateOf("") }
    var interestText by rememberSaveable { mutableStateOf("") }
    var feeText by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var showWalletPicker by remember { mutableStateOf(false) }
    val exceedsText = stringResource(R.string.payment_exceeds)
    val invalidText = stringResource(R.string.invalid_values)
    val failedMessage = stringResource(R.string.action_failed)
    val loaded = rememberLoadedGrace(loan != null)
    if (loan == null) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(title = stringResource(R.string.add_payment), onBack = onBack)
            if (!loaded) {
                LoadingIndicator()
            } else {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    val summary = remember(loan, payments) { loanSummary(loan, payments) }
    val amountMinor = parseAmountMinor(amountText, loan.currency)
    val defaultAllocation = amountMinor?.let { amount ->
        LoanMath.allocate(
            amountMinor = amount,
            principalRemainingMinor = summary.outstandingPrincipalMinor,
            interestDueMinor = summary.interestDueMinor,
            feeDueMinor = summary.feeDueMinor,
            interestRemainingMinor = summary.interestRemainingMinor
        )
    }
    // Only same-currency wallets can pay this loan.
    val eligibleWallets = wallets.filter {
        !it.wallet.hidden && it.wallet.currency == loan.currency
    }
    val payWallet = eligibleWallets.firstOrNull {
        it.wallet.id == (walletId ?: loan.walletId)
    } ?: eligibleWallets.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.add_payment), onBack = onBack)
        DebtCard {
            SummaryRow(
                stringResource(R.string.outstanding),
                moneyText(summary.outstandingPrincipalMinor, loan.currency, hideBalance),
                bold = true
            )
            SummaryRow(
                stringResource(R.string.interest_part),
                moneyText(summary.interestDueMinor, loan.currency, hideBalance)
            )
            SummaryRow(
                stringResource(R.string.fee_part),
                moneyText(summary.feeDueMinor, loan.currency, hideBalance)
            )
            SummaryRow(
                stringResource(R.string.total_payable),
                moneyText(summary.remainingTotalMinor, loan.currency, hideBalance)
            )
        }
        AmountField(
            amountText, { amountText = it },
            stringResource(R.string.payment_amount) + " (" + loan.currency + ")",
            errorText = if (amountText.isNotBlank() && amountMinor == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        if (loan.affectsWallet) {
            PickerRow(
                label = stringResource(R.string.wallet),
                value = payWallet?.wallet?.name
                    ?: stringResource(R.string.select_wallet_first),
                onClick = { showWalletPicker = true }
            )
        } else {
            StatusChip(
                text = stringResource(R.string.record_only),
                container = MaterialTheme.colorScheme.surfaceVariant,
                content = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextFieldRow(note, { note = it }, stringResource(R.string.note))
        DebtCard {
            SectionHeader(stringResource(R.string.allocation))
            Text(
                text = stringResource(R.string.allocation_caption),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            if (amountMinor != null && defaultAllocation == null) {
                Text(
                    text = exceedsText,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            } else if (defaultAllocation != null) {
                SummaryRow(
                    stringResource(R.string.interest_part),
                    moneyText(defaultAllocation.interestMinor, loan.currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.principal_part),
                    moneyText(defaultAllocation.principalMinor, loan.currency, hideBalance)
                )
                SummaryRow(
                    stringResource(R.string.fee_part),
                    moneyText(defaultAllocation.feeMinor, loan.currency, hideBalance)
                )
            }
            ToggleRow(
                title = stringResource(R.string.adjust_allocation),
                checked = adjust,
                onCheckedChange = { checked ->
                    adjust = checked
                    if (checked && defaultAllocation != null) {
                        principalText = minorToInput(
                            defaultAllocation.principalMinor, loan.currency
                        )
                        interestText = minorToInput(
                            defaultAllocation.interestMinor, loan.currency
                        )
                        feeText = minorToInput(defaultAllocation.feeMinor, loan.currency)
                    }
                }
            )
            if (adjust) {
                AmountField(
                    interestText, { interestText = it },
                    stringResource(R.string.interest_part),
                    errorText = if (interestText.isNotBlank() &&
                        parseAmountMinor(interestText, loan.currency) == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                Spacer(Modifier.height(8.dp))
                AmountField(
                    principalText, { principalText = it },
                    stringResource(R.string.principal_part),
                    errorText = if (principalText.isNotBlank() &&
                        parseAmountMinor(principalText, loan.currency) == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                Spacer(Modifier.height(8.dp))
                AmountField(
                    feeText, { feeText = it },
                    stringResource(R.string.fee_part),
                    errorText = if (feeText.isNotBlank() &&
                        parseAmountMinor(feeText, loan.currency) == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
            }
        }
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = amountMinor != null && defaultAllocation != null &&
                !submitting &&
                (!loan.affectsWallet || payWallet != null)
        ) {
            val amount = amountMinor ?: return@PrimaryButton
            // Blank allocation part = 0; typed-but-invalid is an error.
            fun part(text: String): Long? = if (text.isBlank()) {
                0L
            } else {
                parseAmountMinor(text, loan.currency)
            }
            val override = if (adjust) {
                val principal = part(principalText)
                val interest = part(interestText)
                val fee = part(feeText)
                if (principal == null || interest == null || fee == null) {
                    error = invalidText
                    return@PrimaryButton
                }
                LoanMath.Allocation(
                    principalMinor = principal,
                    interestMinor = interest,
                    feeMinor = fee
                )
            } else {
                null
            }
            if (override != null && override.totalMinor != amount) {
                error = invalidText
                return@PrimaryButton
            }
            error = null
            submitting = true
            financeViewModel.addLoanPayment(
                loanId = loan.id,
                amountMinor = amount,
                walletId = payWallet?.wallet?.id,
                note = note,
                override = override
            ) { ok ->
                submitting = false
                if (ok) onBack() else error = failedMessage
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = eligibleWallets,
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                walletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@Composable
fun LoanEditScreen(
    loanId: String,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit
) {
    val loans by financeViewModel.loans.collectAsStateWithLifecycle()
    val loan = loans.firstOrNull { it.id == loanId }
    var name by rememberSaveable(loanId) { mutableStateOf("") }
    var counterpartyType by rememberSaveable(loanId) { mutableStateOf("PERSON") }
    var bankName by rememberSaveable(loanId) { mutableStateOf("") }
    var note by rememberSaveable(loanId) { mutableStateOf("") }
    var feePercentText by rememberSaveable(loanId) { mutableStateOf("") }
    var rebate by rememberSaveable(loanId) { mutableStateOf(false) }
    var loaded by rememberSaveable(loanId) { mutableStateOf(false) }
    var showTypePicker by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    val graceDone = rememberLoadedGrace(loan != null)
    val feePercentParsed = if (feePercentText.isBlank()) 0 else {
        parsePercentX100(feePercentText)
    }
    val feePercentValid = feePercentParsed != null &&
        feePercentParsed <= 10_000
    LaunchedEffect(loan) {
        if (loan != null && !loaded) {
            name = loan.counterpartyName
            counterpartyType = loan.counterpartyType
            bankName = loan.bankOrMfsName ?: ""
            note = loan.note
            feePercentText = percentX100ToInput(loan.earlySettleFeePercentX100)
            rebate = loan.rebateUnearnedFlatInterest
            loaded = true
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.edit_loan), onBack = onBack)
        if (loan == null) {
            if (!graceDone) {
                LoadingIndicator()
            } else {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }
        Text(
            text = stringResource(R.string.loan_terms_locked),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextFieldRow(name, { name = it }, stringResource(R.string.counterparty_name))
        PickerRow(
            label = stringResource(R.string.counterparty_type),
            value = stringResource(
                when (counterpartyType) {
                    "SHOP" -> R.string.cp_shop
                    "BANK" -> R.string.cp_bank
                    "MFS" -> R.string.cp_mfs
                    else -> R.string.cp_person
                }
            ),
            onClick = { showTypePicker = true }
        )
        if (counterpartyType == "BANK" || counterpartyType == "MFS") {
            TextFieldRow(
                bankName, { bankName = it },
                stringResource(R.string.bank_mfs_name)
            )
        }
        NumberField(
            feePercentText, { feePercentText = it },
            stringResource(R.string.fee_percent),
            errorText = if (!feePercentValid) {
                stringResource(R.string.invalid_number)
            } else {
                null
            }
        )
        ToggleRow(
            title = stringResource(R.string.rebate_flat_interest),
            caption = stringResource(R.string.rebate_flat_caption),
            checked = rebate,
            onCheckedChange = { rebate = it }
        )
        TextFieldRow(note, { note = it }, stringResource(R.string.note))
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = name.isNotBlank() && feePercentValid && !submitting
        ) {
            submitting = true
            error = null
            financeViewModel.updateLoanDetails(
                loan.copy(
                    counterpartyName = name.trim(),
                    counterpartyType = counterpartyType,
                    bankOrMfsName = bankName.trim().ifBlank { null },
                    note = note.trim(),
                    earlySettleFeePercentX100 = feePercentParsed ?: 0,
                    rebateUnearnedFlatInterest = rebate
                )
            ) { ok ->
                submitting = false
                if (ok) onBack() else error = failedMessage
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showTypePicker) {
        val options = listOf(
            "PERSON" to stringResource(R.string.cp_person),
            "SHOP" to stringResource(R.string.cp_shop),
            "BANK" to stringResource(R.string.cp_bank),
            "MFS" to stringResource(R.string.cp_mfs)
        )
        PickerDialog(
            title = stringResource(R.string.counterparty_type),
            items = options,
            itemLabel = { it.second },
            onDismiss = { showTypePicker = false },
            onPick = {
                counterpartyType = it.first
                showTypePicker = false
            }
        )
    }
}
