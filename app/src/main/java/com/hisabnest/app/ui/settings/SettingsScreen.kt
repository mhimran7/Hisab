package com.hisabnest.app.ui.settings

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.profiles.ProfilesSettingsSection

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.dividerColor

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.hisabnest.app.R
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.ThemeMode
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.ai.AiViewModel
import com.hisabnest.app.ui.automation.AutomationViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.notifications.Notifier
import com.hisabnest.app.notifications.ReminderScheduler
import com.hisabnest.app.ui.theme.HisabColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.hisabnest.app.ui.common.AppAlertDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    databaseReady: Boolean?,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentColorChange: (Int) -> Unit = {},
    onWallets: () -> Unit = {},
    onCategories: () -> Unit = {},
    onTemplates: () -> Unit = {},
    onTrash: () -> Unit = {},
    onRecalculate: () -> Unit = {},
    onCycleStartDayChange: (Int) -> Unit = {},
    onWeekStartDayChange: (Int) -> Unit = {},
    onBudgets: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onGoals: () -> Unit = {},
    onDps: () -> Unit = {},
    onDailyReminderEnabledChange: (Boolean) -> Unit = {},
    onDailyReminderTimeChange: (Int, Int) -> Unit = { _, _ -> },
    onBillRemindersEnabledChange: (Boolean) -> Unit = {},
    onBudgetAlertsEnabledChange: (Boolean) -> Unit = {},
    onGoalMilestoneEnabledChange: (Boolean) -> Unit = {},
    onNotificationRationaleSeen: (Boolean) -> Unit = {},
    onLoans: () -> Unit = {},
    onCards: () -> Unit = {},
    onEmi: () -> Unit = {},
    onCalculators: () -> Unit = {},
    onRebateFlatChange: (Boolean) -> Unit = {},
    onExport: () -> Unit = {},
    onBackup: () -> Unit = {},
    onImport: () -> Unit = {},
    onAccount: () -> Unit = {},
    onAi: () -> Unit = {},
    onConsumables: () -> Unit = {},
    onInvestments: () -> Unit = {},
    onShopping: () -> Unit = {},
    onInvoices: () -> Unit = {},
    onLoyalty: () -> Unit = {},
    onReceipts: () -> Unit = {},
    onContacts: () -> Unit = {},
    onPlaces: () -> Unit = {},
    onLabels: () -> Unit = {},
    onWarranty: () -> Unit = {},
    onAutomation: () -> Unit = {},
    mainViewModel: MainViewModel? = null,
    wallets: List<WalletWithBalance> = emptyList(),
    onMessage: (String) -> Unit = {},
    onResetDone: () -> Unit = {}
) {
    val context = LocalContext.current
    var openSection by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = openSection != null) { openSection = null }
    // No section fade/slide (user removed the fading effect
    // 2026-12-22): group pages replace the menu instantly, so
    // no menu icons/text linger over the new page.
    // Each group page (and the menu) keeps its own scroll position:
    // a shared state opened a group mid-page when the menu was
    // scrolled, hiding its header.
    val sectionScrollStates = remember {
        mutableMapOf<String, ScrollState>()
    }
    val sectionScrollState = sectionScrollStates.getOrPut(
        openSection ?: "menu"
    ) { ScrollState(0) }
    val versionName = rememberVersionName(context)
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showCycleDialog by rememberSaveable { mutableStateOf(false) }
    var showColourDialog by rememberSaveable { mutableStateOf(false) }
    var showDailyTimePicker by rememberSaveable { mutableStateOf(false) }
    var notificationsGranted by rememberSaveable {
        mutableStateOf(Notifier.canPost(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        onNotificationRationaleSeen(true)
    }
    var exactAlarmAllowed by remember {
        mutableStateOf(ReminderScheduler.exactAlarmAllowed(context))
    }
    // Returning from system settings (notification / exact-alarm
    // grants) must refresh these rows, not show stale state.
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            notificationsGranted = Notifier.canPost(context)
            exactAlarmAllowed =
                ReminderScheduler.exactAlarmAllowed(context)
        }
    }
    val exactAlarmFailedMessage = stringResource(R.string.action_failed)
    val dailyTimeText = remember(settings.dailyReminderHour, settings.dailyReminderMinute) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, settings.dailyReminderHour)
        cal.set(Calendar.MINUTE, settings.dailyReminderMinute)
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(cal.time)
    }

    // Effective language: when no app locale is set, the system
    // language applies, so read the configuration, not AppCompat.

    // Tablet / landscape: cap settings content at 720dp, centred.
    val settingsSidePadding = maxOf(
        16, (LocalConfiguration.current.screenWidthDp - 720) / 2
    ).dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(sectionScrollState)
            .padding(horizontal = settingsSidePadding, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(Sizes.IconButtonSize),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                IconButton(modifier = Modifier.size(Sizes.IconButtonSize), onClick = { if (openSection != null) openSection = null else onBack() }) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(
                    when (openSection) {
                        "profile" -> R.string.profile
                        "ai" -> R.string.settings_ai_automation
                        "life" -> R.string.life_section
                        "general" -> R.string.general
                        "security" -> R.string.security
                        "notifications" -> R.string.notifications
                        "data" -> R.string.data_section
                        "widgets" -> R.string.widgets
                        "about" -> R.string.about
                        else -> R.string.settings
                    }
                ),
                modifier = Modifier.weight(1f),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(16.dp))
        val accountEmail = remember(lifecycleState) {
            if (!com.hisabnest.app.cloud.FirebaseAvailability
                    .isReady(context)
            ) {
                null
            } else {
                runCatching {
                    com.google.firebase.auth.FirebaseAuth.getInstance()
                        .currentUser?.email
                }.getOrNull()
            }
        }
        if (openSection == null) {
            ProfileCard(
                profileName = settings.profileName,
                profilePhotoUrl = settings.profilePhotoUrl,
                accountEmail = accountEmail,
                onClick = { openSection = "profile" }
            )
        }

        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Person, stringResource(R.string.profile), stringResource(R.string.settings_profile_desc)) { openSection = "profile" }
        }
        if (openSection == "profile") {
        if (mainViewModel != null) {
            ProfileSection(settings = settings, mainViewModel = mainViewModel)
        }

        Spacer(Modifier.height(20.dp))
        ProfilesSettingsSection(onMessage = onMessage)

        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            SettingsRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.settings_account),
                value = accountEmail ?: stringResource(
                    if (com.hisabnest.app.cloud.FirebaseAvailability
                            .isReady(context)
                    ) {
                        R.string.settings_account_guest
                    } else {
                        R.string.settings_account_not_configured
                    }
                ),
                onClick = onAccount
            )
        }

        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.AutoAwesome, stringResource(R.string.settings_ai_automation), stringResource(R.string.settings_ai_automation_desc)) { openSection = "ai" }
        }
        if (openSection == "ai") {
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            val aiViewModel: AiViewModel = hiltViewModel()
            // Refresh on return from AI settings (key added/removed).
            val hasAiKey = remember(lifecycleState, settings.aiConsentGiven) {
                runCatching { aiViewModel.repository.hasApiKey() }
                    .getOrDefault(false)
            }
            SettingsRow(
                icon = Icons.Filled.AutoAwesome,
                title = stringResource(R.string.ai_hub_title),
                value = stringResource(
                    when {
                        hasAiKey && settings.aiConsentGiven ->
                            R.string.key_saved_label
                        hasAiKey -> R.string.consent_needed
                        else -> R.string.on_device_only_label
                    }
                ),
                onClick = onAi
            )
        }

        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            val automationViewModel: AutomationViewModel = hiltViewModel()
            val pendingCount by automationViewModel.pendingCount
                .collectAsStateWithLifecycle()
            SettingsRow(
                icon = Icons.Filled.AutoFixHigh,
                title = stringResource(R.string.automation_section),
                value = if (pendingCount > 0) {
                    stringResource(
                        R.string.paytrack_pending_count, pendingCount
                    )
                } else {
                    stringResource(R.string.automation_desc)
                },
                onClick = onAutomation
            )
        }

        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Coffee, stringResource(R.string.life_section), stringResource(R.string.settings_life_desc)) { openSection = "life" }
        }
        if (openSection == "life") {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.life_section),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
                SettingsRow(
                    icon = Icons.Filled.Coffee,
                    title = stringResource(R.string.life_consumables),
                    value = stringResource(R.string.life_consumables_desc),
                    onClick = onConsumables
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.ShowChart,
                    title = stringResource(R.string.life_investments),
                    value = stringResource(R.string.life_investments_desc),
                    onClick = onInvestments
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.ShoppingCart,
                    title = stringResource(R.string.life_shopping),
                    value = stringResource(R.string.life_shopping_desc),
                    onClick = onShopping
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.ReceiptLong,
                    title = stringResource(R.string.life_invoices),
                    value = stringResource(R.string.life_invoices_desc),
                    onClick = onInvoices
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.CardMembership,
                    title = stringResource(R.string.life_loyalty),
                    value = stringResource(R.string.life_loyalty_desc),
                    onClick = onLoyalty
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Receipt,
                    title = stringResource(R.string.life_receipts),
                    value = stringResource(R.string.life_receipts_desc),
                    onClick = onReceipts
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Person,
                    title = stringResource(R.string.life_contacts),
                    value = stringResource(R.string.life_contacts_desc),
                    onClick = onContacts
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Place,
                    title = stringResource(R.string.life_places),
                    value = stringResource(R.string.life_places_desc),
                    onClick = onPlaces
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Label,
                    title = stringResource(R.string.life_labels),
                    value = stringResource(R.string.life_labels_desc),
                    onClick = onLabels
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.VerifiedUser,
                    title = stringResource(R.string.life_warranty),
                    value = stringResource(R.string.life_warranty_desc),
                    onClick = onWarranty
                )
            }
        }

        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Palette, stringResource(R.string.general), stringResource(R.string.settings_general_desc)) { openSection = "general" }
        }
        if (openSection == "general") {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.general),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
                SettingsRow(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.language),
                    value = languageLabel(
                        AppCompatDelegate.getApplicationLocales()
                            .toLanguageTags().substringBefore("-")
                    ),
                    onClick = { showLanguageDialog = true }
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.DarkMode,
                    title = stringResource(R.string.theme),
                    value = stringResource(
                        when (settings.themeMode) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        }
                    ),
                    onClick = { showThemeDialog = true }
                )
                RowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.RowHeight)
                        .clickable { showColourDialog = true }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RowIcon(Icons.Filled.Palette)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.custom_colour),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.custom_colour_caption
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(settings.accentColor))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.DateRange,
                    title = stringResource(R.string.cycle_settings),
                    value = stringResource(
                        R.string.cycle_settings_value,
                        settings.cycleStartDay,
                        weekdayName(settings.weekStartDay)
                    ),
                    onClick = { showCycleDialog = true }
                )
            }
        }

        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Lock, stringResource(R.string.security), stringResource(R.string.settings_security_desc)) { openSection = "security" }
        }
        if (openSection == "security") {
        if (mainViewModel != null) {
            SecuritySection(
                settings = settings,
                mainViewModel = mainViewModel,
                onMessage = onMessage
            )
        }
        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Notifications, stringResource(R.string.notifications), stringResource(R.string.settings_notifications_desc)) { openSection = "notifications" }
        }
        if (openSection == "notifications") {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.notifications),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
                if (!notificationsGranted) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.notification_permission_title
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.notification_permission_message
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                            Button(contentPadding = Sizes.ButtonPadding, onClick = {
                                    if (Build.VERSION.SDK_INT >= 33) {
                                        permissionLauncher.launch(
                                            Manifest.permission.POST_NOTIFICATIONS
                                        )
                                    } else {
                                        notificationsGranted = true
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                            ) {
                                Text(
                                    stringResource(R.string.allow_notifications),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!settings.notificationRationaleSeen) {
                                OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                        onNotificationRationaleSeen(true)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                                ) {
                                    Text(
                                        stringResource(R.string.not_now),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    RowDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.RowHeight)
                        .pressToggleable(
                            value = settings.dailyReminderEnabled,
                            role = Role.Switch,
                            onValueChange = onDailyReminderEnabledChange
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RowIcon(Icons.Filled.Notifications)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.daily_reminder),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.daily_reminder_caption),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.dailyReminderEnabled,
                        onCheckedChange = null
                    )
                }
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.daily_reminder_time),
                    value = dailyTimeText,
                    onClick = { showDailyTimePicker = true }
                )
                RowDivider()
                NotificationToggleRow(
                    title = stringResource(R.string.bill_reminders),
                    checked = settings.billRemindersEnabled,
                    onCheckedChange = onBillRemindersEnabledChange
                )
                RowDivider()
                NotificationToggleRow(
                    title = stringResource(R.string.budget_alerts),
                    checked = settings.budgetAlertsEnabled,
                    onCheckedChange = onBudgetAlertsEnabledChange
                )
                RowDivider()
                NotificationToggleRow(
                    title = stringResource(R.string.goal_milestone_alerts),
                    checked = settings.goalMilestoneEnabled,
                    onCheckedChange = onGoalMilestoneEnabledChange
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.notification_center),
                    value = "",
                    onClick = onNotifications
                )
                if (!exactAlarmAllowed) {
                    RowDivider()
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.exact_alarm_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.exact_alarm_message),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                if (Build.VERSION.SDK_INT >= 31) {
                                    val exactAlarmFailed = runCatching {
                                        context.startActivity(
                                            Intent(
                                                AndroidSettings
                                                    .ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                Uri.parse(
                                                    "package:" + context.packageName
                                                )
                                            )
                                        )
                                    }.isFailure
                                    if (exactAlarmFailed) {
                                        onMessage(exactAlarmFailedMessage)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                        ) {
                            Text(
                                stringResource(R.string.open_system_settings),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Backup, stringResource(R.string.data_section), stringResource(R.string.settings_data_desc)) { openSection = "data" }
        }
        if (openSection == "data") {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.data_section),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
            Column {
                SettingsRow(
                    icon = Icons.Filled.AccountBalanceWallet,
                    title = stringResource(R.string.wallets),
                    value = "",
                    onClick = onWallets
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Category,
                    title = stringResource(R.string.categories),
                    value = "",
                    onClick = onCategories
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.ContentCopy,
                    title = stringResource(R.string.templates),
                    value = "",
                    onClick = onTemplates
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.DeleteOutline,
                    title = stringResource(R.string.trash),
                    value = "",
                    onClick = onTrash
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.BarChart,
                    title = stringResource(R.string.budgets),
                    value = "",
                    onClick = onBudgets
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.EmojiEvents,
                    title = stringResource(R.string.goals_title),
                    value = "",
                    onClick = onGoals
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Savings,
                    title = stringResource(R.string.dps_title),
                    value = "",
                    onClick = onDps
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Handshake,
                    title = stringResource(R.string.loans_title),
                    value = "",
                    onClick = onLoans
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.CreditCard,
                    title = stringResource(R.string.credit_cards),
                    value = "",
                    onClick = onCards
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.ReceiptLong,
                    title = stringResource(R.string.emi_title),
                    value = "",
                    onClick = onEmi
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Calculate,
                    title = stringResource(R.string.calculators),
                    value = "",
                    onClick = onCalculators
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.FileDownload,
                    title = stringResource(R.string.export_title),
                    value = "",
                    onClick = onExport
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Backup,
                    title = stringResource(R.string.backup_title),
                    value = "",
                    onClick = onBackup
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.FileUpload,
                    title = stringResource(R.string.import_title),
                    value = "",
                    onClick = onImport
                )
                RowDivider()
                NotificationToggleRow(
                    title = stringResource(R.string.rebate_flat_interest),
                    checked = settings.rebateUnearnedFlatInterest,
                    onCheckedChange = onRebateFlatChange
                )
                RowDivider()
                SettingsRow(
                    icon = Icons.Filled.Refresh,
                    title = stringResource(R.string.recalculate_balances),
                    value = "",
                    onClick = onRecalculate
                )
            }
        }
        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Widgets, stringResource(R.string.widgets), stringResource(R.string.settings_widgets_desc)) { openSection = "widgets" }
        }
        if (openSection == "widgets") {
        if (mainViewModel != null) {
            WidgetsSection(
                settings = settings,
                wallets = wallets,
                mainViewModel = mainViewModel,
                onMessage = onMessage
            )
        }
        }
        if (openSection == null) {
            Spacer(Modifier.height(12.dp))
            SectionMenuRow(Icons.Filled.Info, stringResource(R.string.about), stringResource(R.string.settings_about_desc)) { openSection = "about" }
        }
        if (openSection == "about") {
        if (mainViewModel != null) {
            AboutSection(
                versionName = versionName,
                databaseReady = databaseReady,
                pinLength = settings.pinLength,
                mainViewModel = mainViewModel,
                onMessage = onMessage,
                onResetDone = onResetDone
            )
        }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDailyTimePicker) {
        val state = rememberTimePickerState(
            initialHour = settings.dailyReminderHour,
            initialMinute = settings.dailyReminderMinute,
            is24Hour = false
        )
        AppAlertDialog(
            onDismissRequest = { showDailyTimePicker = false },
            title = { Text(stringResource(R.string.daily_reminder_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        onDailyReminderTimeChange(state.hour, state.minute)
                        showDailyTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showDailyTimePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showLanguageDialog) {
        val currentTag = AppCompatDelegate.getApplicationLocales()
            .toLanguageTags().substringBefore("-")
        val languageOptions = listOf(
            "" to stringResource(R.string.language_system),
            "en" to stringResource(R.string.language_english),
            "bn" to stringResource(R.string.language_bangla),
            "hi" to stringResource(R.string.language_hindi),
            "ur" to stringResource(R.string.language_urdu),
            "ar" to stringResource(R.string.language_arabic),
            "es" to stringResource(R.string.language_spanish),
            "fr" to stringResource(R.string.language_french)
        )
        ChoiceDialog(
            title = stringResource(R.string.choose_language),
            options = languageOptions.map { (tag, label) ->
                val suffix = if (tag in setOf("hi", "ur", "ar", "es", "fr")) {
                    " · " + stringResource(R.string.language_partial)
                } else ""
                (label + suffix) to (tag == currentTag)
            },
            onDismiss = { showLanguageDialog = false },
            onChoose = { index ->
                showLanguageDialog = false
                val tag = languageOptions[index].first
                AppCompatDelegate.setApplicationLocales(
                    if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
                    else LocaleListCompat.forLanguageTags(tag)
                )
            }
        )
    }

    if (showCycleDialog) {
        CycleSettingsDialog(
            cycleStartDay = settings.cycleStartDay,
            weekStartDay = settings.weekStartDay,
            weekendDays = settings.weekendDays,
            onCycleStartDayChange = onCycleStartDayChange,
            onWeekStartDayChange = onWeekStartDayChange,
            onDismiss = { showCycleDialog = false }
        )
    }

    if (showColourDialog) {
        ColourPickerDialog(
            initialArgb = settings.accentColor,
            onDismiss = { showColourDialog = false },
            onChoose = { argb ->
                onAccentColorChange(argb)
                showColourDialog = false
            }
        )
    }

    if (showThemeDialog) {
        ChoiceDialog(
            title = stringResource(R.string.choose_theme),
            options = listOf(
                stringResource(R.string.theme_system) to (settings.themeMode == ThemeMode.SYSTEM),
                stringResource(R.string.theme_light) to (settings.themeMode == ThemeMode.LIGHT),
                stringResource(R.string.theme_dark) to (settings.themeMode == ThemeMode.DARK)
            ),
            onDismiss = { showThemeDialog = false },
            onChoose = { index ->
                showThemeDialog = false
                onThemeModeChange(
                    when (index) {
                        1 -> ThemeMode.LIGHT
                        2 -> ThemeMode.DARK
                        else -> ThemeMode.SYSTEM
                    }
                )
            }
        )
    }
}

@Composable
private fun ProfileCard(
    profileName: String = "",
    profilePhotoUrl: String = "",
    accountEmail: String? = null,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .pressClickable(onClick = onClick)
            .background(
                Brush.horizontalGradient(
                    // Fixed dark gradient in both themes: the dark
                    // theme Primary is light teal, which white text
                    // cannot be read on.
                    listOf(Color(0xFF0F6B5B), HisabColors.PrimaryDeep)
                )
            )
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.hisabnest.app.ui.common.ProfileAvatar(
                photoUrl = profilePhotoUrl,
                name = profileName,
                fallbackBackground = Color.White.copy(alpha = 0.20f)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = profileName.ifBlank {
                        stringResource(R.string.your_name_placeholder)
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (accountEmail.isNullOrBlank()) {
                        stringResource(R.string.guest_data_on_device)
                    } else {
                        stringResource(
                            R.string.account_signed_in_as, accountEmail
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Clickable card: chevron shows it opens something.
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun SectionMenuRow(
    icon: ImageVector,
    title: String,
    caption: String,
    onClick: () -> Unit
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
                .pressClickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RowIcon(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .then(if (onClick != null) Modifier.pressClickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Info-only rows get a muted icon so they do not look tappable.
        RowIcon(icon, muted = onClick == null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (value.isNotBlank()) {
                Text(
                    text = value,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
private fun RowIcon(icon: ImageVector, muted: Boolean = false) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (muted) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (muted) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
        color = dividerColor()
    )
}


@Composable
private fun languageLabel(tag: String): String = stringResource(
    when (tag) {
        "en" -> R.string.language_english
        "bn" -> R.string.language_bangla
        "hi" -> R.string.language_hindi
        "ur" -> R.string.language_urdu
        "ar" -> R.string.language_arabic
        "es" -> R.string.language_spanish
        "fr" -> R.string.language_french
        else -> R.string.language_system
    }
)

/** Calendar day-of-week (1=Sun..7=Sat) -> localised full name. */
@Composable
internal fun CycleSettingsDialog(
    cycleStartDay: Int,
    weekStartDay: Int,
    weekendDays: Set<Int>,
    onCycleStartDayChange: (Int) -> Unit,
    onWeekStartDayChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
        AppAlertDialog(
            onDismissRequest = { onDismiss() },
            title = { Text(stringResource(R.string.cycle_settings)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.cycle_start_day),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.cycle_start_day_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    // 6 weighted columns fit a 360dp screen with
                    // >=44dp targets (7 fixed 40dp cells did not).
                    val cycleLocale = LocalConfiguration.current.locales[0]
                    val dayFormat = remember(cycleLocale) {
                        java.text.NumberFormat
                            .getIntegerInstance(cycleLocale)
                    }
                    (1..31).chunked(6).forEach { rowDays ->
                        Row(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowDays.forEach { day ->
                                val selectedDay = day == cycleStartDay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = Sizes.IconButtonSize)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selectedDay) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable {
                                            onCycleStartDayChange(day)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayFormat.format(day),
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedDay) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            repeat(6 - rowDays.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.week_starts_on),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.week_start_message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    (1..7).chunked(4).forEach { rowDays ->
                        Row(
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowDays.forEach { day ->
                                val selected = day == weekStartDay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = Sizes.IconButtonSize)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable {
                                            onWeekStartDayChange(day)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = weekdayShortName(day),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            repeat(4 - rowDays.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    val weekend = weekendDays.sorted()
                    Text(
                        text = stringResource(
                            R.string.weekend_derived,
                            weekdayName(weekend.getOrElse(0) { 6 }),
                            weekdayName(weekend.getOrElse(1) { 7 })
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { onDismiss() }) {
                    Text(stringResource(R.string.done))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { onDismiss() }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
}

private fun weekdayName(day: Int): String {
    val symbols = java.text.DateFormatSymbols(Locale.getDefault())
    return symbols.weekdays.getOrElse(day.coerceIn(1, 7)) { "" }
}

private fun weekdayShortName(day: Int): String {
    val symbols = java.text.DateFormatSymbols(Locale.getDefault())
    return symbols.shortWeekdays.getOrElse(day.coerceIn(1, 7)) { "" }
}

private val ACCENT_PRESETS = listOf(
    0xFF0E6B5C, 0xFF14666B, 0xFF1D6FB8, 0xFF3D5AFE,
    0xFF6A4C93, 0xFF9C3D7A, 0xFFB23A48, 0xFFC05621,
    0xFF9C6114, 0xFF4E7A3A, 0xFF546E7A, 0xFF37474F
).map { it.toInt() }

@Composable
private fun ColourPickerDialog(
    initialArgb: Int,
    onDismiss: () -> Unit,
    onChoose: (Int) -> Unit
) {
    var red by remember(initialArgb) {
        mutableStateOf(((initialArgb shr 16) and 0xFF).toFloat())
    }
    var green by remember(initialArgb) {
        mutableStateOf(((initialArgb shr 8) and 0xFF).toFloat())
    }
    var blue by remember(initialArgb) {
        mutableStateOf((initialArgb and 0xFF).toFloat())
    }
    val picked = (0xFF shl 24) or (red.toInt() shl 16) or
        (green.toInt() shl 8) or blue.toInt()
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_colour)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = stringResource(R.string.custom_colour_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                ACCENT_PRESETS.chunked(6).forEach { rowColours ->
                    Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowColours.forEach { argb ->
                            val selected = argb == picked
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        if (selected) 3.dp else 1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        CircleShape
                                    )
                                    .clickable {
                                        red = ((argb shr 16) and 0xFF).toFloat()
                                        green = ((argb shr 8) and 0xFF).toFloat()
                                        blue = (argb and 0xFF).toFloat()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(picked))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(12.dp)
                            )
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "#%06X".format(picked and 0xFFFFFF),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))
                ColourSlider(R.string.colour_red, red) { red = it }
                ColourSlider(R.string.colour_green, green) { green = it }
                ColourSlider(R.string.colour_blue, blue) { blue = it }
            }
        },
        confirmButton = {
            Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { onChoose(picked) }) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
private fun ColourSlider(
    labelRes: Int,
    value: Float,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(56.dp),
            maxLines = 1
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toInt().toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp),
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, Boolean>>,
    onDismiss: () -> Unit,
    onChoose: (Int) -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { index, (label, selected) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ListRowHeight)
                            .clickable { onChoose(index) }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (index != options.lastIndex) {
                        HorizontalDivider(color = dividerColor())
                    }
                }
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


@Composable
private fun rememberVersionName(context: android.content.Context): String {
    return androidx.compose.runtime.remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }
}


@Composable
private fun NotificationToggleRow(
    title: String,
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(Icons.Filled.Notifications)
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
