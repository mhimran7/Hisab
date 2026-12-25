package com.hisabnest.app.ui.common

import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.WalletWithBalance
import kotlinx.coroutines.delay

/** Shared M4 building blocks in the Part 10 design language. */

@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    // Optional short status pill shown beside the title (instead of a
    // separate row under the header, so content gets the space back).
    titleBadge: String? = null,
    // Full explanation for accessibility when the badge is shortened.
    titleBadgeDescription: String? = null,
    actionIcon: @Composable (() -> Unit)? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Surface(
                modifier = Modifier.size(Sizes.IconButtonSize),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        // Title + badge share the space between back and action.
        // The title is measured at its natural one-line width first
        // (slightly smaller with a badge: 20sp instead of 22sp), and
        // the badge takes whatever is left, ellipsizing before the
        // title ever wraps. Without a badge the title fills as
        // before and keeps long titles ellipsized over two lines.
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = if (titleBadge != null) {
                    Modifier.widthIn(max = 152.dp)
                } else {
                    Modifier.weight(1f)
                },
                fontSize = if (titleBadge != null) 20.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = if (titleBadge != null) 1 else 2,
                softWrap = titleBadge == null,
                overflow = TextOverflow.Ellipsis
            )
            if (titleBadge != null) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 140.dp)
                        .then(
                            if (titleBadgeDescription != null) {
                                Modifier.semantics {
                                    contentDescription = titleBadgeDescription
                                }
                            } else {
                                Modifier
                            }
                        ),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                        .copy(alpha = 0.55f),
                    border = cardBorder()
                ) {
                    Text(
                        text = titleBadge,
                        modifier = Modifier.padding(
                            horizontal = 7.dp,
                            vertical = 3.dp
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (actionIcon != null) actionIcon()
    }
}

/** Parse a typed amount or calculator expression into minor units. */
fun parseAmountMinor(text: String, currency: String): Long? =
    runCatching { Money.parse(text.trim(), currency).minor }
        .getOrNull()
        ?.takeIf { it > 0 }

fun minorToInput(minor: Long, currency: String): String {
    if (minor <= 0L) return ""
    val money = Money(minor, currency)
    val major = money.toMajor().stripTrailingZeros()
    return major.toPlainString()
}

@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        isError = errorText != null,
        supportingText = errorText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

/** Whole-row switch (RowHeight min); switch itself is display-only. */
@Composable
fun SwitchRow(
    title: String,
    caption: String? = null,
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
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * Current time refreshed on ON_RESUME (and every [tickMillis] if given),
 * so due/relative labels do not go stale while the screen stays open.
 */
@Composable
fun rememberNowOnResume(tickMillis: Long? = null): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (tickMillis != null) {
        LaunchedEffect(tickMillis) {
            while (true) {
                delay(tickMillis)
                now = System.currentTimeMillis()
            }
        }
    }
    return now
}

/**
 * True once [dataReady] or after a short grace period. The shared
 * StateFlows start as emptyList, so an empty first frame cannot be
 * distinguished from "still loading"; this avoids empty/not-found flash.
 */
// Process-wide: the grace wait exists only for the first
// composition after launch, while the shared StateFlows may
// still hold their empty initial value. Once any screen has
// waited (or seen data), the flows are warm and their current
// value is real -- empty means empty. Before this, EVERY
// entry to an empty section (Regulars DPS/Bills, Goals, ...)
// showed a spinner for 450ms and then jumped to the empty
// state, on every tab switch (user video 2026-12-22).
private var loadedGraceEverDone = false

@Composable
fun rememberLoadedGrace(dataReady: Boolean): Boolean {
    var graceDone by remember { mutableStateOf(loadedGraceEverDone) }
    LaunchedEffect(Unit) {
        if (!loadedGraceEverDone) {
            delay(450)
            loadedGraceEverDone = true
            graceDone = true
        }
    }
    if (dataReady) loadedGraceEverDone = true
    return dataReady || graceDone
}

@Composable
fun LoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
fun PickerRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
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
fun WalletPickerDialog(
    wallets: List<WalletWithBalance>,
    hideBalance: Boolean,
    onDismiss: () -> Unit,
    onPick: (WalletWithBalance) -> Unit
) {
    PickerDialog(
        title = stringResource(R.string.choose_wallet),
        items = wallets,
        itemLabel = { item ->
            "${item.wallet.name} · ${Money(item.balanceMinor, item.wallet.currency).display(hideBalance)}"
        },
        onDismiss = onDismiss,
        onPick = onPick
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterChipRow(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    // Tab/filter rows (Regulars, Warranty) stay on one line and
    // scroll horizontally with the Stats edge fade instead of
    // wrapping the last chip onto a second line. Form selectors
    // keep the wrapping behaviour below so every choice stays
    // visible without scrolling.
    scrollable: Boolean = false,
    bleed: androidx.compose.ui.unit.Dp = 16.dp
) {
    if (scrollable) {
        Row(
            modifier = Modifier.horizontalScrollWithEdgeFade(bleed = bleed),
            horizontalArrangement =
                androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (key, label) ->
                FilterChipItem(
                    label = label,
                    selected = key == selectedKey,
                    modifier = Modifier,
                    fillWidth = false,
                    onClick = { onSelect(key) }
                )
            }
        }
        return
    }
    BoxWithConstraints {
        // Chips keep their full size (13sp, 12dp side padding).
        // When they cannot all fit at a readable width (~104dp
        // each) they wrap to the next line at natural size
        // instead of being squeezed or clipped at the edge,
        // so every option (e.g. "36 months") stays fully
        // visible. When they fit, the row is shared evenly.
        val wrap = if (maxWidth == androidx.compose.ui.unit.Dp.Infinity) {
            options.size > 3
        } else {
            maxWidth < (options.size * 104).dp
        }
        if (wrap) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (key, label) ->
                    FilterChipItem(
                        label = label,
                        selected = key == selectedKey,
                        modifier = Modifier,
                        fillWidth = false,
                        onClick = { onSelect(key) }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (key, label) ->
                    FilterChipItem(
                        label = label,
                        selected = key == selectedKey,
                        modifier = Modifier.weight(1f),
                        fillWidth = true,
                        onClick = { onSelect(key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    fillWidth: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = Sizes.ChipHeight)
            .clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = cardBorder()
    ) {
        Text(
            text = label,
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(vertical = 6.dp, horizontal = 12.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = if (fillWidth) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Compact sort control: one small button + dropdown, instead of a
 *  row of big wrapping chips. */
@Composable
fun SortMenuButton(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    prefixLabel: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }
        ?.second ?: ""
    Box {
        Surface(
            modifier = Modifier
                .heightIn(min = Sizes.ChipHeight)
                .clickable { expanded = true },
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            border = cardBorder()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = prefixLabel ?: stringResource(R.string.sort_by),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = (prefixLabel ?: stringResource(R.string.sort_by)) + ": " + selectedLabel,
                    modifier = Modifier.widthIn(max = 220.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp, max = 320.dp)
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    modifier = Modifier.heightIn(min = Sizes.ListRowHeight),
                    text = {
                        Text(
                            label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = if (key == selectedKey) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    }
                )
            }
        }
    }
}

@Composable
fun StatusChip(text: String, container: Color, content: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = cardBorder()
    ) {
        Text(
            text = text,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 170.dp)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 9.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ThinProgressBar(
    percent: Double,
    color: Color,
    modifier: Modifier = Modifier,
    heightDp: Int = 8
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val fraction = (percent / 100.0).coerceIn(0.0, 1.0).toFloat()
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(heightDp.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.ButtonHeight),
        contentPadding = Sizes.ButtonPadding
    ) {
        Text(
            text,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun relativeTimeText(
    millis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val diff = nowMillis - millis
    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L
    return when {
        minutes < 1 -> stringResource(R.string.time_just_now)
        minutes < 60 -> stringResource(R.string.time_minutes_ago, minutes.toInt())
        hours < 24 -> stringResource(R.string.time_hours_ago, hours.toInt())
        days == 1L -> stringResource(R.string.yesterday)
        days < 30 -> stringResource(R.string.time_days_ago, days.toInt())
        else -> formatDate(millis)
    }
}
