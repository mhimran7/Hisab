package com.hisabnest.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration 1 -> 2 (M2): adds wallets, categories, labels, records,
 * splits, record labels, templates and trash. No destructive fallback;
 * the M1 app_meta table and its rows are preserved.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `wallets` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `currency` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `openingBalanceMinor` INTEGER NOT NULL,
                `includeInTotal` INTEGER NOT NULL,
                `hidden` INTEGER NOT NULL,
                `archived` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `cardProfileId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `categories` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `nameBn` TEXT,
                `type` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `parentId` TEXT,
                `isDefault` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `archived` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_categories_type_parentId_sortOrder` " +
                "ON `categories` (`type`, `parentId`, `sortOrder`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `labels` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `records` (
                `id` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `categoryId` TEXT,
                `subCategoryId` TEXT,
                `dateTime` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `contactId` TEXT,
                `placeId` TEXT,
                `receiptId` TEXT,
                `transferGroupId` TEXT,
                `transferFeeMinor` INTEGER,
                `fxRate` TEXT,
                `exchangeBaseMinor` INTEGER,
                `toWalletId` TEXT,
                `receivedAmountMinor` INTEGER,
                `receivedCurrency` TEXT,
                `source` TEXT NOT NULL,
                `sourceRefId` TEXT,
                `isPending` INTEGER NOT NULL,
                `isRecurringInstance` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_walletId_dateTime` " +
                "ON `records` (`walletId`, `dateTime`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_categoryId_dateTime` " +
                "ON `records` (`categoryId`, `dateTime`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_dateTime` ON `records` (`dateTime`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_transferGroupId` " +
                "ON `records` (`transferGroupId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_toWalletId_dateTime` " +
                "ON `records` (`toWalletId`, `dateTime`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `record_splits` (
                `id` TEXT NOT NULL,
                `recordId` TEXT NOT NULL,
                `categoryId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_record_splits_recordId` " +
                "ON `record_splits` (`recordId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `record_labels` (
                `recordId` TEXT NOT NULL,
                `labelId` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`recordId`, `labelId`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_record_labels_labelId` " +
                "ON `record_labels` (`labelId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `record_templates` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `walletId` TEXT,
                `toWalletId` TEXT,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `categoryId` TEXT,
                `subCategoryId` TEXT,
                `note` TEXT NOT NULL,
                `transferFeeMinor` INTEGER,
                `receivedAmountMinor` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `deleted_records` (
                `id` TEXT NOT NULL,
                `originalRecordId` TEXT NOT NULL,
                `snapshotJson` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER NOT NULL,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_deleted_records_deletedAt` " +
                "ON `deleted_records` (`deletedAt`)"
        )
    }
}


/**
 * Migration 2 -> 3 (M3): adds budgets. Cycle start day, weekend days and
 * dashboard card choices live in DataStore, not Room. No destructive
 * fallback; all M2 data is preserved.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `budgets` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `scope` TEXT NOT NULL,
                `categoryId` TEXT,
                `limitMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `cycleBased` INTEGER NOT NULL,
                `alertAtPercent` INTEGER NOT NULL,
                `overspendNotify` INTEGER NOT NULL,
                `notifyBeforeLimit` INTEGER NOT NULL,
                `closed` INTEGER NOT NULL,
                `periodStart` INTEGER NOT NULL,
                `periodEnd` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_budgets_periodStart_scope_categoryId` " +
                "ON `budgets` (`periodStart`, `scope`, `categoryId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_budgets_categoryId` " +
                "ON `budgets` (`categoryId`)"
        )
    }
}


/**
 * Migration 3 -> 4 (M4): goals, goal transactions, vault, DPS plans and
 * installments, bills and occurrences, planned payments, in-app
 * notifications, plus records.flowDirection for goal/vault/DPS money
 * movement. No destructive fallback; all M3 data is preserved.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `records` ADD COLUMN `flowDirection` TEXT")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `goals` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `targetMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `targetDate` INTEGER,
                `achievedAt` INTEGER,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `goal_txs` (
                `id` TEXT NOT NULL,
                `goalId` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `direction` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `recordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vault_entries` (
                `id` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `direction` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `recordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `dps_plans` (
                `id` TEXT NOT NULL,
                `institution` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `installmentMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `months` INTEGER NOT NULL,
                `annualRatePercentX100` INTEGER NOT NULL,
                `startDate` INTEGER NOT NULL,
                `installmentDay` INTEGER NOT NULL,
                `compounding` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `closedAt` INTEGER,
                `payoutMinor` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `dps_installments` (
                `id` TEXT NOT NULL,
                `planId` TEXT NOT NULL,
                `dueDate` INTEGER NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `paidAt` INTEGER,
                `recordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bills` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `amountMinor` INTEGER,
                `currency` TEXT NOT NULL,
                `categoryId` TEXT,
                `walletId` TEXT,
                `style` TEXT NOT NULL,
                `frequency` TEXT NOT NULL,
                `customIntervalDays` INTEGER,
                `firstDueDate` INTEGER NOT NULL,
                `reminderTime` TEXT NOT NULL,
                `reminderOffsetsDays` TEXT NOT NULL,
                `active` INTEGER NOT NULL,
                `linkedCardId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bill_occurrences` (
                `id` TEXT NOT NULL,
                `billId` TEXT NOT NULL,
                `dueDate` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `paidAt` INTEGER,
                `paidAmountMinor` INTEGER,
                `recordId` TEXT,
                `snoozedUntil` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `planned_payments` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `toWalletId` TEXT,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `categoryId` TEXT,
                `note` TEXT NOT NULL,
                `frequency` TEXT NOT NULL,
                `customIntervalDays` INTEGER,
                `firstDueDate` INTEGER NOT NULL,
                `nextDueDate` INTEGER NOT NULL,
                `mode` TEXT NOT NULL,
                `active` INTEGER NOT NULL,
                `lastCreatedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_notifications` (
                `id` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `body` TEXT NOT NULL,
                `deepLink` TEXT NOT NULL,
                `dedupeKey` TEXT,
                `read` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_txs_goalId_dateTime` ON `goal_txs` (`goalId`, `dateTime`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_entries_dateTime` ON `vault_entries` (`dateTime`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_dps_installments_planId_dueDate` ON `dps_installments` (`planId`, `dueDate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueDate_status` ON `bill_occurrences` (`dueDate`, `status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_billId_dueDate` ON `bill_occurrences` (`billId`, `dueDate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_notifications_createdAt` ON `app_notifications` (`createdAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_notifications_dedupeKey` ON `app_notifications` (`dedupeKey`)")
    }
}


/**
 * Migration 4 -> 5 (M5): contacts, card profiles, loans, loan payments,
 * EMI plans and installments, plus records.emiPlanId for card expenses
 * converted to EMI. No destructive fallback; all M4 data is preserved.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `records` ADD COLUMN `emiPlanId` TEXT")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `contacts` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `phone` TEXT,
                `note` TEXT NOT NULL,
                `avatarUri` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `card_profiles` (
                `id` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `creditLimitMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `billingDay` INTEGER NOT NULL,
                `dueDay` INTEGER NOT NULL,
                `minDuePercentX100` INTEGER NOT NULL,
                `minDueFloorMinor` INTEGER NOT NULL,
                `feeType` TEXT NOT NULL,
                `feeValue` INTEGER NOT NULL,
                `lastStatementMinor` INTEGER,
                `statementDate` INTEGER,
                `currentDueMinor` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `loans` (
                `id` TEXT NOT NULL,
                `direction` TEXT NOT NULL,
                `counterpartyName` TEXT NOT NULL,
                `contactId` TEXT,
                `counterpartyType` TEXT NOT NULL,
                `bankOrMfsName` TEXT,
                `principalMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `annualRatePercentX100` INTEGER NOT NULL,
                `interestType` TEXT NOT NULL,
                `months` INTEGER NOT NULL,
                `processingFeeMinor` INTEGER NOT NULL,
                `feeInFirstBill` INTEGER NOT NULL,
                `startDate` INTEGER NOT NULL,
                `walletId` TEXT,
                `affectsWallet` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `earlySettleFeePercentX100` INTEGER NOT NULL,
                `rebateUnearnedFlatInterest` INTEGER NOT NULL,
                `linkedEmiId` TEXT,
                `disbursedRecordId` TEXT,
                `feeRecordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `loan_payments` (
                `id` TEXT NOT NULL,
                `loanId` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `principalPartMinor` INTEGER NOT NULL,
                `interestPartMinor` INTEGER NOT NULL,
                `feePartMinor` INTEGER NOT NULL,
                `walletId` TEXT,
                `recordIds` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `emi_plans` (
                `id` TEXT NOT NULL,
                `planName` TEXT NOT NULL,
                `cardWalletId` TEXT,
                `walletId` TEXT,
                `totalAmountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `tenureMonths` INTEGER NOT NULL,
                `annualRatePercentX100` INTEGER NOT NULL,
                `interestType` TEXT NOT NULL,
                `processingFeeMinor` INTEGER NOT NULL,
                `feeInFirstBill` INTEGER NOT NULL,
                `monthlyEmiMinor` INTEGER NOT NULL,
                `sourceRecordId` TEXT,
                `sourceType` TEXT NOT NULL,
                `conversionRecordId` TEXT,
                `feeRecordId` TEXT,
                `startDate` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `earlySettleFeePercentX100` INTEGER NOT NULL,
                `closedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `emi_installments` (
                `id` TEXT NOT NULL,
                `planId` TEXT NOT NULL,
                `no` INTEGER NOT NULL,
                `dueDate` INTEGER NOT NULL,
                `principalMinor` INTEGER NOT NULL,
                `interestMinor` INTEGER NOT NULL,
                `feeMinor` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `paidAt` INTEGER,
                `recordIds` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_card_profiles_walletId` ON `card_profiles` (`walletId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_direction_status` ON `loans` (`direction`, `status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_contactId` ON `loans` (`contactId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_payments_loanId_dateTime` ON `loan_payments` (`loanId`, `dateTime`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_emi_plans_status` ON `emi_plans` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_emi_plans_sourceRecordId` ON `emi_plans` (`sourceRecordId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_emi_installments_planId_dueDate` ON `emi_installments` (`planId`, `dueDate`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_emi_installments_dueDate_status` ON `emi_installments` (`dueDate`, `status`)")
    }
}

/**
 * Migration 5 -> 6 (M6): import_batches table for import-wizard undo,
 * plus records.importBatchId linking imported records to their batch.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `import_batches` (
                `id` TEXT NOT NULL,
                `sourceName` TEXT NOT NULL,
                `recordCount` INTEGER NOT NULL,
                `skippedCount` INTEGER NOT NULL,
                `undoneAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL("ALTER TABLE `records` ADD COLUMN `importBatchId` TEXT")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_records_importBatchId` " +
                "ON `records` (`importBatchId`)"
        )
    }
}

/**
 * Migration 6 -> 7 (M9): AI chat history and cached insight reports.
 * Both tables are device-local (backup yes, cloud sync no). No
 * existing table changes, so M2-M8 data is untouched.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ai_messages` (
                `id` TEXT NOT NULL,
                `role` TEXT NOT NULL,
                `text` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `feedback` TEXT NOT NULL,
                `feedbackReason` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_ai_messages_createdAt` " +
                "ON `ai_messages` (`createdAt`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `insight_snapshots` (
                `id` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `periodStart` INTEGER NOT NULL,
                `periodEnd` INTEGER NOT NULL,
                `json` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS " +
                "`index_insight_snapshots_kind_createdAt` " +
                "ON `insight_snapshots` (`kind`, `createdAt`)"
        )
    }
}

/**
 * Migration 7 -> 8 (M10): consumables, investments, shopping,
 * invoices/orders, loyalty cards, receipts and places, plus fuller
 * contact fields. No destructive fallback; every M1-M9 row is kept.
 * New contact columns carry SQL defaults that match the entity
 * @ColumnInfo(defaultValue) declarations exactly.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `consumable_items` (
                `id` TEXT NOT NULL,
                `key` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `nameBn` TEXT,
                `unit` TEXT NOT NULL,
                `unitPriceMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `dailyLimitMilli` INTEGER,
                `monthlyLimitMilli` INTEGER,
                `walletId` TEXT,
                `categoryId` TEXT,
                `shopName` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_consumable_items_sortOrder` " +
                "ON `consumable_items` (`sortOrder`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `consumable_logs` (
                `id` TEXT NOT NULL,
                `itemId` TEXT NOT NULL,
                `quantityMilli` INTEGER NOT NULL,
                `unitPriceMinor` INTEGER NOT NULL,
                `totalMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `walletId` TEXT,
                `categoryId` TEXT,
                `recordId` TEXT,
                `batched` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_consumable_logs_itemId_dateTime` " +
                "ON `consumable_logs` (`itemId`, `dateTime`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `investment_accounts` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `broker` TEXT NOT NULL,
                `currency` TEXT NOT NULL,
                `cashMinor` INTEGER NOT NULL,
                `colorHex` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `holdings` (
                `id` TEXT NOT NULL,
                `accountId` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `symbol` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `exchange` TEXT NOT NULL,
                `quantityMicro` INTEGER NOT NULL,
                `avgCostMinor` INTEGER NOT NULL,
                `lastPriceMinor` INTEGER,
                `lastPriceAt` INTEGER,
                `note` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_holdings_accountId` " +
                "ON `holdings` (`accountId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_lists` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `archived` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `shopping_items` (
                `id` TEXT NOT NULL,
                `listId` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `quantityMilli` INTEGER NOT NULL,
                `unit` TEXT NOT NULL,
                `estPriceMinor` INTEGER NOT NULL,
                `checked` INTEGER NOT NULL,
                `convertedRecordId` TEXT,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_shopping_items_listId_sortOrder` " +
                "ON `shopping_items` (`listId`, `sortOrder`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `invoices` (
                `id` TEXT NOT NULL,
                `number` TEXT NOT NULL,
                `contactId` TEXT,
                `clientName` TEXT NOT NULL,
                `currency` TEXT NOT NULL,
                `issueDate` INTEGER NOT NULL,
                `dueDate` INTEGER,
                `taxPercentX100` INTEGER NOT NULL,
                `discountMinor` INTEGER NOT NULL,
                `paidMinor` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `walletId` TEXT,
                `paidRecordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_invoices_status_dueDate` " +
                "ON `invoices` (`status`, `dueDate`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `invoice_items` (
                `id` TEXT NOT NULL,
                `invoiceId` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `quantityMilli` INTEGER NOT NULL,
                `rateMinor` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_invoice_items_invoiceId` " +
                "ON `invoice_items` (`invoiceId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `orders` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `contactId` TEXT,
                `supplierName` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `expectedDate` INTEGER,
                `currency` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `order_items` (
                `id` TEXT NOT NULL,
                `orderId` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `quantityMilli` INTEGER NOT NULL,
                `rateMinor` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_order_items_orderId` " +
                "ON `order_items` (`orderId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `loyalty_cards` (
                `id` TEXT NOT NULL,
                `storeName` TEXT NOT NULL,
                `cardNumber` TEXT NOT NULL,
                `barcodeFormat` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `favorite` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `receipts` (
                `id` TEXT NOT NULL,
                `recordId` TEXT,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `width` INTEGER NOT NULL,
                `height` INTEGER NOT NULL,
                `merchant` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `ocrJson` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_receipts_recordId` " +
                "ON `receipts` (`recordId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `places` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `address` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `favorite` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL("ALTER TABLE `contacts` ADD COLUMN `email` TEXT")
        db.execSQL(
            "ALTER TABLE `contacts` ADD COLUMN `address` "
                + "TEXT NOT NULL DEFAULT ''"
        )
        db.execSQL(
            "ALTER TABLE `contacts` ADD COLUMN `type` "
                + "TEXT NOT NULL DEFAULT 'PERSON'"
        )
        db.execSQL(
            "ALTER TABLE `contacts` ADD COLUMN `colorHex` "
                + "TEXT NOT NULL DEFAULT '#0F6B5B'"
        )
        db.execSQL(
            "ALTER TABLE `contacts` ADD COLUMN `favorite` "
                + "INTEGER NOT NULL DEFAULT 0"
        )
    }
}

/**
 * Migration 8 -> 9 (M11): Pay and Track allowlist + review inbox,
 * Magic Rules, bank reconciliations and local sharing groups.
 * No existing table changes, so M1-M10 data is untouched and the
 * notification listener stays off until the user opts in.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `pay_track_apps` (
                `id` TEXT NOT NULL,
                `packageName` TEXT NOT NULL,
                `appName` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `autoCreate` INTEGER NOT NULL,
                `autoCreateMaxMinor` INTEGER,
                `walletId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_pay_track_apps_packageName` " +
                "ON `pay_track_apps` (`packageName`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `pending_records` (
                `id` TEXT NOT NULL,
                `packageName` TEXT NOT NULL,
                `appName` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `merchant` TEXT NOT NULL,
                `categoryHint` TEXT NOT NULL,
                `walletHint` TEXT NOT NULL,
                `walletId` TEXT,
                `categoryId` TEXT,
                `note` TEXT NOT NULL,
                `snippet` TEXT NOT NULL,
                `dedupeHash` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `recordId` TEXT,
                `notificationTime` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_pending_records_status_createdAt` " +
                "ON `pending_records` (`status`, `createdAt`)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_pending_records_dedupeHash` " +
                "ON `pending_records` (`dedupeHash`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `magic_rules` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `priority` INTEGER NOT NULL,
                `conditionType` TEXT,
                `conditionCategoryId` TEXT,
                `conditionWalletId` TEXT,
                `amountOp` TEXT NOT NULL,
                `amountMinMinor` INTEGER,
                `amountMaxMinor` INTEGER,
                `noteContains` TEXT NOT NULL,
                `payeeContains` TEXT NOT NULL,
                `actionCategoryId` TEXT,
                `actionLabelId` TEXT,
                `actionNoteAppend` TEXT NOT NULL,
                `actionWalletId` TEXT,
                `actionGoalId` TEXT,
                `actionGoalPercentX100` INTEGER,
                `lastAppliedAt` INTEGER,
                `applyCount` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_magic_rules_priority_createdAt` " +
                "ON `magic_rules` (`priority`, `createdAt`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `bank_reconciliations` (
                `id` TEXT NOT NULL,
                `providerName` TEXT NOT NULL,
                `walletId` TEXT NOT NULL,
                `bankBalanceMinor` INTEGER NOT NULL,
                `appBalanceMinor` INTEGER NOT NULL,
                `diffMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `adjustmentRecordId` TEXT,
                `note` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_bank_reconciliations_walletId_createdAt` " +
                "ON `bank_reconciliations` (`walletId`, `createdAt`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `groups` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `currency` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `archived` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `group_members` (
                `id` TEXT NOT NULL,
                `groupId` TEXT NOT NULL,
                `contactId` TEXT,
                `name` TEXT NOT NULL,
                `isSelf` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_group_members_groupId` " +
                "ON `group_members` (`groupId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `group_expenses` (
                `id` TEXT NOT NULL,
                `groupId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `paidByMemberId` TEXT NOT NULL,
                `splitMode` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `recordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_group_expenses_groupId_dateTime` " +
                "ON `group_expenses` (`groupId`, `dateTime`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `group_expense_shares` (
                `id` TEXT NOT NULL,
                `expenseId` TEXT NOT NULL,
                `memberId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_group_expense_shares_expenseId` " +
                "ON `group_expense_shares` (`expenseId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_group_expense_shares_memberId` " +
                "ON `group_expense_shares` (`memberId`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `group_settlements` (
                `id` TEXT NOT NULL,
                `groupId` TEXT NOT NULL,
                `fromMemberId` TEXT NOT NULL,
                `toMemberId` TEXT NOT NULL,
                `amountMinor` INTEGER NOT NULL,
                `currency` TEXT NOT NULL,
                `dateTime` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `recordId` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_group_settlements_groupId_dateTime` " +
                "ON `group_settlements` (`groupId`, `dateTime`)"
        )
    }
}

/**
 * Migration 9 -> 10 (warranty tracker): adds the warranties table.
 * No existing table is touched.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `warranties` (
                `id` TEXT NOT NULL,
                `productName` TEXT NOT NULL,
                `brandModel` TEXT NOT NULL,
                `shopName` TEXT NOT NULL,
                `purchaseDate` INTEGER NOT NULL,
                `warrantyMonths` INTEGER NOT NULL,
                `priceMinor` INTEGER,
                `currency` TEXT NOT NULL,
                `serialNumber` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `photoFileName` TEXT,
                `recordId` TEXT,
                `reminderEnabled` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `deletedAt` INTEGER,
                `syncState` INTEGER NOT NULL,
                `rev` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_warranties_recordId` " +
                "ON `warranties` (`recordId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_warranties_purchaseDate` " +
                "ON `warranties` (`purchaseDate`)"
        )
    }
}

/**
 * Migration 10 -> 11 (profiles): creates the profiles table with the
 * default 'personal' profile and adds a profileId column (default
 * 'personal', indexed) as the LAST column of every profile-owned
 * user-data table, matching the entity field order and the
 * @ColumnInfo(defaultValue) declarations exactly. All existing rows
 * therefore belong to Personal; nothing is moved or deleted.
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `profiles` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `color` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            "INSERT OR IGNORE INTO `profiles` " +
                "(`id`, `name`, `type`, `icon`, `color`, `createdAt`, `updatedAt`) " +
                "VALUES ('personal', 'Personal', 'PERSONAL', 'person', '#0F6B5B', " +
                "CAST(strftime('%s', 'now') AS INTEGER) * 1000, " +
                "CAST(strftime('%s', 'now') AS INTEGER) * 1000)"
        )
        val profileTables = listOf(
                "wallets",
                "categories",
                "labels",
                "records",
                "record_templates",
                "budgets",
                "goals",
                "bills",
                "planned_payments",
                "dps_plans",
                "loans",
                "emi_plans",
                "contacts",
                "consumable_items",
                "investment_accounts",
                "shopping_lists",
                "invoices",
                "orders",
                "loyalty_cards",
                "receipts",
                "warranties",
                "groups",
                "magic_rules"
        )
        for (table in profileTables) {
            db.execSQL(
                "ALTER TABLE `$table` ADD COLUMN `profileId` " +
                    "TEXT NOT NULL DEFAULT 'personal'"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_${table}_profileId` " +
                    "ON `$table` (`profileId`)"
            )
        }
    }
}
