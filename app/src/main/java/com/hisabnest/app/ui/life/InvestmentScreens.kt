package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.scrollCue

import com.hisabnest.app.ui.common.CuedLazyColumn
import com.hisabnest.app.ui.common.adaptiveListMaxHeight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.HoldingEntity
import com.hisabnest.app.data.local.InvestmentAccountEntity
import com.hisabnest.app.data.repo.LifeDefaults
import com.hisabnest.app.domain.InvestmentMath
import com.hisabnest.app.domain.ScaledDecimal
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.SectionHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

private val donutColors = listOf(
    Color(0xFF0F6B5B), Color(0xFF4A6FA5), Color(0xFF8A6BB5),
    Color(0xFFC46A3B), Color(0xFFA34A5E), Color(0xFF4A8A9B),
    Color(0xFFB54708), Color(0xFF5B6B67)
)

fun profitColor(profitMinor: Long): Color = when {
    profitMinor > 0L -> HisabColors.Income
    profitMinor < 0L -> HisabColors.Expense
    else -> HisabColors.Muted
}

fun formatPercent(percent: Double?): String =
    if (percent == null) {
        "-"
    } else {
        (if (percent > 0) "+" else "") +
            String.format(java.util.Locale.US, "%.1f%%", percent)
    }

/** Investment accounts list (kit 5.11). Tracking only. */
@Composable
fun InvestmentsScreen(
    mainCurrency: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onAccount: (String) -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val accounts by lifeViewModel.investmentAccounts
        .collectAsStateWithLifecycle()
    val holdings by lifeViewModel.holdings.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    // Account figures computed once per data change, not
    // refiltered/remapped for every account row.
    val figuresByAccount = remember(accounts, holdings) {
        val holdingsByAccount = holdings.groupBy { it.accountId }
        accounts.associate { account ->
            account.id to InvestmentMath.accountFigures(
                holdingsByAccount[account.id].orEmpty().map {
                    InvestmentMath.holdingFigures(
                        it.quantityMicro, it.avgCostMinor,
                        it.lastPriceMinor
                    )
                },
                account.cashMinor
            )
        }
    }
    val savedMessage = stringResource(R.string.investments_saved)
    val failedMessage = stringResource(R.string.action_failed)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.investments_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.investments_add_account
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        item {
            Text(
                text = stringResource(
                    R.string.investments_price_manual_note
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (accounts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ShowChart,
                    title = stringResource(
                        R.string.investments_empty_title
                    ),
                    message = stringResource(
                        R.string.investments_empty_message
                    ),
                    cta = stringResource(
                        R.string.investments_add_account
                    ),
                    onCta = { adding = true }
                )
            }
        }
        items(accounts, key = { it.id }, contentType = { "accounts" }) { account ->
            val figures = figuresByAccount[account.id]
                ?: InvestmentMath.accountFigures(
                    emptyList(), account.cashMinor
                )
            LifeCard(onClick = { onAccount(account.id) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .padding(0.dp)
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(color = parseColorHex(account.colorHex))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = account.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOf(
                                account.broker, account.currency
                            ).filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Money(
                                figures.totalValueMinor, account.currency
                            ).display(hideBalance),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Money(
                                figures.profitMinor, account.currency
                            ).display(hideBalance) + " (" +
                                formatPercent(figures.profitPercent) + ")",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = profitColor(figures.profitMinor),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (adding) {
        InvestmentAccountEditorDialog(
            account = InvestmentAccountEntity(
                id = "", name = "", currency = mainCurrency,
                createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveInvestmentAccount(toSave) { ok ->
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

/** Account detail: holdings, cash, P/L and allocation donut. */
@Composable
fun InvestmentAccountScreen(
    accountId: String,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val accounts by lifeViewModel.investmentAccounts
        .collectAsStateWithLifecycle()
    val accountsLoaded by lifeViewModel.investmentAccountsLoaded
        .collectAsStateWithLifecycle()
    val allHoldings by lifeViewModel.holdings.collectAsStateWithLifecycle()
    val account = accounts.firstOrNull { it.id == accountId }
    var editingAccount by remember { mutableStateOf(false) }
    var addingHolding by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<HoldingEntity?>(null) }
    var priceTarget by remember { mutableStateOf<HoldingEntity?>(null) }
    var adjustingCash by remember { mutableStateOf(false) }
    var deleteAccount by remember { mutableStateOf(false) }
    var deleteHolding by remember { mutableStateOf<HoldingEntity?>(null) }
    val savedMessage = stringResource(R.string.investments_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        ScreenHeader(
            title = account?.name
                ?: stringResource(R.string.investments_title),
            onBack = onBack,
            actionIcon = {
                if (account != null) {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.investments_add_holding
                        ),
                        onClick = { addingHolding = true }
                    )
                }
            }
        )
        Spacer(Modifier.height(12.dp))
        if (account == null) {
            if (!accountsLoaded) {
                androidx.compose.material3.CircularProgressIndicator()
            } else {
                Text(
                    text = stringResource(R.string.no_results),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }
        val holdings = allHoldings.filter { it.accountId == account.id }
        val holdingFigures = holdings.map {
            InvestmentMath.holdingFigures(
                it.quantityMicro, it.avgCostMinor, it.lastPriceMinor
            )
        }
        val figures = InvestmentMath.accountFigures(
            holdingFigures, account.cashMinor
        )
        CuedLazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                LifeCard {
                    Text(
                        text = stringResource(
                            R.string.investments_total_value
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Money(
                            figures.totalValueMinor, account.currency
                        ).display(hideBalance),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.investments_holdings_value
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(
                                    figures.holdingsValueMinor,
                                    account.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.investments_cash
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(
                                    figures.cashMinor, account.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.investments_profit_loss
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(
                                    figures.profitMinor, account.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = profitColor(figures.profitMinor),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatPercent(figures.profitPercent),
                                style = MaterialTheme.typography.bodySmall,
                                color = profitColor(figures.profitMinor)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { adjustingCash = true },
                            shape = RoundedCornerShape(12.dp)
                        , modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding) {
                            Text(
                                stringResource(
                                    R.string.investments_adjust_cash
                                )
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { editingAccount = true }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { deleteAccount = true }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (holdings.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = stringResource(
                            R.string.investments_allocation
                        )
                    )
                }
                item {
                    val values = holdingFigures.map { it.valueMinor } +
                        listOf(account.cashMinor.coerceAtLeast(0L))
                    val permille = InvestmentMath.allocationPermille(values)
                    LifeCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AllocationDonut(
                                permille = permille,
                                modifier = Modifier.size(120.dp)
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                holdings.forEachIndexed { index, holding ->
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically,
                                        modifier = Modifier.padding(
                                            vertical = 4.dp
                                        )
                                    ) {
                                        Canvas(Modifier.size(10.dp)) {
                                            drawCircle(
                                                color = donutColors[
                                                    index % donutColors.size
                                                ]
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = holding.symbol,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = String.format(
                                                java.util.Locale.US,
                                                "%.1f%%",
                                                permille[index] / 10.0
                                            ),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme
                                                .onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (account.cashMinor > 0L) {
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically,
                                        modifier = Modifier.padding(
                                            vertical = 4.dp
                                        )
                                    ) {
                                        Canvas(Modifier.size(10.dp)) {
                                            drawCircle(
                                                color = donutColors[
                                                    holdings.size %
                                                        donutColors.size
                                                ]
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.investments_cash
                                            ),
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            color = MaterialTheme.colorScheme
                                                .onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = String.format(
                                                java.util.Locale.US,
                                                "%.1f%%",
                                                permille.last() / 10.0
                                            ),
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme
                                                .onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.investments_holdings)
                )
            }
            if (holdings.isEmpty()) {
                item {
                    LifeCard {
                        Text(
                            text = stringResource(
                                R.string.investments_no_holdings
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
            }
            items(holdings, key = { it.id }, contentType = { "holdings" }) { holding ->
                val fig = InvestmentMath.holdingFigures(
                    holding.quantityMicro,
                    holding.avgCostMinor,
                    holding.lastPriceMinor
                )
                LifeCard(onClick = { editingHolding = holding }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = holding.symbol +
                                    if (holding.name.isBlank()) {
                                        ""
                                    } else {
                                        " · " + holding.name
                                    },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ScaledDecimal.format(
                                    holding.quantityMicro,
                                    ScaledDecimal.MICRO_DIGITS
                                ) + " x " + Money(
                                    InvestmentMath.effectivePriceMinor(
                                        holding.avgCostMinor,
                                        holding.lastPriceMinor
                                    ),
                                    account.currency
                                ).display(hideBalance),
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
                                    fig.valueMinor, account.currency
                                ).display(hideBalance),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Money(
                                    fig.profitMinor, account.currency
                                ).display(hideBalance) + " (" +
                                    formatPercent(fig.profitPercent) + ")",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = profitColor(fig.profitMinor),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row {
                        TextButton(onClick = { priceTarget = holding }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                stringResource(
                                    R.string.investments_update_price
                                )
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            onClick = { deleteHolding = holding }
                        , modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding) {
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

    if (editingAccount && account != null) {
        InvestmentAccountEditorDialog(
            account = account,
            onDismiss = { editingAccount = false },
            onSave = { toSave, done ->
                lifeViewModel.saveInvestmentAccount(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editingAccount = false
                    }
                }
            }
        )
    }
    if (addingHolding && account != null) {
        HoldingEditorDialog(
            holding = HoldingEntity(
                id = "", accountId = account.id, symbol = "",
                quantityMicro = 0L, avgCostMinor = 0L,
                createdAt = 0, updatedAt = 0
            ),
            currency = account.currency,
            onDismiss = { addingHolding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveHolding(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    addingHolding = false
                    }
                }
            }
        )
    }
    editingHolding?.let { holding ->
        if (account != null) {
            HoldingEditorDialog(
                holding = holding,
                currency = account.currency,
                onDismiss = { editingHolding = null },
                onSave = { toSave, done ->
                    lifeViewModel.saveHolding(toSave) { ok ->
                        done(ok)
                        if (ok) {
                            onMessage(savedMessage)
                        editingHolding = null
                        }
                    }
                }
            )
        }
    }
    priceTarget?.let { holding ->
        if (account != null) {
            var priceText by remember(holding.id) {
                mutableStateOf(
                    minorToInput(
                        InvestmentMath.effectivePriceMinor(
                            holding.avgCostMinor, holding.lastPriceMinor
                        ),
                        account.currency
                    )
                )
            }
            var priceError by remember(holding.id) {
                mutableStateOf<String?>(null)
            }
            var priceSaving by remember(holding.id) {
                mutableStateOf(false)
            }
            val invalidAmount = stringResource(R.string.enter_valid_amount)
            AppAlertDialog(
                onDismissRequest = {
                    if (!priceSaving) priceTarget = null
                },
                title = {
                    Text(
                        stringResource(
                            R.string.investments_update_price
                        ) + " · " + holding.symbol, maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                text = {
                    Column {
                    LifeTextField(
                        value = priceText,
                        onValueChange = {
                            priceText = it
                            priceError = null
                        },
                        label = stringResource(
                            R.string.investments_last_price
                        ) + " (" + account.currency + ")",
                        decimal = true
                    )
                    LifeErrorText(priceError)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !priceSaving,
                        onClick = {
                            val price = parseAmountMinor(
                                priceText, account.currency
                            )
                            if (price == null) {
                                priceError = invalidAmount
                            } else {
                                priceSaving = true
                                priceError = null
                                lifeViewModel.updateHoldingPrice(
                                    holding, price
                                ) { ok ->
                                    priceSaving = false
                                    if (ok) {
                                        onMessage(savedMessage)
                                        priceTarget = null
                                    } else {
                                        priceError = failedMessage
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
                        onClick = { priceTarget = null },
                        enabled = !priceSaving,
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
        tonalElevation = Depth.DialogElevation
    )
        }
    }
    if (adjustingCash && account != null) {
        var cashText by remember(account.id) {
            mutableStateOf(minorToInput(account.cashMinor, account.currency))
        }
        var cashError by remember(account.id) {
            mutableStateOf<String?>(null)
        }
        var cashSaving by remember(account.id) { mutableStateOf(false) }
        val invalidAmount = stringResource(R.string.enter_valid_amount)
        AppAlertDialog(
            onDismissRequest = {
                if (!cashSaving) adjustingCash = false
            },
            title = {
                Text(stringResource(R.string.investments_adjust_cash), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column {
                LifeTextField(
                    value = cashText,
                    onValueChange = {
                        cashText = it
                        cashError = null
                    },
                    label = stringResource(R.string.investments_cash) +
                        " (" + account.currency + ")",
                    decimal = true
                )
                LifeErrorText(cashError)
                }
            },
            confirmButton = {
                Button(
                    enabled = !cashSaving,
                    onClick = {
                        val cash = if (cashText.isBlank()) {
                            0L
                        } else {
                            parseAmountMinor(cashText, account.currency)
                        }
                        if (cash == null) {
                            cashError = invalidAmount
                        } else {
                            cashSaving = true
                            cashError = null
                            lifeViewModel.adjustInvestmentCash(
                                account, cash
                            ) { ok ->
                                cashSaving = false
                                if (ok) {
                                    onMessage(savedMessage)
                                    adjustingCash = false
                                } else {
                                    cashError = failedMessage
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
                    onClick = { adjustingCash = false },
                    enabled = !cashSaving,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    if (deleteAccount && account != null) {
        ConfirmDeleteDialog(
            message = stringResource(
                R.string.investments_delete_account
            ),
            onDismiss = { deleteAccount = false },
            onConfirm = {
                lifeViewModel.deleteInvestmentAccount(account) { ok ->
                    deleteAccount = false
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
    deleteHolding?.let { holding ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.investments_delete_holding),
            onDismiss = { deleteHolding = null },
            onConfirm = {
                lifeViewModel.deleteHolding(holding) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteHolding = null
                }
            }
        )
    }
}

@Composable
private fun AllocationDonut(permille: List<Int>, modifier: Modifier) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val arcSize = Size(
            size.width - strokeWidth,
            size.height - strokeWidth
        )
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth)
        )
        var startAngle = -90f
        permille.forEachIndexed { index, share ->
            if (share > 0) {
                val sweep = share / 1000f * 360f
                drawArc(
                    color = donutColors[index % donutColors.size],
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
private fun InvestmentAccountEditorDialog(
    account: InvestmentAccountEntity,
    onDismiss: () -> Unit,
    onSave: (InvestmentAccountEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(account.id) { mutableStateOf(account.name) }
    var broker by remember(account.id) { mutableStateOf(account.broker) }
    var currency by remember(account.id) {
        mutableStateOf(account.currency)
    }
    var cashText by remember(account.id) {
        mutableStateOf(minorToInput(account.cashMinor, account.currency))
    }
    var colorHex by remember(account.id) {
        mutableStateOf(account.colorHex)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (account.id.isBlank()) {
                        R.string.investments_add_account
                    } else {
                        R.string.investments_edit_account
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
                            R.string.investments_account_name
                        )
                    )
                }
                item {
                    LifeTextField(
                        value = broker,
                        onValueChange = { broker = it },
                        label = stringResource(R.string.investments_broker)
                    )
                }
                item {
                    LifeTextField(
                        value = currency,
                        onValueChange = {
                            currency = it.uppercase().take(3)
                        },
                        label = stringResource(R.string.currency)
                    )
                }
                item {
                    LifeTextField(
                        value = cashText,
                        onValueChange = { cashText = it },
                        label = stringResource(
                            R.string.investments_cash
                        ),
                        decimal = true
                    )
                }
                item {
                    ColorPickerRow(
                        selectedHex = colorHex,
                        onPick = { colorHex = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val cash = if (cashText.isBlank()) {
                        0L
                    } else {
                        parseAmountMinor(
                            cashText,
                            currency.ifBlank { account.currency }
                        )
                    }
                    when {
                        name.isBlank() -> error = nameRequired
                        currency.length != 3 -> error = invalidNumber
                        cash == null -> error = invalidNumber
                        else -> { saving = true; error = null; onSave(
                            account.copy(
                                name = name.trim(),
                                broker = broker.trim(),
                                currency = currency,
                                cashMinor = cash,
                                colorHex = colorHex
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

@Composable
private fun HoldingEditorDialog(
    holding: HoldingEntity,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (HoldingEntity, (Boolean) -> Unit) -> Unit
) {
    var kind by remember(holding.id) { mutableStateOf(holding.kind) }
    var symbol by remember(holding.id) { mutableStateOf(holding.symbol) }
    var name by remember(holding.id) { mutableStateOf(holding.name) }
    var exchange by remember(holding.id) {
        mutableStateOf(holding.exchange)
    }
    var quantityText by remember(holding.id) {
        mutableStateOf(
            if (holding.quantityMicro == 0L) {
                ""
            } else {
                ScaledDecimal.format(
                    holding.quantityMicro, ScaledDecimal.MICRO_DIGITS
                )
            }
        )
    }
    var avgCostText by remember(holding.id) {
        mutableStateOf(minorToInput(holding.avgCostMinor, currency))
    }
    var lastPriceText by remember(holding.id) {
        mutableStateOf(
            holding.lastPriceMinor?.let { minorToInput(it, currency) }
                ?: ""
        )
    }
    var showSymbols by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val invalidNumber = stringResource(R.string.life_invalid_number)
    val kinds = listOf(
        "STOCK" to R.string.investments_kind_stock,
        "CRYPTO" to R.string.investments_kind_crypto,
        "FUND" to R.string.investments_kind_fund,
        "GOLD" to R.string.investments_kind_gold,
        "OTHER" to R.string.investments_kind_other
    )

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (holding.id.isBlank()) {
                        R.string.investments_add_holding
                    } else {
                        R.string.investments_edit_holding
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
                    Text(
                        text = stringResource(R.string.investments_kind),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        kinds.forEach { (key, labelRes) ->
                            val selected = kind == key
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                onClick = { kind = key },
        border = cardBorder()
    ) {
                                Text(
                                    text = stringResource(labelRes),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Sizes.ButtonHeight)
                                        .padding(
                                            vertical = 12.dp,
                                            horizontal = 2.dp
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
                    LifePickerRow(
                        label = stringResource(
                            R.string.investments_symbol_search
                        ),
                        value = symbol.ifBlank {
                            stringResource(R.string.investments_symbol)
                        },
                        onClick = { showSymbols = true }
                    )
                }
                item {
                    LifeTextField(
                        value = symbol,
                        onValueChange = { symbol = it.uppercase() },
                        label = stringResource(R.string.investments_symbol)
                    )
                }
                item {
                    LifeTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(
                            R.string.investments_holding_name
                        )
                    )
                }
                item {
                    LifeTextField(
                        value = exchange,
                        onValueChange = { exchange = it },
                        label = stringResource(
                            R.string.investments_exchange
                        )
                    )
                }
                item {
                    LifeTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = stringResource(
                            R.string.investments_quantity
                        ),
                        decimal = true
                    )
                }
                item {
                    LifeTextField(
                        value = avgCostText,
                        onValueChange = { avgCostText = it },
                        label = stringResource(
                            R.string.investments_avg_cost
                        ) + " (" + currency + ")",
                        decimal = true
                    )
                }
                item {
                    LifeTextField(
                        value = lastPriceText,
                        onValueChange = { lastPriceText = it },
                        label = stringResource(
                            R.string.investments_last_price
                        ) + " (" + currency + ")",
                        decimal = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val quantity = ScaledDecimal.parse(
                        quantityText, ScaledDecimal.MICRO_DIGITS
                    )
                    val avgCost = if (avgCostText.isBlank()) {
                        0L
                    } else {
                        parseAmountMinor(avgCostText, currency)
                    }
                    val lastPrice = if (lastPriceText.isBlank()) {
                        null
                    } else {
                        parseAmountMinor(lastPriceText, currency)
                    }
                    when {
                        symbol.isBlank() -> error = nameRequired
                        quantity == null || quantity <= 0L ->
                            error = invalidNumber
                        avgCost == null -> error = invalidNumber
                        lastPriceText.isNotBlank() && lastPrice == null ->
                            error = invalidNumber
                        else -> { saving = true; error = null; onSave(
                            holding.copy(
                                kind = kind,
                                symbol = symbol.trim().uppercase(),
                                name = name.trim(),
                                exchange = exchange.trim(),
                                quantityMicro = quantity,
                                avgCostMinor = avgCost,
                                lastPriceMinor = lastPrice,
                                lastPriceAt = if (lastPrice != null) {
                                    System.currentTimeMillis()
                                } else {
                                    holding.lastPriceAt
                                }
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
    if (showSymbols) {
        val symbols = if (kind == "CRYPTO") {
            LifeDefaults.cryptoSymbols
        } else {
            LifeDefaults.stockSymbols + LifeDefaults.cryptoSymbols
        }
        PickerDialog(
            title = stringResource(R.string.investments_symbol_search),
            items = symbols,
            itemLabel = { it.first + " · " + it.second },
            onDismiss = { showSymbols = false },
            onPick = { picked ->
                symbol = picked.first
                if (name.isBlank()) name = picked.second
                showSymbols = false
            }
        )
    }
}
