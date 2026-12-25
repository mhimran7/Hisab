package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth


import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.ShoppingItemEntity
import com.hisabnest.app.data.local.ShoppingListEntity
import com.hisabnest.app.domain.ScaledDecimal
import com.hisabnest.app.domain.ShoppingMath
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.StatusChip
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

/** Shopping lists (kit 5.13). */
@Composable
fun ShoppingListsScreen(
    mainCurrency: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onList: (String) -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val lists by lifeViewModel.shoppingLists.collectAsStateWithLifecycle()
    val items by lifeViewModel.shoppingItems.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    val totalsByList = remember(lists, items) {
        val itemsByList = items.groupBy { it.listId }
        lists.associate { list ->
            list.id to ShoppingMath.totals(
                itemsByList[list.id].orEmpty().map {
                    Triple(it.quantityMilli, it.estPriceMinor, it.checked)
                }
            )
        }
    }
    val savedMessage = stringResource(R.string.shopping_saved)
    val failedMessage = stringResource(R.string.action_failed)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.shopping_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.shopping_add_list
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        if (lists.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ShoppingCart,
                    title = stringResource(R.string.shopping_empty_title),
                    message = stringResource(
                        R.string.shopping_empty_message
                    ),
                    cta = stringResource(R.string.shopping_add_list),
                    onCta = { adding = true }
                )
            }
        }
        items(lists, key = { it.id }, contentType = { "lists" }) { list ->
            val totals = totalsByList[list.id]
                ?: ShoppingMath.totals(emptyList())
            LifeCard(onClick = { onList(list.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = list.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.shopping_items_count,
                                totals.checkedCount,
                                totals.totalCount
                            ) + if (list.archived) {
                                " · " + stringResource(
                                    R.string.shopping_archived
                                )
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Money(totals.allMinor, mainCurrency)
                                .display(hideBalance),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.shopping_total_estimate
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (totals.totalCount > 0) {
                    Spacer(Modifier.height(8.dp))
                    ThinProgressBar(
                        percent = totals.checkedCount.toDouble() /
                            totals.totalCount.toDouble() * 100.0,
                        color = HisabColors.Primary,
                        heightDp = 6
                    )
                }
            }
        }
    }

    if (adding) {
        ShoppingListEditorDialog(
            list = ShoppingListEntity(
                id = "", name = "", createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveShoppingList(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    adding = false
                    }
                }
            }
        )
    }
}

/** One shopping list: quick add, check off, convert to expense. */
@Composable
fun ShoppingListScreen(
    listId: String,
    mainCurrency: String,
    hideBalance: Boolean,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val lists by lifeViewModel.shoppingLists.collectAsStateWithLifecycle()
    val listsLoaded by lifeViewModel.shoppingListsLoaded
        .collectAsStateWithLifecycle()
    val allItems by lifeViewModel.shoppingItems.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    val list = lists.firstOrNull { it.id == listId }
    var quickName by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var addingItem by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf(false) }
    var deleteList by remember { mutableStateOf(false) }
    var deleteItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var converting by remember { mutableStateOf(false) }
    val savedMessage = stringResource(R.string.shopping_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val convertDoneMessage = stringResource(R.string.shopping_convert_done)
    val convertNoneMessage = stringResource(R.string.shopping_convert_none)
    val enterNameMessage = stringResource(R.string.enter_name_first)

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        ScreenHeader(
            title = list?.name ?: stringResource(R.string.shopping_title),
            onBack = onBack,
            actionIcon = {
                if (list != null) {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.shopping_add_item
                        ),
                        onClick = { addingItem = true }
                    )
                }
            }
        )
        Spacer(Modifier.height(12.dp))
        if (list == null) {
            if (!listsLoaded) {
                androidx.compose.material3.CircularProgressIndicator()
            } else {
                Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }
        val items = allItems.filter { it.listId == list.id }
        val totals = ShoppingMath.totals(
            items.map {
                Triple(it.quantityMilli, it.estPriceMinor, it.checked)
            }
        )
        CuedLazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                LifeCard {
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.shopping_total_estimate
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(totals.allMinor, mainCurrency)
                                    .display(hideBalance),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.shopping_checked_estimate
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(
                                    totals.checkedMinor, mainCurrency
                                ).display(hideBalance),
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = HisabColors.Primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { converting = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.shopping_convert))
                    }
                    Row {
                        TextButton(onClick = { editingList = true }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            onClick = {
                                lifeViewModel.saveShoppingList(
                                    list.copy(archived = !list.archived)
                                ) { ok ->
                                    onMessage(
                                        if (ok) savedMessage
                                        else failedMessage
                                    )
                                }
                            }
                        , modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding) {
                            Text(
                                stringResource(
                                    if (list.archived) {
                                        R.string.unarchive
                                    } else {
                                        R.string.shopping_archive
                                    }
                                )
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { deleteList = true }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = quickName,
                            onValueChange = { quickName = it },
                            label = stringResource(
                                R.string.shopping_add_item
                            )
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (quickName.isBlank()) {
                                onMessage(enterNameMessage)
                            } else {
                                val toAdd = quickName.trim()
                                lifeViewModel.saveShoppingItem(
                                    ShoppingItemEntity(
                                        id = "",
                                        listId = list.id,
                                        name = toAdd,
                                        createdAt = 0,
                                        updatedAt = 0
                                    )
                                ) { ok ->
                                    if (ok) {
                                        if (quickName.trim() == toAdd) {
                                            quickName = ""
                                        }
                                    } else {
                                        onMessage(failedMessage)
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.add))
                    }
                }
            }
            if (items.isEmpty()) {
                item {
                    LifeCard {
                        Text(
                            text = stringResource(
                                R.string.shopping_no_items
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            items(items, key = { it.id }, contentType = { "items" }) { item ->
                val estimate = ShoppingMath.itemEstimateMinor(
                    item.quantityMilli, item.estPriceMinor
                )
                LifeCard(onClick = { editingItem = item }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = item.checked,
                            onCheckedChange = { checked ->
                                lifeViewModel.saveShoppingItem(
                                    item.copy(checked = checked)
                                ) { ok ->
                                    if (!ok) onMessage(failedMessage)
                                }
                            }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textDecoration = if (item.checked) {
                                    TextDecoration.LineThrough
                                } else {
                                    null
                                },
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatQuantityMilli(
                                    item.quantityMilli
                                ) + if (item.unit.isBlank()) {
                                    ""
                                } else {
                                    " " + item.unit
                                } + if (item.estPriceMinor > 0L) {
                                    " x " + Money(
                                        item.estPriceMinor, mainCurrency
                                    ).display(hideBalance)
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.convertedRecordId != null) {
                                Spacer(Modifier.height(4.dp))
                                StatusChip(
                                    text = stringResource(
                                        R.string.shopping_converted
                                    ),
                                    container = HisabColors.Income
                                        .copy(alpha = 0.14f),
                                    content = HisabColors.Income
                                )
                            }
                        }
                        if (estimate > 0L) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = Money(estimate, mainCurrency)
                                    .display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { deleteItem = item }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (addingItem && list != null) {
        ShoppingItemEditorDialog(
            item = ShoppingItemEntity(
                id = "", listId = list.id, name = "",
                createdAt = 0, updatedAt = 0
            ),
            currency = mainCurrency,
            onDismiss = { addingItem = false },
            onSave = { toSave, done ->
                lifeViewModel.saveShoppingItem(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    addingItem = false
                    }
                }
            }
        )
    }
    editingItem?.let { item ->
        ShoppingItemEditorDialog(
            item = item,
            currency = mainCurrency,
            onDismiss = { editingItem = null },
            onSave = { toSave, done ->
                lifeViewModel.saveShoppingItem(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editingItem = null
                    }
                }
            }
        )
    }
    if (editingList && list != null) {
        ShoppingListEditorDialog(
            list = list,
            onDismiss = { editingList = false },
            onSave = { toSave, done ->
                lifeViewModel.saveShoppingList(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editingList = false
                    }
                }
            }
        )
    }
    if (deleteList && list != null) {
        ConfirmDeleteDialog(
            message = stringResource(R.string.shopping_delete_list),
            onDismiss = { deleteList = false },
            onConfirm = {
                lifeViewModel.deleteShoppingList(list) { ok ->
                    deleteList = false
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
    deleteItem?.let { item ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.shopping_delete_item),
            onDismiss = { deleteItem = null },
            onConfirm = {
                lifeViewModel.deleteShoppingItem(item) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteItem = null
                }
            }
        )
    }
    if (converting && list != null) {
        val visibleWallets = wallets.filter {
            !it.wallet.hidden && !it.wallet.archived
        }
        var walletId by remember(list.id) {
            mutableStateOf(visibleWallets.firstOrNull()?.wallet?.id)
        }
        var categoryId by remember(list.id) {
            mutableStateOf<String?>(null)
        }
        var showWallets by remember { mutableStateOf(false) }
        var showCategories by remember { mutableStateOf(false) }
        var convertError by remember { mutableStateOf<String?>(null) }
        var convertSaving by remember { mutableStateOf(false) }
        val checkedTotal = allItems.filter {
            it.listId == list.id && it.checked &&
                it.convertedRecordId == null
        }.sumOf {
            ShoppingMath.itemEstimateMinor(it.quantityMilli, it.estPriceMinor)
        }
        AppAlertDialog(
            onDismissRequest = { if (!convertSaving) converting = false },
            title = {
                Text(stringResource(R.string.shopping_convert_title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = Money(checkedTotal, mainCurrency)
                            .display(hideBalance),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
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
                    LifeErrorText(convertError)
                }
            },
            confirmButton = {
                Button(
                    enabled = !convertSaving,
                    onClick = {
                        val targetWallet = walletId
                        if (targetWallet == null || checkedTotal <= 0L) {
                            convertError = convertNoneMessage
                        } else {
                            convertSaving = true
                            convertError = null
                            lifeViewModel.convertChecked(
                                list.id, targetWallet, categoryId
                            ) { ok ->
                                convertSaving = false
                                if (ok) {
                                    converting = false
                                    onMessage(convertDoneMessage)
                                } else {
                                    convertError = failedMessage
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.shopping_convert), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { converting = false },
                    enabled = !convertSaving,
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
                type = "EXPENSE",
                onDismiss = { showCategories = false },
                onPick = {
                    categoryId = it.id
                    showCategories = false
                }
            )
        }
    }
}

@Composable
private fun ShoppingListEditorDialog(
    list: ShoppingListEntity,
    onDismiss: () -> Unit,
    onSave: (ShoppingListEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(list.id) { mutableStateOf(list.name) }
    var colorHex by remember(list.id) { mutableStateOf(list.colorHex) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (list.id.isBlank()) {
                        R.string.shopping_add_list
                    } else {
                        R.string.edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LifeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.shopping_list_name)
                )
                ColorPickerRow(
                    selectedHex = colorHex,
                    onPick = { colorHex = it }
                )
                LifeErrorText(error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    if (name.isBlank()) {
                        error = nameRequired
                    } else {
                        saving = true
                        error = null
                        onSave(
                            list.copy(
                                name = name.trim(),
                                colorHex = colorHex
                            )
                        ) { ok ->
                            saving = false
                            if (!ok) error = failedMessage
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
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
private fun ShoppingItemEditorDialog(
    item: ShoppingItemEntity,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (ShoppingItemEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(item.id) { mutableStateOf(item.name) }
    var quantityText by remember(item.id) {
        mutableStateOf(formatQuantityMilli(item.quantityMilli))
    }
    var unit by remember(item.id) { mutableStateOf(item.unit) }
    var priceText by remember(item.id) {
        mutableStateOf(minorToInput(item.estPriceMinor, currency))
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)
    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (item.id.isBlank()) {
                        R.string.shopping_add_item
                    } else {
                        R.string.edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LifeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.shopping_item_name)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = stringResource(
                                R.string.shopping_quantity
                            ),
                            decimal = true
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        LifeTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = stringResource(R.string.shopping_unit)
                        )
                    }
                }
                LifeTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = stringResource(R.string.shopping_est_price) +
                        " (" + currency + ")",
                    decimal = true
                )
                LifeErrorText(error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val quantity = ScaledDecimal.parse(
                        quantityText, ScaledDecimal.MILLI_DIGITS
                    )
                    val price = if (priceText.isBlank()) {
                        0L
                    } else {
                        parseAmountMinor(priceText, currency)
                    }
                    when {
                        name.isBlank() -> error = nameRequired
                        quantity == null || quantity <= 0L ->
                            error = invalidNumber
                        price == null -> error = invalidNumber
                        else -> { saving = true; error = null; onSave(
                            item.copy(
                                name = name.trim(),
                                quantityMilli = quantity,
                                unit = unit.trim(),
                                estPriceMinor = price
                            )
                        ) { ok ->
                                saving = false
                                if (!ok) error = failedMessage
                            } }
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
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
