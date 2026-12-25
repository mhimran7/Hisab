package com.hisabnest.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabnest.app.cloud.CloudRepository
import com.hisabnest.app.data.repo.DataPortRepository
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.notifications.AutoBackupScheduler
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.SecureStore
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.prefs.ThemeMode
import com.hisabnest.app.domain.LockoutPolicy
import com.hisabnest.app.domain.OnboardingPolicy
import com.hisabnest.app.domain.PinHasher
import com.hisabnest.app.widgets.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val application: Context,
    private val settingsStore: SettingsStore,
    private val financeRepository: FinanceRepository,
    private val dataPortRepository: DataPortRepository,
    private val secureStore: SecureStore,
    private val cloudRepository: CloudRepository
) : ViewModel() {

    /**
     * False until DataStore has emitted once. The lock/onboarding gate
     * waits for this so defaults can never flash unlocked content or
     * onboarding at an existing user.
     */
    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .onEach { _settingsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** Whether a PIN record exists in SecureStore (M7 app lock). */
    private val _hasPin = MutableStateFlow(secureStore.hasPin())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _pinLockoutUntil =
        MutableStateFlow(secureStore.pinLockoutUntil())
    val pinLockoutUntil: StateFlow<Long> = _pinLockoutUntil.asStateFlow()

    /** null while checking, true when the encrypted database opened and wrote. */
    private val _databaseReady = MutableStateFlow<Boolean?>(null)
    val databaseReady: StateFlow<Boolean?> = _databaseReady.asStateFlow()

    init {
        viewModelScope.launch {
            _databaseReady.value = runCatching {
                financeRepository.ensureSeeded()
                true
            }.getOrDefault(false)
            // M7: an existing user who already has wallets must never
            // see onboarding; mark it done for them permanently.
            runCatching {
                val current = settingsStore.settings.first()
                val walletCount = financeRepository.wallets.first().size
                if (OnboardingPolicy.shouldMarkDoneForExistingUser(
                        current.onboardingDone, walletCount
                    )
                ) {
                    settingsStore.setOnboardingDone(true)
                }
            }
            runCatching { financeRepository.checkBudgetAlerts() }
            runCatching { financeRepository.rescheduleReminders() }
            // M6 maintenance on app open: 30-day trash purge, due auto
            // backup, and (re)scheduling both alarms.
            runCatching { dataPortRepository.purgeTrash() }
            runCatching {
                // Read DataStore directly: the StateFlow may still hold
                // defaults before its first emission.
                val current = settingsStore.settings.first()
                if (AutoBackupScheduler.isAutoBackupDue(
                        current, System.currentTimeMillis()
                    )
                ) {
                    dataPortRepository.runAutoBackup()
                }
                AutoBackupScheduler.scheduleAll(
                    application, settingsStore.settings.first()
                )
            }
            // M8 cloud: consent first (default off), then Remote
            // Config defaults/fetch, then optional auto-sync. All
            // no-op when Firebase is not configured (guest mode).
            runCatching { cloudRepository.applyConsent() }
            runCatching { cloudRepository.refreshRemoteConfig() }
            // Auto cloud sync: signed in = sync on app open (restore
            // anything new, flush the offline queue), then watch
            // local changes + connectivity for the rest of the
            // session. No manual step for the user.
            runCatching {
                cloudRepository.startAutoSync()
                cloudRepository.autoSyncNow()
            }
        }
    }

    // M9 AI settings (kit 5.16). The API key itself is in SecureStore.
    fun setAiConsentGiven(given: Boolean) {
        viewModelScope.launch { settingsStore.setAiConsentGiven(given) }
    }

    fun setAiModelSpeed(speed: String) {
        viewModelScope.launch { settingsStore.setAiModelSpeed(speed) }
    }

    fun setAiCustomModel(model: String) {
        viewModelScope.launch { settingsStore.setAiCustomModel(model) }
    }

    fun setConsumableBatchDaily(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setConsumableBatchDaily(enabled)
        }
    }

    fun setShowWellnessCard(show: Boolean) {
        viewModelScope.launch { settingsStore.setShowWellnessCard(show) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setAccentColor(argb: Int) {
        viewModelScope.launch { settingsStore.setAccentColor(argb) }
    }

    fun setHideBalance(hidden: Boolean) {
        viewModelScope.launch { settingsStore.setHideBalance(hidden) }
    }

    fun setCycleStartDay(day: Int) {
        viewModelScope.launch { settingsStore.setCycleStartDay(day) }
    }

    fun setWeekStartDay(day: Int) {
        viewModelScope.launch { settingsStore.setWeekStartDay(day) }
    }

    fun setRebateUnearnedFlatInterest(rebate: Boolean) {
        viewModelScope.launch { settingsStore.setRebateUnearnedFlatInterest(rebate) }
    }

    fun setDashboardCards(cards: List<String>) {
        viewModelScope.launch { settingsStore.setDashboardCards(cards) }
    }

    fun setHomeSections(sections: List<String>) {
        val profileId = settings.value.activeProfileId
        viewModelScope.launch {
            settingsStore.setHomeSections(profileId, sections)
        }
    }

    fun setQuickShortcuts(shortcuts: List<String>) {
        val profileId = settings.value.activeProfileId
        viewModelScope.launch {
            settingsStore.setQuickShortcuts(profileId, shortcuts)
        }
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDailyReminderEnabled(enabled)
            financeRepository.rescheduleReminders()
        }
    }

    fun setDailyReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setDailyReminderTime(hour, minute)
            financeRepository.rescheduleReminders()
        }
    }

    fun setBillRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setBillRemindersEnabled(enabled)
            financeRepository.rescheduleReminders()
        }
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBudgetAlertsEnabled(enabled) }
    }

    fun setGoalMilestoneEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setGoalMilestoneEnabled(enabled) }
    }

    fun setNotificationRationaleSeen(seen: Boolean) {
        viewModelScope.launch { settingsStore.setNotificationRationaleSeen(seen) }
    }

    // ---- M7 profile / onboarding ----

    fun setProfileName(name: String) {
        viewModelScope.launch { settingsStore.setProfileName(name) }
    }

    fun setMainCurrency(currency: String) {
        viewModelScope.launch {
            settingsStore.setMainCurrency(currency)
            WidgetUpdater.updateAll(application)
        }
    }

    fun setOnboardingDone(done: Boolean) {
        viewModelScope.launch { settingsStore.setOnboardingDone(done) }
    }

    fun setConsents(analytics: Boolean, ads: Boolean) {
        viewModelScope.launch { settingsStore.setConsents(analytics, ads) }
    }

    // ---- M7 app lock (kit 5.21) ----

    /**
     * Verifies a PIN, counting failures toward the exponential
     * lockout. Returns true only on an exact match outside lockout.
     */
    fun verifyPin(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (LockoutPolicy.isLockedOut(secureStore.pinLockoutUntil(), now)) {
            return false
        }
        val ok = PinHasher.verify(pin, secureStore.pinRecord())
        if (ok) {
            secureStore.clearPinFailureState()
            _pinLockoutUntil.value = 0L
        } else {
            val attempts = secureStore.failedPinAttempts() + 1
            val until = now + LockoutPolicy.lockoutMillis(attempts)
            secureStore.setPinFailureState(attempts, until)
            _pinLockoutUntil.value = until
        }
        return ok
    }

    /** Sets/replaces the PIN and turns the lock on. */
    fun setPin(pin: String, onDone: (Boolean) -> Unit = {}) {
        // PBKDF2 is deliberately slow; keep it off the main thread.
        viewModelScope.launch(Dispatchers.Default) {
            val ok = runCatching {
                secureStore.setPinRecord(PinHasher.createRecord(pin))
                secureStore.clearPinFailureState()
                _pinLockoutUntil.value = 0L
                _hasPin.value = true
                settingsStore.setPinLength(pin.length)
                settingsStore.setAppLockEnabled(true)
            }.isSuccess
            withContext(Dispatchers.Main) { onDone(ok) }
        }
    }

    /** Turns the lock off and deletes the PIN record. */
    fun disablePin(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching {
                settingsStore.setAppLockEnabled(false)
                settingsStore.setBiometricEnabled(false)
                settingsStore.setDeviceCredentialEnabled(false)
                secureStore.setPinRecord(null)
                secureStore.clearPinFailureState()
                _pinLockoutUntil.value = 0L
                _hasPin.value = false
            }.isSuccess
            onDone(ok)
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBiometricEnabled(enabled) }
    }

    fun setDeviceCredentialEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDeviceCredentialEnabled(enabled)
        }
    }

    fun setLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch { settingsStore.setLockTimeoutSeconds(seconds) }
    }

    fun setBlockScreenshots(block: Boolean) {
        viewModelScope.launch { settingsStore.setBlockScreenshots(block) }
    }

    // ---- M7 widgets (kit 5.20) ----

    fun setWidgetShowBalance(show: Boolean) {
        viewModelScope.launch {
            settingsStore.setWidgetShowBalance(show)
            WidgetUpdater.updateAll(application)
        }
    }

    fun setWidgetWalletId(walletId: String) {
        viewModelScope.launch {
            settingsStore.setWidgetWalletId(walletId)
            WidgetUpdater.updateAll(application)
        }
    }

    fun setWidgetTheme(theme: String) {
        viewModelScope.launch {
            settingsStore.setWidgetTheme(theme)
            WidgetUpdater.updateAll(application)
        }
    }

    /**
     * M7 reset: delete all finance data and preferences and return to
     * first-launch state (onboarding, lock off). The encrypted database
     * file and its Keystore passphrase stay, emptied and re-seeded, so
     * the next launch opens cleanly.
     */
    fun resetAllData(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching {
                financeRepository.resetAllData()
                settingsStore.clearAll()
                secureStore.clearUserSecrets()
                _hasPin.value = false
                _pinLockoutUntil.value = 0L
                financeRepository.ensureSeeded()
                financeRepository.rescheduleReminders()
                WidgetUpdater.updateAll(application)
            }.isSuccess
            onDone(ok)
        }
    }
}
