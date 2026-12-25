package com.hisabnest.app.ui.common

import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.RecordSplitEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.CycleRange
import com.hisabnest.app.domain.Forecast
import com.hisabnest.app.domain.ForecastMath
import com.hisabnest.app.domain.HealthMath
import com.hisabnest.app.domain.HealthScore
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.domain.SmartPlanMath
import com.hisabnest.app.ui.budgets.budgetUsedMinor
import com.hisabnest.app.ui.budgets.expenseMinorIn
import com.hisabnest.app.ui.budgets.incomeMinorIn
import com.hisabnest.app.ui.budgets.weekendAverages

data class CycleInsights(
    val forecast: Forecast,
    val health: HealthScore,
    val hasBudget: Boolean,
    val weekendDailyAverageMinor: Long,
    val weekdayDailyAverageMinor: Long,
    val weekendCapMinor: Long?,
    val averageIncomeMinor: Long,
    val monthlyDebtPaymentMinor: Long = 0L,
    val debtToIncomeRatio: Double = 0.0,
    val hasDebt: Boolean = false,
    // False until there is a visible wallet AND at least one
    // income/expense record this cycle. Without that the health
    // score is only default points (no-budget half + no-debt
    // full = 35), so the UI shows a setup state instead.
    val hasHealthData: Boolean = false
)

/**
 * Forecast (kit 3.10) and health jar (kit 3.11) for the current cycle,
 * shared by Home dashboard cards and Stats. [records] must cover at
 * least the previous 3 cycles plus the current cycle, one currency.
 * Expected recurring income is the average income of the previous
 * 3 cycles. Debt-to-income (M5) is the monthly debt payment load
 * (EMI + taken-loan installments + card minimum dues) over the
 * average monthly income, falling back to this cycle's income.
 */
fun computeCycleInsights(
    records: List<RecordEntity>,
    splits: List<RecordSplitEntity>,
    categories: List<CategoryEntity>,
    budgets: List<BudgetEntity>,
    wallets: List<WalletWithBalance>,
    currency: String,
    cycle: CycleRange,
    cycleStartDay: Int,
    weekendDays: Set<Int>,
    totalBalanceMinor: Long,
    nowMillis: Long,
    remainingPlannedBillsMinor: Long = 0L,
    monthlyDebtPaymentMinor: Long = 0L,
    hasDebt: Boolean = false
): CycleInsights {
    val historyStart = MonthlyCycle.shift(cycle, cycleStartDay, -3).startMillis
    val incomeSoFar = incomeMinorIn(records, cycle.startMillis, cycle.endExclusiveMillis)
    val spentSoFar = expenseMinorIn(records, cycle.startMillis, cycle.endExclusiveMillis)
    val averageIncome = incomeMinorIn(records, historyStart, cycle.startMillis) / 3
    val averageExpense = expenseMinorIn(records, historyStart, cycle.startMillis) / 3

    val forecast = ForecastMath.forecast(
        spentSoFarMinor = spentSoFar,
        incomeSoFarMinor = incomeSoFar,
        currentTotalBalanceMinor = totalBalanceMinor,
        daysElapsed = cycle.daysElapsed(nowMillis),
        daysTotal = cycle.daysTotal(),
        remainingPlannedBillsMinor = remainingPlannedBillsMinor,
        expectedRecurringIncomeMinor = averageIncome
    )

    val cycleBudgets = budgets.filter {
        it.periodStart == cycle.startMillis && it.currency == currency
    }
    val adherence = if (cycleBudgets.isEmpty()) {
        0.5
    } else {
        cycleBudgets.map { budget ->
            val used = budgetUsedMinor(budget, records, splits, categories)
            if (used <= budget.limitMinor) 1.0
            else {
                val overRatio = BudgetMath.overspentByMinor(used, budget.limitMinor)
                    .toDouble() / budget.limitMinor.toDouble()
                (1.0 - overRatio).coerceIn(0.0, 1.0)
            }
        }.average()
    }
    val savingsBalance = wallets
        .filter { it.wallet.type == "SAVINGS" && it.wallet.currency == currency && !it.wallet.hidden }
        .sumOf { it.balanceMinor }
    val monthlyExpenseBase = when {
        averageExpense > 0L -> averageExpense
        spentSoFar > 0L -> spentSoFar
        else -> 0L
    }
    val emergencyMonths = if (monthlyExpenseBase > 0L) {
        savingsBalance.toDouble() / monthlyExpenseBase.toDouble()
    } else 0.0
    val incomeBase = when {
        averageIncome > 0L -> averageIncome
        incomeSoFar > 0L -> incomeSoFar
        else -> 0L
    }
    val debtRatio = when {
        monthlyDebtPaymentMinor <= 0L -> 0.0
        incomeBase > 0L ->
            monthlyDebtPaymentMinor.toDouble() / incomeBase.toDouble()
        else -> 1.0
    }
    val health = HealthMath.score(
        incomeMinor = incomeSoFar,
        expenseMinor = spentSoFar,
        budgetAdherence = adherence,
        debtToIncomeRatio = debtRatio,
        emergencyFundMonths = emergencyMonths
    )

    val weekendFrom = nowMillis - 28L * 24 * 60 * 60 * 1000
    val (weekendAvg, weekdayAvg) = weekendAverages(records, weekendDays, weekendFrom, nowMillis + 1L)
    return CycleInsights(
        forecast = forecast,
        health = health,
        hasBudget = cycleBudgets.isNotEmpty(),
        weekendDailyAverageMinor = weekendAvg,
        weekdayDailyAverageMinor = weekdayAvg,
        weekendCapMinor = SmartPlanMath.weekendCapMinor(weekendAvg, weekdayAvg),
        averageIncomeMinor = averageIncome,
        monthlyDebtPaymentMinor = monthlyDebtPaymentMinor,
        debtToIncomeRatio = debtRatio,
        hasDebt = hasDebt,
        hasHealthData = wallets.any { !it.wallet.hidden } &&
            (incomeSoFar > 0L || spentSoFar > 0L)
    )
}
