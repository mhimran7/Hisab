package com.hisabnest.app.ui.calculators

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabnest.app.R
import com.hisabnest.app.domain.DpsMath
import com.hisabnest.app.domain.GoalMath
import com.hisabnest.app.domain.InterestType
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.ui.common.AmountField
import com.hisabnest.app.ui.common.DebtCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.NumberField
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.ToggleRow
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.parsePercentX100
import kotlin.math.ceil

/**
 * Finance calculators (M5). Every result uses the same exact math as
 * loans, EMI and DPS in the app (kit 3.7/3.9); nothing is estimated
 * with fake numbers.
 */
@Composable
fun CalculatorsScreen(
    hideBalance: Boolean,
    currency: String = "BDT",
    onBack: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf("EMI") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.calculators), onBack = onBack)
        FilterChipRow(
            options = listOf(
                "EMI" to stringResource(R.string.calc_emi),
                "LOAN" to stringResource(R.string.calc_loan_interest),
                "SETTLE" to stringResource(R.string.calc_settlement)
            ),
            selectedKey = if (tab in listOf("EMI", "LOAN", "SETTLE")) tab else "EMI",
            onSelect = { tab = it }
        )
        FilterChipRow(
            options = listOf(
                "DPS" to stringResource(R.string.calc_dps),
                "GOAL" to stringResource(R.string.calc_goal)
            ),
            selectedKey = if (tab in listOf("DPS", "GOAL")) tab else "",
            onSelect = { tab = it }
        )
        when (tab) {
            "LOAN" -> LoanInterestCalculator(hideBalance, currency)
            "SETTLE" -> SettlementCalculator(hideBalance, currency)
            "DPS" -> DpsCalculator(hideBalance, currency)
            "GOAL" -> GoalCalculator(hideBalance, currency)
            else -> EmiCalculator(hideBalance, currency)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EmiCalculator(hideBalance: Boolean, currency: String) {
    var amountText by rememberSaveable { mutableStateOf("100000") }
    var rateText by rememberSaveable { mutableStateOf("12") }
    var monthsText by rememberSaveable { mutableStateOf("12") }
    var feeText by rememberSaveable { mutableStateOf("") }
    var feeInFirstBill by rememberSaveable { mutableStateOf(false) }
    val amount = parseAmountMinor(amountText, currency)
    // No silent coercion: invalid input shows an error, not a 0/clamp.
    val rateParsed = parsePercentX100(rateText)
    val rateValid = rateParsed != null && rateParsed <= 10_000
    val rate = rateParsed ?: 0
    val monthsParsed = monthsText.toIntOrNull()
    val monthsValid = monthsParsed != null && monthsParsed in 1..360
    val months = monthsParsed ?: 0
    val feeParsed = if (feeText.isBlank()) 0L else {
        parseAmountMinor(feeText, currency)
    }
    val fee = feeParsed ?: 0L
    AmountField(
        amountText, { amountText = it }, stringResource(R.string.emi_amount),
        errorText = if (amountText.isNotBlank() && amount == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    NumberField(
        rateText, { rateText = it }, stringResource(R.string.annual_rate),
        errorText = if (!rateValid) {
            stringResource(R.string.invalid_number)
        } else {
            null
        }
    )
    NumberField(
        monthsText, { monthsText = it.filter { c -> c.isDigit() } },
        stringResource(R.string.tenure_months),
        errorText = if (!monthsValid) {
            stringResource(R.string.months_range_error)
        } else {
            null
        }
    )
    AmountField(
        feeText, { feeText = it }, stringResource(R.string.processing_fee),
        errorText = if (feeParsed == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    if (fee > 0) {
        ToggleRow(
            title = stringResource(R.string.fee_in_first_bill),
            caption = stringResource(R.string.fee_upfront_caption),
            checked = feeInFirstBill,
            onCheckedChange = { feeInFirstBill = it }
        )
    }
    if (amount == null || !monthsValid || !rateValid || feeParsed == null) {
        Text(
            text = stringResource(R.string.enter_values),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val flat = LoanMath.schedule(
        amount, rate, months, InterestType.FLAT, fee, feeInFirstBill
    )
    val reducing = LoanMath.schedule(
        amount, rate, months, InterestType.REDUCING, fee, feeInFirstBill
    )
    DebtCard {
        SectionHeader(stringResource(R.string.flat_vs_reducing))
        SummaryRow(
            stringResource(R.string.interest_flat) + " · " +
                stringResource(R.string.monthly_installment),
            moneyText(flat.monthlyEmiMinor, currency, hideBalance),
            bold = true
        )
        SummaryRow(
            stringResource(R.string.interest_flat) + " · " +
                stringResource(R.string.total_interest),
            moneyText(flat.totalInterestMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.interest_flat) + " · " +
                stringResource(R.string.total_payable),
            moneyText(flat.totalPayableMinor, currency, hideBalance)
        )
        Spacer(Modifier.height(8.dp))
        SummaryRow(
            stringResource(R.string.interest_reducing) + " · " +
                stringResource(R.string.monthly_installment),
            moneyText(reducing.monthlyEmiMinor, currency, hideBalance),
            bold = true
        )
        SummaryRow(
            stringResource(R.string.interest_reducing) + " · " +
                stringResource(R.string.total_interest),
            moneyText(reducing.totalInterestMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.interest_reducing) + " · " +
                stringResource(R.string.total_payable),
            moneyText(reducing.totalPayableMinor, currency, hideBalance)
        )
    }
}

@Composable
private fun LoanInterestCalculator(hideBalance: Boolean, currency: String) {
    var amountText by rememberSaveable { mutableStateOf("100000") }
    var rateText by rememberSaveable { mutableStateOf("12") }
    var monthsText by rememberSaveable { mutableStateOf("12") }
    var interestType by rememberSaveable { mutableStateOf("REDUCING") }
    val amount = parseAmountMinor(amountText, currency)
    val rateParsed = parsePercentX100(rateText)
    val rateValid = rateParsed != null && rateParsed <= 10_000
    val rate = rateParsed ?: 0
    val monthsParsed = monthsText.toIntOrNull()
    val monthsValid = monthsParsed != null && monthsParsed in 1..360
    val months = monthsParsed ?: 0
    AmountField(
        amountText, { amountText = it },
        stringResource(R.string.principal_amount),
        errorText = if (amountText.isNotBlank() && amount == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    NumberField(
        rateText, { rateText = it }, stringResource(R.string.annual_rate),
        errorText = if (!rateValid) {
            stringResource(R.string.invalid_number)
        } else {
            null
        }
    )
    NumberField(
        monthsText, { monthsText = it.filter { c -> c.isDigit() } },
        stringResource(R.string.duration_months),
        errorText = if (!monthsValid) {
            stringResource(R.string.months_range_error)
        } else {
            null
        }
    )
    FilterChipRow(
        options = listOf(
            "NONE" to stringResource(R.string.interest_none),
            "FLAT" to stringResource(R.string.interest_flat),
            "REDUCING" to stringResource(R.string.interest_reducing)
        ),
        selectedKey = interestType,
        onSelect = { interestType = it }
    )
    if (amount == null || !monthsValid || !rateValid) {
        Text(
            text = stringResource(R.string.enter_values),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val schedule = LoanMath.schedule(
        amount, rate, months, LoanMath.interestTypeOf(interestType)
    )
    DebtCard {
        SummaryRow(
            stringResource(R.string.monthly_installment),
            moneyText(schedule.monthlyEmiMinor, currency, hideBalance),
            bold = true
        )
        SummaryRow(
            stringResource(R.string.total_interest),
            moneyText(schedule.totalInterestMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.total_payable),
            moneyText(schedule.totalPayableMinor, currency, hideBalance),
            bold = true
        )
        schedule.installments.firstOrNull()?.let { first ->
            SummaryRow(
                stringResource(R.string.installment_number, 1) + " · " +
                    stringResource(R.string.interest_part),
                moneyText(first.interestMinor, currency, hideBalance)
            )
            SummaryRow(
                stringResource(R.string.installment_number, 1) + " · " +
                    stringResource(R.string.principal_part),
                moneyText(first.principalMinor, currency, hideBalance)
            )
        }
        schedule.installments.lastOrNull()?.let { last ->
            SummaryRow(
                stringResource(R.string.installment_number, last.no),
                moneyText(last.totalMinor, currency, hideBalance)
            )
        }
    }
}

@Composable
private fun SettlementCalculator(hideBalance: Boolean, currency: String) {
    var remainingText by rememberSaveable { mutableStateOf("50000") }
    var rateText by rememberSaveable { mutableStateOf("12") }
    var daysText by rememberSaveable { mutableStateOf("15") }
    var remainingInterestText by rememberSaveable { mutableStateOf("") }
    var feeFixedText by rememberSaveable { mutableStateOf("") }
    var feePercentText by rememberSaveable { mutableStateOf("1") }
    var interestType by rememberSaveable { mutableStateOf("REDUCING") }
    var rebate by rememberSaveable { mutableStateOf(false) }
    val remaining = parseAmountMinor(remainingText, currency)
    val rateParsed = parsePercentX100(rateText)
    val rateValid = rateParsed != null && rateParsed <= 10_000
    val rate = rateParsed ?: 0
    val daysParsed = daysText.toIntOrNull()
    val daysValid = daysParsed != null && daysParsed in 0..366
    val days = daysParsed ?: 0
    val remainingInterestParsed = if (remainingInterestText.isBlank()) 0L else {
        parseAmountMinor(remainingInterestText, currency)
    }
    val remainingInterest = remainingInterestParsed ?: 0L
    val feeFixedParsed = if (feeFixedText.isBlank()) 0L else {
        parseAmountMinor(feeFixedText, currency)
    }
    val feeFixed = feeFixedParsed ?: 0L
    val feePercentParsed = if (feePercentText.isBlank()) 0 else {
        parsePercentX100(feePercentText)
    }
    val feePercentValid = feePercentParsed != null &&
        feePercentParsed <= 10_000
    val feePercent = feePercentParsed ?: 0
    AmountField(
        remainingText, { remainingText = it },
        stringResource(R.string.remaining_principal),
        errorText = if (remainingText.isNotBlank() && remaining == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    NumberField(
        rateText, { rateText = it }, stringResource(R.string.annual_rate),
        errorText = if (!rateValid) {
            stringResource(R.string.invalid_number)
        } else {
            null
        }
    )
    NumberField(
        daysText, { daysText = it.filter { c -> c.isDigit() } },
        stringResource(R.string.days_since_installment),
        errorText = if (!daysValid) {
            stringResource(R.string.invalid_number)
        } else {
            null
        }
    )
    FilterChipRow(
        options = listOf(
            "FLAT" to stringResource(R.string.interest_flat),
            "REDUCING" to stringResource(R.string.interest_reducing)
        ),
        selectedKey = interestType,
        onSelect = { interestType = it }
    )
    if (interestType == "FLAT") {
        AmountField(
            remainingInterestText, { remainingInterestText = it },
            stringResource(R.string.remaining_interest),
            errorText = if (remainingInterestParsed == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        ToggleRow(
            title = stringResource(R.string.rebate_flat_interest),
            caption = stringResource(R.string.rebate_flat_caption),
            checked = rebate,
            onCheckedChange = { rebate = it }
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AmountField(
            feeFixedText, { feeFixedText = it },
            stringResource(R.string.fee_fixed_amount),
            modifier = Modifier.weight(1f),
            errorText = if (feeFixedParsed == null) {
                stringResource(R.string.enter_valid_amount)
            } else {
                null
            }
        )
        NumberField(
            feePercentText, { feePercentText = it },
            stringResource(R.string.fee_percent),
            modifier = Modifier.weight(1f),
            errorText = if (!feePercentValid) {
                stringResource(R.string.invalid_number)
            } else {
                null
            }
        )
    }
    if (remaining == null || !rateValid || !daysValid ||
        remainingInterestParsed == null || feeFixedParsed == null ||
        !feePercentValid
    ) {
        Text(
            text = stringResource(R.string.enter_values),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val quote = LoanMath.earlySettlement(
        remainingPrincipalMinor = remaining,
        annualRatePercentX100 = rate,
        interestType = LoanMath.interestTypeOf(interestType),
        daysSinceLastInstallment = days,
        remainingScheduledInterestMinor = remainingInterest,
        rebateUnearnedFlatInterest = rebate,
        feeFixedMinor = feeFixed,
        feePercentX100 = feePercent
    )
    DebtCard {
        SectionHeader(stringResource(R.string.settle_summary))
        SummaryRow(
            stringResource(R.string.remaining_principal),
            moneyText(quote.principalMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.prorated_interest),
            moneyText(quote.interestMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.settlement_fee),
            moneyText(quote.feeMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.settlement_total),
            moneyText(quote.totalMinor, currency, hideBalance),
            bold = true
        )
    }
}

@Composable
private fun DpsCalculator(hideBalance: Boolean, currency: String) {
    var installmentText by rememberSaveable { mutableStateOf("5000") }
    var monthsText by rememberSaveable { mutableStateOf("60") }
    var rateText by rememberSaveable { mutableStateOf("8") }
    var mode by rememberSaveable { mutableStateOf("SIMPLE") }
    val installment = parseAmountMinor(installmentText, currency)
    val monthsParsed = monthsText.toIntOrNull()
    val monthsValid = monthsParsed != null && monthsParsed in 1..360
    val months = monthsParsed ?: 0
    val rateParsed = parsePercentX100(rateText)
    val rateValid = rateParsed != null && rateParsed <= 10_000
    val rate = rateParsed ?: 0
    AmountField(
        installmentText, { installmentText = it },
        stringResource(R.string.dps_installment_amount),
        errorText = if (installmentText.isNotBlank() &&
            installment == null
        ) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    NumberField(
        monthsText, { monthsText = it.filter { c -> c.isDigit() } },
        stringResource(R.string.dps_months),
        errorText = if (!monthsValid) {
            stringResource(R.string.months_range_error)
        } else {
            null
        }
    )
    NumberField(
        rateText, { rateText = it }, stringResource(R.string.dps_rate),
        errorText = if (!rateValid) {
            stringResource(R.string.invalid_number)
        } else {
            null
        }
    )
    FilterChipRow(
        options = listOf(
            "SIMPLE" to stringResource(R.string.dps_simple),
            "QUARTERLY" to stringResource(R.string.dps_quarterly)
        ),
        selectedKey = mode,
        onSelect = { mode = it }
    )
    if (installment == null || !monthsValid || !rateValid) {
        Text(
            text = stringResource(R.string.enter_values),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val maturity = if (mode == "QUARTERLY") {
        DpsMath.maturityQuarterly(installment, months, rate)
    } else {
        DpsMath.maturitySimple(installment, months, rate)
    }
    DebtCard {
        SummaryRow(
            stringResource(R.string.dps_total_deposited_label),
            moneyText(maturity.totalDepositedMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.dps_interest_earned_label),
            moneyText(maturity.interestMinor, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.dps_maturity_value_label),
            moneyText(maturity.maturityMinor, currency, hideBalance),
            bold = true
        )
    }
}

@Composable
private fun GoalCalculator(hideBalance: Boolean, currency: String) {
    var targetText by rememberSaveable { mutableStateOf("100000") }
    var savedText by rememberSaveable { mutableStateOf("") }
    var monthsText by rememberSaveable { mutableStateOf("12") }
    val target = parseAmountMinor(targetText, currency)
    val savedParsed = if (savedText.isBlank()) 0L else {
        parseAmountMinor(savedText, currency)
    }
    val saved = savedParsed ?: 0L
    val monthsParsed = monthsText.toIntOrNull()
    val monthsValid = monthsParsed != null && monthsParsed in 1..360
    val months = monthsParsed ?: 0
    AmountField(
        targetText, { targetText = it }, stringResource(R.string.goal_target),
        errorText = if (targetText.isNotBlank() && target == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    AmountField(
        savedText, { savedText = it }, stringResource(R.string.already_saved),
        errorText = if (savedParsed == null) {
            stringResource(R.string.enter_valid_amount)
        } else {
            null
        }
    )
    NumberField(
        monthsText, { monthsText = it.filter { c -> c.isDigit() } },
        stringResource(R.string.duration_months),
        errorText = if (!monthsValid) {
            stringResource(R.string.months_range_error)
        } else {
            null
        }
    )
    if (target == null || !monthsValid || savedParsed == null) {
        Text(
            text = stringResource(R.string.enter_values),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val remaining = GoalMath.remainingMinor(saved, target)
    val perMonth = ceil(remaining.toDouble() / months.toDouble()).toLong()
    val perDay = ceil(remaining.toDouble() / (months * 30.44)).toLong()
    DebtCard {
        SummaryRow(
            stringResource(R.string.goal_remaining_label),
            moneyText(remaining, currency, hideBalance),
            bold = true
        )
        SummaryRow(
            stringResource(R.string.needed_per_month),
            moneyText(perMonth, currency, hideBalance)
        )
        SummaryRow(
            stringResource(R.string.needed_per_day),
            moneyText(perDay, currency, hideBalance)
        )
    }
}
