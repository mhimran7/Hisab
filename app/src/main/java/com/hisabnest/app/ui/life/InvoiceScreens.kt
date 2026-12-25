package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider


import com.hisabnest.app.ui.common.CuedLazyColumn

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.InvoiceEntity
import com.hisabnest.app.data.local.InvoiceItemEntity
import com.hisabnest.app.data.local.OrderEntity
import com.hisabnest.app.data.local.OrderItemEntity
import com.hisabnest.app.data.repo.InvoicePdfLabels
import com.hisabnest.app.domain.InvoiceMath
import com.hisabnest.app.domain.ScaledDecimal
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import kotlinx.coroutines.launch
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun invoiceStatusLabel(status: String): String = stringResource(
    when (status) {
        "SENT" -> R.string.invoices_status_sent
        "PARTIAL" -> R.string.invoices_status_partial
        "PAID" -> R.string.invoices_status_paid
        "OVERDUE" -> R.string.invoices_status_overdue
        "CANCELLED" -> R.string.invoices_status_cancelled
        else -> R.string.invoices_status_draft
    }
)

@Composable
fun InvoiceStatusChip(status: String) {
    val (container, content) = when (status) {
        "PAID" -> HisabColors.Income.copy(alpha = 0.14f) to
            HisabColors.Income
        "OVERDUE" -> HisabColors.Expense.copy(alpha = 0.14f) to
            HisabColors.Expense
        "PARTIAL" -> HisabColors.Warning.copy(alpha = 0.16f) to
            HisabColors.Warning
        "SENT" -> HisabColors.Transfer.copy(alpha = 0.14f) to
            HisabColors.Transfer
        else -> MaterialTheme.colorScheme.surfaceVariant to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusChip(
        text = invoiceStatusLabel(status),
        container = container,
        content = content
    )
}

@Composable
fun orderStatusLabel(status: String): String = stringResource(
    when (status) {
        "CONFIRMED" -> R.string.orders_status_confirmed
        "SHIPPED" -> R.string.orders_status_shipped
        "DELIVERED" -> R.string.orders_status_delivered
        "CANCELLED" -> R.string.orders_status_cancelled
        else -> R.string.orders_status_pending
    }
)

/** Invoices + orders hub (kit 5.13). */
@Composable
fun InvoicesScreen(
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAddInvoice: () -> Unit,
    onInvoice: (String) -> Unit,
    onAddOrder: () -> Unit,
    onOrder: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val invoices by lifeViewModel.invoices.collectAsStateWithLifecycle()
    val invoiceItems by lifeViewModel.invoiceItems
        .collectAsStateWithLifecycle()
    val orders by lifeViewModel.orders.collectAsStateWithLifecycle()
    val orderItems by lifeViewModel.orderItems.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf("INVOICES") }
    val now = remember { System.currentTimeMillis() }
    // Totals per invoice/order computed once per data change,
    // not by refiltering all line items for every row.
    val invoiceTotalsById = remember(invoices, invoiceItems) {
        val linesByInvoice = invoiceItems.groupBy { it.invoiceId }
        invoices.associate { invoice ->
            invoice.id to InvoiceMath.totals(
                linesByInvoice[invoice.id].orEmpty()
                    .map { it.quantityMilli to it.rateMinor },
                invoice.taxPercentX100,
                invoice.discountMinor,
                invoice.paidMinor
            )
        }
    }
    val orderTotalsById = remember(orderItems) {
        orderItems.groupBy { it.orderId }
            .mapValues { (_, lines) ->
                lines.sumOf {
                    InvoiceMath.lineTotalMinor(
                        it.quantityMilli, it.rateMinor
                    )
                }
            }
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.life_invoices),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            if (tab == "INVOICES") {
                                R.string.invoices_add
                            } else {
                                R.string.orders_add
                            }
                        ),
                        onClick = {
                            if (tab == "INVOICES") {
                                onAddInvoice()
                            } else {
                                onAddOrder()
                            }
                        }
                    )
                }
            )
        }
        item {
            FilterChipRow(
                options = listOf(
                    "INVOICES" to stringResource(R.string.invoices_tab),
                    "ORDERS" to stringResource(R.string.orders_tab)
                ),
                selectedKey = tab,
                onSelect = { tab = it }
            )
        }
        if (tab == "INVOICES") {
            if (invoices.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = stringResource(
                            R.string.invoices_empty_title
                        ),
                        message = stringResource(
                            R.string.invoices_empty_message
                        ),
                        cta = stringResource(R.string.invoices_add),
                        onCta = onAddInvoice
                    )
                }
            }
            items(invoices, key = { it.id }, contentType = { "invoices" }) { invoice ->
                val totals = invoiceTotalsById[invoice.id]
                    ?: InvoiceMath.totals(
                        emptyList(),
                        invoice.taxPercentX100,
                        invoice.discountMinor,
                        invoice.paidMinor
                    )
                val status = InvoiceMath.displayStatus(
                    invoice.status, totals.totalMinor, invoice.paidMinor,
                    invoice.dueDate, now
                )
                LifeCard(onClick = { onInvoice(invoice.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = invoice.number +
                                    if (invoice.clientName.isBlank()) {
                                        ""
                                    } else {
                                        " · " + invoice.clientName
                                    },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatDate(invoice.issueDate) +
                                    (invoice.dueDate?.let { due ->
                                        " · " + stringResource(
                                            R.string.invoices_due_date
                                        ) + " " + formatDate(due)
                                    } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Money(
                                    totals.totalMinor, invoice.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            InvoiceStatusChip(status)
                        }
                    }
                }
            }
        } else {
            if (orders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingBag,
                        title = stringResource(R.string.orders_empty_title),
                        message = stringResource(
                            R.string.orders_empty_message
                        ),
                        cta = stringResource(R.string.orders_add),
                        onCta = onAddOrder
                    )
                }
            }
            items(orders, key = { it.id }, contentType = { "orders" }) { order ->
                val total = orderTotalsById[order.id] ?: 0L
                LifeCard(onClick = { onOrder(order.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = order.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(
                                    order.supplierName,
                                    order.expectedDate?.let {
                                        formatDate(it)
                                    } ?: ""
                                ).filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Money(total, order.currency)
                                    .display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusChip(
                                text = orderStatusLabel(order.status),
                                container = MaterialTheme.colorScheme
                                    .surfaceVariant,
                                content = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class LineDraft(
    val id: String = "",
    val description: String = "",
    val quantityText: String = "1",
    val rateText: String = ""
)

/** Invoice create/edit with dynamic lines (kit 5.13). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditScreen(
    invoiceId: String?,
    mainCurrency: String,
    hideBalance: Boolean = false,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val invoices by lifeViewModel.invoices.collectAsStateWithLifecycle()
    val allItems by lifeViewModel.invoiceItems.collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    val existing = invoices.firstOrNull { it.id == invoiceId }
    var loaded by remember(invoiceId) { mutableStateOf(invoiceId == null) }
    var notFound by remember(invoiceId) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var number by remember(invoiceId) { mutableStateOf("") }
    var clientName by remember(invoiceId) { mutableStateOf("") }
    var contactId by remember(invoiceId) { mutableStateOf<String?>(null) }
    var issueDate by remember(invoiceId) {
        mutableStateOf(System.currentTimeMillis())
    }
    var dueDate by remember(invoiceId) { mutableStateOf<Long?>(null) }
    var taxText by remember(invoiceId) { mutableStateOf("") }
    var discountText by remember(invoiceId) { mutableStateOf("") }
    var notes by remember(invoiceId) { mutableStateOf("") }
    var lines by remember(invoiceId) {
        mutableStateOf(listOf(LineDraft()))
    }
    var showContacts by remember { mutableStateOf(false) }
    var showIssuePicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val savedMessage = stringResource(R.string.invoices_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)
    val currency = existing?.currency ?: mainCurrency

    LaunchedEffect(invoiceId) {
        if (invoiceId == null && number.isBlank()) {
            number = runCatching {
                lifeViewModel.nextInvoiceNumber()
            }.getOrDefault("")
        }
    }
    LaunchedEffect(invoiceId) {
        // Direct fetch: flow lists may not have emitted yet, and a
        // half-loaded editor must never overwrite saved lines.
        if (invoiceId != null && !loaded) {
            val fetched = runCatching {
                lifeViewModel.invoiceWithItems(invoiceId)
            }.getOrNull()
            if (fetched == null) {
                notFound = true
            }
            if (fetched != null) {
                val (invoice, savedItems) = fetched
                number = invoice.number
                clientName = invoice.clientName
                contactId = invoice.contactId
                issueDate = invoice.issueDate
                dueDate = invoice.dueDate
                taxText = if (invoice.taxPercentX100 == 0) {
                    ""
                } else {
                    ScaledDecimal.format(
                        invoice.taxPercentX100.toLong(), 2
                    )
                }
                discountText = minorToInput(
                    invoice.discountMinor, invoice.currency
                )
                notes = invoice.notes
                val savedLines = savedItems.sortedBy { it.sortOrder }
                if (savedLines.isNotEmpty()) {
                    lines = savedLines.map { item ->
                        LineDraft(
                            id = item.id,
                            description = item.description,
                            quantityText = formatQuantityMilli(
                                item.quantityMilli
                            ),
                            rateText = minorToInput(
                                item.rateMinor, invoice.currency
                            )
                        )
                    }
                }
            }
            loaded = true
        }
    }

    val parsedLines = remember(lines, currency) {
        lines.map { line ->
            val quantity = ScaledDecimal.parse(
                line.quantityText, ScaledDecimal.MILLI_DIGITS
            )
            val rate = if (line.rateText.isBlank()) {
                0L
            } else {
                parseAmountMinor(line.rateText, currency)
            }
            Triple(line, quantity, rate)
        }
    }
    val taxPercentX100 = if (taxText.isBlank()) {
        0
    } else {
        ScaledDecimal.parse(taxText, 2)?.toInt()
    }
    val discountMinor = if (discountText.isBlank()) {
        0L
    } else {
        parseAmountMinor(discountText, currency)
    }
    val totals = remember(
        parsedLines, taxPercentX100, discountMinor, existing?.paidMinor
    ) {
        InvoiceMath.totals(
            parsedLines.mapNotNull { (_, quantity, rate) ->
                if (quantity != null && rate != null) {
                    quantity to rate
                } else {
                    null
                }
            },
            taxPercentX100 ?: 0,
            discountMinor ?: 0L,
            existing?.paidMinor ?: 0L
        )
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(
                    if (invoiceId == null) {
                        R.string.invoices_add
                    } else {
                        R.string.invoices_edit
                    }
                ),
                onBack = onBack
            )
        }
        if (!loaded) {
            item { CircularProgressIndicator() }
        }
        if (notFound) {
            item {
                Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            LifeCard {
                LifeTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = stringResource(R.string.invoices_number)
                )
                Spacer(Modifier.height(10.dp))
                LifePickerRow(
                    label = stringResource(R.string.invoices_client),
                    value = contacts.firstOrNull { it.id == contactId }
                        ?.name ?: clientName.ifBlank {
                        stringResource(R.string.contacts_pick)
                    },
                    onClick = { showContacts = true }
                )
                Spacer(Modifier.height(10.dp))
                LifeTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = stringResource(R.string.invoices_client_name)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LifePickerRow(
                            label = stringResource(
                                R.string.invoices_issue_date
                            ),
                            value = formatDate(issueDate),
                            onClick = { showIssuePicker = true }
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        LifePickerRow(
                            label = stringResource(
                                R.string.invoices_due_date
                            ),
                            value = dueDate?.let { formatDate(it) }
                                ?: stringResource(R.string.life_none),
                            onClick = { showDuePicker = true }
                        )
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = stringResource(R.string.invoices_items)
            )
        }
        items(lines.indices.toList(), key = { it }, contentType = { "invoiceLine" }) { index ->
            val line = lines[index]
            LifeCard {
                LifeTextField(
                    value = line.description,
                    onValueChange = { value ->
                        lines = lines.mapIndexed { i, old ->
                            if (i == index) {
                                old.copy(description = value)
                            } else {
                                old
                            }
                        }
                    },
                    label = stringResource(R.string.invoices_item_desc)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = line.quantityText,
                            onValueChange = { value ->
                                lines = lines.mapIndexed { i, old ->
                                    if (i == index) {
                                        old.copy(quantityText = value)
                                    } else {
                                        old
                                    }
                                }
                            },
                            label = stringResource(
                                R.string.invoices_item_qty
                            ),
                            decimal = true
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = line.rateText,
                            onValueChange = { value ->
                                lines = lines.mapIndexed { i, old ->
                                    if (i == index) {
                                        old.copy(rateText = value)
                                    } else {
                                        old
                                    }
                                }
                            },
                            label = stringResource(
                                R.string.invoices_item_rate
                            ) + " (" + currency + ")",
                            decimal = true
                        )
                    }
                }
                if (lines.size > 1) {
                    TextButton(
                        onClick = {
                            lines = lines.filterIndexed { i, _ ->
                                i != index
                            }
                        },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { lines = lines + LineDraft() },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.invoices_add_item))
            }
        }
        item {
            LifeCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = taxText,
                            onValueChange = { taxText = it },
                            label = stringResource(
                                R.string.invoices_tax_percent
                            ),
                            decimal = true
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = stringResource(
                                R.string.invoices_discount
                            ) + " (" + currency + ")",
                            decimal = true
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                LifeTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = stringResource(R.string.invoices_notes),
                    singleLine = false
                )
                Spacer(Modifier.height(12.dp))
                TotalRow(
                    stringResource(R.string.invoices_subtotal),
                    Money(totals.subtotalMinor, currency).display(hideBalance)
                )
                if (totals.discountMinor > 0L) {
                    TotalRow(
                        stringResource(R.string.invoices_discount),
                        "-" + Money(totals.discountMinor, currency)
                            .display(hideBalance)
                    )
                }
                if (totals.taxMinor > 0L) {
                    TotalRow(
                        stringResource(R.string.invoices_tax),
                        Money(totals.taxMinor, currency).display(hideBalance)
                    )
                }
                TotalRow(
                    stringResource(R.string.invoices_total),
                    Money(totals.totalMinor, currency).display(hideBalance),
                    bold = true
                )
            }
        }
        if (error != null) {
            item { LifeErrorText(error) }
        }
        item {
            Button(
                enabled = loaded && !notFound && !saving,
                onClick = {
                    error = null
                    val validLines = parsedLines.filter {
                        it.first.description.isNotBlank()
                    }
                    when {
                        number.isBlank() -> error = nameRequired
                        validLines.isEmpty() -> error = nameRequired
                        validLines.any {
                            it.second == null || it.second!! <= 0L ||
                                it.third == null
                        } -> error = invalidNumber
                        taxPercentX100 == null -> error = invalidNumber
                        discountMinor == null -> error = invalidNumber
                        else -> {
                            val invoice = (existing ?: InvoiceEntity(
                                id = "", number = number.trim(),
                                currency = currency,
                                issueDate = issueDate,
                                createdAt = 0, updatedAt = 0
                            )).copy(
                                number = number.trim(),
                                contactId = contactId,
                                clientName = clientName.trim(),
                                issueDate = issueDate,
                                dueDate = dueDate,
                                taxPercentX100 = taxPercentX100,
                                discountMinor = discountMinor,
                                notes = notes.trim()
                            )
                            val itemsToSave = validLines.map {
                                (line, quantity, rate) ->
                                InvoiceItemEntity(
                                    id = line.id,
                                    invoiceId = invoice.id,
                                    description = line.description.trim(),
                                    quantityMilli = quantity!!,
                                    rateMinor = rate!!,
                                    createdAt = 0,
                                    updatedAt = 0
                                )
                            }
                            saving = true
                            lifeViewModel.saveInvoice(
                                invoice, itemsToSave
                            ) { ok ->
                                saving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    onBack()
                                } else {
                                    error = failedMessage
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(16.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    text = stringResource(R.string.save),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showContacts) {
        com.hisabnest.app.ui.common.PickerDialog(
            title = stringResource(R.string.invoices_client),
            items = contacts,
            itemLabel = { it.name },
            onDismiss = { showContacts = false },
            onPick = { contact ->
                contactId = contact.id
                if (clientName.isBlank()) clientName = contact.name
                showContacts = false
            }
        )
    }
    if (showIssuePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = issueDate
        )
        DatePickerDialog(
            onDismissRequest = { showIssuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { issueDate = it }
                        showIssuePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showIssuePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
    if (showDuePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dueDate
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDate = state.selectedDateMillis
                        showDuePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun TotalRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Invoice detail: totals, PDF share, record payment. */
@Composable
fun InvoiceDetailScreen(
    invoiceId: String,
    sellerName: String,
    hideBalance: Boolean,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val invoices by lifeViewModel.invoices.collectAsStateWithLifecycle()
    val invoicesLoaded by lifeViewModel.invoicesLoaded
        .collectAsStateWithLifecycle()
    val allItems by lifeViewModel.invoiceItems.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val invoice = invoices.firstOrNull { it.id == invoiceId }
    var paying by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf(false) }
    val paymentDoneMessage = stringResource(
        R.string.invoices_payment_done
    )
    val paymentTooMuchMessage = stringResource(
        R.string.invoices_payment_too_much
    )
    val pdfFailedMessage = stringResource(R.string.invoices_pdf_failed)
    val savedDetailMessage = stringResource(R.string.saved_message)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val pdfLabels = InvoicePdfLabels(
        invoice = stringResource(R.string.invoices_title),
        billedTo = stringResource(R.string.invoices_billed_to),
        issueDate = stringResource(R.string.invoices_issue_date),
        dueDate = stringResource(R.string.invoices_due_date),
        subtotal = stringResource(R.string.invoices_subtotal),
        discount = stringResource(R.string.invoices_discount),
        tax = stringResource(R.string.invoices_tax),
        total = stringResource(R.string.invoices_total),
        paid = stringResource(R.string.invoices_paid_amount),
        balance = stringResource(R.string.invoices_balance),
        notes = stringResource(R.string.invoices_notes)
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        ScreenHeader(
            title = invoice?.number
                ?: stringResource(R.string.invoices_title),
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        if (invoice == null) {
            if (!invoicesLoaded) {
                CircularProgressIndicator()
            } else {
                Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }
        val items = allItems.filter { it.invoiceId == invoice.id }
            .sortedBy { it.sortOrder }
        val totals = InvoiceMath.totals(
            items.map { it.quantityMilli to it.rateMinor },
            invoice.taxPercentX100,
            invoice.discountMinor,
            invoice.paidMinor
        )
        val status = InvoiceMath.displayStatus(
            invoice.status, totals.totalMinor, invoice.paidMinor,
            invoice.dueDate, System.currentTimeMillis()
        )
        CuedLazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                LifeCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = invoice.clientName.ifBlank { "-" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatDate(invoice.issueDate) +
                                    (invoice.dueDate?.let { due ->
                                        " · " + stringResource(
                                            R.string.invoices_due_date
                                        ) + " " + formatDate(due)
                                    } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        InvoiceStatusChip(status)
                    }
                    Spacer(Modifier.height(12.dp))
                    items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    color = MaterialTheme.colorScheme
                                        .onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatQuantityMilli(
                                        item.quantityMilli
                                    ) + " x " + Money(
                                        item.rateMinor, invoice.currency
                                    ).display(hideBalance),
                                    style = MaterialTheme.typography
                                        .bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                            }
                            Text(
                                text = Money(
                                    InvoiceMath.lineTotalMinor(
                                        item.quantityMilli, item.rateMinor
                                    ),
                                    invoice.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (index != items.lastIndex) RowDivider()
                    }
                    Spacer(Modifier.height(8.dp))
                    RowDivider()
                    Spacer(Modifier.height(8.dp))
                    TotalRow(
                        stringResource(R.string.invoices_subtotal),
                        Money(totals.subtotalMinor, invoice.currency)
                            .display(hideBalance)
                    )
                    if (totals.discountMinor > 0L) {
                        TotalRow(
                            stringResource(R.string.invoices_discount),
                            "-" + Money(
                                totals.discountMinor, invoice.currency
                            ).display(hideBalance)
                        )
                    }
                    if (totals.taxMinor > 0L) {
                        TotalRow(
                            stringResource(R.string.invoices_tax),
                            Money(totals.taxMinor, invoice.currency)
                                .display(hideBalance)
                        )
                    }
                    TotalRow(
                        stringResource(R.string.invoices_total),
                        Money(totals.totalMinor, invoice.currency)
                            .display(hideBalance),
                        bold = true
                    )
                    if (totals.paidMinor > 0L) {
                        TotalRow(
                            stringResource(
                                R.string.invoices_paid_amount
                            ),
                            Money(totals.paidMinor, invoice.currency)
                                .display(hideBalance)
                        )
                        TotalRow(
                            stringResource(R.string.invoices_balance),
                            Money(totals.balanceMinor, invoice.currency)
                                .display(hideBalance),
                            bold = true
                        )
                    }
                    if (invoice.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = invoice.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (status != "PAID" && status != "CANCELLED") {
                        Button(
                            onClick = { paying = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    R.string.invoices_record_payment
                                )
                            )
                        }
                    }
                    if (invoice.status == "DRAFT") {
                        OutlinedButton(
                            onClick = {
                                lifeViewModel.saveInvoice(
                                    invoice.copy(status = "SENT"), items
                                ) { ok ->
                                    onMessage(
                                        if (ok) {
                                            savedDetailMessage
                                        } else {
                                            failedMessage
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    R.string.invoices_mark_sent
                                )
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val file = lifeViewModel.invoicePdfFile(
                                    invoice, items, sellerName, pdfLabels
                                )
                                if (file == null) {
                                    onMessage(pdfFailedMessage)
                                } else {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        context.packageName +
                                            ".fileprovider",
                                        file
                                    )
                                    val intent = Intent(
                                        Intent.ACTION_SEND
                                    ).apply {
                                        type = "application/pdf"
                                        putExtra(
                                            Intent.EXTRA_STREAM, uri
                                        )
                                        addFlags(
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(
                                                intent, invoice.number
                                            )
                                        )
                                    }.onFailure {
                                        onMessage(pdfFailedMessage)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.invoices_share_pdf))
                    }
                    Row {
                        TextButton(onClick = { onEdit(invoice.id) }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { deleteTarget = true }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (paying && invoice != null) {
        val visibleWallets = wallets.filter {
            !it.wallet.hidden && !it.wallet.archived
        }
        val items = allItems.filter { it.invoiceId == invoice.id }
        val totals = InvoiceMath.totals(
            items.map { it.quantityMilli to it.rateMinor },
            invoice.taxPercentX100,
            invoice.discountMinor,
            invoice.paidMinor
        )
        var amountText by remember(invoice.id) {
            mutableStateOf(
                minorToInput(totals.balanceMinor, invoice.currency)
            )
        }
        var walletId by remember(invoice.id) {
            mutableStateOf(
                invoice.walletId
                    ?: visibleWallets.firstOrNull()?.wallet?.id
            )
        }
        var categoryId by remember(invoice.id) {
            mutableStateOf<String?>(null)
        }
        var showWallets by remember { mutableStateOf(false) }
        var showCategories by remember { mutableStateOf(false) }
        var payError by remember { mutableStateOf<String?>(null) }
        var paySaving by remember { mutableStateOf(false) }
        val invalidAmount = stringResource(R.string.enter_valid_amount)
        val chooseWalletMessage = stringResource(R.string.choose_wallet)
        AppAlertDialog(
            onDismissRequest = { if (!paySaving) paying = false },
            title = {
                Text(stringResource(R.string.invoices_record_payment), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LifeTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = stringResource(
                            R.string.invoices_payment_amount
                        ) + " (" + invoice.currency + ")",
                        decimal = true
                    )
                    LifePickerRow(
                        label = stringResource(R.string.wallet),
                        value = visibleWallets.firstOrNull {
                            it.wallet.id == walletId
                        }?.wallet?.name
                            ?: stringResource(R.string.choose_wallet),
                        onClick = { showWallets = true }
                    )
                    LifePickerRow(
                        label = stringResource(R.string.category),
                        value = categories.firstOrNull {
                            it.id == categoryId
                        }?.displayName(bangla)
                            ?: stringResource(R.string.category),
                        onClick = { showCategories = true }
                    )
                    LifeErrorText(payError)
                }
            },
            confirmButton = {
                Button(
                    enabled = !paySaving,
                    onClick = {
                        val amount = parseAmountMinor(
                            amountText, invoice.currency
                        )
                        val targetWallet = walletId
                        when {
                            amount == null || amount <= 0L ->
                                payError = invalidAmount
                            targetWallet == null ->
                                payError = chooseWalletMessage
                            else -> {
                                paySaving = true
                                payError = null
                                lifeViewModel.recordInvoicePayment(
                                    invoice.id, amount, targetWallet,
                                    categoryId
                                ) { ok ->
                                    paySaving = false
                                    if (ok) {
                                        paying = false
                                        onMessage(paymentDoneMessage)
                                    } else {
                                        payError = paymentTooMuchMessage
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { paying = false },
                    enabled = !paySaving,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
        if (showWallets) {
            WalletPickerDialog(
                wallets = visibleWallets,
                onDismiss = { showWallets = false },
                onPick = {
                    walletId = it.wallet.id
                    showWallets = false
                }
            )
        }
        if (showCategories) {
            CategoryPickerDialog(
                categories = categories,
                type = "INCOME",
                onDismiss = { showCategories = false },
                onPick = {
                    categoryId = it.id
                    showCategories = false
                }
            )
        }
    }
    if (deleteTarget && invoice != null) {
        ConfirmDeleteDialog(
            message = stringResource(R.string.invoices_delete),
            onDismiss = { deleteTarget = false },
            onConfirm = {
                lifeViewModel.deleteInvoice(invoice) { ok ->
                    deleteTarget = false
                    if (ok) {
                        onMessage(deletedMessage)
                        onBack()
                    } else {
                        onMessage(failedMessage)
                    }
                }
            }
        )
    }
}

/** Order create/edit with items and status (kit 5.13). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderEditScreen(
    orderId: String?,
    mainCurrency: String,
    hideBalance: Boolean = false,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val orders by lifeViewModel.orders.collectAsStateWithLifecycle()
    val allItems by lifeViewModel.orderItems.collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    val existing = orders.firstOrNull { it.id == orderId }
    var loaded by remember(orderId) { mutableStateOf(orderId == null) }
    var notFound by remember(orderId) { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var title by remember(orderId) { mutableStateOf("") }
    var supplier by remember(orderId) { mutableStateOf("") }
    var contactId by remember(orderId) { mutableStateOf<String?>(null) }
    var status by remember(orderId) { mutableStateOf("PENDING") }
    var expectedDate by remember(orderId) { mutableStateOf<Long?>(null) }
    var notes by remember(orderId) { mutableStateOf("") }
    var lines by remember(orderId) { mutableStateOf(listOf(LineDraft())) }
    var showContacts by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val savedMessage = stringResource(R.string.orders_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)
    val currency = existing?.currency ?: mainCurrency
    val statuses = listOf(
        "PENDING", "CONFIRMED", "SHIPPED", "DELIVERED", "CANCELLED"
    )

    LaunchedEffect(orderId) {
        if (orderId != null && !loaded) {
            val fetched = runCatching {
                lifeViewModel.orderWithItems(orderId)
            }.getOrNull()
            if (fetched == null) {
                notFound = true
            }
            if (fetched != null) {
                val (order, savedItems) = fetched
                title = order.title
                supplier = order.supplierName
                contactId = order.contactId
                status = order.status
                expectedDate = order.expectedDate
                notes = order.notes
                val savedLines = savedItems.sortedBy { it.sortOrder }
                if (savedLines.isNotEmpty()) {
                    lines = savedLines.map { item ->
                        LineDraft(
                            id = item.id,
                            description = item.description,
                            quantityText = formatQuantityMilli(
                                item.quantityMilli
                            ),
                            rateText = minorToInput(
                                item.rateMinor, order.currency
                            )
                        )
                    }
                }
            }
            loaded = true
        }
    }

    val total = remember(lines, currency) {
        lines.sumOf { line ->
            val quantity = ScaledDecimal.parse(
                line.quantityText, ScaledDecimal.MILLI_DIGITS
            ) ?: 0L
            val rate = if (line.rateText.isBlank()) {
                0L
            } else {
                parseAmountMinor(line.rateText, currency) ?: 0L
            }
            InvoiceMath.lineTotalMinor(quantity, rate)
        }
    }

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(
                    if (orderId == null) {
                        R.string.orders_add
                    } else {
                        R.string.orders_edit
                    }
                ),
                onBack = onBack
            )
        }
        if (!loaded) {
            item { CircularProgressIndicator() }
        }
        if (notFound) {
            item {
                Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            LifeCard {
                LifeTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = stringResource(R.string.orders_order_title)
                )
                Spacer(Modifier.height(10.dp))
                LifePickerRow(
                    label = stringResource(R.string.supplier),
                    value = contacts.firstOrNull { it.id == contactId }
                        ?.name ?: supplier.ifBlank {
                        stringResource(R.string.contacts_pick)
                    },
                    onClick = { showContacts = true }
                )
                Spacer(Modifier.height(10.dp))
                LifeTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = stringResource(R.string.supplier)
                )
                Spacer(Modifier.height(10.dp))
                LifePickerRow(
                    label = stringResource(R.string.orders_expected_date),
                    value = expectedDate?.let { formatDate(it) }
                        ?: stringResource(R.string.life_none),
                    onClick = { showDatePicker = true }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.status),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // 2 across on small phones so labels stay readable
                    // at large font sizes; 3 otherwise.
                    val statusColumns =
                        if (LocalConfiguration.current.screenWidthDp < 360) 2 else 3
                    statuses.chunked(statusColumns).forEach { rowStatuses ->
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {
                            rowStatuses.forEach { key ->
                                val selected = status == key
                                androidx.compose.material3.Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme
                                            .surfaceVariant
                                    },
                                    onClick = { status = key },
        border = cardBorder()
    ) {
                                    Text(
                                        text = orderStatusLabel(key),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = Sizes.ButtonHeight)
                                            .padding(
                                                vertical = 12.dp,
                                                horizontal = 2.dp
                                            ),
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme
                                                .onPrimary
                                        } else {
                                            MaterialTheme.colorScheme
                                                .onSurface
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            repeat(statusColumns - rowStatuses.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionHeader(title = stringResource(R.string.invoices_items))
        }
        items(lines.indices.toList(), key = { it }, contentType = { "invoiceLine" }) { index ->
            val line = lines[index]
            LifeCard {
                LifeTextField(
                    value = line.description,
                    onValueChange = { value ->
                        lines = lines.mapIndexed { i, old ->
                            if (i == index) {
                                old.copy(description = value)
                            } else {
                                old
                            }
                        }
                    },
                    label = stringResource(R.string.invoices_item_desc)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = line.quantityText,
                            onValueChange = { value ->
                                lines = lines.mapIndexed { i, old ->
                                    if (i == index) {
                                        old.copy(quantityText = value)
                                    } else {
                                        old
                                    }
                                }
                            },
                            label = stringResource(
                                R.string.invoices_item_qty
                            ),
                            decimal = true
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = line.rateText,
                            onValueChange = { value ->
                                lines = lines.mapIndexed { i, old ->
                                    if (i == index) {
                                        old.copy(rateText = value)
                                    } else {
                                        old
                                    }
                                }
                            },
                            label = stringResource(
                                R.string.invoices_item_rate
                            ) + " (" + currency + ")",
                            decimal = true
                        )
                    }
                }
                if (lines.size > 1) {
                    TextButton(
                        onClick = {
                            lines = lines.filterIndexed { i, _ ->
                                i != index
                            }
                        },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { lines = lines + LineDraft() },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.invoices_add_item))
            }
        }
        item {
            LifeCard {
                LifeTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = stringResource(R.string.invoices_notes),
                    singleLine = false
                )
                Spacer(Modifier.height(12.dp))
                TotalRow(
                    stringResource(R.string.invoices_total),
                    Money(total, currency).display(hideBalance),
                    bold = true
                )
            }
        }
        if (error != null) {
            item { LifeErrorText(error) }
        }
        item {
            Button(
                enabled = loaded && !notFound && !saving,
                onClick = {
                    error = null
                    val validLines = lines.filter {
                        it.description.isNotBlank()
                    }
                    val parsed = validLines.map { line ->
                        Triple(
                            line,
                            ScaledDecimal.parse(
                                line.quantityText,
                                ScaledDecimal.MILLI_DIGITS
                            ),
                            if (line.rateText.isBlank()) {
                                0L
                            } else {
                                parseAmountMinor(line.rateText, currency)
                            }
                        )
                    }
                    when {
                        title.isBlank() -> error = nameRequired
                        parsed.any {
                            it.second == null || it.second!! <= 0L ||
                                it.third == null
                        } -> error = invalidNumber
                        else -> {
                            val order = (existing ?: OrderEntity(
                                id = "", title = title.trim(),
                                currency = currency,
                                createdAt = 0, updatedAt = 0
                            )).copy(
                                title = title.trim(),
                                contactId = contactId,
                                supplierName = supplier.trim(),
                                status = status,
                                expectedDate = expectedDate,
                                notes = notes.trim()
                            )
                            val itemsToSave = parsed.map {
                                (line, quantity, rate) ->
                                OrderItemEntity(
                                    id = line.id,
                                    orderId = order.id,
                                    description = line.description.trim(),
                                    quantityMilli = quantity!!,
                                    rateMinor = rate!!,
                                    createdAt = 0,
                                    updatedAt = 0
                                )
                            }
                            saving = true
                            lifeViewModel.saveOrder(
                                order, itemsToSave
                            ) { ok ->
                                saving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    onBack()
                                } else {
                                    error = failedMessage
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(16.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    text = stringResource(R.string.save),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (existing != null) {
            item {
                TextButton(onClick = { deleteTarget = true }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showContacts) {
        com.hisabnest.app.ui.common.PickerDialog(
            title = stringResource(R.string.supplier),
            items = contacts,
            itemLabel = { it.name },
            onDismiss = { showContacts = false },
            onPick = { contact ->
                contactId = contact.id
                supplier = contact.name
                showContacts = false
            }
        )
    }
    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expectedDate
                ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        expectedDate = state.selectedDateMillis
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
    if (deleteTarget && existing != null) {
        ConfirmDeleteDialog(
            message = stringResource(R.string.orders_delete),
            onDismiss = { deleteTarget = false },
            onConfirm = {
                lifeViewModel.deleteOrder(existing) { ok ->
                    deleteTarget = false
                    if (ok) {
                        onMessage(deletedMessage)
                        onBack()
                    } else {
                        onMessage(failedMessage)
                    }
                }
            }
        )
    }
}
