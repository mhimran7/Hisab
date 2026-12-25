package com.hisabnest.app.ui.cards

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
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
import com.hisabnest.app.data.local.CardProfileEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.repo.CardSummary
import com.hisabnest.app.data.repo.cardSummary
import com.hisabnest.app.domain.CardMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.ConfirmDialog
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.DebtCard
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.NumberField
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.PrimaryButton
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.ThinProgressBar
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
import kotlin.math.max
import com.hisabnest.app.ui.common.AppAlertDialog

/** Computed statement: card expenses in the last billing cycle (kit 3.8). */
@Composable
fun rememberCardSummary(
    financeViewModel: FinanceViewModel,
    wallet: WalletWithBalance,
    profile: CardProfileEntity
): CardSummary {
    val records by financeViewModel.walletAllRecords(wallet.wallet.id)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    return remember(wallet, profile, records) {
        val now = System.currentTimeMillis()
        val lastBilling = CardMath.lastDayOfMonth(profile.billingDay, now)
        val previousBilling = CardMath.lastDayOfMonth(
            profile.billingDay, lastBilling - 1L
        )
        val day = 24L * 60 * 60 * 1000
        val computed = records
            .filter {
                it.walletId == wallet.wallet.id &&
                    it.dateTime >= previousBilling + day &&
                    it.dateTime < lastBilling + day &&
                    it.deletedAt == null && !it.isPending
            }
            .sumOf { record ->
                when (record.type) {
                    "EXPENSE" -> record.amountMinor
                    "INCOME" -> -record.amountMinor
                    "TRANSFER" -> when {
                        record.toWalletId == wallet.wallet.id ->
                            -(record.receivedAmountMinor
                                ?: record.amountMinor)
                        record.walletId == wallet.wallet.id ->
                            record.amountMinor +
                                (record.transferFeeMinor ?: 0L)
                        else -> 0L
                    }
                    else -> 0L
                }
            }.coerceAtLeast(0L)
        cardSummary(
            profile = profile,
            walletName = wallet.wallet.name,
            balanceMinor = wallet.balanceMinor,
            computedStatementMinor = computed,
            nowMillis = now
        )
    }
}

@Composable
fun CardsScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onOpenCard: (String) -> Unit,
    onAddWallet: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val profiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val cardWallets = remember(wallets) {
        wallets.filter { it.wallet.type == "CARD" && !it.wallet.hidden }
    }
    val profilesByWallet = remember(profiles) {
        profiles.associateBy { it.walletId }
    }
    val loaded = rememberLoadedGrace(wallets.isNotEmpty())
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.credit_cards), onBack = onBack)
        if (cardWallets.isEmpty() && !loaded) {
            LoadingIndicator()
        } else if (cardWallets.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Filled.CreditCard,
                title = stringResource(R.string.no_cards_title),
                message = stringResource(R.string.no_cards_message),
                cta = stringResource(R.string.add_wallet),
                onCta = onAddWallet
            )
        }
        cardWallets.forEach { wallet ->
            val profile = profilesByWallet[wallet.wallet.id]
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCard(wallet.wallet.id) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = wallet.wallet.name,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile == null) {
                            StatusChip(
                                text = stringResource(R.string.card_setup),
                                container = HisabColors.Warning.copy(alpha = 0.15f),
                                content = HisabColors.Warning
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (profile == null) {
                        Text(
                            text = stringResource(R.string.current_due) + ": " +
                                moneyText(
                                    max(0L, -wallet.balanceMinor),
                                    wallet.wallet.currency, hideBalance
                                ),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val summary = rememberCardSummary(
                            financeViewModel, wallet, profile
                        )
                        CardSummaryRows(summary, hideBalance)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun CardSummaryRows(summary: CardSummary, hideBalance: Boolean) {
    val currency = summary.profile.currency
    val overLimit = summary.utilizationPercent > 80.0
    SummaryRow(
        stringResource(R.string.current_due),
        moneyText(summary.usedMinor, currency, hideBalance),
        bold = true
    )
    SummaryRow(
        stringResource(R.string.minimum_due),
        moneyText(summary.minDueMinor, currency, hideBalance)
    )
    SummaryRow(
        stringResource(R.string.available_credit),
        moneyText(summary.availableMinor, currency, hideBalance)
    )
    SummaryRow(
        stringResource(R.string.credit_limit),
        moneyText(summary.profile.creditLimitMinor, currency, hideBalance)
    )
    Spacer(Modifier.height(8.dp))
    ThinProgressBar(
        summary.utilizationPercent,
        if (overLimit) HisabColors.Expense else HisabColors.Primary
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = stringResource(R.string.utilization) + ": " +
            percentText(summary.utilizationPercent),
        fontSize = 13.sp,
        color = if (overLimit) {
            HisabColors.Expense
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        fontWeight = if (overLimit) FontWeight.Bold else FontWeight.Normal
    )
    if (overLimit) {
        Text(
            text = stringResource(R.string.utilization_warning),
            fontSize = 13.sp,
            color = HisabColors.Expense,
            fontWeight = FontWeight.SemiBold
        )
    }
    Spacer(Modifier.height(6.dp))
    Text(
        text = stringResource(R.string.due_day) + ": " + formatDate(summary.nextDueMillis) +
            " · " + stringResource(R.string.billing_day) + ": " +
            formatDate(summary.lastBillingMillis),
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun CardDetailScreen(
    walletId: String,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEditProfile: (String) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val profiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val wallet = wallets.firstOrNull { it.wallet.id == walletId }
    val profile = profiles.firstOrNull { it.walletId == walletId }
    var showPay by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    // No onMessage channel from AppShell: report inline.
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var messageIsError by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    val doneMessage = stringResource(R.string.done_message)
    val deletedMessage = stringResource(R.string.deleted_message)
    val loaded = rememberLoadedGrace(wallet != null)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = wallet?.wallet?.name ?: stringResource(R.string.card_detail),
            onBack = onBack
        )
        if (wallet == null) {
            if (!loaded) {
                LoadingIndicator()
            } else {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }
        if (message != null) {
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
        if (profile == null) {
            DebtCard {
                Text(
                    text = stringResource(R.string.no_cards_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                SummaryRow(
                    stringResource(R.string.current_due),
                    moneyText(
                        max(0L, -wallet.balanceMinor),
                        wallet.wallet.currency, hideBalance
                    ),
                    bold = true
                )
            }
            PrimaryButton(text = stringResource(R.string.card_setup)) {
                onEditProfile(walletId)
            }
        } else {
            val summary = rememberCardSummary(financeViewModel, wallet, profile)
            DebtCard {
                CardSummaryRows(summary, hideBalance)
                Spacer(Modifier.height(10.dp))
                SummaryRow(
                    stringResource(R.string.statement_balance) + " (" +
                        stringResource(
                            if (summary.statementIsEntered) {
                                R.string.statement_entered
                            } else {
                                R.string.statement_computed
                            }
                        ) + ")",
                    moneyText(summary.statementMinor, profile.currency, hideBalance)
                )
            }
            PrimaryButton(text = stringResource(R.string.pay_card_bill)) {
                showPay = true
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onEditProfile(walletId) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(stringResource(R.string.edit_card)) }
                OutlinedButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.delete_card_profile),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (showPay) {
                PayCardDialog(
                    summary = summary,
                    // Only same-currency wallets can pay this card.
                    wallets = wallets.filter {
                        !it.wallet.hidden && it.wallet.id != walletId &&
                            it.wallet.currency == profile.currency
                    },
                    hideBalance = hideBalance,
                    onDismiss = { showPay = false },
                    onConfirm = { fromWalletId, amount, onResult ->
                        financeViewModel.payCardBill(walletId, fromWalletId, amount) { ok ->
                            onResult(ok)
                            if (ok) {
                                showPay = false
                                message = doneMessage
                                messageIsError = false
                            }
                        }
                    }
                )
            }
            if (showDelete) {
                ConfirmDialog(
                    title = stringResource(R.string.delete_card_profile),
                    message = stringResource(R.string.delete_card_profile_message),
                    confirmText = stringResource(R.string.delete),
                    confirmEnabled = !deleting,
                    onDismiss = { showDelete = false },
                    onConfirm = {
                        deleting = true
                        financeViewModel.deleteCardProfile(walletId) { ok ->
                            deleting = false
                            showDelete = false
                            message = if (ok) deletedMessage else failedMessage
                            messageIsError = !ok
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PayCardDialog(
    summary: CardSummary,
    wallets: List<WalletWithBalance>,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, (Boolean) -> Unit) -> Unit
) {
    var amountText by rememberSaveable {
        mutableStateOf(minorToInput(summary.minDueMinor, summary.profile.currency))
    }
    var fromWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    LaunchedEffect(wallets) {
        if (wallets.none { it.wallet.id == fromWalletId }) {
            fromWalletId = wallets.firstOrNull()?.wallet?.id
        }
    }
    val fromWallet = wallets.firstOrNull { it.wallet.id == fromWalletId }
        ?: wallets.firstOrNull()
    val amountMinor = parseAmountMinor(amountText, summary.profile.currency)
    val valid = amountMinor != null && fromWallet != null
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pay_card_bill)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryRow(
                    stringResource(R.string.current_due),
                    moneyText(summary.usedMinor, summary.profile.currency, hideBalance),
                    bold = true
                )
                SummaryRow(
                    stringResource(R.string.minimum_due),
                    moneyText(summary.minDueMinor, summary.profile.currency, hideBalance)
                )
                AmountField(
                    amountText, { amountText = it },
                    stringResource(R.string.amount),
                    errorText = if (amountText.isNotBlank() &&
                        amountMinor == null
                    ) {
                        stringResource(R.string.enter_valid_amount)
                    } else {
                        null
                    }
                )
                PickerRow(
                    label = stringResource(R.string.from_wallet),
                    value = fromWallet?.wallet?.name
                        ?: stringResource(R.string.select_wallet_first),
                    onClick = { showWalletPicker = true }
                )
                if (amountMinor != null && fromWallet != null &&
                    amountMinor > fromWallet.balanceMinor
                ) {
                    Text(
                        text = stringResource(R.string.insufficient_funds_warning),
                        color = HisabColors.Warning,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                if (amountMinor != null && amountMinor > summary.usedMinor &&
                    summary.usedMinor > 0
                ) {
                    Text(
                        text = stringResource(R.string.more_than_due_warning),
                        color = HisabColors.Warning,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                if (error != null) {
                    Text(
                        text = error ?: "",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                enabled = valid && !submitting,
                onClick = {
                    val wallet = fromWallet
                    val amount = amountMinor
                    if (wallet != null && amount != null && !submitting) {
                        submitting = true
                        error = null
                        onConfirm(wallet.wallet.id, amount) { ok ->
                            submitting = false
                            if (!ok) error = failedMessage
                        }
                    }
                }
            ) { Text(stringResource(R.string.pay)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = wallets,
            hideBalance = hideBalance,
            onDismiss = { showWalletPicker = false },
            onPick = {
                fromWalletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@Composable
fun CardEditScreen(
    walletId: String,
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val profiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val wallet = wallets.firstOrNull { it.wallet.id == walletId }
    val existing = profiles.firstOrNull { it.walletId == walletId }
    var limitText by rememberSaveable(walletId) { mutableStateOf("") }
    var billingDayText by rememberSaveable(walletId) { mutableStateOf("1") }
    var dueDayText by rememberSaveable(walletId) { mutableStateOf("15") }
    var minPercentText by rememberSaveable(walletId) { mutableStateOf("5") }
    var minFloorText by rememberSaveable(walletId) { mutableStateOf("") }
    var statementText by rememberSaveable(walletId) { mutableStateOf("") }
    var loaded by rememberSaveable(walletId) { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val invalidText = stringResource(R.string.invalid_values)
    val failedMessage = stringResource(R.string.action_failed)
    // Profiles may load after wallets: only settle for "no profile"
    // once the grace period has passed, otherwise defaults would
    // overwrite the real profile values.
    val graceDone = rememberLoadedGrace(existing != null)
    LaunchedEffect(existing, wallet, graceDone) {
        if (!loaded && wallet != null && (existing != null || graceDone)) {
            if (existing != null) {
                limitText = minorToInput(existing.creditLimitMinor, existing.currency)
                billingDayText = existing.billingDay.toString()
                dueDayText = existing.dueDay.toString()
                minPercentText = percentX100ToInput(existing.minDuePercentX100)
                minFloorText = minorToInput(existing.minDueFloorMinor, existing.currency)
                statementText = existing.lastStatementMinor?.let {
                    minorToInput(it, existing.currency)
                } ?: ""
            }
            loaded = true
        }
    }
    val minPercentParsed = if (minPercentText.isBlank()) 0 else {
        parsePercentX100(minPercentText)
    }
    val minPercentValid = minPercentParsed != null &&
        minPercentParsed <= 10_000
    val currency = wallet?.wallet?.currency ?: "BDT"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = stringResource(
                if (existing == null) R.string.card_setup else R.string.edit_card
            ),
            onBack = onBack
        )
        if (wallet == null) {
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
        if (!loaded) {
            LoadingIndicator()
            return@Column
        }
        Text(
            text = wallet.wallet.name + " · " + currency,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        AmountField(
            limitText, { limitText = it },
            stringResource(R.string.credit_limit) + " (" + currency + ")",
            errorText = if (limitText.isNotBlank() &&
                parseAmountMinor(limitText, currency) == null
            ) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(
                billingDayText,
                { billingDayText = it.filter { c -> c.isDigit() } },
                stringResource(R.string.billing_day),
                modifier = Modifier.weight(1f)
            )
            NumberField(
                dueDayText,
                { dueDayText = it.filter { c -> c.isDigit() } },
                stringResource(R.string.due_day),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(
                minPercentText, { minPercentText = it },
                stringResource(R.string.min_due_percent),
                modifier = Modifier.weight(1f),
                errorText = if (!minPercentValid) {
                    stringResource(R.string.invalid_number)
                } else {
                    null
                }
            )
            AmountField(
                minFloorText, { minFloorText = it },
                stringResource(R.string.min_due_floor),
                modifier = Modifier.weight(1f),
                errorText = if (minFloorText.isNotBlank() &&
                    parseAmountMinor(minFloorText, currency) == null
                ) {
                    stringResource(R.string.enter_valid_amount)
                } else {
                    null
                }
            )
        }
        AmountField(
            statementText, { statementText = it },
            stringResource(R.string.statement_balance),
            errorText = if (statementText.isNotBlank() &&
                parseAmountMinor(statementText, currency) == null
            ) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        Text(
            text = stringResource(R.string.statement_optional_caption),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = !submitting
        ) {
            val limit = parseAmountMinor(limitText, currency)
            val billingDay = billingDayText.toIntOrNull()
            val dueDay = dueDayText.toIntOrNull()
            val minFloor = if (minFloorText.isBlank()) 0L else {
                parseAmountMinor(minFloorText, currency)
            }
            val statement = if (statementText.isBlank()) null else {
                parseAmountMinor(statementText, currency)
            }
            when {
                limit == null -> error = invalidText
                billingDay == null || billingDay !in 1..31 -> error = invalidText
                dueDay == null || dueDay !in 1..31 -> error = invalidText
                !minPercentValid -> error = invalidText
                minFloor == null -> error = invalidText
                statementText.isNotBlank() && statement == null ->
                    error = invalidText
                else -> {
                    error = null
                    submitting = true
                    val now = System.currentTimeMillis()
                    financeViewModel.saveCardProfile(
                        CardProfileEntity(
                            id = existing?.id ?: "",
                            walletId = walletId,
                            creditLimitMinor = limit,
                            currency = currency,
                            billingDay = billingDay,
                            dueDay = dueDay,
                            minDuePercentX100 = minPercentParsed ?: 0,
                            minDueFloorMinor = minFloor,
                            lastStatementMinor = statement,
                            statementDate = if (statementText.isBlank()) null else now,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now
                        )
                    ) { ok ->
                        submitting = false
                        if (ok) onBack() else error = failedMessage
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
