package com.hisabnest.app.ui.manage

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.DeletedRecordEntity
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
private fun Header(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(Sizes.IconButtonSize),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            IconButton(onClick = onBack, modifier = Modifier.size(Sizes.IconButtonSize)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier.padding(start = 12.dp),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun TemplatesScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onUseTemplate: (String) -> Unit,
    onDeleted: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val actionFailed = stringResource(R.string.action_failed)
    var deletingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val templates by financeViewModel.templates.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()

    CuedLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item {
            Spacer(Modifier.height(16.dp))
            Header(stringResource(R.string.templates), onBack)
            Spacer(Modifier.height(8.dp))
        }
        if (templates.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ContentCopy,
                    title = stringResource(R.string.no_templates),
                    message = stringResource(R.string.no_templates_message)
                )
            }
        }
        items(templates, key = { it.id }, contentType = { "templates" }) { template ->
            val wallet = wallets.firstOrNull { it.wallet.id == template.walletId }?.wallet
            val category = categories.firstOrNull { it.id == template.categoryId }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onUseTemplate(template.id) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listOfNotNull(
                                template.type.lowercase()
                                    .replaceFirstChar { it.uppercase() },
                                wallet?.name,
                                category?.name,
                                template.note.ifBlank { null }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (template.amountMinor > 0) {
                        Text(
                            text = when (template.type) {
                                "INCOME" -> "+ "
                                "EXPENSE" -> "− "
                                else -> ""
                            } + Money(template.amountMinor, template.currency)
                                .display(hideBalance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (template.type) {
                                "INCOME" -> HisabColors.Income
                                "TRANSFER" -> HisabColors.Transfer
                                else -> HisabColors.Expense
                            }
                        )
                    }
                    IconButton(
                        enabled = template.id !in deletingIds,
                        onClick = {
                            deletingIds = deletingIds + template.id
                            financeViewModel.deleteTemplate(template.id) { ok ->
                                deletingIds = deletingIds - template.id
                                if (ok) onDeleted()
                                else onMessage(actionFailed)
                            }
                        },
                        modifier = Modifier.size(Sizes.IconButtonSize)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun TrashScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onRestored: () -> Unit,
    onRestoreFailed: () -> Unit,
    onPermanentlyDeleted: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val trash by financeViewModel.trash.collectAsStateWithLifecycle()
    val actionFailed = stringResource(R.string.action_failed)
    var busyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var deleting by remember { mutableStateOf<DeletedRecordEntity?>(null) }

    CuedLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item {
            Spacer(Modifier.height(16.dp))
            Header(stringResource(R.string.trash), onBack)
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.trash_count, trash.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.trash_auto_delete),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        if (trash.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.DeleteOutline,
                    title = stringResource(R.string.trash_empty),
                    message = stringResource(R.string.trash_empty_message)
                )
            }
        }
        items(trash, key = { it.id }, contentType = { "trash" }) { item ->
            val daysLeft = ((item.deletedAt + 30L * 24 * 60 * 60 * 1000 -
                System.currentTimeMillis()) / (24L * 60 * 60 * 1000))
                .toInt().coerceAtLeast(0)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    when (item.type) {
                                        "INCOME" -> R.string.fab_income
                                        "TRANSFER_IN" -> R.string.transfer_in
                                        "TRANSFER_OUT" -> R.string.transfer_out
                                        "TRANSFER" -> R.string.fab_transfer
                                        else -> R.string.fab_expense
                                    }
                                ) + " · " + formatDateTime(item.deletedAt) +
                                    " · " + stringResource(
                                        R.string.trash_days_left, daysLeft
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = when (item.type) {
                                "INCOME", "TRANSFER_IN" -> "+ "
                                "EXPENSE", "TRANSFER_OUT" -> "− "
                                else -> ""
                            } + Money(item.amountMinor, item.currency)
                                .display(hideBalance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (item.type) {
                                "INCOME", "TRANSFER_IN" -> HisabColors.Income
                                "TRANSFER" -> HisabColors.Transfer
                                else -> HisabColors.Expense
                            }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = item.id !in busyIds,
                            onClick = {
                                busyIds = busyIds + item.id
                                financeViewModel.restoreTrash(item.id) { ok ->
                                    busyIds = busyIds - item.id
                                    if (ok) onRestored() else onRestoreFailed()
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestoreFromTrash,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.restore))
                        }
                        OutlinedButton(
                            onClick = { deleting = item },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.delete_permanently),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    deleting?.let { item ->
        AppAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_permanently_title)) },
            text = { Text(stringResource(R.string.delete_permanently_message)) },
            confirmButton = {
                TextButton(
                    enabled = item.id !in busyIds,
                    onClick = {
                        busyIds = busyIds + item.id
                        financeViewModel.deleteTrashForever(item.id) { ok ->
                            busyIds = busyIds - item.id
                            if (ok) {
                                deleting = null
                                onPermanentlyDeleted()
                            } else {
                                onMessage(actionFailed)
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        text = stringResource(R.string.delete_permanently),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}
