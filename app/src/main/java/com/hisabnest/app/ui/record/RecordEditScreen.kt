package com.hisabnest.app.ui.record

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.dividerColor

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.PlaceEntity
import com.hisabnest.app.ui.life.LifeViewModel
import com.hisabnest.app.R
import com.hisabnest.app.core.Currencies
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.RecordTemplateEntity
import com.hisabnest.app.data.repo.RecordDraft
import com.hisabnest.app.data.repo.SplitDraft
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import com.hisabnest.app.ui.common.AppAlertDialog

private data class SplitRowState(val categoryId: String?, val amountText: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordEditScreen(
    financeViewModel: FinanceViewModel,
    initialType: String,
    recordId: String?,
    templateId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onAddWallet: () -> Unit,
    onScanReceipt: () -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val labels by financeViewModel.labels.collectAsStateWithLifecycle()
    val recent by financeViewModel.recentRecords.collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    val places by lifeViewModel.places.collectAsStateWithLifecycle()
    val receipts by lifeViewModel.receipts.collectAsStateWithLifecycle()
    val attachedReceipt = receipts.firstOrNull { it.recordId == recordId }
    var errorText by remember { mutableStateOf<String?>(null) }
    val actionFailedMessage = stringResource(R.string.action_failed)
    val receiptPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && recordId != null) {
            lifeViewModel.attachReceipt(uri, recordId) { ok ->
                errorText = if (ok) null else actionFailedMessage
            }
        }
    }
    val isBangla = isBanglaLocale()
    // Remembered: a fresh list each recomposition also
    // relaunched the LaunchedEffect keyed on it below.
    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    }

    var loaded by rememberSaveable { mutableStateOf(recordId == null && templateId == null) }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var expression by rememberSaveable { mutableStateOf("") }
    var walletId by rememberSaveable { mutableStateOf<String?>(null) }
    var toWalletId by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var subCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var dateTime by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var note by rememberSaveable { mutableStateOf("") }
    var contactId by rememberSaveable { mutableStateOf<String?>(null) }
    var placeId by rememberSaveable { mutableStateOf<String?>(null) }
    var showContactPicker by remember { mutableStateOf(false) }
    var showPlacePicker by remember { mutableStateOf(false) }
    var feeText by rememberSaveable { mutableStateOf("") }
    var receivedText by rememberSaveable { mutableStateOf("") }
    var splitEnabled by rememberSaveable { mutableStateOf(false) }
    var splits by remember { mutableStateOf<List<SplitRowState>>(emptyList()) }
    var selectedLabelIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var saveAsTemplate by rememberSaveable { mutableStateOf(false) }
    var templateName by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var notFound by rememberSaveable { mutableStateOf(false) }

    var showWalletPicker by remember { mutableStateOf(false) }
    var showToWalletPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var splitPickerIndex by remember { mutableStateOf<Int?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showAddLabel by remember { mutableStateOf(false) }

    val wallet = visibleWallets.firstOrNull { it.wallet.id == walletId }?.wallet
        ?: wallets.firstOrNull { it.wallet.id == walletId }?.wallet
    val toWallet = wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet
    val currency = wallet?.currency ?: "BDT"

    LaunchedEffect(recordId, templateId) {
        if (loaded) return@LaunchedEffect
        if (recordId != null) {
            val bundleOrNull = financeViewModel.getRecordBundle(recordId)
            if (bundleOrNull == null) notFound = true
            bundleOrNull?.let { bundle ->
                val record = bundle.record
                type = record.type
                walletId = record.walletId
                toWalletId = record.toWalletId
                categoryId = record.categoryId
                subCategoryId = record.subCategoryId
                dateTime = record.dateTime
                note = record.note
                contactId = record.contactId
                placeId = record.placeId
                expression = Money(record.amountMinor, record.currency)
                    .toMajor().stripTrailingZeros().toPlainString()
                feeText = record.transferFeeMinor?.let {
                    Money(it, record.currency).toMajor().stripTrailingZeros().toPlainString()
                } ?: ""
                receivedText = record.receivedAmountMinor?.let {
                    Money(it, record.receivedCurrency ?: record.currency)
                        .toMajor().stripTrailingZeros().toPlainString()
                } ?: ""
                splits = bundle.splits.map {
                    SplitRowState(
                        it.categoryId,
                        Money(it.amountMinor, record.currency)
                            .toMajor().stripTrailingZeros().toPlainString()
                    )
                }
                splitEnabled = splits.isNotEmpty()
                selectedLabelIds = bundle.labelIds.toSet()
            }
        } else if (templateId != null) {
            val templateOrNull = financeViewModel.getTemplate(templateId)
            if (templateOrNull == null) notFound = true
            templateOrNull?.let { template ->
                type = template.type
                walletId = template.walletId
                toWalletId = template.toWalletId
                categoryId = template.categoryId
                subCategoryId = template.subCategoryId
                note = template.note
                expression = if (template.amountMinor > 0) {
                    Money(template.amountMinor, template.currency)
                        .toMajor().stripTrailingZeros().toPlainString()
                } else ""
                feeText = template.transferFeeMinor?.let {
                    Money(it, template.currency).toMajor().stripTrailingZeros().toPlainString()
                } ?: ""
                receivedText = template.receivedAmountMinor?.let {
                    Money(it, template.currency).toMajor().stripTrailingZeros().toPlainString()
                } ?: ""
            }
        }
        loaded = true
    }

    LaunchedEffect(visibleWallets, loaded) {
        if (loaded && walletId == null && visibleWallets.isNotEmpty()) {
            walletId = visibleWallets.first().wallet.id
        }
        if (loaded && type == "TRANSFER" && toWalletId == null && visibleWallets.size > 1) {
            toWalletId = visibleWallets.firstOrNull { it.wallet.id != walletId }?.wallet?.id
        }
    }

    val amountMinor = remember(expression, currency) {
        if (expression.isBlank()) 0L
        else runCatching { Money.parse(expression, currency).minor }.getOrDefault(-1L)
    }
    val typeColor = when (type) {
        "INCOME" -> HisabColors.IncomeGraphic
        "TRANSFER" -> HisabColors.Transfer
        else -> HisabColors.ExpenseGraphic
    }
    val categoryOptions = remember(categories, type, recent) {
        val typed = categories.filter { it.type == type }
        val parents = typed.filter { it.parentId == null }
        val recentRank = HashMap<String, Int>()
        for (row in recent) {
            val id = row.record.categoryId ?: continue
            if (id !in recentRank) recentRank[id] = recentRank.size
        }
        val childrenByParent = typed
            .filter { it.parentId != null }
            .groupBy { it.parentId }
        val sortedParents = parents.sortedWith(
            compareBy<CategoryEntity> { parent ->
                recentRank[parent.id] ?: Int.MAX_VALUE
            }.thenBy { it.sortOrder }
        )
        sortedParents.flatMap { parent ->
            listOf(parent) + childrenByParent[parent.id].orEmpty()
                .sortedBy { it.sortOrder }
        }
    }
    val splitTotalMinor = remember(splits, currency) {
        splits.sumOf { row ->
            runCatching {
                Money.parse(row.amountText, currency).minor
            }.getOrDefault(0L)
        }
    }
    val selectedCategory = categories.firstOrNull { it.id == (subCategoryId ?: categoryId) }
    val selectedParent = categories.firstOrNull { it.id == categoryId }

    val enterAmountError = stringResource(R.string.enter_amount)
    val invalidAmountError = stringResource(R.string.invalid_amount)
    val selectWalletError = stringResource(R.string.select_wallet_first)
    val selectCategoryError = stringResource(R.string.select_category)
    val selectDestinationError = stringResource(R.string.select_destination)
    val sameWalletError = stringResource(R.string.same_wallet_error)
    val splitError = stringResource(R.string.split_error)
    val nameRequiredError = stringResource(R.string.name_required)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = stringResource(
                    if (recordId != null) R.string.edit_record else R.string.add_record
                ),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                modifier = Modifier.size(Sizes.IconButtonSize),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                IconButton(onClick = onScanReceipt, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = stringResource(R.string.fab_scan_receipt),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (!loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        if (notFound) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.item_not_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            return@Column
        }

        if (visibleWallets.isEmpty() && recordId == null) {
            Column(Modifier.padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.Add,
                    title = stringResource(R.string.no_wallets_title),
                    message = stringResource(R.string.create_wallet_first),
                    cta = stringResource(R.string.add_wallet),
                    onCta = onAddWallet
                )
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScrollWithCue()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Segmented type control (Part 10.5)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "EXPENSE" to R.string.fab_expense,
                    "INCOME" to R.string.fab_income,
                    "TRANSFER" to R.string.fab_transfer
                ).forEach { (value, labelRes) ->
                    val selected = type == value
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) when (value) {
                                    "INCOME" -> HisabColors.IncomeGraphic
                                    "TRANSFER" -> HisabColors.Transfer
                                    else -> HisabColors.ExpenseGraphic
                                } else Color.Transparent
                            )
                            .heightIn(min = Sizes.ButtonHeight)
                            .clickable {
                                if (type != value) {
                                    type = value
                                    categoryId = null
                                    subCategoryId = null
                                    splitEnabled = false
                                    splits = emptyList()
                                }
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Fields card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column {
                    FieldRow(
                        label = if (type == "TRANSFER") stringResource(R.string.from_wallet)
                        else stringResource(R.string.wallet),
                        value = wallet?.name ?: stringResource(R.string.choose_wallet),
                        colorDot = wallet?.let { parseColorHex(it.colorHex) },
                        onClick = { showWalletPicker = true }
                    )
                    if (type == "TRANSFER") {
                        FieldDivider()
                        FieldRow(
                            label = stringResource(R.string.to_wallet),
                            value = toWallet?.name ?: stringResource(R.string.choose_wallet),
                            colorDot = toWallet?.let { parseColorHex(it.colorHex) },
                            onClick = { showToWalletPicker = true }
                        )
                    } else {
                        FieldDivider()
                        FieldRow(
                            label = stringResource(R.string.category),
                            value = when {
                                selectedCategory == null -> stringResource(R.string.choose_category)
                                selectedParent != null && subCategoryId != null ->
                                    selectedParent.displayName(isBangla) + " › " +
                                        selectedCategory.displayName(isBangla)
                                else -> selectedCategory.displayName(isBangla)
                            },
                            colorDot = selectedCategory?.let { parseColorHex(it.colorHex) },
                            onClick = { showCategoryPicker = true }
                        )
                    }
                    FieldDivider()
                    FieldRow(
                        label = stringResource(R.string.date),
                        value = formatDateTime(dateTime),
                        onClick = { showDatePicker = true }
                    )
                }
            }

            if (type == "TRANSFER") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text(stringResource(R.string.fee)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    if (toWallet != null && toWallet.currency != currency) {
                        OutlinedTextField(
                            value = receivedText,
                            onValueChange = { receivedText = it },
                            label = {
                                Text(
                                    stringResource(R.string.received_amount) +
                                        " (${toWallet.currency})"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (toWallet != null && toWallet.currency != currency &&
                    amountMinor > 0 && receivedText.isNotBlank()
                ) {
                    val received = runCatching {
                        Money.parse(receivedText, toWallet.currency)
                    }.getOrNull()
                    if (received != null && received.minor > 0) {
                        val rate = BigDecimal(received.minor)
                            .divide(BigDecimal(amountMinor), 6, RoundingMode.HALF_UP)
                        Text(
                            text = stringResource(
                                R.string.exchange_rate,
                                "1 $currency = ${rate.stripTrailingZeros().toPlainString()} ${toWallet.currency}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.note)) },
                modifier = Modifier.fillMaxWidth()
            )

            // Contact + place (M10): optional links.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.RowHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showContactPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(
                                R.string.record_contact
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = contacts
                                .firstOrNull { it.id == contactId }
                                ?.name
                                ?: stringResource(R.string.record_none),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.RowHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showPlacePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.record_place),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = places
                                .firstOrNull { it.id == placeId }
                                ?.name
                                ?: stringResource(R.string.record_none),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Receipt photo (M10): attach after the record exists.
            if (recordId != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            receiptPicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts
                                        .PickVisualMedia.ImageOnly
                                )
                            )
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Text(
                        text = stringResource(
                            if (attachedReceipt != null) {
                                R.string.record_receipt_attached
                            } else {
                                R.string.record_attach_receipt
                            }
                        ),
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Labels
            Column {
                Text(
                    text = stringResource(R.string.labels),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    labels.forEach { label ->
                        val selected = label.id in selectedLabelIds
                        Surface(
                            modifier = Modifier
                                .widthIn(max = 240.dp)
                                .heightIn(min = Sizes.ChipHeight)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedLabelIds = if (selected) {
                                        selectedLabelIds - label.id
                                    } else selectedLabelIds + label.id
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                            Text(
                                text = label.name,
                                textAlign = androidx.compose.ui.text.style
                                    .TextAlign.Center,
                                modifier = Modifier
                                    .wrapContentHeight(
                                        androidx.compose.ui.Alignment
                                            .CenterVertically
                                    )
                                    .padding(
                                    horizontal = 12.dp, vertical = 12.dp
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = Sizes.ChipHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAddLabel = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        Text(
                            text = "+ " + stringResource(R.string.add_label),
                            textAlign = androidx.compose.ui.text.style
                                .TextAlign.Center,
                            modifier = Modifier
                                .wrapContentHeight(
                                    androidx.compose.ui.Alignment.CenterVertically
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Split
            if (type != "TRANSFER") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    val enabled = !splitEnabled
                                    splitEnabled = enabled
                                    if (enabled && splits.isEmpty()) {
                                        splits = listOf(
                                            SplitRowState(categoryId, ""),
                                            SplitRowState(null, "")
                                        )
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.split_across_categories),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = splitEnabled,
                                onCheckedChange = { enabled ->
                                    splitEnabled = enabled
                                    if (enabled && splits.isEmpty()) {
                                        splits = listOf(
                                            SplitRowState(categoryId, ""),
                                            SplitRowState(null, "")
                                        )
                                    }
                                }
                            )
                        }
                        if (splitEnabled) {
                            Spacer(Modifier.height(10.dp))
                            splits.forEachIndexed { index, split ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = Sizes.ListRowHeight)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { splitPickerIndex = index },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
                                        Text(
                                            text = categories
                                                .firstOrNull { it.id == split.categoryId }
                                                ?.displayName(isBangla)
                                                ?: stringResource(R.string.choose_category),
                                            modifier = Modifier.padding(
                                                horizontal = 12.dp, vertical = 14.dp
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedTextField(
                                        value = split.amountText,
                                        onValueChange = { value ->
                                            splits = splits.mapIndexed { i, row ->
                                                if (i == index) row.copy(amountText = value)
                                                else row
                                            }
                                        },
                                        label = { Text(stringResource(R.string.amount)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        splits = splits.filterIndexed { i, _ -> i != index }
                                    },
                                        modifier = Modifier.size(Sizes.IconButtonSize)) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            val remainder =
                                amountMinor - splitTotalMinor
                            Text(
                                text = if (remainder == 0L && amountMinor > 0) {
                                    stringResource(R.string.split_complete)
                                } else {
                                    stringResource(
                                        R.string.remainder,
                                        Money(remainder, currency).display()
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (remainder == 0L) HisabColors.Income
                                else HisabColors.Warning
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = {
                                splits = splits + SplitRowState(null, "")
                            },
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.add_split))
                            }
                        }
                    }
                }
            }

            // Save as template
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ListRowHeight)
                            .clickable { saveAsTemplate = !saveAsTemplate },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.save_as_template),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = saveAsTemplate,
                            onCheckedChange = { saveAsTemplate = it }
                        )
                    }
                    if (saveAsTemplate) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = templateName,
                            onValueChange = { templateName = it },
                            label = { Text(stringResource(R.string.template_name)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Single amount display, directly above the keypad numbers
            // (user circled this spot; top + sticky duplicates removed).
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = typeColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, typeColor.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            when (type) {
                                "INCOME" -> R.string.fab_income
                                "TRANSFER" -> R.string.fab_transfer
                                else -> R.string.fab_expense
                            }
                        ),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = typeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Currencies.of(currency).symbol +
                                if (expression.isBlank()) "0" else expression,
                            fontSize = when {
                                expression.length > 16 -> 22.sp
                                expression.length > 11 -> 28.sp
                                else -> 36.sp
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (amountMinor < 0L) {
                                MaterialTheme.colorScheme.error
                            } else typeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (expression.any { it in "+-×÷*/" } && amountMinor > 0) {
                            Text(
                                text = "= " + Money(amountMinor, currency).display(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            CalculatorKeypad(
                onKey = { key ->
                    expression = when (key) {
                        "⌫" -> expression.dropLast(1)
                        "C" -> ""
                        else -> if (expression.length < 20) expression + key
                        else expression
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
        }

        errorText?.let { message ->
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Button(
            onClick = {
                if (saving || !loaded || notFound) return@Button
                val currentWallet = wallet
                when {
                    currentWallet == null -> errorText = selectWalletError
                    amountMinor == 0L -> errorText = enterAmountError
                    amountMinor < 0L -> errorText = invalidAmountError
                    type == "TRANSFER" && toWallet == null ->
                        errorText = selectDestinationError
                    type == "TRANSFER" && toWallet?.id == currentWallet.id ->
                        errorText = sameWalletError
                    type != "TRANSFER" && !splitEnabled && categoryId == null ->
                        errorText = selectCategoryError
                    saveAsTemplate && templateName.isBlank() ->
                        errorText = nameRequiredError
                    else -> {
                        val feeMinor = if (feeText.isBlank()) null else runCatching {
                            Money.parse(feeText, currency).minor
                        }.getOrNull()
                        val receivedMinor = when {
                            type != "TRANSFER" -> null
                            toWallet != null && toWallet.currency != currency -> {
                                if (receivedText.isBlank()) null else runCatching {
                                    Money.parse(receivedText, toWallet.currency).minor
                                }.getOrNull()
                            }
                            else -> amountMinor
                        }
                        if (feeText.isNotBlank() && (feeMinor == null || feeMinor < 0L)) {
                            errorText = invalidAmountError
                            return@Button
                        }
                        if (type == "TRANSFER" && toWallet != null &&
                            toWallet.currency != currency && (receivedMinor == null || receivedMinor <= 0)
                        ) {
                            errorText = invalidAmountError
                            return@Button
                        }
                        val splitDrafts = if (splitEnabled && type != "TRANSFER") {
                            splits.map { row ->
                                SplitDraft(
                                    categoryId = row.categoryId ?: "",
                                    amountMinor = runCatching {
                                        Money.parse(row.amountText, currency).minor
                                    }.getOrDefault(0L)
                                )
                            }
                        } else emptyList()
                        if (splitEnabled && type != "TRANSFER" &&
                            (splitDrafts.any { it.categoryId.isBlank() || it.amountMinor <= 0L } ||
                                splitDrafts.sumOf { it.amountMinor } != amountMinor)
                        ) {
                            errorText = splitError
                            return@Button
                        }
                        errorText = null
                        saving = true
                        val draft = RecordDraft(
                            id = recordId,
                            type = type,
                            walletId = currentWallet.id,
                            toWalletId = if (type == "TRANSFER") toWallet?.id else null,
                            amountMinor = amountMinor,
                            currency = currency,
                            categoryId = if (type == "TRANSFER") null
                            else categoryId ?: splitDrafts.firstOrNull()?.categoryId,
                            subCategoryId = if (type == "TRANSFER") null else subCategoryId,
                            dateTime = dateTime,
                            note = note,
                            transferFeeMinor = feeMinor,
                            receivedAmountMinor = receivedMinor,
                            receivedCurrency = toWallet?.currency,
                            fxRate = if (type == "TRANSFER" && receivedMinor != null &&
                                amountMinor > 0
                            ) {
                                BigDecimal(receivedMinor)
                                    .divide(BigDecimal(amountMinor), 8, RoundingMode.HALF_UP)
                                    .stripTrailingZeros().toPlainString()
                            } else null,
                            splits = splitDrafts,
                            labelIds = selectedLabelIds.toList(),
                            contactId = contactId,
                            placeId = placeId
                        )
                        financeViewModel.saveRecord(draft) { ok ->
                            saving = false
                            if (ok) {
                                if (saveAsTemplate) {
                                    financeViewModel.saveTemplate(
                                        RecordTemplateEntity(
                                            id = "",
                                            name = templateName.trim(),
                                            type = type,
                                            walletId = currentWallet.id,
                                            toWalletId = draft.toWalletId,
                                            amountMinor = amountMinor,
                                            currency = currency,
                                            categoryId = draft.categoryId,
                                            subCategoryId = draft.subCategoryId,
                                            note = note,
                                            transferFeeMinor = feeMinor,
                                            receivedAmountMinor = receivedMinor,
                                            createdAt = 0,
                                            updatedAt = 0
                                        )
                                    )
                                }
                                onSaved()
                            } else {
                                errorText = invalidAmountError
                            }
                        }
                    }
                }
            },
            enabled = loaded && !notFound && !saving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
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
                text = stringResource(
                    when (type) {
                        "INCOME" -> R.string.save_income
                        "TRANSFER" -> R.string.save_transfer
                        else -> R.string.save_expense
                    }
                ),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showContactPicker) {
        val noneLabel = stringResource(R.string.record_none)
        PickerDialog(
            title = stringResource(R.string.record_contact),
            items = listOf<ContactEntity?>(null) + contacts,
            itemLabel = { it?.name ?: noneLabel },
            onDismiss = { showContactPicker = false },
            onPick = {
                contactId = it?.id
                showContactPicker = false
            }
        )
    }
    if (showPlacePicker) {
        val noneLabel = stringResource(R.string.record_none)
        PickerDialog(
            title = stringResource(R.string.record_place),
            items = listOf<PlaceEntity?>(null) + places,
            itemLabel = { it?.name ?: noneLabel },
            onDismiss = { showPlacePicker = false },
            onPick = {
                placeId = it?.id
                showPlacePicker = false
            }
        )
    }
    if (showWalletPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_wallet),
            items = visibleWallets,
            itemLabel = { it.wallet.name + " · " + it.wallet.currency },
            onDismiss = { showWalletPicker = false },
            onPick = {
                walletId = it.wallet.id
                showWalletPicker = false
            }
        )
    }
    if (showToWalletPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_wallet),
            items = visibleWallets.filter { it.wallet.id != walletId },
            itemLabel = { it.wallet.name + " · " + it.wallet.currency },
            onDismiss = { showToWalletPicker = false },
            onPick = {
                toWalletId = it.wallet.id
                showToWalletPicker = false
            }
        )
    }
    if (showCategoryPicker) {
        PickerDialog(
            title = stringResource(R.string.choose_category),
            items = categoryOptions,
            itemLabel = { category ->
                val parent = categories.firstOrNull { it.id == category.parentId }
                if (parent != null) {
                    parent.displayName(isBangla) + " › " + category.displayName(isBangla)
                } else category.displayName(isBangla)
            },
            onDismiss = { showCategoryPicker = false },
            onPick = { category ->
                if (category.parentId == null) {
                    categoryId = category.id
                    subCategoryId = null
                } else {
                    categoryId = category.parentId
                    subCategoryId = category.id
                }
                showCategoryPicker = false
            }
        )
    }
    splitPickerIndex?.let { index ->
        PickerDialog(
            title = stringResource(R.string.choose_category),
            items = categoryOptions.filter { it.parentId == null },
            itemLabel = { it.displayName(isBangla) },
            onDismiss = { splitPickerIndex = null },
            onPick = { category ->
                splits = splits.mapIndexed { i, row ->
                    if (i == index) row.copy(categoryId = category.id) else row
                }
                splitPickerIndex = null
            }
        )
    }
    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = dateTime)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = dateState.selectedDateMillis
                    if (selected != null) {
                        val old = Calendar.getInstance().apply { timeInMillis = dateTime }
                        val picked = Calendar.getInstance().apply {
                            timeInMillis = selected
                            set(Calendar.HOUR_OF_DAY, old.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, old.get(Calendar.MINUTE))
                        }
                        dateTime = picked.timeInMillis
                    }
                    showDatePicker = false
                    showTimePicker = true
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
    if (showTimePicker) {
        val cal = remember(dateTime) {
            Calendar.getInstance().apply { timeInMillis = dateTime }
        }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AppAlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = dateTime
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                    }
                    dateTime = updated.timeInMillis
                    showTimePicker = false
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    if (showAddLabel) {
        var labelName by remember { mutableStateOf("") }
        AppAlertDialog(
            onDismissRequest = { showAddLabel = false },
            title = { Text(stringResource(R.string.add_label)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = labelName,
                        onValueChange = { labelName = it },
                        label = { Text(stringResource(R.string.label_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (labelName.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.enter_name_first),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = labelName.isNotBlank(),
                    onClick = {
                        if (labelName.isNotBlank()) {
                            financeViewModel.addLabel(labelName, "#0F6B5B") { label ->
                                if (label != null) {
                                    selectedLabelIds = selectedLabelIds + label.id
                                } else {
                                    errorText = actionFailedMessage
                                }
                            }
                            showAddLabel = false
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.add)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddLabel = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
private fun FieldRow(
    label: String,
    value: String,
    colorDot: Color? = null,
    onClick: () -> Unit
) {
    // Long values (wallet/category path/date) stack under the
    // label at full width instead of squeezing beside a fixed
    // 110dp label column.
    if (value.length > 24 || label.length > 14) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.RowHeight)
                .pressClickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (colorDot != null) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colorDot)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = value,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressClickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.width(110.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (colorDot != null) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorDot)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FieldDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
        color = dividerColor()
    )
}

@Composable
private fun CalculatorKeypad(onKey: (String) -> Unit) {
    val rows = listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "−"),
        listOf(".", "0", "⌫", "+")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onKey(key) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
