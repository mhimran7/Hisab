package com.hisabnest.app.ui.goals

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.dividerColor

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.GoalEntity
import com.hisabnest.app.data.local.GoalWithSaved
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.repo.GoalDeleteMode
import com.hisabnest.app.domain.GoalMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.IconPickerRow
import com.hisabnest.app.ui.common.PickerDialog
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
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.iconForKey
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.common.rememberNowOnResume
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import kotlin.random.Random
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.common.AppAlertDialog

private val goalPresets = listOf(
    Triple("Emergency fund", "savings", R.string.goal_preset_emergency),
    Triple("Hajj / Umrah", "flight", R.string.goal_preset_hajj),
    Triple("Laptop", "laptop", R.string.goal_preset_laptop),
    Triple("Wedding", "gift", R.string.goal_preset_wedding),
    Triple("Education", "school", R.string.goal_preset_education),
    Triple("Travel", "flight", R.string.goal_preset_travel),
    Triple("Car", "car", R.string.goal_preset_car),
    Triple("Home", "home", R.string.goal_preset_home)
)

@Composable
fun milestoneLabelRes(milestone: Int): Int = when (milestone) {
    100 -> R.string.goal_milestone_achieved
    75 -> R.string.goal_milestone_final
    50 -> R.string.goal_milestone_halfway
    25 -> R.string.goal_milestone_started
    else -> R.string.goal_milestone_none
}

@Composable
fun GoalsScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: (() -> Unit)? = null,
    onGoalDetail: (String) -> Unit,
    onAddGoal: (String?, String?) -> Unit,
    onVault: () -> Unit,
    onMessage: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val goals by financeViewModel.goals.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val vaultEntries by financeViewModel.vaultEntries.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("ALL") }
    var showDistribute by rememberSaveable { mutableStateOf(false) }
    val insufficientMessage = stringResource(R.string.insufficient_balance)
    val distributedMessage = stringResource(R.string.savings_distributed)
    val loaded = rememberLoadedGrace(goals.isNotEmpty())

    val visible = remember(goals, filter) {
        goals.filter { item ->
            when (filter) {
                "PROGRESS" -> item.savedMinor < item.goal.targetMinor
                "ACHIEVED" -> item.savedMinor >= item.goal.targetMinor
                else -> true
            }
        }
    }
    val currency = goals.firstOrNull()?.goal?.currency ?: "BDT"
    val combinedTarget = remember(goals, currency) {
        goals.filter { it.goal.currency == currency }
            .sumOf { it.goal.targetMinor }
    }
    val combinedSaved = remember(goals, currency) {
        goals.filter { it.goal.currency == currency }
            .sumOf { it.savedMinor }
    }
    val vaultCurrency = vaultEntries.firstOrNull()?.currency ?: currency
    val vaultBalance = remember(vaultEntries, vaultCurrency) {
        vaultEntries
            .filter { it.currency == vaultCurrency }
            .sumOf {
                if (it.direction == "DEPOSIT") it.amountMinor
                else -it.amountMinor
            }
    }

    // Preset tiles: 2 across on phones, more on tablet/landscape.
    val presetColumns = when {
        LocalConfiguration.current.screenWidthDp >= 840 -> 4
        LocalConfiguration.current.screenWidthDp >= 600 -> 3
        else -> 2
    }
    val presetRows = remember(presetColumns) {
        goalPresets.chunked(presetColumns)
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
                title = stringResource(R.string.goals_title),
                onBack = onBack,
                actionIcon = {
                    Surface(
                        modifier = Modifier.size(Sizes.IconButtonSize),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
                        IconButton(onClick = { onAddGoal(null, null) }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.add_goal),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressClickable(onClick = onVault),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Savings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.savings_vault),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.vault_caption),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Money(vaultBalance, vaultCurrency).display(hideBalance),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (goals.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.goals_combined),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.goal_saved_of,
                                Money(combinedSaved, currency).display(hideBalance),
                                Money(combinedTarget, currency).display(hideBalance)
                            ),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(10.dp))
                        ThinProgressBar(
                            percent = GoalMath.progressPercent(
                                combinedSaved, combinedTarget
                            ),
                            color = HisabColors.Primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.goal_remaining,
                                Money(
                                    GoalMath.remainingMinor(
                                        combinedSaved, combinedTarget
                                    ),
                                    currency
                                ).display(hideBalance)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showDistribute = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(stringResource(R.string.distribute_savings))
                        }
                    }
                }
            }
            item {
                FilterChipRow(
                    options = listOf(
                        "ALL" to stringResource(R.string.all),
                        "PROGRESS" to stringResource(R.string.goals_in_progress),
                        "ACHIEVED" to stringResource(R.string.goals_achieved)
                    ),
                    selectedKey = filter,
                    onSelect = { filter = it }
                )
            }
        }
        if (visible.isEmpty() && goals.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (visible.isEmpty() && goals.isNotEmpty()) {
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
                    icon = Icons.Filled.EmojiEvents,
                    title = stringResource(R.string.no_goals_title),
                    message = stringResource(R.string.no_goals_message),
                    cta = stringResource(R.string.add_goal),
                    onCta = { onAddGoal(null, null) }
                )
            }
            item {
                SectionHeader(title = stringResource(R.string.goal_presets_title))
            }
            items(presetRows, key = { it.first().first }, contentType = { "goalPresetRow" }) { rowPresets ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowPresets.forEach { (name, icon, labelRes) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Sizes.ButtonHeight)
                                .clickable { onAddGoal(name, icon) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = Sizes.ButtonHeight)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconForKey(icon),
                                    contentDescription = null,
                                    tint = HisabColors.Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    repeat(presetColumns - rowPresets.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            items(visible, key = { it.goal.id }, contentType = { "visible" }) { item ->
                GoalCard(
                    item = item,
                    hideBalance = hideBalance,
                    onClick = { onGoalDetail(item.goal.id) }
                )
            }
        }
    }

    if (showDistribute) {
        DistributeDialog(
            goals = goals,
            wallets = wallets.filter { !it.wallet.hidden },
            hideBalance = hideBalance,
            onDismiss = { showDistribute = false },
            onConfirm = { walletId, totalMinor, goalIds ->
                showDistribute = false
                financeViewModel.distributeSavings(walletId, totalMinor, goalIds) { ok ->
                    onMessage(if (ok) distributedMessage else insufficientMessage)
                }
            }
        )
    }
}

@Composable
fun GoalCard(item: GoalWithSaved, hideBalance: Boolean, onClick: () -> Unit) {
    val goal = item.goal
    val percent = GoalMath.progressPercent(item.savedMinor, goal.targetMinor)
    val milestone = GoalMath.milestone(item.savedMinor, goal.targetMinor)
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
                        .background(parseColorHex(goal.colorHex).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconForKey(goal.icon),
                        contentDescription = null,
                        tint = parseColorHex(goal.colorHex),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.goal_saved_of,
                            Money(item.savedMinor, goal.currency).display(hideBalance),
                            Money(goal.targetMinor, goal.currency).display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusChip(
                    text = "${percent.toInt()}%",
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(12.dp))
            ThinProgressBar(
                percent = percent,
                color = parseColorHex(goal.colorHex)
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(milestoneLabelRes(milestone)),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (goal.targetDate != null) {
                    Text(
                        text = formatDate(goal.targetDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DistributeDialog(
    goals: List<GoalWithSaved>,
    wallets: List<WalletWithBalance>,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, List<String>) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var walletId by rememberSaveable {
        mutableStateOf(wallets.firstOrNull()?.wallet?.id)
    }
    var selectedIds by remember {
        mutableStateOf(goals.map { it.goal.id }.toSet())
    }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    LaunchedEffect(wallets) {
        if (walletId == null) walletId = wallets.firstOrNull()?.wallet?.id
    }
    val wallet = wallets.firstOrNull { it.wallet.id == walletId }
    val currency = wallet?.wallet?.currency ?: "BDT"
    val amountMinor = parseAmountMinor(amountText, currency)
    val eligibleGoals = remember(goals, currency) {
        goals.filter { it.goal.currency == currency }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.distribute_savings)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.distribute_message),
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
                    value = wallet?.wallet?.name
                        ?: stringResource(R.string.choose_wallet),
                    onClick = { showWalletPicker = true }
                )
                eligibleGoals.forEachIndexed { index, item ->
                    SwitchRow(
                        title = item.goal.name,
                        checked = item.goal.id in selectedIds,
                        onCheckedChange = { checked ->
                            selectedIds = if (checked) {
                                selectedIds + item.goal.id
                            } else {
                                selectedIds - item.goal.id
                            }
                        }
                    )
                    if (index != eligibleGoals.lastIndex) RowDivider()
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosenWallet = walletId
                    if (chosenWallet != null && amountMinor != null &&
                        !submitting
                    ) {
                        submitting = true
                        onConfirm(
                            chosenWallet,
                            amountMinor,
                            eligibleGoals.map { it.goal.id }
                                .filter { it in selectedIds }
                        )
                    }
                },
                enabled = walletId != null && amountMinor != null &&
                    !submitting &&
                    eligibleGoals.any { it.goal.id in selectedIds },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.distribute_savings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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
            onPick = { picked ->
                walletId = picked.wallet.id
                showWalletPicker = false
            }
        )
    }
}


@Composable
fun GoalDetailScreen(
    financeViewModel: FinanceViewModel,
    goalId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    onMessage: (String) -> Unit
) {
    val goals by financeViewModel.goals.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val txFlow = remember(goalId) { financeViewModel.goalTransactions(goalId) }
    val txs by txFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val item = goals.firstOrNull { it.goal.id == goalId }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showWithdraw by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var showConfetti by rememberSaveable { mutableStateOf(false) }
    val insufficientMessage = stringResource(R.string.insufficient_balance)
    val fundsAddedMessage = stringResource(R.string.goal_funds_added)
    val fundsWithdrawnMessage = stringResource(R.string.goal_funds_withdrawn)
    val failedMessage = stringResource(R.string.action_failed)
    val now = rememberNowOnResume()
    val loaded = rememberLoadedGrace(item != null)
    var deleting by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithCue()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(
                title = item?.goal?.name ?: stringResource(R.string.goals_title),
                onBack = onBack
            )
            if (item == null) {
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
            val goal = item.goal
            val percent = GoalMath.progressPercent(item.savedMinor, goal.targetMinor)
            val milestone = GoalMath.milestone(item.savedMinor, goal.targetMinor)
            val neededMonth = GoalMath.neededPerMonthMinor(
                item.savedMinor, goal.targetMinor, goal.targetDate, now
            )
            val neededDay = GoalMath.neededPerDayMinor(
                item.savedMinor, goal.targetMinor, goal.targetDate, now
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    parseColorHex(goal.colorHex).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForKey(goal.icon),
                                contentDescription = null,
                                tint = parseColorHex(goal.colorHex),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.goal_saved_of,
                                    Money(item.savedMinor, goal.currency)
                                        .display(hideBalance),
                                    Money(goal.targetMinor, goal.currency)
                                        .display(hideBalance)
                                ),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(milestoneLabelRes(milestone)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(
                            text = "${percent.toInt()}%",
                            container = MaterialTheme.colorScheme.primaryContainer,
                            content = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    ThinProgressBar(
                        percent = percent,
                        color = parseColorHex(goal.colorHex),
                        heightDp = 10
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 50, 75, 100).forEach { mark ->
                            val reached = milestone >= mark
                            StatusChip(
                                text = "$mark%",
                                container = if (reached) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                content = if (reached) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            R.string.goal_remaining,
                            Money(
                                GoalMath.remainingMinor(
                                    item.savedMinor, goal.targetMinor
                                ),
                                goal.currency
                            ).display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (goal.targetDate != null) {
                        Text(
                            text = stringResource(
                                R.string.goal_target_date_value,
                                formatDate(goal.targetDate)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (neededMonth != null && neededMonth > 0) {
                        Text(
                            text = stringResource(
                                R.string.goal_needed_per_month,
                                Money(neededMonth, goal.currency).display(hideBalance)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (neededDay != null && neededDay > 0) {
                        Text(
                            text = stringResource(
                                R.string.goal_needed_per_day,
                                Money(neededDay, goal.currency).display(hideBalance)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.add_funds),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { showWithdraw = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.withdraw_funds))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onEdit(goal.id) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.edit))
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
                    )
                }
            }

            SectionHeader(title = stringResource(R.string.goal_history))
            if (txs.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_goal_history),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column {
                        txs.forEachIndexed { index, tx ->
                            val walletName = wallets
                                .firstOrNull { it.wallet.id == tx.walletId }
                                ?.wallet?.name
                                ?: stringResource(R.string.unknown_wallet)
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = 16.dp, vertical = 12.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            if (tx.direction == "DEPOSIT") {
                                                R.string.deposit
                                            } else {
                                                R.string.withdraw
                                            }
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$walletName · " +
                                            formatDateTime(tx.dateTime),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = (if (tx.direction == "DEPOSIT") "+" else "−") +
                                        Money(tx.amountMinor, goal.currency)
                                            .display(hideBalance),
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.direction == "DEPOSIT") {
                                        HisabColors.Income
                                    } else {
                                        HisabColors.Expense
                                    }
                                )
                            }
                            if (index != txs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(
                                        start = 16.dp, end = 16.dp
                                    ),
                                    color = dividerColor()
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        if (showConfetti) {
            ConfettiOverlay()
            LaunchedEffect(Unit) {
                delay(2200)
                showConfetti = false
            }
        }
    }

    val currentItem = item
    if (showAdd && currentItem != null) {
        FundsDialog(
            title = stringResource(R.string.add_funds),
            wallets = wallets.filter {
                !it.wallet.hidden && it.wallet.currency == currentItem.goal.currency
            },
            currency = currentItem.goal.currency,
            hideBalance = hideBalance,
            onDismiss = { showAdd = false },
            onConfirm = { walletId, amountMinor, note ->
                val milestoneBefore = GoalMath.milestone(
                    currentItem.savedMinor, currentItem.goal.targetMinor
                )
                showAdd = false
                financeViewModel.addGoalFunds(
                    currentItem.goal.id, walletId, amountMinor, note
                ) { ok ->
                    if (ok) {
                        onMessage(fundsAddedMessage)
                        val milestoneAfter = GoalMath.milestone(
                            currentItem.savedMinor + amountMinor,
                            currentItem.goal.targetMinor
                        )
                        if (milestoneAfter > milestoneBefore) {
                            showConfetti = true
                        }
                    } else {
                        onMessage(insufficientMessage)
                    }
                }
            }
        )
    }
    if (showWithdraw && currentItem != null) {
        FundsDialog(
            title = stringResource(R.string.withdraw_funds),
            wallets = wallets.filter {
                !it.wallet.hidden && it.wallet.currency == currentItem.goal.currency
            },
            currency = currentItem.goal.currency,
            hideBalance = hideBalance,
            maxMinor = currentItem.savedMinor,
            onDismiss = { showWithdraw = false },
            onConfirm = { walletId, amountMinor, note ->
                showWithdraw = false
                financeViewModel.withdrawGoalFunds(
                    currentItem.goal.id, walletId, amountMinor, note
                ) { ok ->
                    onMessage(
                        if (ok) fundsWithdrawnMessage else insufficientMessage
                    )
                }
            }
        )
    }
    if (showDelete && currentItem != null) {
        AppAlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.delete_goal_title)) },
            text = { Text(stringResource(R.string.delete_goal_message)) },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        enabled = !deleting,
                        onClick = {
                            deleting = true
                            financeViewModel.deleteGoal(
                                currentItem.goal.id,
                                GoalDeleteMode.RETURN_TO_WALLET
                            ) { ok ->
                                deleting = false
                                showDelete = false
                                if (ok) onDeleted() else onMessage(failedMessage)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.goal_delete_return))
                    }
                    OutlinedButton(
                        enabled = !deleting,
                        onClick = {
                            deleting = true
                            financeViewModel.deleteGoal(
                                currentItem.goal.id,
                                GoalDeleteMode.KEEP_AS_EXPENSE
                            ) { ok ->
                                deleting = false
                                showDelete = false
                                if (ok) onDeleted() else onMessage(failedMessage)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.goal_delete_keep_expense))
                    }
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

@Composable
private fun ConfettiOverlay() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 2000))
    }
    val colors = listOf(
        HisabColors.Primary, HisabColors.Income, HisabColors.Warning,
        HisabColors.Transfer, Color(0xFFB85C83)
    )
    val pieces = remember {
        List(70) {
            Triple(
                Random.nextFloat(),
                Random.nextFloat() * 0.4f,
                colors[Random.nextInt(colors.size)]
            )
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEach { (xFraction, delayFraction, color) ->
            val local = ((progress.value - delayFraction) / (1f - delayFraction))
                .coerceIn(0f, 1f)
            if (local > 0f) {
                drawCircle(
                    color = color,
                    radius = 7f,
                    center = Offset(
                        x = xFraction * size.width,
                        y = local * size.height
                    )
                )
            }
        }
    }
}

@Composable
fun FundsDialog(
    title: String,
    wallets: List<WalletWithBalance>,
    currency: String,
    hideBalance: Boolean,
    maxMinor: Long? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, Long, String) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var walletId by rememberSaveable {
        mutableStateOf(wallets.firstOrNull()?.wallet?.id)
    }
    var showWalletPicker by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    LaunchedEffect(wallets) {
        if (walletId == null) walletId = wallets.firstOrNull()?.wallet?.id
    }
    val wallet = wallets.firstOrNull { it.wallet.id == walletId }
    val amountMinor = parseAmountMinor(amountText, currency)
    val withinMax = maxMinor == null ||
        (amountMinor != null && amountMinor <= maxMinor)

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AmountField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = stringResource(R.string.amount),
                    errorText = when {
                        amountText.isNotBlank() && amountMinor == null ->
                            stringResource(R.string.enter_valid_amount)
                        amountMinor != null && maxMinor != null &&
                            amountMinor > maxMinor ->
                            stringResource(R.string.enter_valid_amount)
                        else -> null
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
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.note)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (wallets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.create_wallet_first),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (maxMinor != null) {
                    Text(
                        text = stringResource(
                            R.string.available_amount,
                            Money(maxMinor, currency).display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        onConfirm(chosen, amountMinor, note.trim())
                    }
                },
                enabled = walletId != null && amountMinor != null &&
                    withinMax && !submitting,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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
            onPick = { picked ->
                walletId = picked.wallet.id
                showWalletPicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalEditScreen(
    financeViewModel: FinanceViewModel,
    goalId: String?,
    presetName: String?,
    presetIcon: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val goals by financeViewModel.goals.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val existing = goals.firstOrNull { it.goal.id == goalId }?.goal
    var name by rememberSaveable(goalId, presetName) {
        mutableStateOf(existing?.name ?: presetName ?: "")
    }
    var targetText by rememberSaveable(goalId) {
        mutableStateOf(
            existing?.let { minorToInput(it.targetMinor, it.currency) } ?: ""
        )
    }
    var icon by rememberSaveable(goalId, presetIcon) {
        mutableStateOf(existing?.icon ?: presetIcon ?: "savings")
    }
    var colorHex by rememberSaveable(goalId) {
        mutableStateOf(existing?.colorHex ?: "#0F6B5B")
    }
    var currency by rememberSaveable(goalId) {
        mutableStateOf(
            existing?.currency
                ?: wallets.firstOrNull { !it.wallet.hidden }?.wallet?.currency
                ?: "BDT"
        )
    }
    var targetDate by rememberSaveable(goalId) {
        mutableStateOf(existing?.targetDate)
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var filled by rememberSaveable(goalId) { mutableStateOf(false) }
    var currencyTouched by rememberSaveable(goalId) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val failedMessage = stringResource(R.string.action_failed)
    val loaded = rememberLoadedGrace(existing != null)
    // The goal may arrive after first composition; fill the form once.
    LaunchedEffect(existing?.id) {
        val goal = existing
        if (goal != null && !filled) {
            name = goal.name
            targetText = minorToInput(goal.targetMinor, goal.currency)
            icon = goal.icon
            colorHex = goal.colorHex
            currency = goal.currency
            currencyTouched = true
            targetDate = goal.targetDate
            filled = true
        }
    }
    LaunchedEffect(wallets) {
        if (goalId == null && !currencyTouched) {
            wallets.firstOrNull { !it.wallet.hidden }?.let {
                currency = it.wallet.currency
                currencyTouched = true
            }
        }
    }
    val targetMinor = parseAmountMinor(targetText, currency)
    val currencies = remember(wallets) {
        (wallets.map { it.wallet.currency } + listOf("BDT", "USD", "INR"))
            .distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = stringResource(
                if (goalId == null) R.string.add_goal else R.string.edit_goal
            ),
            onBack = onBack
        )
        if (goalId != null && !filled) {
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
            label = { Text(stringResource(R.string.goal_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        AmountField(
            value = targetText,
            onValueChange = { targetText = it },
            label = stringResource(R.string.goal_target_amount),
            errorText = if (targetMinor == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        PickerRow(
            label = stringResource(R.string.currency),
            value = currency,
            onClick = { showCurrencyPicker = true }
        )
        PickerRow(
            label = stringResource(R.string.goal_target_date),
            value = targetDate?.let { formatDate(it) }
                ?: stringResource(R.string.no_target_date),
            onClick = { showDatePicker = true }
        )
        if (targetDate != null) {
            TextButton(onClick = { targetDate = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.clear_target_date))
            }
        }
        IconPickerRow(selectedKey = icon, onPick = { icon = it })
        ColorPickerRow(selectedHex = colorHex, onPick = { colorHex = it })
        if (error != null) {
            Text(
                text = error ?: "",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        PrimaryButton(
            text = stringResource(R.string.save),
            enabled = name.isNotBlank() && targetMinor != null && !submitting
        ) {
            val now = System.currentTimeMillis()
            val goal = GoalEntity(
                id = existing?.id ?: "",
                name = name.trim(),
                icon = icon,
                colorHex = colorHex,
                targetMinor = targetMinor ?: 0L,
                currency = currency,
                targetDate = targetDate,
                achievedAt = existing?.achievedAt,
                sortOrder = existing?.sortOrder ?: 0,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                rev = existing?.rev ?: 1
            )
            submitting = true
            error = null
            financeViewModel.saveGoal(goal) { ok ->
                submitting = false
                if (ok) onSaved() else error = failedMessage
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showCurrencyPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_currency),
            items = currencies,
            itemLabel = { it },
            onDismiss = { showCurrencyPicker = false },
            onPick = { picked ->
                currency = picked
                currencyTouched = true
                showCurrencyPicker = false
            }
        )
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = targetDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        targetDate = state.selectedDateMillis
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
fun VaultScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val entries by financeViewModel.vaultEntries.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showWithdraw by rememberSaveable { mutableStateOf(false) }
    val insufficientMessage = stringResource(R.string.insufficient_balance)
    val depositMessage = stringResource(R.string.vault_deposited)
    val withdrawMessage = stringResource(R.string.vault_withdrawn)
    val loaded = rememberLoadedGrace(entries.isNotEmpty())
    val currency = entries.firstOrNull()?.currency
        ?: wallets.firstOrNull { !it.wallet.hidden }?.wallet?.currency
        ?: "BDT"
    val currencyEntries = remember(entries, currency) {
        entries.filter { it.currency == currency }
    }
    val vaultTotals = remember(currencyEntries) {
        var deposited = 0L
        var withdrawn = 0L
        for (entry in currencyEntries) {
            when (entry.direction) {
                "DEPOSIT" -> deposited += entry.amountMinor
                "WITHDRAW" -> withdrawn += entry.amountMinor
            }
        }
        deposited to withdrawn
    }
    val totalDeposited = vaultTotals.first
    val totalWithdrawn = vaultTotals.second
    val walletNamesById = remember(wallets) {
        wallets.associate { it.wallet.id to it.wallet.name }
    }
    val balance = totalDeposited - totalWithdrawn

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.savings_vault),
                onBack = onBack
            )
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
                        text = stringResource(R.string.vault_balance),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Money(balance, currency).display(hideBalance),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.total_deposited),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Money(totalDeposited, currency)
                                    .display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = HisabColors.Income
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.total_withdrawn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Money(totalWithdrawn, currency)
                                    .display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = HisabColors.Expense
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.deposit),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = { showWithdraw = true },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.withdraw))
                }
            }
        }
        item { SectionHeader(title = stringResource(R.string.vault_history)) }
        if (currencyEntries.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (currencyEntries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Savings,
                    title = stringResource(R.string.vault_empty_title),
                    message = stringResource(R.string.vault_empty_message),
                    cta = stringResource(R.string.deposit),
                    onCta = { showAdd = true }
                )
            }
        } else {
            items(currencyEntries, key = { it.id }, contentType = { "currencyEntries" }) { entry ->
                val walletName = walletNamesById[entry.walletId]
                    ?: stringResource(R.string.unknown_wallet)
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
                                    if (entry.direction == "DEPOSIT") {
                                        R.string.deposit
                                    } else {
                                        R.string.withdraw
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$walletName · " +
                                    formatDateTime(entry.dateTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = (if (entry.direction == "DEPOSIT") "+" else "−") +
                                Money(entry.amountMinor, entry.currency)
                                    .display(hideBalance),
                            fontWeight = FontWeight.Bold,
                            color = if (entry.direction == "DEPOSIT") {
                                HisabColors.Income
                            } else {
                                HisabColors.Expense
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        FundsDialog(
            title = stringResource(R.string.deposit),
            wallets = wallets.filter {
                !it.wallet.hidden && it.wallet.currency == currency
            },
            currency = currency,
            hideBalance = hideBalance,
            onDismiss = { showAdd = false },
            onConfirm = { walletId, amountMinor, note ->
                showAdd = false
                financeViewModel.addVaultFunds(walletId, amountMinor, note) { ok ->
                    onMessage(if (ok) depositMessage else insufficientMessage)
                }
            }
        )
    }
    if (showWithdraw) {
        FundsDialog(
            title = stringResource(R.string.withdraw),
            wallets = wallets.filter {
                !it.wallet.hidden && it.wallet.currency == currency
            },
            currency = currency,
            hideBalance = hideBalance,
            maxMinor = balance,
            onDismiss = { showWithdraw = false },
            onConfirm = { walletId, amountMinor, note ->
                showWithdraw = false
                financeViewModel.withdrawVaultFunds(
                    walletId, amountMinor, note
                ) { ok ->
                    onMessage(if (ok) withdrawMessage else insufficientMessage)
                }
            }
        )
    }
}
