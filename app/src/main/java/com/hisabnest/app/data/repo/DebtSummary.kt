package com.hisabnest.app.data.repo

import com.hisabnest.app.data.local.CardProfileEntity
import com.hisabnest.app.data.local.EmiInstallmentEntity
import com.hisabnest.app.data.local.EmiPlanEntity
import com.hisabnest.app.data.local.LoanEntity
import com.hisabnest.app.data.local.LoanPaymentEntity
import com.hisabnest.app.domain.CardMath
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.domain.LoanSchedule
import kotlin.math.max

/**
 * Derived debt figures for loans, EMI plans and credit cards (M5).
 * Nothing here is stored; everything is computed from entities so the
 * numbers can never drift from the records.
 */

data class LoanSummary(
    val loan: LoanEntity,
    val schedule: LoanSchedule?,
    val addedMoreMinor: Long,
    val principalPaidMinor: Long,
    val interestPaidMinor: Long,
    val feePaidMinor: Long,
    val totalPaidMinor: Long,
    val outstandingPrincipalMinor: Long,
    val totalInterestMinor: Long,
    val interestRemainingMinor: Long,
    val interestDueMinor: Long,
    val feeDueMinor: Long,
    val percentPaid: Double,
    val nextDueMillis: Long?,
    val nextInstallmentMinor: Long,
    val installmentsDueCount: Int
) {
    val isActive: Boolean get() = loan.status == "ACTIVE"
    val remainingTotalMinor: Long
        get() = outstandingPrincipalMinor + interestRemainingMinor + feeDueMinor
}

fun loanSummary(
    loan: LoanEntity,
    payments: List<LoanPaymentEntity>,
    nowMillis: Long = System.currentTimeMillis()
): LoanSummary {
    val own = payments.filter { it.loanId == loan.id && it.deletedAt == null }
    val addedMore = own.filter { it.kind == "ADD_MORE" }.sumOf { it.amountMinor }
    val pays = own.filter { it.kind != "ADD_MORE" }
    val principalPaid = pays.sumOf { it.principalPartMinor }
    val interestPaid = pays.sumOf { it.interestPartMinor }
    val feePaid = pays.sumOf { it.feePartMinor }
    val type = LoanMath.interestTypeOf(loan.interestType)
    val schedule = if (loan.months > 0) {
        LoanMath.schedule(
            principalMinor = loan.principalMinor,
            annualRatePercentX100 = loan.annualRatePercentX100,
            months = loan.months,
            interestType = type,
            processingFeeMinor = loan.processingFeeMinor,
            feeInFirstBill = loan.feeInFirstBill
        )
    } else {
        null
    }
    val totalInterest = schedule?.totalInterestMinor ?: 0L
    val outstanding = max(0L, loan.principalMinor + addedMore - principalPaid)
    val interestRemaining = max(0L, totalInterest - interestPaid)
    // Interest due = scheduled interest of installments already due,
    // minus what has been paid toward interest.
    var dueCount = 0
    var interestDueScheduled = 0L
    var nextDue: Long? = null
    var nextAmount = 0L
    if (schedule != null) {
        for ((index, installment) in schedule.installments.withIndex()) {
            val due = LoanMath.installmentDue(loan.startDate, index)
            if (due <= nowMillis) {
                dueCount++
                interestDueScheduled += installment.interestMinor
            } else if (nextDue == null) {
                nextDue = due
                nextAmount = installment.totalMinor
            }
        }
    }
    val interestDue = max(0L, interestDueScheduled - interestPaid)
    val feeDue = if (loan.feeInFirstBill) {
        max(0L, loan.processingFeeMinor - feePaid)
    } else {
        0L
    }
    val totalObligation = loan.principalMinor + addedMore + totalInterest +
        if (loan.feeInFirstBill) loan.processingFeeMinor else 0L
    val totalPaid = principalPaid + interestPaid + feePaid
    val percent = if (totalObligation > 0L) {
        (totalPaid.toDouble() / totalObligation.toDouble() * 100.0).coerceIn(0.0, 100.0)
    } else {
        100.0
    }
    return LoanSummary(
        loan = loan,
        schedule = schedule,
        addedMoreMinor = addedMore,
        principalPaidMinor = principalPaid,
        interestPaidMinor = interestPaid,
        feePaidMinor = feePaid,
        totalPaidMinor = totalPaid,
        outstandingPrincipalMinor = outstanding,
        totalInterestMinor = totalInterest,
        interestRemainingMinor = interestRemaining,
        interestDueMinor = interestDue,
        feeDueMinor = feeDue,
        percentPaid = percent,
        nextDueMillis = if (loan.status == "ACTIVE") nextDue else null,
        nextInstallmentMinor = nextAmount,
        installmentsDueCount = dueCount
    )
}

data class EmiSummary(
    val plan: EmiPlanEntity,
    val installments: List<EmiInstallmentEntity>,
    val paidCount: Int,
    val paidMinor: Long,
    val remainingPrincipalMinor: Long,
    val remainingTotalMinor: Long,
    val nextInstallment: EmiInstallmentEntity?,
    val percentPaid: Double
)

fun emiSummary(
    plan: EmiPlanEntity,
    installments: List<EmiInstallmentEntity>
): EmiSummary {
    val own = installments
        .filter { it.planId == plan.id && it.deletedAt == null }
        .sortedBy { it.no }
    val paid = own.filter { it.status == "PAID" }
    val upcoming = own.filter { it.status == "UPCOMING" }
    val total = own.filter { it.status != "CANCELLED" }
        .sumOf { it.principalMinor + it.interestMinor + it.feeMinor }
    val paidMinor = paid.sumOf { it.principalMinor + it.interestMinor + it.feeMinor }
    return EmiSummary(
        plan = plan,
        installments = own,
        paidCount = paid.size,
        paidMinor = paidMinor,
        remainingPrincipalMinor = upcoming.sumOf { it.principalMinor },
        remainingTotalMinor = upcoming.sumOf {
            it.principalMinor + it.interestMinor + it.feeMinor
        },
        nextInstallment = upcoming.minByOrNull { it.dueDate },
        percentPaid = if (total > 0L) {
            (paidMinor.toDouble() / total.toDouble() * 100.0).coerceIn(0.0, 100.0)
        } else {
            100.0
        }
    )
}

data class CardSummary(
    val profile: CardProfileEntity,
    val walletName: String,
    val balanceMinor: Long,
    val usedMinor: Long,
    val availableMinor: Long,
    val utilizationPercent: Double,
    val statementMinor: Long,
    val statementIsEntered: Boolean,
    val minDueMinor: Long,
    val nextDueMillis: Long,
    val lastBillingMillis: Long
)

fun cardSummary(
    profile: CardProfileEntity,
    walletName: String,
    balanceMinor: Long,
    computedStatementMinor: Long,
    nowMillis: Long = System.currentTimeMillis()
): CardSummary {
    val used = max(0L, -balanceMinor)
    val entered = profile.lastStatementMinor
    val statement = entered ?: max(0L, computedStatementMinor)
    return CardSummary(
        profile = profile,
        walletName = walletName,
        balanceMinor = balanceMinor,
        usedMinor = used,
        availableMinor = CardMath.availableCreditMinor(used, profile.creditLimitMinor),
        utilizationPercent = CardMath.utilizationPercent(used, profile.creditLimitMinor),
        statementMinor = statement,
        statementIsEntered = entered != null,
        minDueMinor = CardMath.minDueMinor(
            statement, profile.minDuePercentX100, profile.minDueFloorMinor
        ),
        nextDueMillis = CardMath.nextDayOfMonth(profile.dueDay, nowMillis),
        lastBillingMillis = CardMath.lastDayOfMonth(profile.billingDay, nowMillis)
    )
}

/**
 * Monthly debt payment load (EMI installments + taken-loan installments
 * + card minimum dues) for the health jar debt-to-income component.
 * One currency only; other currencies are ignored, like Home totals.
 */
fun monthlyDebtPaymentMinor(
    loans: List<LoanSummary>,
    emis: List<EmiSummary>,
    cards: List<CardSummary>,
    currency: String
): Long {
    val loanPart = loans
        .filter { it.isActive && it.loan.direction == "TAKEN" && it.loan.currency == currency }
        .sumOf { it.schedule?.monthlyEmiMinor ?: 0L }
    val emiPart = emis
        .filter { it.plan.status == "ACTIVE" && it.plan.currency == currency }
        .sumOf { it.plan.monthlyEmiMinor }
    val cardPart = cards
        .filter { it.profile.currency == currency }
        .sumOf { it.minDueMinor }
    return loanPart + emiPart + cardPart
}
