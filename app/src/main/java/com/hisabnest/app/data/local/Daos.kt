package com.hisabnest.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class WalletWithBalance(
    @Embedded val wallet: WalletEntity,
    val balanceMinor: Long
)

data class RecordListRow(
    @Embedded val record: RecordEntity,
    val walletName: String,
    val toWalletName: String?,
    val categoryName: String?,
    val categoryNameBn: String?,
    val subCategoryName: String?,
    val subCategoryNameBn: String?,
    val splitCount: Int
)

@Dao
interface WalletDao {
    @Query(
        """
        SELECT w.*,
        w.openingBalanceMinor + COALESCE((
            SELECT SUM(CASE
                WHEN r.type = 'TRANSFER' AND r.flowDirection = 'IN' AND r.walletId = w.id
                    THEN r.amountMinor
                WHEN r.type = 'TRANSFER' AND r.flowDirection = 'OUT' AND r.walletId = w.id
                    THEN -r.amountMinor
                WHEN r.type = 'INCOME' AND r.walletId = w.id THEN r.amountMinor
                WHEN r.type = 'EXPENSE' AND r.walletId = w.id THEN -r.amountMinor
                WHEN r.type = 'TRANSFER' AND r.walletId = w.id AND r.toWalletId = w.id
                    THEN COALESCE(r.receivedAmountMinor, r.amountMinor) - r.amountMinor - COALESCE(r.transferFeeMinor, 0)
                WHEN r.type = 'TRANSFER' AND r.walletId = w.id
                    THEN -(r.amountMinor + COALESCE(r.transferFeeMinor, 0))
                WHEN r.type = 'TRANSFER' AND r.toWalletId = w.id
                    THEN COALESCE(r.receivedAmountMinor, r.amountMinor)
                ELSE 0 END)
            FROM records r
            WHERE r.deletedAt IS NULL AND r.isPending = 0
              AND (r.walletId = w.id OR r.toWalletId = w.id)
        ), 0) AS balanceMinor
        FROM wallets w
        WHERE w.deletedAt IS NULL
        ORDER BY w.sortOrder ASC, w.createdAt ASC
        """
    )
    fun observeWalletsWithBalance(): Flow<List<WalletWithBalance>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: String): WalletEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM wallets WHERE deletedAt IS NULL")
    suspend fun maxSortOrder(): Int

    @Query(
        "SELECT COUNT(*) FROM records WHERE deletedAt IS NULL AND (walletId = :walletId OR toWalletId = :walletId)"
    )
    suspend fun recordCount(walletId: String): Int

    @Query("UPDATE records SET walletId = :targetId, updatedAt = :now WHERE walletId = :sourceId")
    suspend fun moveOutgoingRecords(sourceId: String, targetId: String, now: Long)

    @Query("UPDATE records SET toWalletId = :targetId, updatedAt = :now WHERE toWalletId = :sourceId")
    suspend fun moveIncomingRecords(sourceId: String, targetId: String, now: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity)

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CategoryDao {
    @Query(
        "SELECT * FROM categories WHERE deletedAt IS NULL AND archived = 0 " +
            "ORDER BY type ASC, sortOrder ASC, createdAt ASC"
    )
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countAll(): Int

    @Query(
        "SELECT COUNT(*) FROM records WHERE deletedAt IS NULL AND (categoryId = :id OR subCategoryId = :id)"
    )
    suspend fun recordCount(id: String): Int

    @Query("SELECT COUNT(*) FROM categories WHERE parentId = :id AND deletedAt IS NULL")
    suspend fun childCount(id: String): Int

    @Query(
        "UPDATE records SET categoryId = :targetId, updatedAt = :now WHERE categoryId = :sourceId"
    )
    suspend fun moveCategoryRecords(sourceId: String, targetId: String?, now: Long)

    @Query(
        "UPDATE records SET subCategoryId = :targetId, updatedAt = :now WHERE subCategoryId = :sourceId"
    )
    suspend fun moveSubCategoryRecords(sourceId: String, targetId: String?, now: Long)

    @Query(
        "UPDATE record_splits SET categoryId = :targetId, updatedAt = :now WHERE categoryId = :sourceId"
    )
    suspend fun moveSplitRecords(sourceId: String, targetId: String, now: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LabelDao {
    @Query("SELECT * FROM labels WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeAll(): Flow<List<LabelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(label: LabelEntity)

    @Query("DELETE FROM labels WHERE id = :id")
    suspend fun deleteById(id: String)

    @Update
    suspend fun update(label: LabelEntity)

    @Query("SELECT * FROM labels WHERE id = :id")
    suspend fun getById(id: String): LabelEntity?
}

@Dao
interface RecordDao {
    @Query(
        """
        SELECT r.*, w.name AS walletName, tw.name AS toWalletName,
               c.name AS categoryName, c.nameBn AS categoryNameBn,
               sc.name AS subCategoryName, sc.nameBn AS subCategoryNameBn,
               (SELECT COUNT(*) FROM record_splits s WHERE s.recordId = r.id AND s.deletedAt IS NULL) AS splitCount
        FROM records r
        JOIN wallets w ON w.id = r.walletId
        LEFT JOIN wallets tw ON tw.id = r.toWalletId
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN categories sc ON sc.id = r.subCategoryId
        LEFT JOIN contacts ct ON ct.id = r.contactId
        WHERE r.deletedAt IS NULL AND r.isPending = 0
          AND (:type IS NULL OR r.type = :type)
          AND (:contactId IS NULL OR r.contactId = :contactId)
          AND (:labelId IS NULL OR EXISTS (
                SELECT 1 FROM record_labels rl2
                WHERE rl2.recordId = r.id AND rl2.labelId = :labelId
            ))
          AND r.dateTime >= :fromMillis AND r.dateTime <= :toMillis
          AND (:walletId IS NULL OR r.walletId = :walletId OR r.toWalletId = :walletId)
          AND (:categoryId IS NULL OR r.categoryId = :categoryId OR r.subCategoryId = :categoryId)
          AND (:minMinor IS NULL OR r.amountMinor >= :minMinor)
          AND (:maxMinor IS NULL OR r.amountMinor <= :maxMinor)
          AND (
            :search = '' OR r.note LIKE '%' || :search || '%'
            OR w.name LIKE '%' || :search || '%'
            OR COALESCE(tw.name, '') LIKE '%' || :search || '%'
            OR COALESCE(c.name, '') LIKE '%' || :search || '%'
            OR COALESCE(c.nameBn, '') LIKE '%' || :search || '%'
            OR COALESCE(sc.name, '') LIKE '%' || :search || '%'
            OR COALESCE(ct.name, '') LIKE '%' || :search || '%'
            OR COALESCE(ct.phone, '') LIKE '%' || :search || '%'
            OR CAST(r.amountMinor / 100 AS TEXT) LIKE '%' || :search || '%'
            OR EXISTS (
                SELECT 1 FROM record_labels rl JOIN labels l ON l.id = rl.labelId
                WHERE rl.recordId = r.id AND l.deletedAt IS NULL
                  AND l.name LIKE '%' || :search || '%'
            )
          )
        ORDER BY r.dateTime DESC, r.createdAt DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchPage(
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
        contactId: String?,
        labelId: String?
    ): List<RecordListRow>

    @Query(
        """
        SELECT r.*, w.name AS walletName, tw.name AS toWalletName,
               c.name AS categoryName, c.nameBn AS categoryNameBn,
               sc.name AS subCategoryName, sc.nameBn AS subCategoryNameBn,
               (SELECT COUNT(*) FROM record_splits s WHERE s.recordId = r.id AND s.deletedAt IS NULL) AS splitCount
        FROM records r
        JOIN wallets w ON w.id = r.walletId
        LEFT JOIN wallets tw ON tw.id = r.toWalletId
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN categories sc ON sc.id = r.subCategoryId
        WHERE r.deletedAt IS NULL AND r.isPending = 0
        ORDER BY r.dateTime DESC, r.createdAt DESC
        LIMIT :limit
        """
    )
    fun observeRecent(limit: Int): Flow<List<RecordListRow>>

    @Query(
        """
        SELECT r.*, w.name AS walletName, tw.name AS toWalletName,
               c.name AS categoryName, c.nameBn AS categoryNameBn,
               sc.name AS subCategoryName, sc.nameBn AS subCategoryNameBn,
               (SELECT COUNT(*) FROM record_splits s WHERE s.recordId = r.id AND s.deletedAt IS NULL) AS splitCount
        FROM records r
        JOIN wallets w ON w.id = r.walletId
        LEFT JOIN wallets tw ON tw.id = r.toWalletId
        LEFT JOIN categories c ON c.id = r.categoryId
        LEFT JOIN categories sc ON sc.id = r.subCategoryId
        WHERE r.deletedAt IS NULL AND (r.walletId = :walletId OR r.toWalletId = :walletId)
        ORDER BY r.dateTime DESC, r.createdAt DESC
        LIMIT :limit
        """
    )
    fun observeForWallet(walletId: String, limit: Int): Flow<List<RecordListRow>>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountMinor ELSE 0 END), 0)
        FROM records
        WHERE deletedAt IS NULL AND isPending = 0 AND currency = :currency
          AND dateTime >= :fromMillis AND dateTime <= :toMillis
        """
    )
    fun observeIncomeMinor(currency: String, fromMillis: Long, toMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountMinor ELSE 0 END), 0)
        FROM records
        WHERE deletedAt IS NULL AND isPending = 0 AND currency = :currency
          AND dateTime >= :fromMillis AND dateTime <= :toMillis
        """
    )
    fun observeExpenseMinor(currency: String, fromMillis: Long, toMillis: Long): Flow<Long>

    /** All non-deleted records in a range, for stats/budget aggregation. */
    @Query(
        """
        SELECT * FROM records
        WHERE deletedAt IS NULL AND isPending = 0 AND currency = :currency
          AND dateTime >= :fromMillis AND dateTime < :toMillis
        ORDER BY dateTime ASC
        """
    )
    fun observeInRange(currency: String, fromMillis: Long, toMillis: Long): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun getById(id: String): RecordEntity?

    @Query(
        "SELECT * FROM records WHERE deletedAt IS NULL AND isPending = 0 " +
            "AND (walletId = :walletId OR toWalletId = :walletId) " +
            "ORDER BY dateTime ASC"
    )
    fun observeAllForWallet(walletId: String): Flow<List<RecordEntity>>

    @Query("UPDATE records SET emiPlanId = :planId, updatedAt = :now WHERE id = :id")
    suspend fun setEmiPlanId(id: String, planId: String?, now: Long)

    @Query(
        "SELECT * FROM records WHERE deletedAt IS NULL AND (categoryId = :categoryId OR subCategoryId = :categoryId)"
    )
    suspend fun getByCategory(categoryId: String): List<RecordEntity>

    @Query(
        "SELECT * FROM records WHERE deletedAt IS NULL AND (walletId = :walletId OR toWalletId = :walletId)"
    )
    suspend fun getByWallet(walletId: String): List<RecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: RecordEntity)

    @Update
    suspend fun update(record: RecordEntity)

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        "SELECT * FROM records WHERE source = :source " +
            "AND sourceRefId = :sourceRefId AND deletedAt IS NULL"
    )
    suspend fun getBySourceRefId(
        source: String,
        sourceRefId: String
    ): List<RecordEntity>
}

@Dao
interface RecordSplitDao {
    @Query("SELECT * FROM record_splits WHERE recordId = :recordId AND deletedAt IS NULL ORDER BY createdAt ASC")
    suspend fun getForRecord(recordId: String): List<RecordSplitEntity>

    @Query("SELECT * FROM record_splits WHERE recordId = :recordId AND deletedAt IS NULL ORDER BY createdAt ASC")
    fun observeForRecord(recordId: String): Flow<List<RecordSplitEntity>>

    /** Splits of expense records in a range, for budget/stats aggregation. */
    @Query(
        """
        SELECT s.* FROM record_splits s
        JOIN records r ON r.id = s.recordId
        WHERE s.deletedAt IS NULL AND r.deletedAt IS NULL AND r.isPending = 0
          AND r.type = 'EXPENSE' AND r.currency = :currency
          AND r.dateTime >= :fromMillis AND r.dateTime < :toMillis
        """
    )
    fun observeInRange(currency: String, fromMillis: Long, toMillis: Long): Flow<List<RecordSplitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(splits: List<RecordSplitEntity>)

    @Query("DELETE FROM record_splits WHERE recordId = :recordId")
    suspend fun deleteForRecord(recordId: String)
}

@Dao
interface RecordLabelDao {
    @Query("SELECT labelId FROM record_labels WHERE recordId = :recordId")
    suspend fun getLabelIds(recordId: String): List<String>

    @Query("SELECT * FROM record_labels")
    suspend fun getAllLinks(): List<RecordLabelEntity>

    @Query("SELECT labelId FROM record_labels WHERE recordId = :recordId")
    fun observeLabelIds(recordId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(links: List<RecordLabelEntity>)

    @Query("DELETE FROM record_labels WHERE recordId = :recordId")
    suspend fun deleteForRecord(recordId: String)

    @Query("DELETE FROM record_labels WHERE labelId = :labelId")
    suspend fun deleteForLabel(labelId: String)

    @Query("SELECT COUNT(*) FROM record_labels WHERE labelId = :labelId")
    suspend fun countForLabel(labelId: String): Int

    @Query(
        "SELECT labelId, COUNT(*) AS usageCount FROM record_labels " +
            "GROUP BY labelId"
    )
    fun observeUsageCounts(): Flow<List<LabelUsage>>
}

data class LabelUsage(val labelId: String, val usageCount: Int)

@Dao
interface RecordTemplateDao {
    @Query("SELECT * FROM record_templates WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<RecordTemplateEntity>>

    @Query("SELECT * FROM record_templates WHERE id = :id")
    suspend fun getById(id: String): RecordTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: RecordTemplateEntity)

    @Query("DELETE FROM record_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface DeletedRecordDao {
    @Query("SELECT * FROM deleted_records ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<DeletedRecordEntity>>

    @Query("SELECT * FROM deleted_records WHERE id = :id")
    suspend fun getById(id: String): DeletedRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(deleted: DeletedRecordEntity)

    @Query("DELETE FROM deleted_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM deleted_records WHERE deletedAt < :cutoffMillis")
    suspend fun purgeOlderThan(cutoffMillis: Long)
}


@Dao
interface BudgetDao {
    @Query(
        "SELECT * FROM budgets WHERE deletedAt IS NULL " +
            "ORDER BY periodStart DESC, scope ASC, sortOrder ASC, createdAt ASC"
    )
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE id = :id")
    suspend fun getById(id: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity)

    @Update
    suspend fun update(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    suspend fun deleteByCategory(categoryId: String)
}



data class GoalWithSaved(
    @Embedded val goal: GoalEntity,
    val savedMinor: Long
)

@Dao
interface GoalDao {
    @Query(
        """
        SELECT g.*,
        COALESCE((
            SELECT SUM(CASE WHEN t.direction = 'DEPOSIT' THEN t.amountMinor
                            ELSE -t.amountMinor END)
            FROM goal_txs t
            WHERE t.goalId = g.id AND t.deletedAt IS NULL
        ), 0) AS savedMinor
        FROM goals g
        WHERE g.deletedAt IS NULL
        ORDER BY g.sortOrder ASC, g.createdAt ASC
        """
    )
    fun observeGoalsWithSaved(): Flow<List<GoalWithSaved>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getById(id: String): GoalEntity?

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'DEPOSIT' THEN amountMinor
                                 ELSE -amountMinor END), 0)
        FROM goal_txs WHERE goalId = :goalId AND deletedAt IS NULL
        """
    )
    suspend fun savedMinor(goalId: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity)

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface GoalTxDao {
    @Query(
        "SELECT * FROM goal_txs WHERE goalId = :goalId AND deletedAt IS NULL " +
            "ORDER BY dateTime DESC, createdAt DESC"
    )
    fun observeForGoal(goalId: String): Flow<List<GoalTxEntity>>

    @Query("SELECT * FROM goal_txs WHERE goalId = :goalId AND deletedAt IS NULL")
    suspend fun getForGoal(goalId: String): List<GoalTxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: GoalTxEntity)

    @Query("DELETE FROM goal_txs WHERE goalId = :goalId")
    suspend fun deleteForGoal(goalId: String)

    @Query(
        "SELECT * FROM goal_txs WHERE recordId = :recordId " +
            "AND deletedAt IS NULL LIMIT 1"
    )
    suspend fun getByRecordId(recordId: String): GoalTxEntity?

    @Query("DELETE FROM goal_txs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface VaultDao {
    @Query(
        "SELECT * FROM vault_entries WHERE deletedAt IS NULL " +
            "ORDER BY dateTime DESC, createdAt DESC"
    )
    fun observeAll(): Flow<List<VaultEntryEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'DEPOSIT' THEN amountMinor
                                 ELSE -amountMinor END), 0)
        FROM vault_entries WHERE deletedAt IS NULL AND currency = :currency
        """
    )
    suspend fun balanceMinor(currency: String): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: VaultEntryEntity)

    @Query("DELETE FROM vault_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        "SELECT * FROM vault_entries WHERE recordId = :recordId " +
            "AND deletedAt IS NULL LIMIT 1"
    )
    suspend fun getByRecordId(recordId: String): VaultEntryEntity?
}

@Dao
interface DpsDao {
    @Query(
        "SELECT * FROM dps_plans WHERE deletedAt IS NULL " +
            "ORDER BY status ASC, createdAt DESC"
    )
    fun observePlans(): Flow<List<DpsPlanEntity>>

    @Query("SELECT * FROM dps_plans WHERE id = :id")
    suspend fun getPlan(id: String): DpsPlanEntity?

    @Query(
        "SELECT * FROM dps_installments WHERE planId = :planId AND deletedAt IS NULL " +
            "ORDER BY dueDate ASC"
    )
    fun observeInstallments(planId: String): Flow<List<DpsInstallmentEntity>>

    @Query(
        "SELECT * FROM dps_installments WHERE planId = :planId AND deletedAt IS NULL " +
            "ORDER BY dueDate ASC"
    )
    suspend fun getInstallments(planId: String): List<DpsInstallmentEntity>

    @Query(
        """
        SELECT i.* FROM dps_installments i
        JOIN dps_plans p ON p.id = i.planId
        WHERE i.deletedAt IS NULL AND p.deletedAt IS NULL AND p.status = 'ACTIVE'
          AND i.paidAt IS NULL
        ORDER BY i.dueDate ASC
        """
    )
    suspend fun unpaidInstallments(): List<DpsInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: DpsPlanEntity)

    @Update
    suspend fun updatePlan(plan: DpsPlanEntity)

    @Query("DELETE FROM dps_plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(items: List<DpsInstallmentEntity>)

    @Update
    suspend fun updateInstallment(item: DpsInstallmentEntity)

    @Query("DELETE FROM dps_installments WHERE planId = :planId")
    suspend fun deleteInstallments(planId: String)

    @Query(
        "SELECT * FROM dps_installments WHERE recordId = :recordId " +
            "AND deletedAt IS NULL LIMIT 1"
    )
    suspend fun getInstallmentByRecordId(
        recordId: String
    ): DpsInstallmentEntity?
}

@Dao
interface BillDao {
    @Query(
        "SELECT * FROM bills WHERE deletedAt IS NULL ORDER BY active DESC, name ASC"
    )
    fun observeBills(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getBill(id: String): BillEntity?

    @Query(
        "SELECT * FROM bill_occurrences WHERE deletedAt IS NULL " +
            "ORDER BY dueDate ASC, createdAt ASC"
    )
    fun observeOccurrences(): Flow<List<BillOccurrenceEntity>>

    @Query(
        "SELECT * FROM bill_occurrences WHERE billId = :billId AND deletedAt IS NULL " +
            "ORDER BY dueDate ASC"
    )
    suspend fun getOccurrences(billId: String): List<BillOccurrenceEntity>

    @Query("SELECT * FROM bill_occurrences WHERE id = :id")
    suspend fun getOccurrence(id: String): BillOccurrenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity)

    @Update
    suspend fun updateBill(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id = :id")
    suspend fun deleteBill(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOccurrences(items: List<BillOccurrenceEntity>)

    @Update
    suspend fun updateOccurrence(item: BillOccurrenceEntity)

    @Query(
        "DELETE FROM bill_occurrences WHERE billId = :billId AND status = 'UPCOMING'"
    )
    suspend fun deleteUpcomingOccurrences(billId: String)

    @Query("DELETE FROM bill_occurrences WHERE billId = :billId")
    suspend fun deleteOccurrences(billId: String)

    @Query(
        "SELECT * FROM bill_occurrences WHERE recordId = :recordId " +
            "AND deletedAt IS NULL LIMIT 1"
    )
    suspend fun getOccurrenceByRecordId(
        recordId: String
    ): BillOccurrenceEntity?
}

@Dao
interface PlannedDao {
    @Query(
        "SELECT * FROM planned_payments WHERE deletedAt IS NULL " +
            "ORDER BY active DESC, nextDueDate ASC"
    )
    fun observeAll(): Flow<List<PlannedPaymentEntity>>

    @Query("SELECT * FROM planned_payments WHERE id = :id")
    suspend fun getById(id: String): PlannedPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PlannedPaymentEntity)

    @Update
    suspend fun update(item: PlannedPaymentEntity)

    @Query("DELETE FROM planned_payments WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface NotificationDao {
    @Query(
        "SELECT * FROM app_notifications WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC LIMIT 200"
    )
    fun observeAll(): Flow<List<AppNotificationEntity>>

    @Query(
        "SELECT COUNT(*) FROM app_notifications WHERE deletedAt IS NULL AND read = 0"
    )
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE dedupeKey = :dedupeKey")
    suspend fun countByDedupeKey(dedupeKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AppNotificationEntity)

    @Query("UPDATE app_notifications SET read = 1, updatedAt = :now WHERE id = :id")
    suspend fun markRead(id: String, now: Long)

    @Query("UPDATE app_notifications SET read = 1, updatedAt = :now WHERE read = 0")
    suspend fun markAllRead(now: Long)

    @Query("DELETE FROM app_notifications")
    suspend fun clearAll()
}


@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE id = :id")
    suspend fun getById(id: String): ContactEntity?

    @Query(
        "SELECT * FROM contacts WHERE deletedAt IS NULL AND name = :name " +
            "COLLATE NOCASE LIMIT 1"
    )
    suspend fun findByName(name: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: ContactEntity)

    @Update
    suspend fun update(contact: ContactEntity)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CardProfileDao {
    @Query("SELECT * FROM card_profiles WHERE deletedAt IS NULL")
    fun observeAll(): Flow<List<CardProfileEntity>>

    @Query("SELECT * FROM card_profiles WHERE walletId = :walletId")
    suspend fun getByWallet(walletId: String): CardProfileEntity?

    @Query("SELECT * FROM card_profiles WHERE id = :id")
    suspend fun getById(id: String): CardProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: CardProfileEntity)

    @Update
    suspend fun update(profile: CardProfileEntity)

    @Query("DELETE FROM card_profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM card_profiles WHERE walletId = :walletId")
    suspend fun deleteByWallet(walletId: String)
}

@Dao
interface LoanDao {
    @Query(
        "SELECT * FROM loans WHERE deletedAt IS NULL " +
            "ORDER BY status ASC, startDate DESC, createdAt DESC"
    )
    fun observeAll(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getById(id: String): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(loan: LoanEntity)

    @Update
    suspend fun update(loan: LoanEntity)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LoanPaymentDao {
    @Query(
        "SELECT * FROM loan_payments WHERE deletedAt IS NULL " +
            "ORDER BY dateTime ASC, createdAt ASC"
    )
    fun observeAll(): Flow<List<LoanPaymentEntity>>

    @Query(
        "SELECT * FROM loan_payments WHERE loanId = :loanId AND deletedAt IS NULL " +
            "ORDER BY dateTime ASC, createdAt ASC"
    )
    fun observeForLoan(loanId: String): Flow<List<LoanPaymentEntity>>

    @Query(
        "SELECT * FROM loan_payments WHERE loanId = :loanId AND deletedAt IS NULL " +
            "ORDER BY dateTime ASC, createdAt ASC"
    )
    suspend fun getForLoan(loanId: String): List<LoanPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: LoanPaymentEntity)

    @Query("DELETE FROM loan_payments WHERE loanId = :loanId")
    suspend fun deleteForLoan(loanId: String)

    @Query("DELETE FROM loan_payments WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface EmiDao {
    @Query(
        "SELECT * FROM emi_plans WHERE deletedAt IS NULL " +
            "ORDER BY status ASC, startDate DESC, createdAt DESC"
    )
    fun observePlans(): Flow<List<EmiPlanEntity>>

    @Query("SELECT * FROM emi_plans WHERE id = :id")
    suspend fun getPlan(id: String): EmiPlanEntity?

    @Query(
        "SELECT * FROM emi_installments WHERE deletedAt IS NULL " +
            "ORDER BY dueDate ASC, no ASC"
    )
    fun observeInstallments(): Flow<List<EmiInstallmentEntity>>

    @Query(
        "SELECT * FROM emi_installments WHERE planId = :planId AND deletedAt IS NULL " +
            "ORDER BY no ASC"
    )
    fun observeInstallmentsForPlan(planId: String): Flow<List<EmiInstallmentEntity>>

    @Query(
        "SELECT * FROM emi_installments WHERE planId = :planId AND deletedAt IS NULL " +
            "ORDER BY no ASC"
    )
    suspend fun getInstallments(planId: String): List<EmiInstallmentEntity>

    @Query("SELECT * FROM emi_installments WHERE id = :id")
    suspend fun getInstallment(id: String): EmiInstallmentEntity?

    @Query(
        """
        SELECT i.* FROM emi_installments i
        JOIN emi_plans p ON p.id = i.planId
        WHERE i.deletedAt IS NULL AND p.deletedAt IS NULL AND p.status = 'ACTIVE'
          AND i.status = 'UPCOMING'
        ORDER BY i.dueDate ASC
        """
    )
    suspend fun unpaidInstallments(): List<EmiInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: EmiPlanEntity)

    @Update
    suspend fun updatePlan(plan: EmiPlanEntity)

    @Query("DELETE FROM emi_plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(items: List<EmiInstallmentEntity>)

    @Update
    suspend fun updateInstallment(item: EmiInstallmentEntity)

    @Query("DELETE FROM emi_installments WHERE planId = :planId")
    suspend fun deleteInstallments(planId: String)
}

/** M6: whole-table access for backup/restore and export. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM wallets")
    suspend fun getAllWallets(): List<WalletEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllWallets(items: List<WalletEntity>)

    @Query("DELETE FROM wallets")
    suspend fun deleteAllWallets()

    @Query("SELECT * FROM categories")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCategories(items: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("SELECT * FROM labels")
    suspend fun getAllLabels(): List<LabelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLabels(items: List<LabelEntity>)

    @Query("DELETE FROM labels")
    suspend fun deleteAllLabels()

    @Query("SELECT * FROM records")
    suspend fun getAllRecords(): List<RecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRecords(items: List<RecordEntity>)

    @Query("DELETE FROM records")
    suspend fun deleteAllRecords()

    @Query("SELECT * FROM record_splits")
    suspend fun getAllRecord_splits(): List<RecordSplitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRecord_splits(items: List<RecordSplitEntity>)

    @Query("DELETE FROM record_splits")
    suspend fun deleteAllRecord_splits()

    @Query("SELECT * FROM record_labels")
    suspend fun getAllRecord_labels(): List<RecordLabelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRecord_labels(items: List<RecordLabelEntity>)

    @Query("DELETE FROM record_labels")
    suspend fun deleteAllRecord_labels()

    /** M8 sync: record_labels has no deletedAt column, so a cloud
     * tombstone for a label link hard-deletes the local row. */
    @Query(
        "DELETE FROM record_labels WHERE recordId = :recordId " +
            "AND labelId = :labelId"
    )
    suspend fun deleteRecordLabel(recordId: String, labelId: String)

    @Query("SELECT * FROM record_templates")
    suspend fun getAllRecord_templates(): List<RecordTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRecord_templates(items: List<RecordTemplateEntity>)

    @Query("DELETE FROM record_templates")
    suspend fun deleteAllRecord_templates()

    @Query("SELECT * FROM deleted_records")
    suspend fun getAllDeleted_records(): List<DeletedRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDeleted_records(items: List<DeletedRecordEntity>)

    @Query("DELETE FROM deleted_records")
    suspend fun deleteAllDeleted_records()

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgets(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBudgets(items: List<BudgetEntity>)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()

    @Query("SELECT * FROM goals")
    suspend fun getAllGoals(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGoals(items: List<GoalEntity>)

    @Query("DELETE FROM goals")
    suspend fun deleteAllGoals()

    @Query("SELECT * FROM goal_txs")
    suspend fun getAllGoal_txs(): List<GoalTxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGoal_txs(items: List<GoalTxEntity>)

    @Query("DELETE FROM goal_txs")
    suspend fun deleteAllGoal_txs()

    @Query("SELECT * FROM vault_entries")
    suspend fun getAllVault_entries(): List<VaultEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllVault_entries(items: List<VaultEntryEntity>)

    @Query("DELETE FROM vault_entries")
    suspend fun deleteAllVault_entries()

    @Query("SELECT * FROM dps_plans")
    suspend fun getAllDps_plans(): List<DpsPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDps_plans(items: List<DpsPlanEntity>)

    @Query("DELETE FROM dps_plans")
    suspend fun deleteAllDps_plans()

    @Query("SELECT * FROM dps_installments")
    suspend fun getAllDps_installments(): List<DpsInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDps_installments(items: List<DpsInstallmentEntity>)

    @Query("DELETE FROM dps_installments")
    suspend fun deleteAllDps_installments()

    @Query("SELECT * FROM bills")
    suspend fun getAllBills(): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBills(items: List<BillEntity>)

    @Query("DELETE FROM bills")
    suspend fun deleteAllBills()

    @Query("SELECT * FROM bill_occurrences")
    suspend fun getAllBill_occurrences(): List<BillOccurrenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBill_occurrences(items: List<BillOccurrenceEntity>)

    @Query("DELETE FROM bill_occurrences")
    suspend fun deleteAllBill_occurrences()

    @Query("SELECT * FROM planned_payments")
    suspend fun getAllPlanned_payments(): List<PlannedPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPlanned_payments(items: List<PlannedPaymentEntity>)

    @Query("DELETE FROM planned_payments")
    suspend fun deleteAllPlanned_payments()

    @Query("SELECT * FROM app_notifications")
    suspend fun getAllApp_notifications(): List<AppNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllApp_notifications(items: List<AppNotificationEntity>)

    @Query("DELETE FROM app_notifications")
    suspend fun deleteAllApp_notifications()

    @Query("SELECT * FROM contacts")
    suspend fun getAllContacts(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllContacts(items: List<ContactEntity>)

    @Query("DELETE FROM contacts")
    suspend fun deleteAllContacts()

    @Query("SELECT * FROM card_profiles")
    suspend fun getAllCard_profiles(): List<CardProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCard_profiles(items: List<CardProfileEntity>)

    @Query("DELETE FROM card_profiles")
    suspend fun deleteAllCard_profiles()

    @Query("SELECT * FROM loans")
    suspend fun getAllLoans(): List<LoanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLoans(items: List<LoanEntity>)

    @Query("DELETE FROM loans")
    suspend fun deleteAllLoans()

    @Query("SELECT * FROM loan_payments")
    suspend fun getAllLoan_payments(): List<LoanPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLoan_payments(items: List<LoanPaymentEntity>)

    @Query("DELETE FROM loan_payments")
    suspend fun deleteAllLoan_payments()

    @Query("SELECT * FROM emi_plans")
    suspend fun getAllEmi_plans(): List<EmiPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEmi_plans(items: List<EmiPlanEntity>)

    @Query("DELETE FROM emi_plans")
    suspend fun deleteAllEmi_plans()

    @Query("SELECT * FROM emi_installments")
    suspend fun getAllEmi_installments(): List<EmiInstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllEmi_installments(items: List<EmiInstallmentEntity>)

    @Query("DELETE FROM emi_installments")
    suspend fun deleteAllEmi_installments()

    @Query("SELECT * FROM import_batches")
    suspend fun getAllImport_batches(): List<ImportBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllImport_batches(items: List<ImportBatchEntity>)

    @Query("DELETE FROM import_batches")
    suspend fun deleteAllImport_batches()

    @Query("SELECT * FROM app_meta")
    suspend fun getAllApp_meta(): List<AppMetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllApp_meta(items: List<AppMetaEntity>)

    @Query("DELETE FROM app_meta")
    suspend fun deleteAllApp_meta()

    @Query("SELECT * FROM ai_messages")
    suspend fun getAllAi_messages(): List<AiMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAi_messages(items: List<AiMessageEntity>)

    @Query("DELETE FROM ai_messages")
    suspend fun deleteAllAi_messages()

    @Query("SELECT * FROM insight_snapshots")
    suspend fun getAllInsight_snapshots(): List<InsightSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInsight_snapshots(items: List<InsightSnapshotEntity>)

    @Query("DELETE FROM insight_snapshots")
    suspend fun deleteAllInsight_snapshots()

    // ---- M10 life tables ----
    @Query("SELECT * FROM consumable_items")
    suspend fun getAllConsumable_items(): List<ConsumableItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllConsumable_items(items: List<ConsumableItemEntity>)

    @Query("DELETE FROM consumable_items")
    suspend fun deleteAllConsumable_items()

    @Query("SELECT * FROM consumable_logs")
    suspend fun getAllConsumable_logs(): List<ConsumableLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllConsumable_logs(items: List<ConsumableLogEntity>)

    @Query("DELETE FROM consumable_logs")
    suspend fun deleteAllConsumable_logs()

    @Query("SELECT * FROM investment_accounts")
    suspend fun getAllInvestment_accounts(): List<InvestmentAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInvestment_accounts(items: List<InvestmentAccountEntity>)

    @Query("DELETE FROM investment_accounts")
    suspend fun deleteAllInvestment_accounts()

    @Query("SELECT * FROM holdings")
    suspend fun getAllHoldings(): List<HoldingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllHoldings(items: List<HoldingEntity>)

    @Query("DELETE FROM holdings")
    suspend fun deleteAllHoldings()

    @Query("SELECT * FROM shopping_lists")
    suspend fun getAllShopping_lists(): List<ShoppingListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllShopping_lists(items: List<ShoppingListEntity>)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAllShopping_lists()

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllShopping_items(): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllShopping_items(items: List<ShoppingItemEntity>)

    @Query("DELETE FROM shopping_items")
    suspend fun deleteAllShopping_items()

    @Query("SELECT * FROM invoices")
    suspend fun getAllInvoices(): List<InvoiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInvoices(items: List<InvoiceEntity>)

    @Query("DELETE FROM invoices")
    suspend fun deleteAllInvoices()

    @Query("SELECT * FROM invoice_items")
    suspend fun getAllInvoice_items(): List<InvoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInvoice_items(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoice_items")
    suspend fun deleteAllInvoice_items()

    @Query("SELECT * FROM orders")
    suspend fun getAllOrders(): List<OrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOrders(items: List<OrderEntity>)

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("SELECT * FROM order_items")
    suspend fun getAllOrder_items(): List<OrderItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllOrder_items(items: List<OrderItemEntity>)

    @Query("DELETE FROM order_items")
    suspend fun deleteAllOrder_items()

    @Query("SELECT * FROM loyalty_cards")
    suspend fun getAllLoyalty_cards(): List<LoyaltyCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLoyalty_cards(items: List<LoyaltyCardEntity>)

    @Query("DELETE FROM loyalty_cards")
    suspend fun deleteAllLoyalty_cards()

    @Query("SELECT * FROM receipts")
    suspend fun getAllReceipts(): List<ReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReceipts(items: List<ReceiptEntity>)

    @Query("DELETE FROM receipts")
    suspend fun deleteAllReceipts()

    @Query("SELECT * FROM places")
    suspend fun getAllPlaces(): List<PlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPlaces(items: List<PlaceEntity>)

    @Query("DELETE FROM places")
    suspend fun deleteAllPlaces()

    @Query("SELECT * FROM pay_track_apps")
    suspend fun getAllPay_track_apps(): List<PayTrackAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPay_track_apps(items: List<PayTrackAppEntity>)

    @Query("DELETE FROM pay_track_apps")
    suspend fun deleteAllPay_track_apps()

    @Query("SELECT * FROM pending_records")
    suspend fun getAllPending_records(): List<PendingRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPending_records(items: List<PendingRecordEntity>)

    @Query("DELETE FROM pending_records")
    suspend fun deleteAllPending_records()

    @Query("SELECT * FROM magic_rules")
    suspend fun getAllMagic_rules(): List<MagicRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMagic_rules(items: List<MagicRuleEntity>)

    @Query("DELETE FROM magic_rules")
    suspend fun deleteAllMagic_rules()

    @Query("SELECT * FROM bank_reconciliations")
    suspend fun getAllBank_reconciliations(): List<BankReconciliationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllBank_reconciliations(items: List<BankReconciliationEntity>)

    @Query("DELETE FROM bank_reconciliations")
    suspend fun deleteAllBank_reconciliations()

    @Query("SELECT * FROM groups")
    suspend fun getAllGroups(): List<GroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroups(items: List<GroupEntity>)

    @Query("DELETE FROM groups")
    suspend fun deleteAllGroups()

    @Query("SELECT * FROM group_members")
    suspend fun getAllGroup_members(): List<GroupMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroup_members(items: List<GroupMemberEntity>)

    @Query("DELETE FROM group_members")
    suspend fun deleteAllGroup_members()

    @Query("SELECT * FROM group_expenses")
    suspend fun getAllGroup_expenses(): List<GroupExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroup_expenses(items: List<GroupExpenseEntity>)

    @Query("DELETE FROM group_expenses")
    suspend fun deleteAllGroup_expenses()

    @Query("SELECT * FROM group_expense_shares")
    suspend fun getAllGroup_expense_shares(): List<GroupExpenseShareEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroup_expense_shares(items: List<GroupExpenseShareEntity>)

    @Query("DELETE FROM group_expense_shares")
    suspend fun deleteAllGroup_expense_shares()

    @Query("SELECT * FROM group_settlements")
    suspend fun getAllGroup_settlements(): List<GroupSettlementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllGroup_settlements(items: List<GroupSettlementEntity>)

    @Query("DELETE FROM group_settlements")
    suspend fun deleteAllGroup_settlements()

    @Query("SELECT * FROM warranties")
    suspend fun getAllWarranties(): List<WarrantyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllWarranties(items: List<WarrantyEntity>)

    @Query("DELETE FROM warranties")
    suspend fun deleteAllWarranties()

    @Query("SELECT * FROM profiles")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProfiles(items: List<ProfileEntity>)

    @Query("DELETE FROM profiles")
    suspend fun deleteAllProfiles()

    // M11 group child rows are replaced inside an expense edit.
    @Query("DELETE FROM group_expense_shares WHERE expenseId = :expenseId")
    suspend fun deleteGroupSharesForExpense(expenseId: String)
}

@Dao
interface AiDao {
    @Query(
        "SELECT * FROM ai_messages WHERE deletedAt IS NULL " +
            "ORDER BY createdAt ASC"
    )
    fun observeMessages(): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiMessageEntity)

    @Update
    suspend fun updateMessage(message: AiMessageEntity)

    @Query("DELETE FROM ai_messages")
    suspend fun clearMessages()

    @Query(
        "SELECT * FROM insight_snapshots WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC LIMIT 1"
    )
    fun observeLatestSnapshot(): Flow<InsightSnapshotEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: InsightSnapshotEntity)
}

@Dao
interface ImportBatchDao {
    @Query("SELECT * FROM import_batches WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches WHERE id = :id")
    suspend fun getById(id: String): ImportBatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(batch: ImportBatchEntity)

    @Update
    suspend fun update(batch: ImportBatchEntity)

    @Query("SELECT COUNT(*) FROM records WHERE importBatchId = :batchId")
    suspend fun recordCount(batchId: String): Int

    @Query("DELETE FROM record_splits WHERE recordId IN (SELECT id FROM records WHERE importBatchId = :batchId)")
    suspend fun deleteSplitsForBatch(batchId: String)

    @Query("DELETE FROM record_labels WHERE recordId IN (SELECT id FROM records WHERE importBatchId = :batchId)")
    suspend fun deleteLabelsForBatch(batchId: String)

    @Query("DELETE FROM records WHERE importBatchId = :batchId")
    suspend fun deleteRecordsForBatch(batchId: String)
}

/**
 * M10 life tables (kit 5.11-5.14). Soft delete via deletedAt is the
 * norm so cloud sync tombstones work; hard delete is only for child
 * rows replaced inside an edit (invoice/order items) and receipts
 * whose file is removed with them.
 */
@Dao
interface LifeDao {
    // ---- consumables ----
    @Query(
        "SELECT * FROM consumable_items WHERE deletedAt IS NULL " +
            "ORDER BY sortOrder ASC, name ASC"
    )
    fun observeConsumableItems(): Flow<List<ConsumableItemEntity>>

    @Query("SELECT * FROM consumable_items WHERE id = :id")
    suspend fun consumableItem(id: String): ConsumableItemEntity?

    @Query("SELECT COUNT(*) FROM consumable_items")
    suspend fun consumableItemCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsumableItem(item: ConsumableItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsumableItems(items: List<ConsumableItemEntity>)

    @Update
    suspend fun updateConsumableItem(item: ConsumableItemEntity)

    @Query(
        "SELECT * FROM consumable_logs WHERE deletedAt IS NULL " +
            "ORDER BY dateTime DESC"
    )
    fun observeConsumableLogs(): Flow<List<ConsumableLogEntity>>

    @Query("SELECT * FROM consumable_logs WHERE id = :id")
    suspend fun consumableLog(id: String): ConsumableLogEntity?

    @Query(
        "SELECT * FROM consumable_logs WHERE deletedAt IS NULL " +
            "ORDER BY dateTime DESC, createdAt DESC LIMIT 1"
    )
    suspend fun lastConsumableLog(): ConsumableLogEntity?

    @Query(
        "SELECT * FROM consumable_logs WHERE itemId = :itemId " +
            "AND deletedAt IS NULL AND dateTime >= :from " +
            "AND dateTime < :toExclusive ORDER BY dateTime ASC"
    )
    suspend fun consumableLogsInRange(
        itemId: String,
        from: Long,
        toExclusive: Long
    ): List<ConsumableLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsumableLog(log: ConsumableLogEntity)

    @Update
    suspend fun updateConsumableLog(log: ConsumableLogEntity)

    @Query("DELETE FROM consumable_logs WHERE id = :id")
    suspend fun deleteConsumableLog(id: String)

    @Query("DELETE FROM consumable_logs WHERE recordId = :recordId")
    suspend fun deleteConsumableLogsForRecord(recordId: String)

    @Query(
        "SELECT * FROM consumable_logs WHERE recordId = :recordId " +
            "AND deletedAt IS NULL"
    )
    suspend fun consumableLogsByRecordId(
        recordId: String
    ): List<ConsumableLogEntity>

    // ---- investments ----
    @Query(
        "SELECT * FROM investment_accounts WHERE deletedAt IS NULL " +
            "ORDER BY name ASC"
    )
    fun observeInvestmentAccounts(): Flow<List<InvestmentAccountEntity>>

    @Query("SELECT * FROM investment_accounts WHERE id = :id")
    suspend fun investmentAccount(id: String): InvestmentAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvestmentAccount(account: InvestmentAccountEntity)

    @Update
    suspend fun updateInvestmentAccount(account: InvestmentAccountEntity)

    @Query(
        "SELECT * FROM holdings WHERE deletedAt IS NULL " +
            "ORDER BY symbol ASC"
    )
    fun observeHoldings(): Flow<List<HoldingEntity>>

    @Query(
        "SELECT * FROM holdings WHERE accountId = :accountId " +
            "AND deletedAt IS NULL"
    )
    suspend fun holdingsOfAccount(accountId: String): List<HoldingEntity>

    @Query("SELECT * FROM holdings WHERE id = :id")
    suspend fun holding(id: String): HoldingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolding(holding: HoldingEntity)

    @Update
    suspend fun updateHolding(holding: HoldingEntity)

    // ---- shopping ----
    @Query(
        "SELECT * FROM shopping_lists WHERE deletedAt IS NULL " +
            "ORDER BY archived ASC, sortOrder ASC, name ASC"
    )
    fun observeShoppingLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_lists WHERE id = :id")
    suspend fun shoppingList(id: String): ShoppingListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingList(list: ShoppingListEntity)

    @Update
    suspend fun updateShoppingList(list: ShoppingListEntity)

    @Query(
        "SELECT * FROM shopping_items WHERE deletedAt IS NULL " +
            "ORDER BY checked ASC, sortOrder ASC, createdAt ASC"
    )
    fun observeShoppingItems(): Flow<List<ShoppingItemEntity>>

    @Query(
        "SELECT * FROM shopping_items WHERE listId = :listId " +
            "AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC"
    )
    suspend fun shoppingItemsOfList(
        listId: String
    ): List<ShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun shoppingItem(id: String): ShoppingItemEntity?

    @Query(
        "SELECT * FROM shopping_items " +
            "WHERE convertedRecordId = :recordId AND deletedAt IS NULL"
    )
    suspend fun shoppingItemsByConvertedRecordId(
        recordId: String
    ): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingItem(item: ShoppingItemEntity)

    @Update
    suspend fun updateShoppingItem(item: ShoppingItemEntity)

    // ---- invoices and orders ----
    @Query(
        "SELECT * FROM invoices WHERE deletedAt IS NULL " +
            "ORDER BY issueDate DESC, createdAt DESC"
    )
    fun observeInvoices(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoices WHERE id = :id")
    suspend fun invoice(id: String): InvoiceEntity?

    @Query("SELECT COUNT(*) FROM invoices")
    suspend fun invoiceCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity)

    @Update
    suspend fun updateInvoice(invoice: InvoiceEntity)

    @Query(
        "SELECT * FROM invoice_items WHERE deletedAt IS NULL " +
            "ORDER BY sortOrder ASC, createdAt ASC"
    )
    fun observeInvoiceItems(): Flow<List<InvoiceItemEntity>>

    @Query(
        "SELECT * FROM invoice_items WHERE invoiceId = :invoiceId " +
            "AND deletedAt IS NULL ORDER BY sortOrder ASC"
    )
    suspend fun invoiceItems(invoiceId: String): List<InvoiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceItems(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoice_items WHERE invoiceId = :invoiceId")
    suspend fun deleteInvoiceItems(invoiceId: String)

    @Query(
        "SELECT * FROM orders WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC"
    )
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE id = :id")
    suspend fun order(id: String): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query(
        "SELECT * FROM order_items WHERE deletedAt IS NULL " +
            "ORDER BY sortOrder ASC, createdAt ASC"
    )
    fun observeOrderItems(): Flow<List<OrderItemEntity>>

    @Query(
        "SELECT * FROM order_items WHERE orderId = :orderId " +
            "AND deletedAt IS NULL ORDER BY sortOrder ASC"
    )
    suspend fun orderItems(orderId: String): List<OrderItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItemEntity>)

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteOrderItems(orderId: String)

    // ---- loyalty cards ----
    @Query(
        "SELECT * FROM loyalty_cards WHERE deletedAt IS NULL " +
            "ORDER BY favorite DESC, sortOrder ASC, storeName ASC"
    )
    fun observeLoyaltyCards(): Flow<List<LoyaltyCardEntity>>

    @Query("SELECT * FROM loyalty_cards WHERE id = :id")
    suspend fun loyaltyCard(id: String): LoyaltyCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoyaltyCard(card: LoyaltyCardEntity)

    @Update
    suspend fun updateLoyaltyCard(card: LoyaltyCardEntity)

    // ---- receipts ----
    @Query(
        "SELECT * FROM receipts WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC"
    )
    fun observeReceipts(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun receipt(id: String): ReceiptEntity?

    @Query(
        "SELECT * FROM receipts WHERE recordId = :recordId " +
            "AND deletedAt IS NULL ORDER BY createdAt DESC"
    )
    suspend fun receiptsForRecord(recordId: String): List<ReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity)

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteReceipt(id: String)

    // ---- warranties ----
    @Query(
        "SELECT * FROM warranties WHERE deletedAt IS NULL " +
            "ORDER BY purchaseDate DESC"
    )
    fun observeWarranties(): Flow<List<WarrantyEntity>>

    @Query("SELECT * FROM warranties WHERE id = :id")
    suspend fun warranty(id: String): WarrantyEntity?

    @Query(
        "SELECT * FROM warranties WHERE recordId = :recordId " +
            "AND deletedAt IS NULL"
    )
    suspend fun warrantiesByRecordId(
        recordId: String
    ): List<WarrantyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWarranty(warranty: WarrantyEntity)

    @Update
    suspend fun updateWarranty(warranty: WarrantyEntity)

    // ---- places ----
    @Query(
        "SELECT * FROM places WHERE deletedAt IS NULL " +
            "ORDER BY favorite DESC, name ASC"
    )
    fun observePlaces(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun place(id: String): PlaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlace(place: PlaceEntity)

    @Update
    suspend fun updatePlace(place: PlaceEntity)

    // ---- link counts for safe deletes ----
    @Query(
        "SELECT COUNT(*) FROM records WHERE contactId = :contactId " +
            "AND deletedAt IS NULL"
    )
    suspend fun recordCountForContact(contactId: String): Int

    @Query(
        "SELECT COUNT(*) FROM loans WHERE contactId = :contactId " +
            "AND deletedAt IS NULL"
    )
    suspend fun loanCountForContact(contactId: String): Int

    @Query(
        "SELECT COUNT(*) FROM invoices WHERE contactId = :contactId " +
            "AND deletedAt IS NULL"
    )
    suspend fun invoiceCountForContact(contactId: String): Int

    @Query(
        "SELECT COUNT(*) FROM orders WHERE contactId = :contactId " +
            "AND deletedAt IS NULL"
    )
    suspend fun orderCountForContact(contactId: String): Int

    @Query(
        "SELECT COUNT(*) FROM records WHERE placeId = :placeId " +
            "AND deletedAt IS NULL"
    )
    suspend fun recordCountForPlace(placeId: String): Int

    @Query(
        "UPDATE records SET contactId = NULL, updatedAt = :now " +
            "WHERE contactId = :contactId"
    )
    suspend fun unlinkRecordsFromContact(contactId: String, now: Long)

    @Query(
        "UPDATE records SET placeId = NULL, updatedAt = :now " +
            "WHERE placeId = :placeId"
    )
    suspend fun unlinkRecordsFromPlace(placeId: String, now: Long)

    @Query(
        "UPDATE invoices SET contactId = NULL, updatedAt = :now " +
            "WHERE contactId = :contactId"
    )
    suspend fun unlinkInvoicesFromContact(contactId: String, now: Long)

    @Query(
        "UPDATE orders SET contactId = NULL, updatedAt = :now " +
            "WHERE contactId = :contactId"
    )
    suspend fun unlinkOrdersFromContact(contactId: String, now: Long)

    @Query(
        "UPDATE records SET receiptId = NULL, updatedAt = :now " +
            "WHERE receiptId = :receiptId"
    )
    suspend fun unlinkRecordsFromReceipt(receiptId: String, now: Long)

    @Query(
        "UPDATE loans SET contactId = NULL, updatedAt = :now " +
            "WHERE contactId = :contactId"
    )
    suspend fun unlinkLoansFromContact(contactId: String, now: Long)
}

/**
 * M11 automation tables (kit 5.15, 5.17). Soft delete via deletedAt
 * so sync tombstones work for rules/groups; pending records and the
 * Pay and Track allowlist are device-local.
 */
@Dao
interface AutomationDao {
    // ---- Pay and Track allowlist ----
    @Query(
        "SELECT * FROM pay_track_apps WHERE deletedAt IS NULL " +
            "ORDER BY appName ASC"
    )
    fun observePayTrackApps(): Flow<List<PayTrackAppEntity>>

    @Query("SELECT * FROM pay_track_apps WHERE deletedAt IS NULL")
    suspend fun payTrackApps(): List<PayTrackAppEntity>

    @Query(
        "SELECT * FROM pay_track_apps WHERE packageName = :packageName " +
            "AND deletedAt IS NULL"
    )
    suspend fun payTrackApp(packageName: String): PayTrackAppEntity?

    @Query("SELECT COUNT(*) FROM pay_track_apps")
    suspend fun payTrackAppCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayTrackApp(app: PayTrackAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayTrackApps(apps: List<PayTrackAppEntity>)

    @Update
    suspend fun updatePayTrackApp(app: PayTrackAppEntity)

    // ---- Review inbox ----
    @Query(
        "SELECT * FROM pending_records WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC"
    )
    fun observePendingRecords(): Flow<List<PendingRecordEntity>>

    @Query(
        "SELECT COUNT(*) FROM pending_records " +
            "WHERE deletedAt IS NULL AND status = 'PENDING'"
    )
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_records WHERE id = :id")
    suspend fun pendingRecord(id: String): PendingRecordEntity?

    @Query(
        "SELECT * FROM pending_records WHERE recordId = :recordId " +
            "AND deletedAt IS NULL"
    )
    suspend fun pendingByRecordId(
        recordId: String
    ): List<PendingRecordEntity>

    @Query(
        "SELECT COUNT(*) FROM pending_records WHERE dedupeHash = :hash"
    )
    suspend fun pendingCountByHash(hash: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPendingRecord(item: PendingRecordEntity): Long

    @Update
    suspend fun updatePendingRecord(item: PendingRecordEntity)

    // ---- Magic Rules ----
    @Query(
        "SELECT * FROM magic_rules WHERE deletedAt IS NULL " +
            "ORDER BY priority ASC, createdAt ASC"
    )
    fun observeMagicRules(): Flow<List<MagicRuleEntity>>

    @Query(
        "SELECT * FROM magic_rules WHERE deletedAt IS NULL AND enabled = 1 " +
            "ORDER BY priority ASC, createdAt ASC"
    )
    suspend fun enabledMagicRules(): List<MagicRuleEntity>

    @Query("SELECT * FROM magic_rules WHERE id = :id")
    suspend fun magicRule(id: String): MagicRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMagicRule(rule: MagicRuleEntity)

    @Update
    suspend fun updateMagicRule(rule: MagicRuleEntity)

    @Query(
        "UPDATE magic_rules SET lastAppliedAt = :now, " +
            "applyCount = applyCount + 1, updatedAt = :now, rev = rev + 1 " +
            "WHERE id = :id"
    )
    suspend fun markRuleApplied(id: String, now: Long)

    // ---- Bank reconciliations ----
    @Query(
        "SELECT * FROM bank_reconciliations WHERE deletedAt IS NULL " +
            "ORDER BY createdAt DESC"
    )
    fun observeReconciliations(): Flow<List<BankReconciliationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReconciliation(item: BankReconciliationEntity)

    @Update
    suspend fun updateReconciliation(item: BankReconciliationEntity)

    @Query("SELECT * FROM bank_reconciliations WHERE id = :id")
    suspend fun reconciliation(id: String): BankReconciliationEntity?

    @Query(
        "SELECT * FROM bank_reconciliations " +
            "WHERE adjustmentRecordId = :recordId AND deletedAt IS NULL"
    )
    suspend fun reconciliationsByAdjustmentRecordId(
        recordId: String
    ): List<BankReconciliationEntity>

    // ---- Groups ----
    @Query(
        "SELECT * FROM groups WHERE deletedAt IS NULL " +
            "ORDER BY archived ASC, name ASC"
    )
    fun observeGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE id = :id")
    suspend fun group(id: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity)

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Query(
        "SELECT * FROM group_members WHERE deletedAt IS NULL " +
            "ORDER BY isSelf DESC, name ASC"
    )
    fun observeGroupMembers(): Flow<List<GroupMemberEntity>>

    @Query(
        "SELECT * FROM group_members WHERE groupId = :groupId " +
            "AND deletedAt IS NULL ORDER BY isSelf DESC, name ASC"
    )
    suspend fun groupMembers(groupId: String): List<GroupMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupMember(member: GroupMemberEntity)

    @Update
    suspend fun updateGroupMember(member: GroupMemberEntity)

    @Query(
        "SELECT * FROM group_expenses WHERE deletedAt IS NULL " +
            "ORDER BY dateTime DESC"
    )
    fun observeGroupExpenses(): Flow<List<GroupExpenseEntity>>

    @Query("SELECT * FROM group_expenses WHERE id = :id")
    suspend fun groupExpense(id: String): GroupExpenseEntity?

    @Query(
        "SELECT * FROM group_expenses WHERE recordId = :recordId " +
            "AND deletedAt IS NULL"
    )
    suspend fun groupExpensesByRecordId(
        recordId: String
    ): List<GroupExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupExpense(expense: GroupExpenseEntity)

    @Update
    suspend fun updateGroupExpense(expense: GroupExpenseEntity)

    @Query("SELECT * FROM group_expense_shares WHERE deletedAt IS NULL")
    fun observeGroupShares(): Flow<List<GroupExpenseShareEntity>>

    @Query(
        "SELECT * FROM group_expense_shares WHERE expenseId = :expenseId " +
            "AND deletedAt IS NULL"
    )
    suspend fun groupShares(expenseId: String): List<GroupExpenseShareEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupShares(shares: List<GroupExpenseShareEntity>)

    @Query("DELETE FROM group_expense_shares WHERE expenseId = :expenseId")
    suspend fun deleteGroupShares(expenseId: String)

    @Query(
        "SELECT * FROM group_settlements WHERE deletedAt IS NULL " +
            "ORDER BY dateTime DESC"
    )
    fun observeGroupSettlements(): Flow<List<GroupSettlementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupSettlement(item: GroupSettlementEntity)

    @Update
    suspend fun updateGroupSettlement(item: GroupSettlementEntity)

    @Query("SELECT * FROM group_settlements WHERE id = :id")
    suspend fun groupSettlement(id: String): GroupSettlementEntity?

    @Query(
        "SELECT * FROM group_settlements WHERE recordId = :recordId " +
            "AND deletedAt IS NULL"
    )
    suspend fun groupSettlementsByRecordId(
        recordId: String
    ): List<GroupSettlementEntity>
}

/** Profiles (DB v11). The 'personal' profile always exists. */
@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY createdAt ASC, name ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ProfileEntity)

    @Update
    suspend fun update(profile: ProfileEntity)

    @Delete
    suspend fun delete(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun count(): Int
}
