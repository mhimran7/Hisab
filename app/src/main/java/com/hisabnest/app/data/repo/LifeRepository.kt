package com.hisabnest.app.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.withTransaction
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.ConsumableItemEntity
import com.hisabnest.app.data.local.ConsumableLogEntity
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.HoldingEntity
import com.hisabnest.app.data.local.InvestmentAccountEntity
import com.hisabnest.app.data.local.InvoiceEntity
import com.hisabnest.app.data.local.InvoiceItemEntity
import com.hisabnest.app.data.local.LabelEntity
import com.hisabnest.app.data.local.LoyaltyCardEntity
import com.hisabnest.app.data.local.OrderEntity
import com.hisabnest.app.data.local.OrderItemEntity
import com.hisabnest.app.data.local.PlaceEntity
import com.hisabnest.app.data.local.ReceiptEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.ShoppingItemEntity
import com.hisabnest.app.data.local.ShoppingListEntity
import com.hisabnest.app.data.local.WarrantyEntity
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.domain.ConsumableMath
import com.hisabnest.app.domain.InvoiceMath
import com.hisabnest.app.domain.ScaledDecimal
import com.hisabnest.app.domain.ShoppingMath
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Default consumables (kit 4.4) and symbol pick lists (kit 5.11). */
object LifeDefaults {

    /**
     * Seeded once. Tea/coffee/cigarette carry common editable prices
     * so quick tiles work immediately; fuel starts at 0 because the
     * pump rate changes and must be set by the user before logging
     * (a zero price log is refused, never silently recorded).
     */
    fun consumableItems(now: Long): List<ConsumableItemEntity> = listOf(
        ConsumableItemEntity(
            id = "cons_tea", key = "TEA", name = "Tea", nameBn = "চা",
            unit = "CUP", unitPriceMinor = 1000L, sortOrder = 0,
            createdAt = now, updatedAt = now
        ),
        ConsumableItemEntity(
            id = "cons_coffee", key = "COFFEE", name = "Coffee",
            nameBn = "কফি", unit = "CUP", unitPriceMinor = 5000L,
            sortOrder = 1, createdAt = now, updatedAt = now
        ),
        ConsumableItemEntity(
            id = "cons_cigarette", key = "CIGARETTE", name = "Cigarette",
            nameBn = "সিগারেট", unit = "PCS", unitPriceMinor = 1500L,
            sortOrder = 2, createdAt = now, updatedAt = now
        ),
        ConsumableItemEntity(
            id = "cons_petrol", key = "PETROL", name = "Petrol",
            nameBn = "পেট্রল", unit = "LITER", unitPriceMinor = 0L,
            sortOrder = 3, createdAt = now, updatedAt = now
        ),
        ConsumableItemEntity(
            id = "cons_octane", key = "OCTANE", name = "Octane",
            nameBn = "অকটেন", unit = "LITER", unitPriceMinor = 0L,
            sortOrder = 4, createdAt = now, updatedAt = now
        ),
        ConsumableItemEntity(
            id = "cons_custom", key = "CUSTOM", name = "Custom",
            nameBn = "কাস্টম", unit = "PCS", unitPriceMinor = 0L,
            enabled = false, sortOrder = 5,
            createdAt = now, updatedAt = now
        )
    )

    /** Common crypto symbols for the picker (manual entry also works). */
    val cryptoSymbols = listOf(
        "BTC" to "Bitcoin", "ETH" to "Ethereum", "USDT" to "Tether",
        "BNB" to "BNB", "SOL" to "Solana", "XRP" to "XRP",
        "ADA" to "Cardano", "DOGE" to "Dogecoin", "TRX" to "TRON",
        "TON" to "Toncoin", "DOT" to "Polkadot", "MATIC" to "Polygon",
        "LTC" to "Litecoin", "SHIB" to "Shiba Inu", "AVAX" to "Avalanche",
        "LINK" to "Chainlink", "XLM" to "Stellar", "ATOM" to "Cosmos",
        "NEAR" to "NEAR Protocol", "UNI" to "Uniswap"
    )

    /** A few well-known stock symbols; manual entry covers the rest. */
    val stockSymbols = listOf(
        "GP" to "Grameenphone (DSE)", "SQURPHARMA" to "Square Pharma (DSE)",
        "BRACBANK" to "BRAC Bank (DSE)", "BATBC" to "BAT Bangladesh (DSE)",
        "AAPL" to "Apple", "MSFT" to "Microsoft", "GOOGL" to "Alphabet",
        "AMZN" to "Amazon", "TSLA" to "Tesla", "META" to "Meta",
        "NVDA" to "NVIDIA", "NFLX" to "Netflix"
    )
}

enum class ConsumableLogError { NEEDS_PRICE, NO_WALLET, ITEM_MISSING }

data class ConsumableLogResult(
    val log: ConsumableLogEntity? = null,
    val error: ConsumableLogError? = null,
    val overDailyLimit: Boolean = false,
    val overMonthlyLimit: Boolean = false
)

/**
 * M10 life features (kit 5.11-5.14): consumables, investments,
 * shopping, invoices/orders, loyalty cards, receipts, contacts,
 * places and labels. Money movement always goes through real
 * records so wallet balances, budgets and stats stay consistent;
 * investments and orders are tracking-only and move no money.
 */
@Singleton
class LifeRepository @Inject constructor(
    private val db: AppDatabase,
    @ApplicationContext private val context: Context,
    private val finance: FinanceRepository,
    private val settingsStore: SettingsStore
) {
    private val dao get() = db.lifeDao()

    // All flows are scoped to the active profile; child rows
    // (logs, holdings, list/invoice/order items) follow their
    // parent. Places have no profileId and stay shared.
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

    val consumableItems: Flow<List<ConsumableItemEntity>> =
        dao.observeConsumableItems().scopedBy { it.profileId }
    val consumableLogs: Flow<List<ConsumableLogEntity>> =
        dao.observeConsumableLogs().scopedByParent(
            consumableItems.map { list -> list.map { it.id }.toSet() }
        ) { it.itemId }
    val investmentAccounts: Flow<List<InvestmentAccountEntity>> =
        dao.observeInvestmentAccounts().scopedBy { it.profileId }
    val holdings: Flow<List<HoldingEntity>> =
        dao.observeHoldings().scopedByParent(
            investmentAccounts.map { list -> list.map { it.id }.toSet() }
        ) { it.accountId }
    val shoppingLists: Flow<List<ShoppingListEntity>> =
        dao.observeShoppingLists().scopedBy { it.profileId }
    val shoppingItems: Flow<List<ShoppingItemEntity>> =
        dao.observeShoppingItems().scopedByParent(
            shoppingLists.map { list -> list.map { it.id }.toSet() }
        ) { it.listId }
    val invoices: Flow<List<InvoiceEntity>> =
        dao.observeInvoices().scopedBy { it.profileId }
    val invoiceItems: Flow<List<InvoiceItemEntity>> =
        dao.observeInvoiceItems().scopedByParent(
            invoices.map { list -> list.map { it.id }.toSet() }
        ) { it.invoiceId }
    val orders: Flow<List<OrderEntity>> =
        dao.observeOrders().scopedBy { it.profileId }
    val orderItems: Flow<List<OrderItemEntity>> =
        dao.observeOrderItems().scopedByParent(
            orders.map { list -> list.map { it.id }.toSet() }
        ) { it.orderId }
    val loyaltyCards: Flow<List<LoyaltyCardEntity>> =
        dao.observeLoyaltyCards().scopedBy { it.profileId }
    val receipts: Flow<List<ReceiptEntity>> =
        dao.observeReceipts().scopedBy { it.profileId }
    val warranties: Flow<List<WarrantyEntity>> =
        dao.observeWarranties().scopedBy { it.profileId }
    val places: Flow<List<PlaceEntity>> = dao.observePlaces()
    val contacts: Flow<List<ContactEntity>> =
        db.contactDao().observeAll().scopedBy { it.profileId }
    val labels: Flow<List<LabelEntity>> =
        db.labelDao().observeAll().scopedBy { it.profileId }
    val labelUsage = combine(
        db.recordLabelDao().observeUsageCounts(), labels
    ) { usage, scopedLabels ->
        val ids = scopedLabels.map { it.id }.toSet()
        usage.filter { it.labelId in ids }
    }

    // ------------------------------------------------------ consumables

    suspend fun saveConsumableItem(
        item: ConsumableItemEntity
    ): ConsumableItemEntity {
        val now = System.currentTimeMillis()
        val toSave = if (item.id.isBlank()) {
            item.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            item.copy(updatedAt = now, rev = item.rev + 1)
        }
        dao.insertConsumableItem(toSave)
        return toSave
    }

    /** Soft delete: past logs and their records stay untouched. */
    suspend fun deleteConsumableItem(item: ConsumableItemEntity) {
        val now = System.currentTimeMillis()
        dao.updateConsumableItem(
            item.copy(deletedAt = now, updatedAt = now, rev = item.rev + 1)
        )
    }

    /**
     * Logs [quantityMilli] of an item and creates (or, when the
     * batched-daily setting is on, updates) its expense record.
     * Refuses with a clear error when the price is unset or no wallet
     * exists; never creates a zero-amount record.
     */
    suspend fun logConsumable(
        itemId: String,
        quantityMilli: Long
    ): ConsumableLogResult {
        require(quantityMilli > 0L) { "Quantity must be positive" }
        val item = dao.consumableItem(itemId)
            ?: return ConsumableLogResult(
                error = ConsumableLogError.ITEM_MISSING
            )
        if (item.unitPriceMinor <= 0L) {
            return ConsumableLogResult(error = ConsumableLogError.NEEDS_PRICE)
        }
        val wallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        val wallet = wallets.firstOrNull { it.wallet.id == item.walletId }
            ?.wallet
            ?: wallets.firstOrNull()?.wallet
            ?: return ConsumableLogResult(
                error = ConsumableLogError.NO_WALLET
            )
        val categories = finance.categories.first()
        val (categoryId, subCategoryId) = resolveCategory(item, categories)
        val now = System.currentTimeMillis()
        val total = ConsumableMath.logTotalMinor(
            quantityMilli, item.unitPriceMinor
        )
        if (total <= 0L) {
            return ConsumableLogResult(error = ConsumableLogError.NEEDS_PRICE)
        }
        val batch = settingsStore.settings.first().consumableBatchDaily
        val logId = UUID.randomUUID().toString()
        var savedLog: ConsumableLogEntity? = null
        db.withTransaction {
            val recordId: String
            if (batch) {
                val dayStart = startOfDay(now)
                val todaysLogs = dao.consumableLogsInRange(
                    item.id, dayStart, dayStart + DAY_MILLIS
                ).filter { it.batched && it.recordId != null }
                val existingRecordId = todaysLogs.firstOrNull()?.recordId
                val dayQuantity = todaysLogs.sumOf { it.quantityMilli } +
                    quantityMilli
                val dayTotal = todaysLogs.sumOf { it.totalMinor } + total
                recordId = existingRecordId ?: UUID.randomUUID().toString()
                val existing = existingRecordId?.let {
                    db.recordDao().getById(it)
                }
                db.recordDao().insert(
                    RecordEntity(
                        id = recordId,
                        type = "EXPENSE",
                        walletId = wallet.id,
                        amountMinor = dayTotal,
                        currency = wallet.currency,
                        categoryId = categoryId,
                        subCategoryId = subCategoryId,
                        dateTime = existing?.dateTime ?: now,
                        note = consumableNote(item, dayQuantity),
                        profileId = wallet.profileId,
                        source = "CONSUMABLE",
                        sourceRefId = item.id,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now,
                        rev = (existing?.rev ?: 0) + 1
                    )
                )
            } else {
                recordId = UUID.randomUUID().toString()
                db.recordDao().insert(
                    RecordEntity(
                        id = recordId,
                        type = "EXPENSE",
                        walletId = wallet.id,
                        amountMinor = total,
                        currency = wallet.currency,
                        categoryId = categoryId,
                        subCategoryId = subCategoryId,
                        dateTime = now,
                        note = consumableNote(item, quantityMilli),
                        profileId = wallet.profileId,
                        source = "CONSUMABLE",
                        sourceRefId = item.id,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            val log = ConsumableLogEntity(
                id = logId,
                itemId = item.id,
                quantityMilli = quantityMilli,
                unitPriceMinor = item.unitPriceMinor,
                totalMinor = total,
                currency = wallet.currency,
                dateTime = now,
                walletId = wallet.id,
                categoryId = categoryId,
                recordId = recordId,
                batched = batch,
                createdAt = now,
                updatedAt = now
            )
            dao.insertConsumableLog(log)
            savedLog = log
        }
        runCatching { finance.checkBudgetAlerts() }
        val dayUsed = quantityInRange(item.id, startOfDay(now), DAY_MILLIS)
        val monthStart = startOfMonth(now)
        val monthUsed = quantityInRange(
            item.id, monthStart, startOfNextMonth(now) - monthStart
        )
        return ConsumableLogResult(
            log = savedLog,
            overDailyLimit = ConsumableMath.isOverLimit(
                dayUsed, item.dailyLimitMilli
            ),
            overMonthlyLimit = ConsumableMath.isOverLimit(
                monthUsed, item.monthlyLimitMilli
            )
        )
    }

    /**
     * Undoes the most recent log: removes it and deletes or shrinks
     * its expense record so balances return exactly.
     */
    suspend fun undoLastConsumableLog(): Boolean {
        val log = dao.lastConsumableLog() ?: return false
        db.withTransaction {
            dao.deleteConsumableLog(log.id)
            val recordId = log.recordId ?: return@withTransaction
            val record = db.recordDao().getById(recordId)
                ?: return@withTransaction
            if (!log.batched) {
                db.recordDao().deleteById(recordId)
            } else {
                val dayStart = startOfDay(log.dateTime)
                val remaining = dao.consumableLogsInRange(
                    log.itemId, dayStart, dayStart + DAY_MILLIS
                ).filter { it.batched && it.recordId == recordId }
                if (remaining.isEmpty()) {
                    db.recordDao().deleteById(recordId)
                } else {
                    val item = dao.consumableItem(log.itemId)
                    db.recordDao().insert(
                        record.copy(
                            amountMinor = remaining.sumOf { it.totalMinor },
                            note = if (item != null) {
                                consumableNote(
                                    item,
                                    remaining.sumOf { it.quantityMilli }
                                )
                            } else {
                                record.note
                            },
                            updatedAt = System.currentTimeMillis(),
                            rev = record.rev + 1
                        )
                    )
                }
            }
        }
        return true
    }

    private suspend fun quantityInRange(
        itemId: String,
        from: Long,
        spanMillis: Long
    ): Long = dao.consumableLogsInRange(itemId, from, from + spanMillis)
        .sumOf { it.quantityMilli }

    private fun consumableNote(
        item: ConsumableItemEntity,
        quantityMilli: Long
    ): String {
        val qty = ScaledDecimal.format(
            quantityMilli, ScaledDecimal.MILLI_DIGITS
        )
        val shop = item.shopName.trim()
        return if (shop.isEmpty()) {
            "${item.name} x$qty"
        } else {
            "${item.name} x$qty · $shop"
        }
    }

    /**
     * Item's mapped category wins; otherwise the kit default mapping
     * by stable category id, then any expense category. A chosen
     * subcategory is stored as subCategoryId under its parent.
     */
    private fun resolveCategory(
        item: ConsumableItemEntity,
        categories: List<CategoryEntity>
    ): Pair<String?, String?> {
        fun pairFor(category: CategoryEntity?): Pair<String?, String?> =
            when {
                category == null -> null to null
                category.parentId != null ->
                    category.parentId to category.id
                else -> category.id to null
            }
        val mapped = categories.firstOrNull { it.id == item.categoryId }
        if (mapped != null) return pairFor(mapped)
        val defaultId = when (item.key) {
            "TEA", "COFFEE" -> "cat_exp_food_tea"
            "PETROL", "OCTANE" -> "cat_exp_transport_fuel"
            else -> "cat_exp_other"
        }
        val byDefault = categories.firstOrNull { it.id == defaultId }
        if (byDefault != null) return pairFor(byDefault)
        return pairFor(
            categories.firstOrNull {
                it.type == "EXPENSE" && it.parentId == null
            }
        )
    }

    /** Normalizes a picked category into (parentId, subCategoryId). */
    private fun categoryPair(
        categoryId: String?,
        categories: List<CategoryEntity>
    ): Pair<String?, String?> {
        val category = categories.firstOrNull { it.id == categoryId }
            ?: return null to null
        return if (category.parentId != null) {
            category.parentId to category.id
        } else {
            category.id to null
        }
    }

    // ------------------------------------------------------ investments

    suspend fun saveInvestmentAccount(
        account: InvestmentAccountEntity
    ): InvestmentAccountEntity {
        val now = System.currentTimeMillis()
        val toSave = if (account.id.isBlank()) {
            account.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            account.copy(updatedAt = now, rev = account.rev + 1)
        }
        dao.insertInvestmentAccount(toSave)
        return toSave
    }

    /** Soft-deletes the account and its holdings together. */
    suspend fun deleteInvestmentAccount(account: InvestmentAccountEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.holdingsOfAccount(account.id)
                .forEach { holding ->
                    dao.updateHolding(
                        holding.copy(
                            deletedAt = now, updatedAt = now,
                            rev = holding.rev + 1
                        )
                    )
                }
            dao.updateInvestmentAccount(
                account.copy(
                    deletedAt = now, updatedAt = now, rev = account.rev + 1
                )
            )
        }
    }

    suspend fun adjustInvestmentCash(
        account: InvestmentAccountEntity,
        newCashMinor: Long
    ) {
        dao.updateInvestmentAccount(
            account.copy(
                cashMinor = newCashMinor,
                updatedAt = System.currentTimeMillis(),
                rev = account.rev + 1
            )
        )
    }

    suspend fun saveHolding(holding: HoldingEntity): HoldingEntity {
        val now = System.currentTimeMillis()
        val toSave = if (holding.id.isBlank()) {
            holding.copy(
                id = UUID.randomUUID().toString(),
                createdAt = now, updatedAt = now
            )
        } else {
            holding.copy(updatedAt = now, rev = holding.rev + 1)
        }
        dao.insertHolding(toSave)
        return toSave
    }

    suspend fun deleteHolding(holding: HoldingEntity) {
        val now = System.currentTimeMillis()
        dao.updateHolding(
            holding.copy(deletedAt = now, updatedAt = now, rev = holding.rev + 1)
        )
    }

    suspend fun updateHoldingPrice(holding: HoldingEntity, priceMinor: Long) {
        val now = System.currentTimeMillis()
        dao.updateHolding(
            holding.copy(
                lastPriceMinor = priceMinor,
                lastPriceAt = now,
                updatedAt = now,
                rev = holding.rev + 1
            )
        )
    }

    // ------------------------------------------------------ shopping

    suspend fun saveShoppingList(
        list: ShoppingListEntity
    ): ShoppingListEntity {
        val now = System.currentTimeMillis()
        val toSave = if (list.id.isBlank()) {
            list.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            list.copy(updatedAt = now, rev = list.rev + 1)
        }
        dao.insertShoppingList(toSave)
        return toSave
    }

    suspend fun deleteShoppingList(list: ShoppingListEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.shoppingItemsOfList(list.id)
                .forEach { item ->
                    dao.updateShoppingItem(
                        item.copy(
                            deletedAt = now, updatedAt = now,
                            rev = item.rev + 1
                        )
                    )
                }
            dao.updateShoppingList(
                list.copy(deletedAt = now, updatedAt = now, rev = list.rev + 1)
            )
        }
    }

    suspend fun saveShoppingItem(
        item: ShoppingItemEntity
    ): ShoppingItemEntity {
        val now = System.currentTimeMillis()
        val toSave = if (item.id.isBlank()) {
            item.copy(
                id = UUID.randomUUID().toString(),
                createdAt = now, updatedAt = now
            )
        } else {
            item.copy(updatedAt = now, rev = item.rev + 1)
        }
        dao.insertShoppingItem(toSave)
        return toSave
    }

    suspend fun deleteShoppingItem(item: ShoppingItemEntity) {
        val now = System.currentTimeMillis()
        dao.updateShoppingItem(
            item.copy(deletedAt = now, updatedAt = now, rev = item.rev + 1)
        )
    }

    /**
     * Converts checked, not-yet-converted items into one expense
     * record with the estimated total. Items stay checked and gain
     * the record id, so converting twice never double-counts.
     * Returns the record id, or null when there is nothing to convert.
     */
    suspend fun convertCheckedToExpense(
        listId: String,
        walletId: String,
        categoryId: String?,
        dateTime: Long
    ): String? {
        val list = dao.shoppingList(listId) ?: return null
        val items = dao.shoppingItemsOfList(listId).filter {
            it.checked && it.convertedRecordId == null
        }
        if (items.isEmpty()) return null
        val total = ShoppingMath.totals(
            items.map { Triple(it.quantityMilli, it.estPriceMinor, true) }
        ).checkedMinor
        require(total > 0L) { "Checked items have no estimated price" }
        val wallet = finance.wallets.first()
            .firstOrNull { it.wallet.id == walletId }?.wallet
            ?: return null
        val (parentId, subId) = categoryPair(
            categoryId, finance.categories.first()
        )
        val now = System.currentTimeMillis()
        val recordId = UUID.randomUUID().toString()
        db.withTransaction {
            db.recordDao().insert(
                RecordEntity(
                    id = recordId,
                    type = "EXPENSE",
                    walletId = wallet.id,
                    amountMinor = total,
                    currency = wallet.currency,
                    categoryId = parentId,
                    subCategoryId = subId,
                    dateTime = dateTime,
                    note = list.name + ": " +
                        items.joinToString(", ") { it.name },
                    source = "MANUAL",
                    profileId = wallet.profileId,
                    sourceRefId = list.id,
                    createdAt = now,
                    updatedAt = now
                )
            )
            items.forEach { item ->
                dao.updateShoppingItem(
                    item.copy(
                        convertedRecordId = recordId,
                        updatedAt = now,
                        rev = item.rev + 1
                    )
                )
            }
        }
        runCatching { finance.checkBudgetAlerts() }
        return recordId
    }


    // ------------------------------------------------------ invoices

    suspend fun invoiceWithItems(
        id: String
    ): Pair<InvoiceEntity, List<InvoiceItemEntity>>? {
        val invoice = dao.invoice(id) ?: return null
        return invoice to dao.invoiceItems(id)
    }

    suspend fun orderWithItems(
        id: String
    ): Pair<OrderEntity, List<OrderItemEntity>>? {
        val order = dao.order(id) ?: return null
        return order to dao.orderItems(id)
    }

    suspend fun nextInvoiceNumber(): String =
        "INV-" + (dao.invoiceCount() + 1).toString().padStart(4, '0')

    /** Saves an invoice and replaces its line items atomically. */
    suspend fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>
    ): InvoiceEntity {
        val now = System.currentTimeMillis()
        val toSave = if (invoice.id.isBlank()) {
            invoice.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            invoice.copy(updatedAt = now, rev = invoice.rev + 1)
        }
        db.withTransaction {
            dao.insertInvoice(toSave)
            dao.deleteInvoiceItems(toSave.id)
            dao.insertInvoiceItems(
                items.mapIndexed { index, item ->
                    item.copy(
                        id = if (item.id.isBlank()) {
                            UUID.randomUUID().toString()
                        } else {
                            item.id
                        },
                        invoiceId = toSave.id,
                        sortOrder = index,
                        createdAt = if (item.createdAt == 0L) {
                            now
                        } else {
                            item.createdAt
                        },
                        updatedAt = now,
                        deletedAt = null
                    )
                }
            )
        }
        return toSave
    }

    suspend fun deleteInvoice(invoice: InvoiceEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.invoiceItems(invoice.id).forEach { item ->
                dao.insertInvoiceItems(
                    listOf(
                        item.copy(
                            deletedAt = now, updatedAt = now,
                            rev = item.rev + 1
                        )
                    )
                )
            }
            dao.updateInvoice(
                invoice.copy(
                    deletedAt = now, updatedAt = now, rev = invoice.rev + 1
                )
            )
        }
    }

    /**
     * Records a payment against an invoice: creates the income
     * record and raises paidMinor in one transaction. Paying the
     * full balance marks it PAID; a second full payment is refused
     * because the balance is already zero, so income never doubles.
     */
    suspend fun recordInvoicePayment(
        invoiceId: String,
        amountMinor: Long,
        walletId: String,
        categoryId: String?,
        dateTime: Long
    ): Boolean {
        require(amountMinor > 0L) { "Payment must be positive" }
        val invoice = dao.invoice(invoiceId) ?: return false
        if (invoice.status == "CANCELLED") return false
        val items = dao.invoiceItems(invoiceId)
        val totals = InvoiceMath.totals(
            items.map { it.quantityMilli to it.rateMinor },
            invoice.taxPercentX100,
            invoice.discountMinor,
            invoice.paidMinor
        )
        if (totals.balanceMinor <= 0L) return false
        require(amountMinor <= totals.balanceMinor) {
            "Payment exceeds the invoice balance"
        }
        val wallet = finance.wallets.first()
            .firstOrNull { it.wallet.id == walletId }?.wallet
            ?: return false
        val (parentId, subId) = categoryPair(
            categoryId, finance.categories.first()
        )
        val now = System.currentTimeMillis()
        val recordId = UUID.randomUUID().toString()
        val newPaid = invoice.paidMinor + amountMinor
        db.withTransaction {
            db.recordDao().insert(
                RecordEntity(
                    id = recordId,
                    type = "INCOME",
                    walletId = wallet.id,
                    amountMinor = amountMinor,
                    currency = invoice.currency,
                    categoryId = parentId,
                    subCategoryId = subId,
                    dateTime = dateTime,
                    note = "Invoice ${invoice.number}" +
                        if (invoice.clientName.isBlank()) {
                            ""
                        } else {
                            " · ${invoice.clientName}"
                        },
                    contactId = invoice.contactId,
                    profileId = invoice.profileId,
                    source = "MANUAL",
                    sourceRefId = invoice.id,
                    createdAt = now,
                    updatedAt = now
                )
            )
            dao.updateInvoice(
                invoice.copy(
                    paidMinor = newPaid,
                    status = if (newPaid >= totals.totalMinor) {
                        "PAID"
                    } else {
                        invoice.status
                    },
                    walletId = wallet.id,
                    paidRecordId = recordId,
                    updatedAt = now,
                    rev = invoice.rev + 1
                )
            )
        }
        return true
    }

    /**
     * Builds a shareable A4 invoice PDF in the export cache (same
     * FileProvider folder as M6 exports). Labels come from the UI so
     * the PDF follows the app language.
     */
    suspend fun invoicePdfFile(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        sellerName: String,
        labels: InvoicePdfLabels
    ): File = withContext(Dispatchers.IO) {
        val totals = InvoiceMath.totals(
            items.map { it.quantityMilli to it.rateMinor },
            invoice.taxPercentX100,
            invoice.discountMinor,
            invoice.paidMinor
        )
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        var pageNumber = 1
        var page = document.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber)
                .create()
        )
        var canvas = page.canvas
        val titlePaint = Paint().apply {
            textSize = 22f
            isFakeBoldText = true
            color = 0xFF10201D.toInt()
        }
        val boldPaint = Paint().apply {
            textSize = 12f
            isFakeBoldText = true
            color = 0xFF10201D.toInt()
        }
        val paint = Paint().apply {
            textSize = 12f
            color = 0xFF10201D.toInt()
        }
        val mutedPaint = Paint().apply {
            textSize = 11f
            color = 0xFF5B6B67.toInt()
        }
        var y = margin + 22f
        fun line(text: String, p: Paint = paint, gap: Float = 18f) {
            canvas.drawText(text, margin, y, p)
            y += gap
        }
        fun money(minor: Long): String =
            Money(minor, invoice.currency).format()
        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(
                    PdfDocument.PageInfo.Builder(
                        pageWidth, pageHeight, pageNumber
                    ).create()
                )
                canvas = page.canvas
                y = margin + 12f
            }
        }
        line(labels.invoice + " " + invoice.number, titlePaint, 30f)
        if (sellerName.isNotBlank()) line(sellerName, boldPaint)
        line(
            labels.billedTo + ": " + invoice.clientName.ifBlank { "-" }
        )
        line(
            labels.issueDate + ": " +
                java.text.SimpleDateFormat(
                    "dd MMM yyyy", java.util.Locale.US
                ).format(java.util.Date(invoice.issueDate)),
            mutedPaint
        )
        invoice.dueDate?.let { due ->
            line(
                labels.dueDate + ": " +
                    java.text.SimpleDateFormat(
                        "dd MMM yyyy", java.util.Locale.US
                    ).format(java.util.Date(due)),
                mutedPaint
            )
        }
        y += 10f
        for (item in items) {
            ensureSpace(36f)
            val qty = ScaledDecimal.format(
                item.quantityMilli, ScaledDecimal.MILLI_DIGITS
            )
            line(item.description, boldPaint, 16f)
            val detail = qty + " x " + money(item.rateMinor)
            canvas.drawText(detail, margin, y, mutedPaint)
            val amount = money(
                InvoiceMath.lineTotalMinor(
                    item.quantityMilli, item.rateMinor
                )
            )
            canvas.drawText(
                amount,
                pageWidth - margin - paint.measureText(amount),
                y,
                paint
            )
            y += 22f
        }
        ensureSpace(140f)
        y += 8f
        fun totalRow(label: String, minor: Long, bold: Boolean = false) {
            val p = if (bold) boldPaint else paint
            canvas.drawText(label, margin, y, p)
            val amount = money(minor)
            canvas.drawText(
                amount,
                pageWidth - margin - p.measureText(amount),
                y,
                p
            )
            y += 20f
        }
        totalRow(labels.subtotal, totals.subtotalMinor)
        if (totals.discountMinor > 0L) {
            totalRow(labels.discount, -totals.discountMinor)
        }
        if (totals.taxMinor > 0L) {
            val percent = ScaledDecimal.format(
                invoice.taxPercentX100.toLong(), 2
            )
            totalRow(labels.tax + " (" + percent + "%)", totals.taxMinor)
        }
        totalRow(labels.total, totals.totalMinor, bold = true)
        if (totals.paidMinor > 0L) {
            totalRow(labels.paid, totals.paidMinor)
            totalRow(labels.balance, totals.balanceMinor, bold = true)
        }
        if (invoice.notes.isNotBlank()) {
            y += 12f
            line(labels.notes, boldPaint)
            invoice.notes.lines().forEach { noteLine ->
                ensureSpace(20f)
                line(noteLine, paint)
            }
        }
        document.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "invoice-${invoice.number}.pdf")
        FileOutputStream(file).use { out -> document.writeTo(out) }
        document.close()
        file
    }

    // ------------------------------------------------------ orders

    suspend fun saveOrder(
        order: OrderEntity,
        items: List<OrderItemEntity>
    ): OrderEntity {
        val now = System.currentTimeMillis()
        val toSave = if (order.id.isBlank()) {
            order.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            order.copy(updatedAt = now, rev = order.rev + 1)
        }
        db.withTransaction {
            dao.insertOrder(toSave)
            dao.deleteOrderItems(toSave.id)
            dao.insertOrderItems(
                items.mapIndexed { index, item ->
                    item.copy(
                        id = if (item.id.isBlank()) {
                            UUID.randomUUID().toString()
                        } else {
                            item.id
                        },
                        orderId = toSave.id,
                        sortOrder = index,
                        createdAt = if (item.createdAt == 0L) {
                            now
                        } else {
                            item.createdAt
                        },
                        updatedAt = now,
                        deletedAt = null
                    )
                }
            )
        }
        return toSave
    }

    suspend fun deleteOrder(order: OrderEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.orderItems(order.id).forEach { item ->
                dao.insertOrderItems(
                    listOf(
                        item.copy(
                            deletedAt = now, updatedAt = now,
                            rev = item.rev + 1
                        )
                    )
                )
            }
            dao.updateOrder(
                order.copy(deletedAt = now, updatedAt = now, rev = order.rev + 1)
            )
        }
    }

    suspend fun setOrderStatus(order: OrderEntity, status: String) {
        dao.updateOrder(
            order.copy(
                status = status,
                updatedAt = System.currentTimeMillis(),
                rev = order.rev + 1
            )
        )
    }

    // ------------------------------------------------------ loyalty

    suspend fun saveLoyaltyCard(
        card: LoyaltyCardEntity
    ): LoyaltyCardEntity {
        val now = System.currentTimeMillis()
        val toSave = if (card.id.isBlank()) {
            card.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            card.copy(updatedAt = now, rev = card.rev + 1)
        }
        dao.insertLoyaltyCard(toSave)
        return toSave
    }

    suspend fun deleteLoyaltyCard(card: LoyaltyCardEntity) {
        val now = System.currentTimeMillis()
        dao.updateLoyaltyCard(
            card.copy(deletedAt = now, updatedAt = now, rev = card.rev + 1)
        )
    }

    // ------------------------------------------------------ receipts

    fun receiptsDir(): File =
        File(context.filesDir, "receipts").apply { mkdirs() }

    fun receiptFile(receipt: ReceiptEntity): File {
        val dir = receiptsDir()
        val file = File(dir, receipt.fileName)
        // Never let a crafted fileName escape the receipts folder.
        return if (file.canonicalFile.parentFile == dir.canonicalFile) {
            file
        } else {
            File(dir, "missing.jpg")
        }
    }

    /**
     * Copies a picked image into app storage (downscaled to at most
     * 1600px, JPEG 80, so backups stay reasonable), stores the
     * receipt row and links it to [recordId] when given.
     */
    suspend fun attachReceiptFromUri(
        uri: Uri,
        recordId: String?,
        merchant: String = "",
        note: String = ""
    ): ReceiptEntity? = withContext(Dispatchers.IO) {
        val bitmap = decodeUriBitmap(uri) ?: return@withContext null
        storeReceiptBitmap(bitmap, recordId, merchant, note)
    }

    suspend fun attachReceiptBitmap(
        bitmap: Bitmap,
        recordId: String?,
        merchant: String = "",
        note: String = ""
    ): ReceiptEntity? = withContext(Dispatchers.IO) {
        storeReceiptBitmap(bitmap, recordId, merchant, note)
    }

    /** Sampled decode of a picked image (receipts + warranty photos). */
    private fun decodeUriBitmap(uri: Uri): Bitmap? =
        com.hisabnest.app.domain.ImageDecode.decodeScaled(context, uri)

    private suspend fun storeReceiptBitmap(
        source: Bitmap,
        recordId: String?,
        merchant: String,
        note: String
    ): ReceiptEntity? {
        val scaled = scaleBitmap(source, 1600)
        val id = UUID.randomUUID().toString()
        // WebP: same visual quality as JPEG 80 at roughly
        // 25-35% smaller files (receipts stay on-device / in
        // the encrypted backup; old .jpg receipts still decode).
        val fileName = "$id.webp"
        val file = File(receiptsDir(), fileName)
        val written = runCatching {
            FileOutputStream(file).use { out ->
                scaled.compress(webpFormat(), 80, out)
            }
        }.isSuccess
        if (!written || !file.exists() || file.length() == 0L) {
            runCatching { file.delete() }
            return null
        }
        val now = System.currentTimeMillis()
        val receipt = ReceiptEntity(
            id = id,
            profileId = recordId?.let {
                db.recordDao().getById(it)?.profileId
            } ?: currentProfileId(),
            recordId = recordId,
            fileName = fileName,
            mimeType = "image/webp",
            sizeBytes = file.length(),
            width = scaled.width,
            height = scaled.height,
            merchant = merchant.trim(),
            note = note.trim(),
            createdAt = now,
            updatedAt = now
        )
        db.withTransaction {
            dao.insertReceipt(receipt)
            if (recordId != null) {
                db.recordDao().getById(recordId)?.let { record ->
                    db.recordDao().insert(
                        record.copy(
                            receiptId = id,
                            updatedAt = now,
                            rev = record.rev + 1
                        )
                    )
                }
            }
        }
        return receipt
    }

    /** Lossy WebP on every supported API level (WEBP_LOSSY is
     *  API 30+; the older WEBP constant is the same encoder). */
    private fun webpFormat(): Bitmap.CompressFormat =
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

    private fun scaleBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    suspend fun saveReceipt(receipt: ReceiptEntity) {
        dao.updateReceipt(
            receipt.copy(
                updatedAt = System.currentTimeMillis(),
                rev = receipt.rev + 1
            )
        )
    }

    /** Links/unlinks a receipt; keeps record.receiptId in step. */
    suspend fun linkReceipt(receipt: ReceiptEntity, recordId: String?) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.updateReceipt(
                receipt.copy(
                    recordId = recordId,
                    updatedAt = now,
                    rev = receipt.rev + 1
                )
            )
            if (recordId == null) {
                dao.unlinkRecordsFromReceipt(receipt.id, now)
            } else {
                db.recordDao().getById(recordId)?.let { record ->
                    db.recordDao().insert(
                        record.copy(
                            receiptId = receipt.id,
                            updatedAt = now,
                            rev = record.rev + 1
                        )
                    )
                }
            }
        }
    }

    /** Deletes the row and its image file; unlinks any record. */
    suspend fun deleteReceipt(receipt: ReceiptEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.unlinkRecordsFromReceipt(receipt.id, now)
            dao.deleteReceipt(receipt.id)
        }
        withContext(Dispatchers.IO) {
            runCatching { receiptFile(receipt).delete() }
        }
    }

    // ------------------------------------------------------ warranties

    suspend fun saveWarranty(warranty: WarrantyEntity): WarrantyEntity {
        val now = System.currentTimeMillis()
        // The editor pre-assigns an id to a new warranty, so a
        // retry after a partial failure (row saved, photo failed)
        // updates the same row instead of creating a duplicate.
        // A preset id with no row yet is still a new warranty and
        // must land in the current profile, not the entity default.
        val existing = warranty.id.takeIf { it.isNotBlank() }
            ?.let { dao.warranty(it) }
        val toSave = when {
            existing == null -> warranty.copy(
                id = warranty.id.ifBlank {
                    UUID.randomUUID().toString()
                },
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
            else -> warranty.copy(
                profileId = existing.profileId,
                createdAt = existing.createdAt,
                // A retry carries no photo name; never wipe the
                // photo a previous attempt already stored.
                photoFileName = warranty.photoFileName
                    ?: existing.photoFileName,
                deletedAt = existing.deletedAt,
                syncState = existing.syncState,
                updatedAt = now,
                rev = existing.rev + 1
            )
        }
        dao.insertWarranty(toSave)
        finance.rescheduleReminders()
        return toSave
    }

    /** Soft delete (sync tombstone); photo file removed, alarms re-armed. */
    suspend fun deleteWarranty(warranty: WarrantyEntity) {
        val now = System.currentTimeMillis()
        dao.updateWarranty(
            warranty.copy(deletedAt = now, updatedAt = now, rev = warranty.rev + 1)
        )
        warrantyPhotoFile(warranty)?.let { file ->
            withContext(Dispatchers.IO) { runCatching { file.delete() } }
        }
        finance.rescheduleReminders()
    }

    /** Safe photo file for a warranty, or null when it has no photo. */
    fun warrantyPhotoFile(warranty: WarrantyEntity): File? {
        val name = warranty.photoFileName ?: return null
        val dir = receiptsDir()
        val file = File(dir, name)
        return if (file.canonicalFile.parentFile == dir.canonicalFile) {
            file
        } else {
            File(dir, "missing.jpg")
        }
    }

    suspend fun setWarrantyPhotoFromUri(
        warrantyId: String,
        uri: Uri
    ): Boolean = withContext(Dispatchers.IO) {
        val bitmap = decodeUriBitmap(uri) ?: return@withContext false
        storeWarrantyPhoto(warrantyId, bitmap)
    }

    suspend fun setWarrantyPhotoBitmap(
        warrantyId: String,
        bitmap: Bitmap
    ): Boolean = withContext(Dispatchers.IO) {
        storeWarrantyPhoto(warrantyId, bitmap)
    }

    private suspend fun storeWarrantyPhoto(
        warrantyId: String,
        source: Bitmap
    ): Boolean {
        val warranty = dao.warranty(warrantyId) ?: return false
        val scaled = scaleBitmap(source, 1600)
        val fileName = "warranty_${UUID.randomUUID()}.webp"
        val file = File(receiptsDir(), fileName)
        val written = runCatching {
            FileOutputStream(file).use { out ->
                scaled.compress(webpFormat(), 80, out)
            }
        }.isSuccess
        if (!written || !file.exists() || file.length() == 0L) {
            runCatching { file.delete() }
            return false
        }
        val oldFile = warrantyPhotoFile(warranty)
        dao.updateWarranty(
            warranty.copy(
                photoFileName = fileName,
                updatedAt = System.currentTimeMillis(),
                rev = warranty.rev + 1
            )
        )
        if (oldFile != null && oldFile.name != fileName) {
            runCatching { oldFile.delete() }
        }
        return true
    }

    suspend fun removeWarrantyPhoto(warranty: WarrantyEntity) {
        val file = warrantyPhotoFile(warranty)
        dao.updateWarranty(
            warranty.copy(
                photoFileName = null,
                updatedAt = System.currentTimeMillis(),
                rev = warranty.rev + 1
            )
        )
        if (file != null) {
            withContext(Dispatchers.IO) { runCatching { file.delete() } }
        }
    }

    // ------------------------------------------------------ people/places

    suspend fun saveContact(contact: ContactEntity): ContactEntity {
        val now = System.currentTimeMillis()
        val toSave = if (contact.id.isBlank()) {
            contact.copy(
                id = UUID.randomUUID().toString(),
                profileId = currentProfileId(),
                createdAt = now, updatedAt = now
            )
        } else {
            contact.copy(updatedAt = now, rev = contact.rev + 1)
        }
        db.contactDao().insert(toSave)
        return toSave
    }

    data class ContactLinks(
        val records: Int,
        val loans: Int,
        val invoices: Int,
        val orders: Int
    ) {
        val total: Int get() = records + loans + invoices + orders
    }

    suspend fun contactLinks(contactId: String): ContactLinks =
        ContactLinks(
            records = dao.recordCountForContact(contactId),
            loans = dao.loanCountForContact(contactId),
            invoices = dao.invoiceCountForContact(contactId),
            orders = dao.orderCountForContact(contactId)
        )

    /**
     * Deletes a contact without breaking history: records, invoices
     * and orders are unlinked; loans keep their counterparty name
     * (their contactId is cleared by the same unlink pass below via
     * a direct update only when the loan has a name to fall back on,
     * which it always does).
     */
    suspend fun deleteContact(contact: ContactEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.unlinkRecordsFromContact(contact.id, now)
            dao.unlinkInvoicesFromContact(contact.id, now)
            dao.unlinkOrdersFromContact(contact.id, now)
            dao.unlinkLoansFromContact(contact.id, now)
            db.contactDao().deleteById(contact.id)
        }
    }

    suspend fun savePlace(place: PlaceEntity): PlaceEntity {
        val now = System.currentTimeMillis()
        val toSave = if (place.id.isBlank()) {
            place.copy(
                id = UUID.randomUUID().toString(),
                createdAt = now, updatedAt = now
            )
        } else {
            place.copy(updatedAt = now, rev = place.rev + 1)
        }
        dao.insertPlace(toSave)
        return toSave
    }

    suspend fun placeRecordCount(placeId: String): Int =
        dao.recordCountForPlace(placeId)

    suspend fun deletePlace(place: PlaceEntity) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            dao.unlinkRecordsFromPlace(place.id, now)
            dao.updatePlace(
                place.copy(
                    deletedAt = now, updatedAt = now, rev = place.rev + 1
                )
            )
        }
    }

    companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000

        fun startOfDay(millis: Long): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun startOfMonth(millis: Long): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = startOfDay(millis)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            return cal.timeInMillis
        }

        fun startOfNextMonth(millis: Long): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = startOfMonth(millis)
            cal.add(Calendar.MONTH, 1)
            return cal.timeInMillis
        }

        /** Calendar epoch day (DST-safe) for streak math. */
        fun epochDay(millis: Long): Long {
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            // Days-from-civil algorithm (Howard Hinnant).
            val y = if (month <= 2) year - 1 else year
            val era = Math.floorDiv(y, 400)
            val yoe = y - era * 400
            val mp = (month + 9) % 12
            val doy = (153 * mp + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return era * 146097L + doe - 719468L
        }
    }
}

/** Localized labels for the invoice PDF, supplied by the UI. */
data class InvoicePdfLabels(
    val invoice: String,
    val billedTo: String,
    val issueDate: String,
    val dueDate: String,
    val subtotal: String,
    val discount: String,
    val tax: String,
    val total: String,
    val paid: String,
    val balance: String,
    val notes: String
)
