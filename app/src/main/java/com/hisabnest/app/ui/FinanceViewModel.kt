package com.hisabnest.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabnest.app.data.local.AppNotificationEntity
import com.hisabnest.app.data.local.CardProfileEntity
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.EmiInstallmentEntity
import com.hisabnest.app.data.local.EmiPlanEntity
import com.hisabnest.app.data.local.LoanEntity
import com.hisabnest.app.data.local.LoanPaymentEntity
import com.hisabnest.app.data.local.BillEntity
import com.hisabnest.app.data.local.BillOccurrenceEntity
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.DpsInstallmentEntity
import com.hisabnest.app.data.local.DpsPlanEntity
import com.hisabnest.app.data.local.GoalEntity
import com.hisabnest.app.data.local.GoalTxEntity
import com.hisabnest.app.data.local.GoalWithSaved
import com.hisabnest.app.data.local.PlannedPaymentEntity
import com.hisabnest.app.data.local.ProfileEntity
import com.hisabnest.app.data.local.VaultEntryEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.DeletedRecordEntity
import com.hisabnest.app.data.local.LabelEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.local.RecordSplitEntity
import com.hisabnest.app.data.local.RecordTemplateEntity
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.local.WalletWithBalance
import com.hisabnest.app.data.repo.CategoryDeleteMode
import com.hisabnest.app.data.repo.GoalDeleteMode
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.data.repo.RecordBundle
import com.hisabnest.app.data.repo.BulkRecordDeleteResult
import com.hisabnest.app.data.repo.RecordDeleteBlock
import com.hisabnest.app.data.repo.RecordDeleteFailure
import com.hisabnest.app.data.repo.RecordDeleteResult
import com.hisabnest.app.data.repo.RecordDraft
import com.hisabnest.app.data.repo.WalletDeleteMode
import com.hisabnest.app.domain.LoanMath
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FinanceViewModel @Inject constructor(
    private val repository: FinanceRepository
) : ViewModel() {

    /**
     * False until Room has emitted the wallet list once. The M7
     * onboarding gate waits for this: the initial empty list must not
     * be mistaken for a fresh install.
     */
    private val _walletsLoaded = MutableStateFlow(false)
    val walletsLoaded: StateFlow<Boolean> = _walletsLoaded.asStateFlow()

    val wallets: StateFlow<List<WalletWithBalance>> = repository.wallets
        .onEach { _walletsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val labels: StateFlow<List<LabelEntity>> = repository.labels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val templates: StateFlow<List<RecordTemplateEntity>> = repository.templates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val trash: StateFlow<List<DeletedRecordEntity>> = repository.trash
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val budgets: StateFlow<List<BudgetEntity>> = repository.budgets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val goals: StateFlow<List<GoalWithSaved>> = repository.goals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val vaultEntries: StateFlow<List<VaultEntryEntity>> = repository.vaultEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val dpsPlans: StateFlow<List<DpsPlanEntity>> = repository.dpsPlans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val bills: StateFlow<List<BillEntity>> = repository.bills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val billOccurrences: StateFlow<List<BillOccurrenceEntity>> =
        repository.billOccurrences
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val plannedPayments: StateFlow<List<PlannedPaymentEntity>> =
        repository.plannedPayments
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val notifications: StateFlow<List<AppNotificationEntity>> =
        repository.notifications
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val unreadNotificationCount: StateFlow<Int> =
        repository.unreadNotificationCount
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val contacts: StateFlow<List<ContactEntity>> = repository.contacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val cardProfiles: StateFlow<List<CardProfileEntity>> = repository.cardProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Profiles (Personal / Business / Enterprise / Custom) ----
    val profiles: StateFlow<List<ProfileEntity>> = repository.profiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activeProfileId: StateFlow<String> = repository.activeProfileId
    val loans: StateFlow<List<LoanEntity>> = repository.loans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val loanPayments: StateFlow<List<LoanPaymentEntity>> = repository.loanPayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val emiPlans: StateFlow<List<EmiPlanEntity>> = repository.emiPlans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val emiInstallments: StateFlow<List<EmiInstallmentEntity>> =
        repository.emiInstallments
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentRecords: StateFlow<List<RecordListRow>> = repository.recentRecords(4)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Wider recent list for pickers (M10 receipt linking). */
    fun recentRecordsList(limit: Int): Flow<List<RecordListRow>> =
        repository.recentRecords(limit)

    fun recordsInRange(currency: String, from: Long, toExclusive: Long): Flow<List<RecordEntity>> =
        repository.recordsInRange(currency, from, toExclusive)

    fun splitsInRange(currency: String, from: Long, toExclusive: Long): Flow<List<RecordSplitEntity>> =
        repository.splitsInRange(currency, from, toExclusive)

    fun incomeMinor(currency: String, from: Long, to: Long): Flow<Long> =
        repository.incomeMinor(currency, from, to)

    fun expenseMinor(currency: String, from: Long, to: Long): Flow<Long> =
        repository.expenseMinor(currency, from, to)

    fun walletRecords(walletId: String): Flow<List<RecordListRow>> =
        repository.walletRecords(walletId)

    fun walletAllRecords(walletId: String): Flow<List<RecordEntity>> =
        repository.walletAllRecords(walletId)

    fun loanPaymentsFor(loanId: String): Flow<List<LoanPaymentEntity>> =
        repository.loanPaymentsFor(loanId)

    fun emiInstallmentsFor(planId: String): Flow<List<EmiInstallmentEntity>> =
        repository.emiInstallmentsFor(planId)

    private fun launch(onDone: (Boolean) -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { block() }.isSuccess
            onDone(ok)
        }
    }

    fun saveWallet(wallet: WalletEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveWallet(wallet) }

    /**
     * Real balance check (Settings "Recalculate balances"): balances
     * are derived, never stored, so recompute each wallet in Kotlin
     * from its opening balance plus every live record — mirroring
     * the WalletDao SQL CASE exactly — and compare with the SQL
     * balance. onDone: 0 = all match, 1 = a wallet differs,
     * 2 = the check itself failed.
     */
    fun recalculateBalances(onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                var mismatch = false
                for (item in wallets.first()) {
                    val wallet = item.wallet
                    var computed = wallet.openingBalanceMinor
                    for (record in walletAllRecords(wallet.id).first()) {
                        computed += when {
                            record.type == "TRANSFER" &&
                                record.flowDirection == "IN" &&
                                record.walletId == wallet.id ->
                                record.amountMinor
                            record.type == "TRANSFER" &&
                                record.flowDirection == "OUT" &&
                                record.walletId == wallet.id ->
                                -record.amountMinor
                            record.type == "INCOME" &&
                                record.walletId == wallet.id ->
                                record.amountMinor
                            record.type == "EXPENSE" &&
                                record.walletId == wallet.id ->
                                -record.amountMinor
                            record.type == "TRANSFER" &&
                                record.walletId == wallet.id &&
                                record.toWalletId == wallet.id ->
                                (record.receivedAmountMinor
                                    ?: record.amountMinor) -
                                    record.amountMinor -
                                    (record.transferFeeMinor ?: 0L)
                            record.type == "TRANSFER" &&
                                record.walletId == wallet.id ->
                                -(record.amountMinor +
                                    (record.transferFeeMinor ?: 0L))
                            record.type == "TRANSFER" &&
                                record.toWalletId == wallet.id ->
                                record.receivedAmountMinor
                                    ?: record.amountMinor
                            else -> 0L
                        }
                    }
                    if (computed != item.balanceMinor) mismatch = true
                }
                if (mismatch) 1 else 0
            }.getOrDefault(2)
            onDone(result)
        }
    }

    fun setWalletHidden(wallet: WalletEntity, hidden: Boolean) =
        launch { repository.setWalletHidden(wallet, hidden) }

    fun moveWallet(walletId: String, direction: Int) =
        launch { repository.moveWallet(walletId, direction) }

    fun deleteWallet(
        wallet: WalletEntity,
        mode: WalletDeleteMode,
        moveTargetId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteWallet(wallet, mode, moveTargetId) }

    fun adjustWallet(wallet: WalletEntity, targetMinor: Long, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.adjustWalletToCurrentBalance(wallet, targetMinor) }

    suspend fun walletRecordCount(walletId: String): Int =
        repository.walletRecordCount(walletId)

    fun saveCategory(category: CategoryEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveCategory(category) }

    fun deleteCategory(
        category: CategoryEntity,
        mode: CategoryDeleteMode,
        moveTargetId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteCategory(category, mode, moveTargetId) }

    suspend fun categoryRecordCount(categoryId: String): Int =
        repository.categoryRecordCount(categoryId)

    fun addLabel(name: String, colorHex: String, onDone: (LabelEntity?) -> Unit) {
        viewModelScope.launch {
            onDone(runCatching { repository.addLabel(name, colorHex) }.getOrNull())
        }
    }

    fun deleteLabel(label: LabelEntity) = launch { repository.deleteLabel(label) }

    suspend fun getRecordBundle(id: String): RecordBundle? =
        repository.getRecordBundle(id)

    suspend fun getTemplate(id: String): RecordTemplateEntity? =
        repository.getTemplate(id)

    fun saveRecord(draft: RecordDraft, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.saveRecord(draft) }

    fun duplicateRecord(id: String, onDone: (Boolean) -> Unit = {}) {
        // The repository returns null when the record may not be
        // duplicated; that must report failure, not false success.
        viewModelScope.launch {
            onDone(
                runCatching { repository.duplicateRecord(id) }
                    .getOrNull() != null
            )
        }
    }

    fun deleteRecordToTrash(id: String, onDeleted: (String?) -> Unit) {
        viewModelScope.launch {
            onDeleted(runCatching { repository.deleteRecordToTrash(id) }.getOrNull())
        }
    }

    fun restoreTrash(deletedId: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onDone(runCatching { repository.restoreTrash(deletedId) }.getOrDefault(false))
        }
    }

    fun permanentDeleteTrash(deletedId: String) =
        launch { repository.permanentDeleteTrash(deletedId) }

    suspend fun searchHistory(
        query: String,
        type: String?,
        startMillis: Long?,
        endMillis: Long?,
        walletId: String?,
        categoryId: String?,
        minMinor: Long?,
        maxMinor: Long?,
        limit: Int,
        offset: Int,
        contactId: String? = null,
        labelId: String? = null
    ): List<RecordListRow> = repository.searchHistory(
        query, type, startMillis ?: 0L, endMillis ?: Long.MAX_VALUE,
        walletId, categoryId,
        minMinor, maxMinor, limit, offset,
        contactId = contactId, labelId = labelId
    )

    fun saveTemplate(template: RecordTemplateEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveTemplate(template) }

    fun deleteTemplate(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteTemplate(id) }

    fun reorderWallets(orderedIds: List<String>) =
        launch { repository.reorderWallets(orderedIds) }

    fun setOpeningBalance(wallet: WalletEntity, openingMinor: Long, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.setOpeningBalance(wallet, openingMinor) }

    fun adjustCurrentBalance(wallet: WalletEntity, targetMinor: Long, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.adjustWalletToCurrentBalance(wallet, targetMinor) }

    fun deleteRecord(id: String, onDeleted: (String?) -> Unit) =
        deleteRecordToTrash(id, onDeleted)

    fun deleteRecords(ids: List<String>, onDeleted: (List<String>) -> Unit) {
        viewModelScope.launch {
            onDeleted(runCatching { repository.deleteRecordsToTrash(ids) }
                .getOrDefault(emptyList()))
        }
    }

    /**
     * Deletes one record with linked-state reversal for managed
     * records; the result carries the specific block reason when
     * the record cannot be deleted safely.
     */
    fun deleteRecordDetailed(
        id: String,
        onDone: (RecordDeleteResult) -> Unit
    ) {
        viewModelScope.launch {
            onDone(
                runCatching { repository.deleteRecordDetailed(id) }
                    .getOrElse {
                        RecordDeleteResult(
                            block = RecordDeleteBlock.UNKNOWN_SOURCE
                        )
                    }
            )
        }
    }

    /**
     * Bulk delete with per-record results: successful records are
     * deleted even when others are blocked, and failures carry
     * their specific reason.
     */
    fun deleteRecordsDetailed(
        ids: List<String>,
        onDone: (BulkRecordDeleteResult) -> Unit
    ) {
        viewModelScope.launch {
            onDone(
                runCatching { repository.deleteRecordsDetailed(ids) }
                    .getOrElse {
                        BulkRecordDeleteResult(
                            failures = ids.distinct().map { id ->
                                RecordDeleteFailure(
                                    id,
                                    RecordDeleteBlock.UNKNOWN_SOURCE
                                )
                            }
                        )
                    }
            )
        }
    }

    fun changeRecordsCategory(ids: List<String>, categoryId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.changeRecordsCategory(ids, categoryId) }

    fun addLabelToRecords(ids: List<String>, labelId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.addLabelToRecords(ids, labelId) }

    fun deleteTrashForever(deletedId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.permanentDeleteTrash(deletedId) }

    fun saveBudget(budget: BudgetEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveBudget(budget) }

    fun deleteBudget(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteBudget(id) }

    fun setBudgetClosed(id: String, closed: Boolean, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.setBudgetClosed(id, closed) }

    suspend fun getBudget(id: String): BudgetEntity? = repository.getBudget(id)

    fun copyBudgets(
        fromPeriodStart: Long,
        toPeriodStart: Long,
        toPeriodEnd: Long,
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            onDone(runCatching {
                repository.copyBudgets(fromPeriodStart, toPeriodStart, toPeriodEnd)
            }.getOrDefault(0))
        }
    }

    // ---- M4: goals, vault, DPS, bills, planned, notifications ----

    fun goalTransactions(goalId: String): Flow<List<GoalTxEntity>> =
        repository.goalTransactions(goalId)

    fun saveGoal(goal: GoalEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveGoal(goal) }

    fun addGoalFunds(
        goalId: String,
        walletId: String,
        amountMinor: Long,
        note: String = "",
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.addGoalFunds(goalId, walletId, amountMinor, note) }

    fun withdrawGoalFunds(
        goalId: String,
        walletId: String,
        amountMinor: Long,
        note: String = "",
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.withdrawGoalFunds(goalId, walletId, amountMinor, note)
    }

    fun distributeSavings(
        walletId: String,
        totalMinor: Long,
        goalIds: List<String>,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.distributeSavings(walletId, totalMinor, goalIds) }

    fun deleteGoal(
        goalId: String,
        mode: GoalDeleteMode,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.deleteGoal(goalId, mode) }

    fun addVaultFunds(
        walletId: String,
        amountMinor: Long,
        note: String = "",
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.addVaultFunds(walletId, amountMinor, note) }

    fun withdrawVaultFunds(
        walletId: String,
        amountMinor: Long,
        note: String = "",
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.withdrawVaultFunds(walletId, amountMinor, note) }

    fun dpsInstallments(planId: String): Flow<List<DpsInstallmentEntity>> =
        repository.dpsInstallments(planId)

    fun createDpsPlan(
        plan: DpsPlanEntity,
        payFirstNow: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.createDpsPlan(plan, payFirstNow) }

    fun markDpsInstallmentPaid(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.markDpsInstallmentPaid(id) }

    fun unmarkDpsInstallmentPaid(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.unmarkDpsInstallmentPaid(id) }

    fun closeDpsPlan(id: String, onDone: (Long?) -> Unit = {}) {
        viewModelScope.launch {
            onDone(runCatching { repository.closeDpsPlan(id) }.getOrNull())
        }
    }

    fun deleteDpsPlan(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteDpsPlan(id) }

    fun saveBill(bill: BillEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveBill(bill) }

    fun deleteBill(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteBill(id) }

    fun setBillActive(id: String, active: Boolean) =
        launch { repository.setBillActive(id, active) }

    fun payBillOccurrence(
        occurrenceId: String,
        walletId: String,
        amountMinor: Long,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.payBillOccurrence(occurrenceId, walletId, amountMinor)
    }

    fun undoBillPayment(occurrenceId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.undoBillPayment(occurrenceId) }

    fun skipBillOccurrence(occurrenceId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.skipBillOccurrence(occurrenceId) }

    fun unskipBillOccurrence(occurrenceId: String) =
        launch { repository.unskipBillOccurrence(occurrenceId) }

    fun snoozeBillOccurrence(occurrenceId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.snoozeBillOccurrence(occurrenceId) }

    fun savePlannedPayment(
        item: PlannedPaymentEntity,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.savePlannedPayment(item) }

    fun deletePlannedPayment(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deletePlannedPayment(id) }

    fun setPlannedActive(id: String, active: Boolean) =
        launch { repository.setPlannedActive(id, active) }

    fun confirmPlannedPayment(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.confirmPlannedPayment(id) }

    fun skipPlannedPayment(id: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.skipPlannedPayment(id) }

    fun markNotificationRead(id: String) =
        launch { repository.markNotificationRead(id) }

    fun markAllNotificationsRead() = launch { repository.markAllNotificationsRead() }

    fun clearNotifications() = launch { repository.clearNotifications() }

    // ---- Loans, EMI, credit cards (M5) ----

    fun createLoan(loan: LoanEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.createLoan(loan) }

    fun updateLoanDetails(loan: LoanEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.updateLoanDetails(loan) }

    fun addLoanPayment(
        loanId: String,
        amountMinor: Long,
        walletId: String?,
        note: String,
        override: LoanMath.Allocation?,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.addLoanPayment(loanId, amountMinor, walletId, note, override)
    }

    fun addMoreLoan(
        loanId: String,
        amountMinor: Long,
        walletId: String?,
        note: String,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.addMoreLoan(loanId, amountMinor, walletId, note) }

    suspend fun loanSettlementQuote(
        loanId: String,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement? =
        runCatching {
            repository.loanSettlementQuote(loanId, feeFixedMinor, feePercentX100)
        }.getOrNull()

    fun settleLoanEarly(
        loanId: String,
        walletId: String?,
        feeFixedMinor: Long,
        feePercentX100: Int,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.settleLoanEarly(loanId, walletId, feeFixedMinor, feePercentX100)
    }

    fun deleteLoan(loanId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteLoan(loanId) }

    fun createEmiPlan(plan: EmiPlanEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.createEmiPlan(plan) }

    fun payEmiInstallment(
        installmentId: String,
        walletId: String,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.payEmiInstallment(installmentId, walletId) }

    fun undoEmiInstallment(installmentId: String) =
        launch { repository.undoEmiInstallment(installmentId) }

    suspend fun emiSettlementQuote(
        planId: String,
        feeFixedMinor: Long,
        feePercentX100: Int
    ): LoanMath.EarlySettlement? =
        runCatching {
            repository.emiSettlementQuote(planId, feeFixedMinor, feePercentX100)
        }.getOrNull()

    fun settleEmiEarly(
        planId: String,
        walletId: String,
        feeFixedMinor: Long,
        feePercentX100: Int,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) {
        repository.settleEmiEarly(planId, walletId, feeFixedMinor, feePercentX100)
    }

    fun unlinkEmiPlan(planId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.unlinkEmiPlan(planId) }

    fun deleteEmiPlan(planId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteEmiPlan(planId) }

    fun saveCardProfile(profile: CardProfileEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.saveCardProfile(profile) }

    fun deleteCardProfile(walletId: String, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.deleteCardProfile(walletId) }

    fun payCardBill(
        cardWalletId: String,
        fromWalletId: String,
        amountMinor: Long,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.payCardBill(cardWalletId, fromWalletId, amountMinor) }

    fun setActiveProfile(id: String) =
        launch { repository.setActiveProfile(id) }

    fun createProfile(
        name: String,
        type: String,
        icon: String,
        color: String,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.createProfile(name, type, icon, color) }

    fun updateProfile(profile: ProfileEntity, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.updateProfile(profile) }

    /**
     * onDone(false) when the delete is blocked: the profile still
     * holds data, or it is the only profile. A thrown error also
     * surfaces as false here.
     */
    fun deleteProfile(id: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching { repository.deleteProfile(id) }
                .getOrDefault(false)
            onDone(ok)
        }
    }
}
