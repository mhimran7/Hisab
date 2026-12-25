package com.hisabnest.app.data.local

/**
 * M6 backup row mapping for every table. Rows are plain maps so the
 * backup file is a versioned, schema-validated JSON document: every
 * column type is checked before restore touches the database, so a
 * renamed or corrupt file is rejected with nothing changed.
 * Keep in sync when adding tables or columns.
 */

typealias BackupRow = Map<String, Any?>

object BackupSchema {
    /** All tables in a safe insert order. */
    val tables: List<String> = listOf(
        // Profiles first: profile-owned rows reference them by id.
        "profiles", "wallets", "categories", "labels", "records", "record_splits", "record_labels", "record_templates", "deleted_records", "budgets", "goals", "goal_txs", "vault_entries", "dps_plans", "dps_installments", "bills", "bill_occurrences", "planned_payments", "app_notifications", "contacts", "card_profiles", "loans", "loan_payments", "emi_plans", "emi_installments", "import_batches", "app_meta",
        // M9: in the user's own backup file, never cloud-synced.
        "ai_messages", "insight_snapshots",
        // M10 life tables. Receipt image bytes travel as backup
        // attachments; receipts metadata is not cloud-synced.
        "consumable_items", "consumable_logs", "investment_accounts", "holdings", "shopping_lists", "shopping_items", "invoices", "invoice_items", "orders", "order_items", "loyalty_cards", "receipts", "places",
        // M11 automation. Pay and Track allowlist + review inbox are
        // in the user's own backup only, never cloud-synced.
        "pay_track_apps", "pending_records", "magic_rules", "bank_reconciliations", "groups", "group_members", "group_expenses", "group_expense_shares", "group_settlements",
        // Warranty tracker (DB v10). Rows sync; photo bytes travel
        // as backup attachments only, never to Firestore.
        "warranties"
    )

    val columns: Map<String, Set<String>> = mapOf(
        "profiles" to setOf("id", "name", "type", "icon", "color", "createdAt", "updatedAt"),
        "wallets" to setOf("id", "name", "type", "currency", "icon", "colorHex", "openingBalanceMinor", "includeInTotal", "hidden", "archived", "sortOrder", "cardProfileId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "categories" to setOf("id", "name", "type", "nameBn", "icon", "colorHex", "parentId", "isDefault", "sortOrder", "archived", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "labels" to setOf("id", "name", "colorHex", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "records" to setOf("id", "type", "walletId", "amountMinor", "currency", "categoryId", "subCategoryId", "dateTime", "note", "contactId", "placeId", "receiptId", "transferGroupId", "transferFeeMinor", "fxRate", "exchangeBaseMinor", "toWalletId", "receivedAmountMinor", "receivedCurrency", "source", "sourceRefId", "flowDirection", "emiPlanId", "importBatchId", "isPending", "isRecurringInstance", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "record_splits" to setOf("id", "recordId", "categoryId", "amountMinor", "note", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "record_labels" to setOf("recordId", "labelId", "createdAt"),
        "record_templates" to setOf("id", "name", "type", "walletId", "toWalletId", "amountMinor", "currency", "categoryId", "subCategoryId", "note", "transferFeeMinor", "receivedAmountMinor", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "deleted_records" to setOf("id", "originalRecordId", "snapshotJson", "title", "amountMinor", "currency", "type", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "budgets" to setOf("id", "name", "scope", "categoryId", "limitMinor", "currency", "cycleBased", "alertAtPercent", "overspendNotify", "notifyBeforeLimit", "closed", "periodStart", "periodEnd", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "goals" to setOf("id", "name", "icon", "colorHex", "targetMinor", "currency", "targetDate", "achievedAt", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "goal_txs" to setOf("id", "goalId", "walletId", "amountMinor", "direction", "note", "dateTime", "recordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "vault_entries" to setOf("id", "walletId", "amountMinor", "currency", "direction", "note", "dateTime", "recordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "dps_plans" to setOf("id", "institution", "walletId", "installmentMinor", "currency", "months", "annualRatePercentX100", "startDate", "installmentDay", "compounding", "status", "closedAt", "payoutMinor", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "dps_installments" to setOf("id", "planId", "dueDate", "amountMinor", "paidAt", "recordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "bills" to setOf("id", "name", "amountMinor", "currency", "categoryId", "walletId", "style", "frequency", "customIntervalDays", "firstDueDate", "reminderTime", "reminderOffsetsDays", "active", "linkedCardId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "bill_occurrences" to setOf("id", "billId", "dueDate", "status", "paidAt", "paidAmountMinor", "recordId", "snoozedUntil", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "planned_payments" to setOf("id", "name", "type", "walletId", "toWalletId", "amountMinor", "currency", "categoryId", "note", "frequency", "customIntervalDays", "firstDueDate", "nextDueDate", "mode", "active", "lastCreatedAt", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "app_notifications" to setOf("id", "type", "title", "body", "deepLink", "dedupeKey", "read", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "contacts" to setOf("id", "name", "phone", "note", "avatarUri", "email", "address", "type", "colorHex", "favorite", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "card_profiles" to setOf("id", "walletId", "creditLimitMinor", "currency", "billingDay", "dueDay", "minDuePercentX100", "minDueFloorMinor", "feeType", "feeValue", "lastStatementMinor", "statementDate", "currentDueMinor", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "loans" to setOf("id", "direction", "counterpartyName", "contactId", "counterpartyType", "bankOrMfsName", "principalMinor", "currency", "annualRatePercentX100", "interestType", "months", "processingFeeMinor", "feeInFirstBill", "startDate", "walletId", "affectsWallet", "note", "status", "earlySettleFeePercentX100", "rebateUnearnedFlatInterest", "linkedEmiId", "disbursedRecordId", "feeRecordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "loan_payments" to setOf("id", "loanId", "kind", "dateTime", "amountMinor", "principalPartMinor", "interestPartMinor", "feePartMinor", "walletId", "recordIds", "note", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "emi_plans" to setOf("id", "planName", "cardWalletId", "walletId", "totalAmountMinor", "currency", "tenureMonths", "annualRatePercentX100", "interestType", "processingFeeMinor", "feeInFirstBill", "monthlyEmiMinor", "sourceRecordId", "sourceType", "conversionRecordId", "feeRecordId", "startDate", "status", "earlySettleFeePercentX100", "closedAt", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "emi_installments" to setOf("id", "planId", "no", "dueDate", "principalMinor", "interestMinor", "feeMinor", "status", "paidAt", "recordIds", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "import_batches" to setOf("id", "sourceName", "recordCount", "skippedCount", "undoneAt", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "app_meta" to setOf("key", "value", "updatedAt"),
        "ai_messages" to setOf("id", "role", "text", "source", "feedback", "feedbackReason", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "insight_snapshots" to setOf("id", "kind", "periodStart", "periodEnd", "json", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "consumable_items" to setOf("id", "key", "name", "nameBn", "unit", "unitPriceMinor", "currency", "dailyLimitMilli", "monthlyLimitMilli", "walletId", "categoryId", "shopName", "enabled", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "consumable_logs" to setOf("id", "itemId", "quantityMilli", "unitPriceMinor", "totalMinor", "currency", "dateTime", "walletId", "categoryId", "recordId", "batched", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "investment_accounts" to setOf("id", "name", "broker", "currency", "cashMinor", "colorHex", "icon", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "holdings" to setOf("id", "accountId", "kind", "symbol", "name", "exchange", "quantityMicro", "avgCostMinor", "lastPriceMinor", "lastPriceAt", "note", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "shopping_lists" to setOf("id", "name", "colorHex", "archived", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "shopping_items" to setOf("id", "listId", "name", "quantityMilli", "unit", "estPriceMinor", "checked", "convertedRecordId", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "invoices" to setOf("id", "number", "contactId", "clientName", "currency", "issueDate", "dueDate", "taxPercentX100", "discountMinor", "paidMinor", "status", "notes", "walletId", "paidRecordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "invoice_items" to setOf("id", "invoiceId", "description", "quantityMilli", "rateMinor", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "orders" to setOf("id", "title", "contactId", "supplierName", "status", "expectedDate", "currency", "notes", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "order_items" to setOf("id", "orderId", "description", "quantityMilli", "rateMinor", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "loyalty_cards" to setOf("id", "storeName", "cardNumber", "barcodeFormat", "colorHex", "note", "favorite", "sortOrder", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "receipts" to setOf("id", "recordId", "fileName", "mimeType", "sizeBytes", "width", "height", "merchant", "note", "ocrJson", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "places" to setOf("id", "name", "address", "note", "icon", "colorHex", "favorite", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "pay_track_apps" to setOf("id", "packageName", "appName", "enabled", "autoCreate", "autoCreateMaxMinor", "walletId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "pending_records" to setOf("id", "packageName", "appName", "type", "amountMinor", "currency", "merchant", "categoryHint", "walletHint", "walletId", "categoryId", "note", "snippet", "dedupeHash", "status", "recordId", "notificationTime", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "magic_rules" to setOf("id", "name", "enabled", "priority", "conditionType", "conditionCategoryId", "conditionWalletId", "amountOp", "amountMinMinor", "amountMaxMinor", "noteContains", "payeeContains", "actionCategoryId", "actionLabelId", "actionNoteAppend", "actionWalletId", "actionGoalId", "actionGoalPercentX100", "lastAppliedAt", "applyCount", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "bank_reconciliations" to setOf("id", "providerName", "walletId", "bankBalanceMinor", "appBalanceMinor", "diffMinor", "currency", "adjustmentRecordId", "note", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "groups" to setOf("id", "name", "currency", "colorHex", "note", "archived", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
        "group_members" to setOf("id", "groupId", "contactId", "name", "isSelf", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "group_expenses" to setOf("id", "groupId", "title", "amountMinor", "currency", "paidByMemberId", "splitMode", "dateTime", "note", "recordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "group_expense_shares" to setOf("id", "expenseId", "memberId", "amountMinor", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "group_settlements" to setOf("id", "groupId", "fromMemberId", "toMemberId", "amountMinor", "currency", "dateTime", "note", "recordId", "createdAt", "updatedAt", "deletedAt", "syncState", "rev"),
        "warranties" to setOf("id", "productName", "brandModel", "shopName", "purchaseDate", "warrantyMonths", "priceMinor", "currency", "serialNumber", "note", "photoFileName", "recordId", "reminderEnabled", "createdAt", "updatedAt", "deletedAt", "syncState", "rev", "profileId"),
    )

    /** Columns that must be present and non-null in every row. */
    val requiredColumns: Map<String, Set<String>> = mapOf(
        "profiles" to setOf("id", "name", "type", "createdAt", "updatedAt"),
        "wallets" to setOf("id", "name", "type", "currency", "icon", "colorHex", "openingBalanceMinor", "createdAt", "updatedAt"),
        "categories" to setOf("id", "name", "type", "icon", "colorHex", "createdAt", "updatedAt"),
        "labels" to setOf("id", "name", "colorHex", "createdAt", "updatedAt"),
        "records" to setOf("id", "type", "walletId", "amountMinor", "currency", "dateTime", "createdAt", "updatedAt"),
        "record_splits" to setOf("id", "recordId", "categoryId", "amountMinor", "createdAt", "updatedAt"),
        "record_labels" to setOf("recordId", "labelId", "createdAt"),
        "record_templates" to setOf("id", "name", "type", "createdAt", "updatedAt"),
        "deleted_records" to setOf("id", "originalRecordId", "snapshotJson", "title", "amountMinor", "currency", "type", "createdAt", "updatedAt", "deletedAt"),
        "budgets" to setOf("id", "name", "scope", "limitMinor", "currency", "periodStart", "periodEnd", "createdAt", "updatedAt"),
        "goals" to setOf("id", "name", "icon", "colorHex", "targetMinor", "currency", "createdAt", "updatedAt"),
        "goal_txs" to setOf("id", "goalId", "walletId", "amountMinor", "direction", "dateTime", "createdAt", "updatedAt"),
        "vault_entries" to setOf("id", "walletId", "amountMinor", "currency", "direction", "dateTime", "createdAt", "updatedAt"),
        "dps_plans" to setOf("id", "institution", "walletId", "installmentMinor", "currency", "months", "annualRatePercentX100", "startDate", "installmentDay", "createdAt", "updatedAt"),
        "dps_installments" to setOf("id", "planId", "dueDate", "amountMinor", "createdAt", "updatedAt"),
        "bills" to setOf("id", "name", "currency", "firstDueDate", "createdAt", "updatedAt"),
        "bill_occurrences" to setOf("id", "billId", "dueDate", "createdAt", "updatedAt"),
        "planned_payments" to setOf("id", "name", "walletId", "amountMinor", "currency", "firstDueDate", "nextDueDate", "createdAt", "updatedAt"),
        "app_notifications" to setOf("id", "type", "title", "body", "createdAt", "updatedAt"),
        "contacts" to setOf("id", "name", "createdAt", "updatedAt"),
        "card_profiles" to setOf("id", "walletId", "creditLimitMinor", "currency", "createdAt", "updatedAt"),
        "loans" to setOf("id", "direction", "counterpartyName", "principalMinor", "currency", "startDate", "createdAt", "updatedAt"),
        "loan_payments" to setOf("id", "loanId", "dateTime", "amountMinor", "createdAt", "updatedAt"),
        "emi_plans" to setOf("id", "planName", "totalAmountMinor", "currency", "tenureMonths", "startDate", "createdAt", "updatedAt"),
        "emi_installments" to setOf("id", "planId", "no", "dueDate", "principalMinor", "interestMinor", "createdAt", "updatedAt"),
        "import_batches" to setOf("id", "sourceName", "recordCount", "createdAt", "updatedAt"),
        "app_meta" to setOf("key", "value", "updatedAt"),
        "ai_messages" to setOf("id", "role", "text", "createdAt", "updatedAt"),
        "insight_snapshots" to setOf("id", "kind", "periodStart", "periodEnd", "json", "createdAt", "updatedAt"),
        "consumable_items" to setOf("id", "key", "name", "createdAt", "updatedAt"),
        "consumable_logs" to setOf("id", "itemId", "quantityMilli", "unitPriceMinor", "totalMinor", "dateTime", "createdAt", "updatedAt"),
        "investment_accounts" to setOf("id", "name", "createdAt", "updatedAt"),
        "holdings" to setOf("id", "accountId", "symbol", "quantityMicro", "avgCostMinor", "createdAt", "updatedAt"),
        "shopping_lists" to setOf("id", "name", "createdAt", "updatedAt"),
        "shopping_items" to setOf("id", "listId", "name", "createdAt", "updatedAt"),
        "invoices" to setOf("id", "number", "issueDate", "createdAt", "updatedAt"),
        "invoice_items" to setOf("id", "invoiceId", "description", "createdAt", "updatedAt"),
        "orders" to setOf("id", "title", "createdAt", "updatedAt"),
        "order_items" to setOf("id", "orderId", "description", "createdAt", "updatedAt"),
        "loyalty_cards" to setOf("id", "storeName", "cardNumber", "createdAt", "updatedAt"),
        "receipts" to setOf("id", "fileName", "createdAt", "updatedAt"),
        "places" to setOf("id", "name", "createdAt", "updatedAt"),
        "pay_track_apps" to setOf("id", "packageName", "createdAt", "updatedAt"),
        "pending_records" to setOf("id", "packageName", "type", "amountMinor", "dedupeHash", "notificationTime", "createdAt", "updatedAt"),
        "magic_rules" to setOf("id", "name", "createdAt", "updatedAt"),
        "bank_reconciliations" to setOf("id", "providerName", "walletId", "bankBalanceMinor", "appBalanceMinor", "diffMinor", "createdAt", "updatedAt"),
        "groups" to setOf("id", "name", "createdAt", "updatedAt"),
        "group_members" to setOf("id", "groupId", "name", "createdAt", "updatedAt"),
        "group_expenses" to setOf("id", "groupId", "title", "amountMinor", "paidByMemberId", "dateTime", "createdAt", "updatedAt"),
        "group_expense_shares" to setOf("id", "expenseId", "memberId", "amountMinor", "createdAt", "updatedAt"),
        "group_settlements" to setOf("id", "groupId", "fromMemberId", "toMemberId", "amountMinor", "dateTime", "createdAt", "updatedAt"),
        "warranties" to setOf("id", "productName", "purchaseDate", "warrantyMonths", "createdAt", "updatedAt"),
    )

    /**
     * Tables added after backup format v1 shipped (M9-M11, warranties
     * and profiles). Older backup files simply do not contain them;
     * restore treats them as empty instead of rejecting the whole file.
     */
    val optionalTables: Set<String> = setOf(
        // Profiles: pre-v11 backups do not contain them; restore
        // defaults every row to the 'personal' profile.
        "profiles",
        "ai_messages", "insight_snapshots",
        // M10 tables: pre-M10 backups simply do not contain them.
        "consumable_items", "consumable_logs", "investment_accounts", "holdings", "shopping_lists", "shopping_items", "invoices", "invoice_items", "orders", "order_items", "loyalty_cards", "receipts", "places",
        // M11 tables: pre-M11 backups simply do not contain them.
        "pay_track_apps", "pending_records", "magic_rules", "bank_reconciliations", "groups", "group_members", "group_expenses", "group_expense_shares", "group_settlements",
        // Warranty tracker: pre-v10 backups do not contain it.
        "warranties"
    )
}

object BackupRowReader {
    fun reqString(row: BackupRow, key: String): String {
        val value = row[key]
        require(value is String && (key != "id" || value.isNotEmpty())) {
            "Backup field '$key' must be a string"
        }
        return value
    }

    fun optString(row: BackupRow, key: String): String? {
        val value = row[key] ?: return null
        require(value is String) { "Backup field '$key' must be a string" }
        return value
    }

    fun reqLong(row: BackupRow, key: String): Long {
        return when (val value = row[key]) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> {
                require(value == Math.floor(value)) {
                    "Backup field '$key' must be a whole number"
                }
                value.toLong()
            }
            else -> throw IllegalArgumentException(
                "Backup field '$key' must be a number"
            )
        }
    }

    fun optLong(row: BackupRow, key: String): Long? {
        if (row[key] == null) return null
        return reqLong(row, key)
    }

    fun reqInt(row: BackupRow, key: String): Int {
        val value = reqLong(row, key)
        require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            "Backup field '$key' is out of range"
        }
        return value.toInt()
    }

    fun optInt(row: BackupRow, key: String): Int? {
        if (row[key] == null) return null
        return reqInt(row, key)
    }

    fun reqBool(row: BackupRow, key: String): Boolean {
        return when (val value = row[key]) {
            is Boolean -> value
            is Long -> value != 0L
            is Int -> value != 0
            else -> throw IllegalArgumentException(
                "Backup field '$key' must be true or false"
            )
        }
    }
}

fun WalletEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "type" to type,
    "currency" to currency,
    "icon" to icon,
    "colorHex" to colorHex,
    "openingBalanceMinor" to openingBalanceMinor,
    "includeInTotal" to includeInTotal,
    "hidden" to hidden,
    "archived" to archived,
    "sortOrder" to sortOrder,
    "cardProfileId" to cardProfileId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun WalletEntityFromBackupRow(row: BackupRow): WalletEntity = WalletEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    type = BackupRowReader.reqString(row, "type"),
    currency = BackupRowReader.reqString(row, "currency"),
    icon = BackupRowReader.reqString(row, "icon"),
    colorHex = BackupRowReader.reqString(row, "colorHex"),
    openingBalanceMinor = BackupRowReader.reqLong(row, "openingBalanceMinor"),
    includeInTotal = if (row["includeInTotal"] != null) BackupRowReader.reqBool(row, "includeInTotal") else true,
    hidden = if (row["hidden"] != null) BackupRowReader.reqBool(row, "hidden") else false,
    archived = if (row["archived"] != null) BackupRowReader.reqBool(row, "archived") else false,
    sortOrder = if (row["sortOrder"] != null) BackupRowReader.reqInt(row, "sortOrder") else 0,
    cardProfileId = BackupRowReader.optString(row, "cardProfileId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun CategoryEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "type" to type,
    "nameBn" to nameBn,
    "icon" to icon,
    "colorHex" to colorHex,
    "parentId" to parentId,
    "isDefault" to isDefault,
    "sortOrder" to sortOrder,
    "archived" to archived,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun CategoryEntityFromBackupRow(row: BackupRow): CategoryEntity = CategoryEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    type = BackupRowReader.reqString(row, "type"),
    nameBn = BackupRowReader.optString(row, "nameBn"),
    icon = BackupRowReader.reqString(row, "icon"),
    colorHex = BackupRowReader.reqString(row, "colorHex"),
    parentId = BackupRowReader.optString(row, "parentId"),
    isDefault = if (row["isDefault"] != null) BackupRowReader.reqBool(row, "isDefault") else false,
    sortOrder = if (row["sortOrder"] != null) BackupRowReader.reqInt(row, "sortOrder") else 0,
    archived = if (row["archived"] != null) BackupRowReader.reqBool(row, "archived") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun LabelEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "colorHex" to colorHex,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun LabelEntityFromBackupRow(row: BackupRow): LabelEntity = LabelEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    colorHex = BackupRowReader.reqString(row, "colorHex"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun RecordEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "type" to type,
    "walletId" to walletId,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "categoryId" to categoryId,
    "subCategoryId" to subCategoryId,
    "dateTime" to dateTime,
    "note" to note,
    "contactId" to contactId,
    "placeId" to placeId,
    "receiptId" to receiptId,
    "transferGroupId" to transferGroupId,
    "transferFeeMinor" to transferFeeMinor,
    "fxRate" to fxRate,
    "exchangeBaseMinor" to exchangeBaseMinor,
    "toWalletId" to toWalletId,
    "receivedAmountMinor" to receivedAmountMinor,
    "receivedCurrency" to receivedCurrency,
    "source" to source,
    "sourceRefId" to sourceRefId,
    "flowDirection" to flowDirection,
    "emiPlanId" to emiPlanId,
    "importBatchId" to importBatchId,
    "isPending" to isPending,
    "isRecurringInstance" to isRecurringInstance,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun RecordEntityFromBackupRow(row: BackupRow): RecordEntity = RecordEntity(
    id = BackupRowReader.reqString(row, "id"),
    type = BackupRowReader.reqString(row, "type"),
    walletId = BackupRowReader.reqString(row, "walletId"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    subCategoryId = BackupRowReader.optString(row, "subCategoryId"),
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    contactId = BackupRowReader.optString(row, "contactId"),
    placeId = BackupRowReader.optString(row, "placeId"),
    receiptId = BackupRowReader.optString(row, "receiptId"),
    transferGroupId = BackupRowReader.optString(row, "transferGroupId"),
    transferFeeMinor = BackupRowReader.optLong(row, "transferFeeMinor"),
    fxRate = BackupRowReader.optString(row, "fxRate"),
    exchangeBaseMinor = BackupRowReader.optLong(row, "exchangeBaseMinor"),
    toWalletId = BackupRowReader.optString(row, "toWalletId"),
    receivedAmountMinor = BackupRowReader.optLong(row, "receivedAmountMinor"),
    receivedCurrency = BackupRowReader.optString(row, "receivedCurrency"),
    source = if (row["source"] != null) BackupRowReader.reqString(row, "source") else "MANUAL",
    sourceRefId = BackupRowReader.optString(row, "sourceRefId"),
    flowDirection = BackupRowReader.optString(row, "flowDirection"),
    emiPlanId = BackupRowReader.optString(row, "emiPlanId"),
    importBatchId = BackupRowReader.optString(row, "importBatchId"),
    isPending = if (row["isPending"] != null) BackupRowReader.reqBool(row, "isPending") else false,
    isRecurringInstance = if (row["isRecurringInstance"] != null) BackupRowReader.reqBool(row, "isRecurringInstance") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun RecordSplitEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "recordId" to recordId,
    "categoryId" to categoryId,
    "amountMinor" to amountMinor,
    "note" to note,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun RecordSplitEntityFromBackupRow(row: BackupRow): RecordSplitEntity = RecordSplitEntity(
    id = BackupRowReader.reqString(row, "id"),
    recordId = BackupRowReader.reqString(row, "recordId"),
    categoryId = BackupRowReader.reqString(row, "categoryId"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun RecordLabelEntity.toBackupRow(): BackupRow = mapOf(
    "recordId" to recordId,
    "labelId" to labelId,
    "createdAt" to createdAt,
)

fun RecordLabelEntityFromBackupRow(row: BackupRow): RecordLabelEntity = RecordLabelEntity(
    recordId = BackupRowReader.reqString(row, "recordId"),
    labelId = BackupRowReader.reqString(row, "labelId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
)

fun RecordTemplateEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "type" to type,
    "walletId" to walletId,
    "toWalletId" to toWalletId,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "categoryId" to categoryId,
    "subCategoryId" to subCategoryId,
    "note" to note,
    "transferFeeMinor" to transferFeeMinor,
    "receivedAmountMinor" to receivedAmountMinor,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun RecordTemplateEntityFromBackupRow(row: BackupRow): RecordTemplateEntity = RecordTemplateEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    type = BackupRowReader.reqString(row, "type"),
    walletId = BackupRowReader.optString(row, "walletId"),
    toWalletId = BackupRowReader.optString(row, "toWalletId"),
    amountMinor = if (row["amountMinor"] != null) BackupRowReader.reqLong(row, "amountMinor") else 0L,
    currency = if (row["currency"] != null) BackupRowReader.reqString(row, "currency") else "BDT",
    categoryId = BackupRowReader.optString(row, "categoryId"),
    subCategoryId = BackupRowReader.optString(row, "subCategoryId"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    transferFeeMinor = BackupRowReader.optLong(row, "transferFeeMinor"),
    receivedAmountMinor = BackupRowReader.optLong(row, "receivedAmountMinor"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun DeletedRecordEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "originalRecordId" to originalRecordId,
    "snapshotJson" to snapshotJson,
    "title" to title,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "type" to type,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun DeletedRecordEntityFromBackupRow(row: BackupRow): DeletedRecordEntity = DeletedRecordEntity(
    id = BackupRowReader.reqString(row, "id"),
    originalRecordId = BackupRowReader.reqString(row, "originalRecordId"),
    snapshotJson = BackupRowReader.reqString(row, "snapshotJson"),
    title = BackupRowReader.reqString(row, "title"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    type = BackupRowReader.reqString(row, "type"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.reqLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun BudgetEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "scope" to scope,
    "categoryId" to categoryId,
    "limitMinor" to limitMinor,
    "currency" to currency,
    "cycleBased" to cycleBased,
    "alertAtPercent" to alertAtPercent,
    "overspendNotify" to overspendNotify,
    "notifyBeforeLimit" to notifyBeforeLimit,
    "closed" to closed,
    "periodStart" to periodStart,
    "periodEnd" to periodEnd,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun BudgetEntityFromBackupRow(row: BackupRow): BudgetEntity = BudgetEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    scope = BackupRowReader.reqString(row, "scope"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    limitMinor = BackupRowReader.reqLong(row, "limitMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    cycleBased = if (row["cycleBased"] != null) BackupRowReader.reqBool(row, "cycleBased") else true,
    alertAtPercent = if (row["alertAtPercent"] != null) BackupRowReader.reqInt(row, "alertAtPercent") else 80,
    overspendNotify = if (row["overspendNotify"] != null) BackupRowReader.reqBool(row, "overspendNotify") else true,
    notifyBeforeLimit = if (row["notifyBeforeLimit"] != null) BackupRowReader.reqBool(row, "notifyBeforeLimit") else true,
    closed = if (row["closed"] != null) BackupRowReader.reqBool(row, "closed") else false,
    periodStart = BackupRowReader.reqLong(row, "periodStart"),
    periodEnd = BackupRowReader.reqLong(row, "periodEnd"),
    sortOrder = if (row["sortOrder"] != null) BackupRowReader.reqInt(row, "sortOrder") else 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun GoalEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "icon" to icon,
    "colorHex" to colorHex,
    "targetMinor" to targetMinor,
    "currency" to currency,
    "targetDate" to targetDate,
    "achievedAt" to achievedAt,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun GoalEntityFromBackupRow(row: BackupRow): GoalEntity = GoalEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    icon = BackupRowReader.reqString(row, "icon"),
    colorHex = BackupRowReader.reqString(row, "colorHex"),
    targetMinor = BackupRowReader.reqLong(row, "targetMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    targetDate = BackupRowReader.optLong(row, "targetDate"),
    achievedAt = BackupRowReader.optLong(row, "achievedAt"),
    sortOrder = if (row["sortOrder"] != null) BackupRowReader.reqInt(row, "sortOrder") else 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun GoalTxEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "goalId" to goalId,
    "walletId" to walletId,
    "amountMinor" to amountMinor,
    "direction" to direction,
    "note" to note,
    "dateTime" to dateTime,
    "recordId" to recordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun GoalTxEntityFromBackupRow(row: BackupRow): GoalTxEntity = GoalTxEntity(
    id = BackupRowReader.reqString(row, "id"),
    goalId = BackupRowReader.reqString(row, "goalId"),
    walletId = BackupRowReader.reqString(row, "walletId"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    direction = BackupRowReader.reqString(row, "direction"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    recordId = BackupRowReader.optString(row, "recordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun VaultEntryEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "walletId" to walletId,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "direction" to direction,
    "note" to note,
    "dateTime" to dateTime,
    "recordId" to recordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun VaultEntryEntityFromBackupRow(row: BackupRow): VaultEntryEntity = VaultEntryEntity(
    id = BackupRowReader.reqString(row, "id"),
    walletId = BackupRowReader.reqString(row, "walletId"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    direction = BackupRowReader.reqString(row, "direction"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    recordId = BackupRowReader.optString(row, "recordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun DpsPlanEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "institution" to institution,
    "walletId" to walletId,
    "installmentMinor" to installmentMinor,
    "currency" to currency,
    "months" to months,
    "annualRatePercentX100" to annualRatePercentX100,
    "startDate" to startDate,
    "installmentDay" to installmentDay,
    "compounding" to compounding,
    "status" to status,
    "closedAt" to closedAt,
    "payoutMinor" to payoutMinor,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun DpsPlanEntityFromBackupRow(row: BackupRow): DpsPlanEntity = DpsPlanEntity(
    id = BackupRowReader.reqString(row, "id"),
    institution = BackupRowReader.reqString(row, "institution"),
    walletId = BackupRowReader.reqString(row, "walletId"),
    installmentMinor = BackupRowReader.reqLong(row, "installmentMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    months = BackupRowReader.reqInt(row, "months"),
    annualRatePercentX100 = BackupRowReader.reqInt(row, "annualRatePercentX100"),
    startDate = BackupRowReader.reqLong(row, "startDate"),
    installmentDay = BackupRowReader.reqInt(row, "installmentDay"),
    compounding = if (row["compounding"] != null) BackupRowReader.reqString(row, "compounding") else "SIMPLE", // SIMPLE, QUARTERLY,
    status = if (row["status"] != null) BackupRowReader.reqString(row, "status") else "ACTIVE", // ACTIVE, MATURED, CLOSED_EARLY,
    closedAt = BackupRowReader.optLong(row, "closedAt"),
    payoutMinor = BackupRowReader.optLong(row, "payoutMinor"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun DpsInstallmentEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "planId" to planId,
    "dueDate" to dueDate,
    "amountMinor" to amountMinor,
    "paidAt" to paidAt,
    "recordId" to recordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun DpsInstallmentEntityFromBackupRow(row: BackupRow): DpsInstallmentEntity = DpsInstallmentEntity(
    id = BackupRowReader.reqString(row, "id"),
    planId = BackupRowReader.reqString(row, "planId"),
    dueDate = BackupRowReader.reqLong(row, "dueDate"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    paidAt = BackupRowReader.optLong(row, "paidAt"),
    recordId = BackupRowReader.optString(row, "recordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun BillEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "categoryId" to categoryId,
    "walletId" to walletId,
    "style" to style,
    "frequency" to frequency,
    "customIntervalDays" to customIntervalDays,
    "firstDueDate" to firstDueDate,
    "reminderTime" to reminderTime,
    "reminderOffsetsDays" to reminderOffsetsDays,
    "active" to active,
    "linkedCardId" to linkedCardId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun BillEntityFromBackupRow(row: BackupRow): BillEntity = BillEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    amountMinor = BackupRowReader.optLong(row, "amountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    walletId = BackupRowReader.optString(row, "walletId"),
    style = if (row["style"] != null) BackupRowReader.reqString(row, "style") else "FIXED", // FIXED, VARIABLE,
    frequency = if (row["frequency"] != null) BackupRowReader.reqString(row, "frequency") else "MONTHLY", // WEEKLY, MONTHLY, QUARTERLY, YEARLY, CUSTOM,
    customIntervalDays = BackupRowReader.optInt(row, "customIntervalDays"),
    firstDueDate = BackupRowReader.reqLong(row, "firstDueDate"),
    reminderTime = if (row["reminderTime"] != null) BackupRowReader.reqString(row, "reminderTime") else "09:00",
    reminderOffsetsDays = if (row["reminderOffsetsDays"] != null) BackupRowReader.reqString(row, "reminderOffsetsDays") else "3,1,0",
    active = if (row["active"] != null) BackupRowReader.reqBool(row, "active") else true,
    linkedCardId = BackupRowReader.optString(row, "linkedCardId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun BillOccurrenceEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "billId" to billId,
    "dueDate" to dueDate,
    "status" to status,
    "paidAt" to paidAt,
    "paidAmountMinor" to paidAmountMinor,
    "recordId" to recordId,
    "snoozedUntil" to snoozedUntil,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,

)

fun BillOccurrenceEntityFromBackupRow(row: BackupRow): BillOccurrenceEntity = BillOccurrenceEntity(
    id = BackupRowReader.reqString(row, "id"),
    billId = BackupRowReader.reqString(row, "billId"),
    dueDate = BackupRowReader.reqLong(row, "dueDate"),
    status = if (row["status"] != null) BackupRowReader.reqString(row, "status") else "UPCOMING", // UPCOMING, PAID, SKIPPED (DUE/OVERDUE derived,
    paidAt = BackupRowReader.optLong(row, "paidAt"),
    paidAmountMinor = BackupRowReader.optLong(row, "paidAmountMinor"),
    recordId = BackupRowReader.optString(row, "recordId"),
    snoozedUntil = BackupRowReader.optLong(row, "snoozedUntil"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,

)

fun PlannedPaymentEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "type" to type,
    "walletId" to walletId,
    "toWalletId" to toWalletId,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "categoryId" to categoryId,
    "note" to note,
    "frequency" to frequency,
    "customIntervalDays" to customIntervalDays,
    "firstDueDate" to firstDueDate,
    "nextDueDate" to nextDueDate,
    "mode" to mode,
    "active" to active,
    "lastCreatedAt" to lastCreatedAt,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun PlannedPaymentEntityFromBackupRow(row: BackupRow): PlannedPaymentEntity = PlannedPaymentEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    type = if (row["type"] != null) BackupRowReader.reqString(row, "type") else "EXPENSE", // EXPENSE, INCOME, TRANSFER,
    walletId = BackupRowReader.reqString(row, "walletId"),
    toWalletId = BackupRowReader.optString(row, "toWalletId"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    frequency = if (row["frequency"] != null) BackupRowReader.reqString(row, "frequency") else "MONTHLY",
    customIntervalDays = BackupRowReader.optInt(row, "customIntervalDays"),
    firstDueDate = BackupRowReader.reqLong(row, "firstDueDate"),
    nextDueDate = BackupRowReader.reqLong(row, "nextDueDate"),
    mode = if (row["mode"] != null) BackupRowReader.reqString(row, "mode") else "ASK_CONFIRM", // AUTO_CREATE, ASK_CONFIRM,
    active = if (row["active"] != null) BackupRowReader.reqBool(row, "active") else true,
    lastCreatedAt = BackupRowReader.optLong(row, "lastCreatedAt"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun AppNotificationEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "type" to type,
    "title" to title,
    "body" to body,
    "deepLink" to deepLink,
    "dedupeKey" to dedupeKey,
    "read" to read,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun AppNotificationEntityFromBackupRow(row: BackupRow): AppNotificationEntity = AppNotificationEntity(
    id = BackupRowReader.reqString(row, "id"),
    type = BackupRowReader.reqString(row, "type"),
    title = BackupRowReader.reqString(row, "title"),
    body = BackupRowReader.reqString(row, "body"),
    deepLink = if (row["deepLink"] != null) BackupRowReader.reqString(row, "deepLink") else "home",
    dedupeKey = BackupRowReader.optString(row, "dedupeKey"),
    read = if (row["read"] != null) BackupRowReader.reqBool(row, "read") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun ContactEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "phone" to phone,
    "note" to note,
    "avatarUri" to avatarUri,
    "email" to email,
    "address" to address,
    "type" to type,
    "colorHex" to colorHex,
    "favorite" to favorite,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun ContactEntityFromBackupRow(row: BackupRow): ContactEntity = ContactEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    phone = BackupRowReader.optString(row, "phone"),
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    avatarUri = BackupRowReader.optString(row, "avatarUri"),
    email = BackupRowReader.optString(row, "email"),
    address = BackupRowReader.optString(row, "address") ?: "",
    type = BackupRowReader.optString(row, "type") ?: "PERSON",
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    favorite = if (row["favorite"] != null) BackupRowReader.reqBool(row, "favorite") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun CardProfileEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "walletId" to walletId,
    "creditLimitMinor" to creditLimitMinor,
    "currency" to currency,
    "billingDay" to billingDay,
    "dueDay" to dueDay,
    "minDuePercentX100" to minDuePercentX100,
    "minDueFloorMinor" to minDueFloorMinor,
    "feeType" to feeType,
    "feeValue" to feeValue,
    "lastStatementMinor" to lastStatementMinor,
    "statementDate" to statementDate,
    "currentDueMinor" to currentDueMinor,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun CardProfileEntityFromBackupRow(row: BackupRow): CardProfileEntity = CardProfileEntity(
    id = BackupRowReader.reqString(row, "id"),
    walletId = BackupRowReader.reqString(row, "walletId"),
    creditLimitMinor = BackupRowReader.reqLong(row, "creditLimitMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    billingDay = if (row["billingDay"] != null) BackupRowReader.reqInt(row, "billingDay") else 1,
    dueDay = if (row["dueDay"] != null) BackupRowReader.reqInt(row, "dueDay") else 15,
    minDuePercentX100 = if (row["minDuePercentX100"] != null) BackupRowReader.reqInt(row, "minDuePercentX100") else 500,
    minDueFloorMinor = if (row["minDueFloorMinor"] != null) BackupRowReader.reqLong(row, "minDueFloorMinor") else 0L,
    feeType = if (row["feeType"] != null) BackupRowReader.reqString(row, "feeType") else "NONE", // NONE, FIXED, PERCENT,
    feeValue = if (row["feeValue"] != null) BackupRowReader.reqLong(row, "feeValue") else 0L,
    lastStatementMinor = BackupRowReader.optLong(row, "lastStatementMinor"),
    statementDate = BackupRowReader.optLong(row, "statementDate"),
    currentDueMinor = BackupRowReader.optLong(row, "currentDueMinor"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun LoanEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "direction" to direction,
    "counterpartyName" to counterpartyName,
    "contactId" to contactId,
    "counterpartyType" to counterpartyType,
    "bankOrMfsName" to bankOrMfsName,
    "principalMinor" to principalMinor,
    "currency" to currency,
    "annualRatePercentX100" to annualRatePercentX100,
    "interestType" to interestType,
    "months" to months,
    "processingFeeMinor" to processingFeeMinor,
    "feeInFirstBill" to feeInFirstBill,
    "startDate" to startDate,
    "walletId" to walletId,
    "affectsWallet" to affectsWallet,
    "note" to note,
    "status" to status,
    "earlySettleFeePercentX100" to earlySettleFeePercentX100,
    "rebateUnearnedFlatInterest" to rebateUnearnedFlatInterest,
    "linkedEmiId" to linkedEmiId,
    "disbursedRecordId" to disbursedRecordId,
    "feeRecordId" to feeRecordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun LoanEntityFromBackupRow(row: BackupRow): LoanEntity = LoanEntity(
    id = BackupRowReader.reqString(row, "id"),
    direction = BackupRowReader.reqString(row, "direction"),
    counterpartyName = BackupRowReader.reqString(row, "counterpartyName"),
    contactId = BackupRowReader.optString(row, "contactId"),
    counterpartyType = if (row["counterpartyType"] != null) BackupRowReader.reqString(row, "counterpartyType") else "PERSON", // PERSON, SHOP, BANK, MFS,
    bankOrMfsName = BackupRowReader.optString(row, "bankOrMfsName"),
    principalMinor = BackupRowReader.reqLong(row, "principalMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    annualRatePercentX100 = if (row["annualRatePercentX100"] != null) BackupRowReader.reqInt(row, "annualRatePercentX100") else 0,
    interestType = if (row["interestType"] != null) BackupRowReader.reqString(row, "interestType") else "NONE", // NONE, FLAT, REDUCING,
    months = if (row["months"] != null) BackupRowReader.reqInt(row, "months") else 0,
    processingFeeMinor = if (row["processingFeeMinor"] != null) BackupRowReader.reqLong(row, "processingFeeMinor") else 0L,
    feeInFirstBill = if (row["feeInFirstBill"] != null) BackupRowReader.reqBool(row, "feeInFirstBill") else false,
    startDate = BackupRowReader.reqLong(row, "startDate"),
    walletId = BackupRowReader.optString(row, "walletId"),
    affectsWallet = if (row["affectsWallet"] != null) BackupRowReader.reqBool(row, "affectsWallet") else true,
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    status = if (row["status"] != null) BackupRowReader.reqString(row, "status") else "ACTIVE", // ACTIVE, PAID, SETTLED,
    earlySettleFeePercentX100 = if (row["earlySettleFeePercentX100"] != null) BackupRowReader.reqInt(row, "earlySettleFeePercentX100") else 0,
    rebateUnearnedFlatInterest = if (row["rebateUnearnedFlatInterest"] != null) BackupRowReader.reqBool(row, "rebateUnearnedFlatInterest") else false,
    linkedEmiId = BackupRowReader.optString(row, "linkedEmiId"),
    disbursedRecordId = BackupRowReader.optString(row, "disbursedRecordId"),
    feeRecordId = BackupRowReader.optString(row, "feeRecordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun LoanPaymentEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "loanId" to loanId,
    "kind" to kind,
    "dateTime" to dateTime,
    "amountMinor" to amountMinor,
    "principalPartMinor" to principalPartMinor,
    "interestPartMinor" to interestPartMinor,
    "feePartMinor" to feePartMinor,
    "walletId" to walletId,
    "recordIds" to recordIds,
    "note" to note,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun LoanPaymentEntityFromBackupRow(row: BackupRow): LoanPaymentEntity = LoanPaymentEntity(
    id = BackupRowReader.reqString(row, "id"),
    loanId = BackupRowReader.reqString(row, "loanId"),
    kind = if (row["kind"] != null) BackupRowReader.reqString(row, "kind") else "PAYMENT", // PAYMENT, ADD_MORE, SETTLEMENT,
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    principalPartMinor = if (row["principalPartMinor"] != null) BackupRowReader.reqLong(row, "principalPartMinor") else 0L,
    interestPartMinor = if (row["interestPartMinor"] != null) BackupRowReader.reqLong(row, "interestPartMinor") else 0L,
    feePartMinor = if (row["feePartMinor"] != null) BackupRowReader.reqLong(row, "feePartMinor") else 0L,
    walletId = BackupRowReader.optString(row, "walletId"),
    recordIds = if (row["recordIds"] != null) BackupRowReader.reqString(row, "recordIds") else "",
    note = if (row["note"] != null) BackupRowReader.reqString(row, "note") else "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun EmiPlanEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "planName" to planName,
    "cardWalletId" to cardWalletId,
    "walletId" to walletId,
    "totalAmountMinor" to totalAmountMinor,
    "currency" to currency,
    "tenureMonths" to tenureMonths,
    "annualRatePercentX100" to annualRatePercentX100,
    "interestType" to interestType,
    "processingFeeMinor" to processingFeeMinor,
    "feeInFirstBill" to feeInFirstBill,
    "monthlyEmiMinor" to monthlyEmiMinor,
    "sourceRecordId" to sourceRecordId,
    "sourceType" to sourceType,
    "conversionRecordId" to conversionRecordId,
    "feeRecordId" to feeRecordId,
    "startDate" to startDate,
    "status" to status,
    "earlySettleFeePercentX100" to earlySettleFeePercentX100,
    "closedAt" to closedAt,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId,
)

fun EmiPlanEntityFromBackupRow(row: BackupRow): EmiPlanEntity = EmiPlanEntity(
    id = BackupRowReader.reqString(row, "id"),
    planName = BackupRowReader.reqString(row, "planName"),
    cardWalletId = BackupRowReader.optString(row, "cardWalletId"),
    walletId = BackupRowReader.optString(row, "walletId"),
    totalAmountMinor = BackupRowReader.reqLong(row, "totalAmountMinor"),
    currency = BackupRowReader.reqString(row, "currency"),
    tenureMonths = BackupRowReader.reqInt(row, "tenureMonths"),
    annualRatePercentX100 = if (row["annualRatePercentX100"] != null) BackupRowReader.reqInt(row, "annualRatePercentX100") else 0,
    interestType = if (row["interestType"] != null) BackupRowReader.reqString(row, "interestType") else "REDUCING", // FLAT, REDUCING,
    processingFeeMinor = if (row["processingFeeMinor"] != null) BackupRowReader.reqLong(row, "processingFeeMinor") else 0L,
    feeInFirstBill = if (row["feeInFirstBill"] != null) BackupRowReader.reqBool(row, "feeInFirstBill") else false,
    monthlyEmiMinor = if (row["monthlyEmiMinor"] != null) BackupRowReader.reqLong(row, "monthlyEmiMinor") else 0L,
    sourceRecordId = BackupRowReader.optString(row, "sourceRecordId"),
    sourceType = if (row["sourceType"] != null) BackupRowReader.reqString(row, "sourceType") else "MANUAL", // MANUAL, CARD,
    conversionRecordId = BackupRowReader.optString(row, "conversionRecordId"),
    feeRecordId = BackupRowReader.optString(row, "feeRecordId"),
    startDate = BackupRowReader.reqLong(row, "startDate"),
    status = if (row["status"] != null) BackupRowReader.reqString(row, "status") else "ACTIVE", // ACTIVE, CLOSED, SETTLED_EARLY,
    earlySettleFeePercentX100 = if (row["earlySettleFeePercentX100"] != null) BackupRowReader.reqInt(row, "earlySettleFeePercentX100") else 0,
    closedAt = BackupRowReader.optLong(row, "closedAt"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun EmiInstallmentEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "planId" to planId,
    "no" to no,
    "dueDate" to dueDate,
    "principalMinor" to principalMinor,
    "interestMinor" to interestMinor,
    "feeMinor" to feeMinor,
    "status" to status,
    "paidAt" to paidAt,
    "recordIds" to recordIds,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun EmiInstallmentEntityFromBackupRow(row: BackupRow): EmiInstallmentEntity = EmiInstallmentEntity(
    id = BackupRowReader.reqString(row, "id"),
    planId = BackupRowReader.reqString(row, "planId"),
    no = BackupRowReader.reqInt(row, "no"),
    dueDate = BackupRowReader.reqLong(row, "dueDate"),
    principalMinor = BackupRowReader.reqLong(row, "principalMinor"),
    interestMinor = BackupRowReader.reqLong(row, "interestMinor"),
    feeMinor = if (row["feeMinor"] != null) BackupRowReader.reqLong(row, "feeMinor") else 0L,
    status = if (row["status"] != null) BackupRowReader.reqString(row, "status") else "UPCOMING", // UPCOMING, PAID, CANCELLED,
    paidAt = BackupRowReader.optLong(row, "paidAt"),
    recordIds = if (row["recordIds"] != null) BackupRowReader.reqString(row, "recordIds") else "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun ImportBatchEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "sourceName" to sourceName,
    "recordCount" to recordCount,
    "skippedCount" to skippedCount,
    "undoneAt" to undoneAt,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
)

fun ImportBatchEntityFromBackupRow(row: BackupRow): ImportBatchEntity = ImportBatchEntity(
    id = BackupRowReader.reqString(row, "id"),
    sourceName = BackupRowReader.reqString(row, "sourceName"),
    recordCount = BackupRowReader.reqInt(row, "recordCount"),
    skippedCount = if (row["skippedCount"] != null) BackupRowReader.reqInt(row, "skippedCount") else 0,
    undoneAt = BackupRowReader.optLong(row, "undoneAt"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = if (row["syncState"] != null) BackupRowReader.reqInt(row, "syncState") else 0,
    rev = if (row["rev"] != null) BackupRowReader.reqInt(row, "rev") else 1,
)

fun AppMetaEntity.toBackupRow(): BackupRow = mapOf(
    "key" to key,
    "value" to value,
    "updatedAt" to updatedAt,
)

fun AppMetaEntityFromBackupRow(row: BackupRow): AppMetaEntity = AppMetaEntity(
    key = BackupRowReader.reqString(row, "key"),
    value = BackupRowReader.reqString(row, "value"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
)

fun AiMessageEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id, "role" to role, "text" to text, "source" to source,
    "feedback" to feedback, "feedbackReason" to feedbackReason,
    "createdAt" to createdAt, "updatedAt" to updatedAt,
    "deletedAt" to deletedAt, "syncState" to syncState, "rev" to rev
)

fun AiMessageEntityFromBackupRow(row: BackupRow): AiMessageEntity =
    AiMessageEntity(
        id = BackupRowReader.reqString(row, "id"),
        role = BackupRowReader.reqString(row, "role"),
        text = BackupRowReader.reqString(row, "text"),
        source = BackupRowReader.optString(row, "source") ?: "NONE",
        feedback = BackupRowReader.optString(row, "feedback") ?: "NONE",
        feedbackReason = BackupRowReader.optString(row, "feedbackReason"),
        createdAt = BackupRowReader.reqLong(row, "createdAt"),
        updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
        deletedAt = BackupRowReader.optLong(row, "deletedAt"),
        syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
        rev = BackupRowReader.optInt(row, "rev") ?: 1
    )

fun InsightSnapshotEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id, "kind" to kind, "periodStart" to periodStart,
    "periodEnd" to periodEnd, "json" to json,
    "createdAt" to createdAt, "updatedAt" to updatedAt,
    "deletedAt" to deletedAt, "syncState" to syncState, "rev" to rev
)

fun InsightSnapshotEntityFromBackupRow(row: BackupRow): InsightSnapshotEntity =
    InsightSnapshotEntity(
        id = BackupRowReader.reqString(row, "id"),
        kind = BackupRowReader.reqString(row, "kind"),
        periodStart = BackupRowReader.reqLong(row, "periodStart"),
        periodEnd = BackupRowReader.reqLong(row, "periodEnd"),
        json = BackupRowReader.reqString(row, "json"),
        createdAt = BackupRowReader.reqLong(row, "createdAt"),
        updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
        deletedAt = BackupRowReader.optLong(row, "deletedAt"),
        syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
        rev = BackupRowReader.optInt(row, "rev") ?: 1
    )

// ---- M10 backup mapping ----

fun ConsumableItemEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "key" to key,
    "name" to name,
    "nameBn" to nameBn,
    "unit" to unit,
    "unitPriceMinor" to unitPriceMinor,
    "currency" to currency,
    "dailyLimitMilli" to dailyLimitMilli,
    "monthlyLimitMilli" to monthlyLimitMilli,
    "walletId" to walletId,
    "categoryId" to categoryId,
    "shopName" to shopName,
    "enabled" to enabled,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun ConsumableItemEntityFromBackupRow(row: BackupRow): ConsumableItemEntity = ConsumableItemEntity(
    id = BackupRowReader.reqString(row, "id"),
    key = BackupRowReader.reqString(row, "key"),
    name = BackupRowReader.reqString(row, "name"),
    nameBn = BackupRowReader.optString(row, "nameBn"),
    unit = BackupRowReader.optString(row, "unit") ?: "PCS",
    unitPriceMinor = BackupRowReader.optLong(row, "unitPriceMinor") ?: 0L,
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    dailyLimitMilli = BackupRowReader.optLong(row, "dailyLimitMilli"),
    monthlyLimitMilli = BackupRowReader.optLong(row, "monthlyLimitMilli"),
    walletId = BackupRowReader.optString(row, "walletId"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    shopName = BackupRowReader.optString(row, "shopName") ?: "",
    enabled = if (row["enabled"] != null) BackupRowReader.reqBool(row, "enabled") else true,
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun ConsumableLogEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "itemId" to itemId,
    "quantityMilli" to quantityMilli,
    "unitPriceMinor" to unitPriceMinor,
    "totalMinor" to totalMinor,
    "currency" to currency,
    "dateTime" to dateTime,
    "walletId" to walletId,
    "categoryId" to categoryId,
    "recordId" to recordId,
    "batched" to batched,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun ConsumableLogEntityFromBackupRow(row: BackupRow): ConsumableLogEntity = ConsumableLogEntity(
    id = BackupRowReader.reqString(row, "id"),
    itemId = BackupRowReader.reqString(row, "itemId"),
    quantityMilli = BackupRowReader.reqLong(row, "quantityMilli"),
    unitPriceMinor = BackupRowReader.reqLong(row, "unitPriceMinor"),
    totalMinor = BackupRowReader.reqLong(row, "totalMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    walletId = BackupRowReader.optString(row, "walletId"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    recordId = BackupRowReader.optString(row, "recordId"),
    batched = if (row["batched"] != null) BackupRowReader.reqBool(row, "batched") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun InvestmentAccountEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "broker" to broker,
    "currency" to currency,
    "cashMinor" to cashMinor,
    "colorHex" to colorHex,
    "icon" to icon,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun InvestmentAccountEntityFromBackupRow(row: BackupRow): InvestmentAccountEntity = InvestmentAccountEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    broker = BackupRowReader.optString(row, "broker") ?: "",
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    cashMinor = BackupRowReader.optLong(row, "cashMinor") ?: 0L,
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    icon = BackupRowReader.optString(row, "icon") ?: "chart",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun HoldingEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "accountId" to accountId,
    "kind" to kind,
    "symbol" to symbol,
    "name" to name,
    "exchange" to exchange,
    "quantityMicro" to quantityMicro,
    "avgCostMinor" to avgCostMinor,
    "lastPriceMinor" to lastPriceMinor,
    "lastPriceAt" to lastPriceAt,
    "note" to note,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun HoldingEntityFromBackupRow(row: BackupRow): HoldingEntity = HoldingEntity(
    id = BackupRowReader.reqString(row, "id"),
    accountId = BackupRowReader.reqString(row, "accountId"),
    kind = BackupRowReader.optString(row, "kind") ?: "STOCK",
    symbol = BackupRowReader.reqString(row, "symbol"),
    name = BackupRowReader.optString(row, "name") ?: "",
    exchange = BackupRowReader.optString(row, "exchange") ?: "",
    quantityMicro = BackupRowReader.reqLong(row, "quantityMicro"),
    avgCostMinor = BackupRowReader.reqLong(row, "avgCostMinor"),
    lastPriceMinor = BackupRowReader.optLong(row, "lastPriceMinor"),
    lastPriceAt = BackupRowReader.optLong(row, "lastPriceAt"),
    note = BackupRowReader.optString(row, "note") ?: "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun ShoppingListEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "colorHex" to colorHex,
    "archived" to archived,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun ShoppingListEntityFromBackupRow(row: BackupRow): ShoppingListEntity = ShoppingListEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    archived = if (row["archived"] != null) BackupRowReader.reqBool(row, "archived") else false,
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun ShoppingItemEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "listId" to listId,
    "name" to name,
    "quantityMilli" to quantityMilli,
    "unit" to unit,
    "estPriceMinor" to estPriceMinor,
    "checked" to checked,
    "convertedRecordId" to convertedRecordId,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun ShoppingItemEntityFromBackupRow(row: BackupRow): ShoppingItemEntity = ShoppingItemEntity(
    id = BackupRowReader.reqString(row, "id"),
    listId = BackupRowReader.reqString(row, "listId"),
    name = BackupRowReader.reqString(row, "name"),
    quantityMilli = BackupRowReader.optLong(row, "quantityMilli") ?: 1000L,
    unit = BackupRowReader.optString(row, "unit") ?: "",
    estPriceMinor = BackupRowReader.optLong(row, "estPriceMinor") ?: 0L,
    checked = if (row["checked"] != null) BackupRowReader.reqBool(row, "checked") else false,
    convertedRecordId = BackupRowReader.optString(row, "convertedRecordId"),
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun InvoiceEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "number" to number,
    "contactId" to contactId,
    "clientName" to clientName,
    "currency" to currency,
    "issueDate" to issueDate,
    "dueDate" to dueDate,
    "taxPercentX100" to taxPercentX100,
    "discountMinor" to discountMinor,
    "paidMinor" to paidMinor,
    "status" to status,
    "notes" to notes,
    "walletId" to walletId,
    "paidRecordId" to paidRecordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun InvoiceEntityFromBackupRow(row: BackupRow): InvoiceEntity = InvoiceEntity(
    id = BackupRowReader.reqString(row, "id"),
    number = BackupRowReader.reqString(row, "number"),
    contactId = BackupRowReader.optString(row, "contactId"),
    clientName = BackupRowReader.optString(row, "clientName") ?: "",
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    issueDate = BackupRowReader.reqLong(row, "issueDate"),
    dueDate = BackupRowReader.optLong(row, "dueDate"),
    taxPercentX100 = BackupRowReader.optInt(row, "taxPercentX100") ?: 0,
    discountMinor = BackupRowReader.optLong(row, "discountMinor") ?: 0L,
    paidMinor = BackupRowReader.optLong(row, "paidMinor") ?: 0L,
    status = BackupRowReader.optString(row, "status") ?: "DRAFT",
    notes = BackupRowReader.optString(row, "notes") ?: "",
    walletId = BackupRowReader.optString(row, "walletId"),
    paidRecordId = BackupRowReader.optString(row, "paidRecordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun InvoiceItemEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "invoiceId" to invoiceId,
    "description" to description,
    "quantityMilli" to quantityMilli,
    "rateMinor" to rateMinor,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun InvoiceItemEntityFromBackupRow(row: BackupRow): InvoiceItemEntity = InvoiceItemEntity(
    id = BackupRowReader.reqString(row, "id"),
    invoiceId = BackupRowReader.reqString(row, "invoiceId"),
    description = BackupRowReader.reqString(row, "description"),
    quantityMilli = BackupRowReader.optLong(row, "quantityMilli") ?: 1000L,
    rateMinor = BackupRowReader.optLong(row, "rateMinor") ?: 0L,
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun OrderEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "title" to title,
    "contactId" to contactId,
    "supplierName" to supplierName,
    "status" to status,
    "expectedDate" to expectedDate,
    "currency" to currency,
    "notes" to notes,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun OrderEntityFromBackupRow(row: BackupRow): OrderEntity = OrderEntity(
    id = BackupRowReader.reqString(row, "id"),
    title = BackupRowReader.reqString(row, "title"),
    contactId = BackupRowReader.optString(row, "contactId"),
    supplierName = BackupRowReader.optString(row, "supplierName") ?: "",
    status = BackupRowReader.optString(row, "status") ?: "PENDING",
    expectedDate = BackupRowReader.optLong(row, "expectedDate"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    notes = BackupRowReader.optString(row, "notes") ?: "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun OrderItemEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "orderId" to orderId,
    "description" to description,
    "quantityMilli" to quantityMilli,
    "rateMinor" to rateMinor,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun OrderItemEntityFromBackupRow(row: BackupRow): OrderItemEntity = OrderItemEntity(
    id = BackupRowReader.reqString(row, "id"),
    orderId = BackupRowReader.reqString(row, "orderId"),
    description = BackupRowReader.reqString(row, "description"),
    quantityMilli = BackupRowReader.optLong(row, "quantityMilli") ?: 1000L,
    rateMinor = BackupRowReader.optLong(row, "rateMinor") ?: 0L,
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun LoyaltyCardEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "storeName" to storeName,
    "cardNumber" to cardNumber,
    "barcodeFormat" to barcodeFormat,
    "colorHex" to colorHex,
    "note" to note,
    "favorite" to favorite,
    "sortOrder" to sortOrder,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun LoyaltyCardEntityFromBackupRow(row: BackupRow): LoyaltyCardEntity = LoyaltyCardEntity(
    id = BackupRowReader.reqString(row, "id"),
    storeName = BackupRowReader.reqString(row, "storeName"),
    cardNumber = BackupRowReader.reqString(row, "cardNumber"),
    barcodeFormat = BackupRowReader.optString(row, "barcodeFormat") ?: "CODE128",
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    note = BackupRowReader.optString(row, "note") ?: "",
    favorite = if (row["favorite"] != null) BackupRowReader.reqBool(row, "favorite") else false,
    sortOrder = BackupRowReader.optInt(row, "sortOrder") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun ReceiptEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "recordId" to recordId,
    "fileName" to fileName,
    "mimeType" to mimeType,
    "sizeBytes" to sizeBytes,
    "width" to width,
    "height" to height,
    "merchant" to merchant,
    "note" to note,
    "ocrJson" to ocrJson,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun ReceiptEntityFromBackupRow(row: BackupRow): ReceiptEntity = ReceiptEntity(
    id = BackupRowReader.reqString(row, "id"),
    recordId = BackupRowReader.optString(row, "recordId"),
    fileName = BackupRowReader.reqString(row, "fileName"),
    mimeType = BackupRowReader.optString(row, "mimeType") ?: "image/jpeg",
    sizeBytes = BackupRowReader.optLong(row, "sizeBytes") ?: 0L,
    width = BackupRowReader.optInt(row, "width") ?: 0,
    height = BackupRowReader.optInt(row, "height") ?: 0,
    merchant = BackupRowReader.optString(row, "merchant") ?: "",
    note = BackupRowReader.optString(row, "note") ?: "",
    ocrJson = BackupRowReader.optString(row, "ocrJson"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun PlaceEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "address" to address,
    "note" to note,
    "icon" to icon,
    "colorHex" to colorHex,
    "favorite" to favorite,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun PlaceEntityFromBackupRow(row: BackupRow): PlaceEntity = PlaceEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    address = BackupRowReader.optString(row, "address") ?: "",
    note = BackupRowReader.optString(row, "note") ?: "",
    icon = BackupRowReader.optString(row, "icon") ?: "home",
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    favorite = if (row["favorite"] != null) BackupRowReader.reqBool(row, "favorite") else false,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun PayTrackAppEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "packageName" to packageName,
    "appName" to appName,
    "enabled" to enabled,
    "autoCreate" to autoCreate,
    "autoCreateMaxMinor" to autoCreateMaxMinor,
    "walletId" to walletId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun PayTrackAppEntityFromBackupRow(row: BackupRow): PayTrackAppEntity = PayTrackAppEntity(
    id = BackupRowReader.reqString(row, "id"),
    packageName = BackupRowReader.optString(row, "packageName") ?: "",
    appName = BackupRowReader.optString(row, "appName") ?: "",
    enabled = if (row["enabled"] == null) true else BackupRowReader.reqBool(row, "enabled"),
    autoCreate = if (row["autoCreate"] == null) false else BackupRowReader.reqBool(row, "autoCreate"),
    autoCreateMaxMinor = BackupRowReader.optLong(row, "autoCreateMaxMinor"),
    walletId = BackupRowReader.optString(row, "walletId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun PendingRecordEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "packageName" to packageName,
    "appName" to appName,
    "type" to type,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "merchant" to merchant,
    "categoryHint" to categoryHint,
    "walletHint" to walletHint,
    "walletId" to walletId,
    "categoryId" to categoryId,
    "note" to note,
    "snippet" to snippet,
    "dedupeHash" to dedupeHash,
    "status" to status,
    "recordId" to recordId,
    "notificationTime" to notificationTime,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun PendingRecordEntityFromBackupRow(row: BackupRow): PendingRecordEntity = PendingRecordEntity(
    id = BackupRowReader.reqString(row, "id"),
    packageName = BackupRowReader.optString(row, "packageName") ?: "",
    appName = BackupRowReader.optString(row, "appName") ?: "",
    type = BackupRowReader.optString(row, "type") ?: "",
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    merchant = BackupRowReader.optString(row, "merchant") ?: "",
    categoryHint = BackupRowReader.optString(row, "categoryHint") ?: "",
    walletHint = BackupRowReader.optString(row, "walletHint") ?: "",
    walletId = BackupRowReader.optString(row, "walletId"),
    categoryId = BackupRowReader.optString(row, "categoryId"),
    note = BackupRowReader.optString(row, "note") ?: "",
    snippet = BackupRowReader.optString(row, "snippet") ?: "",
    dedupeHash = BackupRowReader.optString(row, "dedupeHash") ?: "",
    status = BackupRowReader.optString(row, "status") ?: "PENDING",
    recordId = BackupRowReader.optString(row, "recordId"),
    notificationTime = BackupRowReader.reqLong(row, "notificationTime"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun MagicRuleEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "enabled" to enabled,
    "priority" to priority,
    "conditionType" to conditionType,
    "conditionCategoryId" to conditionCategoryId,
    "conditionWalletId" to conditionWalletId,
    "amountOp" to amountOp,
    "amountMinMinor" to amountMinMinor,
    "amountMaxMinor" to amountMaxMinor,
    "noteContains" to noteContains,
    "payeeContains" to payeeContains,
    "actionCategoryId" to actionCategoryId,
    "actionLabelId" to actionLabelId,
    "actionNoteAppend" to actionNoteAppend,
    "actionWalletId" to actionWalletId,
    "actionGoalId" to actionGoalId,
    "actionGoalPercentX100" to actionGoalPercentX100,
    "lastAppliedAt" to lastAppliedAt,
    "applyCount" to applyCount,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun MagicRuleEntityFromBackupRow(row: BackupRow): MagicRuleEntity = MagicRuleEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.optString(row, "name") ?: "",
    enabled = if (row["enabled"] == null) true else BackupRowReader.reqBool(row, "enabled"),
    priority = BackupRowReader.optInt(row, "priority") ?: 100,
    conditionType = BackupRowReader.optString(row, "conditionType"),
    conditionCategoryId = BackupRowReader.optString(row, "conditionCategoryId"),
    conditionWalletId = BackupRowReader.optString(row, "conditionWalletId"),
    amountOp = BackupRowReader.optString(row, "amountOp") ?: "ANY",
    amountMinMinor = BackupRowReader.optLong(row, "amountMinMinor"),
    amountMaxMinor = BackupRowReader.optLong(row, "amountMaxMinor"),
    noteContains = BackupRowReader.optString(row, "noteContains") ?: "",
    payeeContains = BackupRowReader.optString(row, "payeeContains") ?: "",
    actionCategoryId = BackupRowReader.optString(row, "actionCategoryId"),
    actionLabelId = BackupRowReader.optString(row, "actionLabelId"),
    actionNoteAppend = BackupRowReader.optString(row, "actionNoteAppend") ?: "",
    actionWalletId = BackupRowReader.optString(row, "actionWalletId"),
    actionGoalId = BackupRowReader.optString(row, "actionGoalId"),
    actionGoalPercentX100 = BackupRowReader.optInt(row, "actionGoalPercentX100"),
    lastAppliedAt = BackupRowReader.optLong(row, "lastAppliedAt"),
    applyCount = BackupRowReader.optInt(row, "applyCount") ?: 0,
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun BankReconciliationEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "providerName" to providerName,
    "walletId" to walletId,
    "bankBalanceMinor" to bankBalanceMinor,
    "appBalanceMinor" to appBalanceMinor,
    "diffMinor" to diffMinor,
    "currency" to currency,
    "adjustmentRecordId" to adjustmentRecordId,
    "note" to note,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun BankReconciliationEntityFromBackupRow(row: BackupRow): BankReconciliationEntity = BankReconciliationEntity(
    id = BackupRowReader.reqString(row, "id"),
    providerName = BackupRowReader.optString(row, "providerName") ?: "",
    walletId = BackupRowReader.optString(row, "walletId") ?: "",
    bankBalanceMinor = BackupRowReader.reqLong(row, "bankBalanceMinor"),
    appBalanceMinor = BackupRowReader.reqLong(row, "appBalanceMinor"),
    diffMinor = BackupRowReader.reqLong(row, "diffMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    adjustmentRecordId = BackupRowReader.optString(row, "adjustmentRecordId"),
    note = BackupRowReader.optString(row, "note") ?: "",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun GroupEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "currency" to currency,
    "colorHex" to colorHex,
    "note" to note,
    "archived" to archived,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun GroupEntityFromBackupRow(row: BackupRow): GroupEntity = GroupEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.optString(row, "name") ?: "",
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    colorHex = BackupRowReader.optString(row, "colorHex") ?: "#0F6B5B",
    note = BackupRowReader.optString(row, "note") ?: "",
    archived = if (row["archived"] == null) false else BackupRowReader.reqBool(row, "archived"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun GroupMemberEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "groupId" to groupId,
    "contactId" to contactId,
    "name" to name,
    "isSelf" to isSelf,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun GroupMemberEntityFromBackupRow(row: BackupRow): GroupMemberEntity = GroupMemberEntity(
    id = BackupRowReader.reqString(row, "id"),
    groupId = BackupRowReader.optString(row, "groupId") ?: "",
    contactId = BackupRowReader.optString(row, "contactId"),
    name = BackupRowReader.optString(row, "name") ?: "",
    isSelf = if (row["isSelf"] == null) false else BackupRowReader.reqBool(row, "isSelf"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun GroupExpenseEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "groupId" to groupId,
    "title" to title,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "paidByMemberId" to paidByMemberId,
    "splitMode" to splitMode,
    "dateTime" to dateTime,
    "note" to note,
    "recordId" to recordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun GroupExpenseEntityFromBackupRow(row: BackupRow): GroupExpenseEntity = GroupExpenseEntity(
    id = BackupRowReader.reqString(row, "id"),
    groupId = BackupRowReader.optString(row, "groupId") ?: "",
    title = BackupRowReader.optString(row, "title") ?: "",
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    paidByMemberId = BackupRowReader.optString(row, "paidByMemberId") ?: "",
    splitMode = BackupRowReader.optString(row, "splitMode") ?: "EQUAL",
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    note = BackupRowReader.optString(row, "note") ?: "",
    recordId = BackupRowReader.optString(row, "recordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun GroupExpenseShareEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "expenseId" to expenseId,
    "memberId" to memberId,
    "amountMinor" to amountMinor,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun GroupExpenseShareEntityFromBackupRow(row: BackupRow): GroupExpenseShareEntity = GroupExpenseShareEntity(
    id = BackupRowReader.reqString(row, "id"),
    expenseId = BackupRowReader.optString(row, "expenseId") ?: "",
    memberId = BackupRowReader.optString(row, "memberId") ?: "",
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)

fun GroupSettlementEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "groupId" to groupId,
    "fromMemberId" to fromMemberId,
    "toMemberId" to toMemberId,
    "amountMinor" to amountMinor,
    "currency" to currency,
    "dateTime" to dateTime,
    "note" to note,
    "recordId" to recordId,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev
)

fun GroupSettlementEntityFromBackupRow(row: BackupRow): GroupSettlementEntity = GroupSettlementEntity(
    id = BackupRowReader.reqString(row, "id"),
    groupId = BackupRowReader.optString(row, "groupId") ?: "",
    fromMemberId = BackupRowReader.optString(row, "fromMemberId") ?: "",
    toMemberId = BackupRowReader.optString(row, "toMemberId") ?: "",
    amountMinor = BackupRowReader.reqLong(row, "amountMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    dateTime = BackupRowReader.reqLong(row, "dateTime"),
    note = BackupRowReader.optString(row, "note") ?: "",
    recordId = BackupRowReader.optString(row, "recordId"),
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1
)


fun WarrantyEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "productName" to productName,
    "brandModel" to brandModel,
    "shopName" to shopName,
    "purchaseDate" to purchaseDate,
    "warrantyMonths" to warrantyMonths,
    "priceMinor" to priceMinor,
    "currency" to currency,
    "serialNumber" to serialNumber,
    "note" to note,
    "photoFileName" to photoFileName,
    "recordId" to recordId,
    "reminderEnabled" to reminderEnabled,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt,
    "deletedAt" to deletedAt,
    "syncState" to syncState,
    "rev" to rev,
    "profileId" to profileId
)

fun WarrantyEntityFromBackupRow(row: BackupRow): WarrantyEntity = WarrantyEntity(
    id = BackupRowReader.reqString(row, "id"),
    productName = BackupRowReader.reqString(row, "productName"),
    brandModel = BackupRowReader.optString(row, "brandModel") ?: "",
    shopName = BackupRowReader.optString(row, "shopName") ?: "",
    purchaseDate = BackupRowReader.reqLong(row, "purchaseDate"),
    warrantyMonths = BackupRowReader.reqInt(row, "warrantyMonths"),
    priceMinor = BackupRowReader.optLong(row, "priceMinor"),
    currency = BackupRowReader.optString(row, "currency") ?: "BDT",
    serialNumber = BackupRowReader.optString(row, "serialNumber") ?: "",
    note = BackupRowReader.optString(row, "note") ?: "",
    photoFileName = BackupRowReader.optString(row, "photoFileName"),
    recordId = BackupRowReader.optString(row, "recordId"),
    reminderEnabled = if (row["reminderEnabled"] != null) {
        BackupRowReader.reqBool(row, "reminderEnabled")
    } else {
        true
    },
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt"),
    deletedAt = BackupRowReader.optLong(row, "deletedAt"),
    syncState = BackupRowReader.optInt(row, "syncState") ?: 0,
    rev = BackupRowReader.optInt(row, "rev") ?: 1,
    profileId = BackupRowReader.optString(row, "profileId")
        ?.takeIf { it.isNotBlank() } ?: "personal"
)

fun ProfileEntity.toBackupRow(): BackupRow = mapOf(
    "id" to id,
    "name" to name,
    "type" to type,
    "icon" to icon,
    "color" to color,
    "createdAt" to createdAt,
    "updatedAt" to updatedAt
)

fun ProfileEntityFromBackupRow(row: BackupRow): ProfileEntity = ProfileEntity(
    id = BackupRowReader.reqString(row, "id"),
    name = BackupRowReader.reqString(row, "name"),
    type = BackupRowReader.optString(row, "type")
        ?.takeIf { it.isNotBlank() } ?: "PERSONAL",
    icon = BackupRowReader.optString(row, "icon")
        ?.takeIf { it.isNotBlank() } ?: "person",
    color = BackupRowReader.optString(row, "color")
        ?.takeIf { it.isNotBlank() } ?: "#0F6B5B",
    createdAt = BackupRowReader.reqLong(row, "createdAt"),
    updatedAt = BackupRowReader.reqLong(row, "updatedAt")
)
