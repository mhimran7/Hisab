package com.hisabnest.app.ui.common

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.domain.LoanSchedule
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.ui.theme.HisabColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.TimeZone

/** Shared M5 building blocks for loans, EMI and credit cards. */

fun moneyText(minor: Long, currency: String, hidden: Boolean = false): String =
    Money(minor, currency).display(hidden)

fun percentText(percent: Double): String =
    String.format(java.util.Locale.US, "%.1f%%", percent)

/** Parse a typed percent like "12" or "12.5" into percent x100. */
fun parsePercentX100(text: String): Int? {
    val value = text.trim().toBigDecimalOrNull() ?: return null
    if (value.signum() < 0) return null
    return value.multiply(BigDecimal(100))
        .setScale(0, RoundingMode.HALF_UP)
        .toInt()
}

fun percentX100ToInput(x100: Int): String {
    if (x100 <= 0) return ""
    return BigDecimal(x100).divide(BigDecimal(100))
        .stripTrailingZeros().toPlainString()
}

@Composable
fun DebtCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier
                    .heightIn(min = Sizes.ListRowHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .pressClickable(onClick = onClick)
                else Modifier
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f, fill = false),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun ToggleRow(
    title: String,
    caption: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressToggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val filtered = input.filter { c -> c.isDigit() || c == '.' }
            // Reject a second decimal point instead of storing "1.2.3".
            if (filtered.count { it == '.' } <= 1) onValueChange(filtered)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun TextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it) } },
        modifier = modifier.fillMaxWidth()
    )
}

/** Principal (primary) vs interest (purple) split bar, kit 5.10. */
@Composable
fun PrincipalInterestBar(
    principalMinor: Long,
    interestMinor: Long,
    modifier: Modifier = Modifier
) {
    val total = principalMinor + interestMinor
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (total > 0L) {
            Row(Modifier.fillMaxWidth()) {
                val principalFraction =
                    (principalMinor.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                if (principalFraction > 0f) {
                    Box(
                        Modifier
                            .fillMaxWidth(principalFraction)
                            .height(10.dp)
                            .background(HisabColors.Primary)
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                        .background(HisabColors.Purple)
                )
            }
        }
    }
}

@Composable
fun SchedulePreview(
    schedule: LoanSchedule,
    startDate: Long,
    currency: String,
    hideBalance: Boolean,
    maxRows: Int = 24
) {
    Column {
        schedule.installments.take(maxRows).forEachIndexed { index, installment ->
            val due = LoanMath.installmentDue(startDate, index)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.installment_number, installment.no
                        ),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatDate(due) + " · " +
                            stringResource(R.string.principal_part) + " " +
                            moneyText(installment.principalMinor, currency, hideBalance) +
                            " · " + stringResource(R.string.interest_part) + " " +
                            moneyText(installment.interestMinor, currency, hideBalance) +
                            if (installment.feeMinor > 0) {
                                " · " + stringResource(R.string.fee_part) + " " +
                                    moneyText(installment.feeMinor, currency, hideBalance)
                            } else {
                                ""
                            },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = moneyText(installment.totalMinor, currency, hideBalance),
                    modifier = Modifier.weight(1f, fill = false),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
            }
            if (index != minOf(schedule.installments.size, maxRows) - 1) {
                RowDivider()
            }
        }
        if (schedule.installments.size > maxRows) {
            Text(
                text = "+${schedule.installments.size - maxRows}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDatePickerDialog(
    initialMillis: Long,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit
) {
    // DatePicker works in UTC; convert local date to UTC midnight.
    val local = Calendar.getInstance().apply { timeInMillis = initialMillis }
    val utcInitial = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            local.get(Calendar.YEAR),
            local.get(Calendar.MONTH),
            local.get(Calendar.DAY_OF_MONTH)
        )
    }.timeInMillis
    val state = rememberDatePickerState(initialSelectedDateMillis = utcInitial)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis
                    if (selected != null) {
                        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                            .apply { timeInMillis = selected }
                        val picked = Calendar.getInstance().apply {
                            clear()
                            set(
                                utc.get(Calendar.YEAR),
                                utc.get(Calendar.MONTH),
                                utc.get(Calendar.DAY_OF_MONTH),
                                9, 0, 0
                            )
                        }
                        onPick(picked.timeInMillis)
                    } else {
                        onDismiss()
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    stringResource(R.string.confirm),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    stringResource(R.string.cancel),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.adaptiveDialogSize(),
        title = {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            // AppAlertDialog scrolls its text area, so a long
            // message stays readable without an own scroll
            // (a nested one crashes: infinite height).
            Text(message)
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    confirmText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    stringResource(R.string.cancel),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
