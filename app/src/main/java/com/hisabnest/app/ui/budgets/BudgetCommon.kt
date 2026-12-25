package com.hisabnest.app.ui.budgets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.RecordSplitEntity
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.BudgetStatus
import com.hisabnest.app.domain.BudgetUsage
import com.hisabnest.app.domain.CycleRange
import com.hisabnest.app.domain.ExpenseEntry
import com.hisabnest.app.ui.theme.HisabColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// SimpleDateFormat is expensive to create and not thread-safe;
// cache one per thread, rebuilt if the locale changes.
private val cycleRangeFormat =
    ThreadLocal<Pair<Locale, SimpleDateFormat>>()

fun formatCycleRange(cycle: CycleRange): String {
    val locale = Locale.getDefault()
    val cached = cycleRangeFormat.get()
    val fmt = if (cached?.first == locale) {
        cached.second
    } else {
        SimpleDateFormat("d MMM", locale).also {
            cycleRangeFormat.set(locale to it)
        }
    }
    val start = fmt.format(Date(cycle.startMillis))
    val end = fmt.format(Date(cycle.endExclusiveMillis - 1L))
    return "$start – $end"
}

fun parentMap(categories: List<CategoryEntity>): Map<String, String?> =
    categories.associate { it.id to it.parentId }

fun expenseEntries(
    records: List<RecordEntity>,
    splits: List<RecordSplitEntity>,
    fromMillis: Long,
    toExclusiveMillis: Long
): List<ExpenseEntry> {
    val splitsByRecord = splits.groupBy { it.recordId }
    val entries = ArrayList<ExpenseEntry>()
    for (record in records) {
        if (record.type != "EXPENSE" ||
            record.dateTime < fromMillis ||
            record.dateTime >= toExclusiveMillis
        ) {
            continue
        }
        entries.add(
            ExpenseEntry(
                amountMinor = record.amountMinor,
                categoryId = record.categoryId,
                subCategoryId = record.subCategoryId,
                splits = splitsByRecord[record.id].orEmpty()
                    .map { it.categoryId to it.amountMinor }
            )
        )
    }
    return entries
}

fun incomeMinorIn(records: List<RecordEntity>, from: Long, toExclusive: Long): Long {
    var total = 0L
    for (record in records) {
        if (record.type == "INCOME" &&
            record.dateTime >= from && record.dateTime < toExclusive
        ) {
            total += record.amountMinor
        }
    }
    return total
}

fun expenseMinorIn(records: List<RecordEntity>, from: Long, toExclusive: Long): Long {
    var total = 0L
    for (record in records) {
        if (record.type == "EXPENSE" &&
            record.dateTime >= from && record.dateTime < toExclusive
        ) {
            total += record.amountMinor
        }
    }
    return total
}

/**
 * Used amount per budget id, computing expense entries and the
 * category parent map once per distinct budget period instead
 * of once per budget (the list screens previously rescanned all
 * records+splits for every card and every alert check).
 */
fun usedMinorByBudget(
    budgets: List<BudgetEntity>,
    records: List<RecordEntity>,
    splits: List<RecordSplitEntity>,
    categories: List<CategoryEntity>
): Map<String, Long> {
    if (budgets.isEmpty()) return emptyMap()
    val parents = parentMap(categories)
    val entriesByPeriod =
        HashMap<Pair<Long, Long>, List<ExpenseEntry>>()
    val result = HashMap<String, Long>(budgets.size)
    for (budget in budgets) {
        val period = budget.periodStart to budget.periodEnd
        val entries = entriesByPeriod.getOrPut(period) {
            expenseEntries(records, splits, period.first, period.second)
        }
        result[budget.id] = BudgetUsage.usedMinor(
            entries,
            if (budget.scope == "CATEGORY") budget.categoryId else null,
            parents
        )
    }
    return result
}

/** Used amount of one budget from already-loaded records/splits. */
fun budgetUsedMinor(
    budget: BudgetEntity,
    records: List<RecordEntity>,
    splits: List<RecordSplitEntity>,
    categories: List<CategoryEntity>
): Long {
    val entries = expenseEntries(records, splits, budget.periodStart, budget.periodEnd)
    return BudgetUsage.usedMinor(
        entries,
        if (budget.scope == "CATEGORY") budget.categoryId else null,
        parentMap(categories)
    )
}

@Composable
fun budgetStatusColor(status: BudgetStatus): Color = when (status) {
    BudgetStatus.SAFE -> MaterialTheme.colorScheme.primary
    BudgetStatus.WARN -> HisabColors.Warning
    BudgetStatus.OVER -> HisabColors.ExpenseGraphic
}

fun budgetStatus(budget: BudgetEntity, usedMinor: Long): BudgetStatus =
    BudgetMath.status(usedMinor, budget.limitMinor, budget.alertAtPercent)

/** 8dp progress bar per Part 10.2 colour rules. */
@Composable
fun BudgetProgressBar(percentUsed: Double, status: BudgetStatus, modifier: Modifier = Modifier) {
    val fraction = (percentUsed / 100.0).coerceIn(0.0, 1.0).toFloat()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.outlineVariant)
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(budgetStatusColor(status))
            )
        }
    }
}

/** Progress ring for the overall budget card (Part 10.7). */
@Composable
fun BudgetRing(percentUsed: Double, status: BudgetStatus, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.outlineVariant
    val color = budgetStatusColor(status)
    val fraction = (percentUsed / 100.0).coerceIn(0.0, 1.0).toFloat()
    Canvas(modifier = modifier) {
        val stroke = 10.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (fraction > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

/** Average daily weekend/weekday expense over the given records. */
fun weekendAverages(
    records: List<RecordEntity>,
    weekendDays: Set<Int>,
    fromMillis: Long,
    toExclusiveMillis: Long
): Pair<Long, Long> {
    var weekendTotal = 0L
    var weekdayTotal = 0L
    val weekendDates = mutableSetOf<Long>()
    val weekdayDates = mutableSetOf<Long>()
    val cal = Calendar.getInstance()
    var day = startOfDayMillis(fromMillis)
    while (day < toExclusiveMillis) {
        cal.timeInMillis = day
        if (cal.get(Calendar.DAY_OF_WEEK) in weekendDays) weekendDates.add(day)
        else weekdayDates.add(day)
        day += 24L * 60 * 60 * 1000
    }
    for (record in records) {
        if (record.type != "EXPENSE") continue
        if (record.dateTime < fromMillis || record.dateTime >= toExclusiveMillis) continue
        cal.timeInMillis = record.dateTime
        if (cal.get(Calendar.DAY_OF_WEEK) in weekendDays) weekendTotal += record.amountMinor
        else weekdayTotal += record.amountMinor
    }
    val weekendAvg = if (weekendDates.isEmpty()) 0L else weekendTotal / weekendDates.size
    val weekdayAvg = if (weekdayDates.isEmpty()) 0L else weekdayTotal / weekdayDates.size
    return weekendAvg to weekdayAvg
}

fun startOfDayMillis(millis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = millis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}
