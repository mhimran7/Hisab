package com.hisabnest.app.ui.automation

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes


import com.hisabnest.app.ui.common.CuedLazyColumn

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.automation.PayTrackListenerService
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.PayTrackAppEntity
import com.hisabnest.app.data.local.PendingRecordEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.life.AddIconButton
import com.hisabnest.app.ui.life.CategoryPickerDialog
import com.hisabnest.app.ui.life.ConfirmDeleteDialog
import com.hisabnest.app.ui.life.LifeCard
import com.hisabnest.app.ui.life.LifeErrorText
import com.hisabnest.app.ui.life.LifePickerRow
import com.hisabnest.app.ui.life.LifeSwitchRow
import com.hisabnest.app.ui.life.LifeTextField
import com.hisabnest.app.ui.life.WalletPickerDialog
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * M11 automation hub + Pay and Track (kit 5.17). The education text
 * is shown before the switch can be turned on, the master switch
 * defaults OFF, and Android notification access is a separate system
 * grant. Review items are confirmed by hand unless the user enabled
 * per-app auto-create with a threshold.
 */

@Composable
fun AutomationHubScreen(
    onBack: () -> Unit,
    onPayTrack: () -> Unit,
    onRules: () -> Unit,
    onBank: () -> Unit,
    onGroups: () -> Unit,
    viewModel: AutomationViewModel = hiltViewModel()
) {
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()
    val rules by viewModel.magicRules.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.automation_hub_title),
                onBack = onBack
            )
        }
        item {
            HubRow(
                icon = Icons.Filled.NotificationsActive,
                title = stringResource(R.string.paytrack_title),
                description = if (pendingCount > 0) {
                    stringResource(
                        R.string.paytrack_pending_count, pendingCount
                    )
                } else {
                    stringResource(R.string.paytrack_desc)
                },
                onClick = onPayTrack
            )
        }
        item {
            HubRow(
                icon = Icons.Filled.AutoFixHigh,
                title = stringResource(R.string.rules_title),
                description = stringResource(R.string.rules_desc) +
                    if (rules.isNotEmpty()) " · ${rules.size}" else "",
                onClick = onRules
            )
        }
        item {
            HubRow(
                icon = Icons.Filled.AccountBalance,
                title = stringResource(R.string.bank_title),
                description = stringResource(R.string.bank_desc),
                onClick = onBank
            )
        }
        item {
            HubRow(
                icon = Icons.Filled.Groups,
                title = stringResource(R.string.groups_title),
                description = stringResource(R.string.groups_desc) +
                    if (groups.isNotEmpty()) " · ${groups.size}" else "",
                onClick = onGroups
            )
        }
    }
}

@Composable
private fun HubRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    LifeCard(
        modifier = Modifier.heightIn(min = Sizes.RowHeight),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PayTrackScreen(
    settings: AppSettings,
    hideBalance: Boolean,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: AutomationViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val apps by viewModel.payTrackApps.collectAsStateWithLifecycle()
    val pending by viewModel.pendingRecords.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    var accessGranted by remember {
        mutableStateOf(PayTrackListenerService.isAccessGranted(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            accessGranted = PayTrackListenerService.isAccessGranted(context)
        }
    }
    var editingApp by remember { mutableStateOf<PayTrackAppEntity?>(null) }
    var addingApp by remember { mutableStateOf(false) }
    var deleteApp by remember { mutableStateOf<PayTrackAppEntity?>(null) }
    var reviewing by remember { mutableStateOf<PendingRecordEntity?>(null) }
    val savedMessage = stringResource(R.string.automation_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val errorMessage = stringResource(R.string.automation_error)
    val deletedAppMessage = stringResource(R.string.deleted_message)
    val waiting = remember(pending) {
        pending.filter { it.status == "PENDING" }
    }
    val handled = remember(pending) {
        pending.filter { it.status != "PENDING" }.take(20)
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.paytrack_title),
                onBack = onBack
            )
        }
        item {
            LifeCard {
                Text(
                    text = stringResource(R.string.paytrack_education_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.paytrack_education_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                LifeSwitchRow(
                    title = stringResource(R.string.paytrack_master),
                    description = stringResource(
                        R.string.paytrack_master_desc
                    ),
                    checked = settings.payTrackEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.setPayTrackEnabled(enabled) { ok ->
                            if (!ok) onMessage(errorMessage)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        if (accessGranted) {
                            R.string.paytrack_access_granted
                        } else {
                            R.string.paytrack_access_missing
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (accessGranted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
                if (!accessGranted) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        AndroidSettings
                                            .ACTION_NOTIFICATION_LISTENER_SETTINGS
                                    )
                                )
                            }.onFailure { onMessage(errorMessage) }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.paytrack_open_access))
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.paytrack_review_inbox),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (waiting.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.paytrack_pending_count,
                                waiting.size
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        if (waiting.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.NotificationsActive,
                    title = stringResource(R.string.paytrack_empty_title),
                    message = stringResource(
                        R.string.paytrack_empty_message
                    )
                )
            }
        }
        items(waiting, key = { it.id }, contentType = { "waiting" }) { item ->
            LifeCard(onClick = { reviewing = item }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.merchant.ifBlank { item.appName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.appName + " · " +
                                formatDateTime(item.notificationTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = (if (item.type == "INCOME") "+" else "-") +
                            Money(item.amountMinor, item.currency)
                                .display(hideBalance),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.snippet.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.paytrack_apps_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.paytrack_apps_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AddIconButton(
                    contentDescription = stringResource(
                        R.string.paytrack_add_app
                    ),
                    onClick = { addingApp = true }
                )
            }
        }
        if (apps.isEmpty()) {
            item {
                LifeCard {
                    Text(
                        text = stringResource(R.string.no_items_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(apps, key = { it.id }, contentType = { "apps" }) { app ->
            LifeCard {
                LifeSwitchRow(
                    title = app.appName,
                    description = app.packageName,
                    checked = app.enabled,
                    onCheckedChange = { enabled ->
                        viewModel.savePayTrackApp(
                            app.copy(enabled = enabled)
                        ) { ok -> if (!ok) onMessage(errorMessage) }
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { editingApp = app },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = { deleteApp = app },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.delete), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        if (handled.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.paytrack_history),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(handled, key = { it.id }, contentType = { "handled" }) { item ->
                LifeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.merchant.ifBlank { item.appName },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    when (item.status) {
                                        "CONFIRMED" ->
                                            R.string.paytrack_status_confirmed
                                        "AUTO_CREATED" ->
                                            R.string.paytrack_status_auto
                                        else ->
                                            R.string.paytrack_status_dismissed
                                    }
                                ) + " · " + item.appName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = Money(item.amountMinor, item.currency)
                                .display(hideBalance),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (addingApp || editingApp != null) {
        PayTrackAppDialog(
            existing = editingApp,
            wallets = wallets.map { it.wallet.name to it.wallet.id },
            onDismiss = {
                addingApp = false
                editingApp = null
            },
            onSave = { app, done ->
                viewModel.savePayTrackApp(app) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        addingApp = false
                        editingApp = null
                    }
                }
            }
        )
    }
    deleteApp?.let { app ->
        ConfirmDeleteDialog(
            message = app.appName,
            onDismiss = { deleteApp = null },
            onConfirm = {
                viewModel.deletePayTrackApp(app) { ok ->
                    deleteApp = null
                    onMessage(
                        if (ok) {
                            deletedAppMessage
                        } else {
                            errorMessage
                        }
                    )
                }
            }
        )
    }
    reviewing?.let { item ->
        ReviewDialog(
            item = item,
            financeViewModel = financeViewModel,
            viewModel = viewModel,
            onDismiss = { reviewing = null },
            onMessage = onMessage
        )
    }
}

@Composable
private fun PayTrackAppDialog(
    existing: PayTrackAppEntity?,
    wallets: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (PayTrackAppEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf(existing?.appName ?: "") }
    var packageName by remember {
        mutableStateOf(existing?.packageName ?: "")
    }
    var autoCreate by remember {
        mutableStateOf(existing?.autoCreate ?: false)
    }
    var limitText by remember {
        mutableStateOf(
            existing?.autoCreateMaxMinor?.let { minorToInput(it, "BDT") }
                ?: ""
        )
    }
    var walletId by remember { mutableStateOf(existing?.walletId) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val invalidMessage = stringResource(R.string.automation_error)
    val defaultWalletLabel = stringResource(R.string.paytrack_wallet_default)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (existing == null) {
                        R.string.paytrack_add_app
                    } else {
                        R.string.edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LifeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.paytrack_app_name)
                )
                LifeTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = stringResource(R.string.paytrack_package_name)
                )
                LifeSwitchRow(
                    title = stringResource(R.string.paytrack_auto_create),
                    description = stringResource(
                        R.string.paytrack_auto_create_desc
                    ),
                    checked = autoCreate,
                    onCheckedChange = { autoCreate = it }
                )
                if (autoCreate) {
                    LifeTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = stringResource(R.string.paytrack_auto_limit),
                        decimal = true
                    )
                }
                LifePickerRow(
                    label = stringResource(R.string.paytrack_wallet),
                    value = wallets.firstOrNull { it.second == walletId }
                        ?.first ?: defaultWalletLabel,
                    onClick = { showWalletPicker = true }
                )
                LifeErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val limit = if (autoCreate) {
                        parseAmountMinor(limitText, "BDT")
                    } else {
                        null
                    }
                    if (name.isBlank() || packageName.isBlank() ||
                        (autoCreate && limit == null)
                    ) {
                        error = invalidMessage
                    } else {
                        val now = System.currentTimeMillis()
                        saving = true
                        error = null
                        onSave(
                            (existing ?: PayTrackAppEntity(
                                id = "",
                                packageName = packageName.trim(),
                                appName = name.trim(),
                                createdAt = now,
                                updatedAt = now
                            )).copy(
                                appName = name.trim(),
                                packageName = packageName.trim(),
                                autoCreate = autoCreate,
                                autoCreateMaxMinor = limit,
                                walletId = walletId
                            )
                        ) { ok ->
                            saving = false
                            if (!ok) error = invalidMessage
                        }
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
    if (showWalletPicker) {
        PickerDialog(
            title = stringResource(R.string.paytrack_wallet),
            items = listOf(defaultWalletLabel to "") + wallets,
            itemLabel = { it.first },
            onDismiss = { showWalletPicker = false },
            onPick = { picked ->
                walletId = picked.second.ifBlank { null }
                showWalletPicker = false
            }
        )
    }
}

@Composable
private fun ReviewDialog(
    item: PendingRecordEntity,
    financeViewModel: FinanceViewModel,
    viewModel: AutomationViewModel,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    var amountText by remember {
        mutableStateOf(minorToInput(item.amountMinor, item.currency))
    }
    var walletId by remember {
        mutableStateOf(item.walletId ?: wallets.firstOrNull()?.wallet?.id)
    }
    var toWalletId by remember { mutableStateOf<String?>(null) }
    var categoryId by remember { mutableStateOf(item.categoryId) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var showToWalletPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var feedbackCategoryId by remember { mutableStateOf<String?>(null) }
    val savedMessage = stringResource(R.string.paytrack_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val dismissedMessage = stringResource(R.string.paytrack_dismissed)
    val errorMessage = stringResource(R.string.automation_error)
    val needWalletMessage = stringResource(R.string.paytrack_need_wallet)
    val noneLabel = stringResource(R.string.rules_none)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.paytrack_review_inbox), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = item.merchant.ifBlank { item.appName } +
                        " · " + item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.snippet.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.paytrack_snippet) +
                            ": " + item.snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LifeTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.amount),
                    decimal = true
                )
                LifePickerRow(
                    label = stringResource(R.string.wallet),
                    value = wallets.firstOrNull { it.wallet.id == walletId }
                        ?.wallet?.name ?: noneLabel,
                    onClick = { showWalletPicker = true }
                )
                if (item.type == "TRANSFER") {
                    LifePickerRow(
                        label = stringResource(R.string.to_wallet),
                        value = wallets
                            .firstOrNull { it.wallet.id == toWalletId }
                            ?.wallet?.name ?: noneLabel,
                        onClick = { showToWalletPicker = true }
                    )
                } else {
                    LifePickerRow(
                        label = stringResource(R.string.category),
                        value = categories
                            .firstOrNull { it.id == categoryId }
                            ?.displayName(bangla) ?: noneLabel,
                        onClick = { showCategoryPicker = true }
                    )
                }
                LifeErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val amount = parseAmountMinor(amountText, item.currency)
                    when {
                        wallets.isEmpty() -> error = needWalletMessage
                        amount == null || walletId == null ->
                            error = errorMessage
                        item.type == "TRANSFER" &&
                            (toWalletId == null || toWalletId == walletId) ->
                            error = errorMessage
                        else -> {
                            val changedCategory = categoryId != null &&
                                categoryId != item.categoryId &&
                                item.merchant.isNotBlank()
                            saving = true
                            error = null
                            viewModel.confirmPending(
                                item.id, walletId, categoryId, amount,
                                toWalletId
                            ) { ok ->
                                saving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    if (changedCategory) {
                                        feedbackCategoryId = categoryId
                                    } else {
                                        onDismiss()
                                    }
                                } else {
                                    error = errorMessage
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.paytrack_confirm), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        error = null
                        viewModel.dismissPending(item.id) { ok ->
                            saving = false
                            if (ok) {
                                onMessage(dismissedMessage)
                                onDismiss()
                            } else {
                                error = errorMessage
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.paytrack_dismiss), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        tonalElevation = Depth.DialogElevation
    )
    if (showWalletPicker) {
        WalletPickerDialog(
            wallets = wallets,
            onDismiss = { showWalletPicker = false },
            onPick = { picked ->
                walletId = picked.wallet.id
                showWalletPicker = false
            }
        )
    }
    if (showToWalletPicker) {
        WalletPickerDialog(
            wallets = wallets,
            onDismiss = { showToWalletPicker = false },
            onPick = { picked ->
                toWalletId = picked.wallet.id
                showToWalletPicker = false
            }
        )
    }
    if (showCategoryPicker) {
        CategoryPickerDialog(
            categories = categories,
            type = item.type,
            onDismiss = { showCategoryPicker = false },
            onPick = { picked ->
                categoryId = picked.id
                showCategoryPicker = false
            }
        )
    }
    feedbackCategoryId?.let { chosenCategoryId ->
        val categoryName = categories
            .firstOrNull { it.id == chosenCategoryId }
            ?.displayName(bangla) ?: ""
        AppAlertDialog(
            onDismissRequest = {
                feedbackCategoryId = null
                onDismiss()
            },
            title = { Text(stringResource(R.string.paytrack_feedback_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(
                    stringResource(
                        R.string.paytrack_feedback_body,
                        item.merchant, categoryName
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        viewModel.createPayeeCategoryRule(
                            item.merchant, chosenCategoryId, item.type
                        ) { ok ->
                            saving = false
                            onMessage(
                                if (ok) savedMessage else errorMessage
                            )
                            feedbackCategoryId = null
                            onDismiss()
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.paytrack_feedback_create), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        feedbackCategoryId = null
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}
