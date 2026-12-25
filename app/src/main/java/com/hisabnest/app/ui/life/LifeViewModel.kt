package com.hisabnest.app.ui.life

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.local.ReceiptEntity
import com.hisabnest.app.data.local.ShoppingItemEntity
import com.hisabnest.app.data.local.ShoppingListEntity
import com.hisabnest.app.data.local.WarrantyEntity
import com.hisabnest.app.data.repo.ConsumableLogResult
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.data.repo.InvoicePdfLabels
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.LifeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** M10 life features state (kit 5.11-5.14). */
@HiltViewModel
class LifeViewModel @Inject constructor(
    val repository: LifeRepository,
    private val finance: FinanceRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    val consumableItems: StateFlow<List<ConsumableItemEntity>> =
        repository.consumableItems.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val consumableLogs: StateFlow<List<ConsumableLogEntity>> =
        repository.consumableLogs.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val investmentAccounts: StateFlow<List<InvestmentAccountEntity>> =
        repository.investmentAccounts.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val holdings: StateFlow<List<HoldingEntity>> =
        repository.holdings.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val shoppingLists: StateFlow<List<ShoppingListEntity>> =
        repository.shoppingLists.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val shoppingItems: StateFlow<List<ShoppingItemEntity>> =
        repository.shoppingItems.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val invoices: StateFlow<List<InvoiceEntity>> =
        repository.invoices.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val invoiceItems: StateFlow<List<InvoiceItemEntity>> =
        repository.invoiceItems.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val orders: StateFlow<List<OrderEntity>> =
        repository.orders.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val orderItems: StateFlow<List<OrderItemEntity>> =
        repository.orderItems.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val loyaltyCards: StateFlow<List<LoyaltyCardEntity>> =
        repository.loyaltyCards.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val receipts: StateFlow<List<ReceiptEntity>> =
        repository.receipts.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val warranties: StateFlow<List<WarrantyEntity>> =
        repository.warranties.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val warrantiesLoaded: StateFlow<Boolean> =
        repository.warranties.map { true }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), false
        )
    val places: StateFlow<List<PlaceEntity>> =
        repository.places.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val contacts: StateFlow<List<ContactEntity>> =
        repository.contacts.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val labels: StateFlow<List<LabelEntity>> =
        repository.labels.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val labelUsage = repository.labelUsage.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    /** Every record linked to this contact, newest first. */
    suspend fun contactTransactions(contactId: String): List<RecordListRow> =
        finance.searchHistory(
            search = "", type = null, fromMillis = 0L,
            toMillis = Long.MAX_VALUE, walletId = null,
            categoryId = null, minMinor = null, maxMinor = null,
            limit = 1000, offset = 0, contactId = contactId
        )

    /** Every record carrying this label, newest first. */
    suspend fun labelTransactions(labelId: String): List<RecordListRow> =
        finance.searchHistory(
            search = "", type = null, fromMillis = 0L,
            toMillis = Long.MAX_VALUE, walletId = null,
            categoryId = null, minMinor = null, maxMinor = null,
            limit = 1000, offset = 0, labelId = labelId
        )

    // True once the underlying flow has emitted, so detail screens
    // can tell "still loading" apart from "not found".
    val invoicesLoaded: StateFlow<Boolean> =
        repository.invoices.map { true }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), false
        )
    val shoppingListsLoaded: StateFlow<Boolean> =
        repository.shoppingLists.map { true }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), false
        )
    val investmentAccountsLoaded: StateFlow<Boolean> =
        repository.investmentAccounts.map { true }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), false
        )

    private fun launch(
        onDone: (Boolean) -> Unit = {},
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            val ok = runCatching { block() }.isSuccess
            onDone(ok)
        }
    }

    // Consumables
    fun logConsumable(
        itemId: String,
        quantityMilli: Long,
        onResult: (ConsumableLogResult) -> Unit
    ) {
        viewModelScope.launch {
            onResult(
                runCatching {
                    repository.logConsumable(itemId, quantityMilli)
                }.getOrElse {
                    ConsumableLogResult(
                        error = com.hisabnest.app.data.repo
                            .ConsumableLogError.ITEM_MISSING
                    )
                }
            )
        }
    }

    fun undoLastConsumableLog(onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            onDone(
                runCatching { repository.undoLastConsumableLog() }
                    .getOrDefault(false)
            )
        }
    }

    fun saveConsumableItem(
        item: ConsumableItemEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveConsumableItem(item) }

    fun deleteConsumableItem(
        item: ConsumableItemEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteConsumableItem(item) }

    // Investments
    fun saveInvestmentAccount(
        account: InvestmentAccountEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveInvestmentAccount(account) }

    fun deleteInvestmentAccount(
        account: InvestmentAccountEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteInvestmentAccount(account) }

    fun adjustInvestmentCash(
        account: InvestmentAccountEntity,
        newCashMinor: Long,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.adjustInvestmentCash(account, newCashMinor)
    }

    fun saveHolding(
        holding: HoldingEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveHolding(holding) }

    fun deleteHolding(
        holding: HoldingEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteHolding(holding) }

    fun updateHoldingPrice(
        holding: HoldingEntity,
        priceMinor: Long,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.updateHoldingPrice(holding, priceMinor) }

    // Shopping
    fun saveShoppingList(
        list: ShoppingListEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveShoppingList(list) }

    fun deleteShoppingList(
        list: ShoppingListEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteShoppingList(list) }

    fun saveShoppingItem(
        item: ShoppingItemEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveShoppingItem(item) }

    fun deleteShoppingItem(
        item: ShoppingItemEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteShoppingItem(item) }

    fun convertChecked(
        listId: String,
        walletId: String,
        categoryId: String?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val recordId = runCatching {
                repository.convertCheckedToExpense(
                    listId, walletId, categoryId,
                    System.currentTimeMillis()
                )
            }.getOrNull()
            onDone(recordId != null)
        }
    }

    // Invoices and orders
    suspend fun invoiceWithItems(id: String) =
        repository.invoiceWithItems(id)

    suspend fun orderWithItems(id: String) =
        repository.orderWithItems(id)

    suspend fun nextInvoiceNumber(): String =
        repository.nextInvoiceNumber()

    fun saveInvoice(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveInvoice(invoice, items) }

    fun deleteInvoice(
        invoice: InvoiceEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteInvoice(invoice) }

    fun recordInvoicePayment(
        invoiceId: String,
        amountMinor: Long,
        walletId: String,
        categoryId: String?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            onDone(
                runCatching {
                    repository.recordInvoicePayment(
                        invoiceId, amountMinor, walletId, categoryId,
                        System.currentTimeMillis()
                    )
                }.getOrDefault(false)
            )
        }
    }

    suspend fun invoicePdfFile(
        invoice: InvoiceEntity,
        items: List<InvoiceItemEntity>,
        sellerName: String,
        labels: InvoicePdfLabels
    ): File? = runCatching {
        repository.invoicePdfFile(invoice, items, sellerName, labels)
    }.getOrNull()

    fun saveOrder(
        order: OrderEntity,
        items: List<OrderItemEntity>,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveOrder(order, items) }

    fun deleteOrder(
        order: OrderEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteOrder(order) }

    fun setOrderStatus(
        order: OrderEntity,
        status: String,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.setOrderStatus(order, status) }

    // Loyalty
    fun saveLoyaltyCard(
        card: LoyaltyCardEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveLoyaltyCard(card) }

    fun deleteLoyaltyCard(
        card: LoyaltyCardEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteLoyaltyCard(card) }

    // Receipts
    fun attachReceipt(
        uri: Uri,
        recordId: String?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            onDone(
                runCatching {
                    repository.attachReceiptFromUri(uri, recordId)
                }.getOrNull() != null
            )
        }
    }

    fun attachReceiptBitmap(
        bitmap: Bitmap,
        recordId: String?,
        merchant: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onDone(
                runCatching {
                    repository.attachReceiptBitmap(bitmap, recordId, merchant)
                }.getOrNull() != null
            )
        }
    }

    fun saveReceipt(
        receipt: ReceiptEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveReceipt(receipt) }

    fun linkReceipt(
        receipt: ReceiptEntity,
        recordId: String?,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.linkReceipt(receipt, recordId) }

    fun deleteReceipt(
        receipt: ReceiptEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteReceipt(receipt) }

    fun receiptFile(receipt: ReceiptEntity): File =
        repository.receiptFile(receipt)

    // Warranties
    fun saveWarranty(
        warranty: WarrantyEntity,
        photoUri: Uri?,
        photoBitmap: Bitmap?,
        removePhoto: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val ok = runCatching {
                val saved = repository.saveWarranty(warranty)
                when {
                    photoUri != null -> check(
                        repository.setWarrantyPhotoFromUri(saved.id, photoUri)
                    )
                    photoBitmap != null -> check(
                        repository.setWarrantyPhotoBitmap(saved.id, photoBitmap)
                    )
                    removePhoto && saved.photoFileName != null ->
                        repository.removeWarrantyPhoto(saved)
                }
            }.isSuccess
            onDone(ok)
        }
    }

    fun deleteWarranty(
        warranty: WarrantyEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteWarranty(warranty) }

    fun warrantyPhotoFile(warranty: WarrantyEntity): File? =
        repository.warrantyPhotoFile(warranty)

    /**
     * Persists the chosen warranty reminder offsets (days before
     * expiry) and re-arms alarms so the new timing applies at once.
     */
    fun setWarrantyReminderOffsets(
        offsets: List<Int>,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        settingsStore.setWarrantyReminderOffsets(
            com.hisabnest.app.domain.WarrantyMath
                .formatReminderOffsets(offsets)
        )
        finance.rescheduleReminders()
    }

    /** AI consent from the warranty receipt scan (same flag as AI hub). */
    fun setAiConsentGiven(given: Boolean) {
        viewModelScope.launch {
            runCatching { settingsStore.setAiConsentGiven(given) }
        }
    }

    // Contacts, places, labels
    fun saveContact(
        contact: ContactEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.saveContact(contact) }

    fun deleteContact(
        contact: ContactEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteContact(contact) }

    suspend fun contactLinkCount(contactId: String): Int =
        runCatching { repository.contactLinks(contactId).total }
            .getOrDefault(0)

    fun savePlace(
        place: PlaceEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.savePlace(place) }

    fun deletePlace(
        place: PlaceEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deletePlace(place) }

    fun saveLabel(
        label: LabelEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { finance.saveLabel(label) }

    fun deleteLabel(
        label: LabelEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { finance.deleteLabel(label) }
}
