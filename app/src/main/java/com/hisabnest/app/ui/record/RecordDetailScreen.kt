package com.hisabnest.app.ui.record

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider

import com.hisabnest.app.ui.common.verticalScrollWithCue
import com.hisabnest.app.ui.common.pressClickable

import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.repo.RecordBundle
import com.hisabnest.app.data.repo.RecordDeleteBlock
import com.hisabnest.app.data.repo.isManagedRecordSource
import com.hisabnest.app.data.repo.isUserDeletableSource
import com.hisabnest.app.ui.common.recordDeleteBlockMessageRes
import com.hisabnest.app.data.repo.isUserEditableSource
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun RecordDetailScreen(
    financeViewModel: FinanceViewModel,
    recordId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: (List<String>) -> Unit,
    onDuplicated: () -> Unit,
    onConvertToEmi: (String) -> Unit = {},
    onViewEmi: (String) -> Unit = {},
    onReceipts: () -> Unit = {},
    lifeViewModel: com.hisabnest.app.ui.life.LifeViewModel =
        androidx.hilt.navigation.compose.hiltViewModel()
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val labels by financeViewModel.labels.collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    val places by lifeViewModel.places.collectAsStateWithLifecycle()
    val receipts by lifeViewModel.receipts.collectAsStateWithLifecycle()
    var actionError by remember { mutableStateOf<String?>(null) }
    var duplicating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val actionFailedMessage = stringResource(R.string.action_failed)
    val context = LocalContext.current
    val receiptPicker = androidx.activity.compose
        .rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                lifeViewModel.attachReceipt(uri, recordId) { ok ->
                    actionError = if (ok) null else actionFailedMessage
                }
            }
        }
    val isBangla = isBanglaLocale()
    var bundle by remember { mutableStateOf<RecordBundle?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    LaunchedEffect(recordId) {
        bundle = financeViewModel.getRecordBundle(recordId)
        loaded = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                text = stringResource(R.string.record_details),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        actionError?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (!loaded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            return@Column
        }
        val current = bundle
        if (current == null) {
            Text(
                text = stringResource(R.string.item_not_found),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }
        val record = current.record
        val wallet = wallets.firstOrNull { it.wallet.id == record.walletId }?.wallet
        val toWallet = wallets.firstOrNull { it.wallet.id == record.toWalletId }?.wallet
        val category = categories.firstOrNull { it.id == record.categoryId }
        val subCategory = categories.firstOrNull { it.id == record.subCategoryId }
        val amountColor = when {
            record.type == "INCOME" || record.flowDirection == "IN" ->
                HisabColors.Income
            record.type == "EXPENSE" || record.flowDirection == "OUT" ->
                HisabColors.Expense
            else -> HisabColors.Transfer
        }
        val sign = when {
            record.type == "INCOME" || record.flowDirection == "IN" -> "+ "
            record.type == "EXPENSE" || record.flowDirection == "OUT" -> "− "
            else -> ""
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(
                        when {
                            (record.source == "LOAN" ||
                                record.source == "LOAN_AI") &&
                                record.flowDirection == "IN" ->
                                R.string.loan_in
                            (record.source == "LOAN" ||
                                record.source == "LOAN_AI") &&
                                record.flowDirection == "OUT" ->
                                R.string.loan_out
                            record.type == "INCOME" -> R.string.fab_income
                            record.flowDirection == "IN" ->
                                R.string.transfer_in
                            record.flowDirection == "OUT" ->
                                R.string.transfer_out
                            record.type == "TRANSFER" ->
                                R.string.fab_transfer
                            else -> R.string.fab_expense
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                val amountText = sign + Money(record.amountMinor, record.currency)
                    .display(hideBalance)
                Text(
                    text = amountText,
                    fontSize = when {
                        amountText.length > 20 -> 20.sp
                        amountText.length > 15 -> 26.sp
                        else -> 34.sp
                    },
                    fontWeight = FontWeight.Bold,
                    color = amountColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (record.emiPlanId != null) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.heightIn(min = Sizes.ChipHeight)
                            .clip(RoundedCornerShape(50))
                            .pressClickable { onViewEmi(record.emiPlanId) },
                        contentAlignment = Alignment.Center
                    ) {
                        StatusChip(
                            text = stringResource(R.string.emi_badge),
                            container = HisabColors.Purple.copy(alpha = 0.15f),
                            content = HisabColors.Purple
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                DetailRow(
                    stringResource(R.string.wallet),
                    wallet?.name ?: stringResource(R.string.unknown_wallet)
                )
                if (toWallet != null) {
                    DetailRow(stringResource(R.string.to_wallet), toWallet.name)
                }
                if (record.receivedAmountMinor != null && record.type == "TRANSFER") {
                    DetailRow(
                        stringResource(R.string.received_amount),
                        Money(
                            record.receivedAmountMinor,
                            record.receivedCurrency ?: record.currency
                        ).display(hideBalance)
                    )
                }
                if ((record.transferFeeMinor ?: 0L) > 0L) {
                    DetailRow(
                        stringResource(R.string.fee),
                        Money(record.transferFeeMinor ?: 0L, record.currency)
                            .display(hideBalance)
                    )
                }
                if (category != null) {
                    DetailRow(
                        stringResource(R.string.category),
                        category.displayName(isBangla) +
                            if (subCategory != null) {
                                " › " + subCategory.displayName(isBangla)
                            } else ""
                    )
                }
                DetailRow(stringResource(R.string.date), formatDateTime(record.dateTime))
                if (record.note.isNotBlank()) {
                    DetailRow(stringResource(R.string.note), record.note)
                }
                val recordLabels = labels.filter { it.id in current.labelIds }
                if (recordLabels.isNotEmpty()) {
                    DetailRow(
                        stringResource(R.string.labels),
                        recordLabels.joinToString(", ") { it.name }
                    )
                }
                contacts.firstOrNull { it.id == record.contactId }
                    ?.let { contact ->
                        DetailRow(
                            stringResource(R.string.record_contact),
                            contact.name
                        )
                    }
                places.firstOrNull { it.id == record.placeId }
                    ?.let { place ->
                        DetailRow(
                            stringResource(R.string.record_place),
                            place.name
                        )
                    }
            }
        }

        // Receipt photo (M10): view or attach.
        val attachedReceipt = receipts.firstOrNull {
            it.recordId == record.id || it.id == record.receiptId
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    text = stringResource(R.string.record_receipt),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                if (attachedReceipt != null) {
                    com.hisabnest.app.ui.life.ReceiptThumbnail(
                        file = lifeViewModel.receiptFile(attachedReceipt),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onReceipts() }
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onReceipts, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.record_view_receipt))
                    }
                }
                TextButton(
                    onClick = {
                        receiptPicker.launch(
                            androidx.activity.result
                                .PickVisualMediaRequest(
                                    androidx.activity.result.contract
                                        .ActivityResultContracts
                                        .PickVisualMedia.ImageOnly
                                )
                        )
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(
                            if (attachedReceipt != null) {
                                R.string.record_receipt_attached
                            } else {
                                R.string.record_attach_receipt
                            }
                        )
                    )
                }
            }
        }

        if (current.splits.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.split_details),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    current.splits.forEachIndexed { index, split ->
                        val splitCategory = categories.firstOrNull {
                            it.id == split.categoryId
                        }
                        DetailRow(
                            splitCategory?.displayName(isBangla)
                                ?: stringResource(R.string.category),
                            Money(split.amountMinor, record.currency).display(hideBalance)
                        )
                        if (index != current.splits.lastIndex) RowDivider()
                    }
                }
            }
        }

        if (!isUserDeletableSource(record.source)) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
        border = cardBorder()
    ) {
                Text(
                    text = stringResource(R.string.managed_record_banner),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        if (record.emiPlanId != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.emi_linked_banner),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onViewEmi(record.emiPlanId) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.view_emi_plan),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (isUserEditableSource(record.source) && record.emiPlanId == null &&
            record.type == "EXPENSE" && wallet?.type == "CARD"
        ) {
            OutlinedButton(
                onClick = { onConvertToEmi(record.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(16.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    text = stringResource(R.string.convert_to_emi),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isUserEditableSource(record.source) && record.emiPlanId == null) {
        Button(
            onClick = onEdit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.ButtonHeight),
            shape = RoundedCornerShape(16.dp),
            contentPadding = Sizes.ButtonPadding
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(R.string.edit),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        }
        // Delete is offered for every record: plain records go
        // to Trash, managed records reverse their linked entry
        // after confirmation, blocked records explain why.
        // Duplicate stays plain-only.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isUserDeletableSource(record.source) &&
                record.emiPlanId == null
            ) {
            OutlinedButton(
                onClick = {
                    if (!duplicating) {
                        duplicating = true
                        financeViewModel.duplicateRecord(record.id) { ok ->
                            duplicating = false
                            if (ok) {
                                actionError = null
                                onDuplicated()
                            } else {
                                actionError = actionFailedMessage
                            }
                        }
                    }
                },
                enabled = !duplicating && !deleting,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                if (duplicating) {
                    CircularProgressIndicator(Modifier.size(18.dp))
                } else {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                }
                Spacer(Modifier.size(6.dp))
                Text(
                    stringResource(R.string.duplicate),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            }
            OutlinedButton(
                onClick = { showDelete = true },
                enabled = !duplicating && !deleting,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showDelete) {
        AppAlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text(stringResource(R.string.delete_record_title)) },
            text = {
                val dialogRecord = bundle?.record
                Text(
                    stringResource(
                        when {
                            dialogRecord?.emiPlanId != null ->
                                R.string.delete_blocked_emi_linked
                            dialogRecord != null &&
                                isManagedRecordSource(dialogRecord.source) ->
                                R.string.delete_linked_record_message
                            else -> R.string.delete_record_message
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!deleting) {
                            deleting = true
                            financeViewModel.deleteRecordDetailed(
                                recordId
                            ) { result ->
                                deleting = false
                                showDelete = false
                                if (result.deleted) {
                                    onDeleted(
                                        listOfNotNull(result.trashId)
                                    )
                                } else {
                                    actionError = context.getString(
                                        recordDeleteBlockMessageRes(
                                            result.block
                                                ?: RecordDeleteBlock
                                                    .UNKNOWN_SOURCE
                                        )
                                    )
                                }
                            }
                        }
                    },
                    enabled = !deleting,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (deleting) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                    }
                    Text(
                        text = stringResource(
                            if (bundle?.record?.let {
                                    isManagedRecordSource(it.source)
                                } == true
                            ) {
                                R.string.delete
                            } else {
                                R.string.move_to_trash
                            }
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDelete = false },
                    enabled = !deleting,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    // Long values (note, category path, labels) stack under the
    // label at full width instead of squeezing beside it.
    if (value.length > 28 || label.length > 18) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.size(12.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1.2f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
