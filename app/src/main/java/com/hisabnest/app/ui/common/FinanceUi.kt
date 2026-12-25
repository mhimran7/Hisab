package com.hisabnest.app.ui.common

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.dividerColor
import com.hisabnest.app.ui.theme.glassTopHighlight

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SmokingRooms
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.ui.theme.HisabColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Bounded cache: rows parse the same stored hex on every
// recomposition / scroll re-entry, and Color.parseColor plus a
// runCatching allocation per row is avoidable main-thread work.
// Null marks an unparseable hex (fallback still applies per call).
private val parsedColorCache = object : LinkedHashMap<String, Color?>(
    64, 0.75f, true
) {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, Color?>
    ): Boolean = size > 64
}

fun parseColorHex(hex: String, fallback: Color = HisabColors.Primary): Color {
    synchronized(parsedColorCache) {
        if (parsedColorCache.containsKey(hex)) {
            return parsedColorCache[hex] ?: fallback
        }
    }
    val parsed = runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrNull()
    synchronized(parsedColorCache) { parsedColorCache[hex] = parsed }
    return parsed ?: fallback
}

val colorPalette = listOf(
    "#0F6B5B", "#0B4D55", "#4A6FA5", "#A34A5E", "#7A6BB5", "#C46A3B",
    "#B54708", "#067647", "#B85C83", "#4A8A9B", "#475467", "#1B1F2A"
)

val iconChoices = listOf(
    "wallet", "cash", "bank", "mfs", "card", "savings", "investment",
    "category", "restaurant", "car", "receipt", "home", "shopping", "health",
    "school", "movie", "family", "person", "gift", "flight", "loan",
    "subscriptions", "tax", "pets", "work", "business", "laptop", "chart", "wallet",
    "coffee", "fastfood", "bus", "rickshaw", "grocery", "bag", "hospital",
    "bolt", "phone", "handshake", "flag", "smoking"
)

fun iconForKey(key: String): ImageVector = when (key) {
    "restaurant" -> Icons.Filled.Restaurant
    "car" -> Icons.Filled.DirectionsCar
    "receipt" -> Icons.Filled.Receipt
    "home" -> Icons.Filled.Home
    "shopping" -> Icons.Filled.ShoppingCart
    "health" -> Icons.Filled.HealthAndSafety
    "school" -> Icons.Filled.School
    "movie" -> Icons.Filled.Movie
    "family" -> Icons.Filled.FamilyRestroom
    "person" -> Icons.Filled.Person
    "gift" -> Icons.Filled.CardGiftcard
    "flight" -> Icons.Filled.Flight
    "loan" -> Icons.Filled.AccountBalance
    "subscriptions" -> Icons.Filled.Subscriptions
    "tax" -> Icons.Filled.ReceiptLong
    "pets" -> Icons.Filled.Pets
    "work" -> Icons.Filled.Work
    "business" -> Icons.Filled.Business
    "laptop" -> Icons.Filled.Laptop
    "percent" -> Icons.Filled.Percent
    "chart" -> Icons.Filled.ShowChart
    "refund" -> Icons.Filled.CurrencyExchange
    "wallet" -> Icons.Filled.AccountBalanceWallet
    "cash" -> Icons.Filled.Payments
    "bank" -> Icons.Filled.AccountBalance
    "mfs" -> Icons.Filled.PhoneAndroid
    "phone" -> Icons.Filled.PhoneAndroid
    "coffee" -> Icons.Filled.Coffee
    "fastfood" -> Icons.Filled.Fastfood
    "bus" -> Icons.Filled.DirectionsBus
    "rickshaw" -> Icons.Filled.PedalBike
    "grocery" -> Icons.Filled.LocalGroceryStore
    "bag" -> Icons.Filled.ShoppingBag
    "hospital" -> Icons.Filled.LocalHospital
    "bolt" -> Icons.Filled.Bolt
    "handshake" -> Icons.Filled.Handshake
    "flag" -> Icons.Filled.Flag
    "smoking" -> Icons.Filled.SmokingRooms
    "card" -> Icons.Filled.CreditCard
    "savings" -> Icons.Filled.Savings
    "investment" -> Icons.Filled.TrendingUp
    else -> Icons.Filled.Category
}

fun walletIcon(key: String): ImageVector = iconForKey(key)

fun categoryIcon(key: String): ImageVector = iconForKey(key)

val WALLET_ICON_CHOICES = listOf(
    "wallet", "cash", "bank", "mfs", "card", "savings", "investment"
)

val CATEGORY_ICON_CHOICES = iconChoices

fun dayStartMillis(millis: Long): Long = startOfDay(millis)

@Composable
fun formatDayLabel(dayStart: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    val yesterday = today - 24L * 60 * 60 * 1000
    return when (dayStart) {
        today -> stringResource(R.string.today)
        yesterday -> stringResource(R.string.yesterday)
        else -> formatDate(dayStart)
    }
}

fun walletIconKey(type: String): String = when (type) {
    "CASH" -> "cash"
    "BANK" -> "bank"
    "MFS" -> "mfs"
    "CARD" -> "card"
    "SAVINGS" -> "savings"
    "INVESTMENT" -> "investment"
    else -> "wallet"
}

@Composable
fun isBanglaLocale(): Boolean {
    val configuration = LocalConfiguration.current
    val locale = if (configuration.locales.isEmpty) Locale.getDefault()
    else configuration.locales[0]
    return locale.language == "bn"
}

fun CategoryEntity.displayName(isBangla: Boolean): String =
    if (isBangla && !nameBn.isNullOrBlank()) nameBn else name

fun Money.display(hidden: Boolean = false): String {
    if (hidden) return "${info.symbol}••••"
    val whole = minor % pow10(info.minorUnits) == 0L
    return format(
        fractionDigits = if (whole) 0 else info.minorUnits,
        southAsianGrouping = currency == "BDT" || currency == "INR"
    )
}

private fun pow10(exp: Int): Long {
    var result = 1L
    repeat(exp) { result *= 10L }
    return result
}

// SimpleDateFormat construction (pattern compile + locale symbols)
// per row per recomposition was a steady scroll cost. Formatters
// are not thread-safe, so cache one per pattern+locale per thread.
private val dateFormatters =
    ThreadLocal.withInitial { mutableMapOf<String, SimpleDateFormat>() }

private fun dateFormatter(pattern: String): SimpleDateFormat {
    val locale = Locale.getDefault()
    val key = pattern + "|" + locale.toLanguageTag()
    // withInitial guarantees a map on every thread.
    return dateFormatters.get()!!.getOrPut(key) {
        SimpleDateFormat(pattern, locale)
    }
}

fun formatDateTime(millis: Long): String =
    dateFormatter("d MMM yyyy, h:mm a").format(Date(millis))

fun formatDate(millis: Long): String =
    dateFormatter("d MMM yyyy").format(Date(millis))

fun startOfDay(millis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = millis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

fun startOfMonth(millis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = startOfDay(millis)
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return cal.timeInMillis
}

fun endOfMonth(millis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = startOfMonth(millis)
    cal.add(Calendar.MONTH, 1)
    return cal.timeInMillis - 1
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = 170.dp)
                    .heightIn(min = Sizes.ButtonHeight)
                    .pressClickable(onClick = onAction)
                    .padding(start = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = action,
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// Shared by the card helpers below so recompositions do not
// allocate a fresh shape each time.
private val FinanceCardShape = RoundedCornerShape(18.dp)

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    cta: String? = null,
    onCta: () -> Unit = {}
) {
    Surface(
        // Capped + centred on tablet/landscape; full width on phone.
        modifier = Modifier
            .adaptiveContentWidth(560.dp)
            .glassTopHighlight(FinanceCardShape),
        shape = FinanceCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (cta != null) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onCta,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        cta,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecordRow(
    row: RecordListRow,
    hidden: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    // True when the row stands alone in a list (History, wallet
    // detail): it then gets its own card surface/border/shadow
    // instead of blending into the background. Grouped uses
    // (inside one card, with dividers) keep the plain row.
    asCard: Boolean = false
) {
    val isBangla = isBanglaLocale()
    val record = row.record
    val isLoanFlow = record.source == "LOAN" ||
        record.source == "LOAN_AI"
    val categoryLabel = when {
        row.splitCount > 0 -> stringResource(R.string.split) + " · " + row.splitCount
        // Loan principal / flow records say which way the money
        // moved, never a bare "Transfer" with no sign.
        isLoanFlow && record.flowDirection == "IN" ->
            stringResource(R.string.loan_in)
        isLoanFlow && record.flowDirection == "OUT" ->
            stringResource(R.string.loan_out)
        record.type == "TRANSFER" && record.flowDirection == "IN" ->
            stringResource(R.string.transfer_in)
        record.type == "TRANSFER" && record.flowDirection == "OUT" ->
            stringResource(R.string.transfer_out)
        record.type == "TRANSFER" -> stringResource(R.string.transfer)
        isBangla && !row.subCategoryNameBn.isNullOrBlank() -> row.subCategoryNameBn
        !row.subCategoryName.isNullOrBlank() -> row.subCategoryName
        isBangla && !row.categoryNameBn.isNullOrBlank() -> row.categoryNameBn
        else -> row.categoryName ?: stringResource(R.string.category)
    }
    val title = record.note.ifBlank {
        if (record.type == "TRANSFER" &&
            record.flowDirection == null
        ) {
            "${row.walletName} → ${row.toWalletName ?: ""}"
        } else categoryLabel
    }
    val amountColor = when {
        record.type == "INCOME" || record.flowDirection == "IN" ->
            HisabColors.Income
        record.type == "EXPENSE" || record.flowDirection == "OUT" ->
            HisabColors.Expense
        else -> HisabColors.Transfer
    }
    // A space after the sign keeps + / - readable at list size
    // in the History screenshot sense: "+ ৳5,000", never a bare
    // amount whose direction has to be guessed.
    val sign = when {
        record.type == "INCOME" || record.flowDirection == "IN" -> "+ "
        record.type == "EXPENSE" || record.flowDirection == "OUT" -> "− "
        else -> ""
    }
    // Keyword matching over category/note is the priciest part of a
    // row; do it once per row identity, not per recomposition.
    val iconStyle = remember(
        row.categoryName, row.subCategoryName, record.type,
        record.note, row.splitCount, record.flowDirection,
        record.source
    ) {
        recordIconStyle(
            categoryName = if (isLoanFlow) {
                "Loan"
            } else {
                row.categoryName
            },
            subCategoryName = row.subCategoryName,
            // Flow records get the in/out icon treatment, not
            // the neutral wallet-to-wallet swap icon.
            type = when (record.flowDirection) {
                "IN" -> "INCOME"
                "OUT" -> "EXPENSE"
                else -> record.type
            },
            note = record.note,
            splitCount = row.splitCount
        )
    }
    val currentOnClick = rememberUpdatedState(onClick)
    val currentOnLongClick = rememberUpdatedState(onLongClick)
    val stableOnClick = remember { { currentOnClick.value() } }
    val stableOnLongClick: () -> Unit = remember {
        { currentOnLongClick.value?.invoke(); Unit }
    }
    val rowContent: @Composable () -> Unit = {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.ListRowHeight)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .combinedClickable(
                onClick = stableOnClick,
                onLongClick = if (onLongClick != null) {
                    stableOnLongClick
                } else {
                    null
                }
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Category-aware icon + tint (CategoryIcons.kt): tea gets a
        // cup, rickshaw a pedal bike, salary payments, etc. Amount
        // colour still carries income/expense meaning on the right.
        TintedIconChip(style = iconStyle)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = (if (record.emiPlanId != null) {
                    stringResource(R.string.emi_badge) + " · "
                } else {
                    ""
                }) + "$categoryLabel · ${row.walletName} · ${formatDateTime(record.dateTime)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val amountText = sign + Money(record.amountMinor, record.currency).display(hidden)
        Text(
            text = amountText,
            modifier = Modifier.weight(0.7f),
            fontSize = when {
                amountText.length > 18 -> 11.sp
                amountText.length > 14 -> 12.sp
                else -> 14.sp
            },
            fontWeight = FontWeight.Bold,
            color = amountColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
    }
    if (asCard) {
        Surface(
            // No glassTopHighlight here: standalone record rows
            // scroll in long lists, so they keep the cheap solid
            // cardBorder edge only.
            modifier = Modifier.fillMaxWidth(),
            shape = FinanceCardShape,
            color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = cardBorder()
        ) { rowContent() }
    } else {
        rowContent()
    }
}

@Composable
fun <T> PickerDialog(
    title: String,
    items: List<T>,
    itemLabel: (T) -> String,
    onDismiss: () -> Unit,
    onPick: (T) -> Unit,
    searchable: Boolean = true
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, items) {
        if (query.isBlank()) items
        else items.filter { itemLabel(it).contains(query, ignoreCase = true) }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.adaptiveDialogSize(),
        title = {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column {
                if (searchable) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_results),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    CuedLazyColumn(modifier = Modifier.heightIn(max = adaptiveListMaxHeight()), showScrollbar = false) {
                        itemsIndexed(
                            filtered,
                            contentType = { _, _ -> "picker" }
                        ) { index, item ->
                            Text(
                                text = itemLabel(item),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.ListRowHeight)
                                    .clickable { onPick(item) }
                                    .padding(vertical = 13.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (index != filtered.lastIndex) {
                                HorizontalDivider(color = dividerColor())
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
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

@Composable
fun ColorPickerRow(selectedHex: String, onPick: (String) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.color),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        // Columns follow the available width (48dp touch targets
        // kept): fewer in a narrow dialog/split screen, up to 6
        // (two even rows) on a wide window.
        BoxWithConstraints {
        val columns = adaptiveColumns(
            availableWidth = maxWidth,
            minCellWidth = Sizes.IconButtonSize,
            spacing = 4.dp,
            minColumns = 3,
            maxColumns = 6
        )
        Column {
        colorPalette.chunked(columns).forEach { rowHexes ->
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowHexes.forEach { hex ->
                    ColorDot(hex, hex == selectedHex) { onPick(hex) }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun ColorDot(hex: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(Sizes.IconButtonSize)
            .clip(CircleShape)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(parseColorHex(hex)),
            contentAlignment = Alignment.Center
        ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        }
    }
}

@Composable
fun IconPickerRow(selectedKey: String, onPick: (String) -> Unit) {
    Column {
        Text(
            text = stringResource(R.string.icon),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        // Columns follow the available width (48dp touch targets
        // kept): fewer in a narrow dialog/split screen, more on a
        // wide window instead of a long fixed 5-per-row wall.
        BoxWithConstraints {
        val columns = adaptiveColumns(
            availableWidth = maxWidth,
            minCellWidth = Sizes.IconButtonSize,
            spacing = 6.dp,
            minColumns = 3,
            maxColumns = 8
        )
        Column {
        iconChoices.chunked(columns).forEach { rowKeys ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowKeys.forEach { key ->
                    Box(
                        modifier = Modifier
                            .size(Sizes.IconButtonSize)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (key == selectedKey) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { onPick(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForKey(key),
                            contentDescription = key,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        }
        }
    }
}
