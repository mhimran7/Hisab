package com.hisabnest.app.ui.history

import com.hisabnest.app.ui.common.SkeletonRecordRows
import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.adaptiveContentWidth
import com.hisabnest.app.ui.common.adaptiveDialogSize
import com.hisabnest.app.ui.common.adaptiveListMaxHeight

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.glassTopHighlight
import com.hisabnest.app.ui.theme.raisedBorder
import com.hisabnest.app.ui.theme.dividerColor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.wrapContentHeight

import androidx.compose.foundation.lazy.LazyColumn
import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.repo.RecordDeleteBlock
import com.hisabnest.app.data.repo.isManagedRecordSource
import com.hisabnest.app.data.repo.isUserDeletableSource
import com.hisabnest.app.ui.common.recordDeleteBlockMessageRes
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.SortMenuButton
import com.hisabnest.app.ui.common.dayStartMillis
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDayLabel
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.theme.HisabColors
import java.util.Calendar
import kotlinx.coroutines.launch
import com.hisabnest.app.ui.common.AppAlertDialog

private const val PAGE_SIZE = 50

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onRecordClick: (String) -> Unit,
    onDeleted: (List<String>) -> Unit,
    onDuplicated: () -> Unit,
    onCategoryChanged: () -> Unit,
    onLabelAdded: () -> Unit,
    onMessage: (String) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState? = null
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val labels by financeViewModel.labels.collectAsStateWithLifecycle()
    val contacts by financeViewModel.contacts.collectAsStateWithLifecycle()
    val parentCategories = remember(categories) {
        categories.filter { it.parentId == null }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var period by rememberSaveable { mutableStateOf("ALL") }
    var customStart by rememberSaveable { mutableStateOf<Long?>(null) }
    var customEnd by rememberSaveable { mutableStateOf<Long?>(null) }
    var walletFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var contactFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var labelFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var minText by rememberSaveable { mutableStateOf("") }
    var maxText by rememberSaveable { mutableStateOf("") }

    var items by remember { mutableStateOf<List<RecordListRow>>(emptyList()) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Kept so the bulk bar's exit animation still shows the last
    // count instead of flashing "0 selected" while it shrinks.
    var lastSelectedCount by remember { mutableStateOf(0) }
    LaunchedEffect(selectedIds.size) {
        if (selectedIds.isNotEmpty()) lastSelectedCount = selectedIds.size
    }
    var showFilters by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    // Back clears selection / closes search before the
    // shell's double-back-to-exit sees it (root tabs only).
    BackHandler(enabled = selectedIds.isNotEmpty() || searchOpen) {
        if (selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        } else {
            searchOpen = false
            query = ""
        }
    }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showLabelPicker by remember { mutableStateOf(false) }
    var pickCustomStart by remember { mutableStateOf(false) }
    var pickCustomEnd by remember { mutableStateOf(false) }
    var periodBeforeCustom by rememberSaveable { mutableStateOf("ALL") }
    var generation by remember { mutableStateOf(0) }
    // One in-flight swipe action per record: a second swipe while
    // delete/duplicate is running must not fire again (the record
    // may already be gone, which showed "Could not complete").
    var swipeBusyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()
    val isBangla = isBanglaLocale()
    val actionFailedMessage = stringResource(R.string.action_failed)
    val context = LocalContext.current
    // Managed (goal/bill/loan/EMI/DPS/vault) swipe-delete asks
    // first because it permanently reverses the linked entry;
    // bulk delete always asks first.
    var pendingManagedDelete by remember {
        mutableStateOf<RecordListRow?>(null)
    }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var bulkDeleting by remember { mutableStateOf(false) }
    val dateRangeInvalidMessage = stringResource(R.string.date_range_invalid)

    fun rangeForPeriod(): Pair<Long?, Long?> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        return when (period) {
            "TODAY" -> dayStartMillis(now) to null
            "WEEK" -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                dayStartMillis(cal.timeInMillis) to null
            }
            "MONTH" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                dayStartMillis(cal.timeInMillis) to null
            }
            "SIX_MONTHS" -> {
                cal.add(Calendar.MONTH, -6)
                cal.timeInMillis to null
            }
            "YEAR" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                dayStartMillis(cal.timeInMillis) to null
            }
            "CUSTOM" -> customStart to customEnd
            else -> null to null
        }
    }

    suspend fun loadPage(offset: Int): List<RecordListRow> {
        val (start, end) = rangeForPeriod()
        val startedAt = System.currentTimeMillis()
        val page = financeViewModel.searchHistory(
            query = query,
            type = typeFilter,
            startMillis = start,
            endMillis = end,
            walletId = walletFilter,
            categoryId = categoryFilter,
            minMinor = parseFilterMinor(minText),
            maxMinor = parseFilterMinor(maxText),
            limit = PAGE_SIZE,
            offset = offset,
            contactId = contactFilter,
            labelId = labelFilter
        )
        com.hisabnest.app.domain.PerfStats.record(
            "history_page",
            System.currentTimeMillis() - startedAt
        )
        return page
    }

    LaunchedEffect(
        query, typeFilter, period, customStart, customEnd,
        walletFilter, categoryFilter, contactFilter, labelFilter,
        minText, maxText, refreshKey
    ) {
        val gen = ++generation
        loading = true
        loadingMore = false
        if (query.isNotEmpty()) kotlinx.coroutines.delay(300)
        val page = loadPage(0)
        if (gen == generation) {
            items = page
            hasMore = page.size == PAGE_SIZE
            loading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .adaptiveContentWidth()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.nav_history),
                modifier = Modifier.weight(1f),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick={ searchOpen=!searchOpen; if(!searchOpen) query="" }, modifier=Modifier.size(Sizes.IconButtonSize)) {
                Icon(if(searchOpen) Icons.Filled.Close else Icons.Filled.Search, contentDescription=stringResource(R.string.search_records_hint), tint=if(query.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
            }
            IconButton(onClick={ showFilters=true }, modifier=Modifier.size(Sizes.IconButtonSize)) {
                Icon(Icons.Filled.Tune, contentDescription=stringResource(R.string.filters))
            }
        }
        AnimatedVisibility(visible=searchOpen, enter=expandVertically()+fadeIn(), exit=shrinkVertically()+fadeOut()) {
        Column {
        Spacer(Modifier.height(8.dp))
        // Pill search box, fixed height (user 2026-12-22): the
        // long placeholder wrapped to two lines and made the
        // empty box taller than the typed box. Placeholder is
        // one line with ellipsis now and the height never
        // changes, empty or typed.
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    stringResource(R.string.search_records_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick={query=""}, modifier=Modifier.size(Sizes.IconButtonSize)) {
                    Icon(Icons.Filled.Close, contentDescription=stringResource(R.string.cancel))
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .focusRequester(searchFocus)
        )
        }
        }
        LaunchedEffect(searchOpen){ if(searchOpen) runCatching{ searchFocus.requestFocus() } }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.all),
                selected = typeFilter == null,
                onClick = { typeFilter = null }
            )
            FilterChip(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.fab_expense),
                selected = typeFilter == "EXPENSE",
                onClick = { typeFilter = "EXPENSE" }
            )
            FilterChip(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.fab_income),
                selected = typeFilter == "INCOME",
                onClick = { typeFilter = "INCOME" }
            )
            FilterChip(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.fab_transfer),
                selected = typeFilter == "TRANSFER",
                onClick = { typeFilter = "TRANSFER" }
            )
        }
        Spacer(Modifier.height(8.dp))
        SortMenuButton(
            options = listOf(
                "TODAY" to stringResource(R.string.today),
                "WEEK" to stringResource(R.string.this_week),
                "MONTH" to stringResource(R.string.this_month),
                "SIX_MONTHS" to stringResource(R.string.six_months),
                "YEAR" to stringResource(R.string.this_year),
                "ALL" to stringResource(R.string.all_time),
                "CUSTOM" to stringResource(R.string.custom_range)
            ),
            selectedKey = period,
            prefixLabel = stringResource(R.string.export_period),
            onSelect = { value ->
                if (value == "CUSTOM" && period != "CUSTOM") {
                    periodBeforeCustom = period
                }
                period = value
                if (value == "CUSTOM") pickCustomStart = true
            }
        )

        // Bulk action bar: selection count + close live inside the
        // bar itself (not up in the page header), with the three
        // actions as equal compact cells below a hairline divider.
        AnimatedVisibility(
            visible = selectedIds.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                val barShape = RoundedCornerShape(20.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassTopHighlight(barShape),
                    shape = barShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = raisedBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 12.dp, vertical = 10.dp
                        )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.primary
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.selected_count,
                                    if (selectedIds.isNotEmpty())
                                        selectedIds.size
                                    else lastSelectedCount
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surface
                                    )
                                    .pressClickable {
                                        selectedIds = emptySet()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription =
                                        stringResource(R.string.cancel),
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = dividerColor())
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(6.dp)
                        ) {
                            BulkAction(
                                icon = Icons.Filled.Delete,
                                label = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (!bulkDeleting) {
                                        showBulkDeleteConfirm = true
                                    }
                                }
                            )
                            BulkAction(
                                icon = Icons.Filled.Category,
                                label = stringResource(
                                    R.string.change_category
                                ),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                                onClick = { showCategoryPicker = true }
                            )
                            BulkAction(
                                icon = Icons.Filled.Label,
                                label = stringResource(R.string.add_label),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                                onClick = { showLabelPicker = true }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (loading && items.isEmpty()) {
            // Skeleton rows in the record-row shape instead of a
            // bare spinner, so the list does not jump on load.
            SkeletonRecordRows()
            return@Column
        }
        // Silent refresh after a swipe action: no progress bar or
        // dimming over the list, which read as a ghost/overlap.
        if (items.isEmpty()) {
            val noFilters = query.isBlank() && typeFilter == null &&
                period == "ALL" && walletFilter == null &&
                categoryFilter == null && contactFilter == null &&
                labelFilter == null && minText.isBlank() && maxText.isBlank()
            EmptyStateCard(
                icon = Icons.Filled.History,
                title = stringResource(
                    if (noFilters) R.string.no_records_yet else R.string.no_results
                ),
                message = stringResource(
                    if (noFilters) {
                        R.string.no_records_message
                    } else R.string.try_different_search
                ),
                cta = if (noFilters) null
                else stringResource(R.string.clear_filters),
                onCta = {
                    query = ""
                    typeFilter = null
                    period = "ALL"
                    customStart = null
                    customEnd = null
                    walletFilter = null
                    categoryFilter = null
                    contactFilter = null
                    labelFilter = null
                    minText = ""
                    maxText = ""
                }
            )
            return@Column
        }

        // Group and total each day in one remembered pass so
        // header items do no filtering/summing while scrolling.
        val grouped = remember(items) {
            items.groupBy { dayStartMillis(it.record.dateTime) }
                .toSortedMap(compareByDescending { it })
        }
        val dayTotals = remember(grouped) {
            grouped.mapValues { (_, dayItems) ->
                var income = 0L
                var expense = 0L
                for (row in dayItems) {
                    // Day header is wallet movement (+in / -out),
                    // so loan principal flow counts here even
                    // though it is never income/expense.
                    when {
                        row.record.type == "INCOME" ||
                            row.record.flowDirection == "IN" ->
                            income += row.record.amountMinor
                        row.record.type == "EXPENSE" ||
                            row.record.flowDirection == "OUT" ->
                            expense += row.record.amountMinor
                    }
                }
                income to expense
            }
        }
        CuedLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (loading && items.isEmpty()) 0.5f else 1f),
            contentPadding = PaddingValues(bottom = Sizes.BottomBarClearance),
            verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
        ) {
            grouped.forEach { (day, dayItems) ->
                item(key = "day-$day", contentType = "dayHeader") {
                    val (income, expense) =
                        dayTotals[day] ?: (0L to 0L)
                    val currency = dayItems.firstOrNull()?.record?.currency ?: "BDT"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            SectionHeader(title = formatDayLabel(day))
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier.weight(1f, fill = false),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (income > 0L) {
                                Text(
                                    text = "+ " + Money(income, currency)
                                        .display(hideBalance),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = HisabColors.Income,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }
                            if (income > 0L && expense > 0L) {
                                Spacer(Modifier.width(10.dp))
                            }
                            if (expense > 0L) {
                                Text(
                                    text = "− " + Money(expense, currency)
                                        .display(hideBalance),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = HisabColors.Expense,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
                items(dayItems, key = { it.record.id }, contentType = { "dayItems" }) { row ->
                    // derivedStateOf: only rows whose selection
                    // actually flips recompose, not every visible
                    // row on each selection change.
                    val selected by remember(row.record.id) {
                        derivedStateOf { row.record.id in selectedIds }
                    }
                    // Duplicate only for plain records; delete is
                    // offered for every record (managed records ask
                    // for confirmation, blocked ones explain why).
                    val duplicateEnabled =
                        isUserDeletableSource(row.record.source) &&
                            row.record.emiPlanId == null
                    // Deliberate-swipe guard: a slight swipe (or a
                    // quick fling from a small offset, which the
                    // velocity threshold alone would accept) must
                    // not delete/duplicate. The row has to be dragged
                    // at least 40% of its width; the positional
                    // threshold below is 45%. Holders (not state) so
                    // writing them never recomposes the row.
                    val rowWidthHolder = remember(row.record.id) { IntArray(1) }
                    val dismissStateHolder = remember(row.record.id) {
                        arrayOfNulls<SwipeToDismissBoxState>(1)
                    }
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            val swipeOffset = runCatching {
                                dismissStateHolder[0]?.requireOffset() ?: 0f
                            }.getOrDefault(0f)
                            val deliberateSwipe = rowWidthHolder[0] <= 0 ||
                                kotlin.math.abs(swipeOffset) >=
                                rowWidthHolder[0] * 0.40f
                            // Never let the box settle dismissed: the
                            // row always springs back (duplicate) or
                            // is removed from the list (delete), so no
                            // half-swiped ghost row can remain.
                            if (value != SwipeToDismissBoxValue.Settled &&
                                deliberateSwipe &&
                                row.record.id !in swipeBusyIds
                            ) {
                                if (value ==
                                    SwipeToDismissBoxValue.EndToStart &&
                                    row.record.emiPlanId != null
                                ) {
                                    onMessage(
                                        context.getString(
                                            recordDeleteBlockMessageRes(
                                                RecordDeleteBlock
                                                    .EMI_LINKED_EXPENSE
                                            )
                                        )
                                    )
                                } else if (value ==
                                    SwipeToDismissBoxValue.EndToStart &&
                                    isManagedRecordSource(row.record.source)
                                ) {
                                    pendingManagedDelete = row
                                } else if (value ==
                                    SwipeToDismissBoxValue.EndToStart &&
                                    !isUserDeletableSource(row.record.source)
                                ) {
                                    onMessage(
                                        context.getString(
                                            recordDeleteBlockMessageRes(
                                                RecordDeleteBlock
                                                    .UNKNOWN_SOURCE
                                            )
                                        )
                                    )
                                } else {
                                swipeBusyIds = swipeBusyIds + row.record.id
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    financeViewModel.deleteRecord(row.record.id) { trashId ->
                                        swipeBusyIds = swipeBusyIds - row.record.id
                                        if (trashId != null) {
                                            // Remove locally instead of a
                                            // full reload: no list rebuild
                                            // or placement animation while
                                            // the swipe is returning.
                                            items = items.filterNot {
                                                it.record.id == row.record.id
                                            }
                                            selectedIds = selectedIds - row.record.id
                                            onDeleted(listOf(trashId))
                                        } else {
                                            onMessage(actionFailedMessage)
                                        }
                                    }
                                } else {
                                    financeViewModel.duplicateRecord(row.record.id) { ok ->
                                        swipeBusyIds = swipeBusyIds - row.record.id
                                        if (ok) {
                                            refreshKey++
                                            onDuplicated()
                                        } else {
                                            onMessage(actionFailedMessage)
                                        }
                                    }
                                }
                                }
                            }
                            false
                        },
                        // Require a deliberate drag across 45% of the
                        // row width before delete/duplicate triggers.
                        positionalThreshold = { totalDistance ->
                            totalDistance * 0.45f
                        }
                    )
                    dismissStateHolder[0] = dismissState
                    // Explicit reset once the action finishes, in case
                    // a reload/recomposition interrupted the spring
                    // back and left the row offset.
                    LaunchedEffect(row.record.id in swipeBusyIds) {
                        if (row.record.id !in swipeBusyIds) {
                            runCatching { dismissState.reset() }
                        }
                    }
                    SwipeToDismissBox(
                        // No animateItem(): its placement/fade animation
                        // overlapped rows (ghost) whenever the list
                        // refreshed right after a swipe.
                        modifier = Modifier.onSizeChanged {
                            rowWidthHolder[0] = it.width
                        },
                        state = dismissState,
                        enableDismissFromStartToEnd = duplicateEnabled,
                        enableDismissFromEndToStart = true,
                        backgroundContent = {
                            val isDelete =
                                dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                            // Faint until the deliberate-swipe point
                            // (40% of width), stronger once armed, so
                            // a slight swipe visibly does nothing.
                            val swipeFraction = if (rowWidthHolder[0] > 0) {
                                kotlin.math.abs(
                                    runCatching { dismissState.requireOffset() }
                                        .getOrDefault(0f)
                                ) / rowWidthHolder[0]
                            } else 0f
                            val swipeArmed = swipeFraction >= 0.40f
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(18.dp),
                                color = when {
                                    dismissState.dismissDirection ==
                                        SwipeToDismissBoxValue.Settled -> Color.Transparent
                                    isDelete -> HisabColors.ExpenseGraphic.copy(
                                        alpha = if (swipeArmed) 0.32f else 0.13f
                                    )
                                    else -> HisabColors.IncomeGraphic.copy(
                                        alpha = if (swipeArmed) 0.32f else 0.13f
                                    )
                                },
        border = cardBorder()
    ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    contentAlignment = if (isDelete) {
                                        Alignment.CenterEnd
                                    } else Alignment.CenterStart
                                ) {
                                    Icon(
                                        imageVector = if (isDelete) Icons.Filled.Delete
                                        else Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        tint = (if (isDelete) HisabColors.Expense
                                        else HisabColors.Income).copy(
                                            alpha = if (swipeArmed) 1f else 0.45f
                                        )
                                    )
                                }
                            }
                        }
                    ) {
                        Box {
                            RecordRow(
                                row = row,
                                hidden = hideBalance,
                                selected = selected,
                                asCard = true,
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (selected) {
                                            selectedIds - row.record.id
                                        } else selectedIds + row.record.id
                                    } else {
                                        onRecordClick(row.record.id)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (selected) {
                                        selectedIds - row.record.id
                                    } else selectedIds + row.record.id
                                }
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (hasMore) {
                item(key = "load-more", contentType = "loadMore") {
                    OutlinedButton(
                        onClick = {
                            if (!loadingMore && !loading) {
                                loadingMore = true
                                val gen = generation
                                val offset = items.size
                                scope.launch {
                                    try {
                                        val page = loadPage(offset)
                                        if (gen == generation) {
                                            val known = items
                                                .map { it.record.id }.toSet()
                                            items = items + page.filter {
                                                it.record.id !in known
                                            }
                                            hasMore = page.size == PAGE_SIZE
                                        }
                                    } finally {
                                        if (gen == generation) loadingMore = false
                                    }
                                }
                            }
                        },
                        enabled = !loadingMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ButtonHeight)
                            .padding(vertical = 8.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.load_more))
                    }
                }
            }
            item(key = "bottom-space", contentType = "spacer") { Spacer(Modifier.height(24.dp)) }
        }
    }

    pendingManagedDelete?.let { pendingRow ->
        AppAlertDialog(
            onDismissRequest = { pendingManagedDelete = null },
            title = { Text(stringResource(R.string.delete_record_title)) },
            text = {
                Text(stringResource(R.string.delete_linked_record_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingManagedDelete = null
                        financeViewModel.deleteRecordDetailed(
                            pendingRow.record.id
                        ) { result ->
                            if (result.deleted) {
                                items = items.filterNot {
                                    it.record.id in result.deletedRecordIds
                                }
                                selectedIds =
                                    selectedIds - result.deletedRecordIds.toSet()
                                onMessage(
                                    context.getString(
                                        R.string.record_deleted_permanent
                                    )
                                )
                            } else {
                                onMessage(
                                    context.getString(
                                        recordDeleteBlockMessageRes(
                                            result.block
                                                ?: RecordDeleteBlock
                                                    .UNKNOWN_SOURCE
                                        )
                                    )
                                )
                            }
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
                TextButton(
                    onClick = { pendingManagedDelete = null },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }

    if (showBulkDeleteConfirm) {
        AppAlertDialog(
            onDismissRequest = {
                if (!bulkDeleting) showBulkDeleteConfirm = false
            },
            title = {
                Text(
                    stringResource(
                        R.string.delete_records_title,
                        selectedIds.size
                    )
                )
            },
            text = {
                Text(stringResource(R.string.delete_records_message))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!bulkDeleting) {
                            bulkDeleting = true
                            val ids = selectedIds.toList()
                            financeViewModel.deleteRecordsDetailed(ids) {
                                result ->
                                bulkDeleting = false
                                showBulkDeleteConfirm = false
                                // Blocked records stay selected so
                                // the user can see what remains.
                                selectedIds = result.failures
                                    .map { it.recordId }.toSet()
                                refreshKey++
                                when {
                                    result.failures.isNotEmpty() ->
                                        onMessage(
                                            context.getString(
                                                R.string
                                                    .records_delete_partial,
                                                result.deletedCount,
                                                result.failedCount,
                                                context.getString(
                                                    recordDeleteBlockMessageRes(
                                                        result.failures
                                                            .first().block
                                                    )
                                                )
                                            )
                                        )
                                    result.trashIds.isNotEmpty() ->
                                        onDeleted(result.trashIds)
                                    result.deletedCount > 0 ->
                                        onMessage(
                                            context.getString(
                                                R.string
                                                    .records_deleted_count,
                                                result.deletedCount
                                            )
                                        )
                                    else ->
                                        onMessage(actionFailedMessage)
                                }
                            }
                        }
                    },
                    enabled = !bulkDeleting,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (bulkDeleting) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                    }
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showBulkDeleteConfirm = false },
                    enabled = !bulkDeleting,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }

    if (showFilters) {
        var draftWallet by remember { mutableStateOf(walletFilter) }
        var draftCategory by remember { mutableStateOf(categoryFilter) }
        var draftContact by remember { mutableStateOf(contactFilter) }
        var draftLabel by remember { mutableStateOf(labelFilter) }
        var draftMin by remember { mutableStateOf(minText) }
        var draftMax by remember { mutableStateOf(maxText) }
        var draftErrorRes by remember { mutableStateOf<Int?>(null) }
        AppAlertDialog(
            onDismissRequest = { showFilters = false },
            modifier = Modifier.adaptiveDialogSize(),
            title = { Text(stringResource(R.string.filters)) },
            text = {
                // No own verticalScroll: AppAlertDialog already
                // scrolls its text area, and a nested scrollable
                // is measured with infinite height and crashes.
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.wallet),
                        style = MaterialTheme.typography.titleSmall
                    )
                    // Wrap, not horizontal scroll: every wallet /
                    // category chip stays visible together
                    // (next line when needed), nothing cut off
                    // at the dialog edge.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.all),
                            selected = draftWallet == null,
                            onClick = { draftWallet = null }
                        )
                        wallets.forEach { item ->
                            FilterChip(
                                label = item.wallet.name,
                                selected = draftWallet == item.wallet.id,
                                onClick = { draftWallet = item.wallet.id }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.category),
                        style = MaterialTheme.typography.titleSmall
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            label = stringResource(R.string.all),
                            selected = draftCategory == null,
                            onClick = { draftCategory = null }
                        )
                        parentCategories.forEach { category ->
                            FilterChip(
                                label = category.displayName(isBangla),
                                selected = draftCategory == category.id,
                                onClick = { draftCategory = category.id }
                            )
                        }
                    }
                    if (contacts.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.contact),
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                label = stringResource(R.string.all),
                                selected = draftContact == null,
                                onClick = { draftContact = null }
                            )
                            contacts.forEach { contact ->
                                FilterChip(
                                    label = contact.name,
                                    selected = draftContact == contact.id,
                                    onClick = { draftContact = contact.id }
                                )
                            }
                        }
                    }
                    if (labels.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.labels),
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                label = stringResource(R.string.all),
                                selected = draftLabel == null,
                                onClick = { draftLabel = null }
                            )
                            labels.forEach { label ->
                                FilterChip(
                                    label = label.name,
                                    selected = draftLabel == label.id,
                                    onClick = { draftLabel = label.id }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draftMin,
                            onValueChange = { draftMin = it; draftErrorRes = null },
                            label = { Text(stringResource(R.string.minimum)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draftMax,
                            onValueChange = { draftMax = it; draftErrorRes = null },
                            label = { Text(stringResource(R.string.maximum)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    draftErrorRes?.let { errorRes ->
                        Text(
                            text = stringResource(errorRes),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val minMinor = parseFilterMinor(draftMin)
                    val maxMinor = parseFilterMinor(draftMax)
                    when {
                        (draftMin.isNotBlank() && (minMinor == null || minMinor < 0L)) ||
                            (draftMax.isNotBlank() && (maxMinor == null || maxMinor < 0L)) ->
                            draftErrorRes = R.string.enter_valid_amount
                        minMinor != null && maxMinor != null && minMinor > maxMinor ->
                            draftErrorRes = R.string.min_max_invalid
                        else -> {
                            walletFilter = draftWallet
                            categoryFilter = draftCategory
                            contactFilter = draftContact
                            labelFilter = draftLabel
                            minText = draftMin
                            maxText = draftMax
                            showFilters = false
                        }
                    }
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.apply_filters)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    walletFilter = null
                    categoryFilter = null
                    contactFilter = null
                    labelFilter = null
                    minText = ""
                    maxText = ""
                    showFilters = false
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.clear_filters)) }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showCategoryPicker) {
        AppAlertDialog(
            onDismissRequest = { showCategoryPicker = false },
            modifier = Modifier.adaptiveDialogSize(),
            title = { Text(stringResource(R.string.change_category)) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = adaptiveListMaxHeight())
                ) {
                    itemsIndexed(parentCategories, key = { _, it -> it.id }, contentType = { _, _ -> "parentCategory" }) { index, category ->
                        Text(
                            text = category.displayName(isBangla) + " · " + category.type.lowercase()
                                .replaceFirstChar { it.uppercase() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    financeViewModel.changeRecordsCategory(
                                        selectedIds.toList(), category.id
                                    ) { ok ->
                                        if (ok) {
                                            selectedIds = emptySet()
                                            refreshKey++
                                            showCategoryPicker = false
                                            onCategoryChanged()
                                        } else {
                                            onMessage(actionFailedMessage)
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (index != parentCategories.lastIndex) {
                            HorizontalDivider(color = dividerColor())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showCategoryPicker = false },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showLabelPicker) {
        AppAlertDialog(
            onDismissRequest = { showLabelPicker = false },
            modifier = Modifier.adaptiveDialogSize(),
            title = { Text(stringResource(R.string.add_label)) },
            text = {
                if (labels.isEmpty()) {
                    Text(stringResource(R.string.no_labels_yet))
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = adaptiveListMaxHeight())
                    ) {
                        itemsIndexed(labels, key = { _, it -> it.id }, contentType = { _, _ -> "labels" }) { index, label ->
                            Text(
                                text = label.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.ListRowHeight)
                                    .clickable {
                                        financeViewModel.addLabelToRecords(
                                            selectedIds.toList(), label.id
                                        ) { ok ->
                                            if (ok) {
                                                selectedIds = emptySet()
                                                refreshKey++
                                                showLabelPicker = false
                                                onLabelAdded()
                                            } else {
                                                onMessage(actionFailedMessage)
                                            }
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (index != labels.lastIndex) {
                                HorizontalDivider(color = dividerColor())
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showLabelPicker = false },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (pickCustomStart) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = {
                pickCustomStart = false
                if (customStart == null) period = periodBeforeCustom
            },
            confirmButton = {
                TextButton(onClick = {
                    customStart = state.selectedDateMillis?.let { dayStartMillis(it) }
                    pickCustomStart = false
                    pickCustomEnd = true
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickCustomStart = false
                    if (customStart == null) period = periodBeforeCustom
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) { DatePicker(state = state) }
    }
    if (pickCustomEnd) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = {
                pickCustomEnd = false
                if (customEnd == null) period = periodBeforeCustom
            },
            confirmButton = {
                TextButton(onClick = {
                    val end = state.selectedDateMillis?.let {
                        dayStartMillis(it) + 24L * 60 * 60 * 1000 - 1
                    }
                    if (end != null && customStart != null && end < customStart!!) {
                        onMessage(dateRangeInvalidMessage)
                    } else {
                        customEnd = end
                        pickCustomEnd = false
                    }
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickCustomEnd = false
                    if (customEnd == null) period = periodBeforeCustom
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) { DatePicker(state = state) }
    }
}


/**
 * One equal cell of the History bulk action bar: tinted icon disc
 * over a centred label (max two lines, so long Bangla labels grow
 * the cell instead of clipping). Press-scale, no ripple.
 */
@Composable
private fun BulkAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .pressClickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = tint
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .widthIn(max = 240.dp)
            .heightIn(min = Sizes.ChipHeight)
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Text(
            text = label,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Decimal + Bangla-digit tolerant amount filter parse; null when blank/invalid. */
private fun parseFilterMinor(text: String): Long? =
    if (text.isBlank()) null
    else runCatching { Money.parse(text.trim()).minor }.getOrNull()
