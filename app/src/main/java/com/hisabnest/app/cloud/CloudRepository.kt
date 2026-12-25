package com.hisabnest.app.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.android.gms.tasks.Task
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.hisabnest.app.BuildConfig
import androidx.room.InvalidationTracker
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.BackupRow
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.DataPortRepository
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.domain.AuthErrorKind
import com.hisabnest.app.domain.AuthErrorMapping
import com.hisabnest.app.domain.FirstSyncChoice
import com.hisabnest.app.domain.FirstSyncPolicy
import com.hisabnest.app.domain.RemoteValues
import com.hisabnest.app.domain.SyncConflict
import com.hisabnest.app.domain.PerfStats
import com.hisabnest.app.domain.SyncBackoff
import com.hisabnest.app.domain.SyncMerge
import com.hisabnest.app.domain.SyncRow
import com.hisabnest.app.notifications.AutoBackupScheduler
import com.hisabnest.app.notifications.Notifier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class CloudUser(
    val uid: String,
    val email: String,
    val emailVerified: Boolean,
    val displayName: String = "",
    val photoUrl: String = "",
    val isGoogle: Boolean = false
)

sealed interface AuthOutcome {
    data class Success(val user: CloudUser) : AuthOutcome
    data class Failure(val kind: AuthErrorKind) : AuthOutcome
    object NotConfigured : AuthOutcome
}

sealed interface SyncOutcome {
    data class Success(
        val pushed: Int,
        val applied: Int,
        val conflicts: List<SyncConflict>,
        val at: Long
    ) : SyncOutcome

    /** First sync for this account with data on both sides. */
    data class NeedsChoice(val localCount: Int, val cloudCount: Int) :
        SyncOutcome

    data class Failure(val message: String, val permissionDenied: Boolean) :
        SyncOutcome

    object NotConfigured : SyncOutcome
    object NotSignedIn : SyncOutcome
    object WifiOnlyBlocked : SyncOutcome
}

/**
 * M8 cloud layer (kit 5.23/5.26): Firebase Auth, optional Firestore
 * sync, Remote Config, FCM token, consent-gated Analytics and
 * Crashlytics. Every entry point checks [FirebaseAvailability]
 * first; without google-services.json this is all no-op and the app
 * stays a fully offline guest app. Sign-in is never required.
 *
 * Firestore layout: users/{uid}/{table}/{id} for each syncable table
 * (M6 backup row fields plus _syncUpdatedAt/_syncDeleted), plus
 * users/{uid}/settings/profile and users/{uid}/devices/{token}.
 * PIN/lock settings never sync.
 */
@Singleton
class CloudRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val dataPortRepository: DataPortRepository,
    private val financeRepository: FinanceRepository,
    private val database: AppDatabase
) {
    /**
     * Auto-sync engine state. Signing in turns auto sync on (the
     * sign-in screen says so before the user taps): restore/merge
     * runs immediately, every local data change marks a persisted
     * pending flag and schedules a debounced sync, connectivity
     * coming back retries a pending sync, and a periodic alarm
     * (AutoBackupScheduler KIND_CLOUD_SYNC) covers the app being
     * closed. All syncs serialise on [syncMutex].
     */
    private val autoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val changeGeneration = AtomicLong(0)
    @Volatile private var suppressChangeTracking = false
    @Volatile private var autoSyncStarted = false
    private var debounceJob: Job? = null
    private var retryJob: Job? = null
    /** Consecutive auto-sync failures, for retry backoff. */
    @Volatile private var consecutiveSyncFailures = 0

    private val _autoConflicts =
        MutableStateFlow<List<SyncConflict>>(emptyList())
    /** Conflicts an automatic sync kept the newest side of. */
    val autoConflicts: StateFlow<List<SyncConflict>> =
        _autoConflicts.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    /**
     * Starts change + connectivity watching. Idempotent; safe to
     * call on every app open and after sign-in. No-op unconfigured.
     */
    fun startAutoSync() {
        if (!isConfigured || autoSyncStarted) return
        autoSyncStarted = true
        runCatching {
            database.invalidationTracker.addObserver(
                object : InvalidationTracker.Observer(
                    DataPortRepository.SYNCABLE_TABLES.toTypedArray()
                ) {
                    override fun onInvalidated(tables: Set<String>) {
                        onLocalDataChanged()
                    }
                }
            )
        }
        runCatching {
            val manager = context.getSystemService(
                ConnectivityManager::class.java
            ) ?: return@runCatching
            manager.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addCapability(
                        NetworkCapabilities.NET_CAPABILITY_INTERNET
                    )
                    .build(),
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        // Connection is back: flush the offline queue.
                        autoScope.launch {
                            val settings = settingsStore.settings.first()
                            if (settings.cloudSyncPending) {
                                autoSyncNow()
                            }
                        }
                    }
                }
            )
        }
    }

    private fun onLocalDataChanged() {
        if (suppressChangeTracking) return
        changeGeneration.incrementAndGet()
        autoScope.launch {
            val settings = settingsStore.settings.first()
            if (!settings.autoSyncEnabled || currentUser() == null) {
                return@launch
            }
            // Persisted queue first: if the app is killed or the
            // sync fails offline, the next open / connection /
            // periodic alarm retries instead of losing the change.
            settingsStore.setCloudSyncPending(true)
            debounceJob?.cancel()
            debounceJob = autoScope.launch {
                delay(CHANGE_DEBOUNCE_MILLIS)
                autoSyncNow()
            }
        }
    }

    /**
     * One automatic sync when signed in with auto sync on. Never
     * asks the first-sync question: the first sync merges (cloud
     * wins only for seeded-default id collisions, see SyncMerge),
     * later syncs are last-write-wins with conflicts surfaced on
     * [autoConflicts] for the keep-mine/keep-cloud override.
     */
    suspend fun autoSyncNow(): SyncOutcome? {
        if (!isConfigured || currentUser() == null) return null
        val settings = settingsStore.settings.first()
        if (!settings.autoSyncEnabled) return null
        val startedAt = System.currentTimeMillis()
        val outcome = sync(automatic = true)
        PerfStats.record(
            "cloud_sync",
            System.currentTimeMillis() - startedAt
        )
        if (outcome is SyncOutcome.Failure ||
            outcome is SyncOutcome.WifiOnlyBlocked
        ) {
            consecutiveSyncFailures++
            scheduleRetry()
        } else if (outcome is SyncOutcome.Success) {
            consecutiveSyncFailures = 0
        }
        return outcome
    }

    private fun scheduleRetry() {
        // Circuit-breaker backoff: 5 -> 10 -> 20 -> 40 -> 60 min
        // cap while failures repeat. The pending queue is
        // persisted and connectivity/local changes still trigger
        // an immediate attempt, so nothing waits on this alone.
        val wait = SyncBackoff.delayMillis(consecutiveSyncFailures)
        retryJob?.cancel()
        retryJob = autoScope.launch {
            delay(wait)
            autoSyncNow()
        }
    }

    /** Sign-in is the consent point: auto sync on + sync now. */
    private suspend fun enableAutoSyncAfterSignIn() {
        runCatching { settingsStore.setAutoSyncEnabled(true) }
        startAutoSync()
        runCatching {
            AutoBackupScheduler.scheduleCloudSync(context)
        }
        autoScope.launch { autoSyncNow() }
    }

    /** Toggle from the account screen. */
    fun onAutoSyncToggled(enabled: Boolean) {
        if (enabled) {
            startAutoSync()
            runCatching {
                AutoBackupScheduler.scheduleCloudSync(context)
            }
            autoScope.launch { autoSyncNow() }
        } else {
            debounceJob?.cancel()
            retryJob?.cancel()
        }
    }

    private val _remoteValues = MutableStateFlow(RemoteValues())
    val remoteValues: StateFlow<RemoteValues> = _remoteValues.asStateFlow()

    val isConfigured: Boolean get() = FirebaseAvailability.isReady(context)

    fun currentUser(): CloudUser? {
        if (!isConfigured) return null
        val user = runCatching { FirebaseAuth.getInstance().currentUser }
            .getOrNull() ?: return null
        return CloudUser(
            uid = user.uid,
            email = user.email.orEmpty(),
            emailVerified = user.isEmailVerified,
            displayName = user.displayName.orEmpty(),
            photoUrl = user.photoUrl?.toString().orEmpty(),
            isGoogle = user.providerData.any {
                it.providerId == GoogleAuthProvider.PROVIDER_ID
            }
        )
    }

    // ------------------------------------------------------------ auth

    suspend fun signUp(email: String, password: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        return runCatching {
            val result = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email.trim(), password)
                .awaitTask()
            runCatching { result.user?.sendEmailVerification()?.awaitTask() }
            applyProfileFromAccount()
            enableAutoSyncAfterSignIn()
            AuthOutcome.Success(currentUser()!!)
        }.getOrElse { AuthOutcome.Failure(mapAuthError(it)) }
    }

    suspend fun signIn(email: String, password: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        return runCatching {
            FirebaseAuth.getInstance()
                .signInWithEmailAndPassword(email.trim(), password)
                .awaitTask()
            applyProfileFromAccount()
            enableAutoSyncAfterSignIn()
            AuthOutcome.Success(currentUser()!!)
        }.getOrElse { AuthOutcome.Failure(mapAuthError(it)) }
    }

    /** Signs in with a Google ID token from Credential Manager. */
    suspend fun signInWithGoogle(idToken: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        return runCatching {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            FirebaseAuth.getInstance()
                .signInWithCredential(credential).awaitTask()
            // Name + photo from the Google account fill the profile.
            applyProfileFromAccount()
            enableAutoSyncAfterSignIn()
            AuthOutcome.Success(currentUser()!!)
        }.getOrElse { AuthOutcome.Failure(mapAuthError(it)) }
    }

    private suspend fun applyProfileFromAccount() {
        val user = currentUser() ?: return
        runCatching {
            settingsStore.setProfileFromAccount(
                user.displayName, user.photoUrl
            )
        }
    }

    suspend fun sendPasswordReset(email: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        return runCatching {
            FirebaseAuth.getInstance()
                .sendPasswordResetEmail(email.trim()).awaitTask()
            AuthOutcome.Success(CloudUser("", email.trim(), false))
        }.getOrElse { AuthOutcome.Failure(mapAuthError(it)) }
    }

    /**
     * Reloads the signed-in user from Firebase so emailVerified
     * reflects a verification link tapped outside the app (the
     * cached FirebaseUser never updates on its own). Returns the
     * fresh user, or the cached one if the reload fails offline.
     */
    suspend fun refreshCurrentUser(): CloudUser? {
        if (!isConfigured) return null
        val user = runCatching { FirebaseAuth.getInstance().currentUser }
            .getOrNull() ?: return null
        runCatching { user.reload().awaitTask() }
        return currentUser()
    }

    suspend fun resendVerification(): Boolean {
        if (!isConfigured) return false
        return runCatching {
            val user = FirebaseAuth.getInstance().currentUser
                ?: return@runCatching false
            runCatching { user.reload().awaitTask() }
            if (user.isEmailVerified) return@runCatching true
            user.sendEmailVerification().awaitTask()
            true
        }.getOrDefault(false)
    }

    suspend fun signOut() {
        debounceJob?.cancel()
        retryJob?.cancel()
        _autoConflicts.value = emptyList()
        if (isConfigured) runCatching { FirebaseAuth.getInstance().signOut() }
        settingsStore.clearSyncBookkeeping()
    }

    /**
     * Deletes the Firestore subtree (all syncable collections,
     * settings, device tokens) and then the Auth user. Requires the
     * account password for re-authentication. Local data is the
     * caller's choice and is not touched here. Firebase may keep
     * backups for a purge window (kit note: 24-48 hours).
     */
    suspend fun deleteAccount(password: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        val email = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        return deleteAccountWithCredential(
            EmailAuthProvider.getCredential(email, password)
        )
    }

    /** Delete for Google users: re-authenticate with a fresh token. */
    suspend fun deleteAccountWithGoogle(idToken: String): AuthOutcome {
        if (!isConfigured) return AuthOutcome.NotConfigured
        return deleteAccountWithCredential(
            GoogleAuthProvider.getCredential(idToken, null)
        )
    }

    private suspend fun deleteAccountWithCredential(
        credential: com.google.firebase.auth.AuthCredential
    ): AuthOutcome {
        val user = FirebaseAuth.getInstance().currentUser
            ?: return AuthOutcome.Failure(AuthErrorKind.UNKNOWN)
        val email = user.email.orEmpty()
        return runCatching {
            user.reauthenticate(credential).awaitTask()
            val db = FirebaseFirestore.getInstance()
            val root = db.collection("users").document(user.uid)
            for (table in DataPortRepository.SYNCABLE_TABLES +
                listOf("settings", "devices")
            ) {
                val docs = root.collection(table).get().awaitTask()
                docs.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().awaitTask()
                }
            }
            user.delete().awaitTask()
            settingsStore.clearSyncBookkeeping()
            AuthOutcome.Success(CloudUser(user.uid, email, false))
        }.getOrElse { AuthOutcome.Failure(mapAuthError(it)) }
    }

    private fun mapAuthError(error: Throwable): AuthErrorKind =
        if (error is FirebaseAuthException) {
            AuthErrorMapping.fromCode(error.errorCode)
        } else {
            AuthErrorKind.UNKNOWN
        }

    // ------------------------------------------------------------ sync

    /**
     * Runs one sync. With [choice] null, a first sync that needs the
     * user's decision returns [SyncOutcome.NeedsChoice] and changes
     * nothing. Merge is last-write-wins (see SyncMerge); conflicts
     * are reported for the keep-mine/keep-cloud dialog.
     */
    suspend fun sync(
        choice: FirstSyncChoice? = null,
        automatic: Boolean = false
    ): SyncOutcome = syncMutex.withLock {
        syncLocked(choice, automatic)
    }

    private suspend fun syncLocked(
        choice: FirstSyncChoice?,
        automatic: Boolean
    ): SyncOutcome {
        if (!isConfigured) return SyncOutcome.NotConfigured
        val user = currentUser() ?: return SyncOutcome.NotSignedIn
        val settings = settingsStore.settings.first()
        if (settings.syncWifiOnly && !isOnWifi()) {
            // Queued, not dropped: Wi-Fi returning (network
            // callback) or the periodic alarm retries it.
            settingsStore.setCloudSyncPending(true)
            return SyncOutcome.WifiOnlyBlocked
        }
        val generationAtStart = changeGeneration.get()
        _syncing.value = true
        return try {
            val db = FirebaseFirestore.getInstance()
            val root = db.collection("users").document(user.uid)
            val localRows = localSyncRows()
            val cloudRows = fetchCloudRows(root)

            val firstSyncForAccount =
                settings.lastSyncAt == 0L || settings.lastSyncUid != user.uid
            val effectiveChoice = choice ?: run {
                if (!automatic && FirstSyncPolicy.needsChoice(
                        localRows.size, cloudRows.size,
                        settings.lastSyncAt, settings.lastSyncUid, user.uid
                    )
                ) {
                    _syncing.value = false
                    return SyncOutcome.NeedsChoice(
                        localRows.size, cloudRows.size
                    )
                }
                // Automatic first sync merges with no question:
                // cloud data comes back, this phone's data goes up.
                FirstSyncPolicy.automaticChoice(localRows.size, cloudRows.size)
            }

            val now = System.currentTimeMillis()
            var pushed = 0
            var applied = 0
            var conflicts: List<SyncConflict> = emptyList()
            when (effectiveChoice) {
                FirstSyncChoice.UPLOAD_LOCAL -> {
                    // Honour "upload mine": cloud-only rows are
                    // tombstoned so they cannot resurrect later.
                    val localKeys = localRows.map { it.key }.toSet()
                    val tombstones = cloudRows
                        .filter { it.key !in localKeys && !it.deleted }
                        .map {
                            it.copy(
                                updatedAt = now, deleted = true,
                                rev = it.rev + 1
                            )
                        }
                    pushRows(root, localRows + tombstones)
                    pushed = localRows.size + tombstones.size
                }
                FirstSyncChoice.DOWNLOAD_CLOUD -> {
                    applied = applyCloudRowsWrapped(cloudRows, replace = true)
                }
                FirstSyncChoice.MERGE -> {
                    val lastSyncAt =
                        if (settings.lastSyncUid == user.uid) {
                            settings.lastSyncAt
                        } else {
                            0L
                        }
                    val result = SyncMerge.merge(
                        localRows, cloudRows, lastSyncAt, now,
                        cloudWinsCollisions = firstSyncForAccount
                    )
                    pushRows(root, result.toPush)
                    applied = applyCloudRowsWrapped(result.toApply, replace = false)
                    pushed = result.toPush.size
                    conflicts = result.conflicts
                }
            }
            if (settings.syncSettingsEnabled) {
                runCatching { syncSettingsDoc(root) }
            }
            runCatching { registerFcmToken() }
            settingsStore.setLastSync(now, user.uid, "OK")
            if (automatic && conflicts.isNotEmpty()) {
                _autoConflicts.value = conflicts
            }
            // Clear the offline queue only if nothing changed
            // while this sync was running.
            if (changeGeneration.get() == generationAtStart) {
                settingsStore.setCloudSyncPending(false)
            }
            logEvent("cloud_sync")
            _syncing.value = false
            SyncOutcome.Success(pushed, applied, conflicts, now)
        } catch (error: Exception) {
            _syncing.value = false
            // Offline / transient failure: stay queued for the
            // network callback, next app open, or periodic alarm.
            runCatching { settingsStore.setCloudSyncPending(true) }
            val denied = error is FirebaseFirestoreException &&
                error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            settingsStore.setLastSync(
                settings.lastSyncAt, user.uid,
                if (denied) "PERMISSION_DENIED" else "ERROR"
            )
            SyncOutcome.Failure(error.message.orEmpty(), denied)
        }
    }

    /**
     * Applies the user's keep-mine / keep-cloud decision for the
     * conflicts reported by the last merge (the LWW winner was
     * already applied; choosing the other side overwrites it).
     */
    suspend fun resolveConflicts(
        conflicts: List<SyncConflict>,
        keepLocal: Boolean
    ): Boolean {
        if (!isConfigured || conflicts.isEmpty()) return false
        val user = currentUser() ?: return false
        return syncMutex.withLock { runCatching {
            val root = FirebaseFirestore.getInstance()
                .collection("users").document(user.uid)
            val now = System.currentTimeMillis()
            if (keepLocal) {
                pushRows(
                    root,
                    conflicts.map {
                        it.local.copy(
                            updatedAt = now, rev = it.local.rev + 1
                        )
                    }
                )
            } else {
                applyCloudRowsWrapped(
                    conflicts.map {
                        it.cloud.copy(
                            updatedAt = now, rev = it.cloud.rev + 1
                        )
                    },
                    replace = false
                )
            }
            _autoConflicts.value = emptyList()
            true
        }.getOrDefault(false) }
    }

    private suspend fun localSyncRows(): List<SyncRow> {
        val snapshot = dataPortRepository.syncSnapshot()
        return snapshot.flatMap { (table, rows) ->
            rows.map { row -> rowToSyncRow(table, row) }
        }
    }

    private fun rowToSyncRow(table: String, row: BackupRow): SyncRow {
        val id = (row["id"] as? String)
            ?: "${row["recordId"]}_${row["labelId"]}"
        val updatedAt = (row["updatedAt"] as? Number)?.toLong()
            ?: (row["createdAt"] as? Number)?.toLong() ?: 0L
        return SyncRow(
            table = table,
            id = id,
            updatedAt = updatedAt,
            deleted = row["deletedAt"] != null,
            rev = (row["rev"] as? Number)?.toInt() ?: 1,
            fields = row
        )
    }

    private suspend fun fetchCloudRows(
        root: com.google.firebase.firestore.DocumentReference
    ): List<SyncRow> {
        val rows = mutableListOf<SyncRow>()
        for (table in DataPortRepository.SYNCABLE_TABLES) {
            val docs = root.collection(table).get().awaitTask()
            for (doc in docs.documents) {
                val data = doc.data ?: continue
                val fields = data.filterKeys {
                    it != SYNC_UPDATED_AT && it != SYNC_DELETED
                }
                rows += SyncRow(
                    table = table,
                    id = doc.id,
                    updatedAt = (data[SYNC_UPDATED_AT] as? Number)
                        ?.toLong()
                        ?: (fields["updatedAt"] as? Number)?.toLong() ?: 0L,
                    deleted = data[SYNC_DELETED] as? Boolean
                        ?: (fields["deletedAt"] != null),
                    rev = (fields["rev"] as? Number)?.toInt() ?: 1,
                    fields = fields
                )
            }
        }
        return rows
    }

    private suspend fun pushRows(
        root: com.google.firebase.firestore.DocumentReference,
        rows: List<SyncRow>
    ) {
        if (rows.isEmpty()) return
        val db = FirebaseFirestore.getInstance()
        rows.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { row ->
                val data = HashMap<String, Any?>(row.fields)
                data[SYNC_UPDATED_AT] = row.updatedAt
                data[SYNC_DELETED] = row.deleted
                if (row.deleted && data["deletedAt"] == null &&
                    row.table != "record_labels"
                ) {
                    data["deletedAt"] = row.updatedAt
                }
                batch.set(
                    root.collection(row.table).document(row.id), data
                )
            }
            batch.commit().awaitTask()
        }
    }

    /** Returns how many rows were applied locally. */
    private suspend fun applyCloudRowsWrapped(
        rows: List<SyncRow>,
        replace: Boolean
    ): Int {
        // Writing cloud rows locally is not a local change; do not
        // let it re-queue another sync.
        suppressChangeTracking = true
        try {
            return applyCloudRows(rows, replace)
        } finally {
            suppressChangeTracking = false
        }
    }

    private suspend fun applyCloudRows(
        rows: List<SyncRow>,
        replace: Boolean
    ): Int {
        val labelDeletes = rows
            .filter { it.table == "record_labels" && it.deleted }
            .mapNotNull { row ->
                val recordId = row.fields["recordId"] as? String
                val labelId = row.fields["labelId"] as? String
                if (recordId != null && labelId != null) {
                    recordId to labelId
                } else {
                    null
                }
            }
        val upserts = rows.filterNot {
            it.table == "record_labels" && it.deleted
        }
        val tables = upserts.groupBy { it.table }.mapValues { (_, tableRows) ->
            tableRows.map { row ->
                val fields = HashMap<String, Any?>(row.fields)
                if (row.deleted && fields["deletedAt"] == null &&
                    row.table != "record_labels"
                ) {
                    fields["deletedAt"] = row.updatedAt
                }
                if (fields["updatedAt"] == null &&
                    row.table != "record_labels"
                ) {
                    fields["updatedAt"] = row.updatedAt
                }
                fields
            }
        }
        if (replace) {
            dataPortRepository.replaceSyncTables(tables)
        } else {
            dataPortRepository.applySyncRows(tables)
            dataPortRepository.deleteSyncLabelLinks(labelDeletes)
        }
        return rows.size
    }

    /**
     * Syncable settings subset (profile, currency, theme, cycle,
     * language). Never PIN/lock/consent/secrets. Last-write-wins by
     * the stored stamp.
     */
    private suspend fun syncSettingsDoc(
        root: com.google.firebase.firestore.DocumentReference
    ) {
        val settings = settingsStore.settings.first()
        val ref = root.collection("settings").document("profile")
        val doc = ref.get().awaitTask()
        val cloudUpdatedAt =
            (doc.getLong("updatedAt") ?: 0L)
        if (doc.exists() && cloudUpdatedAt > settings.cloudSettingsUpdatedAt &&
            settings.cloudSettingsUpdatedAt > 0
        ) {
            val snapshot = mapOf<String, Any?>(
                "profileName" to doc.getString("profileName"),
                "profilePhotoUrl" to doc.getString("profilePhotoUrl"),
                "mainCurrency" to doc.getString("mainCurrency"),
                "themeMode" to doc.getString("themeMode"),
                "cycleStartDay" to doc.getLong("cycleStartDay")
            ).filterValues { it != null }
            settingsStore.applySettingsSnapshot(snapshot)
            settingsStore.setCloudSettingsUpdatedAt(cloudUpdatedAt)
            val language = doc.getString("language")
            if (language == "bn" || language == "en") {
                withContext(Dispatchers.Main) {
                    val current = AppCompatDelegate
                        .getApplicationLocales().toLanguageTags()
                    if (!current.startsWith(language)) {
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(language)
                        )
                    }
                }
            }
        } else {
            val now = System.currentTimeMillis()
            val language = AppCompatDelegate.getApplicationLocales()
                .toLanguageTags().substringBefore("-")
                .takeIf { it == "bn" || it == "en" } ?: "en"
            ref.set(
                mapOf(
                    "profileName" to settings.profileName,
                    "profilePhotoUrl" to settings.profilePhotoUrl,
                    "mainCurrency" to settings.mainCurrency,
                    "themeMode" to settings.themeMode.name,
                    "cycleStartDay" to settings.cycleStartDay.toLong(),
                    "language" to language,
                    "updatedAt" to now,
                    SYNC_UPDATED_AT to now,
                    SYNC_DELETED to false
                )
            ).awaitTask()
            settingsStore.setCloudSettingsUpdatedAt(now)
        }
    }

    // ------------------------------------------- remote config / FCM

    /**
     * Fetches Remote Config (defaults apply offline/unconfigured)
     * and posts any new in-app announcement to the Notification
     * Center. Safe to call on every app start.
     */
    suspend fun refreshRemoteConfig() {
        if (!isConfigured) return
        runCatching {
            val config = FirebaseRemoteConfig.getInstance()
            config.setConfigSettingsAsync(
                FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(3600)
                    .build()
            ).awaitTask()
            config.setDefaultsAsync(RemoteValues.defaults()).awaitTask()
            runCatching { config.fetchAndActivate().awaitTask() }
            val values = RemoteValues.fromMap(
                RemoteValues.defaults().keys.associateWith { key ->
                    val fallback = RemoteValues.defaults()[key]
                    when (fallback) {
                        is Boolean -> config.getBoolean(key)
                        is Long -> config.getLong(key)
                        else -> config.getString(key)
                    }.also { check(fallback != null) }
                }
            )
            _remoteValues.value = values
            if (values.announcementChannelEnabled &&
                values.announcementId.isNotBlank() &&
                values.announcementTitle.isNotBlank()
            ) {
                financeRepository.addNotification(
                    type = "ANNOUNCEMENT",
                    title = values.announcementTitle,
                    body = values.announcementBody,
                    deepLink = "notifications",
                    dedupeKey = "rc_${values.announcementId}",
                    channelId = Notifier.CHANNEL_ANNOUNCEMENTS
                )
            }
        }
    }

    /** Stores this phone's FCM token under the signed-in user. */
    suspend fun registerFcmToken() {
        if (!isConfigured) return
        val user = currentUser() ?: return
        runCatching {
            val token = FirebaseMessaging.getInstance().token.awaitTask()
            FirebaseFirestore.getInstance()
                .collection("users").document(user.uid)
                .collection("devices").document(token)
                .set(
                    mapOf(
                        "token" to token,
                        "platform" to "android",
                        "appVersion" to BuildConfig.VERSION_NAME,
                        "updatedAt" to System.currentTimeMillis(),
                        SYNC_UPDATED_AT to System.currentTimeMillis(),
                        SYNC_DELETED to false
                    )
                ).awaitTask()
            runCatching {
                FirebaseMessaging.getInstance()
                    .subscribeToTopic("announcements").awaitTask()
            }
        }
    }

    // --------------------------------------- analytics / crashlytics

    /**
     * Applies consent toggles (both default OFF). Also mirrors the
     * Crashlytics flag to plain preferences so CrashHandler can read
     * it synchronously during a crash.
     */
    suspend fun applyConsent() {
        val settings = settingsStore.settings.first()
        context.getSharedPreferences(CONSENT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("crashlytics", settings.consentCrashlytics)
            .apply()
        if (!isConfigured) return
        runCatching {
            FirebaseAnalytics.getInstance(context)
                .setAnalyticsCollectionEnabled(settings.consentAnalytics)
        }
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCrashlyticsCollectionEnabled(
                settings.consentCrashlytics
            )
            crashlytics.setCustomKey("app_version", BuildConfig.VERSION_NAME)
            crashlytics.setCustomKey(
                "version_code", BuildConfig.VERSION_CODE
            )
        }
    }

    fun logEvent(name: String) {
        if (!isConfigured) return
        runCatching {
            FirebaseAnalytics.getInstance(context)
                .logEvent(name, Bundle())
        }
    }

    private fun isOnWifi(): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network)
            ?: return false
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }.getOrDefault(false)

    companion object {
        const val SYNC_UPDATED_AT = "_syncUpdatedAt"
        const val SYNC_DELETED = "_syncDeleted"
        const val CONSENT_PREFS = "cloud_consent"
        /** Wait after the last local change before auto backup. */
        const val CHANGE_DEBOUNCE_MILLIS = 8_000L
        /** First retry delay; later retries back off via
         *  [SyncBackoff] up to its cap. */
        const val RETRY_DELAY_MILLIS = SyncBackoff.BASE_DELAY_MILLIS
    }
}

/** Awaits a Play Services Task without the coroutines-play-services lib. */
suspend fun <T> Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (task.isSuccessful) {
                continuation.resume(task.result)
            } else {
                continuation.resumeWithException(
                    task.exception ?: IllegalStateException("Task failed")
                )
            }
        }
    }
