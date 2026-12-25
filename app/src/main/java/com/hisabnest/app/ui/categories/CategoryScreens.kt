package com.hisabnest.app.ui.categories

import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.horizontalScrollWithEdgeFade

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.dividerColor
import com.hisabnest.app.ui.theme.Sizes
import androidx.compose.material3.HorizontalDivider

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.CuedLazyColumn


import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.repo.CategoryDeleteMode
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.IconPickerRow
import com.hisabnest.app.ui.common.categoryIcon
import com.hisabnest.app.ui.common.TintedIconChip
import com.hisabnest.app.ui.common.categoryIconStyle
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.AppAlertDialog

@Composable
fun CategoriesScreen(
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val actionFailed = stringResource(R.string.action_failed)
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val isBangla = isBanglaLocale()
    var tab by rememberSaveable { mutableStateOf("EXPENSE") }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CategoryEntity?>(null) }

    val typed = remember(categories, tab) {
        categories.filter { it.type == tab }
    }
    // Children grouped once instead of filtering all typed
    // categories for every parent row (and per search keystroke).
    val childrenByParent = remember(typed) {
        typed.filter { it.parentId != null }
            .groupBy { it.parentId }
            .mapValues { (_, children) ->
                children.sortedBy { it.sortOrder }
            }
    }
    val parents = remember(typed, childrenByParent, query) {
        typed.filter { it.parentId == null }
            .sortedBy { it.sortOrder }
            .filter { parent ->
                query.isBlank() ||
                    parent.name.contains(query, ignoreCase = true) ||
                    (parent.nameBn ?: "")
                        .contains(query, ignoreCase = true) ||
                    childrenByParent[parent.id].orEmpty().any {
                        it.name.contains(query, ignoreCase = true) ||
                            (it.nameBn ?: "")
                                .contains(query, ignoreCase = true)
                    }
            }
    }

    CuedLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item {
            Spacer(Modifier.height(16.dp))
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
                    text = stringResource(R.string.categories),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = {
                        editing = null
                        showEditor = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.add_category),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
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
                    "INCOME" to R.string.fab_income
                ).forEach { (value, labelRes) ->
                    val selected = tab == value
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.Transparent
                            )
                            .heightIn(min = Sizes.ButtonHeight)
                            .clickable { tab = value }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            modifier = Modifier.padding(horizontal = 4.dp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_categories)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }
        if (parents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Category,
                    title = stringResource(R.string.no_categories),
                    message = stringResource(R.string.try_different_search),
                    cta = stringResource(
                        if (query.isBlank()) R.string.add_category
                        else R.string.clear_filters
                    ),
                    onCta = {
                        if (query.isBlank()) {
                            editing = null
                            showEditor = true
                        } else {
                            query = ""
                        }
                    }
                )
            }
        }
        items(parents, key = { it.id }, contentType = { "parents" }) { parent ->
            val children = childrenByParent[parent.id].orEmpty()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                Column {
                    CategoryRow(
                        category = parent,
                        isBangla = isBangla,
                        indented = false,
                        onEdit = {
                            editing = parent
                            showEditor = true
                        },
                        onDelete = { deleting = parent }
                    )
                    children.forEach { child ->
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 66.dp, end = 14.dp),
                            color = dividerColor()
                        )
                        CategoryRow(
                            category = child,
                            isBangla = isBangla,
                            indented = true,
                            onEdit = {
                                editing = child
                                showEditor = true
                            },
                            onDelete = { deleting = child }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEditor) {
        CategoryEditorDialog(
            financeViewModel = financeViewModel,
            existing = editing,
            type = tab,
            parents = remember(categories, tab) {
                categories.filter { it.type == tab && it.parentId == null }
            },
            onDismiss = { showEditor = false },
            onSaved = {
                showEditor = false
                onSaved()
            },
            onFailed = { onMessage(actionFailed) }
        )
    }
    deleting?.let { category ->
        DeleteCategoryDialog(
            financeViewModel = financeViewModel,
            category = category,
            targets = categories.filter {
                it.type == category.type && it.parentId == null && it.id != category.id
            },
            onDismiss = { deleting = null },
            onDeleted = {
                deleting = null
                onDeleted()
            },
            onFailed = { onMessage(actionFailed) }
        )
    }
}

@Composable
private fun CategoryRow(
    category: CategoryEntity,
    isBangla: Boolean,
    indented: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.ListRowHeight)
            .pressClickable(onClick = onEdit)
            .padding(
                start = if (indented) 56.dp else 14.dp,
                end = 6.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Name-aware icon + tint (CategoryIcons.kt) so sub-categories
        // get their own icon instead of inheriting the parent's.
        TintedIconChip(
            style = categoryIconStyle(
                name = category.name,
                nameBn = category.nameBn,
                type = category.type,
                storedKey = category.icon,
                storedColorHex = category.colorHex
            ),
            size = if (indented) 36.dp else 44.dp,
            iconSize = if (indented) 18.dp else 22.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = category.displayName(isBangla),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (category.isDefault) {
                Text(
                    text = stringResource(R.string.default_category),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(Sizes.IconButtonSize)) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.edit)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(Sizes.IconButtonSize)) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    financeViewModel: FinanceViewModel,
    existing: CategoryEntity?,
    type: String,
    parents: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onFailed: () -> Unit = {}
) {
    val isBangla = isBanglaLocale()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var nameBn by remember { mutableStateOf(existing?.nameBn ?: "") }
    var parentId by remember { mutableStateOf(existing?.parentId) }
    var iconKey by remember { mutableStateOf(existing?.icon ?: "category") }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: "#0F6B5B") }
    var recordCount by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(existing?.id) {
        recordCount = existing?.let { financeViewModel.categoryRecordCount(it.id) }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.add_category else R.string.edit_category
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text(stringResource(R.string.category_name_bn)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.parent_category),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.horizontalScrollWithEdgeFade(bleed = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChoiceChip(
                        label = stringResource(R.string.no_parent),
                        selected = parentId == null,
                        onClick = { parentId = null }
                    )
                    parents.filter { it.id != existing?.id }.forEach { parent ->
                        ChoiceChip(
                            label = parent.displayName(isBangla),
                            selected = parentId == parent.id,
                            onClick = { parentId = parent.id }
                        )
                    }
                }
                ColorPickerRow(selectedHex = colorHex, onPick = { colorHex = it })
                IconPickerRow(selectedKey = iconKey, onPick = { iconKey = it })
                if (existing != null && (recordCount ?: 0) > 0) {
                    Text(
                        text = stringResource(
                            R.string.category_records_updated,
                            recordCount ?: 0
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (error) {
                    Text(
                        text = stringResource(R.string.name_required),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (saving) return@TextButton
                if (name.isBlank()) {
                    error = true
                    return@TextButton
                }
                val category = CategoryEntity(
                    id = existing?.id ?: "",
                    name = name.trim(),
                    nameBn = nameBn.trim(),
                    type = existing?.type ?: type,
                    parentId = parentId,
                    icon = iconKey,
                    colorHex = colorHex,
                    isDefault = existing?.isDefault ?: false,
                    sortOrder = existing?.sortOrder ?: 1000,
                    createdAt = existing?.createdAt ?: 0,
                    updatedAt = 0
                )
                saving = true
                financeViewModel.saveCategory(category) { ok ->
                    saving = false
                    if (ok) onSaved() else onFailed()
                }
            },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
private fun DeleteCategoryDialog(
    financeViewModel: FinanceViewModel,
    category: CategoryEntity,
    targets: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit,
    onFailed: () -> Unit = {}
) {
    val isBangla = isBanglaLocale()
    var recordCount by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(CategoryDeleteMode.MOVE_RECORDS) }
    var targetId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(category.id) {
        recordCount = financeViewModel.categoryRecordCount(category.id)
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    R.string.delete_category_title,
                    category.displayName(isBangla)
                )
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.category_records_summary,
                        recordCount ?: 0
                    )
                )
                ChoiceChip(
                    label = stringResource(R.string.move_records_to_category),
                    selected = mode == CategoryDeleteMode.MOVE_RECORDS,
                    onClick = { mode = CategoryDeleteMode.MOVE_RECORDS },
                    fillWidth = true
                )
                ChoiceChip(
                    label = stringResource(R.string.move_records_to_trash),
                    selected = mode == CategoryDeleteMode.RECORDS_TO_TRASH,
                    onClick = { mode = CategoryDeleteMode.RECORDS_TO_TRASH },
                    fillWidth = true
                )
                if (mode == CategoryDeleteMode.MOVE_RECORDS) {
                    targets.forEach { target ->
                        ChoiceChip(
                            label = target.displayName(isBangla),
                            selected = targetId == target.id,
                            onClick = { targetId = target.id },
                            fillWidth = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !deleting &&
                    (mode != CategoryDeleteMode.MOVE_RECORDS || targetId != null),
                onClick = {
                    deleting = true
                    financeViewModel.deleteCategory(category, mode, targetId) { ok ->
                        deleting = false
                        if (ok) onDeleted() else onFailed()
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
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    fillWidth: Boolean = false
) {
    Surface(
        modifier = Modifier
            .then(
                if (fillWidth) Modifier.fillMaxWidth()
                else Modifier.widthIn(max = 240.dp)
            )
            .heightIn(min = Sizes.ChipHeight)
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Text(
            text = label,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
