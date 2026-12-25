package com.hisabnest.app.ui.dps

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.DpsPlanEntity
import com.hisabnest.app.domain.DpsMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.NumberField
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.PrimaryButton
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SwitchRow
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.WalletPickerDialog
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.common.rememberNowOnResume
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import java.util.Calendar
import kotlin.math.roundToInt
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun DpsListScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: (() -> Unit)? = null,
    onAddDps: () -> Unit,
    onDpsDetail: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val plans by financeViewModel.dpsPlans.collectAsStateWithLifecycle()
    val loaded = rememberLoadedGrace(plans.isNotEmpty())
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
                title = stringResource(R.string.dps_title),
                onBack = onBack,
                actionIcon = {
                    Surface(
                        modifier = Modifier.size(Sizes.IconButtonSize),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                        IconButton(onClick = onAddDps, modifier = Modifier.size(Sizes.IconButtonSize)) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.add_dps),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        }
        if (plans.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (plans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Savings,
                    title = stringResource(R.string.no_dps_title),
                    message = stringResource(R.string.no_dps_message),
                    cta = stringResource(R.string.add_dps),
                    onCta = onAddDps
                )
            }
        } else {
            items(plans, key = { it.id }, contentType = { "plans" }) { plan ->
                DpsPlanCard(
                    financeViewModel = financeViewModel,
                    plan = plan,
                    hideBalance = hideBalance,
                    onClick = { onDpsDetail(plan.id) }
                )
            }
        }
    }
}

@Composable
private fun DpsPlanCard(
    financeViewModel: FinanceViewModel,
    plan: DpsPlanEntity,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val installmentsFlow = remember(plan.id) {
        financeViewModel.dpsInstallments(plan.id)
    }
    val installments by installmentsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val paidCount = remember(installments) {
        installments.count { it.paidAt != null }
    }
    val maturity = remember(plan) {
        DpsMath.maturity(
            plan.installmentMinor, plan.months,
            plan.annualRatePercentX100, plan.compounding
        )
    }
    val nextDue = remember(installments) {
        installments.firstOrNull { it.paidAt == null }?.dueDate
    }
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
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = plan.institution,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.dps_installment_line,
                            Money(plan.installmentMinor, plan.currency)
                                .display(hideBalance),
                            paidCount,
                            plan.months
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(
                    text = stringResource(
                        when (plan.status) {
                            "MATURED" -> R.string.dps_status_matured
                            "CLOSED_EARLY" -> R.string.dps_status_closed_early
                            else -> R.string.dps_status_active
                        }
                    ),
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(12.dp))
            ThinProgressBar(
                percent = if (plan.months > 0) {
                    paidCount.toDouble() / plan.months * 100.0
                } else {
                    0.0
                },
                color = HisabColors.Primary
            )
            Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    text = stringResource(
                        R.string.dps_maturity_value,
                        Money(maturity.maturityMinor, plan.currency)
                            .display(hideBalance)
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (nextDue != null && plan.status == "ACTIVE") {
                    Text(
                        text = stringResource(
                            R.string.dps_next_due,
                            formatDate(nextDue)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DpsCreateScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onMessage: (String) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val visibleWallets = wallets.filter { !it.wallet.hidden }
    var institution by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var monthsText by rememberSaveable { mutableStateOf("60") }
    var rateText by rememberSaveable { mutableStateOf("7.5") }
    var compounding by rememberSaveable { mutableStateOf("SIMPLE") }
    var walletId by rememberSaveable {
        mutableStateOf(visibleWallets.firstOrNull()?.wallet?.id)
    }
    var startDate by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var payFirstNow by rememberSaveable { mutableStateOf(true) }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    LaunchedEffect(wallets) {
        if (walletId == null) {
            walletId = visibleWallets.firstOrNull()?.wallet?.id
        }
    }
    val wallet = visibleWallets.firstOrNull { it.wallet.id == walletId }
    val currency = wallet?.wallet?.currency ?: "BDT"
    val installmentMinor = parseAmountMinor(amountText, currency)
    // No silent clamping: out-of-range input is an error, not a rewrite.
    val months = monthsText.toIntOrNull()?.takeIf { it in 1..360 }
    val rateValue = rateText.toDoubleOrNull()
    val rateX100 = rateValue
        ?.takeIf { it in 0.0..100.0 }
        ?.let { (it * 100).roundToInt() }
    val preview = if (installmentMinor != null && months != null && rateX100 != null) {
        DpsMath.maturity(installmentMinor, months, rateX100, compounding)
    } else {
        null
    }
    val maturityDate = if (months != null) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startDate
        cal.add(Calendar.MONTH, months)
        cal.timeInMillis
    } else {
        null
    }
    val createWalletMessage = stringResource(R.string.create_wallet_first)
    val failedMessage = stringResource(R.string.action_failed)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.add_dps), onBack = onBack)
        OutlinedTextField(
            value = institution,
            onValueChange = { institution = it },
            label = { Text(stringResource(R.string.dps_institution)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AmountField(
            value = amountText,
            onValueChange = { amountText = it },
            label = stringResource(R.string.dps_installment_amount),
            errorText = if (amountText.isNotBlank() &&
                installmentMinor == null
            ) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = monthsText,
                onValueChange = { monthsText = it.filter { ch -> ch.isDigit() } },
                label = { Text(stringResource(R.string.dps_months)) },
                singleLine = true,
                isError = months == null,
                supportingText = if (months == null) {
                    { Text(stringResource(R.string.months_range_error)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number
                ),
                modifier = Modifier.weight(1f)
            )
            NumberField(
                value = rateText,
                onValueChange = { rateText = it },
                label = stringResource(R.string.dps_rate),
                modifier = Modifier.weight(1f),
                errorText = if (rateX100 == null) {
                    stringResource(R.string.invalid_number)
                } else {
                    null
                }
            )
        }
        FilterChipRow(
            options = listOf(
                "SIMPLE" to stringResource(R.string.dps_simple),
                "QUARTERLY" to stringResource(R.string.dps_quarterly)
            ),
            selectedKey = compounding,
            onSelect = { compounding = it }
        )
        PickerRow(
            label = stringResource(R.string.wallet),
            value = wallet?.wallet?.name ?: stringResource(R.string.choose_wallet),
            onClick = { showWalletPicker = true }
        )
        PickerRow(
            label = stringResource(R.string.dps_start_date),
            value = formatDate(startDate),
            onClick = { showDatePicker = true }
        )
        SwitchRow(
            title = stringResource(R.string.dps_pay_first_now),
            caption = stringResource(R.string.dps_pay_first_caption),
            checked = payFirstNow,
            onCheckedChange = { payFirstNow = it }
        )
        if (preview != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.dps_preview),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.dps_total_deposited,
                            Money(preview.totalDepositedMinor, currency)
                                .display(hideBalance)
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(
                            R.string.dps_interest_earned,
                            Money(preview.interestMinor, currency)
                                .display(hideBalance)
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(
                            R.string.dps_maturity_value,
                            Money(preview.maturityMinor, currency)
                                .display(hideBalance)
                        ),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (maturityDate != null) {
                        Text(
                            text = stringResource(
                                R.string.dps_maturity_date,
                                formatDate(maturityDate)
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        // walletId is not part of enabled: with no wallet the click must
        // still be reachable so the create-wallet message can show.
        PrimaryButton(
            text = stringResource(R.string.create_dps),
            enabled = institution.isNotBlank() && installmentMinor != null &&
                months != null && rateX100 != null && !submitting
        ) {
            val chosenWallet = walletId
            if (chosenWallet == null) {
                onMessage(createWalletMessage)
                return@PrimaryButton
            }
            val cal = Calendar.getInstance()
            cal.timeInMillis = startDate
            val now = System.currentTimeMillis()
            val plan = DpsPlanEntity(
                id = "",
                institution = institution.trim(),
                walletId = chosenWallet,
                installmentMinor = installmentMinor ?: 0L,
                currency = currency,
                months = months ?: 0,
                annualRatePercentX100 = rateX100 ?: 0,
                startDate = startDate,
                installmentDay = cal.get(Calendar.DAY_OF_MONTH),
                compounding = compounding,
                createdAt = now,
                updatedAt = now
            )
            submitting = true
            financeViewModel.createDpsPlan(plan, payFirstNow) { ok ->
                submitting = false
                if (ok) onSaved() else onMessage(failedMessage)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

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
    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { startDate = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun DpsDetailScreen(
    financeViewModel: FinanceViewModel,
    planId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onMessage: (String) -> Unit
) {
    val plans by financeViewModel.dpsPlans.collectAsStateWithLifecycle()
    val plan = plans.firstOrNull { it.id == planId }
    val installmentsFlow = remember(planId) {
        financeViewModel.dpsInstallments(planId)
    }
    val installments by installmentsFlow.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    var showClose by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var payTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val insufficientMessage = stringResource(R.string.insufficient_balance)
    val paidMessage = stringResource(R.string.dps_installment_paid)
    val payoutMessage = stringResource(R.string.dps_payout_done)
    val failedMessage = stringResource(R.string.action_failed)
    val doneMessage = stringResource(R.string.done_message)
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(plan != null)
    fun payInstallment(id: String) {
        busyId = id
        financeViewModel.markDpsInstallmentPaid(id) { ok ->
            busyId = null
            onMessage(if (ok) paidMessage else insufficientMessage)
        }
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = plan?.institution ?: stringResource(R.string.dps_title),
                onBack = onBack
            )
        }
        if (plan == null) {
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
        val paidCount = installments.count { it.paidAt != null }
        val maturity = DpsMath.maturity(
            plan.installmentMinor, plan.months, plan.annualRatePercentX100,
            plan.compounding
        )
        val earlyPayout = DpsMath.earlyClosePayout(
            plan.installmentMinor, paidCount, plan.annualRatePercentX100,
            plan.compounding
        )
        val nextDue = installments.firstOrNull { it.paidAt == null }?.dueDate

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.dps_installment_line,
                                    Money(plan.installmentMinor, plan.currency)
                                        .display(hideBalance),
                                    paidCount,
                                    plan.months
                                ),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    R.string.dps_rate_value,
                                    plan.annualRatePercentX100 / 100.0
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(
                            text = stringResource(
                                when (plan.status) {
                                    "MATURED" -> R.string.dps_status_matured
                                    "CLOSED_EARLY" -> R.string.dps_status_closed_early
                                    else -> R.string.dps_status_active
                                }
                            ),
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    ThinProgressBar(
                        percent = if (plan.months > 0) {
                            paidCount.toDouble() / plan.months * 100.0
                        } else {
                            0.0
                        },
                        color = HisabColors.Primary,
                        heightDp = 10
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            R.string.dps_total_deposited,
                            Money(
                                plan.installmentMinor * paidCount, plan.currency
                            ).display(hideBalance)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.dps_interest_earned,
                            Money(maturity.interestMinor, plan.currency)
                                .display(hideBalance)
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.dps_maturity_value,
                            Money(maturity.maturityMinor, plan.currency)
                                .display(hideBalance)
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (nextDue != null && plan.status == "ACTIVE") {
                        Text(
                            text = stringResource(
                                R.string.dps_next_due,
                                formatDate(nextDue)
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (plan.payoutMinor != null) {
                        Text(
                            text = stringResource(
                                R.string.dps_payout_value,
                                Money(plan.payoutMinor, plan.currency)
                                    .display(hideBalance)
                            ),
                            fontWeight = FontWeight.Bold,
                            color = HisabColors.Income
                        )
                    }
                }
            }
        }
        if (plan.status == "ACTIVE") {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showClose = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                if (paidCount >= plan.months) {
                                    R.string.dps_claim_maturity
                                } else {
                                    R.string.dps_close_early
                                }
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { showDelete = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        } else {
            // Closed/matured plans can still be deleted.
            item {
                OutlinedButton(
                    onClick = { showDelete = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        item { SectionHeader(title = stringResource(R.string.dps_schedule)) }
        items(installments, key = { it.id }, contentType = { "installments" }) { installment ->
            val index = installments.indexOf(installment) + 1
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
                                R.string.dps_installment_number, index
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatDate(installment.dueDate) +
                                if (installment.paidAt != null) {
                                    " · " + stringResource(R.string.paid)
                                } else {
                                    ""
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Money(installment.amountMinor, plan.currency)
                            .display(hideBalance),
                        modifier = Modifier.weight(1f, fill = false),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (plan.status == "ACTIVE") {
                        Spacer(Modifier.width(10.dp))
                        if (installment.paidAt == null) {
                            Button(
                                enabled = busyId == null,
                                onClick = {
                                    // Paying a future installment early
                                    // needs an explicit confirm.
                                    if (installment.dueDate > now) {
                                        payTargetId = installment.id
                                    } else {
                                        payInstallment(installment.id)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(stringResource(R.string.pay))
                            }
                        } else {
                            TextButton(
                                enabled = busyId == null,
                                onClick = {
                                    busyId = installment.id
                                    financeViewModel.unmarkDpsInstallmentPaid(
                                        installment.id
                                    ) { ok ->
                                        busyId = null
                                        onMessage(
                                            if (ok) doneMessage
                                            else failedMessage
                                        )
                                    }
                                },
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(stringResource(R.string.undo))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    val currentPlan = plan
    if (showClose && currentPlan != null) {
        val paidCount = installments.count { it.paidAt != null }
        val payout = if (paidCount >= currentPlan.months) {
            DpsMath.maturity(
                currentPlan.installmentMinor, currentPlan.months,
                currentPlan.annualRatePercentX100, currentPlan.compounding
            )
        } else {
            DpsMath.earlyClosePayout(
                currentPlan.installmentMinor, paidCount,
                currentPlan.annualRatePercentX100, currentPlan.compounding
            )
        }
        AppAlertDialog(
            onDismissRequest = { showClose = false },
            title = {
                Text(
                    stringResource(
                        if (paidCount >= currentPlan.months) {
                            R.string.dps_claim_maturity
                        } else {
                            R.string.dps_close_early
                        }
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(
                            R.string.dps_total_deposited,
                            Money(payout.totalDepositedMinor, currentPlan.currency)
                                .display(hideBalance)
                        )
                    )
                    Text(
                        stringResource(
                            R.string.dps_interest_earned,
                            Money(payout.interestMinor, currentPlan.currency)
                                .display(hideBalance)
                        )
                    )
                    Text(
                        stringResource(
                            R.string.dps_payout_value,
                            Money(payout.maturityMinor, currentPlan.currency)
                                .display(hideBalance)
                        ),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.dps_close_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !submitting,
                    onClick = {
                        submitting = true
                        financeViewModel.closeDpsPlan(currentPlan.id) { result ->
                            submitting = false
                            showClose = false
                            onMessage(
                                if (result != null) payoutMessage
                                else failedMessage
                            )
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClose = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    val payTarget = payTargetId
    if (payTarget != null) {
        AppAlertDialog(
            onDismissRequest = { payTargetId = null },
            title = { Text(stringResource(R.string.pay)) },
            text = { Text(stringResource(R.string.confirm_pay_installment)) },
            confirmButton = {
                Button(
                    enabled = busyId == null,
                    onClick = {
                        payTargetId = null
                        payInstallment(payTarget)
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.pay))
                }
            },
            dismissButton = {
                TextButton(onClick = { payTargetId = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    if (showDelete && currentPlan != null) {
        AppAlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.delete_dps_title)) },
            text = { Text(stringResource(R.string.delete_dps_message)) },
            confirmButton = {
                Button(
                    enabled = !submitting,
                    onClick = {
                        submitting = true
                        financeViewModel.deleteDpsPlan(currentPlan.id) { ok ->
                            submitting = false
                            showDelete = false
                            if (ok) onDeleted() else onMessage(failedMessage)
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}
