package com.hisabnest.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * M2/M3 entities. Every table carries the kit 3.2 common columns
 * (id, createdAt, updatedAt, deletedAt, syncState, rev) where sensible.
 * Money is always Long minor units + ISO currency code.
 */

/**
 * A profile (Personal, Business, ...) scopes user data: every
 * profile-owned table carries a profileId column (DB v11) and all
 * pre-v11 rows belong to the default 'personal' profile.
 * type: PERSONAL, BUSINESS or OTHER (free-form for future types).
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = "PERSONAL",
    val icon: String = "person",
    val color: String = "#0F6B5B",
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "wallets", indices = [Index(value = ["profileId"])])
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // CASH, BANK, MFS, CARD, SAVINGS, INVESTMENT, OTHER
    val currency: String,
    val icon: String,
    val colorHex: String,
    val openingBalanceMinor: Long,
    val includeInTotal: Boolean = true,
    val hidden: Boolean = false,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val cardProfileId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["type", "parentId", "sortOrder"]), Index(value = ["profileId"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameBn: String? = null,
    val type: String, // EXPENSE, INCOME
    val icon: String,
    val colorHex: String,
    val parentId: String? = null,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(tableName = "labels", indices = [Index(value = ["profileId"])])
data class LabelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "records",
    indices = [
        Index(value = ["walletId", "dateTime"]),
        Index(value = ["categoryId", "dateTime"]),
        Index(value = ["dateTime"]),
        Index(value = ["transferGroupId"]),
        Index(value = ["toWalletId", "dateTime"]),
        Index(value = ["importBatchId"]),
        Index(value = ["profileId"])
    ]
)
data class RecordEntity(
    @PrimaryKey val id: String,
    val type: String, // EXPENSE, INCOME, TRANSFER
    val walletId: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: String? = null,
    val subCategoryId: String? = null,
    val dateTime: Long,
    val note: String = "",
    val contactId: String? = null,
    val placeId: String? = null,
    val receiptId: String? = null,
    val transferGroupId: String? = null,
    val transferFeeMinor: Long? = null,
    val fxRate: String? = null,
    val exchangeBaseMinor: Long? = null,
    // Single-record transfer destination (atomic edit/delete/trash).
    val toWalletId: String? = null,
    val receivedAmountMinor: Long? = null,
    val receivedCurrency: String? = null,
    val source: String = "MANUAL",
    val sourceRefId: String? = null,
    // M4: for TRANSFER records with no destination wallet (goal, vault
    // and DPS money movement): "OUT" leaves the wallet, "IN" returns.
    val flowDirection: String? = null,
    // M5: set when this card expense was converted to an EMI plan; the
    // record is locked while linked (kit 3.8).
    val emiPlanId: String? = null,
    // M6: set for records created by the import wizard (24h undo).
    val importBatchId: String? = null,
    val isPending: Boolean = false,
    val isRecurringInstance: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "record_splits",
    indices = [Index(value = ["recordId"])]
)
data class RecordSplitEntity(
    @PrimaryKey val id: String,
    val recordId: String,
    val categoryId: String,
    val amountMinor: Long,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

@Entity(
    tableName = "record_labels",
    primaryKeys = ["recordId", "labelId"],
    indices = [Index(value = ["labelId"])]
)
data class RecordLabelEntity(
    val recordId: String,
    val labelId: String,
    val createdAt: Long
)

@Entity(tableName = "record_templates", indices = [Index(value = ["profileId"])])
data class RecordTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val walletId: String? = null,
    val toWalletId: String? = null,
    val amountMinor: Long = 0L,
    val currency: String = "BDT",
    val categoryId: String? = null,
    val subCategoryId: String? = null,
    val note: String = "",
    val transferFeeMinor: Long? = null,
    val receivedAmountMinor: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "deleted_records",
    indices = [Index(value = ["deletedAt"])]
)
data class DeletedRecordEntity(
    @PrimaryKey val id: String,
    val originalRecordId: String,
    val snapshotJson: String,
    val title: String,
    val amountMinor: Long,
    val currency: String,
    val type: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long,
    val syncState: Int = 0,
    val rev: Int = 1
)


/** Budget for one cycle period (kit 3.3). Used amount is always derived. */
@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["periodStart", "scope", "categoryId"]),
        Index(value = ["categoryId"]),
        Index(value = ["profileId"])
    ]
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val scope: String, // OVERALL, CATEGORY
    val categoryId: String? = null,
    val limitMinor: Long,
    val currency: String,
    val cycleBased: Boolean = true,
    val alertAtPercent: Int = 80,
    val overspendNotify: Boolean = true,
    val notifyBeforeLimit: Boolean = true,
    val closed: Boolean = false,
    val periodStart: Long,
    val periodEnd: Long, // exclusive
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)


/** Savings goal (kit 3.3/5.7). Saved amount is derived from goal_txs. */
@Entity(tableName = "goals", indices = [Index(value = ["profileId"])])
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val colorHex: String,
    val targetMinor: Long,
    val currency: String,
    val targetDate: Long? = null,
    val achievedAt: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "goal_txs",
    indices = [Index(value = ["goalId", "dateTime"])]
)
data class GoalTxEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val walletId: String,
    val amountMinor: Long,
    val direction: String, // DEPOSIT, WITHDRAW
    val note: String = "",
    val dateTime: Long,
    val recordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** Savings Vault pot entry (kit 3.3/5.7). */
@Entity(
    tableName = "vault_entries",
    indices = [Index(value = ["dateTime"])]
)
data class VaultEntryEntity(
    @PrimaryKey val id: String,
    val walletId: String,
    val amountMinor: Long,
    val currency: String,
    val direction: String, // DEPOSIT, WITHDRAW
    val note: String = "",
    val dateTime: Long,
    val recordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** DPS plan (kit 3.3/3.9/5.8). Rate is annual percent x100. */
@Entity(tableName = "dps_plans", indices = [Index(value = ["profileId"])])
data class DpsPlanEntity(
    @PrimaryKey val id: String,
    val institution: String,
    val walletId: String,
    val installmentMinor: Long,
    val currency: String,
    val months: Int,
    val annualRatePercentX100: Int,
    val startDate: Long,
    val installmentDay: Int,
    val compounding: String = "SIMPLE", // SIMPLE, QUARTERLY
    val status: String = "ACTIVE", // ACTIVE, MATURED, CLOSED_EARLY
    val closedAt: Long? = null,
    val payoutMinor: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "dps_installments",
    indices = [Index(value = ["planId", "dueDate"])]
)
data class DpsInstallmentEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val dueDate: Long,
    val amountMinor: Long,
    val paidAt: Long? = null,
    val recordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** Recurring bill (kit 3.3/5.9). Amount null/0 when variable. */
@Entity(tableName = "bills", indices = [Index(value = ["profileId"])])
data class BillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amountMinor: Long? = null,
    val currency: String,
    val categoryId: String? = null,
    val walletId: String? = null,
    val style: String = "FIXED", // FIXED, VARIABLE
    val frequency: String = "MONTHLY", // WEEKLY, MONTHLY, QUARTERLY, YEARLY, CUSTOM
    val customIntervalDays: Int? = null,
    val firstDueDate: Long,
    val reminderTime: String = "09:00",
    val reminderOffsetsDays: String = "3,1,0",
    val active: Boolean = true,
    val linkedCardId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "bill_occurrences",
    indices = [
        Index(value = ["dueDate", "status"]),
        Index(value = ["billId", "dueDate"])
    ]
)
data class BillOccurrenceEntity(
    @PrimaryKey val id: String,
    val billId: String,
    val dueDate: Long,
    val status: String = "UPCOMING", // UPCOMING, PAID, SKIPPED (DUE/OVERDUE derived)
    val paidAt: Long? = null,
    val paidAmountMinor: Long? = null,
    val recordId: String? = null,
    val snoozedUntil: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** Planned payment / standing order (kit 3.3/5.9). */
@Entity(tableName = "planned_payments", indices = [Index(value = ["profileId"])])
data class PlannedPaymentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String = "EXPENSE", // EXPENSE, INCOME, TRANSFER
    val walletId: String,
    val toWalletId: String? = null,
    val amountMinor: Long,
    val currency: String,
    val categoryId: String? = null,
    val note: String = "",
    val frequency: String = "MONTHLY",
    val customIntervalDays: Int? = null,
    val firstDueDate: Long,
    val nextDueDate: Long,
    val mode: String = "ASK_CONFIRM", // AUTO_CREATE, ASK_CONFIRM
    val active: Boolean = true,
    val lastCreatedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/** In-app notification center item (kit 3.3/5.19). */
@Entity(
    tableName = "app_notifications",
    indices = [Index(value = ["createdAt"]), Index(value = ["dedupeKey"])]
)
data class AppNotificationEntity(
    @PrimaryKey val id: String,
    val type: String, // DAILY, BILL, BUDGET, GOAL, DPS, PLANNED, ANNOUNCEMENT, BACKUP
    val title: String,
    val body: String,
    val deepLink: String = "home",
    val dedupeKey: String? = null,
    val read: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)


/** Minimal contact for loans (kit 3.3); full contacts module is M10. */
@Entity(tableName = "contacts", indices = [Index(value = ["profileId"])])
data class ContactEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String? = null,
    val note: String = "",
    val avatarUri: String? = null,
    // M10 full contacts (kit 5.13): loans, invoices, orders and
    // records link here. SQL defaults match Migration 7 -> 8 exactly.
    val email: String? = null,
    @ColumnInfo(defaultValue = "''") val address: String = "",
    @ColumnInfo(defaultValue = "'PERSON'") val type: String = "PERSON",
    @ColumnInfo(defaultValue = "'#0F6B5B'") val colorHex: String = "#0F6B5B",
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * Credit card profile for a CARD wallet (kit 3.3/3.8). The current due
 * is derived from the wallet balance (negative balance = due); the
 * statement balance is entered by the user or computed from records.
 * Never stores card numbers or secrets.
 */
@Entity(
    tableName = "card_profiles",
    indices = [Index(value = ["walletId"], unique = true)]
)
data class CardProfileEntity(
    @PrimaryKey val id: String,
    val walletId: String,
    val creditLimitMinor: Long,
    val currency: String,
    val billingDay: Int = 1,
    val dueDay: Int = 15,
    val minDuePercentX100: Int = 500,
    val minDueFloorMinor: Long = 0L,
    val feeType: String = "NONE", // NONE, FIXED, PERCENT
    val feeValue: Long = 0L,
    val lastStatementMinor: Long? = null,
    val statementDate: Long? = null,
    val currentDueMinor: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** Loan given or taken (kit 3.3/3.7/5.10). Rate is annual percent x100. */
@Entity(
    tableName = "loans",
    indices = [Index(value = ["direction", "status"]), Index(value = ["contactId"]), Index(value = ["profileId"])]
)
data class LoanEntity(
    @PrimaryKey val id: String,
    val direction: String, // GIVEN, TAKEN
    val counterpartyName: String,
    val contactId: String? = null,
    val counterpartyType: String = "PERSON", // PERSON, SHOP, BANK, MFS
    val bankOrMfsName: String? = null,
    val principalMinor: Long,
    val currency: String,
    val annualRatePercentX100: Int = 0,
    val interestType: String = "NONE", // NONE, FLAT, REDUCING
    val months: Int = 0,
    val processingFeeMinor: Long = 0L,
    val feeInFirstBill: Boolean = false,
    val startDate: Long,
    val walletId: String? = null,
    val affectsWallet: Boolean = true,
    val note: String = "",
    val status: String = "ACTIVE", // ACTIVE, PAID, SETTLED
    val earlySettleFeePercentX100: Int = 0,
    val rebateUnearnedFlatInterest: Boolean = false,
    val linkedEmiId: String? = null,
    val disbursedRecordId: String? = null,
    val feeRecordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/** One loan timeline event: payment, add-more or settlement (kit 3.3). */
@Entity(
    tableName = "loan_payments",
    indices = [Index(value = ["loanId", "dateTime"])]
)
data class LoanPaymentEntity(
    @PrimaryKey val id: String,
    val loanId: String,
    val kind: String = "PAYMENT", // PAYMENT, ADD_MORE, SETTLEMENT
    val dateTime: Long,
    val amountMinor: Long,
    val principalPartMinor: Long = 0L,
    val interestPartMinor: Long = 0L,
    val feePartMinor: Long = 0L,
    val walletId: String? = null,
    val recordIds: String = "",
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** EMI plan from a card expense conversion or created manually (kit 3.3/3.8). */
@Entity(
    tableName = "emi_plans",
    indices = [Index(value = ["status"]), Index(value = ["sourceRecordId"]), Index(value = ["profileId"])]
)
data class EmiPlanEntity(
    @PrimaryKey val id: String,
    val planName: String,
    val cardWalletId: String? = null,
    val walletId: String? = null,
    val totalAmountMinor: Long,
    val currency: String,
    val tenureMonths: Int,
    val annualRatePercentX100: Int = 0,
    val interestType: String = "REDUCING", // FLAT, REDUCING
    val processingFeeMinor: Long = 0L,
    val feeInFirstBill: Boolean = false,
    val monthlyEmiMinor: Long = 0L,
    val sourceRecordId: String? = null,
    val sourceType: String = "MANUAL", // MANUAL, CARD
    val conversionRecordId: String? = null,
    val feeRecordId: String? = null,
    val startDate: Long,
    val status: String = "ACTIVE", // ACTIVE, CLOSED, SETTLED_EARLY
    val earlySettleFeePercentX100: Int = 0,
    val closedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "emi_installments",
    indices = [
        Index(value = ["planId", "dueDate"]),
        Index(value = ["dueDate", "status"])
    ]
)
data class EmiInstallmentEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val no: Int,
    val dueDate: Long,
    val principalMinor: Long,
    val interestMinor: Long,
    val feeMinor: Long = 0L,
    val status: String = "UPCOMING", // UPCOMING, PAID, CANCELLED
    val paidAt: Long? = null,
    val recordIds: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** One import-wizard run (M6); undo deletes its records within 24h. */
@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey val id: String,
    val sourceName: String,
    val recordCount: Int,
    val skippedCount: Int = 0,
    val undoneAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M9 AI chat history (kit 5.16). Stored only on this phone and in the
 * user's own encrypted backup file; deliberately NOT cloud-synced
 * (chat can quote aggregates and the user's own words). The Gemini
 * API key is never stored here or anywhere in the database.
 */
@Entity(
    tableName = "ai_messages",
    indices = [Index(value = ["createdAt"])]
)
data class AiMessageEntity(
    @PrimaryKey val id: String,
    val role: String, // USER, ASSISTANT
    val text: String,
    /** LOCAL = on-device insights, GEMINI = model reply, NONE = user. */
    val source: String = "NONE",
    /** NONE, LIKE, DISLIKE, REPORTED */
    val feedback: String = "NONE",
    val feedbackReason: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** M9 cached AI/local report (kit 3.x InsightSnapshot, 5.16). */
@Entity(
    tableName = "insight_snapshots",
    indices = [Index(value = ["kind", "createdAt"])]
)
data class InsightSnapshotEntity(
    @PrimaryKey val id: String,
    val kind: String, // AI_REPORT, LOCAL_REPORT
    val periodStart: Long,
    val periodEnd: Long,
    /** JSON object of section title -> section text. */
    val json: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

// ---- M10 entities (kit 5.11-5.14) ----

/**
 * M10 consumable quick-log item (kit 4.4/5.12). Quantity limits are
 * milli-units (1000 = 1 cup/piece/litre); price is minor per unit.
 */
@Entity(
    tableName = "consumable_items",
    indices = [Index(value = ["sortOrder"]), Index(value = ["profileId"])]
)
data class ConsumableItemEntity(
    @PrimaryKey val id: String,
    val key: String,
    val name: String,
    val nameBn: String? = null,
    val unit: String = "PCS",
    val unitPriceMinor: Long = 0L,
    val currency: String = "BDT",
    val dailyLimitMilli: Long? = null,
    val monthlyLimitMilli: Long? = null,
    val walletId: String? = null,
    val categoryId: String? = null,
    val shopName: String = "",
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 one consumable log tap; recordId points at the expense record
 * it created (shared by the day's logs when batching is on).
 */
@Entity(
    tableName = "consumable_logs",
    indices = [Index(value = ["itemId", "dateTime"])]
)
data class ConsumableLogEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    val quantityMilli: Long,
    val unitPriceMinor: Long,
    val totalMinor: Long,
    val currency: String = "BDT",
    val dateTime: Long,
    val walletId: String? = null,
    val categoryId: String? = null,
    val recordId: String? = null,
    val batched: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M10 investment account (kit 5.11). Tracking only: cash and
 * holdings never move wallet balances by themselves.
 */
@Entity(tableName = "investment_accounts", indices = [Index(value = ["profileId"])])
data class InvestmentAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val broker: String = "",
    val currency: String = "BDT",
    val cashMinor: Long = 0L,
    val colorHex: String = "#0F6B5B",
    val icon: String = "chart",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 holding. Quantity is micro-units (1_000_000 = 1 share/coin);
 * avg cost and last price are minor units per whole unit.
 */
@Entity(
    tableName = "holdings",
    indices = [Index(value = ["accountId"])]
)
data class HoldingEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val kind: String = "STOCK",
    val symbol: String,
    val name: String = "",
    val exchange: String = "",
    val quantityMicro: Long,
    val avgCostMinor: Long,
    val lastPriceMinor: Long? = null,
    val lastPriceAt: Long? = null,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M10 shopping list (kit 5.13).
 */
@Entity(tableName = "shopping_lists", indices = [Index(value = ["profileId"])])
data class ShoppingListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#0F6B5B",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 shopping item. Quantity milli-units; estimated price is
 * minor units per whole unit.
 */
@Entity(
    tableName = "shopping_items",
    indices = [Index(value = ["listId", "sortOrder"])]
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val name: String,
    val quantityMilli: Long = 1000L,
    val unit: String = "",
    val estPriceMinor: Long = 0L,
    val checked: Boolean = false,
    val convertedRecordId: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M10 invoice (kit 5.13). Totals are derived from invoice_items
 * by InvoiceMath; paidMinor tracks payments received.
 */
@Entity(
    tableName = "invoices",
    indices = [Index(value = ["status", "dueDate"]), Index(value = ["profileId"])]
)
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val number: String,
    val contactId: String? = null,
    val clientName: String = "",
    val currency: String = "BDT",
    val issueDate: Long,
    val dueDate: Long? = null,
    val taxPercentX100: Int = 0,
    val discountMinor: Long = 0L,
    val paidMinor: Long = 0L,
    val status: String = "DRAFT",
    val notes: String = "",
    val walletId: String? = null,
    val paidRecordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 invoice line. Quantity milli-units; rate minor per unit.
 */
@Entity(
    tableName = "invoice_items",
    indices = [Index(value = ["invoiceId"])]
)
data class InvoiceItemEntity(
    @PrimaryKey val id: String,
    val invoiceId: String,
    val description: String,
    val quantityMilli: Long = 1000L,
    val rateMinor: Long = 0L,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M10 simple order tracker (kit 5.13): PENDING CONFIRMED SHIPPED
 * DELIVERED CANCELLED. Tracking only; creates no records.
 */
@Entity(tableName = "orders", indices = [Index(value = ["profileId"])])
data class OrderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val contactId: String? = null,
    val supplierName: String = "",
    val status: String = "PENDING",
    val expectedDate: Long? = null,
    val currency: String = "BDT",
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 order line. Quantity milli-units; rate minor per unit.
 */
@Entity(
    tableName = "order_items",
    indices = [Index(value = ["orderId"])]
)
data class OrderItemEntity(
    @PrimaryKey val id: String,
    val orderId: String,
    val description: String,
    val quantityMilli: Long = 1000L,
    val rateMinor: Long = 0L,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M10 loyalty card (kit 5.13). Number typed by hand; barcode is
 * drawn on-device (Code 128 / EAN-13).
 */
@Entity(tableName = "loyalty_cards", indices = [Index(value = ["profileId"])])
data class LoyaltyCardEntity(
    @PrimaryKey val id: String,
    val storeName: String,
    val cardNumber: String,
    val barcodeFormat: String = "CODE128",
    val colorHex: String = "#0F6B5B",
    val note: String = "",
    val favorite: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 receipt photo (kit 5.14). The image file lives in
 * filesDir/receipts/<fileName>; metadata is in the backup and the
 * image bytes travel inside the backup file as an attachment.
 * Deliberately NOT cloud-synced (files would be missing on the
 * other phone); restore from backup brings both back.
 */
@Entity(
    tableName = "receipts",
    indices = [Index(value = ["recordId"]), Index(value = ["profileId"])]
)
data class ReceiptEntity(
    @PrimaryKey val id: String,
    val recordId: String? = null,
    val fileName: String,
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val merchant: String = "",
    val note: String = "",
    val ocrJson: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M10 place (kit 3.3 Place, without lat/lng: the app requests no
 * location permission, so a place is a named label with address).
 */
@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String = "",
    val note: String = "",
    val icon: String = "home",
    val colorHex: String = "#0F6B5B",
    val favorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)


// ---- M11 entities (kit 5.15, 5.17) ----

/**
 * M11 Pay and Track allowlist row (kit 5.17). Only notifications from
 * enabled packages are ever parsed, and only while the master switch
 * and Android notification access are both on. Device-local: it is in
 * the user's backup but never cloud-synced (installed apps differ
 * per phone).
 */
@Entity(
    tableName = "pay_track_apps",
    indices = [Index(value = ["packageName"], unique = true)]
)
data class PayTrackAppEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appName: String,
    val enabled: Boolean = true,
    /** Silent record creation is opt-in per app, with a threshold. */
    val autoCreate: Boolean = false,
    val autoCreateMaxMinor: Long? = null,
    /** Wallet auto-created/confirmed records go to; null = ask/default. */
    val walletId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * M11 review inbox item (kit 5.17). Stores only the parsed fields
 * plus a short snippet for the review screen; the snippet is cleared
 * when the item is confirmed or dismissed, and the full notification
 * text is never stored. In the user's encrypted backup, never
 * cloud-synced.
 */
@Entity(
    tableName = "pending_records",
    indices = [
        Index(value = ["status", "createdAt"]),
        Index(value = ["dedupeHash"], unique = true)
    ]
)
data class PendingRecordEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val appName: String,
    val type: String, // EXPENSE, INCOME, TRANSFER
    val amountMinor: Long,
    val currency: String = "BDT",
    val merchant: String = "",
    val categoryHint: String = "",
    val walletHint: String = "",
    val walletId: String? = null,
    val categoryId: String? = null,
    val note: String = "",
    val snippet: String = "",
    val dedupeHash: String,
    /** PENDING, CONFIRMED, DISMISSED, AUTO_CREATED */
    val status: String = "PENDING",
    val recordId: String? = null,
    val notificationTime: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** M11 Magic Rule (kit 5.17). See MagicRuleEngine for semantics. */
@Entity(
    tableName = "magic_rules",
    indices = [Index(value = ["priority", "createdAt"]), Index(value = ["profileId"])]
)
data class MagicRuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 100,
    val conditionType: String? = null,
    val conditionCategoryId: String? = null,
    val conditionWalletId: String? = null,
    val amountOp: String = "ANY",
    val amountMinMinor: Long? = null,
    val amountMaxMinor: Long? = null,
    val noteContains: String = "",
    val payeeContains: String = "",
    val actionCategoryId: String? = null,
    val actionLabelId: String? = null,
    val actionNoteAppend: String = "",
    val actionWalletId: String? = null,
    val actionGoalId: String? = null,
    val actionGoalPercentX100: Int? = null,
    val lastAppliedAt: Long? = null,
    val applyCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

/**
 * M11 manual bank-balance reconciliation (kit 5.17 shell). No bank
 * connection exists and no credential is ever stored; this is only
 * the history of balances the user typed in and compared.
 */
@Entity(
    tableName = "bank_reconciliations",
    indices = [Index(value = ["walletId", "createdAt"])]
)
data class BankReconciliationEntity(
    @PrimaryKey val id: String,
    val providerName: String,
    val walletId: String,
    val bankBalanceMinor: Long,
    val appBalanceMinor: Long,
    val diffMinor: Long,
    val currency: String = "BDT",
    val adjustmentRecordId: String? = null,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/** M11 local sharing group (kit 5.15 shell; cloud invite not faked). */
@Entity(tableName = "groups", indices = [Index(value = ["profileId"])])
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val currency: String = "BDT",
    val colorHex: String = "#0F6B5B",
    val note: String = "",
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)

@Entity(
    tableName = "group_members",
    indices = [Index(value = ["groupId"])]
)
data class GroupMemberEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val contactId: String? = null,
    val name: String,
    /** Exactly one member per group is the phone owner. */
    val isSelf: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

@Entity(
    tableName = "group_expenses",
    indices = [Index(value = ["groupId", "dateTime"])]
)
data class GroupExpenseEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val title: String,
    val amountMinor: Long,
    val currency: String = "BDT",
    val paidByMemberId: String,
    /** EQUAL or CUSTOM */
    val splitMode: String = "EQUAL",
    val dateTime: Long,
    val note: String = "",
    /** Optional link to the owner's own expense record. */
    val recordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

@Entity(
    tableName = "group_expense_shares",
    indices = [Index(value = ["expenseId"]), Index(value = ["memberId"])]
)
data class GroupExpenseShareEntity(
    @PrimaryKey val id: String,
    val expenseId: String,
    val memberId: String,
    val amountMinor: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

@Entity(
    tableName = "group_settlements",
    indices = [Index(value = ["groupId", "dateTime"])]
)
data class GroupSettlementEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val fromMemberId: String,
    val toMemberId: String,
    val amountMinor: Long,
    val currency: String = "BDT",
    val dateTime: Long,
    val note: String = "",
    /** Optional link to the owner's own record for this payment. */
    val recordId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1
)

/**
 * Warranty tracker (post-M12 user request): product warranty /
 * guarantee with computed expiry (purchaseDate + warrantyMonths),
 * optional price in minor units, optional linked expense record and
 * an optional warranty-card/receipt photo. The photo file lives in
 * filesDir/receipts/<photoFileName> reusing the receipts storage:
 * image bytes travel inside the encrypted backup as attachments and
 * are excluded from cloud sync (photoFileName is stripped from sync
 * rows; the row itself syncs). Soft delete via deletedAt so sync
 * tombstones work.
 */
@Entity(
    tableName = "warranties",
    indices = [Index(value = ["recordId"]), Index(value = ["purchaseDate"]), Index(value = ["profileId"])]
)
data class WarrantyEntity(
    @PrimaryKey val id: String,
    val productName: String,
    val brandModel: String = "",
    val shopName: String = "",
    val purchaseDate: Long,
    val warrantyMonths: Int = 12,
    val priceMinor: Long? = null,
    val currency: String = "BDT",
    val serialNumber: String = "",
    val note: String = "",
    val photoFileName: String? = null,
    val recordId: String? = null,
    val reminderEnabled: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val syncState: Int = 0,
    val rev: Int = 1,
    @ColumnInfo(defaultValue = "'personal'") val profileId: String = "personal"
)
