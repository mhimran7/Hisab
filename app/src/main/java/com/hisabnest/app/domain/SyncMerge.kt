package com.hisabnest.app.domain

/**
 * M8 cloud sync merge rules (kit 5.23), kept pure so they are unit
 * tested without Firebase.
 *
 * Model: every syncable row travels as a [SyncRow] (table + id +
 * updatedAt + deleted tombstone flag + rev + the row fields from the
 * M6 backup mapping). Firestore stores one document per row at
 * users/{uid}/{table}/{id}; documents are never hard-deleted by the
 * app, deletes travel as tombstones.
 *
 * Merge rule, per (table, id):
 * - only on one side: that side wins (push if local-only, apply if
 *   cloud-only), EXCEPT a local-missing row that already existed in
 *   the cloud at the last sync (cloud updatedAt <= lastSyncAt) was
 *   deleted on this phone, so a tombstone is pushed instead of
 *   resurrecting it.
 * - on both sides with identical fields: nothing to do.
 * - on both sides, different: last-write-wins by updatedAt; ties go
 *   to the higher rev, then to the tombstone, then to the cloud
 *   (deterministic on every device). If BOTH sides changed since the
 *   last sync it is also reported as a conflict so the UI can offer
 *   keep-mine / keep-cloud; the LWW winner is applied meanwhile so
 *   sync never blocks.
 */
data class SyncRow(
    val table: String,
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean,
    val rev: Int,
    val fields: Map<String, Any?>
) {
    val key: String get() = "$table/$id"
}

data class SyncConflict(
    val table: String,
    val id: String,
    val local: SyncRow,
    val cloud: SyncRow,
    /** True when last-write-wins picked the local row. */
    val localWon: Boolean
)

data class SyncMergeResult(
    /** Rows to write to Firestore (local winners + new tombstones). */
    val toPush: List<SyncRow>,
    /** Rows to upsert into the local database (cloud winners). */
    val toApply: List<SyncRow>,
    val conflicts: List<SyncConflict>
)

object SyncMerge {

    fun merge(
        local: List<SyncRow>,
        cloud: List<SyncRow>,
        lastSyncAt: Long,
        now: Long,
        /**
         * First automatic sync for an account: rows present on both
         * sides keep the cloud version. The only ids that can
         * collide then are the seeded defaults (same id on every
         * phone, fresh updatedAt on a new install), and the cloud
         * copy is the user's real one; unique local rows still
         * upload and unique cloud rows still restore, so nothing
         * is deleted by this.
         */
        cloudWinsCollisions: Boolean = false
    ): SyncMergeResult {
        val localByKey = local.associateBy { it.key }
        val cloudByKey = cloud.associateBy { it.key }
        val toPush = mutableListOf<SyncRow>()
        val toApply = mutableListOf<SyncRow>()
        val conflicts = mutableListOf<SyncConflict>()

        for (key in localByKey.keys + cloudByKey.keys) {
            val mine = localByKey[key]
            val theirs = cloudByKey[key]
            when {
                mine != null && theirs == null -> toPush += mine
                mine == null && theirs != null -> {
                    if (lastSyncAt > 0 && theirs.updatedAt <= lastSyncAt &&
                        !theirs.deleted
                    ) {
                        // Existed at last sync, gone locally now: this
                        // phone deleted it. Push a tombstone.
                        toPush += theirs.copy(
                            updatedAt = now,
                            deleted = true,
                            rev = theirs.rev + 1
                        )
                    } else if (!theirs.deleted || lastSyncAt == 0L) {
                        toApply += theirs
                    }
                    // A cloud tombstone for a row we never had needs
                    // no local work.
                }
                mine != null && theirs != null -> {
                    if (sameContent(mine, theirs)) continue
                    if (cloudWinsCollisions) {
                        toApply += theirs
                        continue
                    }
                    val localWon = localWins(mine, theirs)
                    val bothChanged = lastSyncAt > 0 &&
                        mine.updatedAt > lastSyncAt &&
                        theirs.updatedAt > lastSyncAt
                    if (bothChanged) {
                        conflicts += SyncConflict(
                            table = mine.table,
                            id = mine.id,
                            local = mine,
                            cloud = theirs,
                            localWon = localWon
                        )
                    }
                    if (localWon) toPush += mine else toApply += theirs
                }
            }
        }
        return SyncMergeResult(toPush, toApply, conflicts)
    }

    /** Last-write-wins with deterministic tie-breaks. */
    fun localWins(local: SyncRow, cloud: SyncRow): Boolean {
        if (local.updatedAt != cloud.updatedAt) {
            return local.updatedAt > cloud.updatedAt
        }
        if (local.rev != cloud.rev) return local.rev > cloud.rev
        if (local.deleted != cloud.deleted) return local.deleted
        return false // exact tie: cloud wins everywhere, deterministically
    }

    private fun sameContent(a: SyncRow, b: SyncRow): Boolean {
        if (a.deleted != b.deleted) return false
        // updatedAt/rev/syncState are bookkeeping, not content.
        val ignored = setOf("updatedAt", "rev", "syncState")
        val aFields = a.fields.filterKeys { it !in ignored }
        val bFields = b.fields.filterKeys { it !in ignored }
        return normalize(aFields) == normalize(bFields)
    }

    /** Firestore returns numbers as Long/Double; local rows may hold Int. */
    private fun normalize(fields: Map<String, Any?>): Map<String, Any?> =
        fields.mapValues { (_, value) ->
            when (value) {
                is Int -> value.toLong()
                is Float -> value.toDouble()
                else -> value
            }
        }
}

enum class FirstSyncChoice { MERGE, UPLOAD_LOCAL, DOWNLOAD_CLOUD }

object FirstSyncPolicy {
    /**
     * True when the user must choose before the first sync for this
     * account: both sides already hold data and this phone has never
     * synced with this uid. One empty side needs no choice.
     */
    fun needsChoice(
        localRowCount: Int,
        cloudRowCount: Int,
        lastSyncAt: Long,
        lastSyncUid: String,
        uid: String
    ): Boolean {
        if (localRowCount == 0 || cloudRowCount == 0) return false
        return lastSyncAt == 0L || lastSyncUid != uid
    }

    /** Sensible automatic choice when no dialog is needed. */
    fun automaticChoice(localRowCount: Int, cloudRowCount: Int): FirstSyncChoice =
        when {
            cloudRowCount == 0 -> FirstSyncChoice.UPLOAD_LOCAL
            localRowCount == 0 -> FirstSyncChoice.DOWNLOAD_CLOUD
            else -> FirstSyncChoice.MERGE
        }
}

/**
 * Remote Config defaults (kit 4.5 + 5.26). The app must behave
 * exactly like this offline / unconfigured; fetched values only
 * override. No Pro limit is enforced in M8 (free-vs-Pro undecided).
 */
data class RemoteValues(
    val minSupportedVersion: Int = 1,
    val forceUpdate: Boolean = false,
    val announcementId: String = "",
    val announcementTitle: String = "",
    val announcementBody: String = "",
    val groupSharingEnabled: Boolean = false,
    val bankSyncEnabled: Boolean = false,
    val payAndTrackEnabled: Boolean = false,
    val aiEnabled: Boolean = false,
    val investmentsEnabled: Boolean = false,
    val announcementChannelEnabled: Boolean = true,
    val maxWalletsFree: Int = 3,
    val maxCustomCategoriesFree: Int = 5,
    val creditCardWalletFree: Boolean = false,
    val extraCurrencyWalletFree: Boolean = false,
    val categoryBudgetsFree: Boolean = false,
    val pdfExportFree: Boolean = false,
    val excelExportFree: Boolean = false,
    val csvJsonBackupFree: Boolean = true,
    val adsFree: Boolean = false,
    val geminiModelFast: String = "",
    val geminiModelDeep: String = "",
    val geminiModelComplex: String = ""
) {
    companion object {
        /** Defaults map handed to Firebase Remote Config. */
        fun defaults(): Map<String, Any> = mapOf(
            "min_supported_version" to 1L,
            "force_update" to false,
            "in_app_notice" to "",
            "group_sharing_enabled" to false,
            "bank_sync_enabled" to false,
            "pay_and_track_enabled" to false,
            "ai_enabled" to false,
            "investments_enabled" to false,
            "announcement_channel_enabled" to true,
            "max_wallets_free" to 3L,
            "max_custom_categories_free" to 5L,
            "credit_card_wallet_free" to false,
            "extra_currency_wallet_free" to false,
            "category_budgets_free" to false,
            "pdf_export_free" to false,
            "excel_export_free" to false,
            "csv_json_backup_free" to true,
            "ads_free" to false,
            "gemini_model_fast" to "",
            "gemini_model_deep" to "",
            "gemini_model_complex" to ""
        )

        /**
         * Parses fetched values; anything missing or malformed falls
         * back to the default instead of crashing.
         */
        fun fromMap(values: Map<String, Any?>): RemoteValues {
            val d = RemoteValues()
            fun long(key: String, fallback: Int): Int =
                (values[key] as? Number)?.toInt() ?: fallback
            fun bool(key: String, fallback: Boolean): Boolean =
                values[key] as? Boolean ?: fallback
            fun text(key: String): String = values[key] as? String ?: ""
            val notice = parseNotice(text("in_app_notice"))
            return d.copy(
                minSupportedVersion = long(
                    "min_supported_version", d.minSupportedVersion
                ),
                forceUpdate = bool("force_update", d.forceUpdate),
                announcementId = notice["id"] ?: "",
                announcementTitle = notice["title"] ?: "",
                announcementBody = notice["body"] ?: "",
                groupSharingEnabled = bool(
                    "group_sharing_enabled", d.groupSharingEnabled
                ),
                bankSyncEnabled = bool("bank_sync_enabled", d.bankSyncEnabled),
                payAndTrackEnabled = bool(
                    "pay_and_track_enabled", d.payAndTrackEnabled
                ),
                aiEnabled = bool("ai_enabled", d.aiEnabled),
                investmentsEnabled = bool(
                    "investments_enabled", d.investmentsEnabled
                ),
                announcementChannelEnabled = bool(
                    "announcement_channel_enabled",
                    d.announcementChannelEnabled
                ),
                maxWalletsFree = long("max_wallets_free", d.maxWalletsFree),
                maxCustomCategoriesFree = long(
                    "max_custom_categories_free", d.maxCustomCategoriesFree
                ),
                creditCardWalletFree = bool(
                    "credit_card_wallet_free", d.creditCardWalletFree
                ),
                extraCurrencyWalletFree = bool(
                    "extra_currency_wallet_free", d.extraCurrencyWalletFree
                ),
                categoryBudgetsFree = bool(
                    "category_budgets_free", d.categoryBudgetsFree
                ),
                pdfExportFree = bool("pdf_export_free", d.pdfExportFree),
                excelExportFree = bool("excel_export_free", d.excelExportFree),
                csvJsonBackupFree = bool(
                    "csv_json_backup_free", d.csvJsonBackupFree
                ),
                adsFree = bool("ads_free", d.adsFree),
                geminiModelFast = text("gemini_model_fast"),
                geminiModelDeep = text("gemini_model_deep"),
                geminiModelComplex = text("gemini_model_complex")
            )
        }

        /** Tiny tolerant extractor for the in_app_notice JSON object. */
        private fun parseNotice(json: String): Map<String, String> {
            if (json.isBlank()) return emptyMap()
            val result = mutableMapOf<String, String>()
            val pattern = Regex("\"(id|title|body)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            for (match in pattern.findAll(json)) {
                result[match.groupValues[1]] = match.groupValues[2]
                    .replace("\\\"", "\"")
                    .replace("\\n", "\n")
                    .replace("\\\\", "\\")
            }
            return result
        }
    }
}

/** Friendly categories for Firebase Auth failures (kit 5.28). */
enum class AuthErrorKind {
    INVALID_EMAIL, WRONG_CREDENTIALS, EMAIL_IN_USE, WEAK_PASSWORD,
    NETWORK, TOO_MANY_REQUESTS, REQUIRES_RECENT_LOGIN, NOT_CONFIGURED,
    UNKNOWN
}

object AuthErrorMapping {
    fun fromCode(code: String?): AuthErrorKind = when (code) {
        "ERROR_INVALID_EMAIL" -> AuthErrorKind.INVALID_EMAIL
        "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND",
        "ERROR_INVALID_CREDENTIAL" -> AuthErrorKind.WRONG_CREDENTIALS
        "ERROR_EMAIL_ALREADY_IN_USE",
        "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
            AuthErrorKind.EMAIL_IN_USE
        "ERROR_WEAK_PASSWORD" -> AuthErrorKind.WEAK_PASSWORD
        "ERROR_NETWORK_REQUEST_FAILED" -> AuthErrorKind.NETWORK
        "ERROR_TOO_MANY_REQUESTS" -> AuthErrorKind.TOO_MANY_REQUESTS
        "ERROR_REQUIRES_RECENT_LOGIN" ->
            AuthErrorKind.REQUIRES_RECENT_LOGIN
        else -> AuthErrorKind.UNKNOWN
    }
}
