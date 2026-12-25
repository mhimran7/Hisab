package com.hisabnest.app.ai

import com.hisabnest.app.data.local.BillEntity
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.GoalEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.local.WalletEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.repo.CategoryDeleteMode
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.data.repo.GoalDeleteMode
import com.hisabnest.app.data.repo.RecordDraft
import com.hisabnest.app.data.repo.WalletDeleteMode
import com.hisabnest.app.data.repo.isUserEditableSource
import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.MonthlyCycle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first

/** Language style for card details: EN, Bangla script, Banglish. */
enum class AiLang { EN, BN, BANGLISH }

/**
 * A proposal resolved against the active profile: exact targets
 * and exact detail lines for the permission card. Nothing has
 * been executed yet; [AiActionExecutor.execute] runs only after
 * the user taps Allow, and Cancel simply drops this object.
 */
data class ResolvedAiAction(
    val proposal: AiActionProposal,
    val detailLines: List<String>,
    val targetId: String? = null,
    val targetIds: List<String> = emptyList(),
    val walletId: String? = null,
    val categoryId: String? = null,
    val oldAmountMinor: Long? = null
)

sealed interface AiActionResolution {
    data class Ready(val action: ResolvedAiAction) : AiActionResolution
    /** No card: explain why (not found, duplicate, nothing...). */
    data class Problem(val text: String) : AiActionResolution
}

/** Session-only undo token returned after a successful Allow. */
data class AiActionUndo(
    val kind: AiActionKind,
    val trashIds: List<String> = emptyList(),
    val createdId: String? = null,
    val oldDraft: RecordDraft? = null,
    val wallet: WalletEntity? = null,
    /** Record created by ADD_WALLET_AND_RECORD. */
    val createdRecordId: String? = null,
    val budget: BudgetEntity? = null,
    val bill: BillEntity? = null,
    val goalId: String? = null,
    val walletId: String? = null,
    val amountMinor: Long? = null
)

/**
 * Resolves and executes advisor action proposals through the same
 * [FinanceRepository] save paths the screens use, so active
 * profile scoping, validation, reminders and Magic Rules behave
 * exactly as manual entry. Execution is only reachable from the
 * permission card's Allow tap.
 */
class AiActionExecutor(private val finance: FinanceRepository) {

    suspend fun resolve(
        proposal: AiActionProposal,
        settings: AppSettings,
        lang: AiLang
    ): AiActionResolution {
        val t = Texts(lang)
        return when (proposal.kind) {
            AiActionKind.ADD_WALLET -> resolveAddWallet(proposal, t)
            AiActionKind.ADD_WALLET_AND_RECORD ->
                resolveAddWalletAndRecord(proposal, t)
            AiActionKind.ADD_CATEGORY -> resolveAddCategory(proposal, t)
            AiActionKind.ADD_BUDGET ->
                resolveAddBudget(proposal, settings, t)
            AiActionKind.ADD_BILL -> resolveAddBill(proposal, t)
            AiActionKind.ADD_GOAL -> resolveAddGoal(proposal, t)
            AiActionKind.EDIT_BUDGET, AiActionKind.DELETE_BUDGET ->
                resolveBudgetTarget(proposal, settings, t)
            AiActionKind.EDIT_BILL, AiActionKind.DELETE_BILL ->
                resolveBillTarget(proposal, t)
            AiActionKind.EDIT_GOAL, AiActionKind.DELETE_GOAL,
            AiActionKind.ADD_GOAL_FUNDS ->
                resolveGoalTarget(proposal, t)
            AiActionKind.DELETE_WALLET ->
                resolveDeleteWallet(proposal, t)
            AiActionKind.DELETE_CATEGORY ->
                resolveDeleteCategory(proposal, t)
            AiActionKind.EDIT_RECORD, AiActionKind.DELETE_RECORD ->
                resolveRecordTarget(proposal, t)
            AiActionKind.BULK_DELETE_RECORDS ->
                resolveBulkDelete(proposal, settings, t)
        }
    }

    // ------------------------------------------------------------ adds

    private suspend fun resolveAddWallet(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        // A hidden/archived wallet of the same name is not
        // usable, so it must not block creating a usable one.
        val existing = finance.wallets.first()
            .any {
                !it.wallet.hidden && !it.wallet.archived &&
                    it.wallet.name.equals(name, ignoreCase = true)
            }
        if (existing) return problem(t.alreadyExists(name))
        val type = proposal.walletType ?: "CASH"
        return ready(
            proposal,
            listOf(
                t.addWallet(name),
                t.typeLine(type),
                t.currencyLine(proposal.currency),
                t.openingZero,
                t.activeProfile
            )
        )
    }

    /**
     * No wallet in the active profile: one permission card
     * creates the named wallet and saves the record in it.
     */
    private suspend fun resolveAddWalletAndRecord(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        // A transfer also needs a destination wallet, which this
        // card cannot choose; refuse before creating anything
        // instead of creating the wallet and then failing to
        // save the record (orphan wallet, stuck card).
        if (proposal.recordType == "TRANSFER") {
            return problem(t.transferNeedsDestination)
        }
        if ((proposal.amountMinor ?: 0L) <= 0L) {
            return problem(t.noRecord)
        }
        val name = proposal.name.orEmpty()
        if (name.isBlank()) return problem(t.notFound(name))
        val existing = finance.wallets.first().firstOrNull {
            !it.wallet.hidden && !it.wallet.archived &&
                it.wallet.name.equals(name, ignoreCase = true)
        }
        if (existing != null) return problem(t.alreadyExists(name))
        val category = proposal.categoryHint?.let {
            findCategory(
                it,
                proposal.recordType?.takeIf { type ->
                    type == "EXPENSE" || type == "INCOME"
                }
            )
        }
        val lines = mutableListOf(
            t.addWallet(name),
            t.typeLine(proposal.walletType ?: "CASH"),
            t.currencyLine(proposal.currency),
            t.openingZero,
            t.thenAddRecord(
                proposal.recordType ?: "EXPENSE",
                proposal.amountMinor ?: 0L,
                proposal.currency,
                category?.name ?: proposal.categoryHint,
                name
            ),
            t.activeProfile
        )
        return ready(proposal, lines, categoryId = category?.id)
    }

    private suspend fun resolveAddCategory(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        val type = proposal.categoryType ?: "EXPENSE"
        val existing = finance.categories.first().any {
            !it.archived && it.type == type &&
                (it.name.equals(name, ignoreCase = true) ||
                    it.nameBn?.equals(name, ignoreCase = true) == true)
        }
        if (existing) return problem(t.alreadyExists(name))
        return ready(
            proposal,
            listOf(t.addCategory(name), t.typeLine(type), t.activeProfile)
        )
    }

    private suspend fun resolveAddBudget(
        proposal: AiActionProposal,
        settings: AppSettings,
        t: Texts
    ): AiActionResolution {
        val cycle = MonthlyCycle.cycleContaining(
            System.currentTimeMillis(), settings.cycleStartDay
        )
        val category = if (proposal.name.isNullOrBlank()) {
            null
        } else {
            findCategory(proposal.name, "EXPENSE")
                ?: return problem(t.notFound(proposal.name))
        }
        val duplicate = finance.budgets.first().any {
            !it.closed && it.periodStart == cycle.startMillis &&
                it.currency == proposal.currency &&
                it.categoryId == category?.id &&
                it.scope == if (category == null) "OVERALL" else "CATEGORY"
        }
        if (duplicate) {
            return problem(
                t.alreadyExists(category?.name ?: t.overallBudget)
            )
        }
        return ready(
            proposal,
            listOf(
                t.addBudget(category?.name),
                t.limitLine(proposal),
                t.cycleLine(cycle.startMillis, cycle.endExclusiveMillis),
                t.activeProfile
            ),
            categoryId = category?.id
        )
    }

    private suspend fun resolveAddBill(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        if (finance.bills.first().any {
                it.name.equals(name, ignoreCase = true)
            }
        ) {
            return problem(t.alreadyExists(name))
        }
        return ready(
            proposal,
            listOf(
                t.addBill(name),
                t.amountLine(proposal),
                t.frequencyLine(proposal.frequency ?: "MONTHLY"),
                t.firstDueToday,
                t.activeProfile
            )
        )
    }

    private suspend fun resolveAddGoal(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        if (finance.goals.first().any {
                it.goal.name.equals(name, ignoreCase = true)
            }
        ) {
            return problem(t.alreadyExists(name))
        }
        return ready(
            proposal,
            listOf(
                t.addGoal(name),
                t.targetLine(proposal),
                t.activeProfile
            )
        )
    }

    // ------------------------------------------------------------ targets

    private suspend fun resolveBudgetTarget(
        proposal: AiActionProposal,
        settings: AppSettings,
        t: Texts
    ): AiActionResolution {
        val cycle = MonthlyCycle.cycleContaining(
            System.currentTimeMillis(), settings.cycleStartDay
        )
        val budgets = finance.budgets.first()
            .filter { !it.closed && it.periodStart == cycle.startMillis }
        val budget = if (proposal.name.isNullOrBlank()) {
            budgets.firstOrNull { it.scope == "OVERALL" }
        } else {
            val category = findCategory(proposal.name, "EXPENSE")
            budgets.firstOrNull {
                it.categoryId == category?.id && category != null
            } ?: budgets.firstOrNull {
                it.name.equals(proposal.name, ignoreCase = true)
            }
        } ?: return problem(
            t.notFound(proposal.name ?: t.overallBudget)
        )
        val label = budget.name.ifBlank { t.overallBudget }
        val lines = if (proposal.kind == AiActionKind.EDIT_BUDGET) {
            listOf(
                t.editBudget(label),
                t.oldNewLine(
                    budget.limitMinor, proposal.amountMinor ?: 0L,
                    budget.currency
                )
            )
        } else {
            listOf(
                t.deleteBudget(label),
                t.limitLine(budget.limitMinor, budget.currency),
                t.recordsStay
            )
        }
        return ready(
            proposal, lines,
            targetId = budget.id,
            oldAmountMinor = budget.limitMinor
        )
    }

    private suspend fun resolveBillTarget(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        val bill = findByName(finance.bills.first(), name) { it.name }
            ?: return problem(t.notFound(name))
        val lines = if (proposal.kind == AiActionKind.EDIT_BILL) {
            listOf(
                t.editBill(bill.name),
                t.oldNewLine(
                    bill.amountMinor ?: 0L,
                    proposal.amountMinor ?: 0L, bill.currency
                )
            )
        } else {
            listOf(
                t.deleteBill(bill.name),
                t.amountLine(bill.amountMinor ?: 0L, bill.currency),
                t.frequencyLine(bill.frequency),
                t.recordsStay
            )
        }
        return ready(
            proposal, lines,
            targetId = bill.id,
            oldAmountMinor = bill.amountMinor
        )
    }

    private suspend fun resolveGoalTarget(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        val entry = findByName(finance.goals.first(), name) {
            it.goal.name
        } ?: return problem(t.notFound(name))
        val goal = entry.goal
        return when (proposal.kind) {
            AiActionKind.EDIT_GOAL -> ready(
                proposal,
                listOf(
                    t.editGoal(goal.name),
                    t.oldNewLine(
                        goal.targetMinor,
                        proposal.amountMinor ?: 0L, goal.currency
                    ),
                    t.savedLine(entry.savedMinor, goal.currency)
                ),
                targetId = goal.id,
                oldAmountMinor = goal.targetMinor
            )
            AiActionKind.DELETE_GOAL -> ready(
                proposal,
                listOf(
                    t.deleteGoal(goal.name),
                    t.targetLine(goal.targetMinor, goal.currency),
                    t.savedLine(entry.savedMinor, goal.currency),
                    t.goalDeleteNote
                ),
                targetId = goal.id,
                oldAmountMinor = goal.targetMinor
            )
            else -> { // ADD_GOAL_FUNDS
                val wallet = finance.wallets.first()
                    .filter { !it.wallet.hidden && !it.wallet.archived }
                    .firstOrNull { it.wallet.currency == goal.currency }
                    ?: finance.wallets.first()
                        .firstOrNull {
                            !it.wallet.hidden && !it.wallet.archived
                        }
                    ?: return problem(t.noWallet)
                ready(
                    proposal,
                    listOf(
                        t.addGoalFunds(goal.name),
                        t.amountLine(proposal),
                        t.fromWallet(wallet.wallet.name),
                        t.savedLine(entry.savedMinor, goal.currency)
                    ),
                    targetId = goal.id,
                    walletId = wallet.wallet.id
                )
            }
        }
    }

    private suspend fun resolveDeleteWallet(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        val entry = findByName(finance.wallets.first(), name) {
            it.wallet.name
        } ?: return problem(t.notFound(name))
        val count = finance.walletRecordCount(entry.wallet.id)
        if (count > 0) {
            return problem(t.walletNotEmpty(entry.wallet.name, count))
        }
        return ready(
            proposal,
            listOf(
                t.deleteWallet(entry.wallet.name),
                t.typeLine(entry.wallet.type),
                t.noRecords
            ),
            targetId = entry.wallet.id
        )
    }

    private suspend fun resolveDeleteCategory(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val name = proposal.name.orEmpty()
        val category = findCategory(name)
            ?: return problem(t.notFound(name))
        if (category.isDefault) {
            return problem(t.defaultCategory(category.name))
        }
        val count = finance.categoryRecordCount(category.id)
        return ready(
            proposal,
            listOf(
                t.deleteCategory(category.name),
                t.typeLine(category.type),
                t.categoryDeleteNote(count)
            ),
            targetId = category.id
        )
    }

    private suspend fun resolveRecordTarget(
        proposal: AiActionProposal,
        t: Texts
    ): AiActionResolution {
        val row = findRecord(proposal)
            ?: return problem(t.noRecord)
        val record = row.record
        if (proposal.kind == AiActionKind.EDIT_RECORD &&
            finance.getRecordBundle(record.id)?.splits
                ?.isNotEmpty() == true
        ) {
            return problem(t.splitRecord)
        }
        val lines = mutableListOf<String>()
        lines += if (proposal.kind == AiActionKind.EDIT_RECORD) {
            t.editRecord
        } else {
            t.deleteRecord
        }
        lines += recordLine(row)
        if (proposal.kind == AiActionKind.EDIT_RECORD) {
            lines += t.oldNewLine(
                record.amountMinor, proposal.amountMinor ?: 0L,
                record.currency
            )
        } else {
            lines += t.toTrash
        }
        return ready(
            proposal, lines,
            targetId = record.id,
            oldAmountMinor = record.amountMinor
        )
    }

    private suspend fun resolveBulkDelete(
        proposal: AiActionProposal,
        settings: AppSettings,
        t: Texts
    ): AiActionResolution {
        val (from, to) = scopeRange(proposal.bulkScope, settings)
        val rows = searchRecords(proposal, from, to, limit = 501)
        val deletable = rows.filter { isDeletable(it) }
        if (deletable.isEmpty()) return problem(t.noRecord)
        if (deletable.size > 500) return problem(t.tooMany)
        val lines = mutableListOf<String>()
        lines += t.bulkDeleteTitle(
            deletable.size, proposal.bulkScope, proposal.recordType
        )
        deletable.take(8).forEach { lines += recordLine(it) }
        if (deletable.size > 8) {
            lines += t.andMore(deletable.size - 8)
        }
        val excluded = rows.size - deletable.size
        if (excluded > 0) lines += t.managedExcluded(excluded)
        lines += t.toTrash
        return ready(
            proposal, lines,
            targetIds = deletable.map { it.record.id }
        )
    }

    // ------------------------------------------------------------ execute

    /** Runs a resolved action. Call ONLY from the Allow tap. */
    suspend fun execute(action: ResolvedAiAction): AiActionUndo? {
        val proposal = action.proposal
        val now = System.currentTimeMillis()
        return when (proposal.kind) {
            AiActionKind.ADD_WALLET -> {
                val type = proposal.walletType ?: "CASH"
                val saved = finance.saveWallet(
                    WalletEntity(
                        id = "",
                        name = proposal.name.orEmpty(),
                        type = type,
                        currency = proposal.currency,
                        icon = walletIcon(type),
                        colorHex = "#0F6B5B",
                        openingBalanceMinor = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                AiActionUndo(proposal.kind, createdId = saved.id)
            }
            AiActionKind.ADD_WALLET_AND_RECORD -> {
                // Never create the wallet for a record that
                // cannot be saved (transfer without destination,
                // non-positive amount).
                require(proposal.recordType != "TRANSFER") {
                    "Transfer needs a destination wallet"
                }
                require((proposal.amountMinor ?: 0L) > 0L) {
                    "Amount must be greater than zero"
                }
                val type = proposal.walletType ?: "CASH"
                // If a usable wallet of this name appeared since
                // the card was shown, save into it instead of
                // creating a duplicate same-name wallet. Undo
                // then removes only the record (createdId null).
                val existingWallet = finance.wallets.first()
                    .firstOrNull {
                        !it.wallet.hidden && !it.wallet.archived &&
                            it.wallet.name.equals(
                                proposal.name.orEmpty(),
                                ignoreCase = true
                            )
                    }?.wallet
                val wallet = existingWallet ?: finance.saveWallet(
                    WalletEntity(
                        id = "",
                        name = proposal.name.orEmpty(),
                        type = type,
                        currency = proposal.currency,
                        icon = walletIcon(type),
                        colorHex = "#0F6B5B",
                        openingBalanceMinor = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                val recordId = finance.saveRecord(
                    RecordDraft(
                        type = proposal.recordType ?: "EXPENSE",
                        walletId = wallet.id,
                        amountMinor = proposal.amountMinor ?: 0L,
                        currency = proposal.currency,
                        categoryId = action.categoryId,
                        dateTime = now,
                        note = proposal.recordNote ?: ""
                    )
                )
                AiActionUndo(
                    proposal.kind,
                    createdId = if (existingWallet == null) {
                        wallet.id
                    } else {
                        null
                    },
                    createdRecordId = recordId
                )
            }
            AiActionKind.ADD_CATEGORY -> {
                val saved = finance.saveCategory(
                    CategoryEntity(
                        id = "",
                        name = proposal.name.orEmpty(),
                        type = proposal.categoryType ?: "EXPENSE",
                        icon = "category",
                        colorHex = "#0F6B5B",
                        sortOrder = 1000,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                AiActionUndo(proposal.kind, createdId = saved.id)
            }
            AiActionKind.ADD_BUDGET -> {
                val cycle = MonthlyCycle.cycleContaining(
                    now, cycleStartDayCache
                )
                val category = action.categoryId?.let { id ->
                    finance.categories.first()
                        .firstOrNull { it.id == id }
                }
                val saved = finance.saveBudget(
                    BudgetEntity(
                        id = "",
                        name = category?.name ?: "",
                        scope = if (category == null) {
                            "OVERALL"
                        } else {
                            "CATEGORY"
                        },
                        categoryId = category?.id,
                        limitMinor = proposal.amountMinor ?: 0L,
                        currency = proposal.currency,
                        periodStart = cycle.startMillis,
                        periodEnd = cycle.endExclusiveMillis,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                AiActionUndo(proposal.kind, createdId = saved.id)
            }
            AiActionKind.ADD_BILL -> {
                val saved = finance.saveBill(
                    BillEntity(
                        id = "",
                        name = proposal.name.orEmpty(),
                        amountMinor = proposal.amountMinor,
                        currency = proposal.currency,
                        style = "FIXED",
                        frequency = proposal.frequency ?: "MONTHLY",
                        firstDueDate = startOfToday(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
                AiActionUndo(proposal.kind, createdId = saved.id)
            }
            AiActionKind.ADD_GOAL -> {
                val saved = finance.saveGoal(
                    GoalEntity(
                        id = "",
                        name = proposal.name.orEmpty(),
                        icon = "target",
                        colorHex = "#0F6B5B",
                        targetMinor = proposal.amountMinor ?: 0L,
                        currency = proposal.currency,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                AiActionUndo(proposal.kind, createdId = saved.id)
            }
            AiActionKind.EDIT_BUDGET -> {
                val budget = finance.getBudget(action.targetId.orEmpty())
                    ?: throw IllegalStateException("Budget not found")
                finance.saveBudget(
                    budget.copy(
                        limitMinor = proposal.amountMinor
                            ?: budget.limitMinor
                    )
                )
                AiActionUndo(
                    proposal.kind, budget = budget
                )
            }
            AiActionKind.DELETE_BUDGET -> {
                val budget = finance.getBudget(action.targetId.orEmpty())
                    ?: throw IllegalStateException("Budget not found")
                finance.deleteBudget(budget.id)
                AiActionUndo(proposal.kind, budget = budget)
            }
            AiActionKind.EDIT_BILL -> {
                val bill = finance.bills.first()
                    .firstOrNull { it.id == action.targetId }
                    ?: throw IllegalStateException("Bill not found")
                finance.saveBill(
                    bill.copy(
                        amountMinor = proposal.amountMinor
                            ?: bill.amountMinor,
                        style = "FIXED"
                    )
                )
                AiActionUndo(proposal.kind, bill = bill)
            }
            AiActionKind.DELETE_BILL -> {
                val bill = finance.bills.first()
                    .firstOrNull { it.id == action.targetId }
                    ?: throw IllegalStateException("Bill not found")
                finance.deleteBill(bill.id)
                AiActionUndo(proposal.kind, bill = bill)
            }
            AiActionKind.EDIT_GOAL -> {
                val goal = finance.goals.first()
                    .firstOrNull { it.goal.id == action.targetId }?.goal
                    ?: throw IllegalStateException("Goal not found")
                finance.saveGoal(
                    goal.copy(
                        targetMinor = proposal.amountMinor
                            ?: goal.targetMinor
                    )
                )
                AiActionUndo(
                    proposal.kind,
                    goalId = goal.id,
                    amountMinor = goal.targetMinor
                )
            }
            AiActionKind.DELETE_GOAL -> {
                val id = action.targetId
                    ?: throw IllegalStateException("Goal not found")
                finance.deleteGoal(id, GoalDeleteMode.RETURN_TO_WALLET)
                null
            }
            AiActionKind.ADD_GOAL_FUNDS -> {
                val goalId = action.targetId
                    ?: throw IllegalStateException("Goal not found")
                val walletId = action.walletId
                    ?: throw IllegalStateException("Wallet not found")
                finance.addGoalFunds(
                    goalId, walletId,
                    proposal.amountMinor ?: 0L, "AI Advisor"
                )
                AiActionUndo(
                    proposal.kind,
                    goalId = goalId,
                    walletId = walletId,
                    amountMinor = proposal.amountMinor
                )
            }
            AiActionKind.DELETE_WALLET -> {
                val wallet = finance.wallets.first()
                    .firstOrNull { it.wallet.id == action.targetId }
                    ?.wallet
                    ?: throw IllegalStateException("Wallet not found")
                finance.deleteWallet(wallet, WalletDeleteMode.EMPTY_ONLY)
                AiActionUndo(proposal.kind, wallet = wallet)
            }
            AiActionKind.DELETE_CATEGORY -> {
                val category = finance.categories.first()
                    .firstOrNull { it.id == action.targetId }
                    ?: throw IllegalStateException("Category not found")
                finance.deleteCategory(
                    category, CategoryDeleteMode.MOVE_RECORDS
                )
                null
            }
            AiActionKind.EDIT_RECORD -> {
                val bundle = finance.getRecordBundle(
                    action.targetId.orEmpty()
                ) ?: throw IllegalStateException("Record not found")
                val oldDraft = draftOf(
                    bundle.record, bundle.labelIds,
                    bundle.record.amountMinor
                )
                finance.saveRecord(
                    draftOf(
                        bundle.record, bundle.labelIds,
                        proposal.amountMinor
                            ?: bundle.record.amountMinor
                    )
                )
                AiActionUndo(proposal.kind, oldDraft = oldDraft)
            }
            AiActionKind.DELETE_RECORD -> {
                val deletedId = finance.deleteRecordToTrash(
                    action.targetId.orEmpty()
                ) ?: throw IllegalStateException("Record not found")
                AiActionUndo(
                    proposal.kind, trashIds = listOf(deletedId)
                )
            }
            AiActionKind.BULK_DELETE_RECORDS -> {
                val deletedIds =
                    finance.deleteRecordsToTrash(action.targetIds)
                check(deletedIds.isNotEmpty()) { "Nothing deleted" }
                AiActionUndo(proposal.kind, trashIds = deletedIds)
            }
        }
    }

    /** Undoes an executed action where a safe undo exists. */
    suspend fun undo(undo: AiActionUndo) {
        when {
            undo.kind == AiActionKind.ADD_WALLET_AND_RECORD -> {
                undo.createdRecordId?.let {
                    finance.deleteRecordToTrash(it)
                }
                val wallet = finance.wallets.first()
                    .firstOrNull { it.wallet.id == undo.createdId }
                    ?.wallet
                if (wallet != null &&
                    finance.walletRecordCount(wallet.id) == 0
                ) {
                    finance.deleteWallet(
                        wallet, WalletDeleteMode.EMPTY_ONLY
                    )
                }
            }
            undo.trashIds.isNotEmpty() ->
                undo.trashIds.forEach { finance.restoreTrash(it) }
            undo.oldDraft != null -> finance.saveRecord(undo.oldDraft)
            undo.wallet != null -> finance.saveWallet(undo.wallet)
            undo.budget != null -> finance.saveBudget(undo.budget)
            undo.bill != null -> finance.saveBill(undo.bill)
            undo.kind == AiActionKind.EDIT_GOAL &&
                undo.goalId != null && undo.amountMinor != null -> {
                val goal = finance.goals.first()
                    .firstOrNull { it.goal.id == undo.goalId }?.goal
                if (goal != null) {
                    finance.saveGoal(
                        goal.copy(targetMinor = undo.amountMinor)
                    )
                }
            }
            undo.kind == AiActionKind.ADD_GOAL_FUNDS &&
                undo.goalId != null && undo.walletId != null &&
                undo.amountMinor != null ->
                finance.withdrawGoalFunds(
                    undo.goalId, undo.walletId, undo.amountMinor,
                    "AI Advisor undo"
                )
            undo.createdId != null -> when (undo.kind) {
                AiActionKind.ADD_WALLET -> {
                    val wallet = finance.wallets.first()
                        .firstOrNull { it.wallet.id == undo.createdId }
                        ?.wallet
                    if (wallet != null &&
                        finance.walletRecordCount(wallet.id) == 0
                    ) {
                        finance.deleteWallet(
                            wallet, WalletDeleteMode.EMPTY_ONLY
                        )
                    }
                }
                AiActionKind.ADD_CATEGORY -> {
                    val category = finance.categories.first()
                        .firstOrNull { it.id == undo.createdId }
                    if (category != null) {
                        finance.deleteCategory(
                            category, CategoryDeleteMode.MOVE_RECORDS
                        )
                    }
                }
                AiActionKind.ADD_BUDGET ->
                    finance.deleteBudget(undo.createdId)
                AiActionKind.ADD_BILL ->
                    finance.deleteBill(undo.createdId)
                AiActionKind.ADD_GOAL -> finance.deleteGoal(
                    undo.createdId, GoalDeleteMode.RETURN_TO_WALLET
                )
                else -> Unit
            }
            else -> Unit
        }
    }

    /**
     * Cycle start day captured at resolve time so execute creates
     * the budget for the same cycle the card showed.
     */
    private var cycleStartDayCache: Int = 1

    fun noteSettings(settings: AppSettings) {
        cycleStartDayCache = settings.cycleStartDay
    }

    // ------------------------------------------------------------ helpers

    private fun ready(
        proposal: AiActionProposal,
        lines: List<String>,
        targetId: String? = null,
        targetIds: List<String> = emptyList(),
        walletId: String? = null,
        categoryId: String? = null,
        oldAmountMinor: Long? = null
    ): AiActionResolution = AiActionResolution.Ready(
        ResolvedAiAction(
            proposal = proposal,
            detailLines = lines,
            targetId = targetId,
            targetIds = targetIds,
            walletId = walletId,
            categoryId = categoryId,
            oldAmountMinor = oldAmountMinor
        )
    )

    private fun problem(text: String): AiActionResolution =
        AiActionResolution.Problem(text)

    private suspend fun findCategory(
        name: String,
        type: String? = null
    ): CategoryEntity? {
        // Type matters: an EXPENSE record must never land in the
        // INCOME "Salary" category (or the reverse) just because
        // the names match.
        val categories = finance.categories.first()
            .filter {
                !it.archived && (type == null || it.type == type)
            }
        return categories.firstOrNull {
            it.name.equals(name, ignoreCase = true) ||
                it.nameBn?.equals(name, ignoreCase = true) == true
        } ?: categories.firstOrNull {
            it.name.contains(name, ignoreCase = true) ||
                name.contains(it.name, ignoreCase = true)
        } ?: aliasCategory(name)?.let { alias ->
            categories.firstOrNull {
                it.name.equals(alias, ignoreCase = true)
            }
        }
    }

    private fun aliasCategory(hint: String): String? =
        when (hint.lowercase()) {
            "bazar", "grocery", "groceries", "বাজার" -> "Groceries"
            "cha", "tea", "coffee", "chips", "chocolate" ->
                "Tea & Snacks"
            "restaurant", "lunch", "dinner", "breakfast" ->
                "Food & Dining"
            "medicine", "pharmacy", "ওষুধ" -> "Medicine"
            "recharge", "রিচার্জ" -> "Mobile recharge"
            "rent", "vara", "ভাড়া" -> "Rent"
            "salary", "beton", "বেতন" -> "Salary"
            "bill", "বিল" -> "Bills & Utilities"
            else -> null
        }

    private fun <T> findByName(
        items: List<T>,
        name: String,
        nameOf: (T) -> String
    ): T? = items.firstOrNull {
        nameOf(it).equals(name, ignoreCase = true)
    } ?: items.filter {
        nameOf(it).contains(name, ignoreCase = true) ||
            name.contains(nameOf(it), ignoreCase = true)
    }.singleOrNull()

    private fun isDeletable(row: RecordListRow): Boolean =
        isUserEditableSource(row.record.source) &&
            row.record.emiPlanId == null

    private suspend fun searchRecords(
        proposal: AiActionProposal,
        from: Long,
        to: Long,
        limit: Int
    ): List<RecordListRow> {
        val hints = listOfNotNull(
            proposal.targetHint,
            proposal.targetHint?.let { aliasCategory(it) }
        ).distinct()
        if (hints.isEmpty()) {
            return finance.searchHistory(
                search = "",
                type = proposal.recordType,
                fromMillis = from,
                toMillis = to,
                walletId = null,
                categoryId = null,
                minMinor = null,
                maxMinor = null,
                limit = limit,
                offset = 0
            )
        }
        for (hint in hints) {
            val rows = finance.searchHistory(
                search = hint,
                type = proposal.recordType,
                fromMillis = from,
                toMillis = to,
                walletId = null,
                categoryId = null,
                minMinor = null,
                maxMinor = null,
                limit = limit,
                offset = 0
            )
            if (rows.isNotEmpty()) return rows
        }
        return emptyList()
    }

    private suspend fun findRecord(
        proposal: AiActionProposal
    ): RecordListRow? = searchRecords(
        proposal, from = 0L, to = Long.MAX_VALUE / 2, limit = 50
    ).firstOrNull { isDeletable(it) }

    private fun scopeRange(
        scope: AiBulkScope,
        settings: AppSettings
    ): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val todayStart = startOfToday()
        val todayEnd = todayStart + DAY_MILLIS - 1L
        return when (scope) {
            AiBulkScope.TODAY -> todayStart to todayEnd
            AiBulkScope.WEEK ->
                (todayStart - 6L * DAY_MILLIS) to todayEnd
            AiBulkScope.CYCLE -> {
                val cycle = MonthlyCycle.cycleContaining(
                    now, settings.cycleStartDay
                )
                cycle.startMillis to (cycle.endExclusiveMillis - 1L)
            }
            AiBulkScope.ALL -> 0L to (Long.MAX_VALUE / 2)
        }
    }

    private fun startOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun draftOf(
        record: com.hisabnest.app.data.local.RecordEntity,
        labelIds: List<String>,
        amountMinor: Long
    ): RecordDraft = RecordDraft(
        id = record.id,
        type = record.type,
        walletId = record.walletId,
        toWalletId = record.toWalletId,
        amountMinor = amountMinor,
        currency = record.currency,
        categoryId = record.categoryId,
        subCategoryId = record.subCategoryId,
        dateTime = record.dateTime,
        note = record.note,
        transferFeeMinor = record.transferFeeMinor,
        receivedAmountMinor = record.receivedAmountMinor,
        receivedCurrency = record.receivedCurrency,
        fxRate = record.fxRate,
        labelIds = labelIds,
        contactId = record.contactId,
        placeId = record.placeId
    )

    private fun walletIcon(type: String): String = when (type) {
        "CASH" -> "cash"
        "BANK" -> "bank"
        "MFS" -> "mfs"
        "CARD" -> "card"
        "SAVINGS" -> "savings"
        else -> "wallet"
    }

    private fun recordLine(row: RecordListRow): String {
        val record = row.record
        val date = SimpleDateFormat("dd MMM yyyy", Locale.US)
            .format(Date(record.dateTime))
        val label = row.categoryName?.takeIf { it.isNotBlank() }
            ?: record.note.takeIf { it.isNotBlank() }
            ?: record.type
        val note = record.note.takeIf {
            it.isNotBlank() && it != label
        }
        return buildString {
            append(date).append(" · ")
            append(record.type).append(" · ")
            append(
                DecimalText.minorToDecimal(
                    record.amountMinor, record.currency
                )
            ).append(' ').append(record.currency)
            append(" · ").append(label)
            if (note != null) append(" · ").append(note)
            append(" · ").append(row.walletName)
        }
    }

    private companion object {
        const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }

    // ------------------------------------------------------------ texts

    private class Texts(private val lang: AiLang) {
        private fun t(en: String, bn: String, banglish: String) =
            when (lang) {
                AiLang.EN -> en
                AiLang.BN -> bn
                AiLang.BANGLISH -> banglish
            }

        private fun money(minor: Long, currency: String): String =
            DecimalText.minorToDecimal(minor, currency) + " " + currency

        val overallBudget: String
            get() = t("Overall budget", "Overall budget", "Overall budget")
        val activeProfile: String
            get() = t(
                "In the active profile",
                "Active profile-এ",
                "Active profile e"
            )
        val openingZero: String
            get() = t(
                "Opening balance: 0",
                "Opening balance: ০",
                "Opening balance: 0"
            )
        val firstDueToday: String
            get() = t(
                "First due date: today (change it in Regulars)",
                "প্রথম due date: আজ (Regulars থেকে বদলানো যাবে)",
                "Prothom due date: ajke (Regulars theke bodlano jabe)"
            )
        val recordsStay: String
            get() = t(
                "Existing records stay unchanged",
                "আগের record অপরিবর্তিত থাকবে",
                "Ager record oporibortito thakbe"
            )
        val noRecords: String
            get() = t(
                "No records in this wallet",
                "এই wallet-এ কোনো record নেই",
                "Ei wallet e kono record nai"
            )
        val toTrash: String
            get() = t(
                "Deleted records go to Trash; Undo is available " +
                    "after Allow",
                "Delete করা record Trash-এ যাবে; Allow-এর পর " +
                    "Undo করা যাবে",
                "Delete kora record Trash e jabe; Allow er por " +
                    "Undo kora jabe"
            )
        val editRecord: String
            get() = t(
                "Edit this record's amount",
                "এই record-এর amount বদলানো হবে",
                "Ei record er amount bodlano hobe"
            )
        val deleteRecord: String
            get() = t(
                "Delete this record",
                "এই record delete করা হবে",
                "Ei record delete kora hobe"
            )
        val goalDeleteNote: String
            get() = t(
                "Saved money returns to its wallet",
                "জমানো টাকা তার wallet-এ ফিরে যাবে",
                "Jomano taka tar wallet e fire jabe"
            )
        val noWallet: String
            get() = t(
                "Add a wallet first, then ask me again. " +
                    "Nothing has been changed.",
                "আগে একটি wallet যোগ করুন, তারপর আবার বলুন। " +
                    "কিছুই বদলানো হয়নি।",
                "Age ekta wallet add koro, tarpor abar bolo. " +
                    "Kichui bodlano hoy nai."
            )
        val transferNeedsDestination: String
            get() = t(
                "A transfer needs both a source and a " +
                    "destination wallet, so I cannot save it " +
                    "from this card. Add the transfer from the " +
                    "record screen instead. Nothing has been " +
                    "changed.",
                "Transfer-এর জন্য source ও destination দুটি " +
                    "wallet-ই লাগবে, তাই এই card থেকে save করা " +
                    "যাবে না। Record screen থেকে transfer যোগ " +
                    "করুন। কিছুই বদলানো হয়নি।",
                "Transfer er jonno source o destination duto " +
                    "wallet-i lagbe, tai ei card theke save kora " +
                    "jabe na. Record screen theke transfer add " +
                    "koro. Kichui bodlano hoy nai."
            )
        val noRecord: String
            get() = t(
                "I could not find a matching record in the " +
                    "active profile, so there is nothing to " +
                    "change. Nothing has been changed.",
                "Active profile-এ মিলে এমন record পাইনি, তাই " +
                    "বদলানোর কিছু নেই। কিছুই বদলানো হয়নি।",
                "Active profile e mile emon record pai nai, tai " +
                    "bodlanor kichu nai. Kichui bodlano hoy nai."
            )
        val splitRecord: String
            get() = t(
                "That record has category splits, so edit it " +
                    "from History to keep the splits correct. " +
                    "Nothing has been changed.",
                "ওই record-এ category split আছে, তাই History " +
                    "থেকে edit করুন যাতে split ঠিক থাকে। কিছুই " +
                    "বদলানো হয়নি।",
                "Oi record e category split ache, tai History " +
                    "theke edit koro jate split thik thake. " +
                    "Kichui bodlano hoy nai."
            )
        val tooMany: String
            get() = t(
                "That matches more than 500 records. Please " +
                    "narrow it down, for example by month or " +
                    "category. Nothing has been changed.",
                "এতে ৫০০-এর বেশি record মিলেছে। মাস বা category " +
                    "দিয়ে ছোট করে বলুন। কিছুই বদলানো হয়নি।",
                "Ete 500 er beshi record mileche. Mash ba " +
                    "category diye chhoto kore bolo. Kichui " +
                    "bodlano hoy nai."
            )

        fun alreadyExists(name: String): String = t(
            "\"$name\" already exists in the active profile, so " +
                "I did not prepare a duplicate. Nothing has " +
                "been changed.",
            "\"$name\" active profile-এ আগেই আছে, তাই duplicate " +
                "তৈরি করিনি। কিছুই বদলানো হয়নি।",
            "\"$name\" active profile e agei ache, tai duplicate " +
                "toiri kori nai. Kichui bodlano hoy nai."
        )

        fun notFound(name: String): String = t(
            "I could not find \"$name\" in the active profile. " +
                "Check the name and ask again. Nothing has " +
                "been changed.",
            "Active profile-এ \"$name\" পাইনি। নামটা দেখে আবার " +
                "বলুন। কিছুই বদলানো হয়নি।",
            "Active profile e \"$name\" pai nai. Nam ta dekhe " +
                "abar bolo. Kichui bodlano hoy nai."
        )

        fun walletNotEmpty(name: String, count: Int): String = t(
            "Wallet \"$name\" has $count record(s), so I will " +
                "not delete it from here. Use Settings > Your " +
                "data > Wallets to move its records or send " +
                "them to Trash first. Nothing has been changed.",
            "\"$name\" wallet-এ ${count}টি record আছে, তাই এখান " +
                "থেকে delete করব না। Settings > Your data > " +
                "Wallets থেকে record সরান বা Trash-এ পাঠান। " +
                "কিছুই বদলানো হয়নি।",
            "\"$name\" wallet e $count ta record ache, tai " +
                "ekhan theke delete korbo na. Settings > Your " +
                "data > Wallets theke record sorao ba Trash e " +
                "pathao. Kichui bodlano hoy nai."
        )

        fun defaultCategory(name: String): String = t(
            "\"$name\" is a default category, so I will not " +
                "delete it from here. Nothing has been changed.",
            "\"$name\" default category, তাই এখান থেকে delete " +
                "করব না। কিছুই বদলানো হয়নি।",
            "\"$name\" default category, tai ekhan theke " +
                "delete korbo na. Kichui bodlano hoy nai."
        )

        fun addWallet(name: String) = t(
            "Add wallet \"$name\"",
            "\"$name\" wallet যোগ করা হবে",
            "\"$name\" wallet add kora hobe"
        )

        fun thenAddRecord(
            type: String,
            minor: Long,
            currency: String,
            category: String?,
            walletName: String
        ): String {
            val kindEn = when (type) {
                "INCOME" -> "income"
                "TRANSFER" -> "transfer"
                else -> "expense"
            }
            val kindBn = when (type) {
                "INCOME" -> "আয়"
                "TRANSFER" -> "transfer"
                else -> "খরচ"
            }
            val cat = category?.let { " ($it)" } ?: ""
            return t(
                "Then add ${money(minor, currency)} $kindEn$cat " +
                    "in \"$walletName\"",
                "তারপর \"$walletName\"-এ ${money(minor, currency)} " +
                    "$kindBn$cat যোগ করা হবে",
                "Tarpor \"$walletName\" e ${money(minor, currency)} " +
                    "$kindEn$cat add kora hobe"
            )
        }

        fun addCategory(name: String) = t(
            "Add category \"$name\"",
            "\"$name\" category যোগ করা হবে",
            "\"$name\" category add kora hobe"
        )

        fun addBudget(category: String?) = t(
            if (category == null) "Add overall budget"
            else "Add budget for \"$category\"",
            if (category == null) "Overall budget যোগ করা হবে"
            else "\"$category\"-এর budget যোগ করা হবে",
            if (category == null) "Overall budget add kora hobe"
            else "\"$category\" er budget add kora hobe"
        )

        fun addBill(name: String) = t(
            "Add bill \"$name\"",
            "\"$name\" bill যোগ করা হবে",
            "\"$name\" bill add kora hobe"
        )

        fun addGoal(name: String) = t(
            "Add goal \"$name\"",
            "\"$name\" goal যোগ করা হবে",
            "\"$name\" goal add kora hobe"
        )

        fun editBudget(name: String) = t(
            "Edit budget \"$name\"",
            "\"$name\" budget বদলানো হবে",
            "\"$name\" budget bodlano hobe"
        )

        fun deleteBudget(name: String) = t(
            "Delete budget \"$name\"",
            "\"$name\" budget delete করা হবে",
            "\"$name\" budget delete kora hobe"
        )

        fun editBill(name: String) = t(
            "Edit bill \"$name\"",
            "\"$name\" bill বদলানো হবে",
            "\"$name\" bill bodlano hobe"
        )

        fun deleteBill(name: String) = t(
            "Delete bill \"$name\"",
            "\"$name\" bill delete করা হবে",
            "\"$name\" bill delete kora hobe"
        )

        fun editGoal(name: String) = t(
            "Edit goal \"$name\"",
            "\"$name\" goal বদলানো হবে",
            "\"$name\" goal bodlano hobe"
        )

        fun deleteGoal(name: String) = t(
            "Delete goal \"$name\"",
            "\"$name\" goal delete করা হবে",
            "\"$name\" goal delete kora hobe"
        )

        fun addGoalFunds(name: String) = t(
            "Add money to goal \"$name\"",
            "\"$name\" goal-এ টাকা যোগ করা হবে",
            "\"$name\" goal e taka add kora hobe"
        )

        fun deleteWallet(name: String) = t(
            "Delete wallet \"$name\"",
            "\"$name\" wallet delete করা হবে",
            "\"$name\" wallet delete kora hobe"
        )

        fun deleteCategory(name: String) = t(
            "Delete category \"$name\"",
            "\"$name\" category delete করা হবে",
            "\"$name\" category delete kora hobe"
        )

        fun categoryDeleteNote(count: Int): String = t(
            "$count record(s) will move to Other",
            "${count}টি record Other-এ সরে যাবে",
            "$count ta record Other e sore jabe"
        )

        fun typeLine(type: String) = t(
            "Type: $type", "ধরন: $type", "Type: $type"
        )

        fun currencyLine(currency: String) = t(
            "Currency: $currency",
            "Currency: $currency",
            "Currency: $currency"
        )

        fun limitLine(proposal: AiActionProposal): String =
            limitLine(proposal.amountMinor ?: 0L, proposal.currency)

        fun limitLine(minor: Long, currency: String) = t(
            "Limit: ${money(minor, currency)}",
            "Limit: ${money(minor, currency)}",
            "Limit: ${money(minor, currency)}"
        )

        fun amountLine(proposal: AiActionProposal): String =
            amountLine(proposal.amountMinor ?: 0L, proposal.currency)

        fun amountLine(minor: Long, currency: String) = t(
            "Amount: ${money(minor, currency)}",
            "Amount: ${money(minor, currency)}",
            "Amount: ${money(minor, currency)}"
        )

        fun targetLine(proposal: AiActionProposal): String =
            targetLine(proposal.amountMinor ?: 0L, proposal.currency)

        fun targetLine(minor: Long, currency: String) = t(
            "Target: ${money(minor, currency)}",
            "Target: ${money(minor, currency)}",
            "Target: ${money(minor, currency)}"
        )

        fun savedLine(minor: Long, currency: String) = t(
            "Saved so far: ${money(minor, currency)}",
            "এখন পর্যন্ত জমেছে: ${money(minor, currency)}",
            "Ekhon porjonto jomeche: ${money(minor, currency)}"
        )

        fun fromWallet(name: String) = t(
            "From wallet: $name",
            "Wallet থেকে: $name",
            "Wallet theke: $name"
        )

        fun frequencyLine(frequency: String) = t(
            "Frequency: ${frequency.lowercase()}",
            "Frequency: ${frequency.lowercase()}",
            "Frequency: ${frequency.lowercase()}"
        )

        fun cycleLine(start: Long, endExclusive: Long): String {
            val format = SimpleDateFormat("dd MMM yyyy", Locale.US)
            val range = format.format(Date(start)) + " - " +
                format.format(Date(endExclusive - 1L))
            return t(
                "Cycle: $range", "Cycle: $range", "Cycle: $range"
            )
        }

        fun oldNewLine(
            oldMinor: Long,
            newMinor: Long,
            currency: String
        ): String = t(
            "${money(oldMinor, currency)} -> " +
                money(newMinor, currency),
            "${money(oldMinor, currency)} -> " +
                money(newMinor, currency),
            "${money(oldMinor, currency)} -> " +
                money(newMinor, currency)
        )

        fun bulkDeleteTitle(
            count: Int,
            scope: AiBulkScope,
            recordType: String?
        ): String {
            val scopeEn = when (scope) {
                AiBulkScope.TODAY -> "today"
                AiBulkScope.WEEK -> "last 7 days"
                AiBulkScope.CYCLE -> "this cycle"
                AiBulkScope.ALL -> "all time"
            }
            val scopeBn = when (scope) {
                AiBulkScope.TODAY -> "আজকের"
                AiBulkScope.WEEK -> "গত ৭ দিনের"
                AiBulkScope.CYCLE -> "এই cycle-এর"
                AiBulkScope.ALL -> "সব সময়ের"
            }
            val scopeBanglish = when (scope) {
                AiBulkScope.TODAY -> "ajker"
                AiBulkScope.WEEK -> "goto 7 diner"
                AiBulkScope.CYCLE -> "ei cycle er"
                AiBulkScope.ALL -> "shob somoyer"
            }
            val type = recordType?.lowercase() ?: "record"
            return t(
                "Delete $count $type record(s), $scopeEn",
                "$scopeBn ${count}টি $type record delete করা হবে",
                "$scopeBanglish $count ta $type record delete " +
                    "kora hobe"
            )
        }

        fun andMore(count: Int): String = t(
            "… and $count more",
            "… আরও ${count}টি",
            "… aro $count ta"
        )

        fun managedExcluded(count: Int): String = t(
            "$count managed record(s) (goal/bill/EMI) are not " +
                "included",
            "${count}টি managed record (goal/bill/EMI) এর মধ্যে " +
                "নেই",
            "$count ta managed record (goal/bill/EMI) er " +
                "moddhe nai"
        )
    }
}
