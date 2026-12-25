package com.hisabnest.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

const val DEFAULT_ACCENT_COLOR: Int = 0xFF0E6B5C.toInt()

/** Weekend is the two days immediately before the week starts:
 * start Sunday -> Fri/Sat, start Monday -> Sat/Sun. */
fun weekendForWeekStart(weekStartDay: Int): Set<Int> {
    val start = weekStartDay.coerceIn(1, 7)
    fun prev(day: Int, steps: Int): Int = ((day - 1 - steps) % 7 + 7) % 7 + 1
    return setOf(prev(start, 2), prev(start, 1))
}

/** Inverse of [weekendForWeekStart] for migrating the old
 * weekend-days setting (Fri/Sat -> Sunday, Sat/Sun -> Monday). */
fun weekStartForWeekend(weekendDays: Set<Int>): Int =
    (1..7).firstOrNull { weekendForWeekStart(it) == weekendDays } ?: 1

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Custom accent colour (ARGB). Replaces dynamic colour. */
    val accentColor: Int = DEFAULT_ACCENT_COLOR,
    val hideBalance: Boolean = false,
    /** Monthly cycle start day 1..31 (salary day), clamped per month. */
    val cycleStartDay: Int = 1,
    /** First day of the week, Calendar day-of-week (1=Sun..7=Sat).
     * Bangladesh default: week starts Sunday, weekend Fri/Sat. */
    val weekStartDay: Int = 1,
    /** Weekend = the two days before [weekStartDay]; derived, kept
     * as a field so budget/stats/AI code reads it directly. */
    val weekendDays: Set<Int> = weekendForWeekStart(1),
    /** Ordered dashboard card keys shown on Home (M3). */
    val dashboardCards: List<String> = DEFAULT_DASHBOARD_CARDS,
    /** True once the user has chosen dashboard cards knowing the
     * warranty card exists, so turning it off stays off. */
    val dashboardWarrantyIntroduced: Boolean = false,
    /** Ordered Home sections for active profile, encoded key=1/0. */
    val homeSections: List<String> = DEFAULT_HOME_SECTIONS,
    val homeSectionsByProfile: String = "",
    /** Ordered Quick shortcut feature keys for active profile. */
    val quickShortcuts: List<String> = DEFAULT_QUICK_SHORTCUTS,
    val quickShortcutsByProfile: String = "",
    /** M4 reminders/notifications (kit 5.19). */
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 21,
    val dailyReminderMinute: Int = 0,
    val billRemindersEnabled: Boolean = true,
    /** Warranty expiry reminder offsets, days before expiry, CSV. */
    val warrantyReminderOffsets: String = "30,7,0",
    val budgetAlertsEnabled: Boolean = true,
    val goalMilestoneEnabled: Boolean = true,
    /** True once the user has seen the notification permission rationale. */
    val notificationRationaleSeen: Boolean = false,
    /** Kit 3.7: rebate unearned flat interest on early settlement. */
    val rebateUnearnedFlatInterest: Boolean = false,
    /** M6 auto backup (kit 5.22). Folder is a SAF tree URI string. */
    val autoBackupEnabled: Boolean = false,
    val autoBackupFrequency: String = "WEEKLY", // DAILY, WEEKLY, MONTHLY
    val autoBackupWifiOnly: Boolean = false,
    val autoBackupKeep: Int = 7,
    val autoBackupFolderUri: String = "",
    val autoBackupLastRun: Long = 0L,
    val autoBackupLastStatus: String = "",
    val autoBackupLastCounts: String = "",
    /** Last trash auto-purge run/count (M6 purge worker status). */
    val trashPurgeLastRun: Long = 0L,
    val trashPurgeLastCount: Int = 0,
    /** M7 profile. Empty name falls back to the sample name string. */
    val profileName: String = "",
    /** Google profile photo URL, auto-filled on Google sign-in. */
    val profilePhotoUrl: String = "",
    val mainCurrency: String = "BDT",
    /** M7 onboarding. Existing users with wallets are marked done. */
    val onboardingDone: Boolean = false,
    /**
     * M7 app lock (kit 5.21). OFF by default and only ever turned on by
     * the user setting a PIN in Settings, so an upgrade can never lock
     * anyone out. The PIN hash itself lives in SecureStore, not here.
     */
    val appLockEnabled: Boolean = false,
    val pinLength: Int = 4,
    val biometricEnabled: Boolean = false,
    val deviceCredentialEnabled: Boolean = false,
    /** Seconds in background before re-locking; 0 = immediately. */
    val lockTimeoutSeconds: Int = 0,
    val blockScreenshots: Boolean = false,
    /** M7 widgets (kit 5.20). Empty wallet id = all included wallets. */
    val widgetShowBalance: Boolean = true,
    val widgetWalletId: String = "",
    val widgetTheme: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    /** M7 onboarding consent; M8 wires Analytics to this toggle. */
    val consentAnalytics: Boolean = false,
    val consentAds: Boolean = false,
    /** M8 Crashlytics consent. Off until the user opts in. */
    val consentCrashlytics: Boolean = false,
    /**
     * M8 cloud sync (optional; guest mode works forever). Default
     * ON: signing in is the consent point (the sign-in screen says
     * so), so a signed-in user gets restore + auto backup with no
     * extra steps. Turning the toggle off stores false and is
     * respected until the next sign-in.
     */
    val autoSyncEnabled: Boolean = true,
    /** Local changes are waiting for a successful cloud sync. */
    val cloudSyncPending: Boolean = false,
    val syncWifiOnly: Boolean = false,
    val syncSettingsEnabled: Boolean = true,
    val lastSyncAt: Long = 0L,
    val lastSyncUid: String = "",
    val lastSyncStatus: String = "",
    /** When the syncable settings subset last changed on this phone. */
    val cloudSettingsUpdatedAt: Long = 0L,
    /**
     * M9 AI (kit 5.16). All optional: no key and no consent means the
     * on-device insights/parser only. The API key itself lives in
     * SecureStore, never here, so it cannot enter a backup or sync.
     */
    val aiConsentGiven: Boolean = false,
    /** BALANCED, DEEP, COMPLEX (kit model speed options). */
    val aiModelSpeed: String = "BALANCED",
    /** Optional user override; blank = the speed option's model. */
    val aiCustomModel: String = "",
    /** Successful Gemini calls made from this phone. */
    val aiUsageCount: Int = 0,
    /**
     * M10 consumables (kit 5.12): when on, one batched daily summary
     * record per item instead of a record per tap.
     */
    val consumableBatchDaily: Boolean = false,
    /** M10 optional cigarette-free wellness card (kit 5.12). */
    val showWellnessCard: Boolean = true,
    /**
     * M11 Pay and Track master switch (kit 5.17). OFF by default and
     * only ever turned on by the user in the education screen, so an
     * upgrade can never start reading notifications. Deliberately
     * excluded from backup snapshots: restoring a backup must never
     * re-enable notification reading on a phone.
     */
    val payTrackEnabled: Boolean = false,
    /** Active profile id (DB v11); 'personal' until the user switches. */
    val activeProfileId: String = "personal"
)

val DEFAULT_DASHBOARD_CARDS = listOf(
    "budget", "forecast", "health", "top_categories", "warranty"
)
val ALL_DASHBOARD_CARDS = listOf(
    "budget", "forecast", "health", "top_categories", "cash_flow", "weekend_cap",
    "debts",
    // M10 life cards (optional; consumable tiles also auto-show).
    "consumables", "investments", "shopping", "warranty"
)

/** Legacy Home section keys, before dashboard cards were merged in. */
val ALL_HOME_SECTIONS = listOf(
    "balance", "wallets", "quick_actions", "quick_log", "bills",
    "goals", "debts", "dashboard", "recent", "shortcuts"
)

/**
 * One combined Arrange Home list: the Home sections and the
 * dashboard cards together, each encoded key=1/0 in the same
 * per-profile homeSections value. Cards use a card_ prefix.
 * The debts and consumables (quick log) dashboard cards were
 * duplicates of the debts / quick_log sections (Home showed only
 * one of each), so they merge into those single entries instead
 * of appearing twice in the list.
 */
val ALL_HOME_ITEMS = listOf(
    "balance", "wallets", "quick_actions", "quick_log", "bills",
    "goals", "debts",
    "card_budget", "card_forecast", "card_health",
    "card_top_categories", "card_warranty",
    "recent", "shortcuts",
    "card_cash_flow", "card_weekend_cap", "card_investments",
    "card_shopping"
)
val DEFAULT_HOME_SECTIONS = listOf(
    "balance=1", "wallets=1", "quick_actions=1", "quick_log=1",
    "bills=1", "goals=1", "debts=1",
    "card_budget=1", "card_forecast=1", "card_health=1",
    "card_top_categories=1", "card_warranty=1",
    "recent=1", "shortcuts=1",
    "card_cash_flow=0", "card_weekend_cap=0",
    "card_investments=0", "card_shopping=0"
)

/**
 * Quick shortcuts: every feature that can sit in the Home
 * 4x2 shortcut box (first seven chosen + More). The user adds
 * features and arranges their order from the More dialog; the
 * chosen order persists per profile, like homeSections.
 */
val ALL_QUICK_SHORTCUTS = listOf(
    "calculators", "import", "categories", "templates",
    "contacts", "labels", "warranty", "trash", "wallets",
    "budgets", "goals", "loans", "emi", "cards", "dps",
    "export", "backup", "notifications", "consumables",
    "investments", "shopping", "invoices", "loyalty",
    "receipts", "places", "ai"
)
val DEFAULT_QUICK_SHORTCUTS = listOf(
    "calculators", "import", "categories", "templates",
    "contacts", "labels", "warranty"
)

/**
 * Normalizes a stored Quick shortcut list. Null (never chosen)
 * gives the defaults; a stored value is kept in the user's
 * order with unknown/duplicate keys dropped, and an explicitly
 * empty stored value stays empty (user removed them all).
 */
fun normalizeQuickShortcuts(raw: String?): List<String> {
    if (raw == null) return DEFAULT_QUICK_SHORTCUTS
    return raw.split(",").map { it.trim() }
        .filter { it in ALL_QUICK_SHORTCUTS }.distinct()
}

/**
 * Normalizes the combined Home arrangement. A stored value with
 * card_ entries is already combined and is kept as-is (missing
 * items appended with their default visibility). A legacy value
 * (sections plus a "dashboard" placeholder, cards kept separately
 * in [dashboardCards]) is migrated in place: the dashboard entry
 * expands into its cards at exactly that position, selected cards
 * in their stored order and visibility, unselected cards off
 * after them. Debts/quick log keep the position of whichever
 * representation was actually shown. Nothing the user arranged
 * or toggled is lost; the migrated value is written back on the
 * next Arrange Home change.
 */
fun normalizeHomeSections(
    raw: String?,
    dashboardCards: List<String> = DEFAULT_DASHBOARD_CARDS
): List<String> {
    val parsed = raw?.split(",")?.mapNotNull { part ->
        val bits = part.trim().split("=")
        val key = bits.firstOrNull()?.trim().orEmpty()
        if (key in ALL_HOME_SECTIONS || key in ALL_HOME_ITEMS) {
            key to (bits.getOrNull(1)?.trim() != "0")
        } else {
            null
        }
    }?.distinctBy { it.first } ?: emptyList()

    fun encode(items: List<Pair<String, Boolean>>): List<String> =
        items.map { "${it.first}=${if (it.second) 1 else 0}" }

    fun defaultVisible(key: String): Boolean =
        if (key.startsWith("card_")) {
            key.removePrefix("card_") in dashboardCards
        } else {
            true
        }

    if (parsed.isEmpty()) {
        // Nothing stored yet: default order, card visibility from
        // the stored/onboarding dashboard card selection.
        return encode(ALL_HOME_ITEMS.map { it to defaultVisible(it) })
    }
    if (parsed.any { it.first.startsWith("card_") }) {
        val kept = parsed.filter { it.first in ALL_HOME_ITEMS }
        val missing = ALL_HOME_ITEMS.filter { key ->
            kept.none { it.first == key }
        }
        return encode(kept + missing.map { it to defaultVisible(it) })
    }

    // Legacy format: expand the dashboard placeholder into cards.
    val selectedCards = dashboardCards
        .filter { it in ALL_DASHBOARD_CARDS }
        .distinct()
    val dashboardVisible =
        parsed.firstOrNull { it.first == "dashboard" }?.second ?: true
    // When the debts / consumables card was the shown copy, its
    // single combined entry sits at the card's dashboard position
    // instead of the section's position.
    val debtsAsCard = dashboardVisible && "debts" in selectedCards
    val quickLogAsCard =
        dashboardVisible && "consumables" in selectedCards
    val result = mutableListOf<Pair<String, Boolean>>()
    fun addCardEntries() {
        selectedCards.forEach { card ->
            when (card) {
                // Only when the dashboard was shown does the card
                // copy replace the section entry; otherwise the
                // section entry already in the list carries it.
                "debts" -> if (dashboardVisible) {
                    result += "debts" to true
                }
                "consumables" -> if (dashboardVisible) {
                    result += "quick_log" to true
                }
                else -> result += "card_$card" to dashboardVisible
            }
        }
        ALL_DASHBOARD_CARDS
            .filter { it !in selectedCards }
            .forEach { card ->
                when (card) {
                    // Off as a card: the section entry (kept at its
                    // own position) already carries its visibility.
                    "debts", "consumables" -> Unit
                    else -> result += "card_$card" to false
                }
            }
    }
    var dashboardExpanded = false
    parsed.forEach { (key, visible) ->
        when {
            key == "dashboard" -> {
                addCardEntries()
                dashboardExpanded = true
            }
            key == "debts" && debtsAsCard -> Unit
            key == "quick_log" && quickLogAsCard -> Unit
            else -> result += key to visible
        }
    }
    if (!dashboardExpanded) addCardEntries()
    val missing = ALL_HOME_ITEMS.filter { key ->
        result.none { it.first == key }
    }
    return encode(result + missing.map { it to defaultVisible(it) })
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings"
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext: Context = context.applicationContext

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val accentColor = intPreferencesKey("accent_color")
        val hideBalance = booleanPreferencesKey("hide_balance")
        val cycleStartDay = intPreferencesKey("cycle_start_day")
        val weekendDays = stringPreferencesKey("weekend_days")
        val weekStartDay = intPreferencesKey("week_start_day")
        val dashboardCards = stringPreferencesKey("dashboard_cards")
        val dashboardWarrantyIntroduced =
            booleanPreferencesKey("dashboard_warranty_introduced")
        val dailyReminderEnabled = booleanPreferencesKey("daily_reminder_enabled")
        val dailyReminderHour = intPreferencesKey("daily_reminder_hour")
        val dailyReminderMinute = intPreferencesKey("daily_reminder_minute")
        val billRemindersEnabled = booleanPreferencesKey("bill_reminders_enabled")
        val warrantyReminderOffsets =
            stringPreferencesKey("warranty_reminder_offsets")
        val budgetAlertsEnabled = booleanPreferencesKey("budget_alerts_enabled")
        val goalMilestoneEnabled = booleanPreferencesKey("goal_milestone_enabled")
        val notificationRationaleSeen =
            booleanPreferencesKey("notification_rationale_seen")
        val rebateUnearnedFlatInterest =
            booleanPreferencesKey("rebate_unearned_flat_interest")
        val autoBackupEnabled = booleanPreferencesKey("auto_backup_enabled")
        val autoBackupFrequency = stringPreferencesKey("auto_backup_frequency")
        val autoBackupWifiOnly = booleanPreferencesKey("auto_backup_wifi_only")
        val autoBackupKeep = intPreferencesKey("auto_backup_keep")
        val autoBackupFolderUri = stringPreferencesKey("auto_backup_folder_uri")
        val autoBackupLastRun =
            androidx.datastore.preferences.core.longPreferencesKey("auto_backup_last_run")
        val autoBackupLastStatus = stringPreferencesKey("auto_backup_last_status")
        val autoBackupLastCounts = stringPreferencesKey("auto_backup_last_counts")
        val trashPurgeLastRun =
            androidx.datastore.preferences.core.longPreferencesKey("trash_purge_last_run")
        val trashPurgeLastCount = intPreferencesKey("trash_purge_last_count")
        val profileName = stringPreferencesKey("profile_name")
        val profilePhotoUrl = stringPreferencesKey("profile_photo_url")
        val mainCurrency = stringPreferencesKey("main_currency")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val appLockEnabled = booleanPreferencesKey("app_lock_enabled")
        val pinLength = intPreferencesKey("pin_length")
        val biometricEnabled = booleanPreferencesKey("biometric_enabled")
        val deviceCredentialEnabled =
            booleanPreferencesKey("device_credential_enabled")
        val lockTimeoutSeconds = intPreferencesKey("lock_timeout_seconds")
        val blockScreenshots = booleanPreferencesKey("block_screenshots")
        val widgetShowBalance = booleanPreferencesKey("widget_show_balance")
        val widgetWalletId = stringPreferencesKey("widget_wallet_id")
        val widgetTheme = stringPreferencesKey("widget_theme")
        val consentAnalytics = booleanPreferencesKey("consent_analytics")
        val consentAds = booleanPreferencesKey("consent_ads")
        val consentCrashlytics = booleanPreferencesKey("consent_crashlytics")
        val autoSyncEnabled = booleanPreferencesKey("auto_sync_enabled")
        val cloudSyncPending =
            booleanPreferencesKey("cloud_sync_pending")
        val syncWifiOnly = booleanPreferencesKey("sync_wifi_only")
        val syncSettingsEnabled = booleanPreferencesKey("sync_settings_enabled")
        val lastSyncAt =
            androidx.datastore.preferences.core.longPreferencesKey("last_sync_at")
        val lastSyncUid = stringPreferencesKey("last_sync_uid")
        val lastSyncStatus = stringPreferencesKey("last_sync_status")
        val cloudSettingsUpdatedAt =
            androidx.datastore.preferences.core.longPreferencesKey(
                "cloud_settings_updated_at"
            )
        val aiConsentGiven = booleanPreferencesKey("ai_consent_given_v2")
        val aiModelSpeed = stringPreferencesKey("ai_model_speed")
        val aiCustomModel = stringPreferencesKey("ai_custom_model")
        val aiUsageCount = intPreferencesKey("ai_usage_count")
        val consumableBatchDaily =
            booleanPreferencesKey("consumable_batch_daily")
        val showWellnessCard = booleanPreferencesKey("show_wellness_card")
        val payTrackEnabled = booleanPreferencesKey("pay_track_enabled")
        val activeProfileId = stringPreferencesKey("active_profile_id")
        val homeSectionsByProfile = stringPreferencesKey("home_sections_by_profile")
        val quickShortcutsByProfile = stringPreferencesKey("quick_shortcuts_by_profile")
    }

    val settings: Flow<AppSettings> = appContext.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            // Warranty card is default-on: users whose stored
            // card list predates it get it appended once, until
            // they change cards themselves (setDashboardCards
            // marks it introduced, so turning it off sticks).
            val dashboardCards = run {
                val stored = prefs[Keys.dashboardCards]
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it in ALL_DASHBOARD_CARDS }
                    ?.distinct()
                    ?: DEFAULT_DASHBOARD_CARDS
                if (prefs[Keys.dashboardWarrantyIntroduced] == true ||
                    "warranty" in stored
                ) {
                    stored
                } else {
                    stored + "warranty"
                }
            }
            AppSettings(
                themeMode = prefs[Keys.themeMode]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                accentColor = prefs[Keys.accentColor] ?: DEFAULT_ACCENT_COLOR,
                hideBalance = prefs[Keys.hideBalance] ?: false,
                cycleStartDay = (prefs[Keys.cycleStartDay] ?: 1).coerceIn(1, 31),
                // Migrate old weekend-days setting: derive week
                // start from it when no week-start value stored.
                weekStartDay = prefs[Keys.weekStartDay]?.coerceIn(1, 7)
                    ?: weekStartForWeekend(
                        prefs[Keys.weekendDays]
                            ?.split(",")
                            ?.mapNotNull { it.trim().toIntOrNull() }
                            ?.filter { it in 1..7 }
                            ?.toSet()
                            ?.takeIf { it.isNotEmpty() }
                            ?: setOf(6, 7)
                    ),
                weekendDays = weekendForWeekStart(
                    prefs[Keys.weekStartDay]?.coerceIn(1, 7)
                        ?: weekStartForWeekend(
                            prefs[Keys.weekendDays]
                                ?.split(",")
                                ?.mapNotNull { it.trim().toIntOrNull() }
                                ?.filter { it in 1..7 }
                                ?.toSet()
                                ?.takeIf { it.isNotEmpty() }
                                ?: setOf(6, 7)
                        )
                ),
                dashboardCards = dashboardCards,
                dashboardWarrantyIntroduced =
                    prefs[Keys.dashboardWarrantyIntroduced] ?: false,
                dailyReminderEnabled = prefs[Keys.dailyReminderEnabled] ?: true,
                dailyReminderHour = (prefs[Keys.dailyReminderHour] ?: 21).coerceIn(0, 23),
                dailyReminderMinute = (prefs[Keys.dailyReminderMinute] ?: 0).coerceIn(0, 59),
                billRemindersEnabled = prefs[Keys.billRemindersEnabled] ?: true,
                warrantyReminderOffsets =
                    prefs[Keys.warrantyReminderOffsets] ?: "30,7,0",
                budgetAlertsEnabled = prefs[Keys.budgetAlertsEnabled] ?: true,
                goalMilestoneEnabled = prefs[Keys.goalMilestoneEnabled] ?: true,
                notificationRationaleSeen = prefs[Keys.notificationRationaleSeen] ?: false,
                rebateUnearnedFlatInterest =
                    prefs[Keys.rebateUnearnedFlatInterest] ?: false,
                autoBackupEnabled = prefs[Keys.autoBackupEnabled] ?: false,
                autoBackupFrequency = prefs[Keys.autoBackupFrequency]
                    ?.takeIf { it in setOf("DAILY", "WEEKLY", "MONTHLY") }
                    ?: "WEEKLY",
                autoBackupWifiOnly = prefs[Keys.autoBackupWifiOnly] ?: false,
                autoBackupKeep = (prefs[Keys.autoBackupKeep] ?: 7).coerceIn(1, 60),
                autoBackupFolderUri = prefs[Keys.autoBackupFolderUri] ?: "",
                autoBackupLastRun = prefs[Keys.autoBackupLastRun] ?: 0L,
                autoBackupLastStatus = prefs[Keys.autoBackupLastStatus] ?: "",
                autoBackupLastCounts = prefs[Keys.autoBackupLastCounts] ?: "",
                trashPurgeLastRun = prefs[Keys.trashPurgeLastRun] ?: 0L,
                trashPurgeLastCount = prefs[Keys.trashPurgeLastCount] ?: 0,
                profileName = prefs[Keys.profileName] ?: "",
                profilePhotoUrl = prefs[Keys.profilePhotoUrl] ?: "",
                mainCurrency = prefs[Keys.mainCurrency]
                    ?.takeIf { it.isNotBlank() } ?: "BDT",
                onboardingDone = prefs[Keys.onboardingDone] ?: false,
                appLockEnabled = prefs[Keys.appLockEnabled] ?: false,
                pinLength = if (prefs[Keys.pinLength] == 6) 6 else 4,
                biometricEnabled = prefs[Keys.biometricEnabled] ?: false,
                deviceCredentialEnabled =
                    prefs[Keys.deviceCredentialEnabled] ?: false,
                lockTimeoutSeconds = (prefs[Keys.lockTimeoutSeconds] ?: 0)
                    .takeIf { it in setOf(0, 30, 60, 300) } ?: 0,
                blockScreenshots = prefs[Keys.blockScreenshots] ?: false,
                widgetShowBalance = prefs[Keys.widgetShowBalance] ?: true,
                widgetWalletId = prefs[Keys.widgetWalletId] ?: "",
                widgetTheme = prefs[Keys.widgetTheme]
                    ?.takeIf { it in setOf("SYSTEM", "LIGHT", "DARK") }
                    ?: "SYSTEM",
                consentAnalytics = prefs[Keys.consentAnalytics] ?: false,
                consentAds = prefs[Keys.consentAds] ?: false,
                consentCrashlytics = prefs[Keys.consentCrashlytics] ?: false,
                autoSyncEnabled = prefs[Keys.autoSyncEnabled] ?: true,
                cloudSyncPending = prefs[Keys.cloudSyncPending] ?: false,
                syncWifiOnly = prefs[Keys.syncWifiOnly] ?: false,
                syncSettingsEnabled = prefs[Keys.syncSettingsEnabled] ?: true,
                lastSyncAt = prefs[Keys.lastSyncAt] ?: 0L,
                lastSyncUid = prefs[Keys.lastSyncUid] ?: "",
                lastSyncStatus = prefs[Keys.lastSyncStatus] ?: "",
                cloudSettingsUpdatedAt = prefs[Keys.cloudSettingsUpdatedAt] ?: 0L,
                aiConsentGiven = prefs[Keys.aiConsentGiven] ?: false,
                aiModelSpeed = prefs[Keys.aiModelSpeed]
                    ?.takeIf { it in setOf("BALANCED", "DEEP", "COMPLEX") }
                    ?: "BALANCED",
                aiCustomModel = prefs[Keys.aiCustomModel] ?: "",
                aiUsageCount = (prefs[Keys.aiUsageCount] ?: 0).coerceAtLeast(0),
                consumableBatchDaily =
                    prefs[Keys.consumableBatchDaily] ?: false,
                showWellnessCard = prefs[Keys.showWellnessCard] ?: true,
                payTrackEnabled = prefs[Keys.payTrackEnabled] ?: false,
                activeProfileId = prefs[Keys.activeProfileId]
                    ?.takeIf { it.isNotBlank() } ?: "personal",
                homeSectionsByProfile = prefs[Keys.homeSectionsByProfile] ?: "",
                quickShortcutsByProfile = prefs[Keys.quickShortcutsByProfile] ?: "",
                quickShortcuts = normalizeQuickShortcuts(
                    (prefs[Keys.quickShortcutsByProfile] ?: "")
                        .split(";")
                        .firstOrNull { entry ->
                            entry.substringBefore("|") ==
                                (prefs[Keys.activeProfileId]
                                    ?.takeIf { it.isNotBlank() } ?: "personal")
                        }?.substringAfter("|", "")
                ),
                homeSections = normalizeHomeSections(
                    (prefs[Keys.homeSectionsByProfile] ?: "")
                        .split(";")
                        .firstOrNull { entry ->
                            entry.substringBefore("|") ==
                                (prefs[Keys.activeProfileId]
                                    ?.takeIf { it.isNotBlank() } ?: "personal")
                        }?.substringAfter("|", ""),
                    dashboardCards
                )
            )
        }

    private val _activeProfileId = MutableStateFlow("personal")

    /** Active profile id, 'personal' by default; persisted in DataStore. */
    val activeProfileId: StateFlow<String> = _activeProfileId.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            settings.collect { _activeProfileId.value = it.activeProfileId }
        }
    }

    suspend fun setActiveProfileId(id: String) {
        val value = id.trim().takeIf { it.isNotEmpty() } ?: "personal"
        _activeProfileId.value = value
        appContext.settingsDataStore.edit { it[Keys.activeProfileId] = value }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.settingsDataStore.edit { it[Keys.themeMode] = mode.name; it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis() }
    }

    suspend fun setAccentColor(argb: Int) {
        appContext.settingsDataStore.edit {
            it[Keys.accentColor] = argb
            it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis()
        }
    }

    suspend fun setHideBalance(hidden: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.hideBalance] = hidden }
    }

    suspend fun setCycleStartDay(day: Int) {
        appContext.settingsDataStore.edit { it[Keys.cycleStartDay] = day.coerceIn(1, 31); it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis() }
    }

    suspend fun setWeekStartDay(day: Int) {
        val start = day.coerceIn(1, 7)
        appContext.settingsDataStore.edit {
            it[Keys.weekStartDay] = start
            // Keep the legacy key in sync for older backups/builds.
            it[Keys.weekendDays] =
                weekendForWeekStart(start).sorted().joinToString(",")
            it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis()
        }
    }

    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.dailyReminderEnabled] = enabled }
    }

    suspend fun setDailyReminderTime(hour: Int, minute: Int) {
        appContext.settingsDataStore.edit {
            it[Keys.dailyReminderHour] = hour.coerceIn(0, 23)
            it[Keys.dailyReminderMinute] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setBillRemindersEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.billRemindersEnabled] = enabled }
    }

    suspend fun setWarrantyReminderOffsets(offsetsCsv: String) {
        appContext.settingsDataStore.edit {
            it[Keys.warrantyReminderOffsets] = offsetsCsv
        }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.budgetAlertsEnabled] = enabled }
    }

    suspend fun setGoalMilestoneEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.goalMilestoneEnabled] = enabled }
    }

    suspend fun setNotificationRationaleSeen(seen: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.notificationRationaleSeen] = seen }
    }

    suspend fun setRebateUnearnedFlatInterest(rebate: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.rebateUnearnedFlatInterest] = rebate
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.autoBackupEnabled] = enabled }
    }

    suspend fun setAutoBackupFrequency(frequency: String) {
        if (frequency !in setOf("DAILY", "WEEKLY", "MONTHLY")) return
        appContext.settingsDataStore.edit { it[Keys.autoBackupFrequency] = frequency }
    }

    suspend fun setAutoBackupWifiOnly(wifiOnly: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.autoBackupWifiOnly] = wifiOnly }
    }

    suspend fun setAutoBackupKeep(keep: Int) {
        appContext.settingsDataStore.edit {
            it[Keys.autoBackupKeep] = keep.coerceIn(1, 60)
        }
    }

    suspend fun setAutoBackupFolderUri(uri: String) {
        appContext.settingsDataStore.edit { it[Keys.autoBackupFolderUri] = uri }
    }

    suspend fun setAutoBackupResult(runAt: Long, status: String, counts: String) {
        appContext.settingsDataStore.edit {
            if (status == "SUCCESS") {
                it[Keys.autoBackupLastRun] = runAt
            }
            it[Keys.autoBackupLastStatus] = status
            it[Keys.autoBackupLastCounts] = counts
        }
    }

    suspend fun setTrashPurgeResult(runAt: Long, count: Int) {
        appContext.settingsDataStore.edit {
            it[Keys.trashPurgeLastRun] = runAt
            it[Keys.trashPurgeLastCount] = count
        }
    }

    suspend fun setProfileName(name: String) {
        appContext.settingsDataStore.edit {
            it[Keys.profileName] = name.trim().take(60)
            it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis()
        }
    }

    /** Auto-fills name + photo from the signed-in Google account. */
    suspend fun setProfileFromAccount(name: String?, photoUrl: String?) {
        appContext.settingsDataStore.edit {
            if (!name.isNullOrBlank()) {
                it[Keys.profileName] = name.trim().take(60)
            }
            if (!photoUrl.isNullOrBlank()) {
                it[Keys.profilePhotoUrl] = photoUrl.trim().take(500)
            }
            it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis()
        }
    }

    suspend fun setMainCurrency(currency: String) {
        if (currency.isBlank()) return
        appContext.settingsDataStore.edit {
            it[Keys.mainCurrency] = currency.trim().uppercase()
            it[Keys.cloudSettingsUpdatedAt] = System.currentTimeMillis()
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.onboardingDone] = done }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.appLockEnabled] = enabled }
    }

    suspend fun setPinLength(length: Int) {
        appContext.settingsDataStore.edit {
            it[Keys.pinLength] = if (length == 6) 6 else 4
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.biometricEnabled] = enabled }
    }

    suspend fun setDeviceCredentialEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.deviceCredentialEnabled] = enabled
        }
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) {
        if (seconds !in setOf(0, 30, 60, 300)) return
        appContext.settingsDataStore.edit { it[Keys.lockTimeoutSeconds] = seconds }
    }

    suspend fun setBlockScreenshots(block: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.blockScreenshots] = block }
    }

    suspend fun setWidgetShowBalance(show: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.widgetShowBalance] = show }
    }

    suspend fun setWidgetWalletId(walletId: String) {
        appContext.settingsDataStore.edit { it[Keys.widgetWalletId] = walletId }
    }

    suspend fun setWidgetTheme(theme: String) {
        if (theme !in setOf("SYSTEM", "LIGHT", "DARK")) return
        appContext.settingsDataStore.edit { it[Keys.widgetTheme] = theme }
    }

    suspend fun setConsents(analytics: Boolean, ads: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.consentAnalytics] = analytics
            it[Keys.consentAds] = ads
        }
    }

    suspend fun setConsentAnalytics(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.consentAnalytics] = enabled }
    }

    suspend fun setConsentCrashlytics(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.consentCrashlytics] = enabled }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.autoSyncEnabled] = enabled }
    }

    suspend fun setCloudSyncPending(pending: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.cloudSyncPending] = pending
        }
    }

    suspend fun setSyncWifiOnly(wifiOnly: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.syncWifiOnly] = wifiOnly }
    }

    suspend fun setSyncSettingsEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.syncSettingsEnabled] = enabled }
    }

    suspend fun setLastSync(at: Long, uid: String, status: String) {
        appContext.settingsDataStore.edit {
            it[Keys.lastSyncAt] = at
            it[Keys.lastSyncUid] = uid
            it[Keys.lastSyncStatus] = status
        }
    }

    suspend fun setCloudSettingsUpdatedAt(at: Long) {
        appContext.settingsDataStore.edit { it[Keys.cloudSettingsUpdatedAt] = at }
    }

    /** M8: signing out forgets sync bookkeeping, never local data. */
    suspend fun clearSyncBookkeeping() {
        appContext.settingsDataStore.edit {
            it[Keys.lastSyncAt] = 0L
            it[Keys.lastSyncUid] = ""
            it[Keys.lastSyncStatus] = ""
            it[Keys.cloudSyncPending] = false
        }
    }

    suspend fun setAiConsentGiven(given: Boolean) {
        appContext.settingsDataStore.edit { it[Keys.aiConsentGiven] = given }
    }

    suspend fun setAiModelSpeed(speed: String) {
        if (speed !in setOf("BALANCED", "DEEP", "COMPLEX")) return
        appContext.settingsDataStore.edit { it[Keys.aiModelSpeed] = speed }
    }

    suspend fun setAiCustomModel(model: String) {
        appContext.settingsDataStore.edit {
            it[Keys.aiCustomModel] = model.trim().take(80)
        }
    }

    suspend fun setConsumableBatchDaily(enabled: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.consumableBatchDaily] = enabled
        }
    }

    suspend fun setShowWellnessCard(show: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.showWellnessCard] = show
        }
    }

    suspend fun setPayTrackEnabled(enabled: Boolean) {
        appContext.settingsDataStore.edit {
            it[Keys.payTrackEnabled] = enabled
        }
    }

    suspend fun incrementAiUsage() {
        appContext.settingsDataStore.edit {
            it[Keys.aiUsageCount] = (it[Keys.aiUsageCount] ?: 0) + 1
        }
    }

    /** M7 reset: wipe every preference back to first-launch defaults. */
    suspend fun clearAll() {
        appContext.settingsDataStore.edit { it.clear() }
    }

    /**
     * M6: snapshot of user settings for backup files. Auto-backup folder
     * and run status are device-local and deliberately excluded.
     */
    fun settingsSnapshot(settings: AppSettings): Map<String, Any?> = mapOf(
        "themeMode" to settings.themeMode.name,
        "accentColor" to settings.accentColor.toLong(),
        "hideBalance" to settings.hideBalance,
        "cycleStartDay" to settings.cycleStartDay.toLong(),
        "weekStartDay" to settings.weekStartDay.toLong(),
        "weekendDays" to settings.weekendDays.sorted().joinToString(","),
        "dashboardCards" to settings.dashboardCards.joinToString(","),
        "dashboardWarrantyIntroduced" to settings.dashboardWarrantyIntroduced,
        "dailyReminderEnabled" to settings.dailyReminderEnabled,
        "dailyReminderHour" to settings.dailyReminderHour.toLong(),
        "dailyReminderMinute" to settings.dailyReminderMinute.toLong(),
        "billRemindersEnabled" to settings.billRemindersEnabled,
        "warrantyReminderOffsets" to settings.warrantyReminderOffsets,
        "budgetAlertsEnabled" to settings.budgetAlertsEnabled,
        "goalMilestoneEnabled" to settings.goalMilestoneEnabled,
        "rebateUnearnedFlatInterest" to settings.rebateUnearnedFlatInterest,
        "autoBackupEnabled" to settings.autoBackupEnabled,
        "autoBackupFrequency" to settings.autoBackupFrequency,
        "autoBackupWifiOnly" to settings.autoBackupWifiOnly,
        "autoBackupKeep" to settings.autoBackupKeep.toLong(),
        // M7: profile and widget choices travel with a backup. App-lock
        // settings deliberately do not: restoring a backup must never
        // enable a lock whose PIN the user may not know on this phone.
        "profileName" to settings.profileName,
        "profilePhotoUrl" to settings.profilePhotoUrl,
        "mainCurrency" to settings.mainCurrency,
        "widgetShowBalance" to settings.widgetShowBalance,
        "widgetWalletId" to settings.widgetWalletId,
        "widgetTheme" to settings.widgetTheme,
        // M9: model choice travels; AI consent, usage count and above
        // all the API key (SecureStore) never enter a backup.
        "aiModelSpeed" to settings.aiModelSpeed,
        "aiCustomModel" to settings.aiCustomModel,
        // M10 consumable preferences travel with a backup.
        "consumableBatchDaily" to settings.consumableBatchDaily,
        "showWellnessCard" to settings.showWellnessCard,
        "activeProfileId" to settings.activeProfileId,
        "homeSectionsByProfile" to settings.homeSectionsByProfile,
        "quickShortcutsByProfile" to settings.quickShortcutsByProfile
    )

    /** Applies a validated settings snapshot from a backup file. */
    suspend fun applySettingsSnapshot(snapshot: Map<String, Any?>) {
        appContext.settingsDataStore.edit { prefs ->
            (snapshot["themeMode"] as? String)?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
                    ?.let { mode -> prefs[Keys.themeMode] = mode.name }
            }
            (snapshot["accentColor"] as? Number)?.let {
                prefs[Keys.accentColor] = it.toInt()
            }
            (snapshot["hideBalance"] as? Boolean)?.let {
                prefs[Keys.hideBalance] = it
            }
            (snapshot["cycleStartDay"] as? Number)?.let {
                prefs[Keys.cycleStartDay] = it.toInt().coerceIn(1, 31)
            }
            (snapshot["weekendDays"] as? String)?.let { raw ->
                val days = raw.split(",").mapNotNull { part ->
                    part.trim().toIntOrNull()
                }.filter { day -> day in 1..7 }
                if (days.isNotEmpty()) {
                    prefs[Keys.weekendDays] = days.sorted().joinToString(",")
                    if (snapshot["weekStartDay"] == null) {
                        prefs[Keys.weekStartDay] = weekStartForWeekend(days.toSet())
                    }
                }
            }
            (snapshot["weekStartDay"] as? Number)?.let {
                val start = it.toInt().coerceIn(1, 7)
                prefs[Keys.weekStartDay] = start
                prefs[Keys.weekendDays] =
                    weekendForWeekStart(start).sorted().joinToString(",")
            }
            (snapshot["dashboardCards"] as? String)?.let { raw ->
                val restored = raw.split(",")
                    .map { part -> part.trim() }
                    .filter { key -> key in ALL_DASHBOARD_CARDS }
                    .distinct()
                prefs[Keys.dashboardCards] = restored.joinToString(",")
                // A backup that already knew the warranty card keeps
                // its on/off choice; an older backup gets the card
                // appended once by the settings flow (default on).
                prefs[Keys.dashboardWarrantyIntroduced] =
                    (snapshot["dashboardWarrantyIntroduced"] as? Boolean)
                        ?: ("warranty" in restored)
            }
            (snapshot["dailyReminderEnabled"] as? Boolean)?.let {
                prefs[Keys.dailyReminderEnabled] = it
            }
            (snapshot["dailyReminderHour"] as? Number)?.let {
                prefs[Keys.dailyReminderHour] = it.toInt().coerceIn(0, 23)
            }
            (snapshot["dailyReminderMinute"] as? Number)?.let {
                prefs[Keys.dailyReminderMinute] = it.toInt().coerceIn(0, 59)
            }
            (snapshot["billRemindersEnabled"] as? Boolean)?.let {
                prefs[Keys.billRemindersEnabled] = it
            }
            (snapshot["warrantyReminderOffsets"] as? String)?.let { raw ->
                // Keep only digits/commas; WarrantyMath validates the
                // actual offset values when scheduling.
                val cleaned = raw.filter { it.isDigit() || it == ',' }
                    .take(40)
                if (cleaned.isNotBlank()) {
                    prefs[Keys.warrantyReminderOffsets] = cleaned
                }
            }
            (snapshot["budgetAlertsEnabled"] as? Boolean)?.let {
                prefs[Keys.budgetAlertsEnabled] = it
            }
            (snapshot["goalMilestoneEnabled"] as? Boolean)?.let {
                prefs[Keys.goalMilestoneEnabled] = it
            }
            (snapshot["rebateUnearnedFlatInterest"] as? Boolean)?.let {
                prefs[Keys.rebateUnearnedFlatInterest] = it
            }
            (snapshot["autoBackupFrequency"] as? String)
                ?.takeIf { it in setOf("DAILY", "WEEKLY", "MONTHLY") }
                ?.let { prefs[Keys.autoBackupFrequency] = it }
            (snapshot["autoBackupWifiOnly"] as? Boolean)?.let {
                prefs[Keys.autoBackupWifiOnly] = it
            }
            (snapshot["autoBackupKeep"] as? Number)?.let {
                prefs[Keys.autoBackupKeep] = it.toInt().coerceIn(1, 60)
            }
            (snapshot["profileName"] as? String)?.let {
                prefs[Keys.profileName] = it.trim().take(60)
            }
            (snapshot["profilePhotoUrl"] as? String)?.let {
                prefs[Keys.profilePhotoUrl] = it.trim().take(500)
            }
            (snapshot["mainCurrency"] as? String)
                ?.takeIf { it.isNotBlank() }
                ?.let { prefs[Keys.mainCurrency] = it.trim().uppercase() }
            (snapshot["widgetShowBalance"] as? Boolean)?.let {
                prefs[Keys.widgetShowBalance] = it
            }
            (snapshot["widgetWalletId"] as? String)?.let {
                prefs[Keys.widgetWalletId] = it
            }
            (snapshot["widgetTheme"] as? String)
                ?.takeIf { it in setOf("SYSTEM", "LIGHT", "DARK") }
                ?.let { prefs[Keys.widgetTheme] = it }
            (snapshot["aiModelSpeed"] as? String)
                ?.takeIf { it in setOf("BALANCED", "DEEP", "COMPLEX") }
                ?.let { prefs[Keys.aiModelSpeed] = it }
            (snapshot["aiCustomModel"] as? String)?.let {
                prefs[Keys.aiCustomModel] = it.trim().take(80)
            }
            (snapshot["consumableBatchDaily"] as? Boolean)?.let {
                prefs[Keys.consumableBatchDaily] = it
            }
            (snapshot["showWellnessCard"] as? Boolean)?.let {
                prefs[Keys.showWellnessCard] = it
            }
            // Pre-profiles backups have no activeProfileId: their data
            // all belongs to 'personal', so land there after restore.
            prefs[Keys.activeProfileId] =
                (snapshot["activeProfileId"] as? String)
                    ?.takeIf { it.isNotBlank() } ?: "personal"
            (snapshot["homeSectionsByProfile"] as? String)?.let {
                prefs[Keys.homeSectionsByProfile] = it.take(4000)
            }
            (snapshot["quickShortcutsByProfile"] as? String)?.let {
                prefs[Keys.quickShortcutsByProfile] = it.take(4000)
            }
            // autoBackupEnabled is not restored: the folder permission is
            // device-local, so the user re-picks a folder and re-enables.
            // App-lock settings are never restored (see snapshot note).
        }
    }

    suspend fun setHomeSections(profileId: String, sections: List<String>) {
        val pid = profileId.trim().takeIf { it.isNotEmpty() } ?: "personal"
        val encoded = normalizeHomeSections(sections.joinToString(","))
            .joinToString(",")
        appContext.settingsDataStore.edit { prefs ->
            val others = (prefs[Keys.homeSectionsByProfile] ?: "")
                .split(";")
                .filter { it.isNotBlank() && it.substringBefore("|") != pid }
            prefs[Keys.homeSectionsByProfile] =
                (others + "$pid|$encoded").joinToString(";")
        }
    }

    suspend fun setQuickShortcuts(profileId: String, shortcuts: List<String>) {
        val pid = profileId.trim().takeIf { it.isNotEmpty() } ?: "personal"
        val encoded = normalizeQuickShortcuts(shortcuts.joinToString(","))
            .joinToString(",")
        appContext.settingsDataStore.edit { prefs ->
            val others = (prefs[Keys.quickShortcutsByProfile] ?: "")
                .split(";")
                .filter { it.isNotBlank() && it.substringBefore("|") != pid }
            prefs[Keys.quickShortcutsByProfile] =
                (others + "$pid|$encoded").joinToString(";")
        }
    }

    suspend fun setDashboardCards(cards: List<String>) {
        appContext.settingsDataStore.edit {
            it[Keys.dashboardCards] = cards.filter { key -> key in ALL_DASHBOARD_CARDS }
                .distinct().joinToString(",")
            it[Keys.dashboardWarrantyIntroduced] = true
        }
    }
}
