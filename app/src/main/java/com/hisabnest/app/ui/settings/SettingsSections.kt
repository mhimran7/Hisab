package com.hisabnest.app.ui.settings

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.dividerColor


import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Currencies
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.domain.LockoutPolicy
import com.hisabnest.app.security.BiometricAvailability
import com.hisabnest.app.security.BiometricHelper
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.onboarding.CurrencyPickerDialog
import com.hisabnest.app.ui.security.PinDots
import com.hisabnest.app.ui.security.PinKeypad
import com.hisabnest.app.ui.security.PinMessage
import com.hisabnest.app.widgets.BalanceWidgetProvider
import com.hisabnest.app.widgets.QuickAddWidgetProvider
import kotlinx.coroutines.delay
import com.hisabnest.app.ui.common.AppAlertDialog

// ---------------------------------------------------------------------
// Shared row building blocks for the M7 settings sections.
// ---------------------------------------------------------------------

@Composable
internal fun SectionTitle(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
internal fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column { content() }
    }
}

@Composable
internal fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp),
        color = dividerColor()
    )
}

@Composable
internal fun NavRow(
    icon: ImageVector,
    title: String,
    value: String = "",
    caption: String? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .then(if (onClick != null) Modifier.pressClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Info-only rows (no click) use a muted icon chip so they do
        // not look tappable next to real navigation rows.
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (onClick != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (onClick != null) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Spacer(Modifier.width(12.dp))
        // Long values (e.g. support email, wallet name) stack under
        // the title at full width; short values stay on the right.
        val stackValue = value.length > 14
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (stackValue) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (value.isNotBlank() && !stackValue) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                modifier = Modifier.widthIn(max = 96.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun ToggleRow(
    icon: ImageVector,
    title: String,
    caption: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressToggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

// ---------------------------------------------------------------------
// Profile (M7)
// ---------------------------------------------------------------------

@Composable
fun ProfileSection(
    settings: AppSettings,
    mainViewModel: MainViewModel
) {
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var nameDraft by rememberSaveable(settings.profileName) {
        mutableStateOf(settings.profileName)
    }

    SectionTitle(stringResource(R.string.profile))
    SectionCard {
        NavRow(
            icon = Icons.Filled.AccountCircle,
            title = stringResource(R.string.profile_name),
            value = settings.profileName.ifBlank {
                stringResource(R.string.your_name_placeholder)
            },
            caption = stringResource(R.string.profile_name_hint),
            onClick = {
                nameDraft = settings.profileName
                showNameDialog = true
            }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.AttachMoney,
            title = stringResource(R.string.main_currency),
            value = settings.mainCurrency + " · " +
                Currencies.of(settings.mainCurrency).displayName,
            onClick = { showCurrencyPicker = true }
        )
    }

    if (showNameDialog) {
        AppAlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text(stringResource(R.string.profile_name)) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        mainViewModel.setProfileName(nameDraft)
                        showNameDialog = false
                    },
                    enabled = nameDraft.isNotBlank()
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showNameDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            current = settings.mainCurrency,
            onDismiss = { showCurrencyPicker = false },
            onPick = {
                mainViewModel.setMainCurrency(it)
                showCurrencyPicker = false
            }
        )
    }
}

// ---------------------------------------------------------------------
// Security (M7, kit 5.21)
// ---------------------------------------------------------------------

private enum class PinFlow { SET, CHANGE, DISABLE }

@Composable
fun SecuritySection(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val hasPin by mainViewModel.hasPin.collectAsStateWithLifecycle()
    val lockoutUntil by mainViewModel.pinLockoutUntil.collectAsStateWithLifecycle()
    var flow by rememberSaveable { mutableStateOf<PinFlow?>(null) }
    var showTimeoutDialog by rememberSaveable { mutableStateOf(false) }

    val pinSetMessage = stringResource(R.string.pin_set_success)
    val lockOffMessage = stringResource(R.string.lock_turned_off)
    var biometricAvailability by remember {
        mutableStateOf(BiometricHelper.availability(context))
    }
    // Enrolling a fingerprint in system settings must refresh this.
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            biometricAvailability = BiometricHelper.availability(context)
        }
    }

    SectionTitle(stringResource(R.string.security))
    SectionCard {
        NavRow(
            icon = Icons.Filled.Lock,
            title = stringResource(R.string.app_lock),
            value = "",
            caption = stringResource(
                if (settings.appLockEnabled && hasPin) {
                    R.string.app_lock_on_caption
                } else {
                    R.string.app_lock_off_caption
                }
            ),
            // Single entry point: tap sets the PIN when off and
            // changes it when on (no separate Set/Change PIN row).
            onClick = { flow = if (hasPin) PinFlow.CHANGE else PinFlow.SET }
        )
        if (hasPin) {
            SectionDivider()
            NavRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.turn_off_lock),
                onClick = { flow = PinFlow.DISABLE }
            )
        }
        SectionDivider()
        ToggleRow(
            icon = Icons.Filled.Fingerprint,
            title = stringResource(R.string.biometric_unlock),
            caption = if (biometricAvailability ==
                BiometricAvailability.AVAILABLE
            ) {
                stringResource(R.string.biometric_unlock_caption)
            } else {
                stringResource(
                    BiometricHelper.availabilityMessageRes(
                        biometricAvailability
                    )
                )
            },
            checked = settings.biometricEnabled && hasPin,
            enabled = hasPin &&
                biometricAvailability == BiometricAvailability.AVAILABLE,
            onCheckedChange = { mainViewModel.setBiometricEnabled(it) }
        )
        SectionDivider()
        ToggleRow(
            icon = Icons.Filled.Lock,
            title = stringResource(R.string.device_credential),
            caption = stringResource(R.string.device_credential_caption),
            checked = settings.deviceCredentialEnabled && hasPin,
            enabled = hasPin,
            onCheckedChange = { mainViewModel.setDeviceCredentialEnabled(it) }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Timer,
            title = stringResource(R.string.lock_timeout),
            value = stringResource(
                when (settings.lockTimeoutSeconds) {
                    30 -> R.string.lock_after_30s
                    60 -> R.string.lock_after_1m
                    300 -> R.string.lock_after_5m
                    else -> R.string.lock_immediately
                }
            ),
            onClick = { showTimeoutDialog = true }
        )
        SectionDivider()
        ToggleRow(
            icon = Icons.Filled.VisibilityOff,
            title = stringResource(R.string.hide_balances_setting),
            caption = stringResource(R.string.hide_balances_caption),
            checked = settings.hideBalance,
            onCheckedChange = { mainViewModel.setHideBalance(it) }
        )
        SectionDivider()
        ToggleRow(
            icon = Icons.Filled.PrivacyTip,
            title = stringResource(R.string.block_screenshots),
            caption = stringResource(R.string.block_screenshots_caption),
            checked = settings.blockScreenshots,
            onCheckedChange = { mainViewModel.setBlockScreenshots(it) }
        )
        SectionDivider()
        Text(
            text = stringResource(R.string.security_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }

    if (showTimeoutDialog) {
        val options = listOf(
            0 to R.string.lock_immediately,
            30 to R.string.lock_after_30s,
            60 to R.string.lock_after_1m,
            300 to R.string.lock_after_5m
        )
        AppAlertDialog(
            onDismissRequest = { showTimeoutDialog = false },
            title = { Text(stringResource(R.string.lock_timeout)) },
            text = {
                Column {
                    options.forEachIndexed { index, (seconds, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    mainViewModel.setLockTimeoutSeconds(seconds)
                                    showTimeoutDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (settings.lockTimeoutSeconds == seconds) {
                                Text(
                                    text = "✓",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (index != options.lastIndex) RowDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showTimeoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    flow?.let { currentFlow ->
        PinFlowDialog(
            flow = currentFlow,
            currentPinLength = settings.pinLength,
            lockoutUntil = lockoutUntil,
            onVerifyPin = mainViewModel::verifyPin,
            onDismiss = { flow = null },
            onSetPin = { pin ->
                mainViewModel.setPin(pin) { ok ->
                    if (ok) onMessage(pinSetMessage)
                }
                flow = null
            },
            onDisablePin = {
                mainViewModel.disablePin { ok ->
                    if (ok) onMessage(lockOffMessage)
                }
                flow = null
            }
        )
    }
}

/**
 * Set / change / disable PIN dialog. Change and disable first verify
 * the current PIN (counting toward lockout); set and change then ask
 * for the new PIN twice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinFlowDialog(
    flow: PinFlow,
    currentPinLength: Int,
    lockoutUntil: Long,
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit
) {
    // stage: 0 = current PIN, 1 = new PIN, 2 = confirm new PIN
    var stage by rememberSaveable(flow) {
        mutableStateOf(if (flow == PinFlow.SET) 1 else 0)
    }
    var length by rememberSaveable(flow) {
        mutableStateOf(if (flow == PinFlow.SET) 4 else currentPinLength)
    }
    var entered by remember(flow, stage) { mutableStateOf("") }
    var firstPin by remember(flow) { mutableStateOf("") }
    var error by rememberSaveable(flow) { mutableStateOf<String?>(null) }
    // Wrong-PIN feedback: red shaking dots held briefly, then cleared.
    var pinError by remember(flow) { mutableStateOf(false) }
    var shakeKey by remember(flow) { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val wrongMessage = stringResource(R.string.pin_wrong)
    val mismatchMessage = stringResource(R.string.pin_mismatch)
    val lockoutRemaining = LockoutPolicy.remainingMillis(lockoutUntil, now)
    val lockedOut = lockoutRemaining > 0L

    LaunchedEffect(lockoutUntil) {
        while (LockoutPolicy.isLockedOut(lockoutUntil, System.currentTimeMillis())) {
            now = System.currentTimeMillis()
            delay(500L)
        }
        now = System.currentTimeMillis()
    }

    LaunchedEffect(pinError) {
        if (pinError) {
            delay(700L)
            entered = ""
            pinError = false
        }
    }

    val titleRes = when {
        stage == 0 -> R.string.enter_current_pin
        stage == 1 -> R.string.enter_new_pin
        else -> R.string.confirm_pin
    }
    val activeLength = if (stage == 0) currentPinLength else length

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when (flow) {
                        PinFlow.SET -> R.string.set_pin
                        PinFlow.CHANGE -> R.string.change_pin
                        PinFlow.DISABLE -> R.string.turn_off_lock
                    }
                )
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (stage == 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                            selected = length == 4,
                            onClick = {
                                length = 4
                                entered = ""
                            },
                            label = {
                                Text(
                                    stringResource(R.string.pin_digits_4),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        FilterChip(
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                            selected = length == 6,
                            onClick = {
                                length = 6
                                entered = ""
                            },
                            label = {
                                Text(
                                    stringResource(R.string.pin_digits_6),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                PinDots(
                    entered = entered.length,
                    length = activeLength,
                    error = pinError,
                    shakeKey = shakeKey
                )
                PinMessage(
                    text = when {
                        lockedOut -> stringResource(
                            R.string.pin_lockout_wait,
                            formatWait(lockoutRemaining)
                        )
                        else -> error
                    }
                )
                PinKeypad(
                    enabled = !lockedOut && !pinError,
                    onDigit = { digit ->
                        if (!pinError && entered.length < activeLength) {
                            error = null
                            entered += digit
                            if (entered.length == activeLength) {
                                val pin = entered
                                when (stage) {
                                    0 -> {
                                        if (onVerifyPin(pin)) {
                                            entered = ""
                                            if (flow == PinFlow.DISABLE) {
                                                onDisablePin()
                                            } else {
                                                stage = 1
                                            }
                                        } else {
                                            pinError = true
                                            shakeKey++
                                            error = wrongMessage
                                            now = System.currentTimeMillis()
                                        }
                                    }
                                    1 -> {
                                        entered = ""
                                        firstPin = pin
                                        stage = 2
                                    }
                                    else -> {
                                        if (pin == firstPin) {
                                            entered = ""
                                            onSetPin(pin)
                                        } else {
                                            pinError = true
                                            shakeKey++
                                            error = mismatchMessage
                                            firstPin = ""
                                            stage = 1
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (!pinError && entered.isNotEmpty()) {
                            entered = entered.dropLast(1)
                        }
                    }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

private fun formatWait(millis: Long): String {
    val totalSeconds = (millis + 999L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (minutes > 0) "%d:%02d".format(minutes, seconds) else "${seconds}s"
}

// ---------------------------------------------------------------------
// Widgets (M7, kit 5.20)
// ---------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsSection(
    settings: AppSettings,
    wallets: List<WalletWithBalance>,
    mainViewModel: MainViewModel,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showWalletDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    val requestedMessage = stringResource(R.string.widget_pin_requested)
    val unsupportedMessage = stringResource(R.string.widget_pin_unsupported)

    fun requestPin(provider: Class<*>) {
        val manager = AppWidgetManager.getInstance(context)
        val supported = manager.isRequestPinAppWidgetSupported
        val ok = supported && runCatching {
            manager.requestPinAppWidget(
                ComponentName(context, provider), null, null
            )
        }.getOrDefault(false)
        onMessage(if (ok) requestedMessage else unsupportedMessage)
    }

    SectionTitle(stringResource(R.string.widgets))
    SectionCard {
        Text(
            text = stringResource(R.string.widgets_caption),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        SectionDivider()
        ToggleRow(
            icon = Icons.Filled.Widgets,
            title = stringResource(R.string.widget_show_balance),
            caption = stringResource(R.string.widget_show_balance_caption),
            checked = settings.widgetShowBalance,
            onCheckedChange = { mainViewModel.setWidgetShowBalance(it) }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Widgets,
            title = stringResource(R.string.widget_wallet),
            value = wallets.firstOrNull {
                it.wallet.id == settings.widgetWalletId
            }?.wallet?.name ?: stringResource(R.string.widget_all_wallets),
            onClick = { showWalletDialog = true }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Widgets,
            title = stringResource(R.string.widget_theme),
            value = stringResource(
                when (settings.widgetTheme) {
                    "LIGHT" -> R.string.theme_light
                    "DARK" -> R.string.theme_dark
                    else -> R.string.theme_system
                }
            ),
            onClick = { showThemeDialog = true }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Widgets,
            title = stringResource(R.string.widget_add_balance),
            onClick = { requestPin(BalanceWidgetProvider::class.java) }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Widgets,
            title = stringResource(R.string.widget_add_quick),
            onClick = { requestPin(QuickAddWidgetProvider::class.java) }
        )
    }

    if (showWalletDialog) {
        AppAlertDialog(
            onDismissRequest = { showWalletDialog = false },
            title = { Text(stringResource(R.string.widget_wallet)) },
            text = {
                Column(
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ListRowHeight)
                            .clickable {
                                mainViewModel.setWidgetWalletId("")
                                showWalletDialog = false
                            }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.widget_all_wallets),
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.widgetWalletId.isBlank()) {
                            Text(
                                text = "✓",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    RowDivider()
                    wallets.forEachIndexed { index, walletWithBalance ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    mainViewModel.setWidgetWalletId(
                                        walletWithBalance.wallet.id
                                    )
                                    showWalletDialog = false
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = walletWithBalance.wallet.name,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (settings.widgetWalletId ==
                                walletWithBalance.wallet.id
                            ) {
                                Text(
                                    text = "✓",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (index != wallets.lastIndex) RowDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showWalletDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showThemeDialog) {
        val options = listOf(
            "SYSTEM" to R.string.theme_system,
            "LIGHT" to R.string.theme_light,
            "DARK" to R.string.theme_dark
        )
        AppAlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.widget_theme)) },
            text = {
                Column {
                    options.forEachIndexed { index, (theme, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    mainViewModel.setWidgetTheme(theme)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (settings.widgetTheme == theme) {
                                Text(
                                    text = "✓",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (index != options.lastIndex) RowDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

// ---------------------------------------------------------------------
// About / privacy / reset (M7)
// ---------------------------------------------------------------------

@Composable
fun AboutSection(
    versionName: String,
    databaseReady: Boolean? = null,
    pinLength: Int,
    mainViewModel: MainViewModel,
    onMessage: (String) -> Unit,
    onResetDone: () -> Unit
) {
    val context = LocalContext.current
    val hasPin by mainViewModel.hasPin.collectAsStateWithLifecycle()
    val lockoutUntil by mainViewModel.pinLockoutUntil.collectAsStateWithLifecycle()
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    // reset stage: 0 closed, 1 list+type, 2 PIN (if set), 3 final confirm
    var resetStage by rememberSaveable { mutableIntStateOf(0) }
    var resetText by rememberSaveable { mutableStateOf("") }
    var pinEntered by remember { mutableStateOf("") }
    var pinError by rememberSaveable { mutableStateOf<String?>(null) }
    // Wrong-PIN feedback: red shaking dots held briefly, then cleared.
    var pinWrong by remember { mutableStateOf(false) }
    var pinShakeKey by remember { mutableIntStateOf(0) }
    val resetDoneMessage = stringResource(R.string.reset_done)
    val actionFailedMessage = stringResource(R.string.action_failed)
    val emailMissingMessage = stringResource(
        R.string.email_app_missing, "imlab7877@gmail.com"
    )
    var resetting by rememberSaveable { mutableStateOf(false) }
    val wrongMessage = stringResource(R.string.pin_wrong)
    val resetWord = stringResource(R.string.reset_word)

    SectionTitle(stringResource(R.string.about))
    SectionCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Info,
            title = stringResource(R.string.version),
            value = versionName,
            onClick = null
        )
        SectionDivider()
        // Plain status only, not a setting: no click, no chevron.
        NavRow(
            icon = Icons.Filled.Lock,
            title = stringResource(R.string.encrypted_database),
            value = stringResource(
                when (databaseReady) {
                    true -> R.string.database_ready
                    false -> R.string.database_unavailable
                    null -> R.string.database_checking
                }
            ),
            onClick = null
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.Email,
            title = stringResource(R.string.support_email),
            value = "imlab7877@gmail.com",
            onClick = {
                val emailFailed = runCatching {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_SENDTO,
                            Uri.parse("mailto:imlab7877@gmail.com")
                        )
                    )
                }.isFailure
                if (emailFailed) onMessage(emailMissingMessage)
            }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.PrivacyTip,
            title = stringResource(R.string.privacy),
            caption = stringResource(R.string.privacy_summary_title),
            onClick = { showPrivacy = true }
        )
        SectionDivider()
        NavRow(
            icon = Icons.Filled.DeleteForever,
            title = stringResource(R.string.reset_app),
            caption = stringResource(R.string.reset_caption),
            onClick = {
                resetText = ""
                pinEntered = ""
                pinError = null
                resetStage = 1
            }
        )
    }

    if (showPrivacy) {
        AppAlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.privacy_summary_title)) },
            text = {
                Column(
                ) {
                    Text(stringResource(R.string.privacy_summary_body))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.terms_summary_body))
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showPrivacy = false }) {
                    Text(stringResource(R.string.confirm))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    when (resetStage) {
        1 -> AppAlertDialog(
            onDismissRequest = { resetStage = 0 },
            title = { Text(stringResource(R.string.reset_title)) },
            text = {
                Column(
                ) {
                    Text(stringResource(R.string.reset_body))
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = resetText,
                        onValueChange = { resetText = it },
                        label = { Text(stringResource(R.string.reset_type_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { resetStage = if (hasPin) 2 else 3 },
                    enabled = resetText.trim() == resetWord,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.delete_everything))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { resetStage = 0 }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
        2 -> {
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            val remaining = LockoutPolicy.remainingMillis(lockoutUntil, now)
            LaunchedEffect(lockoutUntil) {
                while (LockoutPolicy.isLockedOut(
                        lockoutUntil, System.currentTimeMillis()
                    )
                ) {
                    now = System.currentTimeMillis()
                    delay(500L)
                }
                now = System.currentTimeMillis()
            }
            LaunchedEffect(pinWrong) {
                if (pinWrong) {
                    delay(700L)
                    pinEntered = ""
                    pinWrong = false
                }
            }
            AppAlertDialog(
                onDismissRequest = { resetStage = 0 },
                title = { Text(stringResource(R.string.enter_current_pin)) },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PinDots(
                            entered = pinEntered.length,
                            length = pinLength,
                            error = pinWrong,
                            shakeKey = pinShakeKey
                        )
                        PinMessage(
                            text = when {
                                remaining > 0L -> stringResource(
                                    R.string.pin_lockout_wait,
                                    formatWait(remaining)
                                )
                                else -> pinError
                            }
                        )
                        PinKeypad(
                            enabled = remaining <= 0L && !pinWrong,
                            onDigit = { digit ->
                                if (!pinWrong && pinEntered.length < pinLength) {
                                    pinError = null
                                    pinEntered += digit
                                    if (pinEntered.length == pinLength) {
                                        val pin = pinEntered
                                        if (mainViewModel.verifyPin(pin)) {
                                            pinEntered = ""
                                            resetStage = 3
                                        } else {
                                            pinWrong = true
                                            pinShakeKey++
                                            pinError = wrongMessage
                                            now = System.currentTimeMillis()
                                        }
                                    }
                                }
                            },
                            onBackspace = {
                                if (!pinWrong && pinEntered.isNotEmpty()) {
                                    pinEntered = pinEntered.dropLast(1)
                                }
                            }
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { resetStage = 0 }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
        tonalElevation = Depth.DialogElevation
    )
        }
        3 -> AppAlertDialog(
            onDismissRequest = { if (!resetting) resetStage = 0 },
            title = { Text(stringResource(R.string.reset_final_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.reset_final_body))
                    if (resetting) {
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, enabled = !resetting,
                    onClick = {
                        resetting = true
                        mainViewModel.resetAllData { ok ->
                            resetting = false
                            if (ok) {
                                resetStage = 0
                                onMessage(resetDoneMessage)
                                onResetDone()
                            } else {
                                // Dialog stays open so the user can
                                // retry; nothing was silently lost.
                                onMessage(actionFailedMessage)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.delete_everything))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { resetStage = 0 },
                    enabled = !resetting
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}
