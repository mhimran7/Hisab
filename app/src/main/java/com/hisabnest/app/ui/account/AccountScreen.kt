package com.hisabnest.app.ui.account

import com.hisabnest.app.ui.common.pressToggleable

import com.hisabnest.app.ui.theme.Depth
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.dividerColor

import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hisabnest.app.BuildConfig
import com.hisabnest.app.R
import com.hisabnest.app.cloud.AuthOutcome
import com.hisabnest.app.cloud.CloudRepository
import com.hisabnest.app.cloud.CloudUser
import com.hisabnest.app.cloud.GoogleSignIn
import com.hisabnest.app.cloud.GoogleTokenResult
import com.hisabnest.app.ui.common.ProfileAvatar
import com.hisabnest.app.cloud.SyncOutcome
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.domain.AuthErrorKind
import com.hisabnest.app.domain.FirstSyncChoice
import com.hisabnest.app.domain.SyncConflict
import com.hisabnest.app.ui.common.ScreenHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * M8 account + cloud sync screen (kit 5.23). Guest mode is the
 * default forever; sign-in is only for optional sync. Without
 * google-services.json the screen explains cloud is not set up and
 * everything else keeps working offline.
 */
@HiltViewModel
class AccountViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext
    private val context: android.content.Context,
    private val cloudRepository: CloudRepository,
    private val settingsStore: SettingsStore,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    val isConfigured: Boolean get() = cloudRepository.isConfigured

    private val _user = MutableStateFlow(cloudRepository.currentUser())
    val user: StateFlow<CloudUser?> = _user.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _errorKind = MutableStateFlow<AuthErrorKind?>(null)
    val errorKind: StateFlow<AuthErrorKind?> = _errorKind.asStateFlow()

    private val _firstSyncChoice =
        MutableStateFlow<SyncOutcome.NeedsChoice?>(null)
    val firstSyncChoice: StateFlow<SyncOutcome.NeedsChoice?> =
        _firstSyncChoice.asStateFlow()

    private val _conflicts = MutableStateFlow<List<SyncConflict>>(emptyList())
    val conflicts: StateFlow<List<SyncConflict>> = _conflicts.asStateFlow()

    private val _conflictError = MutableStateFlow<String?>(null)
    val conflictError: StateFlow<String?> = _conflictError.asStateFlow()

    val remoteValues = cloudRepository.remoteValues

    init {
        // Conflicts an automatic sync resolved by newest-wins are
        // offered here for keep-mine / keep-cloud override.
        viewModelScope.launch {
            cloudRepository.autoConflicts.collect { auto ->
                if (auto.isNotEmpty() && _conflicts.value.isEmpty()) {
                    _conflicts.value = auto
                }
            }
        }
    }

    fun clearMessage() {
        _message.value = null
        _errorKind.value = null
    }

    fun showMessage(text: String) {
        _errorKind.value = null
        _message.value = text
    }

    private fun failedText(): String =
        context.getString(R.string.action_failed)

    fun signIn(email: String, password: String) =
        auth { cloudRepository.signIn(email, password) }

    fun signUp(email: String, password: String) =
        auth { cloudRepository.signUp(email, password) }

    private fun auth(block: suspend () -> AuthOutcome) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            when (val outcome = block()) {
                is AuthOutcome.Success -> {
                    _user.value = cloudRepository.currentUser()
                    _errorKind.value = null
                    // Auto sync was turned on and started by the
                    // repository on sign-in; tell the user plainly.
                    _message.value =
                        context.getString(R.string.sync_auto_started)
                    cloudRepository.registerFcmToken()
                }
                is AuthOutcome.Failure -> _errorKind.value = outcome.kind
                AuthOutcome.NotConfigured -> Unit
            }
            _busy.value = false
        }
    }

    fun signInWithGoogle(idToken: String) =
        auth { cloudRepository.signInWithGoogle(idToken) }

    fun sendPasswordReset(email: String, sentMessage: String) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            when (val outcome = cloudRepository.sendPasswordReset(email)) {
                is AuthOutcome.Success -> _message.value = sentMessage
                is AuthOutcome.Failure -> _errorKind.value = outcome.kind
                AuthOutcome.NotConfigured -> Unit
            }
            _busy.value = false
        }
    }

    fun resendVerification(sentMessage: String) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            val ok = runCatching {
                cloudRepository.resendVerification()
            }.getOrDefault(false)
            if (ok) {
                runCatching { cloudRepository.refreshCurrentUser() }
                    .getOrNull()?.let { _user.value = it }
            }
            _message.value = if (ok) sentMessage else failedText()
            _busy.value = false
        }
    }

    /**
     * Re-reads the Firebase user (reload) so a verification link
     * tapped in the inbox clears the "not verified" warning when
     * the user comes back. Silent: no busy spinner, no message.
     */
    fun refreshUser() {
        if (_user.value == null || _busy.value) return
        viewModelScope.launch {
            runCatching { cloudRepository.refreshCurrentUser() }
                .getOrNull()?.let { _user.value = it }
        }
    }

    /** Explicit "I've verified" check with feedback either way. */
    fun checkVerification(verifiedMessage: String, stillMessage: String) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            val fresh = runCatching {
                cloudRepository.refreshCurrentUser()
            }.getOrNull()
            if (fresh != null) _user.value = fresh
            _message.value = when {
                fresh == null -> failedText()
                fresh.emailVerified -> verifiedMessage
                else -> stillMessage
            }
            _busy.value = false
        }
    }

    fun signOut() {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            val ok = runCatching { cloudRepository.signOut() }.isSuccess
            if (ok) {
                _user.value = null
                _conflicts.value = emptyList()
            } else {
                _message.value = failedText()
            }
            _busy.value = false
        }
    }

    fun sync(
        choice: FirstSyncChoice? = null,
        wifiMessage: String,
        deniedMessage: String,
        failedMessage: String
    ) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            _firstSyncChoice.value = null
            when (val outcome = cloudRepository.sync(choice)) {
                is SyncOutcome.Success -> {
                    _message.value = context.getString(
                        R.string.sync_done, outcome.pushed, outcome.applied
                    )
                    _conflicts.value = outcome.conflicts
                }
                is SyncOutcome.NeedsChoice ->
                    _firstSyncChoice.value = outcome
                is SyncOutcome.Failure -> _message.value =
                    if (outcome.permissionDenied) deniedMessage
                    else failedMessage
                SyncOutcome.WifiOnlyBlocked -> _message.value = wifiMessage
                SyncOutcome.NotConfigured, SyncOutcome.NotSignedIn -> Unit
            }
            _busy.value = false
        }
    }

    fun resolveConflicts(keepLocal: Boolean, doneMessage: String) {
        if (_busy.value) return
        clearMessage()
        _conflictError.value = null
        viewModelScope.launch {
            _busy.value = true
            val ok = runCatching {
                cloudRepository.resolveConflicts(_conflicts.value, keepLocal)
            }.getOrDefault(false)
            if (ok) {
                _message.value = doneMessage
                _conflicts.value = emptyList()
            } else {
                // Keep the dialog (and conflicts) so the user can retry.
                _conflictError.value = failedText()
            }
            _busy.value = false
        }
    }

    fun dismissFirstSync() {
        _firstSyncChoice.value = null
    }

    fun dismissConflicts() {
        _conflicts.value = emptyList()
        _conflictError.value = null
    }

    fun deleteAccountGoogle(
        idToken: String,
        eraseLocal: Boolean,
        deletedMessage: String,
        onErasedLocal: () -> Unit,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            var success = false
            when (val outcome =
                cloudRepository.deleteAccountWithGoogle(idToken)) {
                is AuthOutcome.Success -> {
                    success = true
                    _user.value = null
                    _message.value = deletedMessage
                    if (eraseLocal) {
                        financeRepository.resetAllData()
                        runCatching { settingsStore.clearAll() }
                        onErasedLocal()
                    }
                }
                is AuthOutcome.Failure -> _errorKind.value = outcome.kind
                AuthOutcome.NotConfigured ->
                    _errorKind.value = AuthErrorKind.NOT_CONFIGURED
            }
            _busy.value = false
            onDone(success)
        }
    }

    fun deleteAccount(
        password: String,
        eraseLocal: Boolean,
        deletedMessage: String,
        onErasedLocal: () -> Unit,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (_busy.value) return
        clearMessage()
        viewModelScope.launch {
            _busy.value = true
            var success = false
            when (val outcome = cloudRepository.deleteAccount(password)) {
                is AuthOutcome.Success -> {
                    success = true
                    _user.value = null
                    _message.value = deletedMessage
                    if (eraseLocal) {
                        financeRepository.resetAllData()
                        runCatching { settingsStore.clearAll() }
                        onErasedLocal()
                    }
                }
                is AuthOutcome.Failure -> _errorKind.value = outcome.kind
                AuthOutcome.NotConfigured ->
                    _errorKind.value = AuthErrorKind.NOT_CONFIGURED
            }
            _busy.value = false
            onDone(success)
        }
    }

    fun setAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                settingsStore.setAutoSyncEnabled(enabled)
                cloudRepository.onAutoSyncToggled(enabled)
            }.onFailure { _message.value = failedText() }
        }
    }

    fun setSyncWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { settingsStore.setSyncWifiOnly(enabled) }
                .onFailure { _message.value = failedText() }
        }
    }

    fun setSyncSettings(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { settingsStore.setSyncSettingsEnabled(enabled) }
                .onFailure { _message.value = failedText() }
        }
    }

    fun setConsentAnalytics(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                settingsStore.setConsentAnalytics(enabled)
                cloudRepository.applyConsent()
            }.onFailure { _message.value = failedText() }
        }
    }

    fun setConsentCrashlytics(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                settingsStore.setConsentCrashlytics(enabled)
                cloudRepository.applyConsent()
            }.onFailure { _message.value = failedText() }
        }
    }
}

@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    settings: AppSettings,
    onBack: () -> Unit,
    onResetDone: () -> Unit = {}
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val errorKind by viewModel.errorKind.collectAsStateWithLifecycle()
    val firstSync by viewModel.firstSyncChoice.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val conflictError by viewModel.conflictError
        .collectAsStateWithLifecycle()
    val remote by viewModel.remoteValues.collectAsStateWithLifecycle()

    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var googleBusy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val wifiText = stringResource(R.string.sync_wifi_blocked)
    val deniedText = stringResource(R.string.sync_permission_denied)
    val failedText = stringResource(R.string.sync_failed)
    val conflictDoneText = stringResource(R.string.sync_conflict_resolved)
    val resetSentText = stringResource(R.string.account_reset_sent)
    val verificationSentText =
        stringResource(R.string.account_verification_sent)
    val deletedText = stringResource(R.string.account_deleted)
    val enterText = stringResource(R.string.auth_enter_email_password)
    val verifiedNowText =
        stringResource(R.string.account_email_verified_now)
    val stillUnverifiedText =
        stringResource(R.string.account_still_unverified)
    val googleCancelledText =
        stringResource(R.string.account_google_cancelled)
    val googleNoAccountText =
        stringResource(R.string.account_google_no_account)
    val googleFailedText = stringResource(R.string.account_google_failed)
    val googleNotReadyText =
        stringResource(R.string.account_google_not_ready)

    fun googleErrorMessage(result: GoogleTokenResult): String =
        when (result) {
            GoogleTokenResult.Cancelled -> googleCancelledText
            GoogleTokenResult.NoAccount -> googleNoAccountText
            GoogleTokenResult.NotReady -> googleNotReadyText
            else -> googleFailedText
        }

    fun startGoogleSignIn() {
        if (busy || googleBusy) return
        googleBusy = true
        scope.launch {
            when (val result = GoogleSignIn.requestIdToken(context)) {
                is GoogleTokenResult.Success ->
                    viewModel.signInWithGoogle(result.idToken)
                else -> viewModel.showMessage(googleErrorMessage(result))
            }
            googleBusy = false
        }
    }

    // Returning from the inbox verification link must clear the
    // warning without needing sign-out/in.
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            viewModel.refreshUser()
        }
    }

    fun startSync(choice: FirstSyncChoice? = null) {
        viewModel.sync(
            choice = choice,
            wifiMessage = wifiText,
            deniedMessage = deniedText,
            failedMessage = failedText
        )
    }

    // Tablet / landscape: cap content at 720dp, centred.
    val accountSidePadding = maxOf(
        16, (LocalConfiguration.current.screenWidthDp - 720) / 2
    ).dp
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = accountSidePadding, vertical = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.account_title),
                onBack = onBack
            )
        }

        if (busy) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }
        }
        message?.let { text ->
            item { NoticeCard(text) }
        }
        errorKind?.let { kind ->
            item {
                NoticeCard(
                    stringResource(
                        when (kind) {
                            AuthErrorKind.INVALID_EMAIL ->
                                R.string.auth_error_invalid_email
                            AuthErrorKind.WRONG_CREDENTIALS ->
                                R.string.auth_error_wrong
                            AuthErrorKind.EMAIL_IN_USE ->
                                R.string.auth_error_email_in_use
                            AuthErrorKind.WEAK_PASSWORD ->
                                R.string.auth_error_weak_password
                            AuthErrorKind.NETWORK ->
                                R.string.auth_error_network
                            AuthErrorKind.TOO_MANY_REQUESTS ->
                                R.string.auth_error_too_many
                            AuthErrorKind.REQUIRES_RECENT_LOGIN ->
                                R.string.auth_error_recent_login
                            AuthErrorKind.NOT_CONFIGURED,
                            AuthErrorKind.UNKNOWN ->
                                R.string.auth_error_unknown
                        }
                    )
                )
            }
        }

        if (remote.forceUpdate ||
            remote.minSupportedVersion > BuildConfig.VERSION_CODE
        ) {
            item {
                NoticeCard(
                    stringResource(
                        if (remote.forceUpdate) R.string.remote_force_update
                        else R.string.remote_update_available
                    )
                )
            }
        }

        if (!viewModel.isConfigured) {
            item {
                AccountCard {
                    Text(
                        stringResource(R.string.account_not_configured),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(
                            R.string.account_not_configured_caption
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (user == null) {
            item {
                AccountCard {
                    Text(
                        stringResource(R.string.account_guest),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.account_guest_caption),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = { startGoogleSignIn() },
                        enabled = !busy && !googleBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ButtonHeight)
                    ) {
                        Text(
                            stringResource(
                                R.string.account_continue_google
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.account_google_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = dividerColor()
                        )
                        Text(
                            stringResource(R.string.account_or),
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = dividerColor()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(stringResource(R.string.account_email), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = {
                            Text(stringResource(R.string.account_password), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(contentPadding = Sizes.ButtonPadding, onClick = {
                                if (email.isBlank() || password.isEmpty()) {
                                    viewModel.showMessage(enterText)
                                } else {
                                    viewModel.signIn(email, password)
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                        ) { Text(stringResource(R.string.account_sign_in), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                if (email.isBlank() || password.isEmpty()) {
                                    viewModel.showMessage(enterText)
                                } else {
                                    viewModel.signUp(email, password)
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight)
                        ) {
                            Text(
                                stringResource(R.string.account_create_account)
                            , maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                            if (email.isBlank()) {
                                viewModel.showMessage(enterText)
                            } else {
                                viewModel.sendPasswordReset(
                                    email, resetSentText
                                )
                            }
                        },
                        enabled = !busy
                    ) {
                        Text(stringResource(R.string.account_forgot_password))
                    }
                    if (email.isBlank() || password.isEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            enterText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            val signedIn = user!!
            item {
                AccountCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(
                            photoUrl = signedIn.photoUrl.ifBlank {
                                settings.profilePhotoUrl
                            },
                            name = signedIn.displayName.ifBlank {
                                settings.profileName
                            },
                            fallbackBackground =
                                MaterialTheme.colorScheme.primaryContainer,
                            fallbackTextColor =
                                MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.padding(horizontal = 6.dp))
                        Column(Modifier.weight(1f)) {
                            if (signedIn.displayName.isNotBlank()) {
                                Text(
                                    signedIn.displayName,
                                    style =
                                        MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                stringResource(
                                    R.string.account_signed_in_as,
                                    signedIn.email
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!signedIn.emailVerified) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.account_email_unverified),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Column {
                            TextButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                    viewModel.resendVerification(
                                        verificationSentText
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.ButtonHeight)
                            ) {
                                Text(
                                    stringResource(
                                        R.string.account_resend_verification
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(contentPadding = Sizes.ButtonPadding, onClick = {
                                    viewModel.checkVerification(
                                        verifiedNowText,
                                        stillUnverifiedText
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Sizes.ButtonHeight)
                            ) {
                                Text(
                                    stringResource(
                                        R.string.account_ive_verified
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (settings.lastSyncAt > 0) {
                            stringResource(
                                R.string.sync_last,
                                SimpleDateFormat(
                                    "dd MMM yyyy, hh:mm a", Locale.US
                                ).format(Date(settings.lastSyncAt))
                            )
                        } else {
                            stringResource(R.string.sync_never)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (settings.cloudSyncPending) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.sync_pending),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(contentPadding = Sizes.ButtonPadding, onClick = { startSync() },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) {
                        Text(
                            stringResource(
                                if (busy) R.string.sync_running
                                else R.string.sync_now
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ToggleRow(
                        title = stringResource(R.string.sync_auto),
                        caption = stringResource(R.string.sync_auto_caption),
                        checked = settings.autoSyncEnabled,
                        onChange = viewModel::setAutoSync
                    )
                    ToggleRow(
                        title = stringResource(R.string.sync_wifi_only),
                        caption = null,
                        checked = settings.syncWifiOnly,
                        onChange = viewModel::setSyncWifiOnly
                    )
                    ToggleRow(
                        title = stringResource(R.string.sync_settings),
                        caption = stringResource(
                            R.string.sync_settings_caption
                        ),
                        checked = settings.syncSettingsEnabled,
                        onChange = viewModel::setSyncSettings
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = { viewModel.signOut() },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) { Text(stringResource(R.string.account_sign_out)) }
                    Text(
                        stringResource(R.string.account_sign_out_caption),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                AccountCard {
                    Text(
                        stringResource(R.string.account_delete),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.account_delete_caption),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = { showDelete = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) { Text(stringResource(R.string.account_delete)) }
                }
            }
        }

        item {
            AccountCard {
                Text(
                    stringResource(R.string.account_privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                ToggleRow(
                    title = stringResource(R.string.consent_analytics),
                    caption = stringResource(
                        R.string.consent_analytics_caption
                    ),
                    checked = settings.consentAnalytics,
                    onChange = viewModel::setConsentAnalytics
                )
                ToggleRow(
                    title = stringResource(R.string.consent_crashlytics),
                    caption = stringResource(
                        R.string.consent_crashlytics_caption
                    ),
                    checked = settings.consentCrashlytics,
                    onChange = viewModel::setConsentCrashlytics
                )
            }
        }

    }

    firstSync?.let { needs ->
        AppAlertDialog(
            onDismissRequest = { viewModel.dismissFirstSync() },
            title = { Text(stringResource(R.string.sync_first_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(
                    stringResource(
                        R.string.sync_first_body,
                        needs.localCount, needs.cloudCount
                    )
                )
            },
            confirmButton = {
                Column {
                    Button(contentPadding = Sizes.ButtonPadding, onClick = { startSync(FirstSyncChoice.MERGE) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) { Text(stringResource(R.string.sync_first_merge), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                            startSync(FirstSyncChoice.UPLOAD_LOCAL)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) { Text(stringResource(R.string.sync_first_upload), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(contentPadding = Sizes.ButtonPadding, onClick = {
                            startSync(FirstSyncChoice.DOWNLOAD_CLOUD)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                    ) { Text(stringResource(R.string.sync_first_download), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            },
            dismissButton = {},
        tonalElevation = Depth.DialogElevation
    )
    }

    if (conflicts.isNotEmpty()) {
        AppAlertDialog(
            onDismissRequest = {
                if (!busy) viewModel.dismissConflicts()
            },
            title = { Text(stringResource(R.string.sync_conflict_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(
                        stringResource(
                            R.string.sync_conflict_body, conflicts.size
                        )
                    )
                    conflictError?.let { failure ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = failure,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (busy) {
                        Spacer(Modifier.height(10.dp))
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        viewModel.resolveConflicts(true, conflictDoneText)
                    },
                    enabled = !busy
                ) { Text(stringResource(R.string.sync_keep_mine), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        viewModel.resolveConflicts(false, conflictDoneText)
                    },
                    enabled = !busy
                ) { Text(stringResource(R.string.sync_keep_cloud), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showDelete) {
        var deletePassword by remember { mutableStateOf("") }
        var eraseLocal by rememberSaveable { mutableStateOf(false) }
        var deleteFailed by remember { mutableStateOf(false) }
        AppAlertDialog(
            onDismissRequest = { if (!busy) showDelete = false },
            title = { Text(stringResource(R.string.account_delete_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(
                        stringResource(
                            if (user?.isGoogle == true) {
                                R.string.account_delete_google_body
                            } else {
                                R.string.account_delete_body
                            }
                        )
                    )
                    Spacer(Modifier.height(12.dp))
                    if (user?.isGoogle != true) OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        label = {
                            Text(stringResource(R.string.account_password), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        title = stringResource(
                            R.string.account_delete_erase_local
                        ),
                        caption = stringResource(
                            R.string.account_delete_keep_local
                        ),
                        checked = eraseLocal,
                        onChange = { eraseLocal = it }
                    )
                    if (deleteFailed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.action_failed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (busy) {
                        Spacer(Modifier.height(10.dp))
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        deleteFailed = false
                        if (user?.isGoogle == true) {
                            if (!googleBusy) {
                                googleBusy = true
                                scope.launch {
                                    when (val result = GoogleSignIn
                                        .requestIdToken(context)) {
                                        is GoogleTokenResult.Success ->
                                            viewModel.deleteAccountGoogle(
                                                idToken = result.idToken,
                                                eraseLocal = eraseLocal,
                                                deletedMessage = deletedText,
                                                onErasedLocal = onResetDone,
                                                onDone = { success ->
                                                    if (success) {
                                                        showDelete = false
                                                    } else {
                                                        deleteFailed = true
                                                    }
                                                }
                                            )
                                        else -> {
                                            viewModel.showMessage(
                                                googleErrorMessage(result)
                                            )
                                            deleteFailed = true
                                        }
                                    }
                                    googleBusy = false
                                }
                            }
                        } else viewModel.deleteAccount(
                            password = deletePassword,
                            eraseLocal = eraseLocal,
                            deletedMessage = deletedText,
                            onErasedLocal = onResetDone,
                            onDone = { success ->
                                if (success) {
                                    showDelete = false
                                } else {
                                    deleteFailed = true
                                }
                            }
                        )
                    },
                    enabled = (user?.isGoogle == true ||
                        deletePassword.isNotEmpty()) && !busy && !googleBusy
                ) { Text(stringResource(R.string.account_delete), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showDelete = false },
                    enabled = !busy
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

@Composable
private fun AccountCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun NoticeCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Text(
            text,
            modifier = Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    caption: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressToggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
