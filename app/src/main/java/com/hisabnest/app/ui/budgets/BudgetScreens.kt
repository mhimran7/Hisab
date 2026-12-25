package com.hisabnest.app.ui.budgets

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.dividerColor

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.BudgetStatus
import com.hisabnest.app.domain.BudgetUsage
import com.hisabnest.app.domain.CycleRange
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.domain.SmartPlanMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import kotlin.math.roundToInt
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
internal fun rememberNowOnResume(): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return now
}

@Composable
internal fun ScreenHeader(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.size(Sizes.IconButtonSize),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            IconButton(onClick = onBack, modifier = Modifier.size(Sizes.IconButtonSize)) {
                Icon(
                    imageVector = Icons.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (action != null) action()
    }
}

@Composable
internal fun CycleChip(cycle: CycleRange, cycleStartDay: Int, daysLeft: Int?, onClick: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.weight(1f, fill = false)
                .then(if (onClick != null) Modifier.pressClickable(onClick = onClick) else Modifier),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        border = cardBorder()
    ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = Sizes.ChipHeight)
            ) {
            Text(
                text = if (cycleStartDay == 1) {
                    stringResource(R.string.calendar_month) + " · " + formatCycleRange(cycle)
                } else {
                    stringResource(R.string.custom_cycle) + " · " + formatCycleRange(cycle)
                },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = stringResource(R.string.cycle_settings),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            }
        }
        if (daysLeft != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (daysLeft == 1) stringResource(R.string.day_left_one)
                else stringResource(R.string.days_left_count, daysLeft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

internal fun homeCurrencyOf(wallets: List<com.hisabnest.app.data.local.WalletWithBalance>): String =
    wallets.firstOrNull { !it.wallet.hidden && !it.wallet.archived && it.wallet.includeInTotal }
        ?.wallet?.currency ?: "BDT"

@Composable
fun BudgetsScreen(
    financeViewModel: FinanceViewModel,
    cycleStartDay: Int,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAddBudget: (Long) -> Unit,
    onBudgetDetail: (String) -> Unit,
    onClosedBudgets: () -> Unit,
    onSmartBudget: () -> Unit,
    onCopied: (Boolean) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val currency = homeCurrencyOf(wallets)
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val now = rememberNowOnResume()
    var offset by rememberSaveable { mutableStateOf(0) }
    val currentCycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val cycle = remember(currentCycle, cycleStartDay, offset) {
        MonthlyCycle.shift(currentCycle, cycleStartDay, offset)
    }
    val recordsFlow = remember(currency, cycle) {
        financeViewModel.recordsInRange(currency, cycle.startMillis, cycle.endExclusiveMillis)
    }
    val splitsFlow = remember(currency, cycle) {
        financeViewModel.splitsInRange(currency, cycle.startMillis, cycle.endExclusiveMillis)
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val periodBudgets = remember(budgets, cycle, currency) {
        budgets.filter {
            it.periodStart == cycle.startMillis && it.currency == currency
        }
    }
    val overall = periodBudgets.firstOrNull { it.scope == "OVERALL" }
    val categoryBudgets = remember(periodBudgets) {
        periodBudgets.filter { it.scope == "CATEGORY" }
    }
    val previousCycle = remember(cycle, cycleStartDay) {
        MonthlyCycle.shift(cycle, cycleStartDay, -1)
    }
    val hasPreviousBudgets = remember(budgets, previousCycle, currency) {
        budgets.any {
            it.periodStart == previousCycle.startMillis &&
                it.currency == currency
        }
    }
    val daysLeft = cycle.daysLeftInclusive(now)
    val isBangla = isBanglaLocale()

    val usedByBudget = remember(
        periodBudgets, records, splits, categories
    ) {
        usedMinorByBudget(periodBudgets, records, splits, categories)
    }
    fun usedOf(budget: BudgetEntity): Long =
        usedByBudget[budget.id] ?: 0L

    val alerts = remember(periodBudgets, usedByBudget) {
        periodBudgets.filter { budget ->
            val status = budgetStatus(budget, usedOf(budget))
            (status == BudgetStatus.OVER && budget.overspendNotify) ||
                (status == BudgetStatus.WARN && budget.notifyBeforeLimit)
        }
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(title = stringResource(R.string.budgets), onBack = onBack) {
                Surface(
                    modifier = Modifier.size(Sizes.IconButtonSize),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    IconButton(onClick = { onAddBudget(cycle.startMillis) }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_budget),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset -= 1 }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = stringResource(R.string.previous_cycle),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Box(Modifier.weight(1f)) {
                    CycleChip(
                        cycle = cycle,
                        cycleStartDay = cycleStartDay,
                        daysLeft = if (offset == 0) daysLeft else null,
                        onClick = { offset = 0 }
                    )
                }
                IconButton(onClick = { offset += 1 }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = stringResource(R.string.next_cycle),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
        if (alerts.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.budget_alert_title),
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        alerts.forEachIndexed { index, budget ->
                            val used = usedOf(budget)
                            val name = budgetDisplayName(budget, categories, isBangla)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (budgetStatus(budget, used) == BudgetStatus.OVER) {
                                    stringResource(
                                        R.string.budget_alert_over, name,
                                        Money(
                                            BudgetMath.overspentByMinor(used, budget.limitMinor),
                                            currency
                                        ).display(hideBalance)
                                    )
                                } else {
                                    stringResource(
                                        R.string.budget_alert_near, name,
                                        BudgetMath.percentUsed(used, budget.limitMinor).roundToInt()
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = Sizes.ListRowHeight)
                                    .clip(RoundedCornerShape(10.dp))
                                    .pressClickable { onBudgetDetail(budget.id) }
                                    .padding(vertical = 8.dp)
                            )
                            if (index != alerts.lastIndex) RowDivider()
                        }
                    }
                }
            }
        }
        if (!walletsLoaded && periodBudgets.isEmpty()) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        }
        if (walletsLoaded && periodBudgets.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.WarningAmber,
                    title = stringResource(R.string.no_budgets_title),
                    message = stringResource(R.string.no_budgets_message),
                    cta = stringResource(R.string.add_budget),
                    onCta = { onAddBudget(cycle.startMillis) }
                )
            }
            if (hasPreviousBudgets) {
                item {
                    OutlinedButton(
                        onClick = {
                            financeViewModel.copyBudgets(
                                previousCycle.startMillis,
                                cycle.startMillis,
                                cycle.endExclusiveMillis
                            ) { copied -> onCopied(copied > 0) }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.create_from_last_cycle),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (overall != null) {
            item {
                OverallBudgetCard(
                    budget = overall,
                    usedMinor = usedOf(overall),
                    daysLeft = daysLeft,
                    isCurrentCycle = offset == 0,
                    hideBalance = hideBalance,
                    onClick = { onBudgetDetail(overall.id) }
                )
            }
        }
        if (categoryBudgets.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.category_budgets),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(categoryBudgets, key = { it.id }, contentType = { "categoryBudgets" }) { budget ->
                CategoryBudgetCard(
                    budget = budget,
                    usedMinor = usedOf(budget),
                    name = budgetDisplayName(budget, categories, isBangla),
                    hideBalance = hideBalance,
                    onClick = { onBudgetDetail(budget.id) }
                )
            }
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.RowHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .pressClickable(onClick = onSmartBudget),
                shape = RoundedCornerShape(18.dp),
                color = HisabColors.Ink,
        border = cardBorder()
    ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.smart_plan),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.smart_plan_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onSmartBudget,
                        shape = RoundedCornerShape(10.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = HisabColors.Ink
                        ),
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.apply),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        item {
            TextButton(onClick = onClosedBudgets, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(
                    stringResource(R.string.closed_budgets),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun budgetDisplayName(
    budget: BudgetEntity,
    categories: List<com.hisabnest.app.data.local.CategoryEntity>,
    isBangla: Boolean
): String {
    if (budget.scope == "CATEGORY") {
        val category = categories.firstOrNull { it.id == budget.categoryId }
        if (category != null) return category.displayName(isBangla)
    }
    return budget.name.ifBlank { stringResource(R.string.overall_budget) }
}

@Composable
private fun OverallBudgetCard(
    budget: BudgetEntity,
    usedMinor: Long,
    daysLeft: Int,
    hideBalance: Boolean,
    onClick: () -> Unit,
    isCurrentCycle: Boolean = true
) {
    val percent = BudgetMath.percentUsed(usedMinor, budget.limitMinor)
    val status = budgetStatus(budget, usedMinor)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .pressClickable(onClick = onClick)
            .semantics {
                contentDescription = "Overall budget ${percent.roundToInt()} percent used"
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                BudgetRing(percent, status, Modifier.size(104.dp))
                Text(
                    text = "${percent.roundToInt()}%",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.monthly_budget),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val usedText = Money(usedMinor, budget.currency).display(hideBalance)
                Text(
                    text = usedText,
                    fontSize = when {
                        usedText.length > 16 -> 16.sp
                        usedText.length > 12 -> 20.sp
                        else -> 24.sp
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.budget_of_spent,
                        Money(budget.limitMinor, budget.currency).display(hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (isCurrentCycle || status == BudgetStatus.OVER) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (status == BudgetStatus.OVER) {
                        stringResource(
                            R.string.budget_over_by,
                            Money(
                                BudgetMath.overspentByMinor(usedMinor, budget.limitMinor),
                                budget.currency
                            ).display(hideBalance)
                        )
                    } else {
                        stringResource(
                            R.string.per_day_allowed,
                            Money(
                                BudgetMath.dailyAllowanceMinor(usedMinor, budget.limitMinor, daysLeft),
                                budget.currency
                            ).display(hideBalance)
                        )
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = budgetStatusColor(status),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                }
                if (budget.closed) {
                    Text(
                        text = stringResource(R.string.budget_closed_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun CategoryBudgetCard(
    budget: BudgetEntity,
    usedMinor: Long,
    name: String,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val percent = BudgetMath.percentUsed(usedMinor, budget.limitMinor)
    val status = budgetStatus(budget, usedMinor)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1.2f),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (status) {
                        BudgetStatus.OVER -> stringResource(
                            R.string.budget_over_by,
                            Money(
                                BudgetMath.overspentByMinor(usedMinor, budget.limitMinor),
                                budget.currency
                            ).display(hideBalance)
                        )
                        BudgetStatus.WARN -> stringResource(R.string.budget_near_limit)
                        BudgetStatus.SAFE -> stringResource(R.string.budget_on_track)
                    },
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = budgetStatusColor(status),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            BudgetProgressBar(percent, status)
            Spacer(Modifier.height(8.dp))
            Row {
                Text(
                    text = stringResource(
                        R.string.budget_spent_of,
                        Money(usedMinor, budget.currency).display(hideBalance),
                        Money(budget.limitMinor, budget.currency).display(hideBalance)
                    ),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${percent.roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun BudgetEditScreen(
    financeViewModel: FinanceViewModel,
    cycleStartDay: Int,
    budgetId: String?,
    initialCategoryId: String?,
    periodStart: Long,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val currency = homeCurrencyOf(wallets)
    val isBangla = isBanglaLocale()
    var existing by remember { mutableStateOf<BudgetEntity?>(null) }
    var scope by rememberSaveable { mutableStateOf(if (initialCategoryId != null) "CATEGORY" else "OVERALL") }
    var categoryId by rememberSaveable { mutableStateOf(initialCategoryId) }
    var limitText by rememberSaveable { mutableStateOf("") }
    var alertAt by rememberSaveable { mutableStateOf(80f) }
    var overspendNotify by rememberSaveable { mutableStateOf(true) }
    var notifyBeforeLimit by rememberSaveable { mutableStateOf(true) }
    var showCategoryPicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showError by rememberSaveable { mutableStateOf(false) }
    var loaded by rememberSaveable { mutableStateOf(budgetId == null) }
    var notFound by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    val actionFailedMessage = stringResource(R.string.action_failed)

    LaunchedEffect(budgetId) {
        if (budgetId != null && !loaded) {
            val found = financeViewModel.getBudget(budgetId)
            if (found == null) notFound = true
            found?.let { budget ->
                existing = budget
                scope = budget.scope
                categoryId = budget.categoryId
                limitText = Money(budget.limitMinor, budget.currency)
                    .toMajor().stripTrailingZeros().toPlainString()
                alertAt = budget.alertAtPercent.toFloat()
                overspendNotify = budget.overspendNotify
                notifyBeforeLimit = budget.notifyBeforeLimit
            }
            loaded = true
        }
    }

    val cycle = remember(periodStart, cycleStartDay) {
        if (periodStart > 0L) {
            val containing = MonthlyCycle.cycleContaining(periodStart, cycleStartDay)
            if (containing.startMillis == periodStart) containing
            else CycleRange(periodStart, MonthlyCycle.shift(containing, cycleStartDay, 1).startMillis)
        } else {
            MonthlyCycle.cycleContaining(System.currentTimeMillis(), cycleStartDay)
        }
    }
    val expenseParents = categories.filter { it.type == "EXPENSE" && it.parentId == null }
    val selectedCategory = categories.firstOrNull { it.id == categoryId }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(if (budgetId == null) R.string.add_budget else R.string.edit_budget),
                onBack = onBack
            )
        }
        item { CycleChip(cycle, cycleStartDay, null) }
        if (!loaded) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        }
        if (notFound) {
            item {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        if (loaded && !notFound) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.scope),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScopeChip(
                            label = stringResource(R.string.overall),
                            selected = scope == "OVERALL",
                            modifier = Modifier.weight(1f)
                        ) { scope = "OVERALL" }
                        ScopeChip(
                            label = stringResource(R.string.category),
                            selected = scope == "CATEGORY",
                            modifier = Modifier.weight(1f)
                        ) { scope = "CATEGORY" }
                    }
                    if (scope == "CATEGORY") {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showCategoryPicker = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                selectedCategory?.displayName(isBangla)
                                    ?: stringResource(R.string.select_category),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.budget_limit) + " (" + currency + ")") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showError) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.invalid_amount),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.alert_at_percent, alertAt.roundToInt()),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = alertAt,
                        onValueChange = { alertAt = it },
                        valueRange = 10f..100f,
                        steps = 17
                    )
                    ToggleRow(
                        label = stringResource(R.string.notify_before_limit),
                        checked = notifyBeforeLimit,
                        onChange = { notifyBeforeLimit = it }
                    )
                    ToggleRow(
                        label = stringResource(R.string.overspend_alert),
                        checked = overspendNotify,
                        onChange = { overspendNotify = it }
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.budget_alerts_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        actionError?.let { message ->
            item {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        item {
            Button(
                onClick = {
                    if (saving || !loaded || notFound) return@Button
                    val limitMinor = runCatching {
                        Money.parse(limitText, currency).minor
                    }.getOrDefault(0L)
                    if (limitMinor <= 0L || (scope == "CATEGORY" && categoryId == null)) {
                        showError = true
                        return@Button
                    }
                    val now = System.currentTimeMillis()
                    val budget = (existing ?: BudgetEntity(
                        id = "",
                        name = "",
                        scope = scope,
                        limitMinor = limitMinor,
                        currency = currency,
                        periodStart = cycle.startMillis,
                        periodEnd = cycle.endExclusiveMillis,
                        createdAt = now,
                        updatedAt = now
                    )).copy(
                        name = if (scope == "CATEGORY") {
                            selectedCategory?.name ?: ""
                        } else "",
                        scope = scope,
                        categoryId = if (scope == "CATEGORY") categoryId else null,
                        limitMinor = limitMinor,
                        currency = currency,
                        alertAtPercent = alertAt.roundToInt(),
                        overspendNotify = overspendNotify,
                        notifyBeforeLimit = notifyBeforeLimit,
                        periodStart = cycle.startMillis,
                        periodEnd = cycle.endExclusiveMillis
                    )
                    saving = true
                    actionError = null
                    financeViewModel.saveBudget(budget) { ok ->
                        saving = false
                        if (ok) onSaved() else actionError = actionFailedMessage
                    }
                },
                enabled = loaded && !notFound && !saving && !deleting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(16.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    stringResource(R.string.save),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (budgetId != null) {
            item {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    enabled = !saving && !deleting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.delete_budget),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        }
    }

    if (showCategoryPicker) {
        PickerDialog(
            title = stringResource(R.string.select_category),
            items = expenseParents,
            itemLabel = { it.displayName(isBangla) },
            onDismiss = { showCategoryPicker = false },
            onPick = {
                categoryId = it.id
                showCategoryPicker = false
            }
        )
    }
    if (showDeleteDialog && budgetId != null) {
        AppAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_budget)) },
            text = { Text(stringResource(R.string.delete_budget_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!deleting) {
                            deleting = true
                            financeViewModel.deleteBudget(budgetId) { ok ->
                                deleting = false
                                showDeleteDialog = false
                                if (ok) onDeleted()
                                else actionError = actionFailedMessage
                            }
                        }
                    },
                    enabled = !deleting,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
private fun ScopeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .heightIn(min = Sizes.ChipHeight)
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Text(
            text = label,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(vertical = 8.dp, horizontal = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
internal fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.ListRowHeight)
            .pressToggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun BudgetDetailScreen(
    financeViewModel: FinanceViewModel,
    budgetId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onRecordDetail: (String) -> Unit
) {
    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val budget = budgets.firstOrNull { it.id == budgetId }
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val isBangla = isBanglaLocale()
    val now = rememberNowOnResume()
    var closeMessage by remember { mutableStateOf<String?>(null) }
    var closing by remember { mutableStateOf(false) }
    val actionFailedMessage = stringResource(R.string.action_failed)
    val closedMessage = stringResource(R.string.budget_closed_label)
    val reopenedMessage = stringResource(R.string.reopen_budget)

    val recordsFlow = remember(budget?.id, budget?.currency, budget?.periodStart, budget?.periodEnd) {
        financeViewModel.recordsInRange(
            budget?.currency ?: "BDT",
            budget?.periodStart ?: 0L,
            budget?.periodEnd ?: 0L
        )
    }
    val splitsFlow = remember(budget?.id, budget?.currency, budget?.periodStart, budget?.periodEnd) {
        financeViewModel.splitsInRange(
            budget?.currency ?: "BDT",
            budget?.periodStart ?: 0L,
            budget?.periodEnd ?: 0L
        )
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    if (budget == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            ScreenHeader(title = stringResource(R.string.budget_detail), onBack = onBack)
            Spacer(Modifier.height(24.dp))
            if (!walletsLoaded) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        return
    }
    val used = remember(budget, records, splits, categories) {
        budgetUsedMinor(budget, records, splits, categories)
    }
    val percent = BudgetMath.percentUsed(used, budget.limitMinor)
    val status = budgetStatus(budget, used)
    val cycle = CycleRange(budget.periodStart, budget.periodEnd)
    val daysLeft = cycle.daysLeftInclusive(now)
    val categoryParents = remember(categories) { parentMap(categories) }
    val entries = remember(records, splits, budget) {
        expenseEntries(
            records, splits, budget.periodStart, budget.periodEnd
        )
    }
    val byTop = remember(entries, categoryParents) {
        BudgetUsage.spendByTopCategory(entries, categoryParents)
            .entries.sortedByDescending { it.value }
    }
    val walletNames = remember(wallets) {
        wallets.associate { it.wallet.id to it.wallet.name }
    }
    val categoryById = remember(categories) {
        categories.associateBy { it.id }
    }
    val budgetRecords = remember(
        records, splits, budget, categoryParents
    ) {
        // Splits grouped once, not regrouped for every record.
        val splitsByRecord = splits.groupBy { it.recordId }
        records.filter { record ->
            record.type == "EXPENSE" &&
                record.dateTime >= budget.periodStart &&
                record.dateTime < budget.periodEnd &&
                BudgetUsage.usedMinor(
                    listOf(
                        com.hisabnest.app.domain.ExpenseEntry(
                            amountMinor = record.amountMinor,
                            categoryId = record.categoryId,
                            subCategoryId = record.subCategoryId,
                            splits = splitsByRecord[record.id]
                                .orEmpty()
                                .map { it.categoryId to it.amountMinor }
                        )
                    ),
                    if (budget.scope == "CATEGORY") {
                        budget.categoryId
                    } else {
                        null
                    },
                    categoryParents
                ) > 0L
        }.sortedByDescending { it.dateTime }
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = budgetDisplayName(budget, categories, isBangla),
                onBack = onBack
            ) {
                Surface(
                    modifier = Modifier.size(Sizes.IconButtonSize),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    IconButton(onClick = { onEdit(budget.id) }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.edit_budget),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item { CycleChip(cycle, 0, if (daysLeft > 0) daysLeft else null) }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Row {
                        DetailStat(
                            stringResource(R.string.used_amount),
                            Money(used, budget.currency).display(hideBalance),
                            Modifier.weight(1f)
                        )
                        DetailStat(
                            stringResource(R.string.limit_amount),
                            Money(budget.limitMinor, budget.currency).display(hideBalance),
                            Modifier.weight(1f)
                        )
                        DetailStat(
                            if (status == BudgetStatus.OVER) {
                                stringResource(R.string.overspent_amount)
                            } else stringResource(R.string.remaining_amount),
                            Money(
                                if (status == BudgetStatus.OVER) {
                                    BudgetMath.overspentByMinor(used, budget.limitMinor)
                                } else BudgetMath.remainingMinor(used, budget.limitMinor),
                                budget.currency
                            ).display(hideBalance),
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    BudgetProgressBar(percent, status)
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Text(
                            text = "${percent.roundToInt()}%",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            color = budgetStatusColor(status),
                            maxLines = 1,
                            softWrap = false
                        )
                        if (now >= budget.periodStart && now < budget.periodEnd) {
                            Text(
                                text = stringResource(
                                    R.string.per_day_allowed,
                                    Money(
                                        BudgetMath.dailyAllowanceMinor(
                                            used, budget.limitMinor, daysLeft
                                        ),
                                        budget.currency
                                    ).display(hideBalance)
                                ),
                                modifier = Modifier.weight(2f, fill = false),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            if (!closing) {
                                closing = true
                                val targetClosed = !budget.closed
                                financeViewModel.setBudgetClosed(
                                    budget.id, targetClosed
                                ) { ok ->
                                    closing = false
                                    closeMessage = when {
                                        !ok -> actionFailedMessage
                                        targetClosed -> closedMessage
                                        else -> reopenedMessage
                                    }
                                }
                            }
                        },
                        enabled = !closing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                if (budget.closed) R.string.reopen_budget else R.string.close_budget
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    closeMessage?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (message == actionFailedMessage) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }
        }
        if (budget.scope == "OVERALL" && byTop.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.category_breakdown),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(16.dp)) {
                        byTop.forEachIndexed { index, (categoryId, amount) ->
                            val category = categoryId?.let { categoryById[it] }
                            Row(
                                modifier = Modifier.padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            com.hisabnest.app.ui.common.parseColorHex(
                                                category?.colorHex ?: "#667085"
                                            )
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = category?.displayName(isBangla)
                                        ?: stringResource(R.string.category),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Money(amount, budget.currency).display(hideBalance),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (index != byTop.lastIndex) RowDivider()
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.records_in_budget),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (budgetRecords.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_records_in_budget),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    Column {
                        budgetRecords.forEachIndexed { index, record ->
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
                                    splitCount = splits.count { it.recordId == record.id }
                                ),
                                hidden = hideBalance,
                                onClick = { onRecordDetail(record.id) }
                            )
                            if (index != budgetRecords.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 66.dp, end = 14.dp),
                                    color = dividerColor()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier) {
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
                else -> 15.sp
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ClosedBudgetsScreen(
    financeViewModel: FinanceViewModel,
    cycleStartDay: Int,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onBudgetDetail: (String) -> Unit
) {
    val budgets by financeViewModel.budgets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val currency = homeCurrencyOf(wallets)
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val now = rememberNowOnResume()
    val currentCycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val closed = remember(budgets, currency, currentCycle) {
        budgets.filter {
            it.currency == currency &&
                (it.closed || it.periodEnd <= currentCycle.startMillis)
        }
    }
    val rangeStart = closed.minOfOrNull { it.periodStart } ?: currentCycle.startMillis
    val rangeEnd = closed.maxOfOrNull { it.periodEnd } ?: currentCycle.endExclusiveMillis
    val recordsFlow = remember(currency, rangeStart, rangeEnd) {
        financeViewModel.recordsInRange(currency, rangeStart, rangeEnd)
    }
    val splitsFlow = remember(currency, rangeStart, rangeEnd) {
        financeViewModel.splitsInRange(currency, rangeStart, rangeEnd)
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isBangla = isBanglaLocale()
    val closedUsedByBudget = remember(
        closed, records, splits, categories
    ) {
        usedMinorByBudget(closed, records, splits, categories)
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(title = stringResource(R.string.closed_budgets), onBack = onBack)
        }
        if (!walletsLoaded && closed.isEmpty()) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        }
        if (walletsLoaded && closed.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_closed_budgets),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(closed, key = { it.id }, contentType = { "closed" }) { budget ->
            Column {
                Text(
                    text = formatCycleRange(CycleRange(budget.periodStart, budget.periodEnd)),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                CategoryBudgetCard(
                    budget = budget,
                    usedMinor = closedUsedByBudget[budget.id] ?: 0L,
                    name = budgetDisplayName(budget, categories, isBangla),
                    hideBalance = hideBalance,
                    onClick = { onBudgetDetail(budget.id) }
                )
            }
        }
    }
}

private val NEEDS_CATEGORY_IDS = setOf(
    "cat_exp_food", "cat_exp_transport", "cat_exp_bills", "cat_exp_housing",
    "cat_exp_health", "cat_exp_education", "cat_exp_family", "cat_exp_debt",
    "cat_exp_taxes", "cat_exp_subscriptions"
)

@Composable
fun SmartBudgetScreen(
    financeViewModel: FinanceViewModel,
    cycleStartDay: Int,
    weekendDays: Set<Int>,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onApplied: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val currency = homeCurrencyOf(wallets)
    val walletsLoaded by financeViewModel.walletsLoaded.collectAsStateWithLifecycle()
    val now = rememberNowOnResume()
    var applying by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    val actionFailedMessage = stringResource(R.string.action_failed)
    val currentCycle = remember(cycleStartDay, now) {
        MonthlyCycle.cycleContaining(now, cycleStartDay)
    }
    val historyStart = remember(currentCycle, cycleStartDay) {
        MonthlyCycle.shift(currentCycle, cycleStartDay, -3).startMillis
    }
    val recordsFlow = remember(currency, historyStart, now) {
        financeViewModel.recordsInRange(currency, historyStart, now + 1L)
    }
    val splitsFlow = remember(currency, historyStart, now) {
        financeViewModel.splitsInRange(currency, historyStart, now + 1L)
    }
    val records by recordsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by splitsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isBangla = isBanglaLocale()

    val categoryById = remember(categories) {
        categories.associateBy { it.id }
    }
    val incomeLast3 = remember(records, historyStart, currentCycle) {
        incomeMinorIn(records, historyStart, currentCycle.startMillis)
    }
    val averageIncome = incomeLast3 / 3
    val pools = remember(averageIncome) {
        SmartPlanMath.pools(averageIncome)
    }
    val entriesLast3 = remember(
        records, splits, historyStart, currentCycle
    ) {
        expenseEntries(
            records, splits, historyStart, currentCycle.startMillis
        )
    }
    val spendByTop = remember(entriesLast3, categories) {
        BudgetUsage.spendByTopCategory(
            entriesLast3, parentMap(categories)
        )
    }
    val avgSpend = remember(spendByTop) {
        spendByTop.entries
            .filter { it.key != null }
            .associate { it.key!! to it.value / 3 }
    }
    val needsSuggestions = remember(pools, avgSpend, categoryById) {
        SmartPlanMath.distribute(
            pools.needsMinor,
            avgSpend.filterKeys { it in NEEDS_CATEGORY_IDS },
            listOf(
                "cat_exp_food", "cat_exp_transport", "cat_exp_bills",
                "cat_exp_housing", "cat_exp_health",
                "cat_exp_education"
            ).filter { id -> id in categoryById }
        )
    }
    val wantsSuggestions = remember(pools, avgSpend, categoryById) {
        SmartPlanMath.distribute(
            pools.wantsMinor,
            avgSpend.filterKeys { it !in NEEDS_CATEGORY_IDS },
            listOf(
                "cat_exp_shopping", "cat_exp_entertainment",
                "cat_exp_personal", "cat_exp_gifts", "cat_exp_travel",
                "cat_exp_other"
            ).filter { id -> id in categoryById }
        )
    }
    val needsSuggestionList = remember(needsSuggestions) {
        needsSuggestions.entries.toList()
    }
    val wantsSuggestionList = remember(wantsSuggestions) {
        wantsSuggestions.entries.toList()
    }
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    val weekendFrom = now - 28L * 24 * 60 * 60 * 1000
    val (weekendAvg, weekdayAvg) = remember(
        records, weekendDays, weekendFrom, now
    ) {
        weekendAverages(records, weekendDays, weekendFrom, now + 1L)
    }
    val weekendCap = SmartPlanMath.weekendCapMinor(weekendAvg, weekdayAvg)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(title = stringResource(R.string.smart_plan_title), onBack = onBack)
        }
        if (!walletsLoaded && averageIncome <= 0L) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        } else if (averageIncome <= 0L) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.WarningAmber,
                    title = stringResource(R.string.smart_plan_title),
                    message = stringResource(R.string.smart_no_income),
                    cta = null,
                    onCta = {}
                )
            }
        } else {
            item {
                Text(
                    text = stringResource(
                        R.string.smart_plan_message,
                        Money(averageIncome, currency).display(hideBalance)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PoolCard(
                        stringResource(R.string.smart_needs), pools.needsMinor, currency,
                        hideBalance, Modifier.weight(1f)
                    )
                    PoolCard(
                        stringResource(R.string.smart_wants), pools.wantsMinor, currency,
                        hideBalance, Modifier.weight(1f)
                    )
                    PoolCard(
                        stringResource(R.string.smart_savings), pools.savingsMinor, currency,
                        hideBalance, Modifier.weight(1f)
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.smart_needs),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(needsSuggestionList, key = { it.key }, contentType = { "needsSuggestion" }) { (categoryId, amount) ->
                SuggestionRow(
                    name = categoryById[categoryId]
                        ?.displayName(isBangla) ?: categoryId,
                    amountMinor = amount,
                    currency = currency,
                    hideBalance = hideBalance,
                    checked = selected[categoryId] ?: true,
                    onChange = { selected[categoryId] = it }
                )
            }
            item {
                Text(
                    text = stringResource(R.string.smart_wants),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(wantsSuggestionList, key = { it.key }, contentType = { "wantsSuggestion" }) { (categoryId, amount) ->
                SuggestionRow(
                    name = categoryById[categoryId]
                        ?.displayName(isBangla) ?: categoryId,
                    amountMinor = amount,
                    currency = currency,
                    hideBalance = hideBalance,
                    checked = selected[categoryId] ?: true,
                    onChange = { selected[categoryId] = it }
                )
            }
            item {
                Text(
                    text = stringResource(
                        R.string.smart_savings_note,
                        Money(pools.savingsMinor, currency).display(hideBalance)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (weekendCap != null) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = cardBorder()
    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.weekend_cap_title),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.weekend_cap_message,
                                    Money(weekendAvg, currency).display(hideBalance),
                                    Money(weekendCap, currency).display(hideBalance)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
            applyError?.let { message ->
                item {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            item {
                Button(
                    onClick = {
                        if (applying) return@Button
                        val nowMillis = System.currentTimeMillis()
                        val toSave = mutableListOf<BudgetEntity>()
                        val overallLimit = pools.needsMinor + pools.wantsMinor
                        if (overallLimit > 0L) {
                            toSave += BudgetEntity(
                                id = "", name = "", scope = "OVERALL",
                                limitMinor = overallLimit, currency = currency,
                                periodStart = currentCycle.startMillis,
                                periodEnd = currentCycle.endExclusiveMillis,
                                createdAt = nowMillis, updatedAt = nowMillis
                            )
                        }
                        (needsSuggestions + wantsSuggestions).forEach { (categoryId, amount) ->
                            if ((selected[categoryId] ?: true) && amount > 0L) {
                                toSave += BudgetEntity(
                                    id = "",
                                    name = categories.firstOrNull {
                                        it.id == categoryId
                                    }?.name ?: "",
                                    scope = "CATEGORY", categoryId = categoryId,
                                    limitMinor = amount, currency = currency,
                                    periodStart = currentCycle.startMillis,
                                    periodEnd = currentCycle.endExclusiveMillis,
                                    createdAt = nowMillis, updatedAt = nowMillis
                                )
                            }
                        }
                        if (toSave.isEmpty()) {
                            applyError = actionFailedMessage
                            return@Button
                        }
                        applying = true
                        applyError = null
                        var pending = toSave.size
                        var anyFailed = false
                        toSave.forEach { budget ->
                            financeViewModel.saveBudget(budget) { ok ->
                                if (!ok) anyFailed = true
                                pending--
                                if (pending == 0) {
                                    applying = false
                                    if (anyFailed) {
                                        applyError = actionFailedMessage
                                    } else {
                                        onApplied()
                                    }
                                }
                            }
                        }
                    },
                    enabled = !applying,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (applying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        stringResource(R.string.accept_selected),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PoolCard(
    label: String,
    amountMinor: Long,
    currency: String,
    hideBalance: Boolean,
    modifier: Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            val poolAmount = Money(amountMinor, currency).display(hideBalance)
            Text(
                text = poolAmount,
                fontSize = when {
                    poolAmount.length > 14 -> 12.sp
                    poolAmount.length > 11 -> 14.sp
                    else -> 16.sp
                },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SuggestionRow(
    name: String,
    amountMinor: Long,
    currency: String,
    hideBalance: Boolean,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.RowHeight)
                .pressToggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onChange
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Money(amountMinor, currency).display(hideBalance),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}
