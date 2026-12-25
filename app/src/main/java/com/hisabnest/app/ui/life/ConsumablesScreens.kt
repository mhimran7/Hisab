package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import androidx.compose.foundation.layout.wrapContentHeight

import androidx.compose.foundation.layout.fillMaxWidth

import com.hisabnest.app.ui.common.scrollCue

import com.hisabnest.app.ui.common.CuedLazyColumn
import com.hisabnest.app.ui.common.adaptiveListMaxHeight

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmokingRooms
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.ConsumableItemEntity
import com.hisabnest.app.data.local.ConsumableLogEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.repo.ConsumableLogError
import com.hisabnest.app.data.repo.LifeRepository
import com.hisabnest.app.domain.ConsumableMath
import com.hisabnest.app.domain.ScaledDecimal
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.ThinProgressBar
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.common.AppAlertDialog

fun ConsumableItemEntity.displayName(isBangla: Boolean): String =
    if (isBangla && !nameBn.isNullOrBlank()) nameBn else name

fun consumableIcon(item: ConsumableItemEntity): ImageVector = when (item.key) {
    "PETROL", "OCTANE" -> Icons.Filled.LocalGasStation
    "CIGARETTE" -> Icons.Filled.SmokingRooms
    else -> Icons.Filled.Coffee
}

fun formatQuantityMilli(quantityMilli: Long): String =
    ScaledDecimal.format(quantityMilli, ScaledDecimal.MILLI_DIGITS)

/**
 * Consumables (kit 5.12): quick tiles, limits, stats and the
 * optional cigarette-free card. Tap logs one unit; long-press sets
 * a quantity. Every log is a real expense record.
 */
@Composable
fun ConsumablesScreen(
    settings: AppSettings,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val items by lifeViewModel.consumableItems.collectAsStateWithLifecycle()
    val logs by lifeViewModel.consumableLogs.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    val now = remember { System.currentTimeMillis() }
    val dayStart = LifeRepository.startOfDay(now)
    val monthStart = LifeRepository.startOfMonth(now)
    var quantityTarget by remember {
        mutableStateOf<ConsumableItemEntity?>(null)
    }
    val undoneMessage = stringResource(R.string.consumables_undone)
    val nothingUndoMessage =
        stringResource(R.string.consumables_nothing_to_undo)
    val log = rememberConsumableLogHandler(lifeViewModel, onMessage)

    val enabledItems = remember(items) {
        items.filter { it.enabled }
    }
    // Per-item aggregates in one pass over the logs instead of
    // refiltering all logs for every item row. Values are
    // [todayQty, monthQty, monthTotal, monthLogCount].
    val logAggregates = remember(logs, dayStart, monthStart) {
        val byItem = HashMap<String, LongArray>()
        var spentToday = 0L
        var spentMonth = 0L
        for (log in logs) {
            if (log.dateTime >= monthStart) {
                spentMonth += log.totalMinor
                val aggregate = byItem.getOrPut(log.itemId) {
                    LongArray(4)
                }
                aggregate[1] += log.quantityMilli
                aggregate[2] += log.totalMinor
                aggregate[3] += 1L
                if (log.dateTime >= dayStart) {
                    aggregate[0] += log.quantityMilli
                }
            }
            if (log.dateTime >= dayStart) {
                spentToday += log.totalMinor
            }
        }
        Triple(byItem, spentToday, spentMonth)
    }
    val aggregatesByItem = logAggregates.first
    val spentToday = logAggregates.second
    val spentMonth = logAggregates.third
    val dayTotals = remember(logs, dayStart) {
        val totals = LongArray(7)
        for (log in logs) {
            // Same [start, start + 1 day) windows as before:
            // offset 0 = today, -1 = yesterday, ... -6.
            val offset = Math.floorDiv(
                log.dateTime - dayStart, LifeRepository.DAY_MILLIS
            ).toInt()
            if (offset in -6..0) {
                totals[6 + offset] += log.totalMinor
            }
        }
        (6 downTo 0).map { daysAgo ->
            (dayStart - daysAgo * LifeRepository.DAY_MILLIS) to
                totals[6 - daysAgo]
        }
    }
    val currency = items.firstOrNull()?.currency ?: settings.mainCurrency

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            top = 20.dp, bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.consumables_title),
                onBack = onBack,
                actionIcon = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        IconButton(onClick = onSettings, modifier = Modifier.size(Sizes.IconButtonSize)) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(
                                    R.string.consumables_settings
                                ),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        }
        item {
            Text(
                text = stringResource(R.string.consumables_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (enabledItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Coffee,
                    title = stringResource(
                        R.string.consumables_empty_title
                    ),
                    message = stringResource(
                        R.string.consumables_empty_message
                    ),
                    cta = stringResource(R.string.consumables_settings),
                    onCta = onSettings
                )
            }
        } else {
            item {
                ConsumableTileGrid(
                    items = enabledItems,
                    logs = logs,
                    hideBalance = hideBalance,
                    onTap = { log(it, 1000L) },
                    onLongPress = { quantityTarget = it }
                )
            }
        }
        item {
            LifeCard {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.consumables_spent_today
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Money(spentToday, currency)
                                .display(hideBalance),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.consumables_spent_month
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Money(spentMonth, currency)
                                .display(hideBalance),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        lifeViewModel.undoLastConsumableLog { ok ->
                            onMessage(
                                if (ok) undoneMessage
                                else nothingUndoMessage
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.consumables_undo_last))
                }
            }
        }
        if (settings.showWellnessCard) {
            val cigarette = items.firstOrNull { it.key == "CIGARETTE" }
            if (cigarette != null) {
                item {
                    val lastLog = logs
                        .filter { it.itemId == cigarette.id }
                        .maxByOrNull { it.dateTime }
                    val streak = ConsumableMath.daysSinceLast(
                        lastLog?.let {
                            LifeRepository.epochDay(it.dateTime)
                        },
                        LifeRepository.epochDay(now)
                    )
                    LifeCard {
                        Text(
                            text = stringResource(
                                R.string.consumables_wellness
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                streak == null -> stringResource(
                                    R.string.consumables_streak_none
                                )
                                streak == 0L -> stringResource(
                                    R.string.consumables_streak_today
                                )
                                else -> stringResource(
                                    R.string.consumables_streak_days,
                                    streak.toInt()
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = stringResource(R.string.consumables_stats)
            )
        }
        if (logs.isEmpty()) {
            item {
                LifeCard {
                    Text(
                        text = stringResource(R.string.consumables_no_logs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(items, key = { it.id }, contentType = { "items" }) { item ->
                val aggregate = aggregatesByItem[item.id]
                if (aggregate != null && aggregate[3] > 0L) {
                    LifeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = consumableIcon(item),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName(bangla),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.consumables_today
                                    ) + " " + formatQuantityMilli(
                                        aggregate[0]
                                    ) + " · " + stringResource(
                                        R.string.consumables_this_month
                                    ) + " " + formatQuantityMilli(
                                        aggregate[1]
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = Money(
                                    aggregate[2],
                                    item.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val dailyUsed = aggregate[0]
                        val dailyPercent = ConsumableMath.limitPercent(
                            dailyUsed, item.dailyLimitMilli
                        )
                        if (dailyPercent != null &&
                            item.dailyLimitMilli != null
                        ) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.consumables_daily_limit_of,
                                    formatQuantityMilli(dailyUsed),
                                    formatQuantityMilli(
                                        item.dailyLimitMilli
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ConsumableMath.isOverLimit(
                                        dailyUsed, item.dailyLimitMilli
                                    )
                                ) {
                                    HisabColors.Expense
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            ThinProgressBar(
                                percent = dailyPercent,
                                color = if (ConsumableMath.isOverLimit(
                                        dailyUsed, item.dailyLimitMilli
                                    )
                                ) {
                                    HisabColors.Expense
                                } else if (ConsumableMath.isNearLimit(
                                        dailyUsed, item.dailyLimitMilli
                                    )
                                ) {
                                    HisabColors.Warning
                                } else {
                                    HisabColors.Primary
                                }
                            )
                        }
                        val monthlyUsed = aggregate[1]
                        val monthlyPercent = ConsumableMath.limitPercent(
                            monthlyUsed, item.monthlyLimitMilli
                        )
                        if (monthlyPercent != null &&
                            item.monthlyLimitMilli != null
                        ) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.consumables_monthly_limit_of,
                                    formatQuantityMilli(monthlyUsed),
                                    formatQuantityMilli(
                                        item.monthlyLimitMilli
                                    )
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ConsumableMath.isOverLimit(
                                        monthlyUsed,
                                        item.monthlyLimitMilli
                                    )
                                ) {
                                    HisabColors.Expense
                                } else {
                                    MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            ThinProgressBar(
                                percent = monthlyPercent,
                                color = if (ConsumableMath.isOverLimit(
                                        monthlyUsed,
                                        item.monthlyLimitMilli
                                    )
                                ) {
                                    HisabColors.Expense
                                } else if (ConsumableMath.isNearLimit(
                                        monthlyUsed,
                                        item.monthlyLimitMilli
                                    )
                                ) {
                                    HisabColors.Warning
                                } else {
                                    HisabColors.Primary
                                }
                            )
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.consumables_per_day)
                )
            }
            item {
                val maxTotal = dayTotals.maxOf { it.second }
                    .coerceAtLeast(1L)
                LifeCard {
                    dayTotals.forEach { (start, total) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 3.dp)
                        ) {
                            Text(
                                text = com.hisabnest.app.ui.common
                                    .formatDate(start),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            )
                            Text(
                                text = Money(total, currency)
                                    .display(hideBalance),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        ThinProgressBar(
                            percent = total.toDouble() /
                                maxTotal.toDouble() * 100.0,
                            color = HisabColors.Primary,
                            heightDp = 6
                        )
                    }
                }
            }
        }
    }

    quantityTarget?.let { item ->
        ConsumableQuantityDialog(
            item = item,
            onDismiss = { quantityTarget = null },
            onConfirm = { quantity ->
                quantityTarget = null
                log(item, quantity)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConsumableTileGrid(
    items: List<ConsumableItemEntity>,
    logs: List<ConsumableLogEntity>,
    hideBalance: Boolean,
    onTap: (ConsumableItemEntity) -> Unit,
    onLongPress: (ConsumableItemEntity) -> Unit
) {
    val bangla = isBanglaLocale()
    val dayStart = remember {
        LifeRepository.startOfDay(System.currentTimeMillis())
    }
    // Tiles: fewer across on small phones, more on tablet/landscape.
    val tileColumns = when {
        LocalConfiguration.current.screenWidthDp >= 960 -> 6
        LocalConfiguration.current.screenWidthDp >= 600 -> 4
        LocalConfiguration.current.screenWidthDp < 360 -> 2
        else -> 3
    }
    val todayQuantityByItem = remember(logs, dayStart) {
        val byItem = HashMap<String, Long>()
        for (log in logs) {
            if (log.dateTime >= dayStart) {
                byItem[log.itemId] =
                    (byItem[log.itemId] ?: 0L) + log.quantityMilli
            }
        }
        byItem
    }
    val tileRows = remember(items, tileColumns) {
        items.chunked(tileColumns)
    }
    // Every tile reserves the Today line (and the limit bar when any
    // item has a daily limit), so logging an item never makes its box
    // taller than the others. Medium fixed height: readable icon,
    // name and price without the tile feeling big or cramped.
    val reserveLimitBar = remember(items) {
        items.any { (it.dailyLimitMilli ?: 0L) > 0L }
    }
    val tileMinHeight = if (reserveLimitBar) 118.dp else 106.dp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tileRows.forEach { rowItems ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    val todayQuantity =
                        todayQuantityByItem[item.id] ?: 0L
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = tileMinHeight)
                            .combinedClickable(
                                onClick = { onTap(item) },
                                onLongClick = { onLongPress(item) }
                            ),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = consumableIcon(item),
                                contentDescription = item.displayName(bangla),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.displayName(bangla),
                                style = MaterialTheme.typography.titleSmall,
                                fontSize = 15.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.unitPriceMinor > 0L) {
                                    Money(item.unitPriceMinor, item.currency)
                                        .display(hideBalance)
                                } else {
                                    stringResource(
                                        R.string.consumables_price
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            // Reserved line: blank until something is
                            // logged today, so all tiles stay equal.
                            Text(
                                text = if (todayQuantity > 0L) {
                                    stringResource(
                                        R.string.consumables_today
                                    ) + " " + formatQuantityMilli(
                                        todayQuantity
                                    )
                                } else {
                                    " "
                                },
                                style = MaterialTheme.typography
                                    .labelMedium,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (reserveLimitBar) {
                                Spacer(Modifier.height(6.dp))
                                val percent = ConsumableMath.limitPercent(
                                    todayQuantity, item.dailyLimitMilli
                                )
                                if (percent != null) {
                                    ThinProgressBar(
                                        percent = percent,
                                        color = if (ConsumableMath.isOverLimit(
                                                todayQuantity,
                                                item.dailyLimitMilli
                                            )
                                        ) {
                                            HisabColors.Expense
                                        } else {
                                            HisabColors.Primary
                                        },
                                        heightDp = 6
                                    )
                                } else {
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
                repeat(tileColumns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Consumable settings (kit 5.12): rates, limits, shop, mapping. */
@Composable
fun ConsumableSettingsScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val items by lifeViewModel.consumableItems.collectAsStateWithLifecycle()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    var editing by remember { mutableStateOf<ConsumableItemEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleteTarget by remember {
        mutableStateOf<ConsumableItemEntity?>(null)
    }
    val savedMessage = stringResource(R.string.consumables_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            top = 20.dp, bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.consumables_settings),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.consumables_add_item
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        item {
            LifeCard {
                LifeSwitchRow(
                    title = stringResource(
                        R.string.consumables_batch_daily
                    ),
                    description = stringResource(
                        R.string.consumables_batch_daily_desc
                    ),
                    checked = settings.consumableBatchDaily,
                    onCheckedChange = {
                        mainViewModel.setConsumableBatchDaily(it)
                    }
                )
                Spacer(Modifier.height(12.dp))
                LifeSwitchRow(
                    title = stringResource(R.string.consumables_wellness),
                    description = stringResource(
                        R.string.consumables_wellness_desc
                    ),
                    checked = settings.showWellnessCard,
                    onCheckedChange = {
                        mainViewModel.setShowWellnessCard(it)
                    }
                )
            }
        }
        items(items, key = { it.id }, contentType = { "items" }) { item ->
            LifeCard(onClick = { editing = item }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = consumableIcon(item),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = item.displayName(bangla),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Money(item.unitPriceMinor, item.currency)
                                .display(settings.hideBalance) + " · " + stringResource(
                                when (item.unit) {
                                    "CUP" -> R.string.consumables_unit_cup
                                    "LITER" ->
                                        R.string.consumables_unit_liter
                                    else -> R.string.consumables_unit_pcs
                                }
                            ) + if (item.enabled) {
                                ""
                            } else {
                                " · " + stringResource(R.string.paused)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { deleteTarget = item }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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

    val editorItem = editing ?: if (adding) {
        ConsumableItemEntity(
            id = "", key = "CUSTOM", name = "", unit = "PCS",
            currency = settings.mainCurrency,
            createdAt = 0, updatedAt = 0
        )
    } else {
        null
    }
    if (editorItem != null) {
        ConsumableItemEditorDialog(
            item = editorItem,
            wallets = wallets,
            categories = categories,
            onDismiss = {
                editing = null
                adding = false
            },
            onSave = { toSave, done ->
                lifeViewModel.saveConsumableItem(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editing = null
                    adding = false
                    }
                }
            }
        )
    }
    deleteTarget?.let { item ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.consumables_delete_item),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deleteConsumableItem(item) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
}

@Composable
private fun ConsumableItemEditorDialog(
    item: ConsumableItemEntity,
    wallets: List<com.hisabnest.app.data.local.WalletWithBalance>,
    categories: List<com.hisabnest.app.data.local.CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (ConsumableItemEntity, (Boolean) -> Unit) -> Unit
) {
    val bangla = isBanglaLocale()
    var name by remember(item.id) { mutableStateOf(item.name) }
    var nameBn by remember(item.id) { mutableStateOf(item.nameBn ?: "") }
    var unit by remember(item.id) { mutableStateOf(item.unit) }
    var priceText by remember(item.id) {
        mutableStateOf(minorToInput(item.unitPriceMinor, item.currency))
    }
    var dailyLimitText by remember(item.id) {
        mutableStateOf(
            item.dailyLimitMilli?.let { formatQuantityMilli(it) } ?: ""
        )
    }
    var monthlyLimitText by remember(item.id) {
        mutableStateOf(
            item.monthlyLimitMilli?.let { formatQuantityMilli(it) } ?: ""
        )
    }
    var shopName by remember(item.id) { mutableStateOf(item.shopName) }
    var enabled by remember(item.id) { mutableStateOf(item.enabled) }
    var walletId by remember(item.id) { mutableStateOf(item.walletId) }
    var categoryId by remember(item.id) { mutableStateOf(item.categoryId) }
    var showWallets by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)
    val isFuel = item.key == "PETROL" || item.key == "OCTANE" ||
        unit == "LITER"

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (item.id.isBlank()) {
                        R.string.consumables_add_item
                    } else {
                        R.string.consumables_edit_item
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            LazyColumn(
                state = editorListState,
                modifier = Modifier
                    .heightIn(max = adaptiveListMaxHeight())
                    .scrollCue(editorListState, showScrollbar = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error != null) {
                    item { LifeErrorText(error) }
                }
                item {
                    LifeTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(
                            R.string.consumables_item_name
                        )
                    )
                }
                item {
                    LifeTextField(
                        value = nameBn,
                        onValueChange = { nameBn = it },
                        label = stringResource(
                            R.string.consumables_item_name_bn
                        )
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.consumables_unit),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "CUP" to R.string.consumables_unit_cup,
                            "PCS" to R.string.consumables_unit_pcs,
                            "LITER" to R.string.consumables_unit_liter
                        ).forEach { (key, labelRes) ->
                            val selected = unit == key
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                onClick = { unit = key },
        border = cardBorder()
    ) {
                                Text(
                                    text = stringResource(labelRes),
                                    textAlign = androidx.compose.ui.text
                                        .style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Sizes.ButtonHeight)
                                        .wrapContentHeight(
                                            androidx.compose.ui.Alignment
                                                .CenterVertically
                                        )
                                        .padding(
                                            vertical = 12.dp,
                                            horizontal = 4.dp
                                        ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                }
                item {
                    LifeTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = stringResource(
                            if (isFuel) {
                                R.string.consumables_pump_rate
                            } else {
                                R.string.consumables_price
                            }
                        ) + " (" + item.currency + ")",
                        decimal = true
                    )
                }
                item {
                    LifeTextField(
                        value = dailyLimitText,
                        onValueChange = { dailyLimitText = it },
                        label = stringResource(
                            R.string.consumables_daily_limit
                        ),
                        decimal = true
                    )
                }
                item {
                    LifeTextField(
                        value = monthlyLimitText,
                        onValueChange = { monthlyLimitText = it },
                        label = stringResource(
                            R.string.consumables_monthly_limit
                        ),
                        decimal = true
                    )
                }
                item {
                    LifeTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = stringResource(
                            R.string.consumables_shop_name
                        )
                    )
                }
                item {
                    LifePickerRow(
                        label = stringResource(R.string.consumables_wallet),
                        value = wallets.firstOrNull {
                            it.wallet.id == walletId
                        }?.wallet?.name ?: stringResource(
                            R.string.consumables_default_wallet
                        ),
                        onClick = { showWallets = true }
                    )
                }
                item {
                    LifePickerRow(
                        label = stringResource(
                            R.string.consumables_category
                        ),
                        value = categories.firstOrNull {
                            it.id == categoryId
                        }?.displayName(bangla) ?: stringResource(
                            R.string.consumables_default_category
                        ),
                        onClick = { showCategories = true }
                    )
                }
                item {
                    LifeSwitchRow(
                        title = stringResource(
                            R.string.consumables_enabled
                        ),
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val price = if (priceText.isBlank()) {
                        0L
                    } else {
                        parseAmountMinor(priceText, item.currency)
                    }
                    val dailyLimit = if (dailyLimitText.isBlank()) {
                        null
                    } else {
                        ScaledDecimal.parse(
                            dailyLimitText, ScaledDecimal.MILLI_DIGITS
                        )
                    }
                    val monthlyLimit = if (monthlyLimitText.isBlank()) {
                        null
                    } else {
                        ScaledDecimal.parse(
                            monthlyLimitText, ScaledDecimal.MILLI_DIGITS
                        )
                    }
                    when {
                        name.isBlank() -> error = nameRequired
                        price == null -> error = invalidNumber
                        dailyLimitText.isNotBlank() &&
                            (dailyLimit == null || dailyLimit <= 0L) ->
                            error = invalidNumber
                        monthlyLimitText.isNotBlank() &&
                            (monthlyLimit == null || monthlyLimit <= 0L) ->
                            error = invalidNumber
                        else -> { saving = true; error = null; onSave(
                            item.copy(
                                name = name.trim(),
                                nameBn = nameBn.trim().ifBlank { null },
                                unit = unit,
                                unitPriceMinor = price,
                                dailyLimitMilli = dailyLimit,
                                monthlyLimitMilli = monthlyLimit,
                                shopName = shopName.trim(),
                                enabled = enabled,
                                walletId = walletId,
                                categoryId = categoryId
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
    if (showWallets) {
        WalletPickerDialog(
            wallets = wallets,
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

/** Long-press quantity entry shared by Home and consumables. */
@Composable
fun ConsumableQuantityDialog(
    item: ConsumableItemEntity,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val bangla = isBanglaLocale()
    var quantityText by remember(item.id) { mutableStateOf("1") }
    var quantityError by remember(item.id) {
        mutableStateOf<String?>(null)
    }
    val invalidNumber = stringResource(R.string.invalid_number)
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.displayName(bangla), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                LifeTextField(
                    value = quantityText,
                    onValueChange = {
                        quantityText = it
                        quantityError = null
                    },
                    label = stringResource(R.string.consumables_quantity),
                    decimal = true
                )
                LifeErrorText(quantityError)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val quantity = ScaledDecimal.parse(
                        quantityText, ScaledDecimal.MILLI_DIGITS
                    )
                    if (quantity != null && quantity > 0L) {
                        onConfirm(quantity)
                    } else {
                        quantityError = invalidNumber
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.consumables_log), maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** Shared quick-log handler for Home tiles and the consumables screen. */
@Composable
fun rememberConsumableLogHandler(
    lifeViewModel: LifeViewModel,
    onMessage: (String) -> Unit
): (ConsumableItemEntity, Long) -> Unit {
    val bangla = isBanglaLocale()
    val loggedMessage = stringResource(R.string.consumables_logged, "%s")
    val needsPriceMessage =
        stringResource(R.string.consumables_needs_price, "%s")
    val noWalletMessage = stringResource(R.string.consumables_no_wallet)
    val failedMessage = stringResource(R.string.action_failed)
    val overDailyMessage =
        stringResource(R.string.consumables_over_daily, "%s")
    val overMonthlyMessage =
        stringResource(R.string.consumables_over_monthly, "%s")
    return { item, quantityMilli ->
        lifeViewModel.logConsumable(item.id, quantityMilli) { result ->
            val name = item.displayName(bangla)
            when (result.error) {
                ConsumableLogError.NEEDS_PRICE ->
                    onMessage(needsPriceMessage.format(name))
                ConsumableLogError.NO_WALLET -> onMessage(noWalletMessage)
                ConsumableLogError.ITEM_MISSING -> onMessage(failedMessage)
                null -> onMessage(
                    when {
                        result.overDailyLimit ->
                            overDailyMessage.format(name)
                        result.overMonthlyLimit ->
                            overMonthlyMessage.format(name)
                        else -> loggedMessage.format(name)
                    }
                )
            }
        }
    }
}
