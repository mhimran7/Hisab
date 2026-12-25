package com.hisabnest.app.ui.ai

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.ai.AiWalletMatch
import com.hisabnest.app.ai.LocalTextParser
import com.hisabnest.app.ai.ParsedCandidate
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.common.CameraCapture
import com.hisabnest.app.ui.common.InAppCameraCaptureDialog
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.PickerRow
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.moneyText
import com.hisabnest.app.ui.common.parseAmountMinor
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * M9 receipt scanner + text parser (kit 5.16). The photo picker
 * needs no permission; Take photo uses the in-app CameraX camera
 * (the external camera intent throws on MIUI), which asks for the
 * CAMERA permission with a rationale. A receipt photo is read
 * on-device (ML Kit OCR + ReceiptOcrParser) and pre-fills the
 * form with no Gemini key or consent; Gemini is only an optional
 * enhancement when a key and consent exist. Nothing leaves the
 * phone on the OCR path, and every result is confirmed by the
 * user before saving.
 */

private data class CandidateUi(
    val candidate: ParsedCandidate,
    val walletId: String?,
    val toWalletId: String?,
    val categoryId: String?,
    val amountText: String,
    val note: String,
    val saved: Boolean = false,
    val skipped: Boolean = false,
    val saving: Boolean = false
)

private fun matchWallet(
    hint: String?,
    wallets: List<WalletWithBalance>
): String? {
    val visible = wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    // Same matching as the advisor: a named wallet that does
    // not exist stays unselected ("Choose wallet") instead of
    // silently preselecting a different wallet; unnamed
    // candidates take the first.
    val matched = AiWalletMatch.matchedIndex(
        hint, visible.map { it.wallet.name to it.wallet.type }
    )
    if (matched != null) return visible[matched].wallet.id
    if (!hint.isNullOrBlank()) return null
    return visible.firstOrNull()?.wallet?.id
}

private fun matchCategory(
    hint: String?,
    type: String,
    categories: List<CategoryEntity>
): String? {
    if (hint == null || type == "TRANSFER") return null
    val wantedType = if (type == "INCOME") "INCOME" else "EXPENSE"
    val pool = categories.filter { it.type == wantedType }
    val matched = pool.firstOrNull {
        it.name.equals(hint, ignoreCase = true) ||
            it.name.contains(hint, ignoreCase = true) ||
            hint.contains(it.name, ignoreCase = true)
    }?.id
    if (matched != null) return matched
    // Cashback is a default income category now, but a
    // profile that deleted it (or restored older data)
    // still gets Refund preselected instead of a blank
    // category the user must fill in by hand.
    if (hint.equals("Cashback", ignoreCase = true)) {
        return pool.firstOrNull {
            it.name.equals("Refund", ignoreCase = true)
        }?.id
    }
    return null
}

private fun toCandidateUi(
    candidate: ParsedCandidate,
    wallets: List<WalletWithBalance>,
    categories: List<CategoryEntity>
): CandidateUi {
    val walletId = matchWallet(candidate.walletHint, wallets)
    val toWalletId = if (candidate.type == "TRANSFER") {
        wallets.firstOrNull {
            !it.wallet.hidden && !it.wallet.archived && it.wallet.id != walletId
        }?.wallet?.id
    } else {
        null
    }
    return CandidateUi(
        candidate = candidate,
        walletId = walletId,
        toWalletId = toWalletId,
        categoryId = matchCategory(
            candidate.categoryHint, candidate.type, categories
        ),
        amountText = minorToInput(candidate.amountMinor, candidate.currency),
        note = candidate.note ?: candidate.merchantOrPayee ?: ""
    )
}

@Composable
private fun CandidateEditor(
    ui: CandidateUi,
    wallets: List<WalletWithBalance>,
    categories: List<CategoryEntity>,
    hideBalance: Boolean,
    onChange: (CandidateUi) -> Unit,
    onSave: () -> Unit,
    onSkip: () -> Unit
) {
    val bangla = isBanglaLocale()
    var showWallets by remember { mutableStateOf(false) }
    var showToWallets by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    }
    val wallet = visibleWallets.firstOrNull { it.wallet.id == ui.walletId }
    val toWallet = visibleWallets.firstOrNull { it.wallet.id == ui.toWalletId }
    val category = categories.firstOrNull { it.id == ui.categoryId }
    val savedMessage = stringResource(R.string.ai_candidate_saved)
    val loanLabel = when {
        ui.candidate.loanKind != null &&
            ui.candidate.flowDirection == "IN" ->
            stringResource(R.string.loan_in)
        ui.candidate.loanKind != null &&
            ui.candidate.flowDirection == "OUT" ->
            stringResource(R.string.loan_out)
        else -> null
    }
    val amountSign = when {
        ui.candidate.type == "INCOME" ||
            ui.candidate.flowDirection == "IN" -> "+ "
        ui.candidate.type == "EXPENSE" ||
            ui.candidate.flowDirection == "OUT" -> "− "
        else -> ""
    }

    AiCard {
        FilterChipRow(
            options = listOf(
                "EXPENSE" to stringResource(R.string.fab_expense),
                "INCOME" to stringResource(R.string.fab_income),
                "TRANSFER" to (loanLabel
                    ?: stringResource(R.string.fab_transfer))
            ),
            selectedKey = ui.candidate.type,
            onSelect = { type ->
                onChange(
                    ui.copy(
                        candidate = ui.candidate.copy(
                            type = type,
                            // Changing the type by hand cancels
                            // the loan-flow reading.
                            flowDirection = ui.candidate.flowDirection
                                .takeIf { type == "TRANSFER" },
                            loanKind = ui.candidate.loanKind
                                .takeIf { type == "TRANSFER" }
                        ),
                        // Rematch for the new type so an
                        // income category never rides along
                        // on an expense (or the reverse).
                        categoryId = if (type == "TRANSFER") {
                            null
                        } else {
                            matchCategory(
                                ui.candidate.categoryHint,
                                type,
                                categories
                            ) ?: ui.categoryId?.takeIf { id ->
                                categories.any {
                                    it.id == id && it.type == type
                                }
                            }
                        }
                    )
                )
            }
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = ui.amountText,
            onValueChange = { onChange(ui.copy(amountText = it)) },
            label = {
                Text(
                    amountSign + stringResource(R.string.ai_amount) +
                        " (" + ui.candidate.currency + ")", maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ui.candidate.dateMillis?.let { date ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ai_date) + ": " + formatDate(date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        PickerRow(
            label = stringResource(R.string.choose_wallet),
            value = wallet?.wallet?.name ?: stringResource(R.string.choose_wallet),
            onClick = { showWallets = true }
        )
        if (ui.walletId == null && !ui.saved) {
            // Say why Save is off right here; a valid amount
            // must never be blamed for a missing wallet.
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.choose_wallet),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (ui.candidate.type == "TRANSFER" &&
            ui.candidate.loanKind == null
        ) {
            Spacer(Modifier.height(8.dp))
            PickerRow(
                label = stringResource(R.string.ai_to_wallet),
                value = toWallet?.wallet?.name
                    ?: stringResource(R.string.choose_wallet),
                onClick = { showToWallets = true }
            )
        } else if (loanLabel != null) {
            // Loan principal has no income/expense category;
            // show the direction as plain information, not as
            // a tappable category picker.
            Spacer(Modifier.height(8.dp))
            Text(
                text = loanLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Spacer(Modifier.height(8.dp))
            PickerRow(
                label = stringResource(R.string.category),
                value = category?.displayName(bangla)
                    ?: stringResource(R.string.category),
                onClick = { showCategories = true }
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = ui.note,
            onValueChange = { onChange(ui.copy(note = it)) },
            label = { Text(stringResource(R.string.ai_note), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3
        )
        if (ui.amountText.isNotBlank() &&
            parseAmountMinor(ui.amountText, ui.candidate.currency) == null
        ) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.enter_valid_amount),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(10.dp))
        if (ui.saved) {
            Text(
                text = savedMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSave,
                    enabled = !ui.saving && ui.walletId != null &&
                        parseAmountMinor(ui.amountText, ui.candidate.currency) != null &&
                        (ui.candidate.type != "TRANSFER" ||
                            ui.candidate.loanKind != null ||
                            (ui.toWalletId != null && ui.toWalletId != ui.walletId)),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_candidate_save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onSkip,
                    enabled = !ui.saving,
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_candidate_skip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (showWallets) {
        PickerDialogList(
            title = stringResource(R.string.choose_wallet),
            options = visibleWallets.map {
                it.wallet.id to it.wallet.name + " · " +
                    moneyText(it.balanceMinor, it.wallet.currency, hideBalance)
            },
            onDismiss = { showWallets = false },
            onPick = { id ->
                showWallets = false
                onChange(ui.copy(walletId = id))
            }
        )
    }
    if (showToWallets) {
        PickerDialogList(
            title = stringResource(R.string.ai_to_wallet),
            options = visibleWallets
                .filter { it.wallet.id != ui.walletId }
                .map { it.wallet.id to it.wallet.name },
            onDismiss = { showToWallets = false },
            onPick = { id ->
                showToWallets = false
                onChange(ui.copy(toWalletId = id))
            }
        )
    }
    if (showCategories) {
        val wantedType = if (ui.candidate.type == "INCOME") "INCOME" else "EXPENSE"
        PickerDialogList(
            title = stringResource(R.string.category),
            options = categories
                .filter { it.type == wantedType }
                .map { it.id to it.displayName(bangla) },
            onDismiss = { showCategories = false },
            onPick = { id ->
                showCategories = false
                onChange(ui.copy(categoryId = id))
            }
        )
    }
}

@Composable
private fun PickerDialogList(
    title: String,
    options: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            // AppAlertDialog scrolls its text area; no own
            // scroll here (nested scrollable = infinite-height
            // crash).
            Column(Modifier.fillMaxWidth()) {
                if (options.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_items_yet),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                options.forEach { (id, label) ->
                    androidx.compose.material3.TextButton(
                        onClick = { onPick(id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            label,
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
fun TextParserScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    financeViewModel: FinanceViewModel,
    aiViewModel: AiViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: com.hisabnest.app.ui.life.LifeViewModel =
        hiltViewModel()
) {
    val repository = aiViewModel.repository
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<CandidateUi>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var showConsent by remember { mutableStateOf(false) }
    var failedSaveIndex by remember { mutableStateOf<Int?>(null) }
    var failedParse by remember { mutableStateOf(false) }
    val savedMessage = stringResource(R.string.ai_candidate_saved)
    val invalidAmountMessage =
        stringResource(R.string.enter_valid_amount)
    val chooseWalletMessage =
        stringResource(R.string.choose_wallet)

    // Why this candidate cannot save yet, or null when it
    // can. A valid amount with no wallet chosen must say
    // "Choose wallet", never "Enter a valid amount" (the
    // screenshot bug: 15 was fine, the wallet was missing).
    fun saveBlockMessage(ui: CandidateUi): String? = when {
        parseAmountMinor(ui.amountText, ui.candidate.currency) == null ->
            invalidAmountMessage
        ui.walletId == null -> chooseWalletMessage
        ui.candidate.type == "TRANSFER" &&
            ui.candidate.loanKind == null &&
            (ui.toWalletId == null || ui.toWalletId == ui.walletId) ->
            chooseWalletMessage
        else -> null
    }

    fun saveOne(index: Int) {
        val ui = candidates.getOrNull(index) ?: return
        if (ui.saved || ui.skipped || ui.saving) return
        val amount = parseAmountMinor(ui.amountText, ui.candidate.currency)
        val walletId = ui.walletId
        if (amount == null || walletId == null) {
            onMessage(saveBlockMessage(ui) ?: invalidAmountMessage)
            return
        }
        candidates = candidates.mapIndexed { i, item ->
            if (i == index) item.copy(saving = true) else item
        }
        scope.launch {
            runCatching {
                repository.saveCandidate(
                    candidate = ui.candidate.copy(
                        amountMinor = amount,
                        note = ui.note.ifBlank { null }
                    ),
                    walletId = walletId,
                    toWalletId = ui.toWalletId,
                    categoryId = ui.categoryId
                )
            }.onSuccess {
                candidates = candidates.mapIndexed { i, item ->
                    if (i == index) {
                        item.copy(saved = true, saving = false)
                    } else {
                        item
                    }
                }
                if (failedSaveIndex == index) {
                    failedSaveIndex = null
                    error = null
                }
                onMessage(savedMessage)
            }.onFailure {
                candidates = candidates.mapIndexed { i, item ->
                    if (i == index) item.copy(saving = false) else item
                }
                failedSaveIndex = index
                failedParse = false
                error = it
            }
        }
    }

    fun parseWithGemini(consentOverride: Boolean = false) {
        if (busy || input.isBlank()) return
        if (!consentOverride && !settings.aiConsentGiven) {
            showConsent = true
            return
        }
        busy = true
        error = null
        failedParse = false
        failedSaveIndex = null
        scope.launch {
            runCatching {
                repository.parseTextWithGemini(
                    if (consentOverride) {
                        settings.copy(aiConsentGiven = true)
                    } else {
                        settings
                    },
                    input,
                    settings.mainCurrency
                )
            }.onSuccess { parsed ->
                candidates = parsed.map { toCandidateUi(it, wallets, categories) }
                searched = true
            }.onFailure {
                failedParse = true
                error = it
            }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.ai_text_parser),
            onBack = onBack
        )
        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                error = null
                failedParse = false
                failedSaveIndex = null
            },
            label = { Text(stringResource(R.string.ai_text_parser), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text(stringResource(R.string.ai_parse_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            maxLines = 8
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    error = null
                    failedParse = false
                    failedSaveIndex = null
                    scope.launch {
                        val parsed = repository.applyMemory(
                            LocalTextParser.parse(
                                input, settings.mainCurrency
                            )
                        )
                        candidates = parsed.map {
                            toCandidateUi(it, wallets, categories)
                        }
                        searched = true
                    }
                },
                enabled = input.isNotBlank() && !busy,
                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.ai_parse_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (repository.hasApiKey()) {
                OutlinedButton(
                    onClick = { parseWithGemini() },
                    enabled = input.isNotBlank() && !busy,
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_parse_with_ai), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.ai_thinking),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        error?.let { failure ->
            AiCard {
                Text(
                    text = aiErrorMessage(failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val index = failedSaveIndex
                        when {
                            index != null -> saveOne(index)
                            failedParse -> parseWithGemini()
                            else -> error = null
                        }
                    },
                    enabled = !busy &&
                        candidates.none { it.saving },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_retry))
                }
            }
        }
        if (wallets.none { !it.wallet.hidden && !it.wallet.archived }) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_choose_wallet_first),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (searched && candidates.isEmpty() && !busy) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_parse_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (candidates.isNotEmpty()) {
            Text(
                text = stringResource(R.string.ai_parse_found, candidates.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            candidates.forEachIndexed { index, ui ->
                if (!ui.skipped) {
                    CandidateEditor(
                        ui = ui,
                        wallets = wallets,
                        categories = categories,
                        hideBalance = settings.hideBalance,
                        onChange = { updated ->
                            candidates = candidates.mapIndexed { i, item ->
                                if (i == index) updated else item
                            }
                        },
                        onSave = { saveOne(index) },
                        onSkip = {
                            candidates = candidates.mapIndexed { i, item ->
                                if (i == index) item.copy(skipped = true) else item
                            }
                        }
                    )
                }
            }
            if (candidates.any { !it.saved && !it.skipped }) {
                Button(
                    onClick = {
                        // Save the ready ones; a blocked one
                        // (valid amount, wallet not chosen)
                        // reports its real reason once instead
                        // of a misleading amount error.
                        var blockedMessage: String? = null
                        candidates.indices.forEach { index ->
                            val ui = candidates[index]
                            if (!ui.saved && !ui.skipped && !ui.saving) {
                                val blocked = saveBlockMessage(ui)
                                if (blocked == null) {
                                    saveOne(index)
                                } else if (blockedMessage == null) {
                                    blockedMessage = blocked
                                }
                            }
                        }
                        blockedMessage?.let { onMessage(it) }
                    },
                    enabled = candidates.none { it.saving },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_save_all))
                }
            }
        }
    }

    if (showConsent) {
        ConsentDialog(
            onAgree = {
                showConsent = false
                mainViewModel.setAiConsentGiven(true)
                parseWithGemini(consentOverride = true)
            },
            onDismiss = { showConsent = false }
        )
    }
}

/** Decodes an image scaled so the long side is at most 1600px. */
private fun decodeScaled(context: Context, uri: Uri): Bitmap? =
    com.hisabnest.app.domain.ImageDecode.decodeScaled(context, uri)

private fun bitmapToJpegBase64(bitmap: Bitmap): String {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
fun ReceiptScanScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    financeViewModel: FinanceViewModel,
    aiViewModel: AiViewModel = hiltViewModel(),
    lifeViewModel: com.hisabnest.app.ui.life.LifeViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = aiViewModel.repository
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var showConsent by remember { mutableStateOf(false) }
    var merchant by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var itemsText by remember { mutableStateOf("") }
    var confidence by remember { mutableStateOf<Double?>(null) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var walletId by remember { mutableStateOf<String?>(null) }
    var receiptDate by remember { mutableStateOf<Long?>(null) }
    var saved by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var failedAction by remember { mutableStateOf<String?>(null) }
    var ocrBusy by remember { mutableStateOf(false) }
    // DONE / NONE / MODEL / FAILED; null before the first read.
    var ocrStatus by remember { mutableStateOf<String?>(null) }
    var ocrRun by remember { mutableStateOf(0) }
    val savedMessage = stringResource(R.string.ai_scan_saved)
    val failedMessage = stringResource(R.string.action_failed)
    val decodeManualMessage =
        stringResource(R.string.ai_scan_decode_manual)
    val bangla = isBanglaLocale()

    /**
     * On-device OCR auto-fill: no Gemini key or consent needed
     * and the photo never leaves the phone. Only blank fields
     * are filled, so a late result never overwrites what the
     * user (or Gemini) already put there; saving still needs
     * the user's own tap on Save.
     */
    fun runOcr(image: Bitmap) {
        if (ocrBusy) return
        val run = ++ocrRun
        ocrBusy = true
        ocrStatus = null
        scope.launch {
            val result = runCatching { recognizePhotoText(image) }
            if (run != ocrRun) return@launch
            val text = result.getOrNull()
            if (text == null) {
                ocrBusy = false
                // Model still downloading or a real OCR failure:
                // say so plainly; the form stays fully editable
                // and Read on this phone retries.
                ocrStatus = if (isOcrModelPreparing(
                        result.exceptionOrNull()!!
                    )
                ) {
                    "MODEL"
                } else {
                    "FAILED"
                }
                return@launch
            }
            val parsed = withContext(Dispatchers.Default) {
                ReceiptOcrParser.parse(text, settings.mainCurrency)
            }
            if (run != ocrRun) return@launch
            ocrBusy = false
            if (merchant.isBlank()) {
                merchant = parsed.merchant ?: ""
            }
            if (amountText.isBlank()) {
                amountText = parsed.totalMinor?.let {
                    minorToInput(it, settings.mainCurrency)
                } ?: ""
            }
            if (receiptDate == null) {
                receiptDate = parsed.dateMillis
            }
            if (itemsText.isBlank() && parsed.items.isNotEmpty()) {
                itemsText = parsed.items.joinToString("\n")
                if (note.isBlank()) note = itemsText
            }
            if (categoryId == null) {
                categoryId = matchCategory(
                    parsed.categoryHint, "EXPENSE", categories
                )
            }
            ocrStatus = if (parsed.isEmpty) "NONE" else "DONE"
        }
    }

    fun onNewImage(uri: Uri) {
        // Keep the photo even if decoding fails: the form below
        // still saves, with the photo attached.
        photoUri = uri.toString()
        ocrRun++
        ocrBusy = false
        ocrStatus = null
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching { decodeScaled(context, uri) }.getOrNull()
            }
            if (decoded == null) {
                bitmap = null
                failedAction = null
                error = IllegalStateException(decodeManualMessage)
                saved = false
            } else {
                bitmap = decoded
                // A new image starts a fresh form.
                merchant = ""
                amountText = ""
                note = ""
                itemsText = ""
                confidence = null
                categoryId = null
                receiptDate = null
                saved = false
                error = null
                failedAction = null
                // Read it on this phone right away; Gemini, if
                // available, stays an optional second opinion.
                runOcr(decoded)
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onNewImage(uri)
    }
    // In-app CameraX capture: the external IMAGE_CAPTURE
    // intent throws SecurityException on Xiaomi/MIUI (see
    // InAppCameraCaptureDialog), so Take photo opens the
    // shared in-app camera instead. Backing out is not an
    // error; a real failure lands in the error card below
    // and Choose photo stays one tap away.
    var showCamera by rememberSaveable { mutableStateOf(false) }
    val cameraFailedDetail =
        stringResource(R.string.camera_failed_detail, "%1\$s")

    fun analyze(consentOverride: Boolean = false) {
        val image = bitmap ?: return
        if (busy) return
        if (!consentOverride && !settings.aiConsentGiven) {
            showConsent = true
            return
        }
        busy = true
        error = null
        failedAction = null
        scope.launch {
            runCatching {
                val base64 = withContext(Dispatchers.Default) {
                    bitmapToJpegBase64(image)
                }
                repository.scanReceiptWithGemini(
                    if (consentOverride) {
                        settings.copy(aiConsentGiven = true)
                    } else {
                        settings
                    },
                    base64,
                    settings.mainCurrency
                )
            }.onSuccess { receipt ->
                merchant = receipt.merchant ?: ""
                amountText = receipt.totalMinor?.let {
                    minorToInput(it, receipt.currency ?: settings.mainCurrency)
                } ?: ""
                receiptDate = receipt.dateMillis
                confidence = receipt.confidence
                itemsText = receipt.items.joinToString("\n") { item ->
                    buildString {
                        append(item.name)
                        item.qty?.let { append(" x").append(it) }
                        item.priceMinor?.let {
                            append(" — ").append(
                                moneyText(
                                    it,
                                    receipt.currency ?: settings.mainCurrency,
                                    settings.hideBalance
                                )
                            )
                        }
                    }
                }
                note = listOfNotNull(
                    receipt.merchant,
                    itemsText.ifBlank { null }
                ).joinToString("\n")
                categoryId = matchCategory(
                    receipt.suggestedCategory, "EXPENSE", categories
                )
                saved = false
            }.onFailure {
                failedAction = "ANALYZE"
                error = it
            }
            busy = false
        }
    }

    fun saveReceipt() {
        if (saving || saved) return
        val amount = parseAmountMinor(amountText, settings.mainCurrency)
        val targetWallet = walletId ?: wallets
            .filter { !it.wallet.hidden && !it.wallet.archived }
            .firstOrNull()?.wallet?.id
        if (amount == null || targetWallet == null) return
        saving = true
        error = null
        failedAction = null
        scope.launch {
            runCatching {
                repository.saveCandidate(
                    candidate = ParsedCandidate(
                        type = "EXPENSE",
                        amountMinor = amount,
                        currency = settings.mainCurrency,
                        merchantOrPayee = merchant.ifBlank { null },
                        dateMillis = receiptDate,
                        note = note.ifBlank {
                            merchant.ifBlank { null }
                        },
                        source = "LOCAL"
                    ),
                    walletId = targetWallet,
                    toWalletId = null,
                    categoryId = categoryId
                )
            }.onSuccess { recordId ->
                val photo = bitmap
                val keptUri = photoUri?.let { Uri.parse(it) }
                when {
                    photo != null ->
                        lifeViewModel.attachReceiptBitmap(
                            photo, recordId, merchant.trim()
                        ) { ok ->
                            if (!ok) onMessage(failedMessage)
                        }
                    keptUri != null ->
                        lifeViewModel.attachReceipt(
                            keptUri, recordId
                        ) { ok ->
                            if (!ok) onMessage(failedMessage)
                        }
                }
                saving = false
                saved = true
                onMessage(savedMessage)
            }.onFailure {
                saving = false
                failedAction = "SAVE"
                error = it
            }
        }
    }

    val visibleWallets = remember(wallets) {
        wallets.filter { !it.wallet.hidden && !it.wallet.archived }
    }
    val effectiveWalletId = walletId ?: visibleWallets.firstOrNull()?.wallet?.id
    var showWallets by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }

    if (showCamera) {
        InAppCameraCaptureDialog(
            filePrefix = "receipt-capture",
            onCaptured = { uri -> onNewImage(uri) },
            onDismiss = { showCamera = false },
            onUseGallery = {
                showCamera = false
                photoPicker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia
                            .ImageOnly
                    )
                )
            },
            onError = { failure ->
                failedAction = null
                error = IllegalStateException(
                    cameraFailedDetail.replace(
                        "%1\$s",
                        CameraCapture.errorDetail(failure)
                    )
                )
            }
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = stringResource(R.string.fab_scan_receipt),
            onBack = onBack
        )
        AiCard {
            Text(
                text = stringResource(R.string.ai_scan_warning),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_scan_pick), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showCamera = true },
                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.ai_scan_camera), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        bitmap?.let { image ->
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = stringResource(R.string.fab_scan_receipt),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentScale = ContentScale.Fit
            )
        }
        if (bitmap == null && photoUri == null) {
            Text(
                text = stringResource(R.string.ai_scan_no_image),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!repository.canUseGemini(settings)) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_scan_manual_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (bitmap != null && !saved) {
            OutlinedButton(
                onClick = { bitmap?.let { runOcr(it) } },
                enabled = !ocrBusy && !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.ai_scan_ocr_read))
            }
        }
        if (repository.hasApiKey() && bitmap != null) {
            Button(
                onClick = { analyze() },
                enabled = !busy && !ocrBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.ai_scan_analyze))
            }
        }
        if (ocrBusy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.ai_scan_ocr_reading),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ocrStatus?.let { status ->
            AiCard {
                Text(
                    text = stringResource(
                        when (status) {
                            "DONE" -> R.string.ai_scan_ocr_done
                            "MODEL" -> R.string.ai_scan_ocr_model
                            "FAILED" -> R.string.ai_scan_ocr_failed
                            else -> R.string.ai_scan_ocr_none
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status == "MODEL" ||
                        status == "FAILED"
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.ai_thinking),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        error?.let { failure ->
            AiCard {
                Text(
                    text = aiErrorMessage(failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                if (failedAction != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            when (failedAction) {
                                "SAVE" -> saveReceipt()
                                else -> analyze()
                            }
                        },
                        enabled = !busy && !saving,
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.ai_retry))
                    }
                }
            }
        }
        confidence?.let {
            Text(
                text = stringResource(
                    R.string.ai_scan_confidence, (it * 100).toInt()
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        AiCard {
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(stringResource(R.string.ai_scan_merchant), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = {
                    Text(
                        stringResource(R.string.ai_scan_total) +
                            " (" + settings.mainCurrency + ")", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (amountText.isNotBlank() &&
                parseAmountMinor(amountText, settings.mainCurrency) == null
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.enter_valid_amount),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            receiptDate?.let { date ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.ai_date) + ": " +
                        formatDate(date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (itemsText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.ai_scan_items),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = itemsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            PickerRow(
                label = stringResource(R.string.choose_wallet),
                value = visibleWallets
                    .firstOrNull { it.wallet.id == effectiveWalletId }
                    ?.wallet?.name ?: stringResource(R.string.choose_wallet),
                onClick = { showWallets = true }
            )
            Spacer(Modifier.height(8.dp))
            PickerRow(
                label = stringResource(R.string.category),
                value = categories.firstOrNull { it.id == categoryId }
                    ?.displayName(bangla) ?: stringResource(R.string.category),
                onClick = { showCategories = true }
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.ai_note), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )
            Spacer(Modifier.height(12.dp))
            if (saved) {
                Text(
                    text = savedMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Button(
                    onClick = { saveReceipt() },
                    enabled = !saving && effectiveWalletId != null &&
                        parseAmountMinor(amountText, settings.mainCurrency) != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_scan_save))
                }
            }
        }
        if (visibleWallets.isEmpty()) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_choose_wallet_first),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showWallets) {
        PickerDialogList(
            title = stringResource(R.string.choose_wallet),
            options = visibleWallets.map { it.wallet.id to it.wallet.name },
            onDismiss = { showWallets = false },
            onPick = { id ->
                showWallets = false
                walletId = id
            }
        )
    }
    if (showCategories) {
        PickerDialogList(
            title = stringResource(R.string.category),
            options = categories
                .filter { it.type == "EXPENSE" }
                .map { it.id to it.displayName(bangla) },
            onDismiss = { showCategories = false },
            onPick = { id ->
                showCategories = false
                categoryId = id
            }
        )
    }
    if (showConsent) {
        ConsentDialog(
            onAgree = {
                showConsent = false
                mainViewModel.setAiConsentGiven(true)
                analyze(consentOverride = true)
            },
            onDismiss = { showConsent = false }
        )
    }
}
