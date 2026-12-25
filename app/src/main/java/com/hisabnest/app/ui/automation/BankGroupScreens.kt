package com.hisabnest.app.ui.automation

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.cloud.CloudGroup
import com.hisabnest.app.cloud.CloudGroupError
import com.hisabnest.app.cloud.CloudGroupException
import com.hisabnest.app.cloud.CloudGroupExpense
import com.hisabnest.app.cloud.CloudGroupRepository
import com.hisabnest.app.cloud.CloudGroupSession
import com.hisabnest.app.cloud.CloudGroupStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.BankReconciliationEntity
import com.hisabnest.app.data.local.GroupEntity
import com.hisabnest.app.data.local.GroupExpenseEntity
import com.hisabnest.app.domain.GroupMath
import com.hisabnest.app.domain.PayTrackCore
import com.hisabnest.app.domain.ReconcileMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.life.AddIconButton
import com.hisabnest.app.ui.life.ConfirmDeleteDialog
import com.hisabnest.app.ui.life.LifeCard
import com.hisabnest.app.ui.life.LifeErrorText
import com.hisabnest.app.ui.life.LifePickerRow
import com.hisabnest.app.ui.life.LifeSwitchRow
import com.hisabnest.app.ui.life.LifeTextField
import com.hisabnest.app.ui.life.WalletPickerDialog
import kotlin.math.abs
import com.hisabnest.app.ui.common.AppAlertDialog
import com.hisabnest.app.ui.common.dialogImeBottomPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.hisabnest.app.ui.common.adaptiveDialogMaxHeight

/**
 * M11 bank-sync shell, local groups and cloud groups (kit 5.15,
 * 5.17). Bank sync stays an honest shell (no fake bank connection,
 * no credential fields); statement import, manual reconciliation
 * and local group splitting work fully offline. Cloud groups are
 * real Firestore groups with invite codes (see
 * CloudGroupRepository) and need Firebase configured + sign-in;
 * without either, the cloud section says so plainly and local
 * groups are unaffected.
 */

@Composable
fun BankSyncScreen(
    hideBalance: Boolean,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: AutomationViewModel = hiltViewModel()
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val history by viewModel.reconciliations.collectAsStateWithLifecycle()
    var provider by remember { mutableStateOf(PayTrackCore.BANK_PROVIDERS[0]) }
    var walletId by remember { mutableStateOf<String?>(null) }
    var balanceText by remember { mutableStateOf("") }
    var createAdjustment by remember { mutableStateOf(true) }
    var showProviderPicker by remember { mutableStateOf(false) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reconciling by remember { mutableStateOf(false) }
    var deleteReconciliation by remember {
        mutableStateOf<BankReconciliationEntity?>(null)
    }
    val savedMessage = stringResource(R.string.bank_reconcile_saved)
    val invalidAmount = stringResource(R.string.enter_valid_amount)
    val deletedMessage = stringResource(R.string.deleted_message)
    val failedMessage = stringResource(R.string.action_failed)
    val errorMessage = stringResource(R.string.automation_error)
    val selectedWallet = wallets.firstOrNull { it.wallet.id == walletId }
        ?: wallets.firstOrNull()
    val bankBalance = parseAmountMinor(
        balanceText, selectedWallet?.wallet?.currency ?: "BDT"
    ) ?: if (balanceText.trim() == "0") 0L else null
    val diff = if (bankBalance != null && selectedWallet != null) {
        ReconcileMath.diffMinor(bankBalance, selectedWallet.balanceMinor)
    } else {
        null
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.bank_title),
                onBack = onBack
            )
        }
        item {
            LifeCard {
                Text(
                    text = stringResource(R.string.bank_shell_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.bank_shell_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.bank_import_statement))
                }
            }
        }
        item {
            LifeCard {
                Text(
                    text = stringResource(R.string.bank_reconcile_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.bank_reconcile_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LifePickerRow(
                    label = stringResource(R.string.bank_provider),
                    value = provider,
                    onClick = { showProviderPicker = true }
                )
                Spacer(Modifier.height(10.dp))
                LifePickerRow(
                    label = stringResource(R.string.wallet),
                    value = selectedWallet?.wallet?.name
                        ?: stringResource(R.string.rules_none),
                    onClick = { showWalletPicker = true }
                )
                if (selectedWallet != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.bank_app_balance,
                            Money(
                                selectedWallet.balanceMinor,
                                selectedWallet.wallet.currency
                            ).display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                LifeTextField(
                    value = balanceText,
                    onValueChange = {
                        balanceText = it
                        error = null
                    },
                    label = stringResource(R.string.bank_balance_input),
                    decimal = true
                )
                if (diff != null && selectedWallet != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            diff == 0L -> stringResource(
                                R.string.bank_diff_match
                            )
                            diff > 0L -> stringResource(
                                R.string.bank_diff_more,
                                Money(diff, selectedWallet.wallet.currency)
                                    .display(hideBalance)
                            )
                            else -> stringResource(
                                R.string.bank_diff_less,
                                Money(
                                    abs(diff),
                                    selectedWallet.wallet.currency
                                ).display(hideBalance)
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (diff != 0L) {
                        Spacer(Modifier.height(8.dp))
                        LifeSwitchRow(
                            title = stringResource(
                                R.string.bank_create_adjustment
                            ),
                            checked = createAdjustment,
                            onCheckedChange = { createAdjustment = it }
                        )
                    }
                }
                LifeErrorText(error)
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = !reconciling,
                    onClick = {
                        val wallet = selectedWallet
                        if (wallet == null || bankBalance == null) {
                            error = invalidAmount
                        } else {
                            reconciling = true
                            error = null
                            viewModel.reconcile(
                                providerName = provider,
                                walletId = wallet.wallet.id,
                                bankBalanceMinor = bankBalance,
                                createAdjustment = createAdjustment
                            ) { ok ->
                                reconciling = false
                                onMessage(
                                    if (ok) savedMessage else errorMessage
                                )
                                if (ok) balanceText = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save)) }
            }
        }
        if (history.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.bank_history),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(history, key = { it.id }, contentType = { "history" }) { row ->
                LifeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = row.providerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatDateTime(row.createdAt) +
                                    " · " + Money(
                                        row.bankBalanceMinor, row.currency
                                    ).display(hideBalance),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = { deleteReconciliation = row },
                            modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(R.string.delete),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.bank_providers) + ": " +
                    PayTrackCore.BANK_PROVIDERS.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    deleteReconciliation?.let { row ->
        ConfirmDeleteDialog(
            message = row.providerName + " · " +
                formatDateTime(row.createdAt),
            onDismiss = { deleteReconciliation = null },
            onConfirm = {
                viewModel.deleteReconciliation(row) { ok ->
                    deleteReconciliation = null
                    onMessage(
                        if (ok) deletedMessage else errorMessage
                    )
                }
            }
        )
    }
    if (showProviderPicker) {
        PickerDialog(
            title = stringResource(R.string.bank_provider),
            items = PayTrackCore.BANK_PROVIDERS,
            itemLabel = { it },
            onDismiss = { showProviderPicker = false },
            onPick = {
                provider = it
                showProviderPicker = false
            }
        )
    }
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
}

@Composable
fun GroupsScreen(
    hideBalance: Boolean,
    selfName: String,
    onBack: () -> Unit,
    onGroup: (String) -> Unit,
    onMessage: (String) -> Unit,
    mainCurrency: String = "BDT",
    viewModel: AutomationViewModel = hiltViewModel(),
    cloudViewModel: CloudGroupsViewModel = hiltViewModel()
) {
    var selectedCloudGroupId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { cloudViewModel.refresh() }
    selectedCloudGroupId?.let { cloudGroupId ->
        CloudGroupDetail(
            groupId = cloudGroupId,
            hideBalance = hideBalance,
            selfName = selfName,
            mainCurrency = mainCurrency,
            onBack = { selectedCloudGroupId = null },
            onMessage = onMessage,
            viewModel = cloudViewModel
        )
        return
    }
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val groupsLoaded by viewModel.groupsLoaded
        .collectAsStateWithLifecycle()
    val members by viewModel.groupMembers.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var groupError by remember { mutableStateOf<String?>(null) }
    var groupSaving by remember { mutableStateOf(false) }
    val enterNameMessage = stringResource(R.string.enter_name_first)
    val savedMessage = stringResource(R.string.groups_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val errorMessage = stringResource(R.string.automation_error)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.groups_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.groups_add
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        item {
            Text(
                text = stringResource(R.string.groups_shell_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (groups.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Groups,
                    title = stringResource(R.string.groups_empty_title),
                    message = stringResource(R.string.groups_empty_message),
                    cta = stringResource(R.string.groups_add),
                    onCta = { adding = true }
                )
            }
        }
        items(groups, key = { it.id }, contentType = { "groups" }) { group ->
            val count = members.count { it.groupId == group.id }
            LifeCard(onClick = { onGroup(group.id) }) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.groups_members) +
                        ": " + count + " · " + group.currency,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            CloudGroupsSection(
                selfName = selfName,
                onOpen = { selectedCloudGroupId = it },
                onMessage = onMessage,
                viewModel = cloudViewModel
            )
        }
    }

    if (adding) {
        AppAlertDialog(
            onDismissRequest = { if (!groupSaving) adding = false },
            title = { Text(stringResource(R.string.groups_add), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    LifeTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            groupError = null
                        },
                        label = stringResource(R.string.groups_name)
                    )
                    LifeErrorText(groupError)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !groupSaving,
                    onClick = {
                        if (name.isBlank()) {
                            groupError = enterNameMessage
                        } else {
                            val now = System.currentTimeMillis()
                            groupSaving = true
                            groupError = null
                            viewModel.saveGroup(
                                GroupEntity(
                                    id = "",
                                    name = name.trim(),
                                    createdAt = now,
                                    updatedAt = now
                                ),
                                selfName = selfName
                            ) { ok ->
                                groupSaving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    name = ""
                                    adding = false
                                } else {
                                    groupError = errorMessage
                                }
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = { adding = false },
                    enabled = !groupSaving,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
fun GroupDetailScreen(
    groupId: String,
    hideBalance: Boolean,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: AutomationViewModel = hiltViewModel()
) {
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val groupsLoaded by viewModel.groupsLoaded
        .collectAsStateWithLifecycle()
    val allMembers by viewModel.groupMembers.collectAsStateWithLifecycle()
    val allExpenses by viewModel.groupExpenses.collectAsStateWithLifecycle()
    val allShares by viewModel.groupShares.collectAsStateWithLifecycle()
    val allSettlements by viewModel.groupSettlements
        .collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val contacts by financeViewModel.contacts.collectAsStateWithLifecycle()

    val group = groups.firstOrNull { it.id == groupId }
    // Remembered so the balances remember below actually hits:
    // fresh filter results each recomposition defeated it.
    val members = remember(allMembers, groupId) {
        allMembers.filter { it.groupId == groupId }
    }
    val expenses = remember(allExpenses, groupId) {
        allExpenses.filter { it.groupId == groupId }
    }
    val settlements = remember(allSettlements, groupId) {
        allSettlements.filter { it.groupId == groupId }
    }
    val memberNamesById = remember(members) {
        members.associate { it.id to it.name }
    }
    val memberName = { id: String -> memberNamesById[id] ?: id }
    val balances = remember(members, expenses, allShares, settlements) {
        val sharesByExpense = allShares.groupBy { it.expenseId }
        GroupMath.balances(
            memberIds = members.map { it.id },
            expenses = expenses.map { expense ->
                GroupMath.ExpenseInput(
                    paidByMemberId = expense.paidByMemberId,
                    shares = sharesByExpense[expense.id].orEmpty()
                        .associate { it.memberId to it.amountMinor }
                )
            },
            settlements = settlements.map {
                GroupMath.SettlementInput(
                    it.fromMemberId, it.toMemberId, it.amountMinor
                )
            }
        )
    }
    val suggestions = remember(balances) { GroupMath.settleUp(balances) }

    var addingMember by remember { mutableStateOf(false) }
    var memberNameText by remember { mutableStateOf("") }
    var deleteMember by remember {
        mutableStateOf<com.hisabnest.app.data.local.GroupMemberEntity?>(null)
    }
    var addingExpense by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<GroupExpenseEntity?>(null) }
    var deleteExpense by remember { mutableStateOf<GroupExpenseEntity?>(null) }
    var settling by remember { mutableStateOf<GroupMath.Transfer?>(null) }
    var deleteSettlement by remember {
        mutableStateOf<com.hisabnest.app.data.local.GroupSettlementEntity?>(
            null
        )
    }
    var memberError by remember { mutableStateOf<String?>(null) }
    var memberSaving by remember { mutableStateOf(false) }
    val enterNameMessage = stringResource(R.string.enter_name_first)
    val deletedMessage = stringResource(R.string.deleted_message)
    var deleteGroup by remember { mutableStateOf(false) }
    val savedMessage = stringResource(R.string.automation_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val errorMessage = stringResource(R.string.automation_error)
    val youLabel = stringResource(R.string.groups_you)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = group?.name ?: stringResource(R.string.groups_title),
                onBack = onBack
            )
        }
        if (group == null && !groupsLoaded) {
            item {
                androidx.compose.material3.CircularProgressIndicator()
            }
        } else if (group == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Groups,
                    title = stringResource(R.string.groups_empty_title),
                    message = stringResource(R.string.groups_empty_message),
                    cta = stringResource(R.string.back),
                    onCta = onBack
                )
            }
        } else {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.groups_members),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.groups_add_member
                        ),
                        onClick = { addingMember = true }
                    )
                }
            }
            items(members, key = { it.id }, contentType = { "members" }) { member ->
                LifeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (member.isSelf) {
                                member.name + " (" + youLabel + ")"
                            } else {
                                member.name
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!member.isSelf) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = { deleteMember = member },
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(
                                    stringResource(R.string.delete),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            item {
                LifeCard {
                    Text(
                        text = stringResource(R.string.groups_balances),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    members.forEachIndexed { index, member ->
                        val balance = balances[member.id] ?: 0L
                        Text(
                            text = when {
                                balance > 0L -> stringResource(
                                    R.string.groups_balance_gets,
                                    member.name,
                                    Money(balance, group.currency)
                                        .display(hideBalance)
                                )
                                balance < 0L -> stringResource(
                                    R.string.groups_balance_owes,
                                    member.name,
                                    Money(abs(balance), group.currency)
                                        .display(hideBalance)
                                )
                                else -> stringResource(
                                    R.string.groups_balance_settled,
                                    member.name
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        if (index != members.lastIndex) RowDivider()
                    }
                    if (suggestions.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.groups_settle_suggestions
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        suggestions.forEachIndexed { index, transfer ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.groups_settle_line,
                                        memberName(transfer.fromMemberId),
                                        memberName(transfer.toMemberId),
                                        Money(
                                            transfer.amountMinor,
                                            group.currency
                                        ).display(hideBalance)
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                TextButton(
                                    onClick = { settling = transfer },
                                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                    contentPadding = Sizes.ButtonPadding
                                ) {
                                    Text(
                                        stringResource(R.string.groups_settle),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (index != suggestions.lastIndex) RowDivider()
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.groups_expenses),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.groups_add_expense
                        ),
                        onClick = { addingExpense = true }
                    )
                }
            }
            if (expenses.isEmpty()) {
                item {
                    LifeCard {
                        Text(
                            text = stringResource(R.string.no_items_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            items(expenses, key = { it.id }, contentType = { "expenses" }) { expense ->
                LifeCard(onClick = { editingExpense = expense }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = expense.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.groups_paid_by
                                ) + ": " + memberName(expense.paidByMemberId) +
                                    " · " + formatDateTime(expense.dateTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = Money(expense.amountMinor, expense.currency)
                                .display(hideBalance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { editingExpense = expense },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = { deleteExpense = expense },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.delete), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            if (settlements.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.groups_settlements),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(settlements, key = { it.id }, contentType = { "settlements" }) { row ->
                    LifeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(
                                    R.string.groups_settle_line,
                                    memberName(row.fromMemberId),
                                    memberName(row.toMemberId),
                                    Money(row.amountMinor, row.currency)
                                        .display(hideBalance)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = { deleteSettlement = row },
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(
                                    stringResource(R.string.delete),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { deleteGroup = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.delete)) }
            }
        }
    }

    if (addingMember && group != null) {
        AppAlertDialog(
            onDismissRequest = {
                if (!memberSaving) addingMember = false
            },
            title = { Text(stringResource(R.string.groups_add_member), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LifeTextField(
                        value = memberNameText,
                        onValueChange = {
                            memberNameText = it
                            memberError = null
                        },
                        label = stringResource(R.string.groups_member_name)
                    )
                    LifeErrorText(memberError)
                    if (contacts.isNotEmpty()) {
                        Text(
                            text = contacts.take(8).joinToString(", ") {
                                it.name
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !memberSaving,
                    onClick = {
                        if (memberNameText.isBlank()) {
                            memberError = enterNameMessage
                        } else {
                            val contact = contacts.firstOrNull {
                                it.name.equals(
                                    memberNameText.trim(),
                                    ignoreCase = true
                                )
                            }
                            memberSaving = true
                            memberError = null
                            viewModel.addGroupMember(
                                group.id, memberNameText.trim(),
                                contact?.id
                            ) { ok ->
                                memberSaving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    memberNameText = ""
                                    addingMember = false
                                } else {
                                    memberError = errorMessage
                                }
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = { addingMember = false },
                    enabled = !memberSaving,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    deleteMember?.let { member ->
        ConfirmDeleteDialog(
            message = member.name,
            onDismiss = { deleteMember = null },
            onConfirm = {
                viewModel.deleteGroupMember(member) { ok ->
                    deleteMember = null
                    onMessage(
                        if (ok) deletedMessage else errorMessage
                    )
                }
            }
        )
    }
    if ((addingExpense || editingExpense != null) && group != null) {
        GroupExpenseDialog(
            group = group,
            members = members,
            existing = editingExpense,
            existingShares = editingExpense?.let { expense ->
                allShares.filter { it.expenseId == expense.id }
                    .associate { it.memberId to it.amountMinor }
            } ?: emptyMap(),
            wallets = wallets.map { it.wallet.name to it.wallet.id },
            onDismiss = {
                addingExpense = false
                editingExpense = null
            },
            onSave = { expense, shares, link, walletId, done ->
                viewModel.saveGroupExpense(
                    expense, shares, link, walletId, null
                ) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        addingExpense = false
                        editingExpense = null
                    }
                }
            }
        )
    }
    deleteExpense?.let { expense ->
        ConfirmDeleteDialog(
            message = expense.title,
            onDismiss = { deleteExpense = null },
            onConfirm = {
                viewModel.deleteGroupExpense(expense) { ok ->
                    deleteExpense = null
                    onMessage(
                        if (ok) deletedMessage else errorMessage
                    )
                }
            }
        )
    }
    settling?.let { transfer ->
        if (group != null) {
            SettleDialog(
                hideBalance = hideBalance,
                transfer = transfer,
                memberName = memberName,
                currency = group.currency,
                wallets = wallets.map { it.wallet.name to it.wallet.id },
                onDismiss = { settling = null },
                onSave = { amount, walletId, done ->
                    viewModel.settleGroup(
                        group.id,
                        transfer.fromMemberId,
                        transfer.toMemberId,
                        amount,
                        group.currency,
                        walletId
                    ) { ok ->
                        done(ok)
                        if (ok) {
                            onMessage(savedMessage)
                            settling = null
                        }
                    }
                }
            )
        }
    }
    deleteSettlement?.let { row ->
        ConfirmDeleteDialog(
            message = stringResource(
                R.string.groups_settle_line,
                memberName(row.fromMemberId),
                memberName(row.toMemberId),
                Money(row.amountMinor, row.currency)
                    .display(hideBalance)
            ),
            onDismiss = { deleteSettlement = null },
            onConfirm = {
                viewModel.deleteGroupSettlement(row) { ok ->
                    deleteSettlement = null
                    onMessage(
                        if (ok) deletedMessage else errorMessage
                    )
                }
            }
        )
    }
    if (deleteGroup && group != null) {
        ConfirmDeleteDialog(
            message = stringResource(R.string.groups_delete_confirm),
            onDismiss = { deleteGroup = false },
            onConfirm = {
                viewModel.deleteGroup(group) { ok ->
                    deleteGroup = false
                    if (ok) {
                        onMessage(deletedMessage)
                        onBack()
                    } else {
                        onMessage(errorMessage)
                    }
                }
            }
        )
    }
}

@Composable
private fun GroupExpenseDialog(
    group: GroupEntity,
    members: List<com.hisabnest.app.data.local.GroupMemberEntity>,
    existing: GroupExpenseEntity?,
    existingShares: Map<String, Long>,
    wallets: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (GroupExpenseEntity, Map<String, Long>, Boolean, String?, (Boolean) -> Unit) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember {
        mutableStateOf(
            existing?.let { minorToInput(it.amountMinor, it.currency) } ?: ""
        )
    }
    var paidById by remember {
        mutableStateOf(
            existing?.paidByMemberId
                ?: members.firstOrNull { it.isSelf }?.id
                ?: members.firstOrNull()?.id
        )
    }
    var custom by remember {
        mutableStateOf(existing?.splitMode == "CUSTOM")
    }
    var shareTexts by remember {
        mutableStateOf(
            members.associate { member ->
                member.id to (existingShares[member.id]?.let {
                    minorToInput(it, group.currency)
                } ?: "")
            }
        )
    }
    var linkRecord by remember { mutableStateOf(false) }
    var walletId by remember { mutableStateOf(wallets.firstOrNull()?.second) }
    var picker by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val sharesError = stringResource(R.string.groups_shares_must_match)
    val errorMessage = stringResource(R.string.automation_error)
    val noneLabel = stringResource(R.string.rules_none)

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets status/nav/IME insets reach the window
            // (default true reported zero insets, so the
            // keyboard covered the dialog bottom).
            decorFitsSystemWindows = false
        )
    ) {
        val imeBottom = dialogImeBottomPadding()
        // Inset-padded area above the keyboard; the form is
        // capped to the height left in it, so the fields
        // scroll and Cancel/Save stay pinned above the IME
        // instead of being covered by it (2026-12-22).
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    start = 16.dp, end = 16.dp,
                    top = 16.dp,
                    bottom = 28.dp + imeBottom
                ),
            contentAlignment =
                androidx.compose.ui.Alignment.Center
        ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(
                    max = minOf(
                        adaptiveDialogMaxHeight(),
                        maxHeight
                    )
                ),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScrollWithCue(showScrollbar = false)
                    .padding(
                        start = 16.dp, end = 16.dp,
                        top = 16.dp, bottom = 4.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.groups_add_expense),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifeTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = stringResource(R.string.groups_expense_title)
                )
                LifeTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.amount),
                    decimal = true
                )
                LifePickerRow(
                    label = stringResource(R.string.groups_paid_by),
                    value = members.firstOrNull { it.id == paidById }?.name
                        ?: noneLabel,
                    onClick = { picker = "paidBy" }
                )
                LifeSwitchRow(
                    title = stringResource(R.string.groups_split_custom),
                    description = stringResource(
                        R.string.groups_split_equal
                    ),
                    checked = custom,
                    onCheckedChange = { custom = it }
                )
                if (custom) {
                    members.forEach { member ->
                        LifeTextField(
                            value = shareTexts[member.id] ?: "",
                            onValueChange = { value ->
                                shareTexts = shareTexts + (member.id to value)
                            },
                            label = stringResource(
                                R.string.groups_share_for, member.name
                            ),
                            decimal = true
                        )
                    }
                }
                LifeSwitchRow(
                    title = stringResource(R.string.groups_link_record),
                    description = stringResource(
                        R.string.groups_link_record_desc
                    ),
                    checked = linkRecord,
                    onCheckedChange = { linkRecord = it }
                )
                if (linkRecord) {
                    LifePickerRow(
                        label = stringResource(R.string.wallet),
                        value = wallets.firstOrNull { it.second == walletId }
                            ?.first ?: noneLabel,
                        onClick = { picker = "wallet" }
                    )
                }
                LifeErrorText(error)

            }
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Button(
                    enabled = !saving,
                    onClick = {
                        val amount = parseAmountMinor(
                            amountText, group.currency
                        )
                        val payer = paidById
                        if (title.isBlank() || amount == null ||
                            payer == null
                        ) {
                            error = errorMessage
                            return@Button
                        }
                        val shares = if (custom) {
                            members.associate { member ->
                                member.id to (
                                    parseAmountMinor(
                                        shareTexts[member.id] ?: "",
                                        group.currency
                                    ) ?: 0L
                                    )
                            }
                        } else {
                            GroupMath.equalShares(
                                amount, members.map { it.id }
                            )
                        }
                        if (!GroupMath.customSharesValid(amount, shares)) {
                            error = sharesError
                            return@Button
                        }
                        val now = System.currentTimeMillis()
                        saving = true
                        error = null
                        onSave(
                            (existing ?: GroupExpenseEntity(
                                id = "",
                                groupId = group.id,
                                title = title.trim(),
                                amountMinor = amount,
                                currency = group.currency,
                                paidByMemberId = payer,
                                dateTime = now,
                                createdAt = now,
                                updatedAt = now
                            )).copy(
                                title = title.trim(),
                                amountMinor = amount,
                                paidByMemberId = payer,
                                splitMode = if (custom) {
                                    "CUSTOM"
                                } else {
                                    "EQUAL"
                                }
                            ),
                            shares,
                            linkRecord,
                            walletId
                        ) { ok ->
                            saving = false
                            if (!ok) error = errorMessage
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            }
        }
        }
    }
    when (picker) {
        "paidBy" -> PickerDialog(
            title = stringResource(R.string.groups_paid_by),
            items = members,
            itemLabel = { it.name },
            onDismiss = { picker = null },
            onPick = {
                paidById = it.id
                picker = null
            }
        )
        "wallet" -> PickerDialog(
            title = stringResource(R.string.wallet),
            items = wallets,
            itemLabel = { it.first },
            onDismiss = { picker = null },
            onPick = {
                walletId = it.second
                picker = null
            }
        )
    }
}

@Composable
private fun SettleDialog(
    hideBalance: Boolean,
    transfer: GroupMath.Transfer,
    memberName: (String) -> String,
    currency: String,
    wallets: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (Long, String?, (Boolean) -> Unit) -> Unit
) {
    var amountText by remember {
        mutableStateOf(minorToInput(transfer.amountMinor, currency))
    }
    var walletId by remember { mutableStateOf<String?>(null) }
    var showWalletPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val errorMessage = stringResource(R.string.automation_error)
    val noRecordLabel = stringResource(R.string.groups_settle_no_record)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.groups_settle), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.groups_settle_line,
                        memberName(transfer.fromMemberId),
                        memberName(transfer.toMemberId),
                        Money(transfer.amountMinor, currency).display(hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifeTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.amount),
                    decimal = true
                )
                LifePickerRow(
                    label = stringResource(R.string.groups_settle_wallet),
                    value = wallets.firstOrNull { it.second == walletId }
                        ?.first ?: noRecordLabel,
                    onClick = { showWalletPicker = true }
                )
                LifeErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val amount = parseAmountMinor(amountText, currency)
                    if (amount == null) {
                        error = errorMessage
                    } else {
                        saving = true
                        error = null
                        onSave(amount, walletId) { ok ->
                            saving = false
                            if (!ok) error = errorMessage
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
            title = stringResource(R.string.groups_settle_wallet),
            items = listOf(noRecordLabel to "") + wallets,
            itemLabel = { it.first },
            onDismiss = { showWalletPicker = false },
            onPick = { picked ->
                walletId = picked.second.ifBlank { null }
                showWalletPicker = false
            }
        )
    }
}

// ------------------------------------------------------------ cloud groups

/**
 * Cloud groups state (Firestore, see CloudGroupRepository). The
 * session is re-read on [refresh] so signing in from
 * Settings > Account and coming back picks the account up.
 * Groups and the open group's expenses are live snapshot flows;
 * Refresh restarts them (also the offline-error retry).
 */
@HiltViewModel
class CloudGroupsViewModel @Inject constructor(
    private val repository: CloudGroupRepository
) : ViewModel() {

    private val _session = MutableStateFlow(repository.session())
    val session: StateFlow<CloudGroupSession> = _session.asStateFlow()

    private val _groups = MutableStateFlow<List<CloudGroup>>(emptyList())
    val groups: StateFlow<List<CloudGroup>> = _groups.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _errorKind = MutableStateFlow<CloudGroupError?>(null)
    val errorKind: StateFlow<CloudGroupError?> = _errorKind.asStateFlow()

    private val _detailGroup = MutableStateFlow<CloudGroup?>(null)
    val detailGroup: StateFlow<CloudGroup?> = _detailGroup.asStateFlow()

    private val _detailExpenses =
        MutableStateFlow<List<CloudGroupExpense>>(emptyList())
    val detailExpenses: StateFlow<List<CloudGroupExpense>> =
        _detailExpenses.asStateFlow()

    private val _detailLoading = MutableStateFlow(false)
    val detailLoading: StateFlow<Boolean> = _detailLoading.asStateFlow()

    private var groupsJob: Job? = null
    private var expensesJob: Job? = null
    private var openGroupId: String? = null

    fun refresh() {
        _session.value = repository.session()
        _errorKind.value = null
        groupsJob?.cancel()
        if (_session.value.status != CloudGroupStatus.SIGNED_IN) {
            _groups.value = emptyList()
            _loading.value = false
            return
        }
        _loading.value = true
        groupsJob = viewModelScope.launch {
            repository.myGroups()
                .catch { error ->
                    _loading.value = false
                    _errorKind.value = kindOf(error)
                }
                .collect { groups ->
                    _loading.value = false
                    _groups.value = groups
                    // Keep an open detail's member list live too.
                    val openId = openGroupId
                    if (openId != null) {
                        groups.firstOrNull { it.id == openId }
                            ?.let { _detailGroup.value = it }
                    }
                }
        }
        openGroupId?.let { openGroup(it) }
    }

    fun openGroup(groupId: String) {
        openGroupId = groupId
        _session.value = repository.session()
        _detailGroup.value =
            _groups.value.firstOrNull { it.id == groupId }
        _detailExpenses.value = emptyList()
        expensesJob?.cancel()
        if (_session.value.status != CloudGroupStatus.SIGNED_IN) return
        _detailLoading.value = true
        viewModelScope.launch {
            runCatching { repository.group(groupId) }
                .onSuccess { _detailGroup.value = it }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _errorKind.value = kindOf(error)
                }
        }
        expensesJob = viewModelScope.launch {
            repository.expenses(groupId)
                .catch { error ->
                    _detailLoading.value = false
                    _errorKind.value = kindOf(error)
                }
                .collect { expenses ->
                    _detailLoading.value = false
                    _detailExpenses.value = expenses
                }
        }
    }

    fun createGroup(
        name: String,
        selfName: String,
        onDone: (CloudGroup?) -> Unit
    ) {
        if (_busy.value) return
        _busy.value = true
        _errorKind.value = null
        viewModelScope.launch {
            runCatching { repository.createGroup(name, selfName) }
                .onSuccess { group ->
                    _busy.value = false
                    onDone(group)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _busy.value = false
                    _errorKind.value = kindOf(error)
                    onDone(null)
                }
        }
    }

    fun joinGroup(
        code: String,
        selfName: String,
        onDone: (CloudGroup?, Boolean) -> Unit
    ) {
        if (_busy.value) return
        _busy.value = true
        _errorKind.value = null
        viewModelScope.launch {
            runCatching { repository.joinByCode(code, selfName) }
                .onSuccess { (group, alreadyMember) ->
                    _busy.value = false
                    onDone(group, alreadyMember)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _busy.value = false
                    _errorKind.value = kindOf(error)
                    onDone(null, false)
                }
        }
    }

    fun addExpense(
        groupId: String,
        title: String,
        amountMinor: Long,
        currency: String,
        splitMemberUids: List<String>,
        selfName: String,
        onDone: (Boolean) -> Unit
    ) {
        if (_busy.value) return
        _busy.value = true
        _errorKind.value = null
        viewModelScope.launch {
            runCatching {
                repository.addExpense(
                    groupId, title, amountMinor, currency,
                    splitMemberUids, selfName
                )
            }.onSuccess {
                _busy.value = false
                onDone(true)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _busy.value = false
                _errorKind.value = kindOf(error)
                onDone(false)
            }
        }
    }

    fun deleteExpense(
        groupId: String,
        expenseId: String,
        onDone: (Boolean) -> Unit
    ) {
        if (_busy.value) return
        _busy.value = true
        _errorKind.value = null
        viewModelScope.launch {
            runCatching { repository.deleteExpense(groupId, expenseId) }
                .onSuccess {
                    _busy.value = false
                    onDone(true)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _busy.value = false
                    _errorKind.value = kindOf(error)
                    onDone(false)
                }
        }
    }

    private fun kindOf(error: Throwable): CloudGroupError =
        (error as? CloudGroupException)?.kind ?: CloudGroupError.UNKNOWN
}

@Composable
private fun cloudErrorText(kind: CloudGroupError?): String? = when (kind) {
    null -> null
    CloudGroupError.NOT_CONFIGURED ->
        stringResource(R.string.cloud_not_configured)
    CloudGroupError.NOT_SIGNED_IN ->
        stringResource(R.string.cloud_signed_out)
    CloudGroupError.INVALID_INPUT ->
        stringResource(R.string.cloud_invalid_code)
    CloudGroupError.CODE_NOT_FOUND ->
        stringResource(R.string.cloud_code_not_found)
    CloudGroupError.PERMISSION_DENIED ->
        stringResource(R.string.cloud_permission_denied)
    CloudGroupError.OFFLINE -> stringResource(R.string.cloud_offline)
    CloudGroupError.INVALID_DETAILS ->
        stringResource(R.string.cloud_error)
    CloudGroupError.UNKNOWN -> stringResource(R.string.cloud_error)
}

@Composable
private fun CloudGroupsSection(
    selfName: String,
    onOpen: (String) -> Unit,
    onMessage: (String) -> Unit,
    viewModel: CloudGroupsViewModel
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val errorKind by viewModel.errorKind.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val createdMessage = stringResource(R.string.cloud_created)
    val joinedMessage = stringResource(R.string.cloud_joined)
    val alreadyMessage = stringResource(R.string.cloud_already_member)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.cloud_groups_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (session.status == CloudGroupStatus.SIGNED_IN) {
                TextButton(
                    onClick = { viewModel.refresh() },
                    enabled = !loading,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cloud_refresh)) }
            }
        }
        Text(
            text = stringResource(R.string.cloud_groups_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when (session.status) {
            CloudGroupStatus.NOT_CONFIGURED -> LifeCard {
                Text(
                    text = stringResource(R.string.cloud_not_configured),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CloudGroupStatus.SIGNED_OUT -> LifeCard {
                Text(
                    text = stringResource(R.string.cloud_signed_out),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CloudGroupStatus.SIGNED_IN -> {
                LifeErrorText(cloudErrorText(errorKind))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { creating = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.cloud_create), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = { joining = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.cloud_join), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (loading && groups.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.cloud_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                } else if (groups.isEmpty() && errorKind == null) {
                    LifeCard {
                        Text(
                            text = stringResource(R.string.cloud_no_groups),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
                groups.forEach { group ->
                    LifeCard(onClick = { onOpen(group.id) }) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.cloud_members_count,
                                group.memberUids.size
                            ) + " · " + stringResource(
                                R.string.cloud_invite_code
                            ) + ": " + group.inviteCodeDisplay,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        AppAlertDialog(
            onDismissRequest = { if (!busy) creating = false },
            title = { Text(stringResource(R.string.cloud_create), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    LifeTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.groups_name)
                    )
                    LifeErrorText(cloudErrorText(errorKind))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && name.isNotBlank(),
                    onClick = {
                        viewModel.createGroup(name, selfName) { group ->
                            if (group != null) {
                                creating = false
                                name = ""
                                onMessage(createdMessage)
                                onOpen(group.id)
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = { creating = false },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
    if (joining) {
        AppAlertDialog(
            onDismissRequest = { if (!busy) joining = false },
            title = { Text(stringResource(R.string.cloud_join_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    LifeTextField(
                        value = code,
                        onValueChange = { code = it.uppercase() },
                        label = stringResource(
                            R.string.cloud_invite_code_hint
                        )
                    )
                    LifeErrorText(cloudErrorText(errorKind))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && code.isNotBlank(),
                    onClick = {
                        viewModel.joinGroup(code, selfName) {
                                group, alreadyMember ->
                            if (group != null) {
                                joining = false
                                code = ""
                                onMessage(
                                    if (alreadyMember) {
                                        alreadyMessage
                                    } else {
                                        joinedMessage
                                    }
                                )
                                onOpen(group.id)
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cloud_join), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = { joining = false },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
}

@Composable
private fun CloudGroupDetail(
    groupId: String,
    hideBalance: Boolean,
    selfName: String,
    mainCurrency: String,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: CloudGroupsViewModel
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val group by viewModel.detailGroup.collectAsStateWithLifecycle()
    val expenses by viewModel.detailExpenses.collectAsStateWithLifecycle()
    val loading by viewModel.detailLoading.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val errorKind by viewModel.errorKind.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var addingExpense by remember { mutableStateOf(false) }
    var deleteExpense by remember {
        mutableStateOf<CloudGroupExpense?>(null)
    }
    val addedMessage = stringResource(R.string.cloud_expense_added)
    val deletedMessage = stringResource(R.string.cloud_expense_deleted)
    val shareText = group?.let {
        stringResource(
            R.string.cloud_share_text, it.name, it.inviteCodeDisplay
        )
    }

    LaunchedEffect(groupId) { viewModel.openGroup(groupId) }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = group?.name
                    ?: stringResource(R.string.cloud_groups_title),
                onBack = onBack
            )
        }
        item { Column { LifeErrorText(cloudErrorText(errorKind)) } }
        val current = group
        if (current == null) {
            item {
                if (loading) {
                    CircularProgressIndicator()
                } else {
                    LifeCard {
                        Text(
                            text = stringResource(
                                R.string.cloud_code_not_found
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { viewModel.refresh() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.cloud_refresh)) }
                    }
                }
            }
        } else {
            item {
                LifeCard {
                    Text(
                        text = stringResource(R.string.cloud_invite_code) +
                            ": " + current.inviteCodeDisplay,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.cloud_invite_anyone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val text = shareText ?: return@Button
                                runCatching {
                                    val intent = Intent(Intent.ACTION_SEND)
                                        .setType("text/plain")
                                        .putExtra(Intent.EXTRA_TEXT, text)
                                    context.startActivity(
                                        Intent.createChooser(intent, null)
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.cloud_share), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = { viewModel.refresh() },
                            enabled = !loading,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.cloud_refresh), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.groups_members),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(current.memberUids, key = { it }, contentType = { "current_memberUids" }) { uid ->
                LifeCard {
                    Text(
                        text = current.memberName(uid) + when {
                            uid == session.uid -> " (" +
                                stringResource(R.string.groups_you) + ")"
                            uid == current.ownerUid -> " (" +
                                stringResource(R.string.cloud_owner) + ")"
                            else -> ""
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            item {
                CloudBalancesCard(
                    group = current,
                    expenses = expenses,
                    hideBalance = hideBalance
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.groups_expenses),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.groups_add_expense
                        ),
                        onClick = { addingExpense = true }
                    )
                }
            }
            if (loading && expenses.isEmpty()) {
                item { CircularProgressIndicator() }
            } else if (expenses.isEmpty()) {
                item {
                    LifeCard {
                        Text(
                            text = stringResource(R.string.no_items_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            items(expenses, key = { it.id }, contentType = { "expenses" }) { expense ->
                LifeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = expense.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.groups_paid_by
                                ) + ": " + expense.paidByName.ifBlank {
                                    current.memberName(expense.paidByUid)
                                } + " · " +
                                    formatDateTime(expense.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.cloud_split_count,
                                    expense.splitMemberUids.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = Money(
                                expense.amountMinor, expense.currency
                            ).display(hideBalance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Only the payer can delete (rules enforce this
                    // too); other members see no delete button.
                    if (expense.paidByUid == session.uid) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { deleteExpense = expense },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
        }
    }

    if (addingExpense && group != null) {
        CloudExpenseDialog(
            group = group!!,
            currency = mainCurrency,
            busy = busy,
            errorKind = errorKind,
            onDismiss = { addingExpense = false },
            onSave = { title, amountMinor, splitUids ->
                viewModel.addExpense(
                    groupId = groupId,
                    title = title,
                    amountMinor = amountMinor,
                    currency = mainCurrency,
                    splitMemberUids = splitUids,
                    selfName = selfName
                ) { ok ->
                    if (ok) {
                        addingExpense = false
                        onMessage(addedMessage)
                    }
                }
            }
        )
    }
    deleteExpense?.let { expense ->
        ConfirmDeleteDialog(
            message = stringResource(
                R.string.cloud_delete_own_expense
            ) + "\n" + expense.title,
            onDismiss = { deleteExpense = null },
            onConfirm = {
                viewModel.deleteExpense(groupId, expense.id) { ok ->
                    deleteExpense = null
                    if (ok) onMessage(deletedMessage)
                }
            }
        )
    }
}

/** Equal-split balances per currency, reusing the local GroupMath. */
@Composable
private fun CloudBalancesCard(
    group: CloudGroup,
    expenses: List<CloudGroupExpense>,
    hideBalance: Boolean
) {
    LifeCard {
        Text(
            text = stringResource(R.string.groups_balances),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        if (expenses.isEmpty()) {
            Text(
                text = stringResource(R.string.no_items_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val balancesByCurrency = remember(group, expenses) {
            expenses.groupBy { it.currency }
                .mapValues { (_, currencyExpenses) ->
                    val balances = GroupMath.balances(
                        memberIds = group.memberUids,
                        expenses = currencyExpenses.map { expense ->
                            GroupMath.ExpenseInput(
                                paidByMemberId = expense.paidByUid,
                                shares = GroupMath.equalShares(
                                    expense.amountMinor,
                                    expense.splitMemberUids
                                )
                            )
                        }
                    )
                    balances to GroupMath.settleUp(balances)
                }
        }
        balancesByCurrency.forEach { (currency, balancePair) ->
            val (balances, suggestions) = balancePair
            group.memberUids.forEachIndexed { index, uid ->
                val balance = balances[uid] ?: 0L
                Text(
                    text = when {
                        balance > 0L -> stringResource(
                            R.string.groups_balance_gets,
                            group.memberName(uid),
                            Money(balance, currency).display(hideBalance)
                        )
                        balance < 0L -> stringResource(
                            R.string.groups_balance_owes,
                            group.memberName(uid),
                            Money(abs(balance), currency)
                                .display(hideBalance)
                        )
                        else -> stringResource(
                            R.string.groups_balance_settled,
                            group.memberName(uid)
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                if (index != group.memberUids.lastIndex) RowDivider()
            }
            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.groups_settle_suggestions
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                suggestions.forEach { transfer ->
                    Text(
                        text = stringResource(
                            R.string.groups_settle_line,
                            group.memberName(transfer.fromMemberId),
                            group.memberName(transfer.toMemberId),
                            Money(transfer.amountMinor, currency)
                                .display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudExpenseDialog(
    group: CloudGroup,
    currency: String,
    busy: Boolean,
    errorKind: CloudGroupError?,
    onDismiss: () -> Unit,
    onSave: (String, Long, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selected by remember(group.id) {
        mutableStateOf(group.memberUids.toSet())
    }
    var localError by remember { mutableStateOf<String?>(null) }
    val errorMessage = stringResource(R.string.automation_error)

    AppAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.groups_add_expense), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            // AppAlertDialog scrolls its text area; no own
            // scroll here (nested scrollable = infinite-height
            // crash).
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LifeTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        localError = null
                    },
                    label = stringResource(R.string.groups_expense_title)
                )
                LifeTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        localError = null
                    },
                    label = stringResource(R.string.amount) +
                        " (" + currency + ")",
                    decimal = true
                )
                Text(
                    text = stringResource(R.string.cloud_split_members) +
                        " · " + stringResource(R.string.groups_split_equal),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                group.memberUids.forEach { uid ->
                    LifeSwitchRow(
                        title = group.memberName(uid),
                        checked = uid in selected,
                        onCheckedChange = { checked ->
                            selected = if (checked) {
                                selected + uid
                            } else {
                                selected - uid
                            }
                            localError = null
                        }
                    )
                }
                LifeErrorText(localError ?: cloudErrorText(errorKind))
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val amount = parseAmountMinor(amountText, currency)
                    if (title.isBlank() || amount == null ||
                        amount <= 0L || selected.isEmpty()
                    ) {
                        localError = errorMessage
                    } else {
                        onSave(
                            title.trim(), amount,
                            group.memberUids.filter { it in selected }
                        )
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
