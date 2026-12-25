package com.hisabnest.app.ui.onboarding

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Currencies
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.prefs.ALL_DASHBOARD_CARDS
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.ThemeMode
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.notifications.Notifier
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.walletIconKey
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * First-launch onboarding (kit 5.1). Shown only when there are no
 * wallets and onboarding was never finished; existing users skip it
 * entirely (see OnboardingPolicy) and a Skip button means nobody is
 * ever forced through it.
 *
 * Steps: value slides, profile (name/currency/language/theme), first
 * wallet, guest + notification rationale, dashboard cards, terms and
 * consent, success. Guest is the default path; the optional
 * account sign-in lives in Settings (M8), never forced here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    financeViewModel: FinanceViewModel,
    onFinished: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var slide by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(settings.profileName) }
    var currency by rememberSaveable { mutableStateOf(settings.mainCurrency) }
    var walletName by rememberSaveable { mutableStateOf("") }
    var walletType by rememberSaveable { mutableStateOf("CASH") }
    var openingText by rememberSaveable { mutableStateOf("") }
    var walletCreated by rememberSaveable { mutableStateOf(false) }
    var walletSaving by rememberSaveable { mutableStateOf(false) }
    var walletError by rememberSaveable { mutableStateOf<String?>(null) }
    val enterValidAmount = stringResource(R.string.enter_valid_amount)
    val actionFailed = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.name_required)
    var selectedCards by rememberSaveable {
        mutableStateOf(settings.dashboardCards.joinToString(","))
    }
    var consentAnalytics by rememberSaveable {
        mutableStateOf(settings.consentAnalytics)
    }
    var consentAds by rememberSaveable { mutableStateOf(settings.consentAds) }
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }

    val totalSteps = 7
    val context = LocalContext.current
    var notificationsGranted by remember {
        mutableStateOf(Notifier.canPost(context))
    }
    var reminderCardDismissed by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        mainViewModel.setNotificationRationaleSeen(true)
    }
    // Granting in system settings must also refresh the card.
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            notificationsGranted = Notifier.canPost(context)
        }
    }

    fun finish() {
        mainViewModel.setOnboardingDone(true)
        onFinished()
    }

    fun skipAll() {
        // Skipping still records what was already chosen, including
        // dashboard cards and consents picked on later steps (both
        // start from the stored settings, so this is safe at any
        // step, and Skip on the terms step keeps those choices).
        if (name.isNotBlank()) mainViewModel.setProfileName(name)
        mainViewModel.setMainCurrency(currency)
        mainViewModel.setDashboardCards(
            selectedCards.split(",").filter { it.isNotBlank() }
        )
        mainViewModel.setConsents(consentAnalytics, consentAds)
        finish()
    }

    BackHandler(enabled = step > 0 || slide > 0) {
        when {
            step == 0 && slide > 0 -> slide--
            step > 0 -> step--
        }
    }

    // Tablet / landscape: cap the form column at 640dp, centred.
    val onboardingSidePadding = maxOf(
        20, (LocalConfiguration.current.screenWidthDp - 640) / 2
    ).dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Edge-to-edge: keep the step label and Skip below the
            // status bar so Skip is not under the notification
            // shade swipe area, and keep the Back/Next row above
            // the system navigation buttons (screenshot
            // 2026-12-22: Next sat under the 3-button bar).
            // Onboarding is outside the NavHost screen() wrapper,
            // so it must inset itself like that wrapper does.
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = onboardingSidePadding, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.onboarding_step, step + 1, totalSteps),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (step < totalSteps - 1) {
                TextButton(
                    onClick = { skipAll() },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // Progress bar
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(totalSteps) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (index <= step) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScrollWithCue()
                .padding(top = 24.dp)
        ) {
            when (step) {
                0 -> ValueSlides(slide = slide)
                1 -> {
                    StepTitle(
                        stringResource(R.string.onboarding_profile_title),
                        stringResource(R.string.onboarding_profile_body)
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.profile_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = {
                            Text(stringResource(R.string.profile_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (name.isBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.name_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    ChoiceRow(
                        label = stringResource(R.string.main_currency),
                        value = currency + " · " +
                            Currencies.of(currency).displayName,
                        onClick = { showCurrencyPicker = true }
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.language),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Effective language from the configuration:
                        // with no app locale set, system language wins.
                        val isBangla = isBanglaLocale()
                        FilterChip(
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                            selected = !isBangla,
                            onClick = {
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags("en")
                                )
                            },
                            label = {
                                Text(stringResource(R.string.language_english), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        )
                        FilterChip(
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                            selected = isBangla,
                            onClick = {
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags("bn")
                                )
                            },
                            label = {
                                Text(stringResource(R.string.language_bangla), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.theme),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                                selected = settings.themeMode == mode,
                                onClick = { mainViewModel.setThemeMode(mode) },
                                label = {
                                    Text(
                                        stringResource(
                                            when (mode) {
                                                ThemeMode.SYSTEM ->
                                                    R.string.theme_system
                                                ThemeMode.LIGHT ->
                                                    R.string.theme_light
                                                ThemeMode.DARK ->
                                                    R.string.theme_dark
                                            }
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
                2 -> {
                    StepTitle(
                        stringResource(R.string.onboarding_wallet_title),
                        stringResource(R.string.onboarding_wallet_body)
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = walletName,
                        onValueChange = {
                            walletName = it
                            walletError = null
                        },
                        enabled = !walletCreated && !walletSaving,
                        label = { Text(stringResource(R.string.wallet_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = {
                            Text(
                                stringResource(
                                    R.string.onboarding_wallet_name_hint
                                ), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            "CASH" to R.string.wallet_type_cash,
                            "MFS" to R.string.wallet_type_mfs,
                            "BANK" to R.string.wallet_type_bank
                        ).forEach { (type, labelRes) ->
                            FilterChip(
                                modifier = Modifier.weight(1f).heightIn(min = Sizes.ChipHeight),
                                selected = walletType == type,
                                enabled = !walletCreated && !walletSaving,
                                onClick = { walletType = type },
                                label = { Text(stringResource(labelRes), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = {
                            openingText = it
                            walletError = null
                        },
                        enabled = !walletCreated && !walletSaving,
                        isError = walletError == enterValidAmount,
                        label = {
                            Text(
                                stringResource(R.string.opening_balance) +
                                    " (" + currency + ")", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (walletError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = walletError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (walletCreated) {
                        // The wallet already exists; editing here
                        // would silently do nothing, so the fields
                        // are locked. It can be edited in Wallets.
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.saved_message),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
                3 -> {
                    StepTitle(
                        stringResource(R.string.onboarding_guest_title),
                        stringResource(R.string.onboarding_guest_body)
                    )
                    Spacer(Modifier.height(20.dp))
                    if (notificationsGranted) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
        border = cardBorder()
    ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            R.string.reminders_on_title
                                        ),
                                        style = MaterialTheme.typography
                                            .titleSmall
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.reminders_on_body
                                        ),
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (!reminderCardDismissed) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
        border = cardBorder()
    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.notification_permission_title
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.notification_permission_message
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Button(contentPadding = Sizes.ButtonPadding, onClick = {
                                        if (Build.VERSION.SDK_INT >= 33) {
                                            permissionLauncher.launch(
                                                Manifest.permission
                                                    .POST_NOTIFICATIONS
                                            )
                                        } else {
                                            notificationsGranted = true
                                            mainViewModel
                                                .setNotificationRationaleSeen(
                                                    true
                                                )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                                ) {
                                    Text(
                                        stringResource(
                                            R.string.allow_notifications
                                        )
                                    , maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                        reminderCardDismissed = true
                                        mainViewModel
                                            .setNotificationRationaleSeen(true)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                                ) {
                                    Text(stringResource(R.string.not_now), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    }
                }
                4 -> {
                    StepTitle(
                        stringResource(R.string.onboarding_dashboard_title),
                        stringResource(R.string.onboarding_dashboard_body)
                    )
                    Spacer(Modifier.height(12.dp))
                    val selected = selectedCards.split(",")
                        .filter { it.isNotBlank() }.toSet()
                    ALL_DASHBOARD_CARDS.forEachIndexed { index, card ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .pressToggleable(
                                    value = card in selected,
                                    role = Role.Switch,
                                    onValueChange = { checked ->
                                        val next = if (checked) {
                                            selected + card
                                        } else {
                                            selected - card
                                        }
                                        selectedCards = ALL_DASHBOARD_CARDS
                                            .filter { it in next }
                                            .joinToString(",")
                                    }
                                )
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(dashboardCardLabel(card)),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = card in selected,
                                onCheckedChange = null
                            )
                        }
                        if (index != ALL_DASHBOARD_CARDS.lastIndex) {
                            RowDivider()
                        }
                    }
                }
                5 -> {
                    StepTitle(
                        stringResource(R.string.onboarding_terms_title),
                        stringResource(R.string.onboarding_terms_body)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.privacy_summary_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.privacy_summary_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.terms_summary_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    ConsentRow(
                        title = stringResource(R.string.consent_analytics),
                        caption = stringResource(
                            R.string.consent_analytics_caption
                        ),
                        checked = consentAnalytics,
                        onCheckedChange = { consentAnalytics = it }
                    )
                    ConsentRow(
                        title = stringResource(R.string.consent_ads),
                        caption = stringResource(R.string.consent_ads_caption),
                        checked = consentAds,
                        // No ads in this version: shown for honesty
                        // but not changeable; the stored value is
                        // passed through unchanged.
                        enabled = false,
                        onCheckedChange = { consentAds = it }
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    StepTitle(
                        stringResource(R.string.onboarding_done_title),
                        stringResource(R.string.onboarding_done_body)
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0 || slide > 0) {
                OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                        when {
                            step == 0 && slide > 0 -> slide--
                            step > 0 -> step--
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                ) {
                    Text(
                        stringResource(R.string.back),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (step == 2 && !walletCreated) {
                OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = { step++ },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                ) {
                    Text(
                        stringResource(R.string.onboarding_add_later),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(contentPadding = Sizes.ButtonPadding, onClick = {
                    when (step) {
                        0 -> if (slide < 3) slide++ else step++
                        1 -> {
                            mainViewModel.setProfileName(name)
                            mainViewModel.setMainCurrency(currency)
                            step++
                        }
                        2 -> {
                            if (walletCreated) {
                                step++
                            } else if (walletName.isBlank()) {
                                walletError = nameRequired
                            } else {
                                val opening = if (openingText.isBlank()) {
                                    0L
                                } else {
                                    runCatching {
                                        Money.parse(openingText, currency)
                                            .minor
                                    }.getOrNull()
                                }
                                if (opening == null) {
                                    // Never silently turn a typed
                                    // balance into 0.
                                    walletError = enterValidAmount
                                } else if (!walletSaving) {
                                    walletSaving = true
                                    walletError = null
                                    val now = System.currentTimeMillis()
                                    financeViewModel.saveWallet(
                                        WalletEntity(
                                            id = "",
                                            name = walletName.trim(),
                                            type = walletType,
                                            currency = currency,
                                            icon = walletIconKey(walletType),
                                            colorHex = "#0F6B5B",
                                            openingBalanceMinor = opening,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    ) { ok ->
                                        walletSaving = false
                                        if (ok) {
                                            walletCreated = true
                                            step++
                                        } else {
                                            walletError = actionFailed
                                        }
                                    }
                                }
                            }
                        }
                        3 -> step++
                        4 -> {
                            // All cards off is a real choice and is
                            // stored as-is, not forced back on.
                            mainViewModel.setDashboardCards(
                                selectedCards.split(",")
                                    .filter { it.isNotBlank() }
                            )
                            step++
                        }
                        5 -> {
                            mainViewModel.setConsents(
                                consentAnalytics, consentAds
                            )
                            step++
                        }
                        else -> finish()
                    }
                },
                enabled = (step != 1 || name.isNotBlank()) && !walletSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.ButtonHeight)
            ) {
                Text(
                    text = stringResource(
                        when (step) {
                            3 -> R.string.continue_as_guest
                            5 -> R.string.onboarding_agree
                            6 -> R.string.start_using
                            else -> R.string.onboarding_next
                        }
                    ),
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            current = currency,
            onDismiss = { showCurrencyPicker = false },
            onPick = {
                currency = it
                showCurrencyPicker = false
            }
        )
    }
}

@Composable
private fun ValueSlides(slide: Int) {
    val slides = listOf(
        Triple(
            Icons.Filled.AccountBalanceWallet,
            R.string.onboarding_track_title,
            R.string.onboarding_track_body
        ),
        Triple(
            Icons.Filled.BarChart,
            R.string.onboarding_budget_title,
            R.string.onboarding_budget_body
        ),
        Triple(
            Icons.Filled.AutoAwesome,
            R.string.onboarding_automate_title,
            R.string.onboarding_automate_body
        ),
        Triple(
            Icons.Filled.Lock,
            R.string.onboarding_ai_title,
            R.string.onboarding_ai_body
        )
    )
    val (icon, titleRes, bodyRes) = slides[slide.coerceIn(0, slides.lastIndex)]
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(24.dp))
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.onboarding_welcome),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(titleRes),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(bodyRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(slides.size) { index ->
                Box(
                    modifier = Modifier
                        .size(if (index == slide) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (index == slide) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun StepTitle(title: String, body: String) {
    Text(
        text = title,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ChoiceRow(label: String, value: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick),
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier.heightIn(min = Sizes.ListRowHeight).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConsentRow(
    title: String,
    caption: String,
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
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
fun CurrencyPickerDialog(
    current: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(query) {
        Currencies.all.filter {
            query.isBlank() ||
                it.code.contains(query, ignoreCase = true) ||
                it.displayName.contains(query, ignoreCase = true)
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_currency), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search_currency), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                CuedLazyColumn(modifier = Modifier.heightIn(max = 360.dp), showScrollbar = false) {
                    itemsIndexed(filtered, key = { _, it -> it.code }, contentType = { _, _ -> "filtered" }) { index, info ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable { onPick(info.code) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = info.code,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(64.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = info.displayName,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (info.code == current) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (index != filtered.lastIndex) RowDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

fun dashboardCardLabel(card: String): Int = when (card) {
    "budget" -> R.string.dashboard_card_budget
    "forecast" -> R.string.dashboard_card_forecast
    "health" -> R.string.dashboard_card_health
    "top_categories" -> R.string.dashboard_card_top_categories
    "cash_flow" -> R.string.dashboard_card_cash_flow
    "weekend_cap" -> R.string.dashboard_card_weekend_cap
    "debts" -> R.string.dashboard_card_debts
    "consumables" -> R.string.dashboard_consumables
    "investments" -> R.string.dashboard_investments
    "shopping" -> R.string.dashboard_shopping
    "warranty" -> R.string.dashboard_warranty
    else -> R.string.dashboard_card_budget
}
