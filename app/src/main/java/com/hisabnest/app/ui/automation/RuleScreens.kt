package com.hisabnest.app.ui.automation

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.MagicRuleEntity
import com.hisabnest.app.data.repo.toRuleSpec
import com.hisabnest.app.domain.MagicRuleEngine
import com.hisabnest.app.domain.RuleInput
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.displayName
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import com.hisabnest.app.ui.life.AddIconButton
import com.hisabnest.app.ui.life.ConfirmDeleteDialog
import com.hisabnest.app.ui.life.LifeCard
import com.hisabnest.app.ui.life.LifeErrorText
import com.hisabnest.app.ui.life.LifePickerRow
import com.hisabnest.app.ui.life.LifeSwitchRow
import com.hisabnest.app.ui.life.LifeTextField
import com.hisabnest.app.ui.common.AppAlertDialog
import com.hisabnest.app.ui.common.dialogImeBottomPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import com.hisabnest.app.ui.common.adaptiveDialogMaxHeight

/**
 * M11 Magic Rules (kit 5.17): condition + action editor with priority,
 * enable/disable, sample test and apply-to-existing with preview.
 * Engine semantics live in MagicRuleEngine (single pass, no loops).
 */

@Composable
fun MagicRulesScreen(
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    viewModel: AutomationViewModel = hiltViewModel()
) {
    val rules by viewModel.magicRules.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<MagicRuleEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MagicRuleEntity?>(null) }
    var applyPreview by remember { mutableStateOf<Int?>(null) }
    var previewing by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    val savedMessage = stringResource(R.string.rules_saved)
    val deletedMessage = stringResource(R.string.rules_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val errorMessage = stringResource(R.string.automation_error)
    val context = androidx.compose.ui.platform.LocalContext.current

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.rules_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(R.string.rules_add),
                        onClick = { adding = true }
                    )
                }
            )
        }
        if (rules.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AutoFixHigh,
                    title = stringResource(R.string.rules_empty_title),
                    message = stringResource(R.string.rules_empty_message),
                    cta = stringResource(R.string.rules_add),
                    onCta = { adding = true }
                )
            }
        }
        items(rules, key = { it.id }, contentType = { "rules" }) { rule ->
            LifeCard(onClick = { editing = rule }) {
                LifeSwitchRow(
                    title = rule.name,
                    description = "#" + rule.priority + " · " +
                        if (rule.applyCount > 0) {
                            stringResource(
                                R.string.rules_last_applied, rule.applyCount
                            )
                        } else {
                            stringResource(R.string.rules_never_applied)
                        },
                    checked = rule.enabled,
                    onCheckedChange = { enabled ->
                        viewModel.setMagicRuleEnabled(rule, enabled) { ok ->
                            if (!ok) onMessage(errorMessage)
                        }
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { editing = rule },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.edit), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = { deleteTarget = rule },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) { Text(stringResource(R.string.delete), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        if (rules.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = {
                        previewing = true
                        viewModel.previewRulesOnExisting { count ->
                            previewing = false
                            if (count == null) {
                                onMessage(errorMessage)
                            } else {
                                applyError = null
                                applyPreview = count
                            }
                        }
                    },
                    enabled = !previewing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (previewing) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(stringResource(R.string.rules_apply_existing))
                }
            }
        }
    }

    if (adding || editing != null) {
        RuleEditorDialog(
            existing = editing,
            financeViewModel = financeViewModel,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { rule, done ->
                viewModel.saveMagicRule(rule) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        adding = false
                        editing = null
                    }
                }
            }
        )
    }
    deleteTarget?.let { rule ->
        ConfirmDeleteDialog(
            message = rule.name,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.deleteMagicRule(rule) { ok ->
                    deleteTarget = null
                    onMessage(if (ok) deletedMessage else errorMessage)
                }
            }
        )
    }
    applyPreview?.let { count ->
        AppAlertDialog(
            onDismissRequest = { if (!applying) applyPreview = null },
            title = { Text(stringResource(R.string.rules_apply_existing), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.rules_apply_preview, count)
                    )
                    if (applying) {
                        Spacer(Modifier.height(10.dp))
                        CircularProgressIndicator(Modifier.size(18.dp))
                    }
                    LifeErrorText(applyError)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        applying = true
                        applyError = null
                        viewModel.applyRulesToExisting { changed ->
                            applying = false
                            if (changed == null) {
                                applyError = errorMessage
                            } else {
                                applyPreview = null
                                onMessage(
                                    context.getString(
                                        R.string.rules_applied_existing,
                                        changed
                                    )
                                )
                            }
                        }
                    },
                    enabled = count > 0 && !applying,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.rules_apply_now), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = { applyPreview = null },
                    enabled = !applying,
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

@Composable
private fun RuleEditorDialog(
    existing: MagicRuleEntity?,
    financeViewModel: FinanceViewModel,
    onDismiss: () -> Unit,
    onSave: (MagicRuleEntity, (Boolean) -> Unit) -> Unit
) {
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val labels by financeViewModel.labels.collectAsStateWithLifecycle()
    val goals by financeViewModel.goals.collectAsStateWithLifecycle()
    val bangla = isBanglaLocale()
    val noneLabel = stringResource(R.string.rules_none)
    val anyLabel = stringResource(R.string.rules_any)

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var priorityText by remember {
        mutableStateOf((existing?.priority ?: 100).toString())
    }
    var conditionType by remember { mutableStateOf(existing?.conditionType) }
    var conditionCategoryId by remember {
        mutableStateOf(existing?.conditionCategoryId)
    }
    var conditionWalletId by remember {
        mutableStateOf(existing?.conditionWalletId)
    }
    var amountOp by remember { mutableStateOf(existing?.amountOp ?: "ANY") }
    var amountMinText by remember {
        mutableStateOf(
            existing?.amountMinMinor?.let { minorToInput(it, "BDT") } ?: ""
        )
    }
    var amountMaxText by remember {
        mutableStateOf(
            existing?.amountMaxMinor?.let { minorToInput(it, "BDT") } ?: ""
        )
    }
    var noteContains by remember {
        mutableStateOf(existing?.noteContains ?: "")
    }
    var payeeContains by remember {
        mutableStateOf(existing?.payeeContains ?: "")
    }
    var actionCategoryId by remember {
        mutableStateOf(existing?.actionCategoryId)
    }
    var actionLabelId by remember { mutableStateOf(existing?.actionLabelId) }
    var actionWalletId by remember {
        mutableStateOf(existing?.actionWalletId)
    }
    var actionNote by remember {
        mutableStateOf(existing?.actionNoteAppend ?: "")
    }
    var actionGoalId by remember { mutableStateOf(existing?.actionGoalId) }
    var goalPercentText by remember {
        mutableStateOf(
            existing?.actionGoalPercentX100?.let {
                (it / 100.0).toString().removeSuffix(".0")
            } ?: ""
        )
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    var picker by remember { mutableStateOf<String?>(null) }
    var testAmount by remember { mutableStateOf("") }
    var testNote by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<Boolean?>(null) }
    val invalidMessage = stringResource(R.string.rules_invalid)

    fun buildRule(): MagicRuleEntity {
        val now = System.currentTimeMillis()
        val percent = goalPercentText.trim().toDoubleOrNull()
            ?.let { (it * 100).toInt() }
        return (existing ?: MagicRuleEntity(
            id = "",
            name = name.trim(),
            createdAt = now,
            updatedAt = now
        )).copy(
            name = name.trim(),
            priority = priorityText.trim().toIntOrNull() ?: 100,
            conditionType = conditionType,
            conditionCategoryId = conditionCategoryId,
            conditionWalletId = conditionWalletId,
            amountOp = amountOp,
            amountMinMinor = if (amountOp == "ANY") {
                null
            } else {
                parseAmountMinor(amountMinText, "BDT")
            },
            amountMaxMinor = if (amountOp == "BETWEEN") {
                parseAmountMinor(amountMaxText, "BDT")
            } else {
                null
            },
            noteContains = noteContains.trim(),
            payeeContains = payeeContains.trim(),
            actionCategoryId = actionCategoryId,
            actionLabelId = actionLabelId,
            actionNoteAppend = actionNote.trim(),
            actionWalletId = actionWalletId,
            actionGoalId = actionGoalId,
            actionGoalPercentX100 = if (actionGoalId == null) null else percent
        )
    }

    val typeLabels = mapOf(
        "EXPENSE" to stringResource(R.string.expense),
        "INCOME" to stringResource(R.string.income),
        "TRANSFER" to stringResource(R.string.transfer)
    )
    // Any field change invalidates the previous sample-test result.
    LaunchedEffect(
        name, priorityText, conditionType, conditionCategoryId,
        conditionWalletId, amountOp, amountMinText, amountMaxText,
        noteContains, payeeContains, actionCategoryId, actionLabelId,
        actionWalletId, actionNote, actionGoalId, goalPercentText,
        testAmount, testNote
    ) {
        testResult = null
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets status/nav/IME insets reach the window
            // (default true reported zero insets, so the
            // keyboard covered the dialog bottom).
            decorFitsSystemWindows = false
        )
    ) {
        val imeBottom = dialogImeBottomPadding()
        // Inset-padded area above the keyboard; the form is
        // capped to the height left in it, so the fields
        // scroll and Cancel/Save stay pinned above the IME
        // instead of being covered by it (2026-12-22).
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(
                    start = 16.dp, end = 16.dp,
                    top = 16.dp,
                    bottom = 28.dp + imeBottom
                ),
            contentAlignment =
                androidx.compose.ui.Alignment.Center
        ) {
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(
                    max = minOf(
                        adaptiveDialogMaxHeight(),
                        maxHeight
                    )
                ),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScrollWithCue(showScrollbar = false)
                    .padding(
                        start = 16.dp, end = 16.dp,
                        top = 16.dp, bottom = 4.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        if (existing == null) {
                            R.string.rules_add
                        } else {
                            R.string.rules_edit
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.rules_name)
                )
                LifeTextField(
                    value = priorityText,
                    onValueChange = { priorityText = it },
                    label = stringResource(R.string.rules_priority),
                    numeric = true
                )
                Text(
                    text = stringResource(R.string.rules_when),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_condition_type),
                    value = conditionType?.let { ruleTypeLabel(it) }
                        ?: anyLabel,
                    onClick = { picker = "type" }
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_condition_category),
                    value = categories
                        .firstOrNull { it.id == conditionCategoryId }
                        ?.displayName(bangla) ?: anyLabel,
                    onClick = { picker = "condCategory" }
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_condition_wallet),
                    value = wallets
                        .firstOrNull { it.wallet.id == conditionWalletId }
                        ?.wallet?.name ?: anyLabel,
                    onClick = { picker = "condWallet" }
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_amount_op),
                    value = amountOpLabel(amountOp),
                    onClick = { picker = "amountOp" }
                )
                if (amountOp != "ANY") {
                    LifeTextField(
                        value = amountMinText,
                        onValueChange = { amountMinText = it },
                        label = stringResource(R.string.rules_amount_min),
                        decimal = true
                    )
                }
                if (amountOp == "BETWEEN") {
                    LifeTextField(
                        value = amountMaxText,
                        onValueChange = { amountMaxText = it },
                        label = stringResource(R.string.rules_amount_max),
                        decimal = true
                    )
                }
                LifeTextField(
                    value = noteContains,
                    onValueChange = { noteContains = it },
                    label = stringResource(R.string.rules_note_contains)
                )
                LifeTextField(
                    value = payeeContains,
                    onValueChange = { payeeContains = it },
                    label = stringResource(R.string.rules_payee_contains)
                )
                Text(
                    text = stringResource(R.string.rules_then),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_action_category),
                    value = categories
                        .firstOrNull { it.id == actionCategoryId }
                        ?.displayName(bangla) ?: noneLabel,
                    onClick = { picker = "actionCategory" }
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_action_label),
                    value = labels.firstOrNull { it.id == actionLabelId }
                        ?.name ?: noneLabel,
                    onClick = { picker = "actionLabel" }
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_action_wallet),
                    value = wallets
                        .firstOrNull { it.wallet.id == actionWalletId }
                        ?.wallet?.name ?: noneLabel,
                    onClick = { picker = "actionWallet" }
                )
                LifeTextField(
                    value = actionNote,
                    onValueChange = { actionNote = it },
                    label = stringResource(R.string.rules_action_note)
                )
                LifePickerRow(
                    label = stringResource(R.string.rules_action_goal),
                    value = goals.firstOrNull { it.goal.id == actionGoalId }
                        ?.goal?.name ?: noneLabel,
                    onClick = { picker = "actionGoal" }
                )
                if (actionGoalId != null) {
                    LifeTextField(
                        value = goalPercentText,
                        onValueChange = { goalPercentText = it },
                        label = stringResource(R.string.rules_goal_percent),
                        decimal = true
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.rules_test),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LifeTextField(
                    value = testAmount,
                    onValueChange = { testAmount = it },
                    label = stringResource(R.string.rules_test_amount),
                    decimal = true
                )
                LifeTextField(
                    value = testNote,
                    onValueChange = { testNote = it },
                    label = stringResource(R.string.rules_test_note)
                )
                OutlinedButton(
                    onClick = {
                        val rule = buildRule().toRuleSpec()
                        val amount = parseAmountMinor(testAmount, "BDT") ?: 0L
                        testResult = MagicRuleEngine.matches(
                            rule,
                            RuleInput(
                                type = conditionType ?: "EXPENSE",
                                amountMinor = amount,
                                walletId = conditionWalletId,
                                categoryId = conditionCategoryId,
                                note = testNote,
                                payeeText = testNote
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.rules_test_run)) }
                testResult?.let { matched ->
                    Text(
                        text = stringResource(
                            if (matched) {
                                R.string.rules_test_match
                            } else {
                                R.string.rules_test_no_match
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (matched) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
                LifeErrorText(error)

            }
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Button(
                    enabled = !saving,
                    onClick = {
                        val rule = buildRule()
                        val problem = MagicRuleEngine
                            .validate(rule.toRuleSpec())
                        if (name.isBlank() || problem != null) {
                            error = invalidMessage
                        } else {
                            saving = true
                            error = null
                            onSave(rule) { ok ->
                                saving = false
                                if (!ok) error = failedMessage
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            }
        }
        }
    }

    val amountOpLabels = listOf("ANY", "GT", "GTE", "LT", "LTE", "EQ", "BETWEEN").associateWith { amountOpLabel(it) }
    when (picker) {
        "type" -> PickerDialog(
            title = stringResource(R.string.rules_condition_type),
            items = listOf<String?>(null, "EXPENSE", "INCOME", "TRANSFER"),
            itemLabel = { it?.let { type -> typeLabels[type] } ?: anyLabel },
            onDismiss = { picker = null },
            onPick = {
                conditionType = it
                picker = null
            }
        )
        "amountOp" -> PickerDialog(
            title = stringResource(R.string.rules_amount_op),
            items = listOf("ANY", "GT", "GTE", "LT", "LTE", "EQ", "BETWEEN"),
            itemLabel = { amountOpLabels[it] ?: it },
            onDismiss = { picker = null },
            onPick = {
                amountOp = it
                picker = null
            }
        )
        "condCategory", "actionCategory" -> PickerDialog(
            title = stringResource(R.string.category),
            items = listOf<Pair<String, String?>>(anyLabel to null) +
                categories.map { it.displayName(bangla) to it.id },
            itemLabel = { it.first },
            onDismiss = { picker = null },
            onPick = { picked ->
                if (picker == "condCategory") {
                    conditionCategoryId = picked.second
                } else {
                    actionCategoryId = picked.second
                }
                picker = null
            }
        )
        "condWallet", "actionWallet" -> PickerDialog(
            title = stringResource(R.string.wallet),
            items = listOf<Pair<String, String?>>(anyLabel to null) +
                wallets.map { it.wallet.name to it.wallet.id },
            itemLabel = { it.first },
            onDismiss = { picker = null },
            onPick = { picked ->
                if (picker == "condWallet") {
                    conditionWalletId = picked.second
                } else {
                    actionWalletId = picked.second
                }
                picker = null
            }
        )
        "actionLabel" -> PickerDialog(
            title = stringResource(R.string.rules_action_label),
            items = listOf<Pair<String, String?>>(noneLabel to null) +
                labels.map { it.name to it.id },
            itemLabel = { it.first },
            onDismiss = { picker = null },
            onPick = { picked ->
                actionLabelId = picked.second
                picker = null
            }
        )
        "actionGoal" -> PickerDialog(
            title = stringResource(R.string.rules_action_goal),
            items = listOf<Pair<String, String?>>(noneLabel to null) +
                goals.map { it.goal.name to it.goal.id },
            itemLabel = { it.first },
            onDismiss = { picker = null },
            onPick = { picked ->
                actionGoalId = picked.second
                picker = null
            }
        )
    }
}

@Composable
private fun amountOpLabel(op: String): String = stringResource(
    when (op) {
        "GT" -> R.string.rules_amount_gt
        "GTE" -> R.string.rules_amount_gte
        "LT" -> R.string.rules_amount_lt
        "LTE" -> R.string.rules_amount_lte
        "EQ" -> R.string.rules_amount_eq
        "BETWEEN" -> R.string.rules_amount_between
        else -> R.string.rules_amount_any
    }
)

@Composable
private fun ruleTypeLabel(type: String): String = stringResource(
    when (type) {
        "INCOME" -> R.string.income
        "TRANSFER" -> R.string.transfer
        else -> R.string.expense
    }
)
