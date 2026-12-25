package com.hisabnest.app.ui.automation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabnest.app.data.local.BankReconciliationEntity
import com.hisabnest.app.data.local.GroupEntity
import com.hisabnest.app.data.local.GroupExpenseEntity
import com.hisabnest.app.data.local.GroupExpenseShareEntity
import com.hisabnest.app.data.local.GroupMemberEntity
import com.hisabnest.app.data.local.GroupSettlementEntity
import com.hisabnest.app.data.local.MagicRuleEntity
import com.hisabnest.app.data.local.PayTrackAppEntity
import com.hisabnest.app.data.local.PendingRecordEntity
import com.hisabnest.app.data.repo.AutomationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** M11 automation state (kit 5.15, 5.17). */
@HiltViewModel
class AutomationViewModel @Inject constructor(
    val repository: AutomationRepository
) : ViewModel() {

    val payTrackApps: StateFlow<List<PayTrackAppEntity>> =
        repository.payTrackApps.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val pendingRecords: StateFlow<List<PendingRecordEntity>> =
        repository.pendingRecords.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val pendingCount: StateFlow<Int> =
        repository.pendingCount.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), 0
        )
    val magicRules: StateFlow<List<MagicRuleEntity>> =
        repository.magicRules.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val reconciliations: StateFlow<List<BankReconciliationEntity>> =
        repository.reconciliations.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groups: StateFlow<List<GroupEntity>> =
        repository.groups.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groupMembers: StateFlow<List<GroupMemberEntity>> =
        repository.groupMembers.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groupExpenses: StateFlow<List<GroupExpenseEntity>> =
        repository.groupExpenses.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groupShares: StateFlow<List<GroupExpenseShareEntity>> =
        repository.groupShares.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groupSettlements: StateFlow<List<GroupSettlementEntity>> =
        repository.groupSettlements.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )
    val groupsLoaded: StateFlow<Boolean> =
        repository.groups.map { true }.stateIn(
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

    fun setPayTrackEnabled(enabled: Boolean, onDone: (Boolean) -> Unit = {}) =
        launch(onDone) { repository.setPayTrackEnabled(enabled) }

    fun savePayTrackApp(app: PayTrackAppEntity, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.savePayTrackApp(app) }

    fun deletePayTrackApp(app: PayTrackAppEntity, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.deletePayTrackApp(app) }

    fun confirmPending(
        itemId: String,
        walletId: String?,
        categoryId: String?,
        amountMinor: Long,
        toWalletId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) {
        repository.confirmPending(
            itemId, walletId, categoryId, amountMinor, toWalletId
        )
    }

    fun dismissPending(itemId: String, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.dismissPending(itemId) }

    fun saveMagicRule(rule: MagicRuleEntity, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.saveMagicRule(rule) }

    fun deleteMagicRule(rule: MagicRuleEntity, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.deleteMagicRule(rule) }

    fun setMagicRuleEnabled(
        rule: MagicRuleEntity,
        enabled: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) = launch(onDone) { repository.setMagicRuleEnabled(rule, enabled) }

    fun createPayeeCategoryRule(
        payee: String,
        categoryId: String,
        type: String,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) {
        repository.createPayeeCategoryRule(payee, categoryId, type)
    }

    fun previewRulesOnExisting(onResult: (Int?) -> Unit) {
        viewModelScope.launch {
            onResult(
                runCatching { repository.previewRulesOnExisting() }
                    .getOrNull()
            )
        }
    }

    fun applyRulesToExisting(onResult: (Int?) -> Unit) {
        viewModelScope.launch {
            onResult(
                runCatching { repository.applyRulesToExisting() }
                    .getOrNull()
            )
        }
    }

    fun reconcile(
        providerName: String,
        walletId: String,
        bankBalanceMinor: Long,
        createAdjustment: Boolean,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) {
        repository.reconcile(
            providerName, walletId, bankBalanceMinor, createAdjustment
        )
    }

    fun deleteReconciliation(
        row: BankReconciliationEntity,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteReconciliation(row) }

    fun saveGroup(
        group: GroupEntity,
        selfName: String,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.saveGroup(group, selfName) }

    fun deleteGroup(group: GroupEntity, onDone: (Boolean) -> Unit) =
        launch(onDone) { repository.deleteGroup(group) }

    fun addGroupMember(
        groupId: String,
        name: String,
        contactId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.addGroupMember(groupId, name, contactId) }

    fun deleteGroupMember(
        member: GroupMemberEntity,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteGroupMember(member) }

    fun saveGroupExpense(
        expense: GroupExpenseEntity,
        shares: Map<String, Long>,
        linkRecord: Boolean,
        walletId: String?,
        categoryId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) {
        repository.saveGroupExpense(
            expense, shares, linkRecord, walletId, categoryId
        )
    }

    fun deleteGroupExpense(
        expense: GroupExpenseEntity,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteGroupExpense(expense) }

    fun settleGroup(
        groupId: String,
        fromMemberId: String,
        toMemberId: String,
        amountMinor: Long,
        currency: String,
        walletId: String?,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) {
        repository.settleGroup(
            groupId, fromMemberId, toMemberId, amountMinor, currency, walletId
        )
    }

    fun deleteGroupSettlement(
        row: GroupSettlementEntity,
        onDone: (Boolean) -> Unit
    ) = launch(onDone) { repository.deleteGroupSettlement(row) }
}
