package com.hisabnest.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "app_meta")
data class AppMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long
)

@Dao
interface AppMetaDao {
    @Query("SELECT * FROM app_meta WHERE key = :key")
    fun observe(key: String): Flow<AppMetaEntity?>

    @Query("SELECT * FROM app_meta WHERE key = :key")
    suspend fun get(key: String): AppMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppMetaEntity)
}

@Database(
    entities = [
        AppMetaEntity::class,
        ProfileEntity::class,
        WalletEntity::class,
        CategoryEntity::class,
        LabelEntity::class,
        RecordEntity::class,
        RecordSplitEntity::class,
        RecordLabelEntity::class,
        RecordTemplateEntity::class,
        DeletedRecordEntity::class,
        BudgetEntity::class,
        GoalEntity::class,
        GoalTxEntity::class,
        VaultEntryEntity::class,
        DpsPlanEntity::class,
        DpsInstallmentEntity::class,
        BillEntity::class,
        BillOccurrenceEntity::class,
        PlannedPaymentEntity::class,
        AppNotificationEntity::class,
        ContactEntity::class,
        CardProfileEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        EmiPlanEntity::class,
        EmiInstallmentEntity::class,
        ImportBatchEntity::class,
        AiMessageEntity::class,
        InsightSnapshotEntity::class,
        ConsumableItemEntity::class,
        ConsumableLogEntity::class,
        InvestmentAccountEntity::class,
        HoldingEntity::class,
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        InvoiceEntity::class,
        InvoiceItemEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        LoyaltyCardEntity::class,
        ReceiptEntity::class,
        PlaceEntity::class,
        PayTrackAppEntity::class,
        PendingRecordEntity::class,
        MagicRuleEntity::class,
        BankReconciliationEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        GroupExpenseEntity::class,
        GroupExpenseShareEntity::class,
        GroupSettlementEntity::class,
        WarrantyEntity::class
    ],
    version = 11,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appMetaDao(): AppMetaDao
    abstract fun profileDao(): ProfileDao
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun labelDao(): LabelDao
    abstract fun recordDao(): RecordDao
    abstract fun recordSplitDao(): RecordSplitDao
    abstract fun recordLabelDao(): RecordLabelDao
    abstract fun recordTemplateDao(): RecordTemplateDao
    abstract fun deletedRecordDao(): DeletedRecordDao
    abstract fun budgetDao(): BudgetDao
    abstract fun goalDao(): GoalDao
    abstract fun goalTxDao(): GoalTxDao
    abstract fun vaultDao(): VaultDao
    abstract fun dpsDao(): DpsDao
    abstract fun billDao(): BillDao
    abstract fun plannedDao(): PlannedDao
    abstract fun notificationDao(): NotificationDao
    abstract fun contactDao(): ContactDao
    abstract fun cardProfileDao(): CardProfileDao
    abstract fun loanDao(): LoanDao
    abstract fun loanPaymentDao(): LoanPaymentDao
    abstract fun emiDao(): EmiDao
    abstract fun backupDao(): BackupDao
    abstract fun importBatchDao(): ImportBatchDao
    abstract fun aiDao(): AiDao
    abstract fun lifeDao(): LifeDao
    abstract fun automationDao(): AutomationDao
}
