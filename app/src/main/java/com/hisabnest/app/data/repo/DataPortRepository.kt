package com.hisabnest.app.data.repo

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.room.withTransaction
import com.hisabnest.app.R
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.AppNotificationEntity
import com.hisabnest.app.data.local.BackupRow
import com.hisabnest.app.data.local.BackupSchema
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.ImportBatchEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.local.toBackupRow
import com.hisabnest.app.data.prefs.SecureStore
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.domain.BackupCrypto
import com.hisabnest.app.domain.CsvFormat
import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.ImportDateFormat
import com.hisabnest.app.domain.ImportFileKind
import com.hisabnest.app.domain.ImportFileType
import com.hisabnest.app.domain.ImportParse
import com.hisabnest.app.domain.JsonMini
import com.hisabnest.app.domain.PdfStatementRow
import com.hisabnest.app.domain.XlsxFormat
import com.hisabnest.app.notifications.Notifier
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class ExportFormat { PDF, CSV, XLSX, JSON }

data class ExportFilter(
    val fromMillis: Long,
    val toExclusiveMillis: Long,
    val walletIds: Set<String> = emptySet(),
    val categoryIds: Set<String> = emptySet()
)

data class ExportEntry(
    val recordId: String,
    val dateTime: Long,
    val walletId: String,
    val walletName: String,
    val type: String,
    val categoryName: String,
    val description: String,
    val payee: String,
    val debitMinor: Long,
    val creditMinor: Long,
    val amountMinor: Long,
    val currency: String,
    val runningBalanceMinor: Long,
    val note: String
)

data class WalletExportSummary(
    val walletId: String,
    val walletName: String,
    val currency: String,
    val openingMinor: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val closingMinor: Long
)

data class ExportSummary(
    val entries: List<ExportEntry>,
    val wallets: List<WalletExportSummary>,
    val incomeByCurrency: Map<String, Long>,
    val expenseByCurrency: Map<String, Long>
)

enum class BackupError {
    NOT_BACKUP, UNSUPPORTED_VERSION, WRONG_PASSWORD, CORRUPT, INVALID_SCHEMA,
    PASSWORD_REQUIRED
}

class BackupException(val error: BackupError, message: String) :
    Exception(message)

data class ParsedBackup(
    val createdAt: Long,
    val encrypted: Boolean,
    val counts: Map<String, Int>,
    val tables: Map<String, List<BackupRow>>,
    val settings: Map<String, Any?>,
    /** M10 receipt image files carried inside the backup. */
    val attachments: List<BackupAttachment> = emptyList()
)

/** One receipt image inside a backup file (M10, kit 5.14). */
class BackupAttachment(
    val receiptId: String,
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

data class ImportTable(
    val sourceName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    /** Bank statement (PDF/photo): rows already parsed, wallet
     *  still to be chosen, delimiter does not apply. */
    val statement: Boolean = false
)

data class ImportMapping(
    val dateColumn: Int = -1,
    val amountColumn: Int = -1,
    val typeColumn: Int = -1,
    val categoryColumn: Int = -1,
    val walletColumn: Int = -1,
    val noteColumn: Int = -1,
    val payeeColumn: Int = -1,
    val delimiter: Char = ',',
    val dateFormat: ImportDateFormat = ImportDateFormat.AUTO,
    val hasHeader: Boolean = true
)

data class ImportRowResult(
    val rowIndex: Int,
    val dateMillis: Long?,
    val amountMinor: Long?,
    val type: String?,
    val walletName: String,
    val categoryName: String,
    val note: String,
    val payee: String,
    val duplicate: Boolean,
    val error: String?
) {
    val valid: Boolean get() = error == null && !duplicate
}

data class ImportAnalysis(
    val results: List<ImportRowResult>,
    val validCount: Int,
    val duplicateCount: Int,
    val errorCount: Int
)

enum class AutoBackupStatus {
    SUCCESS, DISABLED, NO_FOLDER, NO_PASSWORD, NOT_WIFI, FAILED
}

data class AutoBackupResult(
    val status: AutoBackupStatus,
    val countsText: String = ""
)

/**
 * M6 export / backup / restore / import (kit 5.22 + import wizard
 * 5.17). Files go through SAF or MediaStore only — no legacy storage
 * permission. Nothing is locked behind Pro in M6: the free-vs-Pro
 * decision is still open and waits for M12.
 */
@Singleton
class DataPortRepository @Inject constructor(
    private val db: AppDatabase,
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val secureStore: SecureStore,
    private val finance: FinanceRepository
) {

    // ------------------------------------------------------------ export

    suspend fun exportSummary(filter: ExportFilter): ExportSummary {
        val dao = db.backupDao()
        val wallets = dao.getAllWallets().filter { it.deletedAt == null }
        val categories = dao.getAllCategories()
        val contacts = dao.getAllContacts()
        val splits = dao.getAllRecord_splits().filter { it.deletedAt == null }
        val records = dao.getAllRecords()
            .filter { it.deletedAt == null && !it.isPending }
            .sortedWith(compareBy({ it.dateTime }, { it.createdAt }))

        val walletById = wallets.associateBy { it.id }
        val categoryById = categories.associateBy { it.id }
        val contactById = contacts.associateBy { it.id }
        val splitCategories = splits.groupBy { it.recordId }
            .mapValues { (_, items) -> items.map { it.categoryId }.toSet() }

        fun categoryMatches(record: RecordEntity): Boolean {
            if (filter.categoryIds.isEmpty()) return true
            if (record.categoryId in filter.categoryIds) return true
            if (record.subCategoryId in filter.categoryIds) return true
            return splitCategories[record.id]
                ?.any { it in filter.categoryIds } == true
        }

        fun categoryName(record: RecordEntity): String {
            val splitNames = splits.filter { it.recordId == record.id }
                .mapNotNull { categoryById[it.categoryId]?.name }
            if (splitNames.isNotEmpty()) return splitNames.joinToString(" + ")
            return categoryById[record.subCategoryId]?.name
                ?: categoryById[record.categoryId]?.name
                ?: ""
        }

        // Running balance per wallet over the full history, then filter.
        val running = wallets.associate { it.id to it.openingBalanceMinor }
            .toMutableMap()
        val openingAtPeriod = running.toMutableMap()
        // Closing balance is the balance at period end, not after any
        // records dated after the export period.
        val closingAtPeriod = running.toMutableMap()
        val entries = mutableListOf<ExportEntry>()
        val incomeByCurrency = mutableMapOf<String, Long>()
        val expenseByCurrency = mutableMapOf<String, Long>()
        val walletIncome = mutableMapOf<String, Long>()
        val walletExpense = mutableMapOf<String, Long>()

        for (record in records) {
            val inPeriod = record.dateTime >= filter.fromMillis &&
                record.dateTime < filter.toExclusiveMillis
            if (record.dateTime < filter.fromMillis) {
                // Opening balance at period start per wallet.
                applyEffect(running, record)
                openingAtPeriod.putAll(running)
                closingAtPeriod.putAll(running)
                continue
            }
            val effects = effectsOf(record)
            for ((walletId, delta) in effects) {
                running[walletId] = (running[walletId] ?: 0L) + delta
            }
            if (inPeriod) closingAtPeriod.putAll(running)
            if (!inPeriod || !categoryMatches(record)) continue

            if (record.type == "INCOME" &&
                (filter.walletIds.isEmpty() || record.walletId in filter.walletIds)
            ) {
                incomeByCurrency[record.currency] =
                    (incomeByCurrency[record.currency] ?: 0L) + record.amountMinor
                walletIncome[record.walletId] =
                    (walletIncome[record.walletId] ?: 0L) + record.amountMinor
            }
            if (record.type == "EXPENSE" &&
                (filter.walletIds.isEmpty() || record.walletId in filter.walletIds)
            ) {
                expenseByCurrency[record.currency] =
                    (expenseByCurrency[record.currency] ?: 0L) + record.amountMinor
                walletExpense[record.walletId] =
                    (walletExpense[record.walletId] ?: 0L) + record.amountMinor
            }

            for ((walletId, delta) in effects) {
                if (filter.walletIds.isNotEmpty() && walletId !in filter.walletIds) {
                    continue
                }
                val wallet = walletById[walletId] ?: continue
                val description = when {
                    record.note.isNotBlank() -> record.note
                    (record.source == "LOAN" ||
                        record.source == "LOAN_AI") &&
                        record.flowDirection == "OUT" -> "Loan out"
                    (record.source == "LOAN" ||
                        record.source == "LOAN_AI") &&
                        record.flowDirection == "IN" -> "Loan in"
                    record.type == "TRANSFER" && record.flowDirection == "OUT" ->
                        "Transfer out"
                    record.type == "TRANSFER" && record.flowDirection == "IN" ->
                        "Transfer in"
                    record.type == "TRANSFER" && walletId == record.walletId ->
                        "Transfer to " +
                            (walletById[record.toWalletId]?.name ?: "")
                    record.type == "TRANSFER" ->
                        "Transfer from " +
                            (walletById[record.walletId]?.name ?: "")
                    else -> categoryName(record)
                }
                entries += ExportEntry(
                    recordId = record.id,
                    dateTime = record.dateTime,
                    walletId = walletId,
                    walletName = wallet.name,
                    type = record.type,
                    categoryName = categoryName(record),
                    description = description,
                    payee = contactById[record.contactId]?.name ?: "",
                    debitMinor = if (delta < 0) -delta else 0L,
                    creditMinor = if (delta > 0) delta else 0L,
                    amountMinor = delta,
                    currency = wallet.currency,
                    runningBalanceMinor = running[walletId] ?: 0L,
                    note = record.note
                )
            }
        }

        val walletSummaries = wallets
            .filter { filter.walletIds.isEmpty() || it.id in filter.walletIds }
            .map { wallet ->
                WalletExportSummary(
                    walletId = wallet.id,
                    walletName = wallet.name,
                    currency = wallet.currency,
                    openingMinor = openingAtPeriod[wallet.id]
                        ?: wallet.openingBalanceMinor,
                    incomeMinor = walletIncome[wallet.id] ?: 0L,
                    expenseMinor = walletExpense[wallet.id] ?: 0L,
                    closingMinor = closingAtPeriod[wallet.id]
                        ?: wallet.openingBalanceMinor
                )
            }

        return ExportSummary(
            entries = entries.sortedWith(
                compareBy({ it.dateTime }, { it.walletName })
            ),
            wallets = walletSummaries,
            incomeByCurrency = incomeByCurrency,
            expenseByCurrency = expenseByCurrency
        )
    }

    /** Wallet balance effects of one record, mirroring WalletDao SQL. */
    private fun effectsOf(record: RecordEntity): List<Pair<String, Long>> =
        when {
            record.type == "INCOME" ->
                listOf(record.walletId to record.amountMinor)
            record.type == "EXPENSE" ->
                listOf(record.walletId to -record.amountMinor)
            record.flowDirection == "IN" ->
                listOf(record.walletId to record.amountMinor)
            record.flowDirection == "OUT" ->
                listOf(record.walletId to -record.amountMinor)
            record.toWalletId == null ->
                listOf(
                    record.walletId to
                        -(record.amountMinor + (record.transferFeeMinor ?: 0L))
                )
            record.toWalletId == record.walletId ->
                listOf(
                    record.walletId to
                        ((record.receivedAmountMinor ?: record.amountMinor) -
                            record.amountMinor - (record.transferFeeMinor ?: 0L))
                )
            else -> listOf(
                record.walletId to
                    -(record.amountMinor + (record.transferFeeMinor ?: 0L)),
                record.toWalletId to
                    (record.receivedAmountMinor ?: record.amountMinor)
            )
        }

    private fun applyEffect(
        running: MutableMap<String, Long>,
        record: RecordEntity
    ) {
        for ((walletId, delta) in effectsOf(record)) {
            running[walletId] = (running[walletId] ?: 0L) + delta
        }
    }

    fun exportFileName(format: ExportFormat, now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now))
        val extension = when (format) {
            ExportFormat.PDF -> "pdf"
            ExportFormat.CSV -> "csv"
            ExportFormat.XLSX -> "xlsx"
            ExportFormat.JSON -> "json"
        }
        return "hisabnest-statement-$stamp.$extension"
    }

    fun mimeType(format: ExportFormat): String = when (format) {
        ExportFormat.PDF -> "application/pdf"
        ExportFormat.CSV -> "text/csv"
        ExportFormat.XLSX ->
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        ExportFormat.JSON -> "application/json"
    }

    suspend fun generateExport(
        format: ExportFormat,
        filter: ExportFilter,
        periodText: String
    ): File {
        val summary = exportSummary(filter)
        val bytes = when (format) {
            ExportFormat.CSV -> csvBytes(summary)
            ExportFormat.JSON -> jsonBytes(summary, filter)
            ExportFormat.XLSX -> xlsxBytes(summary)
            ExportFormat.PDF -> PdfExporter.build(
                summary = summary,
                labels = pdfLabels(),
                // M7: statement header carries the profile name.
                userName = settingsStore.settings.first().profileName,
                periodText = periodText
            )
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, exportFileName(format))
        file.writeBytes(bytes)
        return file
    }

    private fun pdfLabels() = PdfExporter.Labels(
        appName = context.getString(R.string.app_name),
        statement = context.getString(R.string.statement_title),
        period = context.getString(R.string.export_period),
        generated = context.getString(R.string.generated_on),
        summary = context.getString(R.string.summary),
        opening = context.getString(R.string.opening_balance),
        income = context.getString(R.string.income),
        expense = context.getString(R.string.expense),
        closing = context.getString(R.string.closing_balance),
        entries = context.getString(R.string.entries),
        date = context.getString(R.string.date),
        description = context.getString(R.string.description),
        category = context.getString(R.string.category),
        debit = context.getString(R.string.debit),
        credit = context.getString(R.string.credit),
        balance = context.getString(R.string.balance),
        footer = context.getString(R.string.statement_footer),
        page = context.getString(R.string.page)
    )

    private fun exportRows(summary: ExportSummary): List<List<String>> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val header = listOf(
            "Date", "Wallet", "Type", "Category", "Description", "Payee",
            "Debit", "Credit", "Amount", "Currency", "Running balance", "Note"
        )
        val rows = summary.entries.map { entry ->
            listOf(
                dateFormat.format(Date(entry.dateTime)),
                entry.walletName,
                entry.type,
                entry.categoryName,
                entry.description,
                entry.payee,
                if (entry.debitMinor > 0) {
                    DecimalText.minorToDecimal(entry.debitMinor, entry.currency)
                } else {
                    ""
                },
                if (entry.creditMinor > 0) {
                    DecimalText.minorToDecimal(entry.creditMinor, entry.currency)
                } else {
                    ""
                },
                DecimalText.minorToDecimal(entry.amountMinor, entry.currency),
                entry.currency,
                DecimalText.minorToDecimal(
                    entry.runningBalanceMinor, entry.currency
                ),
                entry.note
            )
        }
        return listOf(header) + rows
    }

    private fun csvBytes(summary: ExportSummary): ByteArray =
        CsvFormat.write(exportRows(summary)).toByteArray(Charsets.UTF_8)

    private fun xlsxBytes(summary: ExportSummary): ByteArray {
        val summaryRows = mutableListOf(
            listOf("Wallet", "Currency", "Opening", "Income", "Expense", "Closing")
        )
        for (wallet in summary.wallets) {
            summaryRows += listOf(
                wallet.walletName,
                wallet.currency,
                DecimalText.minorToDecimal(wallet.openingMinor, wallet.currency),
                DecimalText.minorToDecimal(wallet.incomeMinor, wallet.currency),
                DecimalText.minorToDecimal(wallet.expenseMinor, wallet.currency),
                DecimalText.minorToDecimal(wallet.closingMinor, wallet.currency)
            )
        }
        return XlsxFormat.write(
            listOf(
                XlsxFormat.Sheet(
                    name = "Records",
                    rows = exportRows(summary),
                    numericColumns = setOf(6, 7, 8, 10)
                ),
                XlsxFormat.Sheet(
                    name = "Summary",
                    rows = summaryRows,
                    numericColumns = setOf(2, 3, 4, 5)
                )
            )
        )
    }

    private fun jsonBytes(summary: ExportSummary, filter: ExportFilter): ByteArray {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val payload = linkedMapOf<String, Any?>(
            "format" to "hisabnest-export",
            "version" to 1L,
            "exportedAt" to System.currentTimeMillis(),
            "period" to mapOf(
                "from" to filter.fromMillis,
                "toExclusive" to filter.toExclusiveMillis
            ),
            "summary" to mapOf(
                "entries" to summary.entries.size.toLong(),
                "incomeByCurrency" to summary.incomeByCurrency
                    .mapValues { (currency, minor) ->
                        DecimalText.minorToDecimal(minor, currency)
                    },
                "expenseByCurrency" to summary.expenseByCurrency
                    .mapValues { (currency, minor) ->
                        DecimalText.minorToDecimal(minor, currency)
                    },
                "wallets" to summary.wallets.map { wallet ->
                    mapOf(
                        "name" to wallet.walletName,
                        "currency" to wallet.currency,
                        "opening" to DecimalText.minorToDecimal(
                            wallet.openingMinor, wallet.currency
                        ),
                        "income" to DecimalText.minorToDecimal(
                            wallet.incomeMinor, wallet.currency
                        ),
                        "expense" to DecimalText.minorToDecimal(
                            wallet.expenseMinor, wallet.currency
                        ),
                        "closing" to DecimalText.minorToDecimal(
                            wallet.closingMinor, wallet.currency
                        )
                    )
                }
            ),
            "records" to summary.entries.map { entry ->
                mapOf(
                    "date" to dateFormat.format(Date(entry.dateTime)),
                    "dateTime" to entry.dateTime,
                    "wallet" to entry.walletName,
                    "type" to entry.type,
                    "category" to entry.categoryName,
                    "description" to entry.description,
                    "payee" to entry.payee,
                    "amount" to DecimalText.minorToDecimal(
                        entry.amountMinor, entry.currency
                    ),
                    "amountMinor" to entry.amountMinor,
                    "currency" to entry.currency,
                    "runningBalance" to DecimalText.minorToDecimal(
                        entry.runningBalanceMinor, entry.currency
                    ),
                    "note" to entry.note
                )
            }
        )
        return JsonMini.write(payload).toByteArray(Charsets.UTF_8)
    }

    /** Saves into Downloads through MediaStore (Android 10+). */
    fun saveToDownloads(file: File, mimeType: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
        ) ?: return false
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: return false
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    // ------------------------------------------------------------ backup

    private suspend fun allTables(): Map<String, List<BackupRow>> {
        val dao = db.backupDao()
        return linkedMapOf(
            "profiles" to dao.getAllProfiles().map { it.toBackupRow() },
            "wallets" to dao.getAllWallets().map { it.toBackupRow() },
            "categories" to dao.getAllCategories().map { it.toBackupRow() },
            "labels" to dao.getAllLabels().map { it.toBackupRow() },
            "records" to dao.getAllRecords().map { it.toBackupRow() },
            "record_splits" to dao.getAllRecord_splits().map { it.toBackupRow() },
            "record_labels" to dao.getAllRecord_labels().map { it.toBackupRow() },
            "record_templates" to dao.getAllRecord_templates()
                .map { it.toBackupRow() },
            "deleted_records" to dao.getAllDeleted_records()
                .map { it.toBackupRow() },
            "budgets" to dao.getAllBudgets().map { it.toBackupRow() },
            "goals" to dao.getAllGoals().map { it.toBackupRow() },
            "goal_txs" to dao.getAllGoal_txs().map { it.toBackupRow() },
            "vault_entries" to dao.getAllVault_entries().map { it.toBackupRow() },
            "dps_plans" to dao.getAllDps_plans().map { it.toBackupRow() },
            "dps_installments" to dao.getAllDps_installments()
                .map { it.toBackupRow() },
            "bills" to dao.getAllBills().map { it.toBackupRow() },
            "bill_occurrences" to dao.getAllBill_occurrences()
                .map { it.toBackupRow() },
            "planned_payments" to dao.getAllPlanned_payments()
                .map { it.toBackupRow() },
            "app_notifications" to dao.getAllApp_notifications()
                .map { it.toBackupRow() },
            "contacts" to dao.getAllContacts().map { it.toBackupRow() },
            "card_profiles" to dao.getAllCard_profiles().map { it.toBackupRow() },
            "loans" to dao.getAllLoans().map { it.toBackupRow() },
            "loan_payments" to dao.getAllLoan_payments().map { it.toBackupRow() },
            "emi_plans" to dao.getAllEmi_plans().map { it.toBackupRow() },
            "emi_installments" to dao.getAllEmi_installments()
                .map { it.toBackupRow() },
            "import_batches" to dao.getAllImport_batches()
                .map { it.toBackupRow() },
            "app_meta" to dao.getAllApp_meta().map { it.toBackupRow() },
            "ai_messages" to dao.getAllAi_messages().map { it.toBackupRow() },
            "insight_snapshots" to dao.getAllInsight_snapshots()
                .map { it.toBackupRow() },
            "consumable_items" to dao.getAllConsumable_items().map { it.toBackupRow() },
            "consumable_logs" to dao.getAllConsumable_logs().map { it.toBackupRow() },
            "investment_accounts" to dao.getAllInvestment_accounts().map { it.toBackupRow() },
            "holdings" to dao.getAllHoldings().map { it.toBackupRow() },
            "shopping_lists" to dao.getAllShopping_lists().map { it.toBackupRow() },
            "shopping_items" to dao.getAllShopping_items().map { it.toBackupRow() },
            "invoices" to dao.getAllInvoices().map { it.toBackupRow() },
            "invoice_items" to dao.getAllInvoice_items().map { it.toBackupRow() },
            "orders" to dao.getAllOrders().map { it.toBackupRow() },
            "order_items" to dao.getAllOrder_items().map { it.toBackupRow() },
            "loyalty_cards" to dao.getAllLoyalty_cards().map { it.toBackupRow() },
            "receipts" to dao.getAllReceipts().map { it.toBackupRow() },
            "places" to dao.getAllPlaces().map { it.toBackupRow() },
            "pay_track_apps" to dao.getAllPay_track_apps().map { it.toBackupRow() },
            "pending_records" to dao.getAllPending_records().map { it.toBackupRow() },
            "magic_rules" to dao.getAllMagic_rules().map { it.toBackupRow() },
            "bank_reconciliations" to dao.getAllBank_reconciliations().map { it.toBackupRow() },
            "groups" to dao.getAllGroups().map { it.toBackupRow() },
            "group_members" to dao.getAllGroup_members().map { it.toBackupRow() },
            "group_expenses" to dao.getAllGroup_expenses().map { it.toBackupRow() },
            "group_expense_shares" to dao.getAllGroup_expense_shares().map { it.toBackupRow() },
            "group_settlements" to dao.getAllGroup_settlements().map { it.toBackupRow() },
            "warranties" to dao.getAllWarranties().map { it.toBackupRow() }
        )
    }

    suspend fun backupCounts(): Map<String, Int> =
        allTables().mapValues { it.value.size }

    // ------------------------------------------------------------ M8 sync

    /**
     * Tables that travel to Firestore. The 8 device-local tables stay
     * home: app_notifications (this phone's inbox), import_batches
     * (local undo bookkeeping), app_meta (seed flags), ai_messages and
     * insight_snapshots (backup-only), receipts (image files are
     * backup-only), and pay_track_apps + pending_records (installed
     * apps differ per phone; pending snippets never leave the device
     * except in the user's own backup). PIN/lock settings are never
     * in any table and never sync.
     */
    suspend fun syncSnapshot(): Map<String, List<BackupRow>> =
        allTables().filterKeys { it in SYNCABLE_TABLES }
            .mapValues { (table, rows) ->
                if (table == "warranties") {
                    // Warranty photo bytes are backup-only (like
                    // receipts); the file name never travels either,
                    // so another phone never points at a missing file.
                    rows.map { it + ("photoFileName" to null) }
                } else {
                    rows
                }
            }

    /**
     * Cloud warranty rows carry no photoFileName; keep this phone's
     * local photo when a cloud row wins, instead of wiping it.
     */
    private suspend fun preserveLocalWarrantyPhotos(
        tables: Map<String, List<BackupRow>>
    ): Map<String, List<BackupRow>> {
        val incoming = tables["warranties"] ?: return tables
        if (incoming.isEmpty()) return tables
        val localPhotos = db.backupDao().getAllWarranties()
            .mapNotNull { w -> w.photoFileName?.let { w.id to it } }
            .toMap()
        if (localPhotos.isEmpty()) return tables
        val merged = incoming.map { row ->
            val id = row["id"]?.toString()
            if (row["photoFileName"] == null && id != null &&
                localPhotos.containsKey(id)
            ) {
                row + ("photoFileName" to localPhotos[id])
            } else {
                row
            }
        }
        return tables + ("warranties" to merged)
    }

    /** M8 sync: hard-delete label links whose cloud row is a tombstone. */
    suspend fun deleteSyncLabelLinks(pairs: List<Pair<String, String>>) {
        if (pairs.isEmpty()) return
        db.withTransaction {
            pairs.forEach { (recordId, labelId) ->
                db.backupDao().deleteRecordLabel(recordId, labelId)
            }
        }
    }

    /** Upserts cloud-winner rows in one transaction. */
    suspend fun applySyncRows(tables: Map<String, List<BackupRow>>) {
        if (tables.values.all { it.isEmpty() }) return
        val merged = preserveLocalWarrantyPhotos(tables)
        db.withTransaction {
            // Profiles have no deletedAt column, so a cloud
            // tombstone cannot be stored as a soft-deleted row:
            // apply it as a hard delete. 'personal' is never
            // deleted. insertTables skips tombstone rows and
            // re-seeds 'personal' if it is ever missing.
            merged["profiles"].orEmpty()
                .filter { it["deletedAt"] != null }
                .mapNotNull { it["id"] as? String }
                .filter { it != "personal" }
                .forEach { db.profileDao().deleteById(it) }
            insertTables(merged)
        }
    }

    /**
     * First-sync "download cloud": replaces every syncable table with
     * the cloud copy in one transaction. The 8 local-only tables
     * (see syncSnapshot) are untouched.
     */
    suspend fun replaceSyncTables(tables: Map<String, List<BackupRow>>) {
        val merged = preserveLocalWarrantyPhotos(tables)
        db.withTransaction {
            val dao = db.backupDao()
            dao.deleteAllWarranties()
            dao.deleteAllGroup_settlements()
            dao.deleteAllGroup_expense_shares()
            dao.deleteAllGroup_expenses()
            dao.deleteAllGroup_members()
            dao.deleteAllGroups()
            dao.deleteAllBank_reconciliations()
            dao.deleteAllMagic_rules()
            dao.deleteAllPlaces()
            dao.deleteAllLoyalty_cards()
            dao.deleteAllOrder_items()
            dao.deleteAllOrders()
            dao.deleteAllInvoice_items()
            dao.deleteAllInvoices()
            dao.deleteAllShopping_items()
            dao.deleteAllShopping_lists()
            dao.deleteAllHoldings()
            dao.deleteAllInvestment_accounts()
            dao.deleteAllConsumable_logs()
            dao.deleteAllConsumable_items()
            dao.deleteAllEmi_installments()
            dao.deleteAllEmi_plans()
            dao.deleteAllLoan_payments()
            dao.deleteAllLoans()
            dao.deleteAllCard_profiles()
            dao.deleteAllContacts()
            dao.deleteAllPlanned_payments()
            dao.deleteAllBill_occurrences()
            dao.deleteAllBills()
            dao.deleteAllDps_installments()
            dao.deleteAllDps_plans()
            dao.deleteAllVault_entries()
            dao.deleteAllGoal_txs()
            dao.deleteAllGoals()
            dao.deleteAllBudgets()
            dao.deleteAllDeleted_records()
            dao.deleteAllRecord_templates()
            dao.deleteAllRecord_labels()
            dao.deleteAllRecord_splits()
            dao.deleteAllRecords()
            dao.deleteAllLabels()
            dao.deleteAllCategories()
            dao.deleteAllWallets()
            dao.deleteAllProfiles()
            insertTables(merged)
        }
    }


    /**
     * Single .bak file: magic line, JSON header line (version, counts,
     * encryption parameters), then the payload. With a password the
     * payload is AES-GCM encrypted (PBKDF2); without one it is plain
     * JSON and the UI warns clearly before creating it.
     */
    suspend fun createBackupBytes(password: String?): ByteArray {
        val tables = allTables()
        val settings = settingsStore.settings.first()
        val now = System.currentTimeMillis()
        val payload = linkedMapOf<String, Any?>(
            "format" to "hisabnest-backup",
            "version" to BACKUP_VERSION,
            "exportedAt" to now,
            "tables" to tables,
            "settings" to settingsStore.settingsSnapshot(settings),
            // M10: receipt images travel inside the (encrypted)
            // backup as base64 attachments, matched by fileName.
            "attachments" to receiptAttachments()
        )
        val payloadBytes = JsonMini.write(payload).toByteArray(Charsets.UTF_8)
        val counts = tables.mapValues { it.value.size.toLong() }
        val header: Map<String, Any?>
        val body: ByteArray
        if (password.isNullOrEmpty()) {
            header = linkedMapOf(
                "format" to "hisabnest-backup",
                "version" to BACKUP_VERSION,
                "createdAt" to now,
                "encrypted" to false,
                "counts" to counts
            )
            body = payloadBytes
        } else {
            val encrypted = BackupCrypto.encrypt(
                payloadBytes, password.toCharArray()
            )
            header = linkedMapOf(
                "format" to "hisabnest-backup",
                "version" to BACKUP_VERSION,
                "createdAt" to now,
                "encrypted" to true,
                "kdf" to "PBKDF2WithHmacSHA256",
                "iterations" to BackupCrypto.ITERATIONS.toLong(),
                "salt" to BackupCrypto.toBase64(encrypted.salt),
                "iv" to BackupCrypto.toBase64(encrypted.iv),
                "counts" to counts
            )
            body = encrypted.cipherText
        }
        val prefix = (BACKUP_MAGIC + "\n" + JsonMini.write(header) + "\n")
            .toByteArray(Charsets.UTF_8)
        return prefix + body
    }

    fun backupFileName(now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(now))
        return "hisabnest-backup-$stamp.bak"
    }

    suspend fun writeBackupToCache(password: String?): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, backupFileName())
        file.writeBytes(createBackupBytes(password))
        return file
    }

    /**
     * Validates a backup file completely (magic, version, decryption,
     * JSON shape, every table/column type, duplicate ids) without
     * touching the database. Throws BackupException with a clear code.
     */
    fun parseBackup(bytes: ByteArray, password: String?): ParsedBackup {
        val firstNewline = bytes.indexOf('\n'.code.toByte())
        if (firstNewline <= 0) {
            throw BackupException(
                BackupError.NOT_BACKUP, "This is not a HisabNest backup file"
            )
        }
        val magic = String(bytes, 0, firstNewline, Charsets.UTF_8).trim()
        if (magic != BACKUP_MAGIC) {
            throw BackupException(
                BackupError.NOT_BACKUP, "This is not a HisabNest backup file"
            )
        }
        val rest = bytes.copyOfRange(firstNewline + 1, bytes.size)
        val secondNewline = rest.indexOf('\n'.code.toByte())
        if (secondNewline <= 0) {
            throw BackupException(BackupError.CORRUPT, "Backup header is missing")
        }
        val headerText = String(rest, 0, secondNewline, Charsets.UTF_8)
        val body = rest.copyOfRange(secondNewline + 1, rest.size)
        val header = runCatching { JsonMini.parse(headerText) }
            .getOrNull() as? Map<*, *>
            ?: throw BackupException(BackupError.CORRUPT, "Backup header is invalid")
        if (header["format"] != "hisabnest-backup") {
            throw BackupException(
                BackupError.NOT_BACKUP, "This is not a HisabNest backup file"
            )
        }
        val version = (header["version"] as? Number)?.toLong()
            ?: throw BackupException(BackupError.CORRUPT, "Backup version is missing")
        if (version > BACKUP_VERSION) {
            throw BackupException(
                BackupError.UNSUPPORTED_VERSION,
                "This backup was made by a newer version of HisabNest"
            )
        }
        val encrypted = header["encrypted"] as? Boolean ?: false
        val payloadBytes = if (!encrypted) {
            body
        } else {
            if (password.isNullOrEmpty()) {
                throw BackupException(
                    BackupError.PASSWORD_REQUIRED,
                    "This backup is password protected"
                )
            }
            val salt = (header["salt"] as? String)?.let {
                runCatching { BackupCrypto.fromBase64(it) }.getOrNull()
            } ?: throw BackupException(BackupError.CORRUPT, "Backup salt is missing")
            val iv = (header["iv"] as? String)?.let {
                runCatching { BackupCrypto.fromBase64(it) }.getOrNull()
            } ?: throw BackupException(BackupError.CORRUPT, "Backup IV is missing")
            val iterations = (header["iterations"] as? Number)?.toInt()
                ?: BackupCrypto.ITERATIONS
            if (iterations !in 10_000..2_000_000) {
                throw BackupException(
                    BackupError.CORRUPT, "Backup key settings are invalid"
                )
            }
            try {
                BackupCrypto.decrypt(
                    body, password.toCharArray(), salt, iv, iterations
                )
            } catch (error: AEADBadTagException) {
                throw BackupException(
                    BackupError.WRONG_PASSWORD,
                    "Wrong password, or the backup file is damaged"
                )
            } catch (error: Exception) {
                throw BackupException(
                    BackupError.CORRUPT, "Backup could not be decrypted"
                )
            }
        }
        val payload = runCatching {
            JsonMini.parse(String(payloadBytes, Charsets.UTF_8))
        }.getOrNull() as? Map<*, *>
            ?: throw BackupException(
                BackupError.CORRUPT, "Backup contents are invalid"
            )
        if (payload["format"] != "hisabnest-backup") {
            throw BackupException(
                BackupError.INVALID_SCHEMA, "Backup contents are not HisabNest data"
            )
        }
        val tables = validateTables(payload["tables"])
        val settings = validateSettings(payload["settings"])
        val attachments = validateAttachments(payload["attachments"])
        return ParsedBackup(
            createdAt = (header["createdAt"] as? Number)?.toLong() ?: 0L,
            encrypted = encrypted,
            counts = tables.mapValues { it.value.size } +
                ("attachments" to attachments.size),
            tables = tables,
            settings = settings,
            attachments = attachments
        )
    }

    private fun validateTables(raw: Any?): Map<String, List<BackupRow>> {
        val map = raw as? Map<*, *>
            ?: throw BackupException(
                BackupError.INVALID_SCHEMA, "Backup tables are missing"
            )
        val unknown = map.keys.map { it.toString() }
            .filter { it !in BackupSchema.tables }
        if (unknown.isNotEmpty()) {
            throw BackupException(
                BackupError.INVALID_SCHEMA,
                "Backup contains unknown tables: ${unknown.joinToString()}"
            )
        }
        // Tables added after backup format v1 (profiles, M9-M11,
        // warranties) are optional so older backups still restore.
        val missing = BackupSchema.tables
            .filter { it !in map.keys && it !in BackupSchema.optionalTables }
        if (missing.isNotEmpty()) {
            throw BackupException(
                BackupError.INVALID_SCHEMA,
                "Backup is missing tables: ${missing.joinToString()}"
            )
        }
        val result = linkedMapOf<String, List<BackupRow>>()
        for (table in BackupSchema.tables) {
            val rowsRaw = (map[table] as? List<*>)
                ?: if (table in BackupSchema.optionalTables) {
                    emptyList<Any?>()
                } else {
                    throw BackupException(
                        BackupError.INVALID_SCHEMA,
                        "Backup table '$table' is invalid"
                    )
                }
            val allowed = BackupSchema.columns.getValue(table)
            val required = BackupSchema.requiredColumns.getValue(table)
            val seenIds = mutableSetOf<String>()
            val rows = rowsRaw.map { item ->
                val rowMap = item as? Map<*, *>
                    ?: throw BackupException(
                        BackupError.INVALID_SCHEMA,
                        "Backup row in '$table' is invalid"
                    )
                @Suppress("UNCHECKED_CAST")
                val row = rowMap as BackupRow
                val extra = row.keys.filter { it !in allowed }
                if (extra.isNotEmpty()) {
                    throw BackupException(
                        BackupError.INVALID_SCHEMA,
                        "Backup table '$table' has unknown fields: " +
                            extra.joinToString()
                    )
                }
                for (column in required) {
                    if (row[column] == null) {
                        throw BackupException(
                            BackupError.INVALID_SCHEMA,
                            "Backup table '$table' is missing '$column'"
                        )
                    }
                }
                // Full type validation by converting to the entity.
                convertRow<Any?>(table, row)
                if (table == "receipts") {
                    val fn = row["fileName"]?.toString().orEmpty()
                    if (fn.isEmpty() || fn.contains('/') ||
                        fn.contains('\\') || fn.contains("..")
                    ) {
                        throw BackupException(
                            BackupError.INVALID_SCHEMA,
                            "Backup receipt file name is invalid"
                        )
                    }
                }
                if (table == "warranties") {
                    val fn = row["photoFileName"]?.toString()
                    if (fn != null && (fn.isEmpty() || fn.contains('/') ||
                            fn.contains('\\') || fn.contains(".."))
                    ) {
                        throw BackupException(
                            BackupError.INVALID_SCHEMA,
                            "Backup warranty photo name is invalid"
                        )
                    }
                }
                val identity = when (table) {
                    "record_labels" ->
                        "${row["recordId"]}|${row["labelId"]}"
                    "app_meta" -> row["key"].toString()
                    else -> row["id"].toString()
                }
                if (!seenIds.add(identity)) {
                    throw BackupException(
                        BackupError.INVALID_SCHEMA,
                        "Backup table '$table' has duplicate rows"
                    )
                }
                row
            }
            result[table] = rows
        }
        return result
    }

    private fun validateSettings(raw: Any?): Map<String, Any?> {
        if (raw == null) return emptyMap()
        val map = raw as? Map<*, *>
            ?: throw BackupException(
                BackupError.INVALID_SCHEMA, "Backup settings are invalid"
            )
        val result = mutableMapOf<String, Any?>()
        for ((key, value) in map) {
            val name = key.toString()
            if (name !in KNOWN_SETTING_KEYS) continue
            if (value != null && value !is String && value !is Boolean &&
                value !is Number
            ) {
                throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup setting '$name' is invalid"
                )
            }
            result[name] = value
        }
        return result
    }

    /**
     * Applies a validated backup in one transaction. Replace clears
     * every table first; merge upserts by id and keeps local extras.
     * Referential checks run before the transaction starts.
     */
    suspend fun applyRestore(parsed: ParsedBackup, replace: Boolean) {
        val existingWalletIds = if (replace) {
            emptySet()
        } else {
            db.backupDao().getAllWallets().map { it.id }.toSet()
        }
        val backupWalletIds = parsed.tables.getValue("wallets")
            .map { it["id"].toString() }.toSet()
        val knownWallets = backupWalletIds + existingWalletIds
        for (record in parsed.tables.getValue("records")) {
            val walletId = record["walletId"].toString()
            if (walletId !in knownWallets) {
                throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup record points to a missing wallet"
                )
            }
        }
        db.withTransaction {
            val dao = db.backupDao()
            if (replace) {
                // Reverse insert order so children go first.
                dao.deleteAllWarranties()
                dao.deleteAllGroup_settlements()
                dao.deleteAllGroup_expense_shares()
                dao.deleteAllGroup_expenses()
                dao.deleteAllGroup_members()
                dao.deleteAllGroups()
                dao.deleteAllBank_reconciliations()
                dao.deleteAllMagic_rules()
                dao.deleteAllPending_records()
                dao.deleteAllPay_track_apps()
                dao.deleteAllPlaces()
                dao.deleteAllReceipts()
                dao.deleteAllLoyalty_cards()
                dao.deleteAllOrder_items()
                dao.deleteAllOrders()
                dao.deleteAllInvoice_items()
                dao.deleteAllInvoices()
                dao.deleteAllShopping_items()
                dao.deleteAllShopping_lists()
                dao.deleteAllHoldings()
                dao.deleteAllInvestment_accounts()
                dao.deleteAllConsumable_logs()
                dao.deleteAllConsumable_items()
                dao.deleteAllInsight_snapshots()
                dao.deleteAllAi_messages()
                dao.deleteAllApp_meta()
                dao.deleteAllImport_batches()
                dao.deleteAllEmi_installments()
                dao.deleteAllEmi_plans()
                dao.deleteAllLoan_payments()
                dao.deleteAllLoans()
                dao.deleteAllCard_profiles()
                dao.deleteAllContacts()
                dao.deleteAllApp_notifications()
                dao.deleteAllPlanned_payments()
                dao.deleteAllBill_occurrences()
                dao.deleteAllBills()
                dao.deleteAllDps_installments()
                dao.deleteAllDps_plans()
                dao.deleteAllVault_entries()
                dao.deleteAllGoal_txs()
                dao.deleteAllGoals()
                dao.deleteAllBudgets()
                dao.deleteAllDeleted_records()
                dao.deleteAllRecord_templates()
                dao.deleteAllRecord_labels()
                dao.deleteAllRecord_splits()
                dao.deleteAllRecords()
                dao.deleteAllLabels()
                dao.deleteAllCategories()
                dao.deleteAllWallets()
                dao.deleteAllProfiles()
            }
            insertTables(parsed.tables)
        }
        settingsStore.applySettingsSnapshot(parsed.settings)
        restoreAttachments(parsed.attachments, replace)
    }

    /**
     * M10 receipt attachments for the backup payload: every receipt
     * row whose image file exists on this phone, base64-encoded.
     * A missing file is skipped (the row still restores and the
     * gallery shows it as missing rather than failing the backup).
     */
    private suspend fun receiptAttachments(): List<Map<String, Any?>> {
        val dir = File(context.filesDir, "receipts")
        val receiptPhotos = db.backupDao().getAllReceipts().mapNotNull { receipt ->
            val file = File(dir, receipt.fileName)
            if (file.canonicalFile.parentFile != dir.canonicalFile ||
                !file.exists() || file.length() == 0L) {
                null
            } else {
                linkedMapOf<String, Any?>(
                    "receiptId" to receipt.id,
                    "fileName" to receipt.fileName,
                    "mimeType" to receipt.mimeType,
                    "base64" to BackupCrypto.toBase64(file.readBytes())
                )
            }
        }
        // Warranty photos live in the same folder and travel the
        // same way; receiptId carries the warranty id.
        val warrantyPhotos = db.backupDao().getAllWarranties()
            .mapNotNull { warranty ->
                val name = warranty.photoFileName ?: return@mapNotNull null
                val file = File(dir, name)
                if (file.canonicalFile.parentFile != dir.canonicalFile ||
                    !file.exists() || file.length() == 0L
                ) {
                    null
                } else {
                    linkedMapOf<String, Any?>(
                        "receiptId" to warranty.id,
                        "fileName" to name,
                        "mimeType" to if (name.endsWith(".webp")) {
                            "image/webp"
                        } else {
                            "image/jpeg"
                        },
                        "base64" to BackupCrypto.toBase64(file.readBytes())
                    )
                }
            }
        return receiptPhotos + warrantyPhotos
    }

    /**
     * Validates backup attachments completely before anything is
     * touched: shape, safe file names, decodable base64 and size
     * caps. Old backups without attachments restore as empty.
     */
    private fun validateAttachments(raw: Any?): List<BackupAttachment> {
        if (raw == null) return emptyList()
        val list = raw as? List<*>
            ?: throw BackupException(
                BackupError.INVALID_SCHEMA,
                "Backup attachments are invalid"
            )
        val seenNames = mutableSetOf<String>()
        var totalBytes = 0L
        return list.map { item ->
            val map = item as? Map<*, *>
                ?: throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup attachment is invalid"
                )
            val receiptId = map["receiptId"] as? String
            val fileName = map["fileName"] as? String
            val mimeType = map["mimeType"] as? String ?: "image/jpeg"
            val base64 = map["base64"] as? String
            val safeName = fileName != null &&
                fileName.isNotBlank() &&
                !fileName.contains('/') &&
                !fileName.contains('\\') &&
                !fileName.contains("..") &&
                (fileName.endsWith(".jpg") ||
                    fileName.endsWith(".jpeg") ||
                    fileName.endsWith(".png") ||
                    fileName.endsWith(".webp"))
            if (receiptId.isNullOrBlank() || !safeName ||
                base64.isNullOrEmpty() || !seenNames.add(fileName!!)
            ) {
                throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup attachment is invalid"
                )
            }
            val bytes = runCatching { BackupCrypto.fromBase64(base64) }
                .getOrNull()
                ?: throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup attachment could not be decoded"
                )
            totalBytes += bytes.size
            if (bytes.isEmpty() || bytes.size > MAX_ATTACHMENT_BYTES ||
                totalBytes > MAX_ATTACHMENTS_TOTAL_BYTES
            ) {
                throw BackupException(
                    BackupError.INVALID_SCHEMA,
                    "Backup attachments are too large"
                )
            }
            BackupAttachment(receiptId, fileName, mimeType, bytes)
        }
    }

    /**
     * Writes restored receipt images back to app storage. Replace
     * also removes image files that are not part of the backup, so
     * the gallery never shows orphans from the replaced data.
     */
    private fun restoreAttachments(
        attachments: List<BackupAttachment>,
        replace: Boolean
    ) {
        val dir = File(context.filesDir, "receipts")
        runCatching { dir.mkdirs() }
        val keep = attachments.map { it.fileName }.toSet()
        attachments.forEach { attachment ->
            runCatching {
                File(dir, attachment.fileName).writeBytes(attachment.bytes)
            }
        }
        if (replace) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name !in keep) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    private suspend fun insertTables(tables: Map<String, List<BackupRow>>) {
        val dao = db.backupDao()
        fun <T> rows(table: String): List<T> =
            (tables[table] ?: emptyList()).map { convertRow(table, it) }
        // Profile tombstones (deletedAt set by sync) are not
        // inserted: the table has no deletedAt column to keep them
        // invisible, so inserting would resurrect the profile.
        dao.insertAllProfiles(
            (tables["profiles"] ?: emptyList())
                .filter { it["deletedAt"] == null }
                .map { convertRow("profiles", it) }
        )
        dao.insertAllWallets(rows("wallets"))
        dao.insertAllCategories(rows("categories"))
        dao.insertAllLabels(rows("labels"))
        dao.insertAllRecords(rows("records"))
        dao.insertAllRecord_splits(rows("record_splits"))
        dao.insertAllRecord_labels(rows("record_labels"))
        dao.insertAllRecord_templates(rows("record_templates"))
        dao.insertAllDeleted_records(rows("deleted_records"))
        dao.insertAllBudgets(rows("budgets"))
        dao.insertAllGoals(rows("goals"))
        dao.insertAllGoal_txs(rows("goal_txs"))
        dao.insertAllVault_entries(rows("vault_entries"))
        dao.insertAllDps_plans(rows("dps_plans"))
        dao.insertAllDps_installments(rows("dps_installments"))
        dao.insertAllBills(rows("bills"))
        dao.insertAllBill_occurrences(rows("bill_occurrences"))
        dao.insertAllPlanned_payments(rows("planned_payments"))
        dao.insertAllApp_notifications(rows("app_notifications"))
        dao.insertAllContacts(rows("contacts"))
        dao.insertAllCard_profiles(rows("card_profiles"))
        dao.insertAllLoans(rows("loans"))
        dao.insertAllLoan_payments(rows("loan_payments"))
        dao.insertAllEmi_plans(rows("emi_plans"))
        dao.insertAllEmi_installments(rows("emi_installments"))
        dao.insertAllImport_batches(rows("import_batches"))
        dao.insertAllApp_meta(rows("app_meta"))
        dao.insertAllAi_messages(rows("ai_messages"))
        dao.insertAllInsight_snapshots(rows("insight_snapshots"))
        dao.insertAllConsumable_items(rows("consumable_items"))
        dao.insertAllConsumable_logs(rows("consumable_logs"))
        dao.insertAllInvestment_accounts(rows("investment_accounts"))
        dao.insertAllHoldings(rows("holdings"))
        dao.insertAllShopping_lists(rows("shopping_lists"))
        dao.insertAllShopping_items(rows("shopping_items"))
        dao.insertAllInvoices(rows("invoices"))
        dao.insertAllInvoice_items(rows("invoice_items"))
        dao.insertAllOrders(rows("orders"))
        dao.insertAllOrder_items(rows("order_items"))
        dao.insertAllLoyalty_cards(rows("loyalty_cards"))
        dao.insertAllReceipts(rows("receipts"))
        dao.insertAllPlaces(rows("places"))
        dao.insertAllPay_track_apps(rows("pay_track_apps"))
        dao.insertAllPending_records(rows("pending_records"))
        dao.insertAllMagic_rules(rows("magic_rules"))
        dao.insertAllBank_reconciliations(rows("bank_reconciliations"))
        dao.insertAllGroups(rows("groups"))
        dao.insertAllGroup_members(rows("group_members"))
        dao.insertAllGroup_expenses(rows("group_expenses"))
        dao.insertAllGroup_expense_shares(rows("group_expense_shares"))
        dao.insertAllGroup_settlements(rows("group_settlements"))
        dao.insertAllWarranties(rows("warranties"))
        // A pre-profiles backup or cloud copy contains no profiles
        // table; the 'personal' profile must always exist.
        if (db.profileDao().getById("personal") == null) {
            val now = System.currentTimeMillis()
            db.profileDao().insert(
                com.hisabnest.app.data.local.ProfileEntity(
                    id = "personal",
                    name = "Personal",
                    type = "PERSONAL",
                    icon = "person",
                    color = "#0F6B5B",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> convertRow(table: String, row: BackupRow): T {
        val converted: Any = try {
            when (table) {
                "profiles" -> com.hisabnest.app.data.local
                    .ProfileEntityFromBackupRow(row)
                "wallets" -> com.hisabnest.app.data.local
                    .WalletEntityFromBackupRow(row)
                "categories" -> com.hisabnest.app.data.local
                    .CategoryEntityFromBackupRow(row)
                "labels" -> com.hisabnest.app.data.local
                    .LabelEntityFromBackupRow(row)
                "records" -> com.hisabnest.app.data.local
                    .RecordEntityFromBackupRow(row)
                "record_splits" -> com.hisabnest.app.data.local
                    .RecordSplitEntityFromBackupRow(row)
                "record_labels" -> com.hisabnest.app.data.local
                    .RecordLabelEntityFromBackupRow(row)
                "record_templates" -> com.hisabnest.app.data.local
                    .RecordTemplateEntityFromBackupRow(row)
                "deleted_records" -> com.hisabnest.app.data.local
                    .DeletedRecordEntityFromBackupRow(row)
                "budgets" -> com.hisabnest.app.data.local
                    .BudgetEntityFromBackupRow(row)
                "goals" -> com.hisabnest.app.data.local
                    .GoalEntityFromBackupRow(row)
                "goal_txs" -> com.hisabnest.app.data.local
                    .GoalTxEntityFromBackupRow(row)
                "vault_entries" -> com.hisabnest.app.data.local
                    .VaultEntryEntityFromBackupRow(row)
                "dps_plans" -> com.hisabnest.app.data.local
                    .DpsPlanEntityFromBackupRow(row)
                "dps_installments" -> com.hisabnest.app.data.local
                    .DpsInstallmentEntityFromBackupRow(row)
                "bills" -> com.hisabnest.app.data.local
                    .BillEntityFromBackupRow(row)
                "bill_occurrences" -> com.hisabnest.app.data.local
                    .BillOccurrenceEntityFromBackupRow(row)
                "planned_payments" -> com.hisabnest.app.data.local
                    .PlannedPaymentEntityFromBackupRow(row)
                "app_notifications" -> com.hisabnest.app.data.local
                    .AppNotificationEntityFromBackupRow(row)
                "contacts" -> com.hisabnest.app.data.local
                    .ContactEntityFromBackupRow(row)
                "card_profiles" -> com.hisabnest.app.data.local
                    .CardProfileEntityFromBackupRow(row)
                "loans" -> com.hisabnest.app.data.local
                    .LoanEntityFromBackupRow(row)
                "loan_payments" -> com.hisabnest.app.data.local
                    .LoanPaymentEntityFromBackupRow(row)
                "emi_plans" -> com.hisabnest.app.data.local
                    .EmiPlanEntityFromBackupRow(row)
                "emi_installments" -> com.hisabnest.app.data.local
                    .EmiInstallmentEntityFromBackupRow(row)
                "import_batches" -> com.hisabnest.app.data.local
                    .ImportBatchEntityFromBackupRow(row)
                "app_meta" -> com.hisabnest.app.data.local
                    .AppMetaEntityFromBackupRow(row)
                "ai_messages" -> com.hisabnest.app.data.local
                    .AiMessageEntityFromBackupRow(row)
                "insight_snapshots" -> com.hisabnest.app.data.local
                    .InsightSnapshotEntityFromBackupRow(row)
                "consumable_items" -> com.hisabnest.app.data.local
                    .ConsumableItemEntityFromBackupRow(row)
                "consumable_logs" -> com.hisabnest.app.data.local
                    .ConsumableLogEntityFromBackupRow(row)
                "investment_accounts" -> com.hisabnest.app.data.local
                    .InvestmentAccountEntityFromBackupRow(row)
                "holdings" -> com.hisabnest.app.data.local
                    .HoldingEntityFromBackupRow(row)
                "shopping_lists" -> com.hisabnest.app.data.local
                    .ShoppingListEntityFromBackupRow(row)
                "shopping_items" -> com.hisabnest.app.data.local
                    .ShoppingItemEntityFromBackupRow(row)
                "invoices" -> com.hisabnest.app.data.local
                    .InvoiceEntityFromBackupRow(row)
                "invoice_items" -> com.hisabnest.app.data.local
                    .InvoiceItemEntityFromBackupRow(row)
                "orders" -> com.hisabnest.app.data.local
                    .OrderEntityFromBackupRow(row)
                "order_items" -> com.hisabnest.app.data.local
                    .OrderItemEntityFromBackupRow(row)
                "loyalty_cards" -> com.hisabnest.app.data.local
                    .LoyaltyCardEntityFromBackupRow(row)
                "receipts" -> com.hisabnest.app.data.local
                    .ReceiptEntityFromBackupRow(row)
                "places" -> com.hisabnest.app.data.local
                    .PlaceEntityFromBackupRow(row)
                "pay_track_apps" -> com.hisabnest.app.data.local
                    .PayTrackAppEntityFromBackupRow(row)
                "pending_records" -> com.hisabnest.app.data.local
                    .PendingRecordEntityFromBackupRow(row)
                "magic_rules" -> com.hisabnest.app.data.local
                    .MagicRuleEntityFromBackupRow(row)
                "bank_reconciliations" -> com.hisabnest.app.data.local
                    .BankReconciliationEntityFromBackupRow(row)
                "groups" -> com.hisabnest.app.data.local
                    .GroupEntityFromBackupRow(row)
                "group_members" -> com.hisabnest.app.data.local
                    .GroupMemberEntityFromBackupRow(row)
                "group_expenses" -> com.hisabnest.app.data.local
                    .GroupExpenseEntityFromBackupRow(row)
                "group_expense_shares" -> com.hisabnest.app.data.local
                    .GroupExpenseShareEntityFromBackupRow(row)
                "group_settlements" -> com.hisabnest.app.data.local
                    .GroupSettlementEntityFromBackupRow(row)
                "warranties" -> com.hisabnest.app.data.local
                    .WarrantyEntityFromBackupRow(row)
                else -> throw IllegalArgumentException("Unknown table $table")
            }
        } catch (error: BackupException) {
            throw error
        } catch (error: Exception) {
            throw BackupException(
                BackupError.INVALID_SCHEMA,
                "Backup table '$table' failed validation: ${error.message}"
            )
        }
        return converted as T
    }

    // -------------------------------------------------------- auto backup

    suspend fun runAutoBackup(force: Boolean = false): AutoBackupResult =
        withContext(Dispatchers.IO) { runAutoBackupInternal(force) }

    private suspend fun runAutoBackupInternal(
        force: Boolean
    ): AutoBackupResult {
        val settings = settingsStore.settings.first()
        if (!settings.autoBackupEnabled && !force) {
            return AutoBackupResult(AutoBackupStatus.DISABLED)
        }
        if (settings.autoBackupFolderUri.isBlank()) {
            return finishAutoBackup(AutoBackupStatus.NO_FOLDER)
        }
        val password = secureStore.autoBackupPassword()
        if (password.isNullOrEmpty()) {
            return finishAutoBackup(AutoBackupStatus.NO_PASSWORD)
        }
        if (settings.autoBackupWifiOnly && !force && !isOnWifi()) {
            return AutoBackupResult(AutoBackupStatus.NOT_WIFI)
        }
        return try {
            val treeUri = Uri.parse(settings.autoBackupFolderUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                .format(Date())
            val name = "hisabnest-auto-$stamp.bak"
            val bytes = createBackupBytes(password)
            val documentUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                "application/octet-stream",
                name
            ) ?: return finishAutoBackup(AutoBackupStatus.FAILED)
            val wrote = runCatching {
                context.contentResolver.openOutputStream(documentUri)
                    ?.use { out -> out.write(bytes) } != null
            }.getOrDefault(false)
            if (!wrote) {
                runCatching {
                    DocumentsContract.deleteDocument(
                        context.contentResolver, documentUri
                    )
                }
                return finishAutoBackup(AutoBackupStatus.FAILED)
            }
            pruneAutoBackups(treeUri, settings.autoBackupKeep)
            val counts = backupCounts()
            val countsText = "${counts["wallets"] ?: 0} wallets, " +
                "${counts["records"] ?: 0} records"
            finishAutoBackup(AutoBackupStatus.SUCCESS, countsText)
        } catch (error: Exception) {
            finishAutoBackup(AutoBackupStatus.FAILED)
        }
    }

    private suspend fun finishAutoBackup(
        status: AutoBackupStatus,
        countsText: String = ""
    ): AutoBackupResult {
        val now = System.currentTimeMillis()
        settingsStore.setAutoBackupResult(now, status.name, countsText)
        if (status == AutoBackupStatus.SUCCESS ||
            status == AutoBackupStatus.FAILED
        ) {
            val title = context.getString(
                if (status == AutoBackupStatus.SUCCESS) {
                    R.string.auto_backup_done_title
                } else {
                    R.string.auto_backup_failed_title
                }
            )
            val body = if (status == AutoBackupStatus.SUCCESS) {
                context.getString(R.string.auto_backup_done_body, countsText)
            } else {
                context.getString(R.string.auto_backup_failed_body)
            }
            db.notificationDao().insert(
                AppNotificationEntity(
                    id = UUID.randomUUID().toString(),
                    type = "BACKUP",
                    title = title,
                    body = body,
                    deepLink = "backup",
                    dedupeKey = "auto_backup_$now",
                    read = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Notifier.post(
                context, Notifier.CHANNEL_BACKUP,
                (now % Int.MAX_VALUE).toInt(), title, body, "backup"
            )
        }
        return AutoBackupResult(status, countsText)
    }

    private fun isOnWifi(): Boolean {
        return runCatching {
            val manager = context.getSystemService(ConnectivityManager::class.java)
                ?: return false
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network)
                ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        }.getOrDefault(false)
    }

    /** Keeps the newest N auto backups and drops ones older than 30 days. */
    private fun pruneAutoBackups(treeUri: Uri, keep: Int) {
        runCatching {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri, DocumentsContract.getTreeDocumentId(treeUri)
            )
            val files = mutableListOf<Triple<String, String, Long>>()
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val modified = if (cursor.isNull(2)) 0L else cursor.getLong(2)
                    if (name.startsWith("hisabnest-auto-") &&
                        name.endsWith(".bak")
                    ) {
                        files += Triple(id, name, modified)
                    }
                }
            }
            val sorted = files.sortedByDescending { it.third }
            val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            sorted.forEachIndexed { index, (id, _, modified) ->
                val tooMany = index >= keep
                val tooOld = modified in 1 until cutoff && index > 0
                if (tooMany || tooOld) {
                    val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri, id
                    )
                    runCatching {
                        DocumentsContract.deleteDocument(
                            context.contentResolver, documentUri
                        )
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------- import

    /**
     * Async entry point used by the import screen. The file kind
     * is judged by content (see ImportFileType): bank PDF
     * statements (embedded text, OCR fallback for scans) and
     * statement photos/screenshots (OCR) plus the synchronous
     * CSV/XLSX/JSON reader. Statement rows become a normal import
     * table, so mapping, preview, duplicate detection, wallet
     * choice and confirmation are the existing flow. Anything
     * else - a video, an old .xls, binary garbage - is refused
     * instead of being parsed as CSV text.
     */
    suspend fun readImportFileAsync(
        sourceName: String,
        bytes: ByteArray
    ): ImportTable =
        when (ImportFileType.detect(sourceName, bytes)) {
            ImportFileKind.PDF -> statementTable(
                sourceName,
                PdfStatementReader.read(context, bytes)
            )
            ImportFileKind.IMAGE -> statementTable(
                sourceName,
                PdfStatementReader.readImage(bytes)
            )
            ImportFileKind.UNKNOWN -> throw IllegalArgumentException(
                "Unsupported import file"
            )
            else -> readImportFile(sourceName, bytes)
        }

    private fun statementTable(
        sourceName: String,
        statementRows: List<PdfStatementRow>
    ): ImportTable {
        val rows = mutableListOf(
            listOf("Date", "Amount", "Type", "Wallet", "Note", "Balance")
        )
        for (row in statementRows) {
            rows += listOf(
                row.dateText,
                DecimalText.minorToDecimal(row.amountMinor, "BDT"),
                row.type,
                // Wallet stays blank: the user picks the wallet
                // in the preview (confirmation step).
                "",
                row.description,
                row.balanceMinor?.let {
                    DecimalText.minorToDecimal(it, "BDT")
                } ?: ""
            )
        }
        return ImportTable(
            sourceName, rows.first(), rows, statement = true
        )
    }

    fun readImportFile(sourceName: String, bytes: ByteArray): ImportTable =
        when (ImportFileType.detect(sourceName, bytes)) {
            ImportFileKind.PDF, ImportFileKind.IMAGE ->
                throw PdfImportException(PdfImportError.UNREADABLE)
            ImportFileKind.XLSX -> {
                val rows = try {
                    XlsxFormat.readFirstSheet(bytes)
                } catch (error: Exception) {
                    throw IllegalArgumentException(
                        "This file is not a valid XLSX spreadsheet"
                    )
                }
                tableFromRows(sourceName, rows)
            }
            ImportFileKind.JSON -> readJsonImport(sourceName, bytes)
            ImportFileKind.CSV -> {
                val text = ImportFileType.decodeText(bytes)
                    ?: throw IllegalArgumentException(
                        "This file is not readable text"
                    )
                val delimiter = CsvFormat.detectDelimiter(text)
                val rows = CsvFormat.parse(text, delimiter)
                require(rows.any { it.size >= 2 }) {
                    "No columns found in the file"
                }
                tableFromRows(sourceName, rows)
            }
            ImportFileKind.UNKNOWN -> throw IllegalArgumentException(
                "Unsupported import file"
            )
        }

    private fun tableFromRows(
        sourceName: String,
        rows: List<List<String>>
    ): ImportTable {
        require(rows.isNotEmpty()) { "No rows found in the file" }
        val width = rows.maxOf { it.size }
        val normalized = rows.map { row ->
            row + List(width - row.size) { "" }
        }
        return ImportTable(
            sourceName = sourceName,
            headers = normalized.first(),
            rows = normalized
        )
    }

    private fun readJsonImport(sourceName: String, bytes: ByteArray): ImportTable {
        val parsed = runCatching {
            JsonMini.parse(
                ImportFileType.decodeText(bytes)
                    ?: throw IllegalArgumentException(
                        "This file is not valid JSON"
                    )
            )
        }.getOrNull() ?: throw IllegalArgumentException(
            "This file is not valid JSON"
        )
        val items: List<*> = when (parsed) {
            is List<*> -> parsed
            is Map<*, *> -> {
                val records = parsed["records"] as? List<*>
                records ?: throw IllegalArgumentException(
                    "JSON must be a list or contain a \"records\" list"
                )
            }
            else -> throw IllegalArgumentException(
                "JSON must be a list of records"
            )
        }
        require(items.isNotEmpty()) { "No records found in the JSON file" }
        val headers = mutableListOf<String>()
        for (item in items) {
            val map = item as? Map<*, *>
                ?: throw IllegalArgumentException(
                    "Every JSON record must be an object"
                )
            for (key in map.keys) {
                val name = key.toString()
                if (name !in headers) headers += name
            }
        }
        val rows = mutableListOf<List<String>>(headers.toList())
        for (item in items) {
            val map = item as Map<*, *>
            rows += headers.map { header ->
                when (val value = map[header]) {
                    null -> ""
                    is String -> value
                    is Boolean -> value.toString()
                    is Number -> value.toString()
                    else -> ""
                }
            }
        }
        return ImportTable(sourceName, headers, rows)
    }

    fun guessMapping(table: ImportTable): ImportMapping {
        val headers = table.headers
        return ImportMapping(
            dateColumn = ImportParse.guessColumn(headers, "date"),
            amountColumn = ImportParse.guessColumn(headers, "amount"),
            typeColumn = ImportParse.guessColumn(headers, "type"),
            categoryColumn = ImportParse.guessColumn(headers, "category"),
            walletColumn = ImportParse.guessColumn(headers, "wallet"),
            noteColumn = ImportParse.guessColumn(headers, "note"),
            payeeColumn = ImportParse.guessColumn(headers, "payee"),
            delimiter = ',',
            dateFormat = ImportDateFormat.AUTO,
            hasHeader = true
        )
    }

    suspend fun analyzeImport(
        table: ImportTable,
        mapping: ImportMapping,
        currency: String = "BDT",
        defaultWalletName: String = ""
    ): ImportAnalysis {
        val dao = db.backupDao()
        val wallets = dao.getAllWallets().filter { it.deletedAt == null }
        val categories = dao.getAllCategories()
        val records = dao.getAllRecords().filter { it.deletedAt == null }
        val walletNameById = wallets.associate { it.id to it.name }
        val categoryNameById = categories.associate { it.id to it.name }
        val existingKeys = records.map { record ->
            ImportParse.duplicateKey(
                dayBucketMillis = ImportParse.dayBucket(record.dateTime),
                type = record.type,
                amountMinor = record.amountMinor,
                walletName = walletNameById[record.walletId] ?: "",
                categoryName = categoryNameById[record.categoryId] ?: "",
                note = record.note
            )
        }.toMutableSet()

        val dataRows = if (mapping.hasHeader) table.rows.drop(1) else table.rows
        val results = dataRows.mapIndexed { index, row ->
            fun cell(column: Int): String =
                if (column in row.indices) row[column].trim() else ""
            val dateText = cell(mapping.dateColumn)
            val amountText = cell(mapping.amountColumn)
            val typeText = cell(mapping.typeColumn)
            val walletName = cell(mapping.walletColumn)
            val categoryName = cell(mapping.categoryColumn)
            val note = cell(mapping.noteColumn)
            val payee = cell(mapping.payeeColumn)

            val dateMillis = if (mapping.dateColumn >= 0) {
                ImportParse.parseDateMillis(dateText, mapping.dateFormat)
            } else {
                null
            }
            val signedAmount = if (mapping.amountColumn >= 0) {
                DecimalText.parseAmountMinor(amountText, currency)
            } else {
                null
            }
            val type = ImportParse.parseType(typeText, signedAmount)
            val error = when {
                mapping.dateColumn < 0 -> "Choose the date column"
                mapping.amountColumn < 0 -> "Choose the amount column"
                dateMillis == null -> "Date could not be read: $dateText"
                signedAmount == null -> "Amount could not be read: $amountText"
                signedAmount == 0L -> "Amount is zero"
                type == null -> "Type could not be read: $typeText"
                else -> null
            }
            val amountMinor = signedAmount?.let { kotlin.math.abs(it) }
            var duplicate = false
            if (error == null && dateMillis != null && amountMinor != null &&
                type != null
            ) {
                val key = ImportParse.duplicateKey(
                    dayBucketMillis = ImportParse.dayBucket(dateMillis),
                    type = type,
                    amountMinor = amountMinor,
                    walletName = walletName.ifBlank { defaultWalletName },
                    categoryName = categoryName,
                    note = note
                )
                duplicate = !existingKeys.add(key)
            }
            ImportRowResult(
                rowIndex = index,
                dateMillis = dateMillis,
                amountMinor = amountMinor,
                type = type,
                walletName = walletName,
                categoryName = categoryName,
                note = note,
                payee = payee,
                duplicate = duplicate,
                error = error
            )
        }
        return ImportAnalysis(
            results = results,
            validCount = results.count { it.valid },
            duplicateCount = results.count { it.duplicate },
            errorCount = results.count { it.error != null }
        )
    }

    /**
     * Applies the valid, non-duplicate rows in one transaction.
     * Unknown wallets/categories are created when [createUnknown] is
     * true; otherwise rows fall back to [defaultWalletId] / no category.
     */
    suspend fun applyImport(
        sourceName: String,
        analysis: ImportAnalysis,
        createUnknown: Boolean,
        defaultWalletId: String?,
        currency: String = "BDT"
    ): ImportBatchEntity {
        val now = System.currentTimeMillis()
        val batch = ImportBatchEntity(
            id = UUID.randomUUID().toString(),
            sourceName = sourceName,
            recordCount = 0,
            skippedCount = analysis.duplicateCount + analysis.errorCount,
            createdAt = now,
            updatedAt = now
        )
        var imported = 0
        val importedRecordIds = mutableListOf<String>()
        db.withTransaction {
            val dao = db.backupDao()
            val importProfileId = settingsStore.activeProfileId.value
            val wallets = dao.getAllWallets()
                .filter {
                    it.deletedAt == null && it.profileId == importProfileId
                }
                .toMutableList()
            val categories = dao.getAllCategories()
                .filter { it.profileId == importProfileId }
                .toMutableList()
            val contacts = dao.getAllContacts()
                .filter {
                    it.deletedAt == null && it.profileId == importProfileId
                }
                .toMutableList()
            var walletSort = (wallets.maxOfOrNull { it.sortOrder } ?: -1) + 1
            var categorySort = (categories.maxOfOrNull { it.sortOrder } ?: -1) + 1

            fun findWallet(name: String): WalletEntity? =
                wallets.firstOrNull {
                    it.name.equals(name, ignoreCase = true)
                }

            suspend fun walletFor(name: String): WalletEntity? {
                if (name.isBlank()) {
                    return wallets.firstOrNull { it.id == defaultWalletId }
                }
                findWallet(name)?.let { return it }
                if (!createUnknown) {
                    return wallets.firstOrNull { it.id == defaultWalletId }
                }
                val wallet = WalletEntity(
                    id = UUID.randomUUID().toString(),
                    profileId = importProfileId,
                    name = name,
                    type = "OTHER",
                    currency = currency,
                    icon = "wallet",
                    colorHex = "#0F6B5B",
                    openingBalanceMinor = 0L,
                    sortOrder = walletSort++,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertAllWallets(listOf(wallet))
                wallets += wallet
                return wallet
            }

            suspend fun categoryFor(name: String, type: String): CategoryEntity? {
                if (name.isBlank() || type == "TRANSFER") return null
                categories.firstOrNull {
                    it.type == type &&
                        (it.name.equals(name, ignoreCase = true) ||
                            it.nameBn?.equals(name, ignoreCase = true) == true)
                }?.let { return it }
                if (!createUnknown) return null
                val category = CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    profileId = importProfileId,
                    name = name,
                    type = type,
                    icon = "category",
                    colorHex = "#475467",
                    sortOrder = categorySort++,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertAllCategories(listOf(category))
                categories += category
                return category
            }

            suspend fun contactFor(name: String): ContactEntity? {
                if (name.isBlank()) return null
                contacts.firstOrNull {
                    it.name.equals(name, ignoreCase = true)
                }?.let { return it }
                val contact = ContactEntity(
                    id = UUID.randomUUID().toString(),
                    profileId = importProfileId,
                    name = name,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertAllContacts(listOf(contact))
                contacts += contact
                return contact
            }

            val newRecords = mutableListOf<RecordEntity>()
            for (result in analysis.results) {
                if (!result.valid) continue
                val type = result.type ?: continue
                val wallet = walletFor(result.walletName) ?: continue
                val category = categoryFor(result.categoryName, type)
                val contact = contactFor(result.payee)
                var toWalletId: String? = null
                if (type == "TRANSFER") {
                    val destination = walletFor(result.payee)
                    if (destination == null || destination.id == wallet.id) {
                        continue
                    }
                    toWalletId = destination.id
                }
                newRecords += RecordEntity(
                    id = UUID.randomUUID().toString(),
                    profileId = wallet.profileId,
                    type = type,
                    walletId = wallet.id,
                    amountMinor = result.amountMinor ?: continue,
                    currency = wallet.currency,
                    categoryId = category?.id,
                    dateTime = result.dateMillis ?: continue,
                    note = result.note,
                    contactId = if (type == "TRANSFER") null else contact?.id,
                    toWalletId = toWalletId,
                    receivedAmountMinor = if (type == "TRANSFER") {
                        result.amountMinor
                    } else {
                        null
                    },
                    receivedCurrency = if (type == "TRANSFER") {
                        wallet.currency
                    } else {
                        null
                    },
                    source = "IMPORT",
                    sourceRefId = batch.id,
                    importBatchId = batch.id,
                    createdAt = now,
                    updatedAt = now
                )
                imported++
            }
            dao.insertAllRecords(newRecords)
            importedRecordIds += newRecords.map { it.id }
            db.importBatchDao().insert(
                batch.copy(
                    recordCount = imported,
                    skippedCount = analysis.results.size - imported
                )
            )
        }
        // M11 Magic Rules also run on imported records (kit 5.17),
        // once each, after the import transaction has committed.
        importedRecordIds.forEach { recordId ->
            runCatching { finance.applyMagicRules(recordId) }
        }
        return batch.copy(recordCount = imported)
    }

    fun importBatches() = db.importBatchDao().observeAll()

    /** Undoes an import within 24 hours by deleting its records. */
    suspend fun undoImport(batchId: String): Boolean {
        val batch = db.importBatchDao().getById(batchId) ?: return false
        if (batch.undoneAt != null) return false
        val now = System.currentTimeMillis()
        if (now - batch.createdAt > 24L * 60 * 60 * 1000) return false
        db.withTransaction {
            db.importBatchDao().deleteSplitsForBatch(batchId)
            db.importBatchDao().deleteLabelsForBatch(batchId)
            db.importBatchDao().deleteRecordsForBatch(batchId)
            db.importBatchDao().update(
                batch.copy(undoneAt = now, updatedAt = now)
            )
        }
        return true
    }

    // --------------------------------------------------------- trash purge

    /** Permanently deletes trash older than 30 days; returns the count. */
    suspend fun purgeTrash(): Int {
        val cutoff = System.currentTimeMillis() - TRASH_RETENTION_MILLIS
        val count = db.backupDao().getAllDeleted_records()
            .count { it.deletedAt < cutoff }
        if (count > 0) {
            db.deletedRecordDao().purgeOlderThan(cutoff)
        }
        settingsStore.setTrashPurgeResult(System.currentTimeMillis(), count)
        return count
    }

    suspend fun trashCount(): Int = db.backupDao().getAllDeleted_records().size

    companion object {
        const val BACKUP_MAGIC = "HISABNEST-BACKUP"

        /** M8: tables that travel to Firestore (see syncSnapshot). */
        val SYNCABLE_TABLES: Set<String> = setOf(
            // Profiles sync so profile-owned rows keep their owner
            // on other devices. ProfileEntity has no deletedAt:
            // deletes travel as sync tombstones and are applied as
            // hard deletes (see applySyncRows/insertTables).
            "profiles",
            "wallets", "categories", "labels", "records", "record_splits",
            "record_labels", "record_templates", "deleted_records",
            "budgets", "goals", "goal_txs", "vault_entries", "dps_plans",
            "dps_installments", "bills", "bill_occurrences",
            "planned_payments", "contacts", "card_profiles", "loans",
            "loan_payments", "emi_plans", "emi_installments",
            // M10 life tables (receipts stay home: image files are
            // not in Firestore; they travel in the backup file).
            "consumable_items", "consumable_logs", "investment_accounts", "holdings", "shopping_lists", "shopping_items", "invoices", "invoice_items", "orders", "order_items", "loyalty_cards", "places",
            // M11: rules, reconciliations and groups sync like other
            // user data. The Pay and Track allowlist and review inbox
            // stay on this phone (installed apps differ; pending
            // snippets are finance text that never leaves the device
            // except inside the user's own encrypted backup).
            "magic_rules", "bank_reconciliations", "groups", "group_members", "group_expenses", "group_expense_shares", "group_settlements",
            // Warranty rows sync; photo bytes/file name stay home
            // (stripped in syncSnapshot, restored from backup only).
            "warranties"
        )
        const val BACKUP_VERSION = 1L
        // M10 attachment caps: one receipt photo, and the whole set.
        const val MAX_ATTACHMENT_BYTES = 8 * 1024 * 1024
        const val MAX_ATTACHMENTS_TOTAL_BYTES = 64 * 1024 * 1024
        const val TRASH_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000

        private val KNOWN_SETTING_KEYS = setOf(
            "themeMode", "accentColor", "hideBalance", "cycleStartDay", "weekStartDay",
            "weekendDays", "dashboardCards", "dashboardWarrantyIntroduced",
            "dailyReminderEnabled",
            "dailyReminderHour", "dailyReminderMinute", "billRemindersEnabled",
            "budgetAlertsEnabled", "goalMilestoneEnabled",
            "rebateUnearnedFlatInterest", "autoBackupEnabled",
            "autoBackupFrequency", "autoBackupWifiOnly", "autoBackupKeep",
            // M7 profile/widget/consent keys (snapshot writes them;
            // they were missing here, so restore silently dropped them).
            "profileName", "profilePhotoUrl", "mainCurrency",
            "widgetShowBalance",
            "widgetWalletId", "widgetTheme",
            // M9 model choice only. AI consent/usage and the API key
            // are deliberately absent and can never be restored.
            "aiModelSpeed", "aiCustomModel",
            // M10 consumable preferences.
            "consumableBatchDaily", "showWellnessCard",
            // Active profile (snapshot writes it; pre-profile
            // backups lack it and restore lands on 'personal').
            "activeProfileId", "homeSectionsByProfile",
            "quickShortcutsByProfile"
        )
    }
}
