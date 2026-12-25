package com.hisabnest.app.ui.wallets

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Currencies
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.repo.WalletDeleteMode
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.cards.CardSummaryRows
import com.hisabnest.app.ui.cards.rememberCardSummary
import com.hisabnest.app.ui.common.DebtCard
import com.hisabnest.app.ui.common.SummaryRow
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.IconPickerRow
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.walletCardColor
import com.hisabnest.app.ui.common.walletIconStyle
import com.hisabnest.app.ui.common.walletIconKey
import com.hisabnest.app.ui.common.AppAlertDialog

private val WALLET_TYPES = listOf(
    "CASH" to R.string.wallet_cash,
    "MFS" to R.string.wallet_mobile,
    "BANK" to R.string.wallet_bank,
    "CARD" to R.string.wallet_card,
    "SAVINGS" to R.string.wallet_savings,
    "INVESTMENT" to R.string.wallet_investment,
    "OTHER" to R.string.wallet_other
)

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val headerColors = MaterialTheme.colorScheme
        val backGradient = remember(headerColors) {
            Brush.linearGradient(
                listOf(
                    lerp(
                        headerColors.primaryContainer,
                        headerColors.surface, 0.35f
                    ),
                    headerColors.surface
                )
            )
        }
        Surface(
            modifier = Modifier.size(Sizes.IconButtonSize),
            shape = RoundedCornerShape(14.dp),
            color = headerColors.surface,
        border = cardBorder()
    ) {
            Box(
                Modifier
                    .size(Sizes.IconButtonSize)
                    .background(backGradient),
                contentAlignment = Alignment.Center
            ) {
            IconButton(onClick = onBack, modifier = Modifier.size(Sizes.IconButtonSize)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = headerColors.primary
                )
            }
            }
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        action()
    }
}

@Composable
fun WalletsScreen(
    financeViewModel: FinanceViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAddWallet: () -> Unit,
    onWalletClick: (String) -> Unit,
    onEditWallet: (String) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val walletsLoaded by financeViewModel.walletsLoaded
        .collectAsStateWithLifecycle()
    val visible = remember(wallets) {
        wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    }
    val hidden = remember(wallets) {
        wallets.filter { it.wallet.hidden && !it.wallet.archived }
    }
    val currentOnWalletClick = rememberUpdatedState(onWalletClick)
    val currentOnEditWallet = rememberUpdatedState(onEditWallet)
    val currentVisible = rememberUpdatedState(visible)
    val rowOnClick = remember {
        { item: WalletWithBalance ->
            currentOnWalletClick.value(item.wallet.id)
        }
    }
    val rowOnEdit = remember {
        { item: WalletWithBalance ->
            currentOnEditWallet.value(item.wallet.id)
        }
    }
    val rowOnHideToggle = remember(financeViewModel) {
        { item: WalletWithBalance ->
            financeViewModel.setWalletHidden(
                item.wallet, !item.wallet.hidden
            )
        }
    }
    val rowOnMove = remember(financeViewModel) {
        { item: WalletWithBalance, direction: Int ->
            val current = currentVisible.value
            val ids = current.map { it.wallet.id }.toMutableList()
            val index = ids.indexOf(item.wallet.id)
            val target = index + direction
            if (target in ids.indices) {
                val moved = ids.removeAt(index)
                ids.add(target, moved)
                financeViewModel.reorderWallets(ids)
            }
        }
    }

    CuedLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item(key = "wallets_header", contentType = "wallets_header") {
            Spacer(Modifier.height(16.dp))
            ScreenHeader(
                title = stringResource(R.string.wallets),
                onBack = onBack
            ) {
                Button(onClick = onAddWallet, shape = RoundedCornerShape(14.dp), modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.add_wallet),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (wallets.isEmpty() && !walletsLoaded) {
            item(key = "wallets_loading", contentType = "wallets_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
        }
        if (wallets.isEmpty() && walletsLoaded) {
            item(key = "wallets_empty", contentType = "wallets_empty") {
                EmptyStateCard(
                    icon = Icons.Filled.Add,
                    title = stringResource(R.string.no_wallets_title),
                    message = stringResource(R.string.no_wallets_message),
                    cta = stringResource(R.string.add_wallet),
                    onCta = onAddWallet
                )
            }
        }
        itemsIndexed(
            visible,
            key = { _, it -> it.wallet.id },
            contentType = { _, _ -> "visible" }
        ) { index, item ->
            WalletManageRow(
                item = item,
                hideBalance = hideBalance,
                canMoveUp = index > 0,
                canMoveDown = index < visible.lastIndex,
                onClick = rowOnClick,
                onEdit = rowOnEdit,
                onHideToggle = rowOnHideToggle,
                onMove = rowOnMove
            )
        }
        if (hidden.isNotEmpty()) {
            item(key = "wallets_hidden_header", contentType = "wallets_hidden_header") {
                Spacer(Modifier.height(8.dp))
                SectionHeader(stringResource(R.string.hidden_wallets))
            }
            items(hidden, key = { it.wallet.id }, contentType = { "hidden" }) { item ->
                WalletManageRow(
                    item = item,
                    hideBalance = hideBalance,
                    canMoveUp = false,
                    canMoveDown = false,
                    onClick = rowOnClick,
                    onEdit = rowOnEdit,
                    onHideToggle = rowOnHideToggle,
                    onMove = rowOnMove
                )
            }
        }
        item(key = "wallets_footer", contentType = "wallets_footer") {
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WalletManageRow(
    item: WalletWithBalance,
    hideBalance: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: (WalletWithBalance) -> Unit,
    onEdit: (WalletWithBalance) -> Unit,
    onHideToggle: (WalletWithBalance) -> Unit,
    onMove: (WalletWithBalance, Int) -> Unit
) {
    val wallet = item.wallet
    val rowColors = MaterialTheme.colorScheme
    val rowDark = HisabColors.dark
    // The wallet's own family shade (Cash emerald, bKash rose,
    // Nagad orange, Rocket violet, Bank blue, Savings teal,
    // Credit indigo; user-picked colour honoured) as a soft
    // glass wash over the card, a richer gradient on the icon
    // tile, and a tinted edge. All remembered per wallet so
    // scrolling rows do not recompute colours or reformat money.
    val accent = remember(wallet.name, wallet.type, wallet.colorHex) {
        walletCardColor(wallet.name, wallet.type, wallet.colorHex)
    }
    val cardWash = remember(accent, rowColors, rowDark) {
        Brush.linearGradient(
            listOf(
                lerp(accent, rowColors.surface, if (rowDark) 0.82f else 0.92f),
                rowColors.surface
            )
        )
    }
    val tileGradient = remember(accent) {
        Brush.linearGradient(
            listOf(
                lerp(accent, Color.White, 0.22f),
                lerp(accent, Color.Black, 0.18f)
            )
        )
    }
    val rowBorder = remember(accent) {
        BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    }
    val rowIcon = remember(wallet.name, wallet.type, wallet.icon) {
        walletIconStyle(wallet.name, wallet.type, wallet.icon).icon
    }
    val balanceText = remember(
        item.balanceMinor, wallet.currency, hideBalance
    ) {
        Money(item.balanceMinor, wallet.currency).display(hideBalance)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .pressClickable { onClick(item) },
        shape = RoundedCornerShape(18.dp),
        color = rowColors.surface,
        border = rowBorder
    ) {
        Column(
            Modifier
                .background(cardWash)
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tileGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = null,
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = balanceText +
                        " · " + wallet.currency +
                        if (!wallet.includeInTotal) {
                            " · " + stringResource(R.string.excluded_from_total)
                        } else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { onEdit(item) }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.edit)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canMoveUp) {
                IconButton(
                    onClick = { onMove(item, -1) },
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = stringResource(R.string.move_up)
                    )
                }
            }
            if (canMoveDown) {
                IconButton(
                    onClick = { onMove(item, 1) },
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDownward,
                        contentDescription = stringResource(R.string.move_down)
                    )
                }
            }
            IconButton(
                onClick = { onHideToggle(item) },
                modifier = Modifier.size(Sizes.IconButtonSize)
            ) {
                Icon(
                    imageVector = if (wallet.hidden) Icons.Filled.Visibility
                    else Icons.Filled.VisibilityOff,
                    contentDescription = stringResource(
                        if (wallet.hidden) R.string.show_wallet else R.string.hide_wallet
                    )
                )
            }
        }
        }
    }
}

@Composable
fun WalletEditScreen(
    financeViewModel: FinanceViewModel,
    walletId: String?,
    presetName: String?,
    presetType: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val existing = remember(wallets, walletId) {
        wallets.firstOrNull { it.wallet.id == walletId }?.wallet
    }
    var initialized by rememberSaveable { mutableStateOf(walletId == null) }
    var name by rememberSaveable { mutableStateOf(presetName ?: "") }
    var type by rememberSaveable { mutableStateOf(presetType ?: "CASH") }
    var currency by rememberSaveable { mutableStateOf("BDT") }
    var openingText by rememberSaveable { mutableStateOf("") }
    var colorHex by rememberSaveable { mutableStateOf("#0F6B5B") }
    var iconKey by rememberSaveable { mutableStateOf(walletIconKey(presetType ?: "CASH")) }
    var includeInTotal by rememberSaveable { mutableStateOf(true) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val actionFailed = stringResource(R.string.action_failed)
    var showTypePicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    val nameRequired = stringResource(R.string.name_required)
    val invalidAmount = stringResource(R.string.invalid_amount)

    LaunchedEffect(existing) {
        if (!initialized && existing != null) {
            name = existing.name
            type = existing.type
            currency = existing.currency
            openingText = Money(existing.openingBalanceMinor, existing.currency)
                .toMajor().stripTrailingZeros().toPlainString()
            colorHex = existing.colorHex
            iconKey = existing.icon
            includeInTotal = existing.includeInTotal
            hidden = existing.hidden
            initialized = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        ScreenHeader(
            title = stringResource(
                if (walletId == null) R.string.add_wallet else R.string.edit_wallet
            ),
            onBack = onBack
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.wallet_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        SelectField(
            label = stringResource(R.string.wallet_type),
            value = stringResource(
                WALLET_TYPES.firstOrNull { it.first == type }?.second
                    ?: R.string.wallet_other
            ),
            onClick = { showTypePicker = true }
        )
        SelectField(
            label = stringResource(R.string.currency),
            value = currency + " · " + Currencies.of(currency).displayName,
            onClick = { showCurrencyPicker = true }
        )
        OutlinedTextField(
            value = openingText,
            onValueChange = { openingText = it },
            label = { Text(stringResource(R.string.opening_balance)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Column {
            ColorPickerRow(selectedHex = colorHex, onPick = { colorHex = it })
        }
        Column {
            IconPickerRow(selectedKey = iconKey, onPick = { iconKey = it })
        }
        ToggleRow(
            title = stringResource(R.string.include_in_total),
            description = stringResource(R.string.include_in_total_desc),
            checked = includeInTotal,
            onCheckedChange = { includeInTotal = it }
        )
        ToggleRow(
            title = stringResource(R.string.hidden_wallet),
            description = stringResource(R.string.hidden_wallet_desc),
            checked = hidden,
            onCheckedChange = { hidden = it }
        )
        if (type == "CARD") {
            Text(
                text = stringResource(R.string.card_wallet_setup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (errorText != null) {
            Text(
                text = errorText!!,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        Button(
            enabled = !saving,
            onClick = {
                if (saving) return@Button
                if (name.isBlank()) {
                    errorText = nameRequired
                    return@Button
                }
                val opening = if (openingText.isBlank()) 0L else runCatching {
                    Money.parse(openingText, currency).minor
                }.getOrNull()
                if (opening == null) {
                    errorText = invalidAmount
                    return@Button
                }
                val wallet = WalletEntity(
                    id = walletId ?: "",
                    name = name.trim(),
                    type = type,
                    currency = currency,
                    openingBalanceMinor = opening,
                    colorHex = colorHex,
                    icon = iconKey,
                    includeInTotal = includeInTotal,
                    hidden = hidden,
                    archived = existing?.archived ?: false,
                    sortOrder = existing?.sortOrder ?: wallets.size,
                    createdAt = existing?.createdAt ?: 0,
                    updatedAt = 0
                )
                saving = true
                errorText = null
                financeViewModel.saveWallet(wallet) { ok ->
                    saving = false
                    if (ok) onSaved() else errorText = actionFailed
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Sizes.ButtonHeight),
            shape = RoundedCornerShape(16.dp),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(R.string.save_wallet),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (showTypePicker) {
        val typeLabels = WALLET_TYPES.associate { it.first to stringResource(it.second) }
        PickerDialog(
            title = stringResource(R.string.wallet_type),
            items = WALLET_TYPES,
            itemLabel = { typeLabels[it.first] ?: it.first },
            onDismiss = { showTypePicker = false },
            onPick = {
                type = it.first
                showTypePicker = false
            }
        )
    }
    if (showCurrencyPicker) {
        PickerDialog(
            title = stringResource(R.string.currency),
            items = Currencies.all,
            itemLabel = { it.code + " · " + it.displayName },
            onDismiss = { showCurrencyPicker = false },
            onPick = {
                currency = it.code
                showCurrencyPicker = false
            }
        )
    }
}

@Composable
fun WalletDetailScreen(
    financeViewModel: FinanceViewModel,
    walletId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRecordClick: (String) -> Unit,
    onDeleted: () -> Unit,
    onAdjusted: () -> Unit,
    onDeleteBlocked: () -> Unit,
    onCardDetail: (String) -> Unit = {},
    onMessage: (String) -> Unit = {}
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val walletsLoaded by financeViewModel.walletsLoaded
        .collectAsStateWithLifecycle()
    val actionFailed = stringResource(R.string.action_failed)
    val records by remember(walletId) { financeViewModel.walletRecords(walletId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val cardProfiles by financeViewModel.cardProfiles.collectAsStateWithLifecycle()
    val item = remember(wallets, walletId) {
        wallets.firstOrNull { it.wallet.id == walletId }
    }
    // Filtered once per wallet change; previously this allocated
    // a fresh list on every recomposition even with the delete
    // dialog closed, because the argument is always evaluated.
    val otherWallets = remember(wallets, walletId) {
        wallets.filter { it.wallet.id != walletId }
    }
    var showAdjust by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    if (item == null) {
        Column(Modifier.padding(16.dp)) {
            ScreenHeader(stringResource(R.string.wallets), onBack)
            Spacer(Modifier.height(24.dp))
            if (!walletsLoaded) {
                CircularProgressIndicator()
            } else {
                Text(
                    text = stringResource(R.string.unknown_wallet),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }
    val wallet = item.wallet

    CuedLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item(key = "wallet_detail_header", contentType = "wallet_detail_header") {
            Spacer(Modifier.height(16.dp))
            ScreenHeader(title = wallet.name, onBack = onBack) {
                IconButton(onClick = onEdit, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = stringResource(R.string.edit)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val heroAccent = remember(
                wallet.name, wallet.type, wallet.colorHex
            ) {
                walletCardColor(wallet.name, wallet.type, wallet.colorHex)
            }
            val heroGradient = remember(heroAccent) {
                Brush.linearGradient(
                    colorStops = arrayOf(
                        0f to lerp(heroAccent, Color.White, 0.24f),
                        0.45f to heroAccent,
                        1f to lerp(heroAccent, Color.Black, 0.30f)
                    )
                )
            }
            val heroBorder = remember {
                BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f))
            }
            val heroSheen = remember { Color.White.copy(alpha = 0.12f) }
            val heroLabelColor = remember {
                Color.White.copy(alpha = 0.88f)
            }
            val balanceText = remember(
                item.balanceMinor, wallet.currency, hideBalance
            ) {
                Money(item.balanceMinor, wallet.currency)
                    .display(hideBalance)
            }
            val openingText = remember(
                wallet.openingBalanceMinor, wallet.currency, hideBalance
            ) {
                Money(wallet.openingBalanceMinor, wallet.currency)
                    .display(hideBalance)
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = heroAccent,
                border = heroBorder
            ) {
                Box(Modifier.background(heroGradient)) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 30.dp, y = (-44).dp)
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(heroSheen)
                    )
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.current_balance),
                        color = heroLabelColor,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = balanceText,
                        color = Color.White,
                        fontSize = when {
                            balanceText.length > 20 -> 20.sp
                            balanceText.length > 15 -> 24.sp
                            balanceText.length > 11 -> 28.sp
                            else -> 32.sp
                        },
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.opening_balance) + ": " +
                            openingText,
                        color = heroLabelColor,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                }
            }
            if (wallet.type == "CARD") {
                Spacer(Modifier.height(12.dp))
                DebtCard {
                    SectionHeader(stringResource(R.string.credit_cards))
                    val profile = cardProfiles.firstOrNull {
                        it.walletId == wallet.id
                    }
                    if (profile == null) {
                        SummaryRow(
                            stringResource(R.string.current_due),
                            moneyText(
                                kotlin.math.max(0L, -item.balanceMinor),
                                wallet.currency, hideBalance
                            ),
                            bold = true
                        )
                        Text(
                            text = stringResource(R.string.card_wallet_setup_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val summary = rememberCardSummary(
                            financeViewModel, item, profile
                        )
                        CardSummaryRows(summary, hideBalance)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onCardDetail(wallet.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.card_detail),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showAdjust = true },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text(
                        stringResource(R.string.adjust_balance),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        financeViewModel.setWalletHidden(wallet, !wallet.hidden)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text(
                        stringResource(
                            if (wallet.hidden) R.string.show_wallet
                            else R.string.hide_wallet
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionHeader(stringResource(R.string.recent_records))
        }
        if (records.isEmpty()) {
            item(key = "wallet_detail_empty", contentType = "wallet_detail_empty") {
                Text(
                    text = stringResource(R.string.no_records_yet),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
        items(records, key = { it.record.id }, contentType = { "records" }) { row ->
            RecordRow(
                row = row,
                hidden = hideBalance,
                onClick = { onRecordClick(row.record.id) },
                asCard = true
            )
        }
        item(key = "wallet_detail_footer", contentType = "wallet_detail_footer") {
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAdjust) {
        AdjustBalanceDialog(
            wallet = wallet,
            currentBalanceMinor = item.balanceMinor,
            onDismiss = { showAdjust = false },
            onConfirmOpening = { amount ->
                financeViewModel.setOpeningBalance(wallet, amount) { ok ->
                    if (ok) {
                        showAdjust = false
                        onAdjusted()
                    } else {
                        onMessage(actionFailed)
                    }
                }
            },
            onConfirmCurrent = { amount ->
                financeViewModel.adjustCurrentBalance(wallet, amount) { ok ->
                    if (ok) {
                        showAdjust = false
                        onAdjusted()
                    } else {
                        onMessage(actionFailed)
                    }
                }
            }
        )
    }
    if (showDelete) {
        DeleteWalletDialog(
            financeViewModel = financeViewModel,
            wallet = wallet,
            otherWallets = otherWallets,
            onDismiss = { showDelete = false },
            onDeleted = {
                showDelete = false
                onDeleted()
            },
            onBlocked = {
                showDelete = false
                onDeleteBlocked()
            }
        )
    }
}

@Composable
private fun AdjustBalanceDialog(
    wallet: WalletEntity,
    currentBalanceMinor: Long,
    onDismiss: () -> Unit,
    onConfirmOpening: (Long) -> Unit,
    onConfirmCurrent: (Long) -> Unit
) {
    var mode by remember { mutableStateOf("CURRENT") }
    var amountText by remember {
        mutableStateOf(
            Money(currentBalanceMinor, wallet.currency)
                .toMajor().stripTrailingZeros().toPlainString()
        )
    }
    val amountMinor = remember(amountText, wallet.currency) {
        runCatching { Money.parse(amountText, wallet.currency).minor }
            .getOrNull()
    }
    var confirming by remember { mutableStateOf(false) }
    // Parent closes this dialog on success; on failure it stays, so
    // re-enable confirm after a short guard against double-taps.
    LaunchedEffect(confirming) {
        if (confirming) {
            kotlinx.coroutines.delay(1200L)
            confirming = false
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.adjust_balance)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip(
                        label = stringResource(R.string.set_current_balance),
                        selected = mode == "CURRENT",
                        onClick = {
                            mode = "CURRENT"
                            amountText = Money(currentBalanceMinor, wallet.currency)
                                .toMajor().stripTrailingZeros().toPlainString()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModeChip(
                        label = stringResource(R.string.set_opening_balance),
                        selected = mode == "OPENING",
                        onClick = {
                            mode = "OPENING"
                            amountText = Money(wallet.openingBalanceMinor, wallet.currency)
                                .toMajor().stripTrailingZeros().toPlainString()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == "CURRENT" && amountMinor != null) {
                    val diff = amountMinor - currentBalanceMinor
                    Text(
                        text = stringResource(
                            R.string.adjustment_preview,
                            Money(diff, wallet.currency).display()
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amountMinor != null && !confirming,
                onClick = {
                    val amount = amountMinor ?: return@TextButton
                    confirming = true
                    if (mode == "CURRENT") onConfirmCurrent(amount)
                    else onConfirmOpening(amount)
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) { Text(stringResource(R.string.confirm)) }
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
private fun DeleteWalletDialog(
    financeViewModel: FinanceViewModel,
    wallet: WalletEntity,
    otherWallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit,
    onBlocked: () -> Unit
) {
    var recordCount by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(WalletDeleteMode.EMPTY_ONLY) }
    var targetId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(wallet.id) {
        recordCount = financeViewModel.walletRecordCount(wallet.id)
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_wallet_title, wallet.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.wallet_records_summary,
                        recordCount ?: 0
                    )
                )
                ModeChip(
                    label = stringResource(R.string.delete_empty_only),
                    selected = mode == WalletDeleteMode.EMPTY_ONLY,
                    onClick = { mode = WalletDeleteMode.EMPTY_ONLY },
                    modifier = Modifier.fillMaxWidth()
                )
                ModeChip(
                    label = stringResource(R.string.delete_wallet_trash_records),
                    selected = mode == WalletDeleteMode.WITH_RECORDS_TO_TRASH,
                    onClick = { mode = WalletDeleteMode.WITH_RECORDS_TO_TRASH },
                    modifier = Modifier.fillMaxWidth()
                )
                ModeChip(
                    label = stringResource(R.string.move_records_to_wallet),
                    selected = mode == WalletDeleteMode.MOVE_RECORDS,
                    onClick = { mode = WalletDeleteMode.MOVE_RECORDS },
                    modifier = Modifier.fillMaxWidth()
                )
                if (mode == WalletDeleteMode.MOVE_RECORDS) {
                    otherWallets.forEach { other ->
                        ModeChip(
                            label = other.wallet.name,
                            selected = targetId == other.wallet.id,
                            onClick = { targetId = other.wallet.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !deleting &&
                    (mode != WalletDeleteMode.MOVE_RECORDS || targetId != null),
                onClick = {
                    deleting = true
                    financeViewModel.deleteWallet(wallet, mode, targetId) { ok ->
                        deleting = false
                        if (ok) onDeleted() else onBlocked()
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
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chipColors = MaterialTheme.colorScheme
    val chipBorder = remember(chipColors, selected) {
        if (selected) {
            BorderStroke(1.dp, chipColors.primary.copy(alpha = 0.45f))
        } else {
            BorderStroke(1.dp, chipColors.outline)
        }
    }
    Surface(
        modifier = modifier
            .heightIn(min = Sizes.ChipHeight)
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) chipColors.primaryContainer
        else chipColors.surface,
        border = chipBorder
    ) {
        Text(
            text = label,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) chipColors.onPrimaryContainer
            else chipColors.onSurface
        )
    }
}

@Composable
private fun SelectField(label: String, value: String, onClick: () -> Unit) {
    val fieldColors = MaterialTheme.colorScheme
    val fieldWash = remember(fieldColors) {
        Brush.linearGradient(
            listOf(
                lerp(
                    fieldColors.primaryContainer,
                    fieldColors.surface, 0.55f
                ),
                fieldColors.surface
            )
        )
    }
    val fieldBorder = remember(fieldColors) {
        BorderStroke(
            1.dp,
            lerp(fieldColors.outline, fieldColors.primary, 0.30f)
        )
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .clip(RoundedCornerShape(14.dp))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = fieldColors.surface,
        border = fieldBorder
    ) {
        Column(
            Modifier
                .background(fieldWash)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = fieldColors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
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
                .padding(16.dp),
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
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}
