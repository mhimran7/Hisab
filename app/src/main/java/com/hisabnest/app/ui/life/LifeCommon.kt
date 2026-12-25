package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.hisabnest.app.R
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.AppAlertDialog

/** Shared M10 life-screen building blocks (Part 10 language). */

@Composable
fun LifeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = if (onClick != null) {
            modifier.fillMaxWidth().pressClickable(onClick = onClick)
        } else {
            modifier.fillMaxWidth()
        },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun LifeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    numeric: Boolean = false,
    decimal: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                decimal -> KeyboardType.Decimal
                numeric -> KeyboardType.Number
                else -> KeyboardType.Text
            }
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun LifePickerRow(label: String, value: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().pressClickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = Sizes.RowHeight)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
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
fun LifeSwitchRow(
    title: String,
    description: String? = null,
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
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun AddIconButton(contentDescription: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(Sizes.IconButtonSize),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primary,
        border = cardBorder()
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(Sizes.IconButtonSize)) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    error: String? = null,
    confirmEnabled: Boolean = true
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(message)
                LifeErrorText(error)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
fun WalletPickerDialog(
    wallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onPick: (WalletWithBalance) -> Unit
) {
    PickerDialog(
        title = stringResource(R.string.choose_wallet),
        items = wallets,
        itemLabel = { it.wallet.name + " · " + it.wallet.currency },
        onDismiss = onDismiss,
        onPick = onPick
    )
}

@Composable
fun CategoryPickerDialog(
    categories: List<CategoryEntity>,
    type: String,
    onDismiss: () -> Unit,
    onPick: (CategoryEntity) -> Unit
) {
    val bangla = isBanglaLocale()
    val parents = categories.filter { it.type == type && it.parentId == null }
    val ordered = parents.flatMap { parent ->
        listOf(parent) + categories.filter { it.parentId == parent.id }
    }
    PickerDialog(
        title = stringResource(R.string.category),
        items = ordered,
        itemLabel = { category ->
            val prefix = if (category.parentId != null) "    " else ""
            prefix + category.displayName(bangla)
        },
        onDismiss = onDismiss,
        onPick = onPick
    )
}

@Composable
fun LifeErrorText(message: String?) {
    if (message != null) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
