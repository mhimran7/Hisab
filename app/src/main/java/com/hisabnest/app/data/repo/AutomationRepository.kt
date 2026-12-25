package com.hisabnest.app.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.hisabnest.app.R
import com.hisabnest.app.ai.LocalTextParser
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.BankReconciliationEntity
import com.hisabnest.app.data.local.GroupEntity
import com.hisabnest.app.data.local.GroupExpenseEntity
import com.hisabnest.app.data.local.GroupExpenseShareEntity
import com.hisabnest.app.data.local.GroupMemberEntity
import com.hisabnest.app.data.local.GroupSettlementEntity
import com.hisabnest.app.data.local.MagicRuleEntity
import com.hisabnest.app.data.local.PayTrackAppEntity
import com.hisabnest.app.data.local.PendingRecordEntity
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.domain.GroupMath
import com.hisabnest.app.domain.MagicRuleEngine
import com.hisabnest.app.domain.PayTrackCore
import com.hisabnest.app.domain.ReconcileMath
import com.hisabnest.app.notifications.Notifier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * M11 automation (kit 5.15, 5.17): Pay and Track review inbox, Magic
 * Rules CRUD, bank-balance reconciliation shell and local sharing
 * groups.
 *
 * Privacy contract: notification text is parsed on this phone only,
 * only for apps the user selected, only while the master switch is
 * on. Nothing here uploads notification content anywhere; the review
 * inbox stores parsed fields plus a short snippet that is cleared on
 * confirm/dismiss. Bank sync has no connection and no credential
 * fields at all. Group sharing is local; cloud invites are not faked.
 */
@Singleton
class AutomationRepository @Inject constructor(
    private val db: AppDatabase,
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val finance: FinanceRepository
) {
    val payTrackApps: Flow<List<PayTrackAppEntity>> =
        db.automationDao().observePayTrackApps()
    val pendingRecords: Flow<List<PendingRecordEntity>> =
        db.automationDao().observePendingRecords()
    val pendingCount: Flow<Int> =
        db.automationDao().observePendingCount()
    // Magic rules and groups carry a profileId and are scoped to
    // the active profile (group children follow their group).
    // Pay and Track apps/pending items and reconciliations have no
    // profileId: the review inbox is shared, and a confirmed item
    // lands in whichever profile its wallet belongs to.
    private fun currentProfileId(): String =
        settingsStore.activeProfileId.value

    private fun <T> Flow<List<T>>.scopedBy(
        profileOf: (T) -> String
    ): Flow<List<T>> =
        combine(this, settingsStore.activeProfileId) { list, profileId ->
            list.filter { profileOf(it) == profileId }
        }

    private fun <T> Flow<List<T>>.scopedByParent(
        parentIds: Flow<Set<String>>,
        parentOf: (T) -> String
    ): Flow<List<T>> = combine(this, parentIds) { list, ids ->
        list.filter { parentOf(it) in ids }
    }

    val magicRules: Flow<List<MagicRuleEntity>> =
        db.automationDao().observeMagicRules().scopedBy { it.profileId }
    val reconciliations: Flow<List<BankReconciliationEntity>> =
        db.automationDao().observeReconciliations()
    val groups: Flow<List<GroupEntity>> =
        db.automationDao().observeGroups().scopedBy { it.profileId }
    val groupMembers: Flow<List<GroupMemberEntity>> =
        db.automationDao().observeGroupMembers().scopedByParent(
            groups.map { list -> list.map { it.id }.toSet() }
        ) { it.groupId }
    val groupExpenses: Flow<List<GroupExpenseEntity>> =
        db.automationDao().observeGroupExpenses().scopedByParent(
            groups.map { list -> list.map { it.id }.toSet() }
        ) { it.groupId }
    val groupShares: Flow<List<GroupExpenseShareEntity>> =
        db.automationDao().observeGroupShares().scopedByParent(
            groupExpenses.map { list -> list.map { it.id }.toSet() }
        ) { it.expenseId }
    val groupSettlements: Flow<List<GroupSettlementEntity>> =
        db.automationDao().observeGroupSettlements().scopedByParent(
            groups.map { list -> list.map { it.id }.toSet() }
        ) { it.groupId }

    // ---------------------------------------------------- Pay and Track

    suspend fun setPayTrackEnabled(enabled: Boolean) {
        settingsStore.setPayTrackEnabled(enabled)
    }

    suspend fun savePayTrackApp(app: PayTrackAppEntity): PayTrackAppEntity {
        val now = System.currentTimeMillis()
        val toSave = if (app.id.isBlank()) {
            app.copy(
                id = UUID.randomUUID().toString(),
                packageName = app.packageName.trim(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            app.copy(
                packageName = app.packageName.trim(),
                updatedAt = now,
                rev = app.rev + 1
            )
        }
        require(toSave.packageName.isNotBlank()) { "Package name is required" }
        require(toSave.appName.isNotBlank()) { "App name is required" }
        db.automationDao().insertPayTrackApp(toSave)
        return toSave
    }

    suspend fun deletePayTrackApp(app: PayTrackAppEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updatePayTrackApp(
            app.copy(deletedAt = now, updatedAt = now, rev = app.rev + 1)
        )
    }

    /**
     * Entry point for the notification listener. Returns true when a
     * review item (or auto-created record) was produced. Every guard
     * is checked here, not only in the service: master switch on, app
     * allowlisted and enabled, parser found a real transaction
     * (OTP/promo/balance-only produce nothing), not a duplicate.
     */
    suspend fun onFinanceNotification(
        packageName: String,
        title: String,
        text: String,
        notificationTime: Long
    ): Boolean {
        val settings = settingsStore.settings.first()
        if (!settings.payTrackEnabled) return false
        val app = db.automationDao().payTrackApp(packageName) ?: return false
        if (!app.enabled) return false
        val combined = listOf(title, text)
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (combined.isBlank()) return false
        val candidate = LocalTextParser
            .parse(combined, settings.mainCurrency)
            .firstOrNull() ?: return false
        val hash = PayTrackCore.dedupeHash(
            packageName = packageName,
            type = candidate.type,
            amountMinor = candidate.amountMinor,
            currency = candidate.currency,
            merchant = candidate.merchantOrPayee,
            notificationTimeMillis = notificationTime
        )
        if (db.automationDao().pendingCountByHash(hash) > 0) return false

        val walletId = resolveWalletId(app, candidate.walletHint)
        val categoryId = resolveCategoryId(
            candidate.type, candidate.categoryHint
        )
        val now = System.currentTimeMillis()
        val item = PendingRecordEntity(
            id = UUID.randomUUID().toString(),
            packageName = packageName,
            appName = app.appName,
            type = candidate.type,
            amountMinor = candidate.amountMinor,
            currency = candidate.currency,
            merchant = candidate.merchantOrPayee.orEmpty(),
            categoryHint = candidate.categoryHint.orEmpty(),
            walletHint = candidate.walletHint.orEmpty(),
            walletId = walletId,
            categoryId = categoryId,
            note = candidate.note.orEmpty().take(200),
            snippet = PayTrackCore.snippet(combined),
            dedupeHash = hash,
            status = "PENDING",
            notificationTime = notificationTime,
            createdAt = now,
            updatedAt = now
        )
        // Unique dedupeHash + IGNORE: a race between two identical
        // notifications still produces exactly one item.
        val inserted = db.automationDao().insertPendingRecord(item)
        if (inserted == -1L) return false

        val autoCreate = PayTrackCore.shouldAutoCreate(
            autoCreateEnabled = app.autoCreate,
            maxAmountMinor = app.autoCreateMaxMinor,
            amountMinor = item.amountMinor,
            hasWallet = walletId != null && item.type != "TRANSFER"
        )
        if (autoCreate) {
            runCatching {
                confirmPending(item.id, walletId, categoryId, item.amountMinor)
            }.onSuccess {
                val saved = db.automationDao().pendingRecord(item.id)
                if (saved != null) {
                    db.automationDao().updatePendingRecord(
                        saved.copy(
                            status = "AUTO_CREATED",
                            snippet = "",
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
                return true
            }
            // Auto-create failed: the item stays PENDING for review.
        }
        notifyReview(item)
        return true
    }

    private suspend fun notifyReview(item: PendingRecordEntity) {
        val count = db.automationDao().observePendingCount().first()
        finance.addNotification(
            type = "PAY_TRACK",
            title = context.getString(R.string.paytrack_review_title, count),
            body = context.getString(
                R.string.paytrack_review_body, item.appName
            ),
            deepLink = "paytrack",
            dedupeKey = "paytrack_" + item.id,
            channelId = Notifier.CHANNEL_BACKUP
        )
    }

    private suspend fun resolveWalletId(
        app: PayTrackAppEntity,
        walletHint: String?
    ): String? {
        val wallets = finance.wallets.first()
            .map { it.wallet }
            .filter { it.deletedAt == null && !it.hidden }
        app.walletId?.let { id ->
            if (wallets.any { it.id == id }) return id
        }
        if (!walletHint.isNullOrBlank()) {
            wallets.firstOrNull {
                it.name.contains(walletHint, ignoreCase = true) ||
                    walletHint.contains(it.name, ignoreCase = true)
            }?.let { return it.id }
            val hintType = when (walletHint.lowercase()) {
                "bkash", "nagad", "rocket" -> "MFS"
                "bank" -> "BANK"
                "card" -> "CARD"
                "cash" -> "CASH"
                else -> null
            }
            if (hintType != null) {
                wallets.firstOrNull { it.type == hintType }?.let {
                    return it.id
                }
            }
        }
        return wallets.firstOrNull()?.id
    }

    private suspend fun resolveCategoryId(
        type: String,
        categoryHint: String?
    ): String? {
        if (type == "TRANSFER" || categoryHint.isNullOrBlank()) return null
        val categories = finance.categories.first()
            .filter { it.type == type && it.deletedAt == null }
        return categories.firstOrNull {
            it.name.equals(categoryHint, ignoreCase = true) ||
                it.nameBn?.equals(categoryHint, ignoreCase = true) == true
        }?.id ?: categories.firstOrNull {
            it.name.contains(categoryHint, ignoreCase = true) ||
                categoryHint.contains(it.name, ignoreCase = true)
        }?.id
    }

    /**
     * Confirms a review item into a real record (source PAY_TRACK,
     * editable like a manual record). Magic Rules run inside
     * saveRecord. The snippet is cleared either way.
     */
    suspend fun confirmPending(
        itemId: String,
        walletId: String?,
        categoryId: String?,
        amountMinor: Long,
        toWalletId: String? = null
    ): String {
        val item = requireNotNull(db.automationDao().pendingRecord(itemId)) {
            "Review item not found"
        }
        require(item.status == "PENDING") { "Already handled" }
        require(amountMinor > 0L) { "Amount must be greater than zero" }
        val wallet = requireNotNull(
            walletId?.let { id ->
                finance.wallets.first().firstOrNull { it.wallet.id == id }
            }
        ) { "Choose a wallet first" }
        if (item.type == "TRANSFER") {
            require(!toWalletId.isNullOrBlank() && toWalletId != walletId) {
                "Choose a different destination wallet"
            }
        }
        val note = buildString {
            if (item.merchant.isNotBlank()) append(item.merchant)
            if (item.note.isNotBlank() &&
                !item.note.equals(item.merchant, ignoreCase = true)
            ) {
                if (isNotEmpty()) append(" · ")
                append(item.note)
            }
        }.ifBlank { item.appName }
        val recordId = finance.saveRecord(
            RecordDraft(
                type = item.type,
                walletId = wallet.wallet.id,
                toWalletId = toWalletId,
                amountMinor = amountMinor,
                currency = wallet.wallet.currency,
                categoryId = if (item.type == "TRANSFER") null else categoryId,
                dateTime = item.notificationTime,
                note = note.take(300),
                source = "PAY_TRACK",
                sourceRefId = item.id
            )
        )
        val now = System.currentTimeMillis()
        db.automationDao().updatePendingRecord(
            item.copy(
                status = "CONFIRMED",
                recordId = recordId,
                walletId = wallet.wallet.id,
                categoryId = categoryId,
                amountMinor = amountMinor,
                snippet = "",
                updatedAt = now,
                rev = item.rev + 1
            )
        )
        return recordId
    }

    suspend fun dismissPending(itemId: String) {
        val item = db.automationDao().pendingRecord(itemId) ?: return
        if (item.status != "PENDING") return
        val now = System.currentTimeMillis()
        db.automationDao().updatePendingRecord(
            item.copy(
                status = "DISMISSED",
                snippet = "",
                updatedAt = now,
                rev = item.rev + 1
            )
        )
    }

    // ------------------------------------------------------ Magic Rules

    suspend fun saveMagicRule(rule: MagicRuleEntity): MagicRuleEntity {
        val problem = MagicRuleEngine.validate(rule.toRuleSpec())
        require(problem == null) { "Invalid rule: $problem" }
        require(rule.name.isNotBlank()) { "Rule name is required" }
        val now = System.currentTimeMillis()
        val toSave = if (rule.id.isBlank()) {
            rule.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            rule.copy(updatedAt = now, rev = rule.rev + 1)
        }
        db.automationDao().insertMagicRule(toSave)
        return toSave
    }

    suspend fun deleteMagicRule(rule: MagicRuleEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updateMagicRule(
            rule.copy(deletedAt = now, updatedAt = now, rev = rule.rev + 1)
        )
    }

    suspend fun setMagicRuleEnabled(rule: MagicRuleEntity, enabled: Boolean) {
        val now = System.currentTimeMillis()
        db.automationDao().updateMagicRule(
            rule.copy(enabled = enabled, updatedAt = now, rev = rule.rev + 1)
        )
    }

    /** Kit 5.17 feedback loop: one-tap rule from a corrected category. */
    suspend fun createPayeeCategoryRule(
        payee: String,
        categoryId: String,
        type: String
    ): MagicRuleEntity {
        val now = System.currentTimeMillis()
        return saveMagicRule(
            MagicRuleEntity(
                id = "",
                name = payee.take(60),
                enabled = true,
                priority = 50,
                conditionType = type,
                payeeContains = payee.trim(),
                actionCategoryId = categoryId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /**
     * Kit 5.17 "apply to existing records" with preview: counts how
     * many recent user records the enabled rules would change,
     * without changing anything.
     */
    suspend fun previewRulesOnExisting(limit: Int = 200): Int {
        val rules = db.automationDao().enabledMagicRules()
            .filter { it.profileId == currentProfileId() }
            .map { it.toRuleSpec() }
        if (rules.isEmpty()) return 0
        val records = db.backupDao().getAllRecords()
            .filter {
                it.profileId == currentProfileId() &&
                    it.deletedAt == null && !it.isPending &&
                    isUserEditableSource(it.source)
            }
            .sortedByDescending { it.dateTime }
            .take(limit)
        var count = 0
        for (record in records) {
            val outcome = MagicRuleEngine.apply(
                rules,
                com.hisabnest.app.domain.RuleInput(
                    type = record.type,
                    amountMinor = record.amountMinor,
                    currency = record.currency,
                    walletId = record.walletId,
                    categoryId = record.categoryId,
                    note = record.note
                )
            )
            // Goal splits are not re-applied to old records; only
            // category/wallet/note/label changes count here.
            if (outcome.categoryId != null || outcome.walletId != null ||
                outcome.note != null || outcome.labelIdsToAdd.isNotEmpty()
            ) count++
        }
        return count
    }

    /**
     * Applies category/wallet/note/label rule actions to existing
     * user records. Goal splits are deliberately not re-run on old
     * records, so applying rules twice can never move money twice.
     */
    suspend fun applyRulesToExisting(limit: Int = 200): Int {
        val rules = db.automationDao().enabledMagicRules()
            .filter { it.profileId == currentProfileId() }
            .map { it.toRuleSpec() }
        if (rules.isEmpty()) return 0
        val records = db.backupDao().getAllRecords()
            .filter {
                it.profileId == currentProfileId() &&
                    it.deletedAt == null && !it.isPending &&
                    isUserEditableSource(it.source)
            }
            .sortedByDescending { it.dateTime }
            .take(limit)
        var changed = 0
        val now = System.currentTimeMillis()
        for (record in records) {
            val labelIds = db.recordLabelDao().getLabelIds(record.id).toSet()
            val outcome = MagicRuleEngine.apply(
                rules,
                com.hisabnest.app.domain.RuleInput(
                    type = record.type,
                    amountMinor = record.amountMinor,
                    currency = record.currency,
                    walletId = record.walletId,
                    categoryId = record.categoryId,
                    note = record.note,
                    labelIds = labelIds
                )
            )
            val newCategoryId = outcome.categoryId?.takeIf {
                db.categoryDao().getById(it) != null
            }
            val newWalletId = outcome.walletId?.takeIf {
                db.walletDao().getById(it) != null && it != record.toWalletId
            }
            var didChange = false
            if (newCategoryId != null || newWalletId != null ||
                outcome.note != null
            ) {
                db.recordDao().insert(
                    record.copy(
                        categoryId = newCategoryId ?: record.categoryId,
                        walletId = newWalletId ?: record.walletId,
                        note = outcome.note ?: record.note,
                        updatedAt = now,
                        rev = record.rev + 1
                    )
                )
                didChange = true
            }
            if (outcome.labelIdsToAdd.isNotEmpty()) {
                val existing = db.labelDao().observeAll().first()
                    .map { it.id }.toSet()
                val toAdd = outcome.labelIdsToAdd.intersect(existing)
                if (toAdd.isNotEmpty()) {
                    db.recordLabelDao().insertAll(
                        toAdd.map {
                            com.hisabnest.app.data.local.RecordLabelEntity(
                                record.id, it, now
                            )
                        }
                    )
                    didChange = true
                }
            }
            if (didChange) {
                changed++
                outcome.appliedRuleIds.forEach { ruleId ->
                    runCatching {
                        db.automationDao().markRuleApplied(ruleId, now)
                    }
                }
            }
        }
        return changed
    }

    // ------------------------------------------------- Bank sync shell

    /**
     * Records a manual reconciliation and, when asked, creates one
     * adjustment record so the wallet matches the bank balance.
     * Returns the saved row; adjustmentRecordId is set when created.
     */
    suspend fun reconcile(
        providerName: String,
        walletId: String,
        bankBalanceMinor: Long,
        createAdjustment: Boolean,
        note: String = ""
    ): BankReconciliationEntity {
        val walletWithBalance = requireNotNull(
            finance.wallets.first().firstOrNull { it.wallet.id == walletId }
        ) { "Wallet not found" }
        val appBalance = walletWithBalance.balanceMinor
        val diff = ReconcileMath.diffMinor(bankBalanceMinor, appBalance)
        var adjustmentRecordId: String? = null
        val adjustment = ReconcileMath.adjustment(
            bankBalanceMinor, appBalance
        )
        if (createAdjustment && adjustment != null) {
            adjustmentRecordId = finance.saveRecord(
                RecordDraft(
                    type = adjustment.first,
                    walletId = walletId,
                    amountMinor = adjustment.second,
                    currency = walletWithBalance.wallet.currency,
                    dateTime = System.currentTimeMillis(),
                    note = context.getString(
                        R.string.bank_adjustment_note, providerName
                    )
                )
            )
        }
        val now = System.currentTimeMillis()
        val row = BankReconciliationEntity(
            id = UUID.randomUUID().toString(),
            providerName = providerName,
            walletId = walletId,
            bankBalanceMinor = bankBalanceMinor,
            appBalanceMinor = appBalance,
            diffMinor = diff,
            currency = walletWithBalance.wallet.currency,
            adjustmentRecordId = adjustmentRecordId,
            note = note.trim(),
            createdAt = now,
            updatedAt = now
        )
        db.automationDao().insertReconciliation(row)
        return row
    }

    suspend fun deleteReconciliation(row: BankReconciliationEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updateReconciliation(
            row.copy(deletedAt = now, updatedAt = now, rev = row.rev + 1)
        )
    }

    // ---------------------------------------------------------- Groups

    suspend fun saveGroup(
        group: GroupEntity,
        selfName: String
    ): GroupEntity {
        require(group.name.isNotBlank()) { "Group name is required" }
        val now = System.currentTimeMillis()
        val toSave = if (group.id.isBlank()) {
            group.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            group.copy(updatedAt = now, rev = group.rev + 1)
        }
        db.withTransaction {
            db.automationDao().insertGroup(toSave)
            val members = db.automationDao().groupMembers(toSave.id)
            if (members.none { it.isSelf }) {
                db.automationDao().insertGroupMember(
                    GroupMemberEntity(
                        id = UUID.randomUUID().toString(),
                        groupId = toSave.id,
                        name = selfName.ifBlank { "Me" },
                        isSelf = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        return toSave
    }

    suspend fun deleteGroup(group: GroupEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updateGroup(
            group.copy(deletedAt = now, updatedAt = now, rev = group.rev + 1)
        )
    }

    suspend fun addGroupMember(
        groupId: String,
        name: String,
        contactId: String? = null
    ): GroupMemberEntity {
        require(name.isNotBlank()) { "Member name is required" }
        val now = System.currentTimeMillis()
        val member = GroupMemberEntity(
            id = UUID.randomUUID().toString(),
            groupId = groupId,
            contactId = contactId,
            name = name.trim(),
            isSelf = false,
            createdAt = now,
            updatedAt = now
        )
        db.automationDao().insertGroupMember(member)
        return member
    }

    suspend fun deleteGroupMember(member: GroupMemberEntity) {
        require(!member.isSelf) { "You cannot remove yourself" }
        val now = System.currentTimeMillis()
        db.automationDao().updateGroupMember(
            member.copy(deletedAt = now, updatedAt = now, rev = member.rev + 1)
        )
    }

    /**
     * Saves a shared expense with exact shares. When [linkRecord] is
     * on and the owner paid, an own expense record for the full amount
     * is created in [walletId]; when someone else paid, no record is
     * created (the owner only owes their share until settle-up).
     */
    suspend fun saveGroupExpense(
        expense: GroupExpenseEntity,
        shares: Map<String, Long>,
        linkRecord: Boolean = false,
        walletId: String? = null,
        categoryId: String? = null
    ): GroupExpenseEntity {
        require(expense.title.isNotBlank()) { "Title is required" }
        require(expense.amountMinor > 0L) { "Amount must be greater than zero" }
        require(GroupMath.customSharesValid(expense.amountMinor, shares)) {
            "Shares must add up to the total"
        }
        val now = System.currentTimeMillis()
        val existing = if (expense.id.isBlank()) {
            null
        } else {
            db.automationDao().groupExpense(expense.id)
        }
        var recordId = existing?.recordId
        if (linkRecord && recordId == null && walletId != null) {
            val members = db.automationDao().groupMembers(expense.groupId)
            val self = members.firstOrNull { it.isSelf }
            if (self != null && expense.paidByMemberId == self.id) {
                val wallet = finance.wallets.first()
                    .firstOrNull { it.wallet.id == walletId }?.wallet
                if (wallet != null) {
                    recordId = finance.saveRecord(
                        RecordDraft(
                            type = "EXPENSE",
                            walletId = walletId,
                            amountMinor = expense.amountMinor,
                            currency = wallet.currency,
                            categoryId = categoryId,
                            dateTime = expense.dateTime,
                            note = expense.title
                        )
                    )
                }
            }
        }
        val toSave = expense.copy(
            id = existing?.id ?: UUID.randomUUID().toString(),
            recordId = recordId,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            rev = (existing?.rev ?: 0) + 1
        )
        db.withTransaction {
            db.automationDao().insertGroupExpense(toSave)
            db.automationDao().deleteGroupShares(toSave.id)
            db.automationDao().insertGroupShares(
                shares.filterValues { it > 0L }.map { (memberId, amount) ->
                    GroupExpenseShareEntity(
                        id = UUID.randomUUID().toString(),
                        expenseId = toSave.id,
                        memberId = memberId,
                        amountMinor = amount,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            )
        }
        return toSave
    }

    suspend fun deleteGroupExpense(expense: GroupExpenseEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updateGroupExpense(
            expense.copy(deletedAt = now, updatedAt = now, rev = expense.rev + 1)
        )
    }

    /**
     * Records a settle-up payment. When the owner is one side and
     * [walletId] is given, an own record is created too: paying a
     * member is an expense, receiving from a member is income.
     */
    suspend fun settleGroup(
        groupId: String,
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
        currency: String,
        walletId: String? = null,
        note: String = ""
    ): GroupSettlementEntity {
        require(amountMinor > 0L) { "Amount must be greater than zero" }
        require(fromMemberId != toMemberId) { "Choose two different members" }
        val members = db.automationDao().groupMembers(groupId)
        val self = members.firstOrNull { it.isSelf }
        val fromName = members.firstOrNull { it.id == fromMemberId }?.name
            ?: ""
        val toName = members.firstOrNull { it.id == toMemberId }?.name ?: ""
        var recordId: String? = null
        if (self != null && walletId != null &&
            (fromMemberId == self.id || toMemberId == self.id)
        ) {
            val wallet = finance.wallets.first()
                .firstOrNull { it.wallet.id == walletId }?.wallet
            if (wallet != null) {
                val paying = fromMemberId == self.id
                recordId = finance.saveRecord(
                    RecordDraft(
                        type = if (paying) "EXPENSE" else "INCOME",
                        walletId = walletId,
                        amountMinor = amountMinor,
                        currency = wallet.currency,
                        dateTime = System.currentTimeMillis(),
                        note = note.ifBlank {
                            if (paying) {
                                context.getString(
                                    R.string.group_settle_paid_note, toName
                                )
                            } else {
                                context.getString(
                                    R.string.group_settle_received_note,
                                    fromName
                                )
                            }
                        }
                    )
                )
            }
        }
        val now = System.currentTimeMillis()
        val row = GroupSettlementEntity(
            id = UUID.randomUUID().toString(),
            groupId = groupId,
            fromMemberId = fromMemberId,
            toMemberId = toMemberId,
            amountMinor = amountMinor,
            currency = currency,
            dateTime = now,
            note = note.trim(),
            recordId = recordId,
            createdAt = now,
            updatedAt = now
        )
        db.automationDao().insertGroupSettlement(row)
        return row
    }

    suspend fun deleteGroupSettlement(row: GroupSettlementEntity) {
        val now = System.currentTimeMillis()
        db.automationDao().updateGroupSettlement(
            row.copy(deletedAt = now, updatedAt = now, rev = row.rev + 1)
        )
    }
}
