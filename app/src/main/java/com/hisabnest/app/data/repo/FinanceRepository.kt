package com.hisabnest.app.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.AppMetaEntity
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.DefaultCategories
import com.hisabnest.app.data.local.DeletedRecordEntity
import com.hisabnest.app.data.local.LabelEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.RecordLabelEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.local.RecordSplitEntity
import com.hisabnest.app.data.local.RecordTemplateEntity
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.local.WarrantyEntity
import com.hisabnest.app.data.local.AppNotificationEntity
import com.hisabnest.app.data.local.CardProfileEntity
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.EmiInstallmentEntity
import com.hisabnest.app.data.local.EmiPlanEntity
import com.hisabnest.app.data.local.LoanEntity
import com.hisabnest.app.data.local.LoanPaymentEntity
import com.hisabnest.app.data.local.BillEntity
import com.hisabnest.app.data.local.BillOccurrenceEntity
import com.hisabnest.app.data.local.DpsInstallmentEntity
import com.hisabnest.app.data.local.DpsPlanEntity
import com.hisabnest.app.data.local.GoalEntity
import com.hisabnest.app.data.local.GoalTxEntity
import com.hisabnest.app.data.local.GoalWithSaved
import com.hisabnest.app.data.local.MagicRuleEntity
import com.hisabnest.app.data.local.PayTrackAppEntity
import com.hisabnest.app.data.local.PlannedPaymentEntity
import com.hisabnest.app.data.local.ProfileEntity
import com.hisabnest.app.data.local.VaultEntryEntity
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.domain.BillFrequency
import com.hisabnest.app.domain.BillSchedule
import com.hisabnest.app.domain.BudgetMath
import com.hisabnest.app.domain.BudgetUsage
import com.hisabnest.app.domain.DpsMath
import com.hisabnest.app.domain.ExpenseEntry
import com.hisabnest.app.domain.GoalMath
import com.hisabnest.app.domain.InterestType
import com.hisabnest.app.domain.LoanMath
import com.hisabnest.app.domain.MagicRuleEngine
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.domain.PayTrackCore
import com.hisabnest.app.domain.RuleInput
import com.hisabnest.app.domain.RuleSpec
import com.hisabnest.app.domain.SplitValidator
import com.hisabnest.app.notifications.Notifier
import com.hisabnest.app.notifications.ReminderScheduler
import com.hisabnest.app.ui.common.display
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class SplitDraft(val categoryId: String, val amountMinor: Long, val note: String = "")

data class RecordDraft(
    val id: String? = null,
    val type: String,
    val walletId: String,
    val toWalletId: String? = null,
    val amountMinor: Long,
    val currency: String,
    val categoryId: String? = null,
    val subCategoryId: String? = null,
    val dateTime: Long,
    val note: String = "",
    val transferFeeMinor: Long? = null,
    val receivedAmountMinor: Long? = null,
    val receivedCurrency: String? = null,
    val fxRate: String? = null,
    val splits: List<SplitDraft> = emptyList(),
    val labelIds: List<String> = emptyList(),
    // M10: optional contact/place links from the record editor.
    val contactId: String? = null,
    val placeId: String? = null,
    // M11: provenance for auto-detected records (PAY_TRACK). Only
    // used when creating; an edit always keeps the stored source.
    val source: String = "MANUAL",
    val sourceRefId: String? = null,
    // IN/OUT for a loan-principal flow record (TRANSFER with
    // no destination wallet); null for normal records.
    val flowDirection: String? = null
)

/**
 * M11: records the user may edit/duplicate/delete like a manual one.
 * Auto-detected Pay and Track records are the user's own records once
 * confirmed, so they stay editable; goal/bill/loan/EMI/consumable
 * records remain managed by their own screens.
 */
fun isUserEditableSource(source: String): Boolean =
    source == "MANUAL" || source == "PAY_TRACK"

/**
 * Plain records the user may swipe-delete to Trash / duplicate
 * from History. Quick-consumable and imported records are the
 * user's own plain expenses (deleting one also removes its
 * consumable logs, and a duplicate becomes a plain manual
 * record). A card payment is a plain wallet-to-card transfer
 * with no stored linked state (the card due is derived from the
 * wallet balance), so it also belongs here.
 */
fun isUserDeletableSource(source: String): Boolean =
    isUserEditableSource(source) || source == "CONSUMABLE" ||
        source == "IMPORT" || source == "CARD" ||
        // AI loan-principal flow record with no linked loan
        // entity (repay/return with no matching loan): plain
        // delete to Trash restores the balance exactly.
        source == "LOAN_AI"

/**
 * Managed records whose deletion must also reverse a linked
 * entry (goal/vault pot, DPS/bill/EMI installment, loan payment)
 * in the same transaction. These are deleted permanently, never
 * sent to Trash: a Trash restore could only bring the record
 * back, not the linked entry, which would corrupt the linked
 * balance/state. The UI asks for confirmation first and warns
 * that the linked entry is reversed.
 */
fun isManagedRecordSource(source: String): Boolean =
    source in setOf("GOAL", "VAULT", "DPS", "BILL", "LOAN", "EMI")

enum class RecordDeleteKind { PLAIN_TRASH, MANAGED_REVERSAL, BLOCKED }

fun recordDeleteKind(source: String, emiPlanId: String?): RecordDeleteKind =
    when {
        // The original card expense converted to EMI: deleting it
        // alone would leave the conversion credit in the card
        // wallet while the plan still has to be repaid.
        emiPlanId != null -> RecordDeleteKind.BLOCKED
        isUserDeletableSource(source) -> RecordDeleteKind.PLAIN_TRASH
        isManagedRecordSource(source) -> RecordDeleteKind.MANAGED_REVERSAL
        else -> RecordDeleteKind.BLOCKED
    }

/** Why a record could not be deleted; UI maps each to a message. */
enum class RecordDeleteBlock {
    NOT_FOUND,
    EMI_LINKED_EXPENSE,
    EMI_CONVERSION_PAID,
    EMI_PLAN_SETTLED,
    DPS_PLAN_CLOSED,
    GOAL_WOULD_GO_NEGATIVE,
    VAULT_WOULD_GO_NEGATIVE,
    LOAN_ADD_MORE_REPAID,
    UNKNOWN_SOURCE
}

data class RecordDeleteResult(
    /** Every record removed, including linked component records. */
    val deletedRecordIds: List<String> = emptyList(),
    /** Trash entry for Undo; null for permanent managed deletes. */
    val trashId: String? = null,
    val block: RecordDeleteBlock? = null
) {
    val deleted: Boolean
        get() = block == null && deletedRecordIds.isNotEmpty()
}

data class RecordDeleteFailure(
    val recordId: String,
    val block: RecordDeleteBlock
)

data class BulkRecordDeleteResult(
    val deletedRecordIds: List<String> = emptyList(),
    val trashIds: List<String> = emptyList(),
    val failures: List<RecordDeleteFailure> = emptyList()
) {
    val deletedCount: Int get() = deletedRecordIds.size
    val failedCount: Int get() = failures.size
}

/**
 * Goal/vault pot balance after deleting one entry, or null when
 * the deletion would drive the pot negative (a deposit whose
 * money was already withdrawn). Deleting a withdrawal always
 * raises the pot.
 */
fun potBalanceAfterEntryDeletion(
    balanceMinor: Long,
    direction: String,
    amountMinor: Long
): Long? {
    val after = if (direction == "DEPOSIT") {
        balanceMinor - amountMinor
    } else {
        balanceMinor + amountMinor
    }
    return after.takeIf { it >= 0L }
}

/** Invoice paid total after deleting one payment record. */
fun invoicePaidAfterRecordDeletion(
    paidMinor: Long,
    amountMinor: Long
): Long = (paidMinor - amountMinor).coerceAtLeast(0L)

/**
 * Loan status after a payment entry is deleted: a closed loan
 * reopens when money is owed again, otherwise it stays closed.
 */
fun loanStatusAfterPaymentDeletion(
    status: String,
    outstandingPrincipalMinor: Long,
    interestRemainingMinor: Long,
    feeDueMinor: Long
): String =
    if (status != "ACTIVE" &&
        (outstandingPrincipalMinor > 0L ||
            interestRemainingMinor > 0L || feeDueMinor > 0L)
    ) {
        "ACTIVE"
    } else {
        status
    }

data class RecordBundle(
    val record: RecordEntity,
    val splits: List<RecordSplitEntity>,
    val labelIds: List<String>
)

enum class WalletDeleteMode { EMPTY_ONLY, WITH_RECORDS_TO_TRASH, MOVE_RECORDS }
enum class GoalDeleteMode { RETURN_TO_WALLET, KEEP_AS_EXPENSE }

data class ReminderSnapshot(
    val bills: List<BillEntity>,
    val occurrences: List<BillOccurrenceEntity>,
    val dpsPlans: List<DpsPlanEntity>,
    val dpsInstallments: List<DpsInstallmentEntity>,
    val planned: List<PlannedPaymentEntity>,
    val loans: List<LoanEntity> = emptyList(),
    val loanPayments: List<LoanPaymentEntity> = emptyList(),
    val emiPlans: List<EmiPlanEntity> = emptyList(),
    val emiInstallments: List<EmiInstallmentEntity> = emptyList(),
    val cardProfiles: List<CardProfileEntity> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val warranties: List<WarrantyEntity> = emptyList()
)
enum class CategoryDeleteMode { MOVE_RECORDS, RECORDS_TO_TRASH }

@Serializable
private data class SplitSnapshot(val categoryId: String, val amountMinor: Long, val note: String)

@Serializable
private data class RecordSnapshot(
    val id: String,
    val type: String,
    val walletId: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: String?,
    val subCategoryId: String?,
    val dateTime: Long,
    val note: String,
    val transferFeeMinor: Long?,
    val fxRate: String?,
    val toWalletId: String?,
    val receivedAmountMinor: Long?,
    val receivedCurrency: String?,
    val source: String,
    val flowDirection: String? = null,
    // M10 links survive trash/restore. Defaults keep old snapshots
    // (written before M10) decodable.
    val contactId: String? = null,
    val placeId: String? = null,
    val receiptId: String? = null,
    val profileId: String = "personal",
    val createdAt: Long,
    val splits: List<SplitSnapshot>,
    val labelIds: List<String>,
    // Plain-record links cleared on delete and re-applied on
    // restore (defaults keep old snapshots decodable).
    val sourceRefId: String? = null,
    val importBatchId: String? = null,
    val isPending: Boolean = false,
    val isRecurringInstance: Boolean = false,
    val invoiceId: String? = null,
    val invoiceWasPaid: Boolean = false,
    val shoppingItemIds: List<String> = emptyList(),
    val groupExpenseIds: List<String> = emptyList(),
    val groupSettlementIds: List<String> = emptyList(),
    val warrantyIds: List<String> = emptyList(),
    val receiptLinkIds: List<String> = emptyList(),
    val reconciliationIds: List<String> = emptyList(),
    val pendingRecordIds: List<String> = emptyList(),
    val consumableLogs: List<ConsumableLogSnapshot> = emptyList()
)

@Serializable
private data class ConsumableLogSnapshot(
    val id: String,
    val itemId: String,
    val quantityMilli: Long,
    val unitPriceMinor: Long,
    val totalMinor: Long,
    val currency: String,
    val dateTime: Long,
    val walletId: String?,
    val categoryId: String?,
    val batched: Boolean,
    val createdAt: Long
)

@Singleton
class FinanceRepository @Inject constructor(
    private val db: AppDatabase,
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    // ---- Profiles ----
    // Every public flow below is scoped to the active profile.
    // Child rows without their own profileId (bill occurrences,
    // loan payments, EMI installments, vault entries, card
    // profiles) are scoped through their parent. Background work
    // that must cover every profile (reminders, planned payments,
    // budget alerts) uses the private all* flows / DAOs directly.
    val profiles: Flow<List<ProfileEntity>> = db.profileDao().observeAll()
    val activeProfileId: StateFlow<String> = settingsStore.activeProfileId

    private fun currentProfileId(): String = settingsStore.activeProfileId.value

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

    suspend fun setActiveProfile(id: String) {
        settingsStore.setActiveProfileId(id)
    }

    suspend fun createProfile(
        name: String,
        type: String,
        icon: String,
        color: String
    ): ProfileEntity {
        require(name.isNotBlank()) { "Profile name is required" }
        val now = System.currentTimeMillis()
        val profile = ProfileEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            type = type,
            icon = icon,
            color = color,
            createdAt = now,
            updatedAt = now
        )
        db.withTransaction {
            db.profileDao().insert(profile)
            // A new profile starts usable: its own copies of the
            // default categories and consumables. Ids are prefixed
            // with the profile id because the seeded personal ids
            // (cat_exp_food, cons_tea, ...) are global primary keys.
            db.categoryDao().insertAll(
                DefaultCategories.build(now).map { category ->
                    category.copy(
                        id = profile.id + ":" + category.id,
                        parentId = category.parentId?.let {
                            profile.id + ":" + it
                        },
                        profileId = profile.id
                    )
                }
            )
            db.lifeDao().insertConsumableItems(
                LifeDefaults.consumableItems(now).map { item ->
                    item.copy(
                        id = profile.id + ":" + item.id,
                        profileId = profile.id
                    )
                }
            )
        }
        return profile
    }

    suspend fun updateProfile(profile: ProfileEntity): ProfileEntity {
        require(profile.name.isNotBlank()) { "Profile name is required" }
        val updated = profile.copy(
            name = profile.name.trim(),
            updatedAt = System.currentTimeMillis()
        )
        db.profileDao().update(updated)
        return updated
    }

    suspend fun updateProfile(
        id: String,
        name: String,
        type: String,
        icon: String,
        color: String
    ): ProfileEntity? {
        val existing = db.profileDao().getById(id) ?: return null
        return updateProfile(
            existing.copy(name = name, type = type, icon = icon, color = color)
        )
    }

    /**
     * Deletes an empty profile. Refuses (returns false) for the
     * personal profile, the last remaining profile, and any profile
     * that still has wallets or records. Deleting the active
     * profile switches back to personal.
     */
    suspend fun deleteProfile(id: String): Boolean {
        if (id == PERSONAL_PROFILE_ID) return false
        if (db.profileDao().count() <= 1) return false
        val profile = db.profileDao().getById(id) ?: return false
        val hasWallets = db.backupDao().getAllWallets()
            .any { it.profileId == id }
        if (hasWallets) return false
        val hasRecords = db.backupDao().getAllRecords()
            .any { it.profileId == id }
        if (hasRecords) return false
        db.profileDao().delete(profile)
        if (currentProfileId() == id) {
            settingsStore.setActiveProfileId(PERSONAL_PROFILE_ID)
        }
        return true
    }

    private val allWallets: Flow<List<WalletWithBalance>> =
        db.walletDao().observeWalletsWithBalance()
    private val allCategories: Flow<List<CategoryEntity>> =
        db.categoryDao().observeAll()
    private val allBudgets: Flow<List<BudgetEntity>> =
        db.budgetDao().observeAll()
    private val allBills: Flow<List<BillEntity>> = db.billDao().observeBills()
    private val allPlannedPayments: Flow<List<PlannedPaymentEntity>> =
        db.plannedDao().observeAll()
    private val allDpsPlans: Flow<List<DpsPlanEntity>> =
        db.dpsDao().observePlans()
    private val allLoans: Flow<List<LoanEntity>> = db.loanDao().observeAll()
    private val allEmiPlans: Flow<List<EmiPlanEntity>> =
        db.emiDao().observePlans()
    private val allCardProfiles: Flow<List<CardProfileEntity>> =
        db.cardProfileDao().observeAll()

    val wallets: Flow<List<WalletWithBalance>> =
        allWallets.scopedBy { it.wallet.profileId }
    val categories: Flow<List<CategoryEntity>> =
        allCategories.scopedBy { it.profileId }
    val labels: Flow<List<LabelEntity>> =
        db.labelDao().observeAll().scopedBy { it.profileId }
    val templates: Flow<List<RecordTemplateEntity>> =
        db.recordTemplateDao().observeAll().scopedBy { it.profileId }
    val trash: Flow<List<DeletedRecordEntity>> =
        // DeletedRecordEntity has no profileId column; the record
        // snapshot inside it carries the owning profile.
        db.deletedRecordDao().observeAll().scopedBy { deleted ->
            runCatching {
                json.decodeFromString<RecordSnapshot>(deleted.snapshotJson)
                    .profileId
            }.getOrDefault(PERSONAL_PROFILE_ID)
        }
    val budgets: Flow<List<BudgetEntity>> =
        allBudgets.scopedBy { it.profileId }
    val goals: Flow<List<GoalWithSaved>> =
        db.goalDao().observeGoalsWithSaved().scopedBy { it.goal.profileId }
    val vaultEntries: Flow<List<VaultEntryEntity>> =
        db.vaultDao().observeAll().scopedByParent(
            wallets.map { list -> list.map { it.wallet.id }.toSet() }
        ) { it.walletId }
    val dpsPlans: Flow<List<DpsPlanEntity>> =
        allDpsPlans.scopedBy { it.profileId }
    val bills: Flow<List<BillEntity>> = allBills.scopedBy { it.profileId }
    val billOccurrences: Flow<List<BillOccurrenceEntity>> =
        db.billDao().observeOccurrences().scopedByParent(
            bills.map { list -> list.map { it.id }.toSet() }
        ) { it.billId }
    val plannedPayments: Flow<List<PlannedPaymentEntity>> =
        allPlannedPayments.scopedBy { it.profileId }
    val notifications: Flow<List<AppNotificationEntity>> =
        db.notificationDao().observeAll()
    val unreadNotificationCount: Flow<Int> =
        db.notificationDao().observeUnreadCount()
    val contacts: Flow<List<ContactEntity>> =
        db.contactDao().observeAll().scopedBy { it.profileId }
    val cardProfiles: Flow<List<CardProfileEntity>> =
        allCardProfiles.scopedByParent(
            wallets.map { list -> list.map { it.wallet.id }.toSet() }
        ) { it.walletId }
    val loans: Flow<List<LoanEntity>> = allLoans.scopedBy { it.profileId }
    val loanPayments: Flow<List<LoanPaymentEntity>> =
        db.loanPaymentDao().observeAll().scopedByParent(
            loans.map { list -> list.map { it.id }.toSet() }
        ) { it.loanId }
    val emiPlans: Flow<List<EmiPlanEntity>> =
        allEmiPlans.scopedBy { it.profileId }
    val emiInstallments: Flow<List<EmiInstallmentEntity>> =
        db.emiDao().observeInstallments().scopedByParent(
            emiPlans.map { list -> list.map { it.id }.toSet() }
        ) { it.planId }

    fun recentRecords(limit: Int = 4): Flow<List<RecordListRow>> =
        // The DAO limits before we can filter, so over-fetch and
        // take the first [limit] of the active profile.
        db.recordDao()
            .observeRecent((limit * 50).coerceIn(200, 2000))
            .scopedBy { it.record.profileId }
            .map { it.take(limit) }

    fun walletRecords(walletId: String, limit: Int = 20): Flow<List<RecordListRow>> =
        db.recordDao().observeForWallet(walletId, limit)

    fun walletAllRecords(walletId: String): Flow<List<RecordEntity>> =
        db.recordDao().observeAllForWallet(walletId)

    /** Records in [from, toExclusive) for stats/budget aggregation. */
    fun recordsInRange(currency: String, from: Long, toExclusive: Long) =
        db.recordDao().observeInRange(currency, from, toExclusive)
            .scopedBy { it.profileId }

    fun splitsInRange(currency: String, from: Long, toExclusive: Long) =
        combine(
            db.recordSplitDao().observeInRange(currency, from, toExclusive),
            recordsInRange(currency, from, toExclusive)
        ) { splits, records ->
            val recordIds = records.map { it.id }.toSet()
            splits.filter { it.recordId in recordIds }
        }

    fun incomeMinor(currency: String, from: Long, to: Long): Flow<Long> =
        recordsInRange(currency, from, to + 1).map { records ->
            records.filter { it.type == "INCOME" }.sumOf { it.amountMinor }
        }

    fun expenseMinor(currency: String, from: Long, to: Long): Flow<Long> =
        recordsInRange(currency, from, to + 1).map { records ->
            records.filter { it.type == "EXPENSE" }.sumOf { it.amountMinor }
        }

    suspend fun ensureSeeded() {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val seeded = db.appMetaDao().get(KEY_CATEGORIES_SEEDED)
            if (seeded == null) {
                if (db.categoryDao().countAll() == 0) {
                    db.categoryDao().insertAll(DefaultCategories.build(now))
                }
                db.appMetaDao().upsert(AppMetaEntity(KEY_CATEGORIES_SEEDED, "1", now))
            }
            // M10: default consumable items seed once (kit 4.4).
            // The meta flag means a deleted/disabled item never
            // resurrects on the next launch.
            if (db.appMetaDao().get(KEY_CONSUMABLES_SEEDED) == null) {
                if (db.lifeDao().consumableItemCount() == 0) {
                    db.lifeDao().insertConsumableItems(
                        com.hisabnest.app.data.repo.LifeDefaults
                            .consumableItems(now)
                    )
                }
                db.appMetaDao().upsert(
                    AppMetaEntity(KEY_CONSUMABLES_SEEDED, "1", now)
                )
            }
            // M11: known BD finance apps seed once into the Pay and
            // Track allowlist. Seeding reads nothing: the master
            // switch defaults OFF and Android notification access is
            // a separate system grant the user must give.
            if (db.appMetaDao().get(KEY_PAY_TRACK_SEEDED) == null) {
                if (db.automationDao().payTrackAppCount() == 0) {
                    db.automationDao().insertPayTrackApps(
                        PayTrackCore.DEFAULT_APPS.map { (name, pkg) ->
                            PayTrackAppEntity(
                                id = "paytrack_" + pkg,
                                packageName = pkg,
                                appName = name,
                                enabled = false,
                                createdAt = now,
                                updatedAt = now
                            )
                        }
                    )
                }
                db.appMetaDao().upsert(
                    AppMetaEntity(KEY_PAY_TRACK_SEEDED, "1", now)
                )
            }
            // Loan-received category backfill for existing
            // installs (new installs seed it with the rest).
            // It stays as a manual category choice only: the
            // loan system itself records principal as a signed
            // flow, never as income or expense.
            if (db.appMetaDao().get(KEY_LOAN_RECEIVED_CATEGORY) == null) {
                val profileIds = db.profileDao().observeAll().first()
                    .map { it.id }.toSet() + PERSONAL_PROFILE_ID
                for (profileId in profileIds) {
                    val id = if (profileId == PERSONAL_PROFILE_ID) {
                        "cat_inc_loan"
                    } else {
                        profileId + ":cat_inc_loan"
                    }
                    if (db.categoryDao().getById(id) == null) {
                        db.categoryDao().insert(
                            CategoryEntity(
                                id = id,
                                name = "Loan received",
                                nameBn = "ধার পাওয়া",
                                type = "INCOME",
                                icon = "loan",
                                colorHex = "#4A7DFF",
                                isDefault = true,
                                sortOrder = 9,
                                createdAt = now,
                                updatedAt = now,
                                profileId = profileId
                            )
                        )
                    }
                }
                db.appMetaDao().upsert(
                    AppMetaEntity(KEY_LOAN_RECEIVED_CATEGORY, "1", now)
                )
            }
            // Cashback category backfill for existing installs
            // (new installs seed it with the rest), so a bKash
            // cashback SMS preselects Cashback instead of
            // leaving the category blank. Once only: deleting
            // it later never resurrects it, and a user's own
            // Cashback category is never duplicated.
            if (db.appMetaDao().get(KEY_CASHBACK_CATEGORY) == null) {
                val profileIds = db.profileDao().observeAll().first()
                    .map { it.id }.toSet() + PERSONAL_PROFILE_ID
                val existing = db.categoryDao().observeAll().first()
                for (profileId in profileIds) {
                    val id = if (profileId == PERSONAL_PROFILE_ID) {
                        "cat_inc_cashback"
                    } else {
                        profileId + ":cat_inc_cashback"
                    }
                    val alreadyThere = existing.any {
                        it.profileId == profileId &&
                            it.type == "INCOME" &&
                            it.name.equals("Cashback", ignoreCase = true)
                    }
                    if (!alreadyThere &&
                        db.categoryDao().getById(id) == null
                    ) {
                        db.categoryDao().insert(
                            CategoryEntity(
                                id = id,
                                name = "Cashback",
                                nameBn = "ক্যাশব্যাক",
                                type = "INCOME",
                                icon = "refund",
                                colorHex = "#4E9276",
                                isDefault = true,
                                sortOrder = 7,
                                createdAt = now,
                                updatedAt = now,
                                profileId = profileId
                            )
                        )
                    }
                }
                db.appMetaDao().upsert(
                    AppMetaEntity(KEY_CASHBACK_CATEGORY, "1", now)
                )
            }
            db.appMetaDao().upsert(AppMetaEntity("schema_ready", "m12", now))
        }
        purgeOldTrash()
        runCatching { ensureBillOccurrences() }
        runCatching { processPlannedDue() }
    }

    /**
     * M7 reset: delete every row in every table. The caller re-seeds
     * default categories and clears preferences/secrets. The database
     * file itself (and its passphrase) is kept so the next launch
     * opens the same encrypted file, now empty.
     */
    suspend fun resetAllData() = withContext(Dispatchers.IO) {
        db.clearAllTables()
        runCatching { java.io.File(context.cacheDir, "exports").deleteRecursively() }
        // M10: receipt image files go with their rows.
        runCatching {
            java.io.File(context.filesDir, "receipts").deleteRecursively()
        }
    }

    suspend fun purgeOldTrash() {
        val cutoff = System.currentTimeMillis() - TRASH_RETENTION_MILLIS
        db.deletedRecordDao().purgeOlderThan(cutoff)
    }

    // ---- Wallets ----

    suspend fun saveWallet(wallet: WalletEntity): WalletEntity {
        val now = System.currentTimeMillis()
        val toSave = if (wallet.id.isBlank()) {
            wallet.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                sortOrder = db.walletDao().maxSortOrder() + 1,
                createdAt = now,
                updatedAt = now
            )
        } else {
            wallet.copy(updatedAt = now, rev = wallet.rev + 1)
        }
        db.walletDao().insert(toSave)
        return toSave
    }

    suspend fun setWalletHidden(wallet: WalletEntity, hidden: Boolean) {
        db.walletDao().update(
            wallet.copy(hidden = hidden, updatedAt = System.currentTimeMillis(), rev = wallet.rev + 1)
        )
    }

    suspend fun moveWallet(walletId: String, direction: Int) {
        val all = wallets.first().map { it.wallet }
        val index = all.indexOfFirst { it.id == walletId }
        val targetIndex = index + direction
        if (index < 0 || targetIndex !in all.indices) return
        val now = System.currentTimeMillis()
        val a = all[index]
        val b = all[targetIndex]
        db.withTransaction {
            db.walletDao().update(a.copy(sortOrder = b.sortOrder, updatedAt = now))
            db.walletDao().update(b.copy(sortOrder = a.sortOrder, updatedAt = now))
        }
    }

    suspend fun walletRecordCount(walletId: String): Int =
        db.walletDao().recordCount(walletId)

    suspend fun deleteWallet(
        wallet: WalletEntity,
        mode: WalletDeleteMode,
        moveTargetId: String? = null
    ) {
        val now = System.currentTimeMillis()
        when (mode) {
            WalletDeleteMode.EMPTY_ONLY -> {
                require(db.walletDao().recordCount(wallet.id) == 0) { "Wallet is not empty" }
                db.walletDao().deleteById(wallet.id)
            }
            WalletDeleteMode.MOVE_RECORDS -> {
                val target = requireNotNull(moveTargetId) { "Move target required" }
                require(target != wallet.id) { "Move target must be another wallet" }
                db.withTransaction {
                    db.walletDao().moveOutgoingRecords(wallet.id, target, now)
                    db.walletDao().moveIncomingRecords(wallet.id, target, now)
                    db.walletDao().deleteById(wallet.id)
                }
            }
            WalletDeleteMode.WITH_RECORDS_TO_TRASH -> {
                // Managed records are reversed permanently, plain
                // ones go to Trash. If a record cannot be deleted
                // safely (EMI-linked expense), keep the wallet
                // instead of orphaning that record.
                val records = db.recordDao().getByWallet(wallet.id)
                var blocked = 0
                for (record in records) {
                    val result = deleteRecordDetailed(record.id)
                    if (!result.deleted &&
                        result.block != RecordDeleteBlock.NOT_FOUND
                    ) {
                        blocked++
                    }
                }
                require(blocked == 0) {
                    "Some records in this wallet are linked to an " +
                        "EMI plan. Unlink or delete the plan first"
                }
                db.walletDao().deleteById(wallet.id)
            }
        }
    }

    /** Set current balance by creating an adjustment record for the difference. */
    suspend fun adjustWalletToCurrentBalance(wallet: WalletEntity, targetMinor: Long) {
        val current = allWallets.first().firstOrNull { it.wallet.id == wallet.id }?.balanceMinor
            ?: wallet.openingBalanceMinor
        val diff = targetMinor - current
        if (diff == 0L) return
        val now = System.currentTimeMillis()
        db.recordDao().insert(
            RecordEntity(
                id = UUID.randomUUID().toString(),
                type = if (diff > 0) "INCOME" else "EXPENSE",
                walletId = wallet.id,
                amountMinor = kotlin.math.abs(diff),
                currency = wallet.currency,
                categoryId = if (diff > 0) "cat_inc_other" else "cat_exp_other",
                dateTime = now,
                note = "Balance adjustment",
                source = "MANUAL",
                profileId = wallet.profileId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    // ---- Categories ----

    suspend fun saveCategory(category: CategoryEntity): CategoryEntity {
        val now = System.currentTimeMillis()
        val toSave = if (category.id.isBlank()) {
            category.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            category.copy(updatedAt = now, rev = category.rev + 1)
        }
        db.categoryDao().insert(toSave)
        return toSave
    }

    suspend fun categoryRecordCount(categoryId: String): Int =
        db.categoryDao().recordCount(categoryId)

    suspend fun deleteCategory(
        category: CategoryEntity,
        mode: CategoryDeleteMode,
        moveTargetId: String? = null
    ) {
        val now = System.currentTimeMillis()
        db.budgetDao().deleteByCategory(category.id)
        val all = categories.first()
        val children = all.filter { it.parentId == category.id }
        val fallbackBase =
            if (category.type == "INCOME") "cat_inc_other" else "cat_exp_other"
        val fallbackOther = all.firstOrNull {
            it.id == category.profileId + ":" + fallbackBase
        }?.id ?: fallbackBase

        if (mode == CategoryDeleteMode.RECORDS_TO_TRASH) {
            val ids = (listOf(category.id) + children.map { it.id }).toSet()
            val records = db.recordDao().getByCategory(category.id)
                .plus(children.flatMap { db.recordDao().getByCategory(it.id) })
                .distinctBy { it.id }
            for (record in records) {
                val result = deleteRecordDetailed(record.id)
                if (!result.deleted &&
                    result.block != RecordDeleteBlock.NOT_FOUND
                ) {
                    // Cannot delete safely (EMI-linked expense):
                    // move it to Other instead of leaving it
                    // pointing at the deleted category.
                    db.recordDao().getById(record.id)?.let { surviving ->
                        db.recordDao().update(
                            surviving.copy(
                                categoryId = if (
                                    surviving.categoryId in ids
                                ) {
                                    fallbackOther
                                } else {
                                    surviving.categoryId
                                },
                                subCategoryId = if (
                                    surviving.subCategoryId in ids
                                ) {
                                    null
                                } else {
                                    surviving.subCategoryId
                                },
                                updatedAt = now,
                                rev = surviving.rev + 1
                            )
                        )
                    }
                }
            }
            // Splits in surviving records that pointed here move to Other.
            for (id in ids) {
                if (id != fallbackOther) db.categoryDao().moveSplitRecords(id, fallbackOther, now)
            }
            db.withTransaction {
                children.forEach { db.categoryDao().deleteById(it.id) }
                db.categoryDao().deleteById(category.id)
            }
            return
        }

        // MOVE_RECORDS
        val target = moveTargetId
        db.withTransaction {
            if (target != null) {
                db.categoryDao().moveCategoryRecords(category.id, target, now)
                db.categoryDao().moveSplitRecords(category.id, target, now)
            } else {
                db.categoryDao().moveCategoryRecords(category.id, fallbackOther, now)
                db.categoryDao().moveSplitRecords(category.id, fallbackOther, now)
            }
            val targetCategory = target?.let { db.categoryDao().getById(it) }
            for (child in children) {
                if (targetCategory != null && targetCategory.parentId == null &&
                    targetCategory.id != category.id
                ) {
                    // Reparent subcategories under the target parent.
                    db.categoryDao().update(child.copy(parentId = targetCategory.id, updatedAt = now))
                } else {
                    // Move child records to the target (or Other), then remove child.
                    val dest = target ?: fallbackOther
                    db.categoryDao().moveSubCategoryRecords(child.id, null, now)
                    // Records that had this child as subcategory now need a category.
                    db.categoryDao().moveCategoryRecords(child.id, dest, now)
                    db.categoryDao().moveSplitRecords(child.id, dest, now)
                    db.categoryDao().deleteById(child.id)
                }
            }
            db.categoryDao().deleteById(category.id)
        }
    }

    // ---- Labels ----

    suspend fun addLabel(name: String, colorHex: String): LabelEntity {
        val now = System.currentTimeMillis()
        val label = LabelEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            colorHex = colorHex,
            profileId = currentProfileId(),
            createdAt = now,
            updatedAt = now
        )
        db.labelDao().insert(label)
        return label
    }

    suspend fun deleteLabel(label: LabelEntity) {
        // M10: unlink first so no orphan record_labels rows remain.
        db.withTransaction {
            db.recordLabelDao().deleteForLabel(label.id)
            db.labelDao().deleteById(label.id)
        }
    }

    suspend fun saveLabel(label: LabelEntity): LabelEntity {
        val now = System.currentTimeMillis()
        val toSave = if (label.id.isBlank()) {
            label.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            label.copy(updatedAt = now, rev = label.rev + 1)
        }
        db.labelDao().insert(toSave)
        return toSave
    }

    // ---- Records ----

    suspend fun getRecordBundle(id: String): RecordBundle? {
        val record = db.recordDao().getById(id) ?: return null
        return RecordBundle(
            record = record,
            splits = db.recordSplitDao().getForRecord(id),
            labelIds = db.recordLabelDao().getLabelIds(id)
        )
    }

    suspend fun saveRecord(draft: RecordDraft): String {
        require(draft.amountMinor > 0) { "Amount must be greater than zero" }
        require(draft.amountMinor <= 1_000_000_000_000_000L) {
            "Amount is too large"
        }
        require(draft.walletId.isNotBlank()) { "Wallet is required" }
        if (draft.type == "TRANSFER" &&
            draft.flowDirection !in setOf("IN", "OUT")
        ) {
            require(!draft.toWalletId.isNullOrBlank()) { "Destination wallet is required" }
            require(draft.toWalletId != draft.walletId) { "Choose a different destination wallet" }
        }
        if (draft.splits.isNotEmpty()) {
            require(
                SplitValidator.isValid(draft.amountMinor, draft.splits.map { it.amountMinor })
            ) { "Split amounts must add up to the total" }
        }
        val now = System.currentTimeMillis()
        val existing = draft.id?.let { db.recordDao().getById(it) }
        val recordProfileId = existing?.profileId
            ?: db.walletDao().getById(draft.walletId)?.profileId
            ?: currentProfileId()
        require(existing == null || isUserEditableSource(existing.source)) {
            "This record is managed by its goal, DPS or bill"
        }
        require(existing?.emiPlanId == null) {
            "This record is linked to an EMI plan. Unlink or close the plan first"
        }
        val record = RecordEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            type = draft.type,
            walletId = draft.walletId,
            amountMinor = draft.amountMinor,
            currency = draft.currency,
            categoryId = draft.categoryId,
            subCategoryId = draft.subCategoryId,
            dateTime = draft.dateTime,
            note = draft.note.trim(),
            contactId = draft.contactId,
            placeId = draft.placeId,
            // Receipt attachment is managed by the receipts gallery,
            // never by the editor, so an edit must not drop it.
            receiptId = existing?.receiptId,
            transferGroupId = if (draft.type == "TRANSFER" &&
                draft.flowDirection == null &&
                existing?.flowDirection == null
            ) {
                existing?.transferGroupId ?: UUID.randomUUID().toString()
            } else null,
            transferFeeMinor = draft.transferFeeMinor?.takeIf { it > 0 },
            fxRate = draft.fxRate,
            exchangeBaseMinor = draft.receivedAmountMinor,
            toWalletId = draft.toWalletId,
            receivedAmountMinor = draft.receivedAmountMinor,
            receivedCurrency = draft.receivedCurrency,
            source = existing?.source ?: draft.source,
            sourceRefId = existing?.sourceRefId ?: draft.sourceRefId,
            flowDirection = existing?.flowDirection ?: draft.flowDirection,
            profileId = recordProfileId,
            isPending = existing?.isPending ?: false,
            isRecurringInstance = existing?.isRecurringInstance ?: false,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            rev = (existing?.rev ?: 0) + 1
        )
        db.withTransaction {
            db.recordDao().insert(record)
            db.recordSplitDao().deleteForRecord(record.id)
            if (draft.splits.isNotEmpty()) {
                db.recordSplitDao().insertAll(
                    draft.splits.map { split ->
                        RecordSplitEntity(
                            id = UUID.randomUUID().toString(),
                            recordId = record.id,
                            categoryId = split.categoryId,
                            amountMinor = split.amountMinor,
                            note = split.note,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                )
            }
            db.recordLabelDao().deleteForRecord(record.id)
            if (draft.labelIds.isNotEmpty()) {
                db.recordLabelDao().insertAll(
                    draft.labelIds.distinct().map { labelId ->
                        RecordLabelEntity(record.id, labelId, now)
                    }
                )
            }
        }
        // M11 Magic Rules run once on every newly created record
        // (manual, AI-confirmed and Pay and Track alike). Edits do
        // not re-run rules, so a goal split can never double-fire.
        if (existing == null) {
            runCatching { applyMagicRules(record.id) }
        }
        runCatching { checkBudgetAlerts() }
        return record.id
    }

    /**
     * M11: applies enabled Magic Rules to one freshly created record
     * in a single engine pass. Category/wallet/note/label edits are
     * written back; goal splits move money through the normal goal
     * flow (source GOAL), which is never fed back into the engine,
     * so rules cannot loop. A goal split that fails (for example
     * insufficient balance) is skipped, never half-applied, and the
     * record itself always survives.
     */
    suspend fun applyMagicRules(recordId: String) {
        val bundle = getRecordBundle(recordId) ?: return
        val record = bundle.record
        if (record.deletedAt != null || record.isPending) return
        // Managed money movement is never re-categorised by rules.
        if (record.source in setOf(
                "GOAL", "VAULT", "DPS", "BILL", "LOAN", "EMI", "CONSUMABLE"
            )
        ) return
        val rules = db.automationDao().enabledMagicRules()
            .filter { it.profileId == record.profileId }
        if (rules.isEmpty()) return
        val payeeText = record.contactId?.let {
            db.contactDao().getById(it)?.name
        } ?: ""
        val outcome = MagicRuleEngine.apply(
            rules.map { it.toRuleSpec() },
            RuleInput(
                type = record.type,
                amountMinor = record.amountMinor,
                currency = record.currency,
                walletId = record.walletId,
                categoryId = record.categoryId,
                note = record.note,
                payeeText = payeeText,
                labelIds = bundle.labelIds.toSet()
            )
        )
        if (!outcome.changed) return
        val now = System.currentTimeMillis()
        // Only point at rows that still exist.
        val newCategoryId = outcome.categoryId?.takeIf {
            db.categoryDao().getById(it) != null
        }
        val newWalletId = outcome.walletId?.takeIf {
            db.walletDao().getById(it) != null && it != record.toWalletId
        }
        if (newCategoryId != null || newWalletId != null ||
            outcome.note != null
        ) {
            db.recordDao().insert(
                record.copy(
                    categoryId = newCategoryId ?: record.categoryId,
                    subCategoryId = if (newCategoryId != null) {
                        null
                    } else {
                        record.subCategoryId
                    },
                    walletId = newWalletId ?: record.walletId,
                    note = outcome.note ?: record.note,
                    updatedAt = now,
                    rev = record.rev + 1
                )
            )
        }
        if (outcome.labelIdsToAdd.isNotEmpty()) {
            val existingLabels = db.labelDao().observeAll().first()
                .map { it.id }.toSet()
            val toAdd = outcome.labelIdsToAdd.intersect(existingLabels)
            if (toAdd.isNotEmpty()) {
                db.recordLabelDao().insertAll(
                    toAdd.map { RecordLabelEntity(record.id, it, now) }
                )
            }
        }
        for (split in outcome.goalSplits) {
            runCatching {
                addGoalFunds(
                    goalId = split.goalId,
                    walletId = newWalletId ?: record.walletId,
                    amountMinor = split.amountMinor,
                    note = "Magic Rule"
                )
            }
        }
        outcome.appliedRuleIds.forEach { ruleId ->
            runCatching { db.automationDao().markRuleApplied(ruleId, now) }
        }
    }

    suspend fun duplicateRecord(id: String): String? {
        val bundle = getRecordBundle(id) ?: return null
        if (!isUserDeletableSource(bundle.record.source)) return null
        if (bundle.record.emiPlanId != null) return null
        val now = System.currentTimeMillis()
        val copy = bundle.record.copy(
            id = UUID.randomUUID().toString(),
            dateTime = now,
            transferGroupId = if (bundle.record.type == "TRANSFER") {
                UUID.randomUUID().toString()
            } else null,
            // A duplicated record does not share the receipt photo,
            // consumable log or import batch: it is a plain manual
            // record from now on.
            receiptId = null,
            source = "MANUAL",
            sourceRefId = null,
            importBatchId = null,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
            rev = 1
        )
        db.withTransaction {
            db.recordDao().insert(copy)
            if (bundle.splits.isNotEmpty()) {
                db.recordSplitDao().insertAll(
                    bundle.splits.map {
                        it.copy(
                            id = UUID.randomUUID().toString(),
                            recordId = copy.id,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                )
            }
            if (bundle.labelIds.isNotEmpty()) {
                db.recordLabelDao().insertAll(
                    bundle.labelIds.map { RecordLabelEntity(copy.id, it, now) }
                )
            }
        }
        runCatching { applyMagicRules(copy.id) }
        return copy.id
    }

    /**
     * Deletes one record the safe way for its type:
     * - plain records move to Trash (Undo/restore re-links them);
     * - managed records (goal/vault/DPS/bill/loan/EMI) are deleted
     *   permanently together with their linked entry, in one
     *   transaction, so wallet balances (derived from records) and
     *   the linked state can never drift apart. Deleting one
     *   component of a loan/EMI payment deletes the whole payment;
     *   deleting the main loan record deletes the whole loan, and
     *   deleting the EMI conversion record unlinks/deletes the
     *   plan (the confirmation dialog warns about this);
     * - records that cannot be deleted safely return a specific
     *   [RecordDeleteBlock] instead of a generic failure.
     */
    suspend fun deleteRecordDetailed(id: String): RecordDeleteResult {
        val bundle = getRecordBundle(id)
            ?: return RecordDeleteResult(block = RecordDeleteBlock.NOT_FOUND)
        val record = bundle.record
        return when (recordDeleteKind(record.source, record.emiPlanId)) {
            RecordDeleteKind.BLOCKED -> RecordDeleteResult(
                block = if (record.emiPlanId != null) {
                    RecordDeleteBlock.EMI_LINKED_EXPENSE
                } else {
                    RecordDeleteBlock.UNKNOWN_SOURCE
                }
            )
            RecordDeleteKind.PLAIN_TRASH -> deletePlainRecordToTrash(bundle)
            RecordDeleteKind.MANAGED_REVERSAL -> {
                val result = deleteManagedRecord(record)
                if (result.deleted) {
                    rescheduleReminders()
                    runCatching { checkBudgetAlerts() }
                }
                result
            }
        }
    }

    /**
     * Bulk delete: each record is attempted on its own, so one
     * blocked record never stops the rest. Records already removed
     * as part of a linked payment/loan/plan count as deleted, not
     * as failures. [BulkRecordDeleteResult.deletedRecordIds] holds
     * the selected ids that were deleted.
     */
    suspend fun deleteRecordsDetailed(
        ids: List<String>
    ): BulkRecordDeleteResult {
        val selected = ids.distinct()
        val removed = mutableSetOf<String>()
        val trashIds = mutableListOf<String>()
        val failures = mutableListOf<RecordDeleteFailure>()
        for (id in selected) {
            if (id in removed) continue
            val result = deleteRecordDetailed(id)
            if (result.deleted) {
                removed += result.deletedRecordIds
                result.trashId?.let { trashIds += it }
            } else {
                failures += RecordDeleteFailure(
                    id,
                    result.block ?: RecordDeleteBlock.UNKNOWN_SOURCE
                )
            }
        }
        return BulkRecordDeleteResult(
            deletedRecordIds = selected.filter { it in removed },
            trashIds = trashIds,
            failures = failures
        )
    }

    /** Linked plain-record rows cleared on delete, restored on undo. */
    private class PlainRecordLinks(
        val invoiceId: String?,
        val invoiceWasPaid: Boolean,
        val shoppingItemIds: List<String>,
        val groupExpenseIds: List<String>,
        val groupSettlementIds: List<String>,
        val warrantyIds: List<String>,
        val receiptLinkIds: List<String>,
        val reconciliationIds: List<String>,
        val pendingRecordIds: List<String>,
        val consumableLogs: List<ConsumableLogSnapshot>
    )

    private suspend fun plainRecordLinks(
        record: RecordEntity,
        includeInvoice: Boolean
    ): PlainRecordLinks {
        val invoice = if (includeInvoice && record.type == "INCOME") {
            record.sourceRefId?.let { db.lifeDao().invoice(it) }
        } else {
            null
        }
        return PlainRecordLinks(
            invoiceId = invoice?.id,
            invoiceWasPaid = invoice?.status == "PAID",
            shoppingItemIds = db.lifeDao()
                .shoppingItemsByConvertedRecordId(record.id)
                .map { it.id },
            groupExpenseIds = db.automationDao()
                .groupExpensesByRecordId(record.id).map { it.id },
            groupSettlementIds = db.automationDao()
                .groupSettlementsByRecordId(record.id).map { it.id },
            warrantyIds = db.lifeDao().warrantiesByRecordId(record.id)
                .map { it.id },
            receiptLinkIds = db.lifeDao().receiptsForRecord(record.id)
                .map { it.id },
            reconciliationIds = db.automationDao()
                .reconciliationsByAdjustmentRecordId(record.id)
                .map { it.id },
            pendingRecordIds = db.automationDao()
                .pendingByRecordId(record.id).map { it.id },
            consumableLogs = db.lifeDao()
                .consumableLogsByRecordId(record.id).map { log ->
                    ConsumableLogSnapshot(
                        id = log.id,
                        itemId = log.itemId,
                        quantityMilli = log.quantityMilli,
                        unitPriceMinor = log.unitPriceMinor,
                        totalMinor = log.totalMinor,
                        currency = log.currency,
                        dateTime = log.dateTime,
                        walletId = log.walletId,
                        categoryId = log.categoryId,
                        batched = log.batched,
                        createdAt = log.createdAt
                    )
                }
        )
    }

    /**
     * Clears every plain-record link to [record] inside the
     * caller's transaction: shopping items can be converted
     * again, group/warranty/receipt/reconciliation/pending rows
     * keep their own history without a dangling record id, and an
     * invoice payment lowers the invoice paid total again.
     * Consumable logs are removed with their expense.
     */
    private suspend fun clearPlainRecordLinks(
        record: RecordEntity,
        links: PlainRecordLinks,
        now: Long
    ) {
        db.lifeDao().deleteConsumableLogsForRecord(record.id)
        for (itemId in links.shoppingItemIds) {
            db.lifeDao().shoppingItem(itemId)?.let { item ->
                if (item.convertedRecordId == record.id) {
                    db.lifeDao().updateShoppingItem(
                        item.copy(
                            convertedRecordId = null,
                            updatedAt = now,
                            rev = item.rev + 1
                        )
                    )
                }
            }
        }
        for (expenseId in links.groupExpenseIds) {
            db.automationDao().groupExpense(expenseId)?.let { expense ->
                if (expense.recordId == record.id) {
                    db.automationDao().updateGroupExpense(
                        expense.copy(
                            recordId = null,
                            updatedAt = now,
                            rev = expense.rev + 1
                        )
                    )
                }
            }
        }
        val settlements = db.automationDao()
            .groupSettlementsByRecordId(record.id)
        for (settlement in settlements) {
            db.automationDao().updateGroupSettlement(
                settlement.copy(
                    recordId = null,
                    updatedAt = now,
                    rev = settlement.rev + 1
                )
            )
        }
        for (warrantyId in links.warrantyIds) {
            db.lifeDao().warranty(warrantyId)?.let { warranty ->
                if (warranty.recordId == record.id) {
                    db.lifeDao().updateWarranty(
                        warranty.copy(
                            recordId = null,
                            updatedAt = now,
                            rev = warranty.rev + 1
                        )
                    )
                }
            }
        }
        for (receiptId in links.receiptLinkIds) {
            db.lifeDao().receipt(receiptId)?.let { receipt ->
                if (receipt.recordId == record.id) {
                    db.lifeDao().updateReceipt(
                        receipt.copy(
                            recordId = null,
                            updatedAt = now,
                            rev = receipt.rev + 1
                        )
                    )
                }
            }
        }
        val reconciliations = db.automationDao()
            .reconciliationsByAdjustmentRecordId(record.id)
        for (row in reconciliations) {
            db.automationDao().updateReconciliation(
                row.copy(
                    adjustmentRecordId = null,
                    updatedAt = now,
                    rev = row.rev + 1
                )
            )
        }
        val pending = db.automationDao().pendingByRecordId(record.id)
        for (row in pending) {
            db.automationDao().updatePendingRecord(
                row.copy(
                    recordId = null,
                    updatedAt = now,
                    rev = row.rev + 1
                )
            )
        }
        links.invoiceId?.let { invoiceId ->
            db.lifeDao().invoice(invoiceId)?.let { invoice ->
                db.lifeDao().updateInvoice(
                    invoice.copy(
                        paidMinor = invoicePaidAfterRecordDeletion(
                            invoice.paidMinor,
                            record.amountMinor
                        ),
                        status = if (invoice.status == "PAID") {
                            "SENT"
                        } else {
                            invoice.status
                        },
                        paidRecordId = if (
                            invoice.paidRecordId == record.id
                        ) {
                            null
                        } else {
                            invoice.paidRecordId
                        },
                        updatedAt = now,
                        rev = invoice.rev + 1
                    )
                )
            }
        }
    }

    /** Deletes record rows plus their splits/labels/links. */
    private suspend fun deleteRecordRows(ids: Collection<String>) {
        val now = System.currentTimeMillis()
        for (id in ids.distinct()) {
            val record = db.recordDao().getById(id) ?: continue
            clearPlainRecordLinks(
                record,
                plainRecordLinks(record, includeInvoice = false),
                now
            )
            db.recordSplitDao().deleteForRecord(id)
            db.recordLabelDao().deleteForRecord(id)
            db.recordDao().deleteById(id)
        }
    }

    private suspend fun deletePlainRecordToTrash(
        bundle: RecordBundle
    ): RecordDeleteResult {
        val record = bundle.record
        val now = System.currentTimeMillis()
        val links = plainRecordLinks(record, includeInvoice = true)
        val snapshot = RecordSnapshot(
            id = record.id,
            type = record.type,
            walletId = record.walletId,
            amountMinor = record.amountMinor,
            currency = record.currency,
            categoryId = record.categoryId,
            subCategoryId = record.subCategoryId,
            dateTime = record.dateTime,
            note = record.note,
            transferFeeMinor = record.transferFeeMinor,
            fxRate = record.fxRate,
            toWalletId = record.toWalletId,
            receivedAmountMinor = record.receivedAmountMinor,
            receivedCurrency = record.receivedCurrency,
            source = record.source,
            flowDirection = record.flowDirection,
            contactId = record.contactId,
            placeId = record.placeId,
            receiptId = record.receiptId,
            profileId = record.profileId,
            createdAt = record.createdAt,
            splits = bundle.splits.map {
                SplitSnapshot(it.categoryId, it.amountMinor, it.note)
            },
            labelIds = bundle.labelIds,
            sourceRefId = record.sourceRefId,
            importBatchId = record.importBatchId,
            isPending = record.isPending,
            isRecurringInstance = record.isRecurringInstance,
            invoiceId = links.invoiceId,
            invoiceWasPaid = links.invoiceWasPaid,
            shoppingItemIds = links.shoppingItemIds,
            groupExpenseIds = links.groupExpenseIds,
            groupSettlementIds = links.groupSettlementIds,
            warrantyIds = links.warrantyIds,
            receiptLinkIds = links.receiptLinkIds,
            reconciliationIds = links.reconciliationIds,
            pendingRecordIds = links.pendingRecordIds,
            consumableLogs = links.consumableLogs
        )
        val categoryName = record.categoryId?.let {
            db.categoryDao().getById(it)?.name
        }
        val deleted = DeletedRecordEntity(
            id = UUID.randomUUID().toString(),
            originalRecordId = record.id,
            snapshotJson = json.encodeToString(snapshot),
            title = record.note.ifBlank { categoryName ?: record.type },
            amountMinor = record.amountMinor,
            currency = record.currency,
            // Display type only (restore uses the snapshot):
            // keep flow direction so Trash shows + / - exactly
            // like History instead of a bare transfer amount.
            type = when (record.flowDirection) {
                "IN" -> "TRANSFER_IN"
                "OUT" -> "TRANSFER_OUT"
                else -> record.type
            },
            createdAt = now,
            updatedAt = now,
            deletedAt = now
        )
        db.withTransaction {
            db.deletedRecordDao().insert(deleted)
            clearPlainRecordLinks(record, links, now)
            db.recordSplitDao().deleteForRecord(record.id)
            db.recordLabelDao().deleteForRecord(record.id)
            db.recordDao().deleteById(record.id)
        }
        return RecordDeleteResult(
            deletedRecordIds = listOf(record.id),
            trashId = deleted.id
        )
    }

    /**
     * Permanent managed deletion with linked-state reversal.
     * Every branch checks its block condition before writing and
     * then mutates inside one transaction.
     */
    private suspend fun deleteManagedRecord(
        record: RecordEntity
    ): RecordDeleteResult {
        val now = System.currentTimeMillis()
        return when (record.source) {
            "GOAL" -> {
                val tx = db.goalTxDao().getByRecordId(record.id)
                    ?: return deleteOrphanManagedRecord(record)
                val goal = db.goalDao().getById(tx.goalId)
                val saved = db.goalDao().savedMinor(tx.goalId)
                val savedAfter = potBalanceAfterEntryDeletion(
                    saved, tx.direction, tx.amountMinor
                ) ?: return RecordDeleteResult(
                    block = RecordDeleteBlock.GOAL_WOULD_GO_NEGATIVE
                )
                db.withTransaction {
                    db.goalTxDao().deleteById(tx.id)
                    deleteRecordRows(listOf(record.id))
                    if (goal != null) {
                        val achievedAt = when {
                            savedAfter >= goal.targetMinor ->
                                goal.achievedAt ?: now
                            else -> null
                        }
                        if (achievedAt != goal.achievedAt) {
                            db.goalDao().update(
                                goal.copy(
                                    achievedAt = achievedAt,
                                    updatedAt = now,
                                    rev = goal.rev + 1
                                )
                            )
                        }
                    }
                }
                RecordDeleteResult(deletedRecordIds = listOf(record.id))
            }
            "VAULT" -> {
                val entry = db.vaultDao().getByRecordId(record.id)
                    ?: return deleteOrphanManagedRecord(record)
                // Profile-scoped vault balance (the DAO sum mixes
                // every profile's vault together).
                val profileWalletIds = db.backupDao().getAllWallets()
                    .filter { it.profileId == record.profileId }
                    .map { it.id }.toSet()
                val balance = db.vaultDao().observeAll().first()
                    .filter {
                        it.currency == entry.currency &&
                            it.walletId in profileWalletIds
                    }
                    .sumOf {
                        if (it.direction == "DEPOSIT") it.amountMinor
                        else -it.amountMinor
                    }
                potBalanceAfterEntryDeletion(
                    balance, entry.direction, entry.amountMinor
                ) ?: return RecordDeleteResult(
                    block = RecordDeleteBlock.VAULT_WOULD_GO_NEGATIVE
                )
                db.withTransaction {
                    db.vaultDao().deleteById(entry.id)
                    deleteRecordRows(listOf(record.id))
                }
                RecordDeleteResult(deletedRecordIds = listOf(record.id))
            }
            "DPS" -> {
                val installment = db.dpsDao()
                    .getInstallmentByRecordId(record.id)
                val plan = (installment?.planId ?: record.sourceRefId)
                    ?.let { db.dpsDao().getPlan(it) }
                when {
                    installment != null -> {
                        if (plan != null && plan.status != "ACTIVE") {
                            return RecordDeleteResult(
                                block = RecordDeleteBlock.DPS_PLAN_CLOSED
                            )
                        }
                        db.withTransaction {
                            db.dpsDao().updateInstallment(
                                installment.copy(
                                    paidAt = null,
                                    recordId = null,
                                    updatedAt = now,
                                    rev = installment.rev + 1
                                )
                            )
                            deleteRecordRows(listOf(record.id))
                        }
                        RecordDeleteResult(
                            deletedRecordIds = listOf(record.id)
                        )
                    }
                    plan != null && plan.status != "ACTIVE" &&
                        record.flowDirection == "IN" -> {
                        // The payout record: deleting it reopens
                        // the plan so it can be closed again.
                        db.withTransaction {
                            db.dpsDao().updatePlan(
                                plan.copy(
                                    status = "ACTIVE",
                                    closedAt = null,
                                    payoutMinor = null,
                                    updatedAt = now,
                                    rev = plan.rev + 1
                                )
                            )
                            deleteRecordRows(listOf(record.id))
                        }
                        RecordDeleteResult(
                            deletedRecordIds = listOf(record.id)
                        )
                    }
                    else -> deleteOrphanManagedRecord(record)
                }
            }
            "BILL" -> {
                val occurrence = db.billDao()
                    .getOccurrenceByRecordId(record.id)
                    ?: record.sourceRefId
                        ?.let { db.billDao().getOccurrence(it) }
                        ?.takeIf { it.recordId == record.id }
                    ?: return deleteOrphanManagedRecord(record)
                db.withTransaction {
                    db.billDao().updateOccurrence(
                        occurrence.copy(
                            status = "UPCOMING",
                            paidAt = null,
                            paidAmountMinor = null,
                            recordId = null,
                            snoozedUntil = null,
                            updatedAt = now,
                            rev = occurrence.rev + 1
                        )
                    )
                    deleteRecordRows(listOf(record.id))
                }
                RecordDeleteResult(deletedRecordIds = listOf(record.id))
            }
            "LOAN" -> deleteLoanRecord(record, now)
            "EMI" -> deleteEmiRecord(record, now)
            else -> RecordDeleteResult(
                block = RecordDeleteBlock.UNKNOWN_SOURCE
            )
        }
    }

    /**
     * A managed record whose linked entry is already gone (for
     * example the goal/bill/plan was deleted first, or a goal
     * closing-return record): deleting the record alone reverses
     * the wallet balance and leaves no orphan state.
     */
    private suspend fun deleteOrphanManagedRecord(
        record: RecordEntity
    ): RecordDeleteResult {
        db.withTransaction { deleteRecordRows(listOf(record.id)) }
        return RecordDeleteResult(deletedRecordIds = listOf(record.id))
    }

    private suspend fun deleteLoanRecord(
        record: RecordEntity,
        now: Long
    ): RecordDeleteResult {
        val loan = record.sourceRefId?.let { db.loanDao().getById(it) }
            ?: return deleteOrphanManagedRecord(record)
        val payments = db.loanPaymentDao().getForLoan(loan.id)
        val payment = payments.firstOrNull { entry ->
            record.id in entry.recordIds.split(",")
                .filter { it.isNotBlank() }
        }
        return when {
            record.id == loan.disbursedRecordId -> {
                // The main loan record: deleting it deletes the
                // whole loan with every payment record, restoring
                // all wallet balances (same as deleteLoan).
                val ids = (listOfNotNull(
                    loan.disbursedRecordId, loan.feeRecordId
                ) + payments.flatMap { entry ->
                    entry.recordIds.split(",").filter { it.isNotBlank() }
                }).distinct()
                val existingIds = ids.filter {
                    db.recordDao().getById(it) != null
                }
                db.withTransaction {
                    deleteRecordRows(existingIds)
                    db.loanPaymentDao().deleteForLoan(loan.id)
                    db.loanDao().deleteById(loan.id)
                }
                RecordDeleteResult(deletedRecordIds = existingIds)
            }
            payment != null -> {
                if (payment.kind == "ADD_MORE") {
                    val addedMore = payments
                        .filter { it.kind == "ADD_MORE" }
                        .sumOf { it.amountMinor }
                    val principalPaid = payments
                        .filter { it.kind != "ADD_MORE" }
                        .sumOf { it.principalPartMinor }
                    if (principalPaid > loan.principalMinor +
                        (addedMore - payment.amountMinor)
                    ) {
                        return RecordDeleteResult(
                            block =
                                RecordDeleteBlock.LOAN_ADD_MORE_REPAID
                        )
                    }
                }
                // One component record deletes the whole payment
                // entry (principal/interest/fee records together),
                // so outstanding/paid state stays consistent.
                val ids = payment.recordIds.split(",")
                    .filter { it.isNotBlank() }.distinct()
                val existingIds = ids.filter {
                    db.recordDao().getById(it) != null
                }
                db.withTransaction {
                    deleteRecordRows(existingIds)
                    db.loanPaymentDao().deleteById(payment.id)
                    val remaining = payments.filter { it.id != payment.id }
                    val summary = loanSummary(loan, remaining)
                    val status = loanStatusAfterPaymentDeletion(
                        loan.status,
                        summary.outstandingPrincipalMinor,
                        summary.interestRemainingMinor,
                        summary.feeDueMinor
                    )
                    if (status != loan.status) {
                        db.loanDao().update(
                            loan.copy(
                                status = status,
                                updatedAt = now,
                                rev = loan.rev + 1
                            )
                        )
                    }
                }
                RecordDeleteResult(deletedRecordIds = existingIds)
            }
            record.id == loan.feeRecordId -> {
                db.withTransaction {
                    db.loanDao().update(
                        loan.copy(
                            feeRecordId = null,
                            updatedAt = now,
                            rev = loan.rev + 1
                        )
                    )
                    deleteRecordRows(listOf(record.id))
                }
                RecordDeleteResult(deletedRecordIds = listOf(record.id))
            }
            else -> deleteOrphanManagedRecord(record)
        }
    }

    private suspend fun deleteEmiRecord(
        record: RecordEntity,
        now: Long
    ): RecordDeleteResult {
        val plan = record.sourceRefId?.let { db.emiDao().getPlan(it) }
            ?: return deleteOrphanManagedRecord(record)
        val installments = db.emiDao().getInstallments(plan.id)
        val installment = installments.firstOrNull { entry ->
            record.id in entry.recordIds.split(",")
                .filter { it.isNotBlank() }
        }
        return when {
            installment != null -> {
                if (plan.status == "SETTLED_EARLY") {
                    return RecordDeleteResult(
                        block = RecordDeleteBlock.EMI_PLAN_SETTLED
                    )
                }
                // One component record undoes the whole
                // installment payment, like undoEmiInstallment.
                val ids = installment.recordIds.split(",")
                    .filter { it.isNotBlank() }.distinct()
                val existingIds = ids.filter {
                    db.recordDao().getById(it) != null
                }
                db.withTransaction {
                    deleteRecordRows(existingIds)
                    db.emiDao().updateInstallment(
                        installment.copy(
                            status = "UPCOMING",
                            paidAt = null,
                            recordIds = "",
                            updatedAt = now,
                            rev = installment.rev + 1
                        )
                    )
                    if (plan.status == "CLOSED") {
                        db.emiDao().updatePlan(
                            plan.copy(
                                status = "ACTIVE",
                                closedAt = null,
                                updatedAt = now,
                                rev = plan.rev + 1
                            )
                        )
                    }
                }
                RecordDeleteResult(deletedRecordIds = existingIds)
            }
            record.id == plan.conversionRecordId -> {
                if (installments.any { it.status == "PAID" }) {
                    return RecordDeleteResult(
                        block = RecordDeleteBlock.EMI_CONVERSION_PAID
                    )
                }
                // No installment paid yet: deleting the conversion
                // record unlinks and deletes the plan and puts the
                // amount back into the card due (unlinkEmiPlan).
                val ids = listOfNotNull(
                    plan.conversionRecordId, plan.feeRecordId
                )
                val existingIds = ids.filter {
                    db.recordDao().getById(it) != null
                }
                db.withTransaction {
                    deleteRecordRows(existingIds)
                    plan.sourceRecordId?.let {
                        db.recordDao().setEmiPlanId(it, null, now)
                    }
                    db.emiDao().deleteInstallments(plan.id)
                    db.emiDao().deletePlan(plan.id)
                }
                RecordDeleteResult(deletedRecordIds = existingIds)
            }
            record.id == plan.feeRecordId -> {
                db.withTransaction {
                    db.emiDao().updatePlan(
                        plan.copy(
                            feeRecordId = null,
                            updatedAt = now,
                            rev = plan.rev + 1
                        )
                    )
                    deleteRecordRows(listOf(record.id))
                }
                RecordDeleteResult(deletedRecordIds = listOf(record.id))
            }
            plan.status == "SETTLED_EARLY" -> {
                // Early-settlement component records are not stored
                // on an installment; they are the plan's EMI
                // records linked nowhere else. Deleting one deletes
                // the whole settlement and reopens the plan.
                val linkedIds = installments.flatMap { entry ->
                    entry.recordIds.split(",").filter { it.isNotBlank() }
                }.toSet()
                val components = db.recordDao()
                    .getBySourceRefId("EMI", plan.id)
                    .filter {
                        it.id != plan.conversionRecordId &&
                            it.id != plan.feeRecordId &&
                            it.id !in linkedIds
                    }
                if (components.none { it.id == record.id }) {
                    return deleteOrphanManagedRecord(record)
                }
                val ids = components.map { it.id }
                db.withTransaction {
                    deleteRecordRows(ids)
                    installments
                        .filter { it.status == "CANCELLED" }
                        .forEach { entry ->
                            db.emiDao().updateInstallment(
                                entry.copy(
                                    status = "UPCOMING",
                                    updatedAt = now,
                                    rev = entry.rev + 1
                                )
                            )
                        }
                    db.emiDao().updatePlan(
                        plan.copy(
                            status = "ACTIVE",
                            closedAt = null,
                            updatedAt = now,
                            rev = plan.rev + 1
                        )
                    )
                }
                RecordDeleteResult(deletedRecordIds = ids)
            }
            else -> deleteOrphanManagedRecord(record)
        }
    }

    /**
     * Moves a plain record to Trash. Returns the trash entry id
     * for Undo, or null when the record is managed/blocked (use
     * [deleteRecordDetailed] for those; [force] delegates to it
     * and returns its trash id, null for permanent deletes).
     * Kept for callers whose undo contract is Trash-based.
     */
    suspend fun deleteRecordToTrash(
        id: String,
        force: Boolean = false
    ): String? {
        if (force) return deleteRecordDetailed(id).trashId
        val bundle = getRecordBundle(id) ?: return null
        if (recordDeleteKind(
                bundle.record.source, bundle.record.emiPlanId
            ) != RecordDeleteKind.PLAIN_TRASH
        ) {
            return null
        }
        return deletePlainRecordToTrash(bundle).trashId
    }

    suspend fun restoreTrash(deletedId: String): Boolean {
        val deleted = db.deletedRecordDao().getById(deletedId) ?: return false
        val snapshot = runCatching {
            json.decodeFromString<RecordSnapshot>(deleted.snapshotJson)
        }.getOrNull() ?: return false
        // Wallet may have been deleted since; refuse restore then.
        if (db.walletDao().getById(snapshot.walletId) == null) return false
        if (snapshot.toWalletId != null &&
            db.walletDao().getById(snapshot.toWalletId) == null
        ) {
            return false
        }
        val now = System.currentTimeMillis()
        val record = RecordEntity(
            id = snapshot.id,
            type = snapshot.type,
            walletId = snapshot.walletId,
            amountMinor = snapshot.amountMinor,
            currency = snapshot.currency,
            categoryId = snapshot.categoryId,
            subCategoryId = snapshot.subCategoryId,
            dateTime = snapshot.dateTime,
            note = snapshot.note,
            transferGroupId = if (snapshot.type == "TRANSFER") {
                UUID.randomUUID().toString()
            } else {
                null
            },
            transferFeeMinor = snapshot.transferFeeMinor,
            fxRate = snapshot.fxRate,
            exchangeBaseMinor = snapshot.receivedAmountMinor,
            toWalletId = snapshot.toWalletId,
            receivedAmountMinor = snapshot.receivedAmountMinor,
            receivedCurrency = snapshot.receivedCurrency,
            source = snapshot.source,
            sourceRefId = snapshot.sourceRefId,
            flowDirection = snapshot.flowDirection,
            contactId = snapshot.contactId,
            placeId = snapshot.placeId,
            receiptId = snapshot.receiptId,
            importBatchId = snapshot.importBatchId,
            isPending = snapshot.isPending,
            isRecurringInstance = snapshot.isRecurringInstance,
            profileId = snapshot.profileId,
            createdAt = snapshot.createdAt,
            updatedAt = now,
            rev = 1
        )
        db.withTransaction {
            db.recordDao().insert(record)
            if (snapshot.splits.isNotEmpty()) {
                db.recordSplitDao().insertAll(
                    snapshot.splits.map {
                        RecordSplitEntity(
                            id = UUID.randomUUID().toString(),
                            recordId = record.id,
                            categoryId = it.categoryId,
                            amountMinor = it.amountMinor,
                            note = it.note,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                )
            }
            val existingLabels = db.labelDao().observeAll().first()
                .map { it.id }.toSet()
            val validLabels = snapshot.labelIds.filter {
                it in existingLabels
            }
            if (validLabels.isNotEmpty()) {
                db.recordLabelDao().insertAll(
                    validLabels.map {
                        RecordLabelEntity(record.id, it, now)
                    }
                )
            }
            restorePlainRecordLinks(snapshot, record, now)
            db.deletedRecordDao().deleteById(deletedId)
        }
        return true
    }

    /**
     * Re-applies the plain-record links cleared on delete, only
     * where the linked row still exists and is not linked to a
     * different record now.
     */
    private suspend fun restorePlainRecordLinks(
        snapshot: RecordSnapshot,
        record: RecordEntity,
        now: Long
    ) {
        for (log in snapshot.consumableLogs) {
            db.lifeDao().insertConsumableLog(
                com.hisabnest.app.data.local.ConsumableLogEntity(
                    id = log.id,
                    itemId = log.itemId,
                    quantityMilli = log.quantityMilli,
                    unitPriceMinor = log.unitPriceMinor,
                    totalMinor = log.totalMinor,
                    currency = log.currency,
                    dateTime = log.dateTime,
                    walletId = log.walletId,
                    categoryId = log.categoryId,
                    recordId = record.id,
                    batched = log.batched,
                    createdAt = log.createdAt,
                    updatedAt = now
                )
            )
        }
        for (itemId in snapshot.shoppingItemIds) {
            db.lifeDao().shoppingItem(itemId)?.let { item ->
                if (item.convertedRecordId == null) {
                    db.lifeDao().updateShoppingItem(
                        item.copy(
                            convertedRecordId = record.id,
                            updatedAt = now,
                            rev = item.rev + 1
                        )
                    )
                }
            }
        }
        for (expenseId in snapshot.groupExpenseIds) {
            db.automationDao().groupExpense(expenseId)?.let { expense ->
                if (expense.recordId == null) {
                    db.automationDao().updateGroupExpense(
                        expense.copy(
                            recordId = record.id,
                            updatedAt = now,
                            rev = expense.rev + 1
                        )
                    )
                }
            }
        }
        for (settlementId in snapshot.groupSettlementIds) {
            db.automationDao().groupSettlement(settlementId)
                ?.let { settlement ->
                    if (settlement.recordId == null) {
                        db.automationDao().updateGroupSettlement(
                            settlement.copy(
                                recordId = record.id,
                                updatedAt = now,
                                rev = settlement.rev + 1
                            )
                        )
                    }
                }
        }
        for (rowId in snapshot.reconciliationIds) {
            db.automationDao().reconciliation(rowId)?.let { row ->
                if (row.adjustmentRecordId == null) {
                    db.automationDao().updateReconciliation(
                        row.copy(
                            adjustmentRecordId = record.id,
                            updatedAt = now,
                            rev = row.rev + 1
                        )
                    )
                }
            }
        }
        for (rowId in snapshot.pendingRecordIds) {
            db.automationDao().pendingRecord(rowId)?.let { row ->
                if (row.recordId == null) {
                    db.automationDao().updatePendingRecord(
                        row.copy(
                            recordId = record.id,
                            updatedAt = now,
                            rev = row.rev + 1
                        )
                    )
                }
            }
        }
        for (warrantyId in snapshot.warrantyIds) {
            db.lifeDao().warranty(warrantyId)?.let { warranty ->
                if (warranty.recordId == null) {
                    db.lifeDao().updateWarranty(
                        warranty.copy(
                            recordId = record.id,
                            updatedAt = now,
                            rev = warranty.rev + 1
                        )
                    )
                }
            }
        }
        for (receiptId in snapshot.receiptLinkIds) {
            db.lifeDao().receipt(receiptId)?.let { receipt ->
                if (receipt.recordId == null) {
                    db.lifeDao().updateReceipt(
                        receipt.copy(
                            recordId = record.id,
                            updatedAt = now,
                            rev = receipt.rev + 1
                        )
                    )
                }
            }
        }
        snapshot.invoiceId?.let { invoiceId ->
            db.lifeDao().invoice(invoiceId)?.let { invoice ->
                val noNewerPayment = invoice.paidRecordId == null
                db.lifeDao().updateInvoice(
                    invoice.copy(
                        paidMinor = invoice.paidMinor + record.amountMinor,
                        status = if (snapshot.invoiceWasPaid &&
                            noNewerPayment
                        ) {
                            "PAID"
                        } else {
                            invoice.status
                        },
                        paidRecordId = if (noNewerPayment) {
                            record.id
                        } else {
                            invoice.paidRecordId
                        },
                        updatedAt = now,
                        rev = invoice.rev + 1
                    )
                )
            }
        }
    }

    suspend fun permanentDeleteTrash(deletedId: String) {
        db.deletedRecordDao().deleteById(deletedId)
    }

    suspend fun searchHistory(
        search: String,
        type: String?,
        fromMillis: Long,
        toMillis: Long,
        walletId: String?,
        categoryId: String?,
        minMinor: Long?,
        maxMinor: Long?,
        limit: Int,
        offset: Int,
        contactId: String? = null,
        labelId: String? = null
    ): List<RecordListRow> {
        // History is active-profile only. The DAO has no profile
        // filter, so page through it, dropping other profiles'
        // rows, until the requested window is filled.
        val profileId = currentProfileId()
        val pageSize = maxOf(limit + offset, 50)
        val matched = mutableListOf<RecordListRow>()
        var daoOffset = 0
        while (matched.size < offset + limit) {
            val page = db.recordDao().searchPage(
                search = search.trim(),
                type = type,
                fromMillis = fromMillis,
                toMillis = toMillis,
                walletId = walletId,
                categoryId = categoryId,
                minMinor = minMinor,
                maxMinor = maxMinor,
                limit = pageSize,
                offset = daoOffset,
                contactId = contactId,
                labelId = labelId
            )
            if (page.isEmpty()) break
            matched += page.filter { it.record.profileId == profileId }
            daoOffset += page.size
            if (page.size < pageSize) break
        }
        return matched.drop(offset).take(limit)
    }

    suspend fun reorderWallets(orderedIds: List<String>) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                db.walletDao().getById(id)?.let { wallet ->
                    db.walletDao().update(
                        wallet.copy(sortOrder = index, updatedAt = now)
                    )
                }
            }
        }
    }

    suspend fun setOpeningBalance(wallet: WalletEntity, openingMinor: Long) {
        db.walletDao().update(
            wallet.copy(
                openingBalanceMinor = openingMinor,
                updatedAt = System.currentTimeMillis(),
                rev = wallet.rev + 1
            )
        )
    }

    suspend fun deleteRecordsToTrash(ids: List<String>): List<String> =
        ids.mapNotNull { deleteRecordToTrash(it) }

    suspend fun changeRecordsCategory(ids: List<String>, categoryId: String) {
        val category = db.categoryDao().getById(categoryId) ?: return
        val now = System.currentTimeMillis()
        db.withTransaction {
            for (id in ids) {
                val record = db.recordDao().getById(id) ?: continue
                if (record.type != category.type) continue
                if (record.emiPlanId != null) continue
                db.recordDao().update(
                    record.copy(
                        categoryId = category.id,
                        subCategoryId = null,
                        updatedAt = now,
                        rev = record.rev + 1
                    )
                )
                // A bulk category change replaces any split allocation.
                db.recordSplitDao().deleteForRecord(id)
            }
        }
    }

    suspend fun addLabelToRecords(ids: List<String>, labelId: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            for (id in ids) {
                if (db.recordDao().getById(id) != null) {
                    db.recordLabelDao().insertAll(
                        listOf(RecordLabelEntity(id, labelId, now))
                    )
                }
            }
        }
    }

    // ---- Templates ----

    suspend fun saveTemplate(template: RecordTemplateEntity): RecordTemplateEntity {
        val now = System.currentTimeMillis()
        val toSave = if (template.id.isBlank()) {
            template.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            template.copy(updatedAt = now, rev = template.rev + 1)
        }
        db.recordTemplateDao().insert(toSave)
        return toSave
    }

    suspend fun getTemplate(id: String): RecordTemplateEntity? =
        db.recordTemplateDao().getById(id)

    suspend fun deleteTemplate(id: String) {
        db.recordTemplateDao().deleteById(id)
    }

    // ---- Budgets ----

    /**
     * Save a budget. One overall and one per-category budget per period:
     * saving the same scope/category for the same period replaces the old
     * limit instead of creating a duplicate.
     */
    suspend fun saveBudget(budget: BudgetEntity): BudgetEntity {
        require(budget.limitMinor > 0) { "Budget limit must be greater than zero" }
        val now = System.currentTimeMillis()
        val existing = budgets.first().firstOrNull { other ->
            other.id != budget.id &&
                other.periodStart == budget.periodStart &&
                other.scope == budget.scope &&
                other.categoryId == budget.categoryId &&
                other.currency == budget.currency
        }
        val toSave = when {
            existing != null -> budget.copy(
                id = existing.id,
                profileId = existing.profileId,
                createdAt = existing.createdAt,
                updatedAt = now,
                rev = existing.rev + 1
            )
            budget.id.isBlank() -> budget.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
            else -> budget.copy(updatedAt = now, rev = budget.rev + 1)
        }
        db.budgetDao().insert(toSave)
        return toSave
    }

    suspend fun getBudget(id: String): BudgetEntity? = db.budgetDao().getById(id)

    suspend fun deleteBudget(id: String) {
        db.budgetDao().deleteById(id)
    }

    suspend fun setBudgetClosed(id: String, closed: Boolean) {
        val budget = db.budgetDao().getById(id) ?: return
        db.budgetDao().update(
            budget.copy(closed = closed, updatedAt = System.currentTimeMillis(), rev = budget.rev + 1)
        )
    }

    /** Copy every budget of one period into another ("create from last cycle"). */
    suspend fun copyBudgets(
        fromPeriodStart: Long,
        toPeriodStart: Long,
        toPeriodEnd: Long
    ): Int {
        val now = System.currentTimeMillis()
        val allBudgets = budgets.first()
        val source = allBudgets.filter { it.periodStart == fromPeriodStart }
        var copied = 0
        db.withTransaction {
            for (budget in source) {
                val already = allBudgets.any { other ->
                    other.periodStart == toPeriodStart &&
                        other.scope == budget.scope &&
                        other.categoryId == budget.categoryId &&
                        other.currency == budget.currency
                }
                if (!already) {
                    db.budgetDao().insert(
                        budget.copy(
                            id = UUID.randomUUID().toString(),
                            closed = false,
                            periodStart = toPeriodStart,
                            periodEnd = toPeriodEnd,
                            createdAt = now,
                            updatedAt = now,
                            rev = 1
                        )
                    )
                    copied++
                }
            }
        }
        return copied
    }


    // ---- Notifications (M4, kit 5.19) ----

    /**
     * Writes an item to the in-app Notification Center and, when a
     * channel is given and permission allows, posts it to the phone.
     * Returns false when the dedupe key already exists.
     */
    suspend fun addNotification(
        type: String,
        title: String,
        body: String,
        deepLink: String,
        dedupeKey: String? = null,
        channelId: String? = null
    ): Boolean {
        if (dedupeKey != null && db.notificationDao().countByDedupeKey(dedupeKey) > 0) {
            return false
        }
        val now = System.currentTimeMillis()
        db.notificationDao().insert(
            AppNotificationEntity(
                id = UUID.randomUUID().toString(),
                type = type,
                title = title,
                body = body,
                deepLink = deepLink,
                dedupeKey = dedupeKey,
                read = false,
                createdAt = now,
                updatedAt = now
            )
        )
        if (channelId != null) {
            Notifier.post(
                context = context,
                channelId = channelId,
                notificationId = (dedupeKey ?: title).hashCode(),
                title = title,
                body = body,
                deepLink = deepLink
            )
        }
        return true
    }

    suspend fun markNotificationRead(id: String) {
        db.notificationDao().markRead(id, System.currentTimeMillis())
    }

    suspend fun markAllNotificationsRead() {
        db.notificationDao().markAllRead(System.currentTimeMillis())
    }

    suspend fun clearNotifications() {
        db.notificationDao().clearAll()
    }

    suspend fun reminderSnapshot(): ReminderSnapshot = ReminderSnapshot(
        // Reminders fire for every profile, not just the active one.
        bills = allBills.first(),
        occurrences = db.billDao().observeOccurrences().first(),
        dpsPlans = allDpsPlans.first(),
        dpsInstallments = db.dpsDao().unpaidInstallments(),
        planned = allPlannedPayments.first(),
        loans = allLoans.first(),
        loanPayments = db.loanPaymentDao().observeAll().first(),
        emiPlans = allEmiPlans.first(),
        emiInstallments = db.emiDao().unpaidInstallments(),
        cardProfiles = allCardProfiles.first(),
        wallets = allWallets.first(),
        warranties = db.lifeDao().observeWarranties().first()
    )

    suspend fun rescheduleReminders() {
        runCatching {
            ReminderScheduler.scheduleAll(
                context, this, settingsStore.settings.first()
            )
        }
    }

    suspend fun isOccurrenceStillDue(occurrenceId: String): Boolean {
        val occurrence = db.billDao().getOccurrence(occurrenceId) ?: return false
        if (occurrence.status != "UPCOMING") return false
        val snoozed = occurrence.snoozedUntil
        return snoozed == null || snoozed <= System.currentTimeMillis() + 60_000L
    }

    /**
     * A warranty alarm is valid only while the warranty still
     * exists, reminders are on, and the alarm's dedupe key matches
     * the current expiry — so editing/deleting a warranty silently
     * retires its old alarms.
     */
    suspend fun isWarrantyReminderValid(
        warrantyId: String,
        dedupeKey: String?
    ): Boolean {
        val warranty = db.lifeDao().warranty(warrantyId) ?: return false
        if (warranty.deletedAt != null || !warranty.reminderEnabled) {
            return false
        }
        val expiry = com.hisabnest.app.domain.WarrantyMath.expiryDate(
            warranty.purchaseDate, warranty.warrantyMonths
        )
        val offsets = com.hisabnest.app.domain.WarrantyMath
            .parseReminderOffsets(
                settingsStore.settings.first().warrantyReminderOffsets
            )
        val expected = offsets.map { offset ->
            "warranty_${warranty.id}_${expiry}_$offset"
        }.toSet()
        return dedupeKey in expected
    }

    suspend fun isInstallmentStillUnpaid(installmentId: String): Boolean {
        val plans = allDpsPlans.first()
        for (plan in plans) {
            val item = db.dpsDao().getInstallments(plan.id)
                .firstOrNull { it.id == installmentId }
            if (item != null) return item.paidAt == null && plan.status == "ACTIVE"
        }
        return false
    }

    /**
     * Budget alert notifications (kit 5.6/5.19): fires once per budget
     * per cycle at the alert percent and once on overspend, honoring
     * the per-budget notify toggles stored in M3.
     */
    suspend fun checkBudgetAlerts() {
        val settings = settingsStore.settings.first()
        if (!settings.budgetAlertsEnabled) return
        val now = System.currentTimeMillis()
        val cycle = MonthlyCycle.cycleContaining(now, settings.cycleStartDay)
        val currentBudgets = allBudgets.first().filter {
            it.periodStart == cycle.startMillis && !it.closed
        }
        if (currentBudgets.isEmpty()) return
        val everyCategory = allCategories.first()
        val parentOf = everyCategory.associate { it.id to it.parentId }
        for (budget in currentBudgets) {
            val records = db.recordDao().observeInRange(
                budget.currency, budget.periodStart, budget.periodEnd
            ).first().filter { it.profileId == budget.profileId }
            val recordIds = records.map { it.id }.toSet()
            val splits = db.recordSplitDao().observeInRange(
                budget.currency, budget.periodStart, budget.periodEnd
            ).first().filter { it.recordId in recordIds }
            val splitsByRecord = splits.groupBy { it.recordId }
            val entries = records
                .filter { it.type == "EXPENSE" }
                .map { record ->
                    ExpenseEntry(
                        amountMinor = record.amountMinor,
                        categoryId = record.categoryId,
                        subCategoryId = record.subCategoryId,
                        splits = splitsByRecord[record.id].orEmpty()
                            .map { it.categoryId to it.amountMinor }
                    )
                }
            val used = BudgetUsage.usedMinor(entries, budget.categoryId, parentOf)
            val percent = BudgetMath.percentUsed(used, budget.limitMinor)
            val name = budget.categoryId
                ?.let { id -> everyCategory.firstOrNull { it.id == id }?.name }
                ?: context.getString(R.string.overall_budget)
            when {
                percent > 100.0 && budget.overspendNotify -> addNotification(
                    type = "BUDGET",
                    title = context.getString(R.string.budget_alert_title),
                    body = context.getString(
                        R.string.budget_alert_over_body,
                        name,
                        Money(
                            BudgetMath.overspentByMinor(used, budget.limitMinor),
                            budget.currency
                        ).display()
                    ),
                    deepLink = "budgets",
                    dedupeKey = "budget_over_${budget.id}_${budget.periodStart}",
                    channelId = Notifier.CHANNEL_BUDGET
                )
                percent >= budget.alertAtPercent && budget.notifyBeforeLimit ->
                    addNotification(
                        type = "BUDGET",
                        title = context.getString(R.string.budget_alert_title),
                        body = context.getString(
                            R.string.budget_alert_near_body,
                            name,
                            percent.toInt()
                        ),
                        deepLink = "budgets",
                        dedupeKey = "budget_near_${budget.id}_${budget.periodStart}",
                        channelId = Notifier.CHANNEL_BUDGET
                    )
            }
        }
    }

    // ---- Goals and Vault (M4, kit 5.7) ----

    fun goalTransactions(goalId: String): Flow<List<GoalTxEntity>> =
        db.goalTxDao().observeForGoal(goalId)

    suspend fun saveGoal(goal: GoalEntity): GoalEntity {
        require(goal.targetMinor > 0) { "Goal target must be greater than zero" }
        val now = System.currentTimeMillis()
        val toSave = if (goal.id.isBlank()) {
            goal.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                sortOrder = goals.first().size,
                createdAt = now,
                updatedAt = now
            )
        } else {
            goal.copy(updatedAt = now, rev = goal.rev + 1)
        }
        db.goalDao().insert(toSave)
        return toSave
    }

    private suspend fun walletBalanceMinor(walletId: String): Long =
        allWallets.first().firstOrNull { it.wallet.id == walletId }
            ?.balanceMinor ?: 0L

    /**
     * Money movement for goals/vault/DPS: a TRANSFER record with no
     * destination wallet and a flow direction, so wallet balances move
     * but income/expense/budgets/stats never count it.
     */
    private suspend fun insertFlowRecord(
        walletId: String,
        amountMinor: Long,
        currency: String,
        direction: String, // IN, OUT
        source: String,
        sourceRefId: String,
        note: String,
        dateTime: Long
    ): String {
        val now = System.currentTimeMillis()
        val record = RecordEntity(
            id = UUID.randomUUID().toString(),
            profileId = db.walletDao().getById(walletId)?.profileId
                ?: currentProfileId(),
            type = "TRANSFER",
            walletId = walletId,
            amountMinor = amountMinor,
            currency = currency,
            dateTime = dateTime,
            note = note,
            source = source,
            sourceRefId = sourceRefId,
            flowDirection = direction,
            createdAt = now,
            updatedAt = now
        )
        db.recordDao().insert(record)
        return record.id
    }

    suspend fun addGoalFunds(
        goalId: String,
        walletId: String,
        amountMinor: Long,
        note: String = ""
    ) {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val goal = requireNotNull(db.goalDao().getById(goalId)) { "Goal not found" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) {
            "Wallet not found"
        }
        require(wallet.currency == goal.currency) {
            "Wallet currency must match the goal currency"
        }
        require(walletBalanceMinor(walletId) >= amountMinor) {
            "Insufficient wallet balance"
        }
        val savedBefore = db.goalDao().savedMinor(goalId)
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordId = insertFlowRecord(
                walletId = walletId,
                amountMinor = amountMinor,
                currency = goal.currency,
                direction = "OUT",
                source = "GOAL",
                sourceRefId = goalId,
                note = note.ifBlank { "Goal: ${goal.name}" },
                dateTime = now
            )
            db.goalTxDao().insert(
                GoalTxEntity(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    walletId = walletId,
                    amountMinor = amountMinor,
                    direction = "DEPOSIT",
                    note = note,
                    dateTime = now,
                    recordId = recordId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        val savedAfter = savedBefore + amountMinor
        if (savedAfter >= goal.targetMinor && goal.achievedAt == null) {
            db.goalDao().update(
                goal.copy(achievedAt = now, updatedAt = now, rev = goal.rev + 1)
            )
        }
        notifyGoalMilestone(goal, savedBefore, savedAfter)
    }

    suspend fun withdrawGoalFunds(
        goalId: String,
        walletId: String,
        amountMinor: Long,
        note: String = ""
    ) {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val goal = requireNotNull(db.goalDao().getById(goalId)) { "Goal not found" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) {
            "Wallet not found"
        }
        require(wallet.currency == goal.currency) {
            "Wallet currency must match the goal currency"
        }
        require(db.goalDao().savedMinor(goalId) >= amountMinor) {
            "Insufficient goal balance"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordId = insertFlowRecord(
                walletId = walletId,
                amountMinor = amountMinor,
                currency = goal.currency,
                direction = "IN",
                source = "GOAL",
                sourceRefId = goalId,
                note = note.ifBlank { "Goal: ${goal.name}" },
                dateTime = now
            )
            db.goalTxDao().insert(
                GoalTxEntity(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    walletId = walletId,
                    amountMinor = amountMinor,
                    direction = "WITHDRAW",
                    note = note,
                    dateTime = now,
                    recordId = recordId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        val savedAfter = db.goalDao().savedMinor(goalId)
        if (savedAfter < goal.targetMinor && goal.achievedAt != null) {
            db.goalDao().update(
                goal.copy(achievedAt = null, updatedAt = now, rev = goal.rev + 1)
            )
        }
    }

    /** Split one amount across goals by remaining need (kit 5.7). */
    suspend fun distributeSavings(
        walletId: String,
        totalMinor: Long,
        goalIds: List<String>
    ) {
        require(totalMinor > 0 && goalIds.isNotEmpty()) { "Nothing to distribute" }
        require(walletBalanceMinor(walletId) >= totalMinor) {
            "Insufficient wallet balance"
        }
        val allGoals = goals.first().filter { it.goal.id in goalIds }
        val ordered = goalIds.mapNotNull { id ->
            allGoals.firstOrNull { it.goal.id == id }
        }
        val parts = GoalMath.distribute(
            totalMinor,
            ordered.map { GoalMath.remainingMinor(it.savedMinor, it.goal.targetMinor) }
        )
        ordered.zip(parts).forEach { (goalWithSaved, part) ->
            if (part > 0) {
                addGoalFunds(goalWithSaved.goal.id, walletId, part)
            }
        }
    }

    suspend fun deleteGoal(goalId: String, mode: GoalDeleteMode) {
        val goal = db.goalDao().getById(goalId) ?: return
        val txs = db.goalTxDao().getForGoal(goalId)
        val saved = db.goalDao().savedMinor(goalId)
        val now = System.currentTimeMillis()
        when (mode) {
            GoalDeleteMode.RETURN_TO_WALLET -> {
                if (saved > 0) {
                    val walletId = txs.lastOrNull { it.direction == "DEPOSIT" }
                        ?.walletId ?: txs.firstOrNull()?.walletId
                    if (walletId != null && db.walletDao().getById(walletId) != null) {
                        insertFlowRecord(
                            walletId = walletId,
                            amountMinor = saved,
                            currency = goal.currency,
                            direction = "IN",
                            source = "GOAL",
                            sourceRefId = goalId,
                            note = "Goal closed: ${goal.name}",
                            dateTime = now
                        )
                    }
                }
            }
            GoalDeleteMode.KEEP_AS_EXPENSE -> {
                // Convert the movement records into real expense/income so
                // budgets and stats count them; wallet balances do not move.
                db.withTransaction {
                    for (tx in txs) {
                        val recordId = tx.recordId ?: continue
                        val record = db.recordDao().getById(recordId) ?: continue
                        db.recordDao().update(
                            record.copy(
                                type = if (tx.direction == "DEPOSIT") {
                                    "EXPENSE"
                                } else {
                                    "INCOME"
                                },
                                categoryId = categoryIfExists(
                                    if (tx.direction == "DEPOSIT") {
                                        "cat_exp_other"
                                    } else {
                                        "cat_inc_other"
                                    },
                                    record.profileId
                                ),
                                flowDirection = null,
                                source = "MANUAL",
                                sourceRefId = null,
                                updatedAt = now,
                                rev = record.rev + 1
                            )
                        )
                    }
                }
            }
        }
        db.withTransaction {
            db.goalTxDao().deleteForGoal(goalId)
            db.goalDao().deleteById(goalId)
        }
    }

    private suspend fun notifyGoalMilestone(
        goal: GoalEntity,
        savedBefore: Long,
        savedAfter: Long
    ) {
        val settings = settingsStore.settings.first()
        if (!settings.goalMilestoneEnabled) return
        val before = GoalMath.milestone(savedBefore, goal.targetMinor)
        val after = GoalMath.milestone(savedAfter, goal.targetMinor)
        if (after <= before || after == 0) return
        addNotification(
            type = "GOAL",
            title = context.getString(R.string.goal_milestone_title),
            body = if (after >= 100) {
                context.getString(R.string.goal_achieved_body, goal.name)
            } else {
                context.getString(R.string.goal_milestone_body, goal.name, after)
            },
            deepLink = "goals",
            dedupeKey = "goal_${goal.id}_milestone_$after",
            channelId = Notifier.CHANNEL_GOAL
        )
    }

    suspend fun vaultBalanceMinor(currency: String): Long =
        // Active profile only (vaultEntries is wallet-scoped);
        // the DAO sum would mix every profile's vault together.
        vaultEntries.first()
            .filter { it.currency == currency }
            .sumOf {
                if (it.direction == "DEPOSIT") it.amountMinor
                else -it.amountMinor
            }

    suspend fun addVaultFunds(walletId: String, amountMinor: Long, note: String = "") {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) {
            "Wallet not found"
        }
        require(walletBalanceMinor(walletId) >= amountMinor) {
            "Insufficient wallet balance"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordId = insertFlowRecord(
                walletId = walletId,
                amountMinor = amountMinor,
                currency = wallet.currency,
                direction = "OUT",
                source = "VAULT",
                sourceRefId = "vault",
                note = note.ifBlank { "Savings Vault" },
                dateTime = now
            )
            db.vaultDao().insert(
                VaultEntryEntity(
                    id = UUID.randomUUID().toString(),
                    walletId = walletId,
                    amountMinor = amountMinor,
                    currency = wallet.currency,
                    direction = "DEPOSIT",
                    note = note,
                    dateTime = now,
                    recordId = recordId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun withdrawVaultFunds(
        walletId: String,
        amountMinor: Long,
        note: String = ""
    ) {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) {
            "Wallet not found"
        }
        require(db.vaultDao().balanceMinor(wallet.currency) >= amountMinor) {
            "Insufficient vault balance"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordId = insertFlowRecord(
                walletId = walletId,
                amountMinor = amountMinor,
                currency = wallet.currency,
                direction = "IN",
                source = "VAULT",
                sourceRefId = "vault",
                note = note.ifBlank { "Savings Vault" },
                dateTime = now
            )
            db.vaultDao().insert(
                VaultEntryEntity(
                    id = UUID.randomUUID().toString(),
                    walletId = walletId,
                    amountMinor = amountMinor,
                    currency = wallet.currency,
                    direction = "WITHDRAW",
                    note = note,
                    dateTime = now,
                    recordId = recordId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    // ---- DPS (M4, kit 5.8) ----

    fun dpsInstallments(planId: String): Flow<List<DpsInstallmentEntity>> =
        db.dpsDao().observeInstallments(planId)

    suspend fun createDpsPlan(plan: DpsPlanEntity, payFirstNow: Boolean): DpsPlanEntity {
        require(plan.installmentMinor > 0 && plan.months > 0) {
            "Installment and months must be greater than zero"
        }
        val now = System.currentTimeMillis()
        val toSave = plan.copy(
            id = if (plan.id.isBlank()) UUID.randomUUID().toString() else plan.id,
            profileId = currentProfileId(),
            createdAt = now,
            updatedAt = now
        )
        db.withTransaction {
            db.dpsDao().insertPlan(toSave)
            db.dpsDao().insertInstallments(
                (0 until toSave.months).map { index ->
                    DpsInstallmentEntity(
                        id = UUID.randomUUID().toString(),
                        planId = toSave.id,
                        dueDate = DpsMath.installmentDue(
                            toSave.startDate, toSave.installmentDay, index
                        ),
                        amountMinor = toSave.installmentMinor,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            )
        }
        if (payFirstNow) {
            val first = db.dpsDao().getInstallments(toSave.id).firstOrNull()
            if (first != null) {
                runCatching { markDpsInstallmentPaid(first.id) }
            }
        }
        rescheduleReminders()
        return toSave
    }

    suspend fun markDpsInstallmentPaid(installmentId: String) {
        val plans = allDpsPlans.first()
        var target: DpsInstallmentEntity? = null
        var plan: DpsPlanEntity? = null
        for (candidate in plans) {
            val item = db.dpsDao().getInstallments(candidate.id)
                .firstOrNull { it.id == installmentId }
            if (item != null) {
                target = item
                plan = candidate
                break
            }
        }
        val installment = requireNotNull(target) { "Installment not found" }
        val dpsPlan = requireNotNull(plan) { "DPS plan not found" }
        require(installment.paidAt == null) { "Installment already paid" }
        require(walletBalanceMinor(dpsPlan.walletId) >= installment.amountMinor) {
            "Insufficient wallet balance"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordId = insertFlowRecord(
                walletId = dpsPlan.walletId,
                amountMinor = installment.amountMinor,
                currency = dpsPlan.currency,
                direction = "OUT",
                source = "DPS",
                sourceRefId = dpsPlan.id,
                note = "DPS: ${dpsPlan.institution}",
                dateTime = now
            )
            db.dpsDao().updateInstallment(
                installment.copy(
                    paidAt = now,
                    recordId = recordId,
                    updatedAt = now,
                    rev = installment.rev + 1
                )
            )
        }
        rescheduleReminders()
    }

    suspend fun unmarkDpsInstallmentPaid(installmentId: String) {
        val plans = allDpsPlans.first()
        for (plan in plans) {
            val item = db.dpsDao().getInstallments(plan.id)
                .firstOrNull { it.id == installmentId } ?: continue
            val now = System.currentTimeMillis()
            db.withTransaction {
                item.recordId?.let { db.recordDao().deleteById(it) }
                db.dpsDao().updateInstallment(
                    item.copy(
                        paidAt = null,
                        recordId = null,
                        updatedAt = now,
                        rev = item.rev + 1
                    )
                )
            }
            rescheduleReminders()
            return
        }
    }

    /** Close a DPS plan and pay the computed amount back to its wallet. */
    suspend fun closeDpsPlan(planId: String): Long {
        val plan = requireNotNull(db.dpsDao().getPlan(planId)) { "DPS plan not found" }
        require(plan.status == "ACTIVE") { "DPS plan is already closed" }
        val installments = db.dpsDao().getInstallments(planId)
        val paidCount = installments.count { it.paidAt != null }
        val payout = if (paidCount >= plan.months) {
            DpsMath.maturity(
                plan.installmentMinor,
                plan.months,
                plan.annualRatePercentX100,
                plan.compounding
            ).maturityMinor
        } else {
            DpsMath.earlyClosePayout(
                plan.installmentMinor,
                paidCount,
                plan.annualRatePercentX100,
                plan.compounding
            ).maturityMinor
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (payout > 0) {
                insertFlowRecord(
                    walletId = plan.walletId,
                    amountMinor = payout,
                    currency = plan.currency,
                    direction = "IN",
                    source = "DPS",
                    sourceRefId = plan.id,
                    note = "DPS payout: ${plan.institution}",
                    dateTime = now
                )
            }
            db.dpsDao().updatePlan(
                plan.copy(
                    status = if (paidCount >= plan.months) "MATURED" else "CLOSED_EARLY",
                    closedAt = now,
                    payoutMinor = payout,
                    updatedAt = now,
                    rev = plan.rev + 1
                )
            )
        }
        rescheduleReminders()
        return payout
    }

    suspend fun deleteDpsPlan(planId: String) {
        db.withTransaction {
            db.dpsDao().deleteInstallments(planId)
            db.dpsDao().deletePlan(planId)
        }
        rescheduleReminders()
    }

    // ---- Bills / Regulars (M4, kit 5.9) ----

    private fun billFrequency(bill: BillEntity): BillFrequency =
        runCatching { BillFrequency.valueOf(bill.frequency) }
            .getOrDefault(BillFrequency.MONTHLY)

    /** Generate missing occurrences up to ~13 months ahead for active bills. */
    suspend fun ensureBillOccurrences() {
        val now = System.currentTimeMillis()
        val horizon = now + 400L * 24 * 60 * 60 * 1000
        for (bill in allBills.first()) {
            if (!bill.active) continue
            val existing = db.billDao().getOccurrences(bill.id)
            val existingDates = existing.map { it.dueDate }.toSet()
            val dates = BillSchedule.occurrencesBetween(
                bill.firstDueDate,
                billFrequency(bill),
                bill.customIntervalDays,
                bill.firstDueDate,
                horizon
            ).filter { it !in existingDates }
            if (dates.isNotEmpty()) {
                db.billDao().insertOccurrences(
                    dates.map { due ->
                        BillOccurrenceEntity(
                            id = UUID.randomUUID().toString(),
                            billId = bill.id,
                            dueDate = due,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                )
            }
        }
    }

    suspend fun saveBill(bill: BillEntity): BillEntity {
        require(bill.name.isNotBlank()) { "Bill name is required" }
        if (bill.style == "FIXED") {
            require((bill.amountMinor ?: 0L) > 0) {
                "Fixed bill amount must be greater than zero"
            }
        }
        val now = System.currentTimeMillis()
        val toSave = if (bill.id.isBlank()) {
            bill.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now,
                updatedAt = now
            )
        } else {
            bill.copy(updatedAt = now, rev = bill.rev + 1)
        }
        db.withTransaction {
            db.billDao().insertBill(toSave)
            // Future unpaid occurrences follow the new schedule; paid and
            // skipped history is kept.
            db.billDao().deleteUpcomingOccurrences(toSave.id)
        }
        ensureBillOccurrences()
        rescheduleReminders()
        return toSave
    }

    suspend fun deleteBill(billId: String) {
        db.withTransaction {
            db.billDao().deleteOccurrences(billId)
            db.billDao().deleteBill(billId)
        }
        rescheduleReminders()
    }

    suspend fun setBillActive(billId: String, active: Boolean) {
        val bill = db.billDao().getBill(billId) ?: return
        db.billDao().updateBill(
            bill.copy(
                active = active,
                updatedAt = System.currentTimeMillis(),
                rev = bill.rev + 1
            )
        )
        if (active) ensureBillOccurrences()
        rescheduleReminders()
    }

    suspend fun payBillOccurrence(
        occurrenceId: String,
        walletId: String,
        amountMinor: Long
    ) {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val occurrence = requireNotNull(db.billDao().getOccurrence(occurrenceId)) {
            "Bill occurrence not found"
        }
        require(occurrence.status == "UPCOMING") { "Bill is already settled" }
        val bill = requireNotNull(db.billDao().getBill(occurrence.billId)) {
            "Bill not found"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val record = RecordEntity(
                id = UUID.randomUUID().toString(),
                type = "EXPENSE",
                walletId = walletId,
                amountMinor = amountMinor,
                currency = bill.currency,
                categoryId = bill.categoryId,
                dateTime = now,
                note = bill.name,
                profileId = bill.profileId,
                source = "BILL",
                sourceRefId = occurrence.id,
                isRecurringInstance = true,
                createdAt = now,
                updatedAt = now
            )
            db.recordDao().insert(record)
            db.billDao().updateOccurrence(
                occurrence.copy(
                    status = "PAID",
                    paidAt = now,
                    paidAmountMinor = amountMinor,
                    recordId = record.id,
                    snoozedUntil = null,
                    updatedAt = now,
                    rev = occurrence.rev + 1
                )
            )
        }
        ensureBillOccurrences()
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
    }

    suspend fun undoBillPayment(occurrenceId: String) {
        val occurrence = db.billDao().getOccurrence(occurrenceId) ?: return
        val now = System.currentTimeMillis()
        db.withTransaction {
            occurrence.recordId?.let { db.recordDao().deleteById(it) }
            db.billDao().updateOccurrence(
                occurrence.copy(
                    status = "UPCOMING",
                    paidAt = null,
                    paidAmountMinor = null,
                    recordId = null,
                    updatedAt = now,
                    rev = occurrence.rev + 1
                )
            )
        }
        rescheduleReminders()
    }

    suspend fun skipBillOccurrence(occurrenceId: String) {
        val occurrence = db.billDao().getOccurrence(occurrenceId) ?: return
        val now = System.currentTimeMillis()
        db.billDao().updateOccurrence(
            occurrence.copy(
                status = "SKIPPED",
                snoozedUntil = null,
                updatedAt = now,
                rev = occurrence.rev + 1
            )
        )
        ensureBillOccurrences()
        rescheduleReminders()
    }

    suspend fun unskipBillOccurrence(occurrenceId: String) {
        val occurrence = db.billDao().getOccurrence(occurrenceId) ?: return
        val now = System.currentTimeMillis()
        db.billDao().updateOccurrence(
            occurrence.copy(
                status = "UPCOMING",
                updatedAt = now,
                rev = occurrence.rev + 1
            )
        )
        rescheduleReminders()
    }

    /** Snooze the reminder by one day at the bill's reminder time. */
    suspend fun snoozeBillOccurrence(occurrenceId: String) {
        val occurrence = db.billDao().getOccurrence(occurrenceId) ?: return
        val bill = db.billDao().getBill(occurrence.billId)
        val (hour, minute) = com.hisabnest.app.domain.ReminderMath.parseTime(
            bill?.reminderTime ?: "09:00"
        )
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        cal.set(java.util.Calendar.HOUR_OF_DAY, hour)
        cal.set(java.util.Calendar.MINUTE, minute)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val now = System.currentTimeMillis()
        db.billDao().updateOccurrence(
            occurrence.copy(
                snoozedUntil = cal.timeInMillis,
                updatedAt = now,
                rev = occurrence.rev + 1
            )
        )
        rescheduleReminders()
    }

    // ---- Planned payments (M4, kit 5.9) ----

    suspend fun savePlannedPayment(item: PlannedPaymentEntity): PlannedPaymentEntity {
        require(item.amountMinor > 0) { "Amount must be greater than zero" }
        val now = System.currentTimeMillis()
        val toSave = if (item.id.isBlank()) {
            item.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                nextDueDate = item.firstDueDate,
                createdAt = now,
                updatedAt = now
            )
        } else {
            item.copy(updatedAt = now, rev = item.rev + 1)
        }
        db.plannedDao().insert(toSave)
        rescheduleReminders()
        return toSave
    }

    suspend fun deletePlannedPayment(id: String) {
        db.plannedDao().deleteById(id)
        rescheduleReminders()
    }

    suspend fun setPlannedActive(id: String, active: Boolean) {
        val item = db.plannedDao().getById(id) ?: return
        db.plannedDao().update(
            item.copy(
                active = active,
                updatedAt = System.currentTimeMillis(),
                rev = item.rev + 1
            )
        )
        rescheduleReminders()
    }

    private fun plannedFrequency(item: PlannedPaymentEntity): BillFrequency =
        runCatching { BillFrequency.valueOf(item.frequency) }
            .getOrDefault(BillFrequency.MONTHLY)

    private suspend fun createPlannedRecord(item: PlannedPaymentEntity, dateTime: Long) {
        val now = System.currentTimeMillis()
        db.recordDao().insert(
            RecordEntity(
                id = UUID.randomUUID().toString(),
                type = item.type,
                walletId = item.walletId,
                amountMinor = item.amountMinor,
                currency = item.currency,
                categoryId = item.categoryId,
                dateTime = dateTime,
                note = item.note.ifBlank { item.name },
                toWalletId = item.toWalletId,
                receivedAmountMinor = if (item.type == "TRANSFER") {
                    item.amountMinor
                } else {
                    null
                },
                receivedCurrency = if (item.type == "TRANSFER") {
                    item.currency
                } else {
                    null
                },
                source = "MANUAL",
                profileId = item.profileId,
                sourceRefId = item.id,
                isRecurringInstance = true,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun advancePlanned(item: PlannedPaymentEntity): PlannedPaymentEntity {
        val next = BillSchedule.nextDueAfter(
            item.firstDueDate,
            plannedFrequency(item),
            item.customIntervalDays,
            item.nextDueDate
        )
        val updated = item.copy(
            nextDueDate = next,
            lastCreatedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            rev = item.rev + 1
        )
        db.plannedDao().update(updated)
        return updated
    }

    /** Confirm a due ASK_CONFIRM planned payment: creates the record. */
    suspend fun confirmPlannedPayment(id: String) {
        val item = db.plannedDao().getById(id) ?: return
        createPlannedRecord(item, System.currentTimeMillis())
        advancePlanned(item)
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
    }

    suspend fun skipPlannedPayment(id: String) {
        val item = db.plannedDao().getById(id) ?: return
        advancePlanned(item)
        rescheduleReminders()
    }

    /**
     * Creates records for due AUTO_CREATE planned payments (catching up
     * missed ones, capped) and returns due ASK_CONFIRM items so the
     * caller can notify. Safe to call on every app start.
     */
    suspend fun processPlannedDue(): List<PlannedPaymentEntity> =
        plannedMutex.withLock { processPlannedDueLocked() }

    private val plannedMutex = Mutex()

    private suspend fun processPlannedDueLocked(): List<PlannedPaymentEntity> {
        val now = System.currentTimeMillis()
        val askDue = mutableListOf<PlannedPaymentEntity>()
        for (item in allPlannedPayments.first()) {
            if (!item.active || item.nextDueDate > now) continue
            if (item.mode == "AUTO_CREATE") {
                var current = item
                var guard = 0
                while (current.nextDueDate <= now && guard < 24) {
                    createPlannedRecord(current, current.nextDueDate)
                    current = advancePlanned(current)
                    guard++
                }
            } else {
                askDue.add(item)
            }
        }
        if (askDue.isNotEmpty()) {
            // In-app items so the user sees them even without permission.
            for (item in askDue) {
                addNotification(
                    type = "PLANNED",
                    title = context.getString(R.string.planned_due_title),
                    body = context.getString(
                        R.string.planned_due_body,
                        item.name,
                        Money(item.amountMinor, item.currency).display()
                    ),
                    deepLink = "regulars",
                    dedupeKey = "planned_ask_${item.id}_${item.nextDueDate}",
                    channelId = Notifier.CHANNEL_BILL
                )
            }
        }
        return askDue
    }


    // ---- Loans, EMI, credit cards (M5, kit 3.7/3.8/5.10) ----

    /**
     * Resolves a hard-coded default category id (cat_exp_debt, ...)
     * to the copy owned by [profileId] when one exists, so managed
     * records never point at another profile's category.
     */
    private suspend fun categoryIfExists(
        id: String?,
        profileId: String = currentProfileId()
    ): String? {
        if (id == null) return null
        val prefixed = profileId + ":" + id
        if (db.categoryDao().getById(prefixed) != null) return prefixed
        return id.takeIf { db.categoryDao().getById(it) != null }
    }

    /** Managed record for loan/EMI/card money movement. */
    private suspend fun insertManagedRecord(
        type: String,
        walletId: String,
        amountMinor: Long,
        currency: String,
        categoryId: String?,
        subCategoryId: String?,
        source: String,
        sourceRefId: String,
        note: String,
        flowDirection: String? = null,
        toWalletId: String? = null,
        dateTime: Long = System.currentTimeMillis()
    ): String {
        val now = System.currentTimeMillis()
        val recordProfileId = db.walletDao().getById(walletId)?.profileId
            ?: currentProfileId()
        val record = RecordEntity(
            id = UUID.randomUUID().toString(),
            profileId = recordProfileId,
            type = type,
            walletId = walletId,
            amountMinor = amountMinor,
            currency = currency,
            categoryId = categoryIfExists(categoryId, recordProfileId),
            subCategoryId = categoryIfExists(subCategoryId, recordProfileId),
            dateTime = dateTime,
            note = note,
            toWalletId = toWalletId,
            receivedAmountMinor = if (toWalletId != null) amountMinor else null,
            receivedCurrency = if (toWalletId != null) currency else null,
            source = source,
            sourceRefId = sourceRefId,
            flowDirection = flowDirection,
            createdAt = now,
            updatedAt = now
        )
        db.recordDao().insert(record)
        return record.id
    }

    suspend fun ensureContact(name: String): ContactEntity? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        db.contactDao().findByName(trimmed)
            ?.takeIf { it.profileId == currentProfileId() }
            ?.let { return it }
        val now = System.currentTimeMillis()
        val contact = ContactEntity(
            id = UUID.randomUUID().toString(),
            profileId = currentProfileId(),
            name = trimmed,
            createdAt = now,
            updatedAt = now
        )
        db.contactDao().insert(contact)
        return contact
    }

    fun loanPaymentsFor(loanId: String): Flow<List<LoanPaymentEntity>> =
        db.loanPaymentDao().observeForLoan(loanId)

    suspend fun getLoan(id: String): LoanEntity? = db.loanDao().getById(id)

    /**
     * Create a loan. Wallet-affecting loans move the principal as a
     * transfer-like flow record (never income/expense); an upfront
     * processing fee is an expense for TAKEN and income for GIVEN.
     * Ledger-only loans create no record at all (kit 3.7).
     */
    suspend fun createLoan(loan: LoanEntity): LoanEntity {
        require(loan.principalMinor > 0) { "Principal must be greater than zero" }
        require(loan.counterpartyName.isNotBlank()) { "Name is required" }
        if (loan.affectsWallet) {
            require(!loan.walletId.isNullOrBlank()) { "Wallet is required" }
        }
        val now = System.currentTimeMillis()
        val contact = ensureContact(loan.counterpartyName)
        val toSave = loan.copy(
            id = if (loan.id.isBlank()) UUID.randomUUID().toString() else loan.id,
            profileId = currentProfileId(),
            contactId = loan.contactId ?: contact?.id,
            createdAt = now,
            updatedAt = now
        )
        var disbursedId: String? = null
        var feeId: String? = null
        db.withTransaction {
            db.loanDao().insert(toSave)
            if (toSave.affectsWallet && toSave.walletId != null) {
                disbursedId = insertFlowRecord(
                    walletId = toSave.walletId,
                    amountMinor = toSave.principalMinor,
                    currency = toSave.currency,
                    direction = if (toSave.direction == "GIVEN") "OUT" else "IN",
                    source = "LOAN",
                    sourceRefId = toSave.id,
                    note = "Loan: ${toSave.counterpartyName}",
                    dateTime = toSave.startDate
                )
                if (toSave.processingFeeMinor > 0 && !toSave.feeInFirstBill) {
                    feeId = if (toSave.direction == "TAKEN") {
                        insertManagedRecord(
                            type = "EXPENSE",
                            walletId = toSave.walletId,
                            amountMinor = toSave.processingFeeMinor,
                            currency = toSave.currency,
                            categoryId = "cat_exp_debt",
                            subCategoryId = "cat_exp_debt_fees",
                            source = "LOAN",
                            sourceRefId = toSave.id,
                            note = "Loan fee: ${toSave.counterpartyName}",
                            dateTime = toSave.startDate
                        )
                    } else {
                        insertManagedRecord(
                            type = "INCOME",
                            walletId = toSave.walletId,
                            amountMinor = toSave.processingFeeMinor,
                            currency = toSave.currency,
                            categoryId = "cat_inc_other",
                            subCategoryId = null,
                            source = "LOAN",
                            sourceRefId = toSave.id,
                            note = "Loan fee: ${toSave.counterpartyName}",
                            dateTime = toSave.startDate
                        )
                    }
                }
            }
        }
        val saved = toSave.copy(disbursedRecordId = disbursedId, feeRecordId = feeId)
        if (disbursedId != null || feeId != null) db.loanDao().update(saved)
        rescheduleReminders()
        return saved
    }

    /** Edit descriptive fields; principal/interest terms stay locked. */
    suspend fun updateLoanDetails(loan: LoanEntity): LoanEntity {
        val existing = requireNotNull(db.loanDao().getById(loan.id)) {
            "Loan not found"
        }
        val contact = ensureContact(loan.counterpartyName)
        val updated = existing.copy(
            counterpartyName = loan.counterpartyName.trim(),
            contactId = contact?.id ?: existing.contactId,
            counterpartyType = loan.counterpartyType,
            bankOrMfsName = loan.bankOrMfsName,
            note = loan.note,
            earlySettleFeePercentX100 = loan.earlySettleFeePercentX100,
            rebateUnearnedFlatInterest = loan.rebateUnearnedFlatInterest,
            updatedAt = System.currentTimeMillis(),
            rev = existing.rev + 1
        )
        db.loanDao().update(updated)
        return updated
    }

    private suspend fun insertLoanPaymentRecords(
        loan: LoanEntity,
        walletId: String,
        principalMinor: Long,
        interestMinor: Long,
        feeMinor: Long,
        dateTime: Long
    ): List<String> {
        val ids = mutableListOf<String>()
        val given = loan.direction == "GIVEN"
        if (principalMinor > 0) {
            ids += insertFlowRecord(
                walletId = walletId,
                amountMinor = principalMinor,
                currency = loan.currency,
                direction = if (given) "IN" else "OUT",
                source = "LOAN",
                sourceRefId = loan.id,
                note = "Loan payment: ${loan.counterpartyName}",
                dateTime = dateTime
            )
        }
        if (interestMinor > 0) {
            ids += insertManagedRecord(
                type = if (given) "INCOME" else "EXPENSE",
                walletId = walletId,
                amountMinor = interestMinor,
                currency = loan.currency,
                categoryId = if (given) "cat_inc_interest" else "cat_exp_debt",
                subCategoryId = if (given) null else "cat_exp_debt_interest",
                source = "LOAN",
                sourceRefId = loan.id,
                note = "Loan interest: ${loan.counterpartyName}",
                dateTime = dateTime
            )
        }
        if (feeMinor > 0) {
            ids += insertManagedRecord(
                type = if (given) "INCOME" else "EXPENSE",
                walletId = walletId,
                amountMinor = feeMinor,
                currency = loan.currency,
                categoryId = if (given) "cat_inc_other" else "cat_exp_debt",
                subCategoryId = if (given) null else "cat_exp_debt_fees",
                source = "LOAN",
                sourceRefId = loan.id,
                note = "Loan fee: ${loan.counterpartyName}",
                dateTime = dateTime
            )
        }
        return ids
    }

    /**
     * Add a loan payment. Default allocation is interest, then
     * principal, then fee (kit 3.7); [override] parts must add up to
     * the amount. Overpayment beyond the remaining balance is blocked.
     */
    suspend fun addLoanPayment(
        loanId: String,
        amountMinor: Long,
        walletId: String?,
        note: String = "",
        override: LoanMath.Allocation? = null,
        dateTime: Long = System.currentTimeMillis()
    ) {
        val loan = requireNotNull(db.loanDao().getById(loanId)) { "Loan not found" }
        require(loan.status == "ACTIVE") { "Loan is already closed" }
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val summary = loanSummary(loan, db.loanPaymentDao().getForLoan(loanId))
        val allocation = override ?: LoanMath.allocate(
            amountMinor = amountMinor,
            principalRemainingMinor = summary.outstandingPrincipalMinor,
            interestDueMinor = summary.interestDueMinor,
            feeDueMinor = summary.feeDueMinor,
            interestRemainingMinor = summary.interestRemainingMinor
        ) ?: throw IllegalArgumentException("Payment exceeds remaining balance")
        require(allocation.totalMinor == amountMinor) {
            "Allocation must add up to the payment amount"
        }
        require(allocation.principalMinor <= summary.outstandingPrincipalMinor) {
            "Payment exceeds remaining balance"
        }
        require(allocation.interestMinor <= summary.interestRemainingMinor) {
            "Payment exceeds remaining balance"
        }
        require(allocation.feeMinor <= summary.feeDueMinor) {
            "Payment exceeds remaining balance"
        }
        val payWalletId = walletId ?: loan.walletId
        if (loan.affectsWallet) {
            require(!payWalletId.isNullOrBlank()) { "Wallet is required" }
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordIds = if (loan.affectsWallet && payWalletId != null) {
                insertLoanPaymentRecords(
                    loan, payWalletId,
                    allocation.principalMinor,
                    allocation.interestMinor,
                    allocation.feeMinor,
                    dateTime
                )
            } else {
                emptyList()
            }
            db.loanPaymentDao().insert(
                LoanPaymentEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = loan.id,
                    kind = "PAYMENT",
                    dateTime = dateTime,
                    amountMinor = amountMinor,
                    principalPartMinor = allocation.principalMinor,
                    interestPartMinor = allocation.interestMinor,
                    feePartMinor = allocation.feeMinor,
                    walletId = payWalletId,
                    recordIds = recordIds.joinToString(","),
                    note = note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            val after = loanSummary(loan, db.loanPaymentDao().getForLoan(loan.id))
            if (after.outstandingPrincipalMinor == 0L &&
                after.interestRemainingMinor == 0L && after.feeDueMinor == 0L
            ) {
                db.loanDao().update(
                    loan.copy(status = "PAID", updatedAt = now, rev = loan.rev + 1)
                )
            }
        }
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
    }

    /** Lend or borrow more on the same loan. */
    suspend fun addMoreLoan(
        loanId: String,
        amountMinor: Long,
        walletId: String?,
        note: String = ""
    ) {
        val loan = requireNotNull(db.loanDao().getById(loanId)) { "Loan not found" }
        require(loan.status == "ACTIVE") { "Loan is already closed" }
        require(amountMinor > 0) { "Amount must be greater than zero" }
        val payWalletId = walletId ?: loan.walletId
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordIds = if (loan.affectsWallet && payWalletId != null) {
                listOf(
                    insertFlowRecord(
                        walletId = payWalletId,
                        amountMinor = amountMinor,
                        currency = loan.currency,
                        direction = if (loan.direction == "GIVEN") "OUT" else "IN",
                        source = "LOAN",
                        sourceRefId = loan.id,
                        note = "Loan add more: ${loan.counterpartyName}",
                        dateTime = now
                    )
                )
            } else {
                emptyList()
            }
            db.loanPaymentDao().insert(
                LoanPaymentEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = loan.id,
                    kind = "ADD_MORE",
                    dateTime = now,
                    amountMinor = amountMinor,
                    walletId = payWalletId,
                    recordIds = recordIds.joinToString(","),
                    note = note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        rescheduleReminders()
    }

    /** Early settlement quote for a loan (kit 3.7), without applying it. */
    suspend fun loanSettlementQuote(
        loanId: String,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement {
        val loan = requireNotNull(db.loanDao().getById(loanId)) { "Loan not found" }
        val summary = loanSummary(loan, db.loanPaymentDao().getForLoan(loanId))
        val now = System.currentTimeMillis()
        var lastInstallment = loan.startDate
        if (summary.schedule != null) {
            for (index in summary.schedule.installments.indices) {
                val due = LoanMath.installmentDue(loan.startDate, index)
                if (due <= now) lastInstallment = due
            }
        }
        return LoanMath.earlySettlement(
            remainingPrincipalMinor = summary.outstandingPrincipalMinor,
            annualRatePercentX100 = loan.annualRatePercentX100,
            interestType = LoanMath.interestTypeOf(loan.interestType),
            daysSinceLastInstallment = LoanMath.daysBetween(lastInstallment, now),
            remainingScheduledInterestMinor = summary.interestRemainingMinor,
            rebateUnearnedFlatInterest = loan.rebateUnearnedFlatInterest,
            feeFixedMinor = feeFixedMinor,
            feePercentX100 = feePercentX100,
            dueInterestMinor = summary.interestDueMinor,
            dueFeeMinor = summary.feeDueMinor
        )
    }

    suspend fun settleLoanEarly(
        loanId: String,
        walletId: String?,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement {
        val loan = requireNotNull(db.loanDao().getById(loanId)) { "Loan not found" }
        require(loan.status == "ACTIVE") { "Loan is already closed" }
        val quote = loanSettlementQuote(loanId, feeFixedMinor, feePercentX100)
        val payWalletId = walletId ?: loan.walletId
        if (loan.affectsWallet) {
            require(!payWalletId.isNullOrBlank()) { "Wallet is required" }
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordIds = if (loan.affectsWallet && payWalletId != null) {
                insertLoanPaymentRecords(
                    loan, payWalletId,
                    quote.principalMinor, quote.interestMinor, quote.feeMinor, now
                )
            } else {
                emptyList()
            }
            db.loanPaymentDao().insert(
                LoanPaymentEntity(
                    id = UUID.randomUUID().toString(),
                    loanId = loan.id,
                    kind = "SETTLEMENT",
                    dateTime = now,
                    amountMinor = quote.totalMinor,
                    principalPartMinor = quote.principalMinor,
                    interestPartMinor = quote.interestMinor,
                    feePartMinor = quote.feeMinor,
                    walletId = payWalletId,
                    recordIds = recordIds.joinToString(","),
                    note = "Early settlement",
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.loanDao().update(
                loan.copy(status = "SETTLED", updatedAt = now, rev = loan.rev + 1)
            )
        }
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
        return quote
    }

    /** Delete a loan and every record it created, restoring balances. */
    suspend fun deleteLoan(loanId: String) {
        val loan = db.loanDao().getById(loanId) ?: return
        val payments = db.loanPaymentDao().getForLoan(loanId)
        db.withTransaction {
            val recordIds = mutableListOf<String>()
            loan.disbursedRecordId?.let { recordIds += it }
            loan.feeRecordId?.let { recordIds += it }
            payments.forEach { payment ->
                recordIds += payment.recordIds.split(",").filter { it.isNotBlank() }
            }
            recordIds.distinct().forEach { db.recordDao().deleteById(it) }
            db.loanPaymentDao().deleteForLoan(loanId)
            db.loanDao().deleteById(loanId)
        }
        rescheduleReminders()
    }

    fun emiInstallmentsFor(planId: String): Flow<List<EmiInstallmentEntity>> =
        db.emiDao().observeInstallmentsForPlan(planId)

    suspend fun getEmiPlan(id: String): EmiPlanEntity? = db.emiDao().getPlan(id)

    /**
     * Create an EMI plan (manual or card-expense conversion). Converting
     * a card expense moves the principal out of the card due with a flow
     * record and locks the original expense while linked (kit 3.8); the
     * installments then repay principal plus interest.
     */
    suspend fun createEmiPlan(plan: EmiPlanEntity): EmiPlanEntity {
        require(plan.totalAmountMinor > 0) { "Amount must be greater than zero" }
        require(plan.tenureMonths > 0) { "Tenure must be greater than zero" }
        val now = System.currentTimeMillis()
        val type = LoanMath.interestTypeOf(plan.interestType)
            .takeIf { it != InterestType.NONE } ?: InterestType.REDUCING
        val schedule = LoanMath.schedule(
            principalMinor = plan.totalAmountMinor,
            annualRatePercentX100 = plan.annualRatePercentX100,
            months = plan.tenureMonths,
            interestType = type,
            processingFeeMinor = plan.processingFeeMinor,
            feeInFirstBill = plan.feeInFirstBill
        )
        val sourceRecord = plan.sourceRecordId?.let { db.recordDao().getById(it) }
        if (plan.sourceRecordId != null) {
            require(sourceRecord != null) { "Record not found" }
            require(sourceRecord.emiPlanId == null) {
                "This record is already linked to an EMI plan"
            }
            require(sourceRecord.type == "EXPENSE") {
                "Only an expense can be converted to EMI"
            }
        }
        val toSave = plan.copy(
            id = if (plan.id.isBlank()) UUID.randomUUID().toString() else plan.id,
            profileId = sourceRecord?.profileId ?: currentProfileId(),
            interestType = type.name,
            monthlyEmiMinor = schedule.monthlyEmiMinor,
            createdAt = now,
            updatedAt = now
        )
        var conversionId: String? = null
        var feeId: String? = null
        db.withTransaction {
            db.emiDao().insertPlan(toSave)
            db.emiDao().insertInstallments(
                schedule.installments.mapIndexed { index, installment ->
                    EmiInstallmentEntity(
                        id = UUID.randomUUID().toString(),
                        planId = toSave.id,
                        no = installment.no,
                        dueDate = LoanMath.installmentDue(toSave.startDate, index),
                        principalMinor = installment.principalMinor,
                        interestMinor = installment.interestMinor,
                        feeMinor = installment.feeMinor,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            )
            if (sourceRecord != null) {
                conversionId = insertFlowRecord(
                    walletId = sourceRecord.walletId,
                    amountMinor = toSave.totalAmountMinor,
                    currency = toSave.currency,
                    direction = "IN",
                    source = "EMI",
                    sourceRefId = toSave.id,
                    note = "EMI conversion: ${toSave.planName}",
                    dateTime = now
                )
                db.recordDao().setEmiPlanId(sourceRecord.id, toSave.id, now)
            }
            if (toSave.processingFeeMinor > 0 && !toSave.feeInFirstBill) {
                val feeWalletId = toSave.cardWalletId ?: toSave.walletId
                if (feeWalletId != null) {
                    feeId = insertManagedRecord(
                        type = "EXPENSE",
                        walletId = feeWalletId,
                        amountMinor = toSave.processingFeeMinor,
                        currency = toSave.currency,
                        categoryId = "cat_exp_debt",
                        subCategoryId = "cat_exp_debt_fees",
                        source = "EMI",
                        sourceRefId = toSave.id,
                        note = "EMI fee: ${toSave.planName}",
                        dateTime = now
                    )
                }
            }
        }
        val saved = toSave.copy(conversionRecordId = conversionId, feeRecordId = feeId)
        if (conversionId != null || feeId != null) db.emiDao().updatePlan(saved)
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
        return saved
    }

    private suspend fun insertEmiPaymentRecords(
        plan: EmiPlanEntity,
        walletId: String,
        principalMinor: Long,
        interestMinor: Long,
        feeMinor: Long,
        dateTime: Long
    ): List<String> {
        val ids = mutableListOf<String>()
        if (principalMinor > 0) {
            ids += insertFlowRecord(
                walletId = walletId,
                amountMinor = principalMinor,
                currency = plan.currency,
                direction = "OUT",
                source = "EMI",
                sourceRefId = plan.id,
                note = "EMI: ${plan.planName}",
                dateTime = dateTime
            )
        }
        if (interestMinor > 0) {
            ids += insertManagedRecord(
                type = "EXPENSE",
                walletId = walletId,
                amountMinor = interestMinor,
                currency = plan.currency,
                categoryId = "cat_exp_debt",
                subCategoryId = "cat_exp_debt_interest",
                source = "EMI",
                sourceRefId = plan.id,
                note = "EMI interest: ${plan.planName}",
                dateTime = dateTime
            )
        }
        if (feeMinor > 0) {
            ids += insertManagedRecord(
                type = "EXPENSE",
                walletId = walletId,
                amountMinor = feeMinor,
                currency = plan.currency,
                categoryId = "cat_exp_debt",
                subCategoryId = "cat_exp_debt_fees",
                source = "EMI",
                sourceRefId = plan.id,
                note = "EMI fee: ${plan.planName}",
                dateTime = dateTime
            )
        }
        return ids
    }

    suspend fun payEmiInstallment(installmentId: String, walletId: String) {
        val installment = requireNotNull(db.emiDao().getInstallment(installmentId)) {
            "Installment not found"
        }
        require(installment.status == "UPCOMING") { "Installment already settled" }
        val plan = requireNotNull(db.emiDao().getPlan(installment.planId)) {
            "EMI plan not found"
        }
        require(plan.status == "ACTIVE") { "EMI plan is closed" }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val recordIds = insertEmiPaymentRecords(
                plan, walletId,
                installment.principalMinor,
                installment.interestMinor,
                installment.feeMinor,
                now
            )
            db.emiDao().updateInstallment(
                installment.copy(
                    status = "PAID",
                    paidAt = now,
                    recordIds = recordIds.joinToString(","),
                    updatedAt = now,
                    rev = installment.rev + 1
                )
            )
            val remaining = db.emiDao().getInstallments(plan.id)
                .count { it.status == "UPCOMING" }
            if (remaining == 0) {
                db.emiDao().updatePlan(
                    plan.copy(
                        status = "CLOSED",
                        closedAt = now,
                        updatedAt = now,
                        rev = plan.rev + 1
                    )
                )
            }
        }
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
    }

    suspend fun undoEmiInstallment(installmentId: String) {
        val installment = db.emiDao().getInstallment(installmentId) ?: return
        if (installment.status != "PAID") return
        val plan = db.emiDao().getPlan(installment.planId)
        val now = System.currentTimeMillis()
        db.withTransaction {
            installment.recordIds.split(",").filter { it.isNotBlank() }
                .forEach { db.recordDao().deleteById(it) }
            db.emiDao().updateInstallment(
                installment.copy(
                    status = "UPCOMING",
                    paidAt = null,
                    recordIds = "",
                    updatedAt = now,
                    rev = installment.rev + 1
                )
            )
            if (plan != null && plan.status == "CLOSED") {
                db.emiDao().updatePlan(
                    plan.copy(
                        status = "ACTIVE",
                        closedAt = null,
                        updatedAt = now,
                        rev = plan.rev + 1
                    )
                )
            }
        }
        rescheduleReminders()
    }

    suspend fun emiSettlementQuote(
        planId: String,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement {
        val plan = requireNotNull(db.emiDao().getPlan(planId)) { "EMI plan not found" }
        val installments = db.emiDao().getInstallments(planId)
        val summary = emiSummary(plan, installments)
        val now = System.currentTimeMillis()
        val lastDue = installments
            .filter { it.dueDate <= now }
            .maxByOrNull { it.dueDate }?.dueDate ?: plan.startDate
        val remainingInterest = installments
            .filter { it.status == "UPCOMING" }
            .sumOf { it.interestMinor }
        return LoanMath.earlySettlement(
            remainingPrincipalMinor = summary.remainingPrincipalMinor,
            annualRatePercentX100 = plan.annualRatePercentX100,
            interestType = LoanMath.interestTypeOf(plan.interestType),
            daysSinceLastInstallment = LoanMath.daysBetween(lastDue, now),
            remainingScheduledInterestMinor = remainingInterest,
            rebateUnearnedFlatInterest = plan.interestType == "REDUCING",
            feeFixedMinor = feeFixedMinor,
            feePercentX100 = feePercentX100,
            dueInterestMinor = installments
                .filter { it.status == "UPCOMING" && it.dueDate <= now }
                .sumOf { it.interestMinor },
            dueFeeMinor = installments
                .filter { it.status == "UPCOMING" }
                .sumOf { it.feeMinor }
        )
    }

    suspend fun settleEmiEarly(
        planId: String,
        walletId: String,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement {
        val plan = requireNotNull(db.emiDao().getPlan(planId)) { "EMI plan not found" }
        require(plan.status == "ACTIVE") { "EMI plan is closed" }
        val quote = emiSettlementQuote(planId, feeFixedMinor, feePercentX100)
        val now = System.currentTimeMillis()
        db.withTransaction {
            insertEmiPaymentRecords(
                plan, walletId,
                quote.principalMinor, quote.interestMinor, quote.feeMinor, now
            )
            db.emiDao().getInstallments(planId)
                .filter { it.status == "UPCOMING" }
                .forEach { installment ->
                    db.emiDao().updateInstallment(
                        installment.copy(
                            status = "CANCELLED",
                            updatedAt = now,
                            rev = installment.rev + 1
                        )
                    )
                }
            db.emiDao().updatePlan(
                plan.copy(
                    status = "SETTLED_EARLY",
                    closedAt = now,
                    updatedAt = now,
                    rev = plan.rev + 1
                )
            )
        }
        rescheduleReminders()
        runCatching { checkBudgetAlerts() }
        return quote
    }

    /**
     * Unlink a converted card expense (kit 3.8): only before any
     * installment is paid. Reverses the conversion so the amount is
     * back in the card due and the expense is editable again.
     */
    suspend fun unlinkEmiPlan(planId: String) {
        val plan = requireNotNull(db.emiDao().getPlan(planId)) { "EMI plan not found" }
        val installments = db.emiDao().getInstallments(planId)
        require(installments.none { it.status == "PAID" }) {
            "Installments are already paid. Settle or close the plan instead"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            plan.conversionRecordId?.let { db.recordDao().deleteById(it) }
            plan.feeRecordId?.let { db.recordDao().deleteById(it) }
            plan.sourceRecordId?.let { db.recordDao().setEmiPlanId(it, null, now) }
            db.emiDao().deleteInstallments(planId)
            db.emiDao().deletePlan(planId)
        }
        rescheduleReminders()
    }

    suspend fun deleteEmiPlan(planId: String) {
        val plan = db.emiDao().getPlan(planId) ?: return
        val installments = db.emiDao().getInstallments(planId)
        if (installments.none { it.status == "PAID" }) {
            unlinkEmiPlan(planId)
            return
        }
        require(plan.status != "ACTIVE") {
            "Settle or close the plan before deleting it"
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            plan.sourceRecordId?.let {
                db.recordDao().setEmiPlanId(it, null, now)
            }
            db.emiDao().deleteInstallments(planId)
            db.emiDao().deletePlan(planId)
        }
        rescheduleReminders()
    }

    suspend fun saveCardProfile(profile: CardProfileEntity): CardProfileEntity {
        require(profile.creditLimitMinor > 0) { "Credit limit must be greater than zero" }
        val wallet = requireNotNull(db.walletDao().getById(profile.walletId)) {
            "Wallet not found"
        }
        val now = System.currentTimeMillis()
        val existing = db.cardProfileDao().getByWallet(profile.walletId)
        val toSave = profile.copy(
            id = existing?.id ?: profile.id.ifBlank { UUID.randomUUID().toString() },
            billingDay = profile.billingDay.coerceIn(1, 31),
            dueDay = profile.dueDay.coerceIn(1, 31),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            rev = (existing?.rev ?: 0) + 1
        )
        db.withTransaction {
            db.cardProfileDao().insert(toSave)
            if (wallet.cardProfileId != toSave.id) {
                db.walletDao().update(
                    wallet.copy(
                        cardProfileId = toSave.id,
                        updatedAt = now,
                        rev = wallet.rev + 1
                    )
                )
            }
        }
        rescheduleReminders()
        return toSave
    }

    suspend fun deleteCardProfile(walletId: String) {
        val wallet = db.walletDao().getById(walletId)
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.cardProfileDao().deleteByWallet(walletId)
            if (wallet != null && wallet.cardProfileId != null) {
                db.walletDao().update(
                    wallet.copy(
                        cardProfileId = null,
                        updatedAt = now,
                        rev = wallet.rev + 1
                    )
                )
            }
        }
        rescheduleReminders()
    }

    /** Pay a card bill from another wallet (kit 3.8 transfer-like). */
    suspend fun payCardBill(
        cardWalletId: String,
        fromWalletId: String,
        amountMinor: Long
    ) {
        require(amountMinor > 0) { "Amount must be greater than zero" }
        require(fromWalletId != cardWalletId) { "Choose a different wallet" }
        val cardWallet = requireNotNull(db.walletDao().getById(cardWalletId)) {
            "Card wallet not found"
        }
        insertManagedRecord(
            type = "TRANSFER",
            walletId = fromWalletId,
            amountMinor = amountMinor,
            currency = cardWallet.currency,
            categoryId = null,
            subCategoryId = null,
            source = "CARD",
            sourceRefId = cardWalletId,
            note = "Card payment: ${cardWallet.name}",
            toWalletId = cardWalletId
        )
        rescheduleReminders()
    }

    suspend fun isEmiInstallmentStillUnpaid(installmentId: String): Boolean {
        val installment = db.emiDao().getInstallment(installmentId) ?: return false
        if (installment.status != "UPCOMING") return false
        val plan = db.emiDao().getPlan(installment.planId) ?: return false
        return plan.status == "ACTIVE"
    }

    suspend fun isLoanStillActive(loanId: String): Boolean =
        db.loanDao().getById(loanId)?.status == "ACTIVE"

    suspend fun isCardDueStillOpen(walletId: String): Boolean {
        val profile = db.cardProfileDao().getByWallet(walletId) ?: return false
        val balance = walletBalanceMinor(walletId)
        return balance < 0 || (profile.lastStatementMinor ?: 0L) > 0L
    }


    private companion object {
        const val PERSONAL_PROFILE_ID = "personal"
        const val KEY_CATEGORIES_SEEDED = "categories_seeded_v2"
        const val KEY_CONSUMABLES_SEEDED = "consumables_seeded_v1"
        const val KEY_PAY_TRACK_SEEDED = "pay_track_seeded_v1"
        const val KEY_LOAN_RECEIVED_CATEGORY =
            "loan_received_category_v1"
        const val KEY_CASHBACK_CATEGORY =
            "cashback_category_v1"
        const val TRASH_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}

/** M11: entity to pure engine spec (kit 5.17). */
fun MagicRuleEntity.toRuleSpec(): RuleSpec = RuleSpec(
    id = id,
    name = name,
    enabled = enabled,
    priority = priority,
    createdAt = createdAt,
    conditionType = conditionType,
    conditionCategoryId = conditionCategoryId,
    conditionWalletId = conditionWalletId,
    amountOp = amountOp,
    amountMinMinor = amountMinMinor,
    amountMaxMinor = amountMaxMinor,
    noteContains = noteContains,
    payeeContains = payeeContains,
    actionCategoryId = actionCategoryId,
    actionLabelId = actionLabelId,
    actionNoteAppend = actionNoteAppend,
    actionWalletId = actionWalletId,
    actionGoalId = actionGoalId,
    actionGoalPercentX100 = actionGoalPercentX100
)
