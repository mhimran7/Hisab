package com.hisabnest.app.ui.regulars

import androidx.compose.ui.text.style.TextOverflow

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.BillEntity
import com.hisabnest.app.data.local.PlannedPaymentEntity
import com.hisabnest.app.domain.ReminderMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.PrimaryButton
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SwitchRow
import com.hisabnest.app.ui.common.WalletPickerDialog
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
private fun FrequencyPicker(
    selected: String,
    customDaysText: String,
    onSelect: (String) -> Unit,
    onCustomDaysChange: (String) -> Unit,
    customDaysError: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.frequency),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        FilterChipRow(
            options = listOf(
                "WEEKLY" to stringResource(R.string.frequency_weekly),
                "MONTHLY" to stringResource(R.string.frequency_monthly),
                "QUARTERLY" to stringResource(R.string.frequency_quarterly)
            ),
            selectedKey = selected,
            onSelect = onSelect
        )
        FilterChipRow(
            options = listOf(
                "YEARLY" to stringResource(R.string.frequency_yearly),
                "CUSTOM" to stringResource(R.string.frequency_custom)
            ),
            selectedKey = selected,
            onSelect = onSelect
        )
        if (selected == "CUSTOM") {
            OutlinedTextField(
                value = customDaysText,
                onValueChange = { onCustomDaysChange(it.filter { ch -> ch.isDigit() }) },
                label = { Text(stringResource(R.string.custom_interval_days), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                isError = customDaysError != null,
                supportingText = customDaysError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillEditScreen(
    financeViewModel: FinanceViewModel,
    billId: String?,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val bills by financeViewModel.bills.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val isBangla = isBanglaLocale()
    val existing = bills.firstOrNull { it.id == billId }
    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden }
    }
    val expenseCategories = remember(categories) {
        categories.filter {
            it.type == "EXPENSE" && it.parentId == null
        }
    }

    var name by rememberSaveable(billId) { mutableStateOf(existing?.name ?: "") }
    var style by rememberSaveable(billId) {
        mutableStateOf(existing?.style ?: "FIXED")
    }
    var amountText by rememberSaveable(billId) {
        mutableStateOf(
            existing?.amountMinor?.let {
                minorToInput(it, existing.currency)
            } ?: ""
        )
    }
    var categoryId by rememberSaveable(billId) {
        mutableStateOf(
            existing?.categoryId
                ?: expenseCategories.firstOrNull {
                    it.name.contains("Bills", ignoreCase = true)
                }?.id
        )
    }
    var walletId by rememberSaveable(billId) {
        mutableStateOf(
            existing?.walletId ?: visibleWallets.firstOrNull()?.wallet?.id
        )
    }
    var frequency by rememberSaveable(billId) {
        mutableStateOf(existing?.frequency ?: "MONTHLY")
    }
    var customDaysText by rememberSaveable(billId) {
        mutableStateOf(existing?.customIntervalDays?.toString() ?: "30")
    }
    var firstDueDate by rememberSaveable(billId) {
        mutableStateOf(existing?.firstDueDate ?: System.currentTimeMillis())
    }
    var reminderTime by rememberSaveable(billId) {
        mutableStateOf(existing?.reminderTime ?: "09:00")
    }
    var offsets by remember(billId) {
        mutableStateOf(
            existing?.reminderOffsetsDays
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.toSet()
                ?: setOf(3, 1, 0)
        )
    }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var showCategoryPicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var filled by rememberSaveable(billId) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    val loaded = rememberLoadedGrace(existing != null)
    // The bill may arrive after first composition; fill the form once.
    LaunchedEffect(existing?.id) {
        val bill = existing
        if (bill != null && !filled) {
            name = bill.name
            style = bill.style
            amountText = bill.amountMinor?.let {
                minorToInput(it, bill.currency)
            } ?: ""
            categoryId = bill.categoryId
            walletId = bill.walletId
            frequency = bill.frequency
            customDaysText = bill.customIntervalDays?.toString() ?: "30"
            firstDueDate = bill.firstDueDate
            reminderTime = bill.reminderTime
            offsets = bill.reminderOffsetsDays.split(",")
                .mapNotNull { it.trim().toIntOrNull() }.toSet()
                .ifEmpty { setOf(0) }
            filled = true
        }
    }
    // Defaults for a new bill once wallets/categories have loaded.
    LaunchedEffect(wallets, categories) {
        if (billId == null) {
            if (walletId == null) {
                walletId = visibleWallets.firstOrNull()?.wallet?.id
            }
            if (categoryId == null) {
                categoryId = expenseCategories.firstOrNull {
                    it.name.contains("Bills", ignoreCase = true)
                }?.id
            }
        }
    }

    val wallet = visibleWallets.firstOrNull { it.wallet.id == walletId }
    val currency = existing?.currency ?: wallet?.wallet?.currency ?: "BDT"
    val amountMinor = parseAmountMinor(amountText, currency)
    val category = categories.firstOrNull { it.id == categoryId }
    val customDays = customDaysText.toIntOrNull()
    val valid = name.isNotBlank() &&
        (style == "VARIABLE" || amountMinor != null) &&
        (frequency != "CUSTOM" || (customDays != null && customDays > 0))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = stringResource(
                if (billId == null) R.string.add_bill else R.string.edit_bill
            ),
            onBack = onBack
        )
        if (billId != null && !filled) {
            if (existing == null && loaded) {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LoadingIndicator()
            }
            return@Column
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.bill_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            options = listOf(
                "FIXED" to stringResource(R.string.bill_fixed),
                "VARIABLE" to stringResource(R.string.bill_variable)
            ),
            selectedKey = style,
            onSelect = { style = it }
        )
        AmountField(
            value = amountText,
            onValueChange = { amountText = it },
            label = stringResource(
                if (style == "VARIABLE") {
                    R.string.bill_expected_amount
                } else {
                    R.string.amount
                }
            ),
            errorText = if (style != "VARIABLE" && amountMinor == null) {
                stringResource(R.string.enter_valid_amount)
            } else if (amountText.isNotBlank() && amountMinor == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        PickerRow(
            label = stringResource(R.string.category),
            value = category?.displayName(isBangla)
                ?: stringResource(R.string.no_category),
            onClick = { showCategoryPicker = true }
        )
        PickerRow(
            label = stringResource(R.string.wallet),
            value = wallet?.wallet?.name ?: stringResource(R.string.choose_wallet),
            onClick = { showWalletPicker = true }
        )
        FrequencyPicker(
            selected = frequency,
            customDaysText = customDaysText,
            onSelect = { frequency = it },
            onCustomDaysChange = { customDaysText = it },
            customDaysError = if (frequency == "CUSTOM" &&
                (customDays == null || customDays <= 0)
            ) {
                stringResource(R.string.invalid_number)
            } else {
                null
            }
        )
        PickerRow(
            label = stringResource(R.string.bill_first_due_date),
            value = formatDate(firstDueDate),
            onClick = { showDatePicker = true }
        )
        PickerRow(
            label = stringResource(R.string.reminder_time),
            value = reminderTime,
            onClick = { showTimePicker = true }
        )
        Text(
            text = stringResource(R.string.reminder_offsets),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        listOf(
            3 to R.string.reminder_3_days,
            1 to R.string.reminder_1_day,
            0 to R.string.reminder_same_day
        ).forEach { (offset, labelRes) ->
            SwitchRow(
                title = stringResource(labelRes),
                checked = offset in offsets,
                onCheckedChange = { checked ->
                    offsets = if (checked) offsets + offset else offsets - offset
                }
            )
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
            enabled = valid && !submitting
        ) {
            val now = System.currentTimeMillis()
            val bill = BillEntity(
                id = existing?.id ?: "",
                name = name.trim(),
                amountMinor = amountMinor,
                currency = currency,
                categoryId = categoryId,
                walletId = walletId,
                style = style,
                frequency = frequency,
                customIntervalDays = if (frequency == "CUSTOM") customDays else null,
                firstDueDate = firstDueDate,
                reminderTime = reminderTime,
                reminderOffsetsDays = offsets.sortedDescending()
                    .joinToString(",")
                    .ifBlank { "0" },
                active = existing?.active ?: true,
                linkedCardId = existing?.linkedCardId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                rev = existing?.rev ?: 1
            )
            submitting = true
            error = null
            financeViewModel.saveBill(bill) { ok ->
                submitting = false
                if (ok) onSaved() else error = failedMessage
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
    if (showCategoryPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_category),
            items = expenseCategories,
            itemLabel = { it.displayName(isBangla) },
            onDismiss = { showCategoryPicker = false },
            onPick = { picked ->
                categoryId = picked.id
                showCategoryPicker = false
            }
        )
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = firstDueDate
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { firstDueDate = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
    if (showTimePicker) {
        val (hour, minute) = ReminderMath.parseTime(reminderTime)
        val state = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = false
        )
        AppAlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.reminder_time), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(
                    onClick = {
                        reminderTime = "%02d:%02d".format(state.hour, state.minute)
                        showTimePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedEditScreen(
    financeViewModel: FinanceViewModel,
    plannedId: String?,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit
) {
    val planned by financeViewModel.plannedPayments.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val isBangla = isBanglaLocale()
    val existing = planned.firstOrNull { it.id == plannedId }
    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden }
    }

    var name by rememberSaveable(plannedId) { mutableStateOf(existing?.name ?: "") }
    var type by rememberSaveable(plannedId) {
        mutableStateOf(existing?.type ?: "EXPENSE")
    }
    var amountText by rememberSaveable(plannedId) {
        mutableStateOf(
            existing?.let { minorToInput(it.amountMinor, it.currency) } ?: ""
        )
    }
    var walletId by rememberSaveable(plannedId) {
        mutableStateOf(
            existing?.walletId ?: visibleWallets.firstOrNull()?.wallet?.id
        )
    }
    var toWalletId by rememberSaveable(plannedId) {
        mutableStateOf(existing?.toWalletId)
    }
    var categoryId by rememberSaveable(plannedId) {
        mutableStateOf(existing?.categoryId)
    }
    var note by rememberSaveable(plannedId) { mutableStateOf(existing?.note ?: "") }
    var frequency by rememberSaveable(plannedId) {
        mutableStateOf(existing?.frequency ?: "MONTHLY")
    }
    var customDaysText by rememberSaveable(plannedId) {
        mutableStateOf(existing?.customIntervalDays?.toString() ?: "30")
    }
    var firstDueDate by rememberSaveable(plannedId) {
        mutableStateOf(existing?.firstDueDate ?: System.currentTimeMillis())
    }
    var mode by rememberSaveable(plannedId) {
        mutableStateOf(existing?.mode ?: "ASK_CONFIRM")
    }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var showToWalletPicker by rememberSaveable { mutableStateOf(false) }
    var showCategoryPicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var filled by rememberSaveable(plannedId) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    val loaded = rememberLoadedGrace(existing != null)
    // The planned payment may arrive after first composition; fill once.
    LaunchedEffect(existing?.id) {
        val item = existing
        if (item != null && !filled) {
            name = item.name
            type = item.type
            amountText = minorToInput(item.amountMinor, item.currency)
            walletId = item.walletId
            toWalletId = item.toWalletId
            categoryId = item.categoryId
            note = item.note
            frequency = item.frequency
            customDaysText = item.customIntervalDays?.toString() ?: "30"
            firstDueDate = item.firstDueDate
            mode = item.mode
            filled = true
        }
    }
    LaunchedEffect(wallets) {
        if (plannedId == null && walletId == null) {
            walletId = visibleWallets.firstOrNull()?.wallet?.id
        }
    }

    val wallet = visibleWallets.firstOrNull { it.wallet.id == walletId }
    val toWallet = visibleWallets.firstOrNull { it.wallet.id == toWalletId }
    val currency = wallet?.wallet?.currency ?: existing?.currency ?: "BDT"
    val amountMinor = parseAmountMinor(amountText, currency)
    val typeCategories = categories.filter {
        it.type == type && it.parentId == null
    }
    val category = categories.firstOrNull { it.id == categoryId }
    val customDays = customDaysText.toIntOrNull()
    val valid = name.isNotBlank() && amountMinor != null && walletId != null &&
        (type != "TRANSFER" || (toWalletId != null && toWalletId != walletId)) &&
        (frequency != "CUSTOM" || (customDays != null && customDays > 0))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = stringResource(
                if (plannedId == null) R.string.add_planned else R.string.edit_planned
            ),
            onBack = onBack
        )
        if (plannedId != null && !filled) {
            if (existing == null && loaded) {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LoadingIndicator()
            }
            return@Column
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.planned_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FilterChipRow(
            options = listOf(
                "EXPENSE" to stringResource(R.string.fab_expense),
                "INCOME" to stringResource(R.string.fab_income),
                "TRANSFER" to stringResource(R.string.fab_transfer)
            ),
            selectedKey = type,
            onSelect = {
                type = it
                categoryId = null
            }
        )
        AmountField(
            value = amountText,
            onValueChange = { amountText = it },
            label = stringResource(R.string.amount),
            errorText = if (amountMinor == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        PickerRow(
            label = stringResource(
                if (type == "TRANSFER") R.string.from_wallet else R.string.wallet
            ),
            value = wallet?.wallet?.name ?: stringResource(R.string.choose_wallet),
            onClick = { showWalletPicker = true }
        )
        if (type == "TRANSFER") {
            PickerRow(
                label = stringResource(R.string.to_wallet),
                value = toWallet?.wallet?.name
                    ?: stringResource(R.string.choose_wallet),
                onClick = { showToWalletPicker = true }
            )
        } else {
            PickerRow(
                label = stringResource(R.string.category),
                value = category?.displayName(isBangla)
                    ?: stringResource(R.string.no_category),
                onClick = { showCategoryPicker = true }
            )
        }
        FrequencyPicker(
            selected = frequency,
            customDaysText = customDaysText,
            onSelect = { frequency = it },
            onCustomDaysChange = { customDaysText = it },
            customDaysError = if (frequency == "CUSTOM" &&
                (customDays == null || customDays <= 0)
            ) {
                stringResource(R.string.invalid_number)
            } else {
                null
            }
        )
        PickerRow(
            label = stringResource(R.string.planned_first_due_date),
            value = formatDate(firstDueDate),
            onClick = { showDatePicker = true }
        )
        Text(
            text = stringResource(R.string.planned_mode),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        FilterChipRow(
            options = listOf(
                "ASK_CONFIRM" to stringResource(R.string.planned_ask),
                "AUTO_CREATE" to stringResource(R.string.planned_auto)
            ),
            selectedKey = mode,
            onSelect = { mode = it }
        )
        Text(
            text = stringResource(
                if (mode == "AUTO_CREATE") {
                    R.string.planned_auto_caption
                } else {
                    R.string.planned_ask_caption
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(stringResource(R.string.note), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = valid && !submitting
        ) {
            val chosenWallet = walletId ?: return@PrimaryButton
            val now = System.currentTimeMillis()
            val item = PlannedPaymentEntity(
                id = existing?.id ?: "",
                name = name.trim(),
                type = type,
                walletId = chosenWallet,
                toWalletId = if (type == "TRANSFER") toWalletId else null,
                amountMinor = amountMinor ?: 0L,
                currency = currency,
                categoryId = if (type == "TRANSFER") null else categoryId,
                note = note.trim(),
                frequency = frequency,
                customIntervalDays = if (frequency == "CUSTOM") customDays else null,
                firstDueDate = firstDueDate,
                nextDueDate = existing?.nextDueDate ?: firstDueDate,
                mode = mode,
                active = existing?.active ?: true,
                lastCreatedAt = existing?.lastCreatedAt,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                rev = existing?.rev ?: 1
            )
            submitting = true
            error = null
            financeViewModel.savePlannedPayment(item) { ok ->
                submitting = false
                if (ok) onSaved() else error = failedMessage
            }
        }
        if (existing != null) {
            OutlinedButton(
                onClick = { showDelete = true },
                enabled = !submitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error
                )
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
    if (showToWalletPicker) {
        WalletPickerDialog(
            wallets = visibleWallets.filter { it.wallet.id != walletId },
            hideBalance = hideBalance,
            onDismiss = { showToWalletPicker = false },
            onPick = { picked ->
                toWalletId = picked.wallet.id
                showToWalletPicker = false
            }
        )
    }
    if (showCategoryPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_category),
            items = typeCategories,
            itemLabel = { it.displayName(isBangla) },
            onDismiss = { showCategoryPicker = false },
            onPick = { picked ->
                categoryId = picked.id
                showCategoryPicker = false
            }
        )
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = firstDueDate
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { firstDueDate = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
    if (showDelete && existing != null) {
        AppAlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.delete_planned_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Text(stringResource(R.string.delete_planned_message)) },
            confirmButton = {
                Button(
                    enabled = !submitting,
                    onClick = {
                        submitting = true
                        financeViewModel.deletePlannedPayment(existing.id) { ok ->
                            submitting = false
                            showDelete = false
                            if (ok) onDeleted() else error = failedMessage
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
