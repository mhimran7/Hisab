package com.hisabnest.app.ai

import com.hisabnest.app.data.local.AiMessageEntity
import com.hisabnest.app.data.local.AppDatabase
import com.hisabnest.app.data.local.BudgetEntity
import com.hisabnest.app.data.local.CategoryEntity
import com.hisabnest.app.data.local.RecordEntity
import com.hisabnest.app.data.local.RecordSplitEntity
import com.hisabnest.app.data.local.InsightSnapshotEntity
import com.hisabnest.app.data.local.LoanEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.SecureStore
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.FinanceRepository
import com.hisabnest.app.data.repo.LoanSummary
import com.hisabnest.app.data.repo.RecordDraft
import com.hisabnest.app.data.repo.cardSummary
import com.hisabnest.app.data.repo.emiSummary
import com.hisabnest.app.data.repo.loanSummary
import com.hisabnest.app.data.repo.monthlyDebtPaymentMinor
import com.hisabnest.app.domain.JsonMini
import com.hisabnest.app.domain.CycleRange
import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.MonthlyCycle
import com.hisabnest.app.ui.budgets.budgetUsedMinor
import com.hisabnest.app.ui.budgets.expenseEntries
import com.hisabnest.app.ui.budgets.expenseMinorIn
import com.hisabnest.app.ui.budgets.incomeMinorIn
import com.hisabnest.app.ui.budgets.parentMap
import com.hisabnest.app.ui.common.computeCycleInsights
import com.hisabnest.app.ui.ai.ReceiptOcrParser
import java.util.Calendar
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * M9 AI hub logic (kit 5.16). Rules enforced here, not just in UI:
 *  - No API key or no consent -> no network call, ever. Callers get
 *    the on-device insights/parser instead.
 *  - Advisor/report context is [AdvisorContext] aggregates only;
 *    record notes and contact names cannot enter it.
 *  - The API key comes from SecureStore and is never stored in the
 *    database, a backup, cloud sync or a log.
 *  - Chat/report history is local (backup yes, cloud sync no).
 */
/**
 * One advisor answer. When the on-device engine parsed an
 * expense/income statement, [candidate] carries the confirmable
 * record plus the resolved wallet/category for the chat card.
 */
data class AdvisorReply(
    val messageId: String,
    val source: String,
    val candidate: ParsedCandidate? = null,
    val walletId: String? = null,
    val walletName: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    /**
     * Resolved action awaiting the user's Allow/Cancel on the
     * permission card. Null unless the message was an action
     * request that could be prepared exactly.
     */
    val action: ResolvedAiAction? = null,
    /**
     * Set when Gemini failed and this answer came from the
     * on-device engine instead; UI shows the detail + Retry.
     */
    val geminiError: AiException? = null,
    /**
     * One-line notice the UI toasts (e.g. Gemini failed and the
     * photo was read on-device instead), so a fallback is never
     * silent. Null when there is nothing extra to say.
     */
    val notice: String? = null
)

@Singleton
class AiRepository @Inject constructor(
    private val db: AppDatabase,
    private val finance: FinanceRepository,
    private val settingsStore: SettingsStore,
    private val secureStore: SecureStore,
    private val gemini: GeminiClient,
    private val memoryStore: AiMemoryStore
) {
    val messages: Flow<List<AiMessageEntity>> = db.aiDao().observeMessages()

    /** Permission-card actions: resolve, execute on Allow, undo. */
    private val actionExecutor = AiActionExecutor(finance)
    val latestSnapshot: Flow<InsightSnapshotEntity?> =
        db.aiDao().observeLatestSnapshot()

    /** Learned on-device memory (never synced). */
    val aiMemory: Flow<AiMemory> = memoryStore.memory

    suspend fun clearAiMemory() = memoryStore.clear()

    suspend fun setAiMemoryEnabled(enabled: Boolean) =
        memoryStore.setEnabled(enabled)

    /** Backup hook: JSON for an "ai_memory" payload key. */
    suspend fun exportAiMemoryJson(): String = memoryStore.exportJson()

    suspend fun importAiMemoryJson(json: String) =
        memoryStore.importJson(json)

    /** Applies learned category/wallet patterns to candidates. */
    suspend fun applyMemory(
        candidates: List<ParsedCandidate>
    ): List<ParsedCandidate> {
        val memory = memoryStore.current()
        return candidates.map {
            AiMemoryEngine.applyToCandidate(memory, it)
        }
    }

    /**
     * Settings "Test key": one tiny ping (no user data) through
     * the same model fallback chain. Returns the model that
     * answered; throws [AiException] with HTTP detail on failure.
     */
    suspend fun testGeminiKey(settings: AppSettings): String {
        val (key, model) = requireGemini(settings)
        return gemini.testConnection(key, model)
    }

    /**
     * Accurate model choices for the saved key. Consent and
     * key are required exactly like an AI call; no finance
     * data is sent to list models.
     */
    suspend fun listAvailableModels(
        settings: AppSettings
    ): List<AiModels.Option> {
        val (key, _) = requireGemini(settings)
        return gemini.listAvailableModels(key)
    }

    fun hasApiKey(): Boolean = secureStore.hasGeminiApiKey()
    fun maskedApiKey(): String? = secureStore.maskedGeminiApiKey()
    fun setApiKey(key: String?) = secureStore.setGeminiApiKey(key)

    /** True only when a Gemini call may be made right now. */
    fun canUseGemini(settings: AppSettings): Boolean =
        settings.aiConsentGiven && secureStore.hasGeminiApiKey()

    private fun requireGemini(settings: AppSettings): Pair<String, String> {
        if (!settings.aiConsentGiven) {
            throw AiException(
                AiErrorKind.CONSENT_REQUIRED,
                "Data-sharing consent has not been given"
            )
        }
        val key = secureStore.geminiApiKey()
            ?: throw AiException(AiErrorKind.NO_KEY, "No API key saved")
        return key to AiModels.resolve(settings.aiModelSpeed, settings.aiCustomModel)
    }

    /**
     * Income total split by source category for [start, end),
     * largest first. Sub-categories roll up to their parent, like
     * the expense top categories; a record with no category (or a
     * deleted one) keeps a blank label so answers can honestly
     * say the source was not recorded. Labels + totals only.
     */
    private fun incomeSourcesIn(
        records: List<RecordEntity>,
        categories: List<CategoryEntity>,
        start: Long,
        end: Long
    ): List<Pair<String, Long>> {
        val parents = parentMap(categories)
        val names = categories.associate { it.id to it.name }
        return records
            .filter {
                it.type == "INCOME" &&
                    it.dateTime >= start && it.dateTime < end
            }
            .groupBy { record ->
                val categoryId = record.subCategoryId
                    ?: record.categoryId
                val parentId = categoryId?.let { parents[it] }
                parentId ?: categoryId
            }
            .map { (categoryId, entries) ->
                (categoryId?.let { names[it] } ?: "") to
                    entries.sumOf { it.amountMinor }
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
    }


    /**
     * Every expense line in [start, end), grouped by parent
     * category + item and largest first, so a detail answer can
     * list each category/item with its amount. Item is the
     * record's short note when present, else the sub-category
     * name; split records count per split. On-device only: the
     * note text in [ExpenseDetail.item] is shown back to the
     * user and never enters the online-AI context, which carries
     * category totals only.
     */
    private fun expenseBreakdownIn(
        records: List<RecordEntity>,
        splits: List<RecordSplitEntity>,
        categories: List<CategoryEntity>,
        start: Long,
        end: Long
    ): List<ExpenseDetail> {
        val parents = parentMap(categories)
        val names = categories.associate { it.id to it.name }
        val splitsByRecord = splits.groupBy { it.recordId }
        fun cleanItem(raw: String): String =
            raw.lineSequence().firstOrNull().orEmpty()
                .replace(Regex("\\s+"), " ").trim().take(48)
        fun categoryName(categoryId: String?): String {
            val parentId = categoryId?.let { parents[it] }
            return (parentId ?: categoryId)
                ?.let { names[it] } ?: ""
        }
        val lines = mutableListOf<ExpenseDetail>()
        for (record in records) {
            if (record.type != "EXPENSE" ||
                record.dateTime < start || record.dateTime >= end
            ) {
                continue
            }
            val recordSplits = splitsByRecord[record.id].orEmpty()
            if (recordSplits.isEmpty()) {
                val subName = record.subCategoryId
                    ?.let { names[it] } ?: ""
                val item = cleanItem(record.note)
                    .ifBlank { subName }
                lines += ExpenseDetail(
                    category = categoryName(
                        record.subCategoryId ?: record.categoryId
                    ),
                    item = item,
                    amountMinor = record.amountMinor
                )
            } else {
                for (split in recordSplits) {
                    val subName = names[split.categoryId] ?: ""
                    val item = cleanItem(split.note)
                        .ifBlank { cleanItem(record.note) }
                        .ifBlank {
                            if (parents[split.categoryId] != null) {
                                subName
                            } else {
                                ""
                            }
                        }
                    lines += ExpenseDetail(
                        category = categoryName(split.categoryId),
                        item = item,
                        amountMinor = split.amountMinor
                    )
                }
            }
        }
        return lines
            .filter { it.amountMinor > 0 }
            .groupBy { it.category to it.item }
            .map { (key, entries) ->
                ExpenseDetail(
                    category = key.first,
                    item = key.second,
                    amountMinor = entries.sumOf { it.amountMinor },
                    count = entries.size
                )
            }
            .sortedByDescending { it.amountMinor }
    }

    /**
     * Builds the aggregates-only context for the current cycle in the
     * home currency, reusing the same forecast/health/debt math as
     * Home and Stats so numbers always agree across the app.
     */
    suspend fun buildContext(settings: AppSettings): AdvisorContext {
        val now = System.currentTimeMillis()
        val wallets = finance.wallets.first()
        val currency = when {
            wallets.any { it.wallet.currency == settings.mainCurrency } ->
                settings.mainCurrency
            wallets.isNotEmpty() -> wallets.first().wallet.currency
            else -> settings.mainCurrency
        }
        val cycle = MonthlyCycle.cycleContaining(now, settings.cycleStartDay)
        val historyStart =
            MonthlyCycle.shift(cycle, settings.cycleStartDay, -3).startMillis
        val records = finance.recordsInRange(
            currency, historyStart, cycle.endExclusiveMillis
        ).first()
        val splits = finance.splitsInRange(
            currency, historyStart, cycle.endExclusiveMillis
        ).first()
        val categories = finance.categories.first()
        val budgets = finance.budgets.first()
        val totalBalance = wallets
            .filter {
                it.wallet.currency == currency &&
                    it.wallet.includeInTotal && !it.wallet.hidden
            }
            .sumOf { it.balanceMinor }

        val bills = finance.bills.first()
        val billsById = bills.associateBy { it.id }
        val remainingPlannedBills = finance.billOccurrences.first()
            .filter { occurrence ->
                occurrence.status == "UPCOMING" &&
                    occurrence.dueDate >= now &&
                    occurrence.dueDate < cycle.endExclusiveMillis &&
                    billsById[occurrence.billId]?.currency == currency &&
                    billsById[occurrence.billId]?.active == true
            }
            .sumOf { billsById[it.billId]?.amountMinor ?: 0L }

        val loanSummaries = finance.loans.first()
            .map { loanSummary(it, finance.loanPayments.first()) }
        val emiPlans = finance.emiPlans.first()
        val emiInstallments = finance.emiInstallments.first()
        val emiSummaries = emiPlans.map { emiSummary(it, emiInstallments) }
        val cardSummaries = finance.cardProfiles.first().mapNotNull { profile ->
            wallets.firstOrNull { it.wallet.id == profile.walletId }?.let { wallet ->
                cardSummary(
                    profile = profile,
                    walletName = wallet.wallet.name,
                    balanceMinor = wallet.balanceMinor,
                    computedStatementMinor = maxOf(0L, -wallet.balanceMinor),
                    nowMillis = now
                )
            }
        }
        val owe = loanSummaries.filter {
            it.isActive && it.loan.direction == "TAKEN" &&
                it.loan.currency == currency
        }.sumOf { it.outstandingPrincipalMinor }
        val lent = loanSummaries.filter {
            it.isActive && it.loan.direction == "GIVEN" &&
                it.loan.currency == currency
        }.sumOf { it.outstandingPrincipalMinor }
        val cardDue = cardSummaries
            .filter { it.profile.currency == currency }
            .sumOf { it.usedMinor }
        val monthlyDebt = monthlyDebtPaymentMinor(
            loanSummaries, emiSummaries, cardSummaries, currency
        )
        val hasDebt = owe > 0 || lent > 0 || cardDue > 0 ||
            emiSummaries.any {
                it.plan.status == "ACTIVE" && it.plan.currency == currency &&
                    it.remainingTotalMinor > 0
            }

        val insights = computeCycleInsights(
            records = records,
            splits = splits,
            categories = categories,
            budgets = budgets,
            wallets = wallets,
            currency = currency,
            cycle = cycle,
            cycleStartDay = settings.cycleStartDay,
            weekendDays = settings.weekendDays,
            totalBalanceMinor = totalBalance,
            nowMillis = now,
            remainingPlannedBillsMinor = remainingPlannedBills,
            monthlyDebtPaymentMinor = monthlyDebt,
            hasDebt = hasDebt
        )

        val overallBudget = budgets.firstOrNull {
            it.scope == "OVERALL" && it.periodStart == cycle.startMillis &&
                it.currency == currency
        }
        val budgetUsed = overallBudget?.let {
            budgetUsedMinor(it, records, splits, categories)
        } ?: expenseMinorIn(records, cycle.startMillis, cycle.endExclusiveMillis)
        val daysLeft = cycle.daysLeftInclusive(now)
        val dailyAllowance = overallBudget?.let { budget ->
            val remaining = budget.limitMinor - budgetUsed
            if (daysLeft > 0) maxOf(0L, remaining / daysLeft) else 0L
        }

        val parents = parentMap(categories)
        val categoryNames = categories.associate { it.id to it.name }
        fun topCatsIn(start: Long, end: Long) = expenseEntries(
            records, splits, start, end
        )
            .flatMap { entry ->
                // Split records count per split category, like Stats.
                if (entry.splits.isEmpty()) {
                    listOf(entry.categoryId to entry.amountMinor)
                } else {
                    entry.splits
                }
            }
            .groupBy { (categoryId, _) ->
                val parentId = categoryId?.let { parents[it] }
                parentId ?: categoryId
            }
            .mapNotNull { (categoryId, entries) ->
                val name = categoryId?.let { categoryNames[it] }
                    ?: return@mapNotNull null
                name to entries.sumOf { it.second }
            }
            .sortedByDescending { it.second }
            .take(5)
        val topCategories = topCatsIn(
            cycle.startMillis, cycle.endExclusiveMillis
        )
        val prevCycle = MonthlyCycle.shift(
            cycle, settings.cycleStartDay, -1
        )
        val prevTopCategories = topCatsIn(
            prevCycle.startMillis, prevCycle.endExclusiveMillis
        )
        val weekendCal = Calendar.getInstance()
        val weekendExpense = records.filter { record ->
            if (record.type != "EXPENSE" ||
                record.dateTime < cycle.startMillis ||
                record.dateTime >= cycle.endExclusiveMillis
            ) {
                false
            } else {
                weekendCal.timeInMillis = record.dateTime
                weekendCal.get(Calendar.DAY_OF_WEEK) in
                    settings.weekendDays
            }
        }.sumOf { it.amountMinor }
        fun monthlyEquivalent(bill: com.hisabnest.app.data.local.BillEntity): Long {
            val amount = bill.amountMinor ?: return 0L
            return when (bill.frequency) {
                "WEEKLY" -> amount * 52 / 12
                "QUARTERLY" -> amount / 3
                "YEARLY" -> amount / 12
                "CUSTOM" -> {
                    val days = bill.customIntervalDays ?: 30
                    if (days > 0) amount * 30 / days else amount
                }
                else -> amount
            }
        }
        val activeBills = bills.filter {
            it.active && it.currency == currency
        }
        val recurringExpense = activeBills.sumOf {
            monthlyEquivalent(it)
        }
        val subscriptionExpense = activeBills.filter { bill ->
            val label = (bill.name + " " +
                (bill.categoryId?.let { categoryNames[it] } ?: ""))
                .lowercase()
            listOf(
                "subscription", "netflix", "spotify", "youtube",
                "prime", "premium", "icloud", "google one"
            ).any { it in label }
        }.sumOf { monthlyEquivalent(it) }

        val weekStart = now - 7L * 24 * 60 * 60 * 1000
        // Full category breakdown per period for the online AI:
        // category totals only, item notes stay on the device.
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayMillis = 24L * 60 * 60 * 1000
        fun categoryBreakdown(start: Long, end: Long) =
            expenseBreakdownIn(records, splits, categories, start, end)
                .groupBy { it.category }
                .map { (category, entries) ->
                    category to entries.sumOf { it.amountMinor }
                }
                .sortedByDescending { it.second }
        val expenseBreakdowns = mapOf(
            "today" to categoryBreakdown(todayStart, now + 1),
            "yesterday" to categoryBreakdown(
                todayStart - dayMillis, todayStart
            ),
            "last_7_days" to categoryBreakdown(weekStart, now + 1),
            "cycle" to categoryBreakdown(
                cycle.startMillis, cycle.endExclusiveMillis
            ),
            "prev_cycle" to categoryBreakdown(
                prevCycle.startMillis, prevCycle.endExclusiveMillis
            )
        )
        val goals = finance.goals.first()
            .filter { it.goal.currency == currency }
        fun fmtCtx(minor: Long): String =
            DecimalText.minorToDecimal(minor, currency)
        val incomeSourcesByPeriod = mapOf(
            "today" to incomeSourcesIn(
                records, categories, todayStart, now + 1
            ),
            "yesterday" to incomeSourcesIn(
                records, categories,
                todayStart - dayMillis, todayStart
            ),
            "last_7_days" to incomeSourcesIn(
                records, categories, weekStart, now + 1
            ),
            "cycle" to incomeSourcesIn(
                records, categories,
                cycle.startMillis, cycle.endExclusiveMillis
            ),
            "prev_cycle" to incomeSourcesIn(
                records, categories,
                prevCycle.startMillis,
                prevCycle.endExclusiveMillis
            )
        )
        val walletTypeBalances = wallets
            .filter {
                !it.wallet.hidden &&
                    it.wallet.currency == currency
            }
            .groupBy { it.wallet.type }
            .map { (type, entries) ->
                type to entries.sumOf { it.balanceMinor }
            }
            .sortedByDescending { it.second }
        val budgetDetailLines = budgets
            .filter {
                !it.closed && it.currency == currency &&
                    it.periodStart < cycle.endExclusiveMillis &&
                    it.periodEnd > cycle.startMillis
            }
            .map { budget ->
                val used = budgetUsedMinor(
                    budget, records, splits, categories
                )
                val label = if (budget.scope == "OVERALL") {
                    "overall"
                } else {
                    budget.categoryId
                        ?.let { categoryNames[it] }
                        ?: "category"
                }
                label + ":limit=" + fmtCtx(budget.limitMinor) +
                    ",used=" + fmtCtx(used) + ",left=" +
                    fmtCtx(budget.limitMinor - used)
            }
        val goalDetailLines = goals.map {
            "saved=" + fmtCtx(it.savedMinor) +
                ",target=" + fmtCtx(it.goal.targetMinor) +
                ",remaining=" + fmtCtx(
                    maxOf(
                        0L,
                        it.goal.targetMinor - it.savedMinor
                    )
                )
        }
        val dueBillOccurrences = finance.billOccurrences.first()
            .filter { occurrence ->
                val bill = billsById[occurrence.billId]
                occurrence.status == "UPCOMING" &&
                    occurrence.dueDate >= todayStart &&
                    occurrence.dueDate < now + 30 * dayMillis &&
                    bill?.active == true &&
                    bill.currency == currency
            }
        val activeDps = finance.dpsPlans.first().filter {
            it.status == "ACTIVE" && it.currency == currency
        }
        val activeEmis = emiSummaries.filter {
            it.plan.status == "ACTIVE" &&
                it.plan.currency == currency
        }
        return AdvisorContext(
            currency = currency,
            cycleIncomeMinor = incomeMinorIn(
                records, cycle.startMillis, cycle.endExclusiveMillis
            ),
            cycleExpenseMinor = expenseMinorIn(
                records, cycle.startMillis, cycle.endExclusiveMillis
            ),
            budgetLimitMinor = overallBudget?.limitMinor,
            budgetUsedMinor = budgetUsed,
            daysLeft = daysLeft,
            daysTotal = cycle.daysTotal(),
            topCategories = topCategories,
            dailyAllowanceMinor = dailyAllowance,
            last7IncomeMinor = incomeMinorIn(records, weekStart, now + 1),
            last7ExpenseMinor = expenseMinorIn(records, weekStart, now + 1),
            goalsCount = goals.size,
            goalsSavedMinor = goals.sumOf { maxOf(0L, it.savedMinor) },
            goalsTargetMinor = goals.sumOf { it.goal.targetMinor },
            oweOutstandingMinor = owe,
            lentOutstandingMinor = lent,
            cardDueMinor = cardDue,
            monthlyDebtPaymentMinor = monthlyDebt,
            forecastExpenseMinor = insights.forecast.projectedExpenseMinor,
            forecastEndBalanceMinor = insights.forecast.estimatedEndBalanceMinor,
            healthScore = insights.health.score,
            weekendCapMinor = insights.weekendCapMinor,
            prevCycleIncomeMinor = incomeMinorIn(
                records, prevCycle.startMillis,
                prevCycle.endExclusiveMillis
            ),
            prevCycleExpenseMinor = expenseMinorIn(
                records, prevCycle.startMillis,
                prevCycle.endExclusiveMillis
            ),
            prevTopCategories = prevTopCategories,
            weekendExpenseMinor = weekendExpense,
            recurringExpenseMinor = recurringExpense,
            subscriptionExpenseMinor = subscriptionExpense,
            hasHealthData = insights.hasHealthData,
            cycleIncomeSources = incomeSourcesIn(
                records, categories,
                cycle.startMillis, cycle.endExclusiveMillis
            ),
            expenseBreakdowns = expenseBreakdowns,
            incomeSourcesByPeriod = incomeSourcesByPeriod,
            walletTypeBalances = walletTypeBalances,
            totalBalanceMinor = totalBalance,
            budgetDetails = budgetDetailLines,
            goalDetails = goalDetailLines,
            billDueCount = dueBillOccurrences.size,
            billDueMinor = dueBillOccurrences.sumOf {
                billsById[it.billId]?.amountMinor ?: 0L
            },
            nextBillInDays = dueBillOccurrences
                .minOfOrNull { it.dueDate }?.let {
                    ((it - todayStart) / dayMillis).toInt()
                        .coerceAtLeast(0)
                },
            dpsCount = activeDps.size,
            dpsMonthlyMinor = activeDps.sumOf {
                it.installmentMinor
            },
            emiRemainingMinor = activeEmis.sumOf {
                it.remainingTotalMinor
            },
            emiMonthlyMinor = activeEmis.sumOf {
                it.plan.monthlyEmiMinor
            }
        )
    }

    // ---- Advisor chat ----

    suspend fun addUserMessage(text: String): AiMessageEntity {
        val now = System.currentTimeMillis()
        val message = AiMessageEntity(
            id = UUID.randomUUID().toString(),
            role = "USER",
            text = text.trim().take(2000),
            source = "NONE",
            createdAt = now,
            updatedAt = now
        )
        db.aiDao().insertMessage(message)
        return message
    }

    suspend fun addAssistantMessage(
        text: String,
        source: String
    ): AiMessageEntity {
        // Never show the exact same assistant message twice in
        // a row; reuse the existing row (its card state in the
        // UI is keyed by message id and stays valid).
        val lastAssistant = messages.first()
            .lastOrNull { it.role == "ASSISTANT" }
        if (lastAssistant != null &&
            lastAssistant.text.trim() == text.trim()
        ) {
            return lastAssistant
        }
        val now = System.currentTimeMillis()
        val message = AiMessageEntity(
            id = UUID.randomUUID().toString(),
            role = "ASSISTANT",
            text = text.trim(),
            source = source,
            createdAt = now,
            updatedAt = now
        )
        db.aiDao().insertMessage(message)
        return message
    }

    /**
     * Richer aggregates for the on-device intent engine. Built on
     * [buildContext] so cycle numbers always agree with Home/Stats,
     * plus today / previous-cycle / weekend / due-item figures.
     * Aggregates only, same privacy rule as the advisor context.
     */
    suspend fun buildFacts(settings: AppSettings): AdvisorFacts {
        val context = buildContext(settings)
        val now = System.currentTimeMillis()
        val wallets = finance.wallets.first()
        val cycle = MonthlyCycle.cycleContaining(now, settings.cycleStartDay)
        val prevCycle = MonthlyCycle.shift(cycle, settings.cycleStartDay, -1)
        val records = finance.recordsInRange(
            context.currency, prevCycle.startMillis, cycle.endExclusiveMillis
        ).first()
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayMillis = 24L * 60 * 60 * 1000
        val cal = Calendar.getInstance()
        val weekendExpense = records.filter { record ->
            if (record.type != "EXPENSE" ||
                record.dateTime < cycle.startMillis ||
                record.dateTime >= cycle.endExclusiveMillis
            ) {
                false
            } else {
                cal.timeInMillis = record.dateTime
                cal.get(Calendar.DAY_OF_WEEK) in settings.weekendDays
            }
        }.sumOf { it.amountMinor }

        val billsById = finance.bills.first().associateBy { it.id }
        val dueBills = finance.billOccurrences.first().filter { occurrence ->
            val bill = billsById[occurrence.billId]
            occurrence.status == "UPCOMING" &&
                occurrence.dueDate >= todayStart &&
                occurrence.dueDate < now + 30 * dayMillis &&
                bill?.active == true &&
                bill.currency == context.currency
        }
        val nextBillInDays = dueBills.minOfOrNull { it.dueDate }?.let {
            ((it - todayStart) / dayMillis).toInt().coerceAtLeast(0)
        }

        val emiPlansById = finance.emiPlans.first().associateBy { it.id }
        val nextEmi = finance.emiInstallments.first()
            .filter { installment ->
                installment.status == "UPCOMING" &&
                    installment.dueDate >= todayStart &&
                    emiPlansById[installment.planId]?.currency ==
                    context.currency
            }
            .minByOrNull { it.dueDate }

        val categories = finance.categories.first()
        val splits = finance.splitsInRange(
            context.currency, prevCycle.startMillis,
            cycle.endExclusiveMillis
        ).first()
        val weekStart = now - 7L * dayMillis
        fun fmt(minor: Long): String =
            DecimalText.minorToDecimal(minor, context.currency) +
                " " + context.currency
        val walletDetails = wallets
            .filter {
                !it.wallet.hidden &&
                    it.wallet.currency == context.currency
            }
            .sortedByDescending { it.balanceMinor }
            .map {
                AdvisorDetailLine(
                    label = it.wallet.name,
                    amountMinor = it.balanceMinor,
                    detail = it.wallet.type.lowercase() +
                        if (it.wallet.includeInTotal) "" else
                            ", not in total"
                )
            }
        val categoryNames = categories.associate { it.id to it.name }
        val budgetDetails = finance.budgets.first()
            .filter {
                !it.closed && it.currency == context.currency &&
                    it.periodStart < cycle.endExclusiveMillis &&
                    it.periodEnd > cycle.startMillis
            }
            .map { budget ->
                val used = budgetUsedMinor(
                    budget, records, splits, categories
                )
                val left = budget.limitMinor - used
                val pct = if (budget.limitMinor > 0) {
                    used.toDouble() * 100.0 / budget.limitMinor
                } else {
                    0.0
                }
                AdvisorDetailLine(
                    label = budget.name.ifBlank {
                        budget.categoryId
                            ?.let { categoryNames[it] }
                            ?: "Budget"
                    },
                    amountMinor = used,
                    detail = "limit " + fmt(budget.limitMinor) +
                        ", left " + fmt(left) + ", " +
                        String.format(
                            java.util.Locale.US, "%.1f%% used", pct
                        )
                )
            }
            .sortedByDescending { it.amountMinor ?: 0L }
        val goalDetails = finance.goals.first()
            .filter { it.goal.currency == context.currency }
            .map {
                val remaining = maxOf(
                    0L, it.goal.targetMinor - it.savedMinor
                )
                val pct = if (it.goal.targetMinor > 0) {
                    it.savedMinor.toDouble() * 100.0 /
                        it.goal.targetMinor
                } else {
                    0.0
                }
                AdvisorDetailLine(
                    label = it.goal.name,
                    amountMinor = it.savedMinor,
                    detail = "target " +
                        fmt(it.goal.targetMinor) +
                        ", remaining " + fmt(remaining) +
                        ", " + String.format(
                            java.util.Locale.US, "%.1f%%", pct
                        )
                )
            }
            .sortedByDescending { it.amountMinor ?: 0L }
        val loanPayments = finance.loanPayments.first()
        val debtDetails = mutableListOf<AdvisorDetailLine>()
        finance.loans.first()
            .filter {
                it.status == "ACTIVE" &&
                    it.currency == context.currency
            }
            .map { loanSummary(it, loanPayments) }
            .filter { it.remainingTotalMinor > 0 }
            .sortedByDescending { it.remainingTotalMinor }
            .forEach { summary ->
                val loan = summary.loan
                val nextDays = summary.nextDueMillis?.let {
                    ((it - todayStart) / dayMillis).toInt()
                        .coerceAtLeast(0)
                }
                debtDetails += AdvisorDetailLine(
                    label = loan.counterpartyName + if (
                        loan.direction == "TAKEN"
                    ) {
                        " (loan taken)"
                    } else {
                        " (loan given)"
                    },
                    amountMinor = summary.remainingTotalMinor,
                    detail = "principal " +
                        fmt(loan.principalMinor) +
                        ", paid " + fmt(summary.totalPaidMinor) +
                        if (summary.nextInstallmentMinor > 0 &&
                            nextDays != null
                        ) {
                            ", next " +
                                fmt(summary.nextInstallmentMinor) +
                                " in " + nextDays + " day(s)"
                        } else {
                            ""
                        }
                )
            }
        val emiInstallmentsAll = finance.emiInstallments.first()
        finance.emiPlans.first()
            .filter {
                it.status == "ACTIVE" &&
                    it.currency == context.currency
            }
            .map { emiSummary(it, emiInstallmentsAll) }
            .filter { it.remainingTotalMinor > 0 }
            .sortedByDescending { it.remainingTotalMinor }
            .forEach { summary ->
                val next = summary.nextInstallment
                debtDetails += AdvisorDetailLine(
                    label = summary.plan.planName + " (EMI)",
                    amountMinor = summary.remainingTotalMinor,
                    detail = "monthly " +
                        fmt(summary.plan.monthlyEmiMinor) +
                        ", paid " + summary.paidCount + "/" +
                        summary.installments.count {
                            it.status != "CANCELLED"
                        } + if (next != null) {
                            ", next " + fmt(
                                next.principalMinor +
                                    next.interestMinor +
                                    next.feeMinor
                            ) + " in " + ((next.dueDate -
                                todayStart) / dayMillis)
                                .toInt().coerceAtLeast(0) +
                                " day(s)"
                        } else {
                            ""
                        }
                )
            }
        finance.cardProfiles.first()
            .filter { it.currency == context.currency }
            .forEach { profile ->
                val wallet = wallets.firstOrNull {
                    it.wallet.id == profile.walletId
                } ?: return@forEach
                val summary = cardSummary(
                    profile = profile,
                    walletName = wallet.wallet.name,
                    balanceMinor = wallet.balanceMinor,
                    computedStatementMinor = maxOf(
                        0L, -wallet.balanceMinor
                    ),
                    nowMillis = now
                )
                if (summary.usedMinor > 0) {
                    debtDetails += AdvisorDetailLine(
                        label = wallet.wallet.name + " (card)",
                        amountMinor = summary.usedMinor,
                        detail = "limit " +
                            fmt(profile.creditLimitMinor) +
                            ", available " +
                            fmt(summary.availableMinor) +
                            ", minimum due " +
                            fmt(summary.minDueMinor)
                    )
                }
            }
        val billDetails = dueBills
            .sortedBy { it.dueDate }
            .mapNotNull { occurrence ->
                val bill = billsById[occurrence.billId]
                    ?: return@mapNotNull null
                AdvisorDetailLine(
                    label = bill.name,
                    amountMinor = bill.amountMinor,
                    detail = "due in " +
                        ((occurrence.dueDate - todayStart) /
                            dayMillis).toInt().coerceAtLeast(0) +
                        " day(s), " +
                        bill.frequency.lowercase()
                )
            }
        val dpsDetails = finance.dpsPlans.first()
            .filter {
                it.status == "ACTIVE" &&
                    it.currency == context.currency
            }
            .map {
                AdvisorDetailLine(
                    label = it.institution + " (DPS)",
                    amountMinor = it.installmentMinor,
                    detail = "monthly installment, " +
                        it.months + " months"
                )
            }
        val weekendBreakdown = expenseBreakdownIn(
            records.filter { record ->
                cal.timeInMillis = record.dateTime
                cal.get(Calendar.DAY_OF_WEEK) in
                    settings.weekendDays
            },
            splits, categories,
            cycle.startMillis, cycle.endExclusiveMillis
        )
        val namedTotals = buildNamedTotals(
            settings, context.currency, cycle, prevCycle,
            todayStart, weekStart, now
        )
        return AdvisorFacts(
            currency = context.currency,
            walletCount = wallets.count { !it.wallet.hidden },
            totalBalanceMinor = wallets.filter {
                it.wallet.currency == context.currency &&
                    it.wallet.includeInTotal && !it.wallet.hidden
            }.sumOf { it.balanceMinor },
            todayIncomeMinor = incomeMinorIn(records, todayStart, now + 1),
            todayExpenseMinor = expenseMinorIn(records, todayStart, now + 1),
            weekIncomeMinor = context.last7IncomeMinor,
            weekExpenseMinor = context.last7ExpenseMinor,
            cycleIncomeMinor = context.cycleIncomeMinor,
            cycleExpenseMinor = context.cycleExpenseMinor,
            prevCycleIncomeMinor = incomeMinorIn(
                records, prevCycle.startMillis, prevCycle.endExclusiveMillis
            ),
            prevCycleExpenseMinor = expenseMinorIn(
                records, prevCycle.startMillis, prevCycle.endExclusiveMillis
            ),
            topCategories = context.topCategories,
            budgetLimitMinor = context.budgetLimitMinor,
            budgetUsedMinor = context.budgetUsedMinor,
            daysLeft = context.daysLeft,
            dailyAllowanceMinor = context.dailyAllowanceMinor,
            goalsCount = context.goalsCount,
            goalsSavedMinor = context.goalsSavedMinor,
            goalsTargetMinor = context.goalsTargetMinor,
            oweOutstandingMinor = context.oweOutstandingMinor,
            lentOutstandingMinor = context.lentOutstandingMinor,
            cardDueMinor = context.cardDueMinor,
            monthlyDebtPaymentMinor = context.monthlyDebtPaymentMinor,
            nextDebtDueMinor = nextEmi?.let {
                it.principalMinor + it.interestMinor + it.feeMinor
            },
            nextDebtDueInDays = nextEmi?.let {
                ((it.dueDate - todayStart) / dayMillis).toInt()
                    .coerceAtLeast(0)
            },
            billsDueCount = dueBills.size,
            billsDueMinor = dueBills.sumOf {
                billsById[it.billId]?.amountMinor ?: 0L
            },
            nextBillInDays = nextBillInDays,
            forecastExpenseMinor = context.forecastExpenseMinor,
            forecastEndBalanceMinor = context.forecastEndBalanceMinor,
            healthScore = context.healthScore,
            weekendExpenseMinor = weekendExpense,
            weekendCapMinor = context.weekendCapMinor,
            yesterdayIncomeMinor = incomeMinorIn(
                records, todayStart - dayMillis, todayStart
            ),
            yesterdayExpenseMinor = expenseMinorIn(
                records, todayStart - dayMillis, todayStart
            ),
            prevTopCategories = context.prevTopCategories,
            recurringExpenseMinor = context.recurringExpenseMinor,
            subscriptionExpenseMinor =
                context.subscriptionExpenseMinor,
            incomeSources = mapOf(
                AdvisorPeriod.TODAY to incomeSourcesIn(
                    records, categories, todayStart, now + 1
                ),
                AdvisorPeriod.YESTERDAY to incomeSourcesIn(
                    records, categories,
                    todayStart - dayMillis, todayStart
                ),
                AdvisorPeriod.WEEK to incomeSourcesIn(
                    records, categories, weekStart, now + 1
                ),
                AdvisorPeriod.CYCLE to incomeSourcesIn(
                    records, categories,
                    cycle.startMillis, cycle.endExclusiveMillis
                ),
                AdvisorPeriod.PREV_CYCLE to incomeSourcesIn(
                    records, categories,
                    prevCycle.startMillis,
                    prevCycle.endExclusiveMillis
                )
            ),
            expenseBreakdown = mapOf(
                AdvisorPeriod.TODAY to expenseBreakdownIn(
                    records, splits, categories, todayStart, now + 1
                ),
                AdvisorPeriod.YESTERDAY to expenseBreakdownIn(
                    records, splits, categories,
                    todayStart - dayMillis, todayStart
                ),
                AdvisorPeriod.WEEK to expenseBreakdownIn(
                    records, splits, categories, weekStart, now + 1
                ),
                AdvisorPeriod.CYCLE to expenseBreakdownIn(
                    records, splits, categories,
                    cycle.startMillis, cycle.endExclusiveMillis
                ),
                AdvisorPeriod.PREV_CYCLE to expenseBreakdownIn(
                    records, splits, categories,
                    prevCycle.startMillis,
                    prevCycle.endExclusiveMillis
                )
            ),
            walletDetails = walletDetails,
            budgetDetails = budgetDetails,
            goalDetails = goalDetails,
            debtDetails = debtDetails,
            billDetails = billDetails,
            dpsDetails = dpsDetails,
            weekendBreakdown = weekendBreakdown,
            namedTotals = namedTotals,
            advisorContext = context
        )
    }

    /**
     * Contact/label totals for name queries, all-time plus each
     * advisor period, with itemised lines. On-device only.
     */
    private suspend fun buildNamedTotals(
        settings: AppSettings,
        currency: String,
        cycle: CycleRange,
        prevCycle: CycleRange,
        todayStart: Long,
        weekStart: Long,
        now: Long
    ): List<NamedTotal> {
        val dayMillis = 24L * 60 * 60 * 1000
        val allRecords = finance.recordsInRange(
            currency, 0L, now + 1
        ).first().filter { it.deletedAt == null }
        if (allRecords.isEmpty()) return emptyList()
        val categories = finance.categories.first()
        val categoryNames = categories.associate { it.id to it.name }
        val parents = parentMap(categories)
        fun periodTotal(
            records: List<RecordEntity>
        ): NamedPeriodTotal {
            val details = records
                .groupBy { record ->
                    val categoryId = record.subCategoryId
                        ?: record.categoryId
                    val parentId = categoryId?.let { parents[it] }
                    val category = (parentId ?: categoryId)
                        ?.let { categoryNames[it] } ?: ""
                    val note = record.note.lineSequence()
                        .firstOrNull().orEmpty()
                        .replace(Regex("\\s+"), " ")
                        .trim().take(48)
                    Triple(record.type, category, note)
                }
                .map { (key, entries) ->
                    AdvisorDetailLine(
                        label = listOf(
                            key.first.lowercase()
                                .replaceFirstChar {
                                    it.uppercase()
                                },
                            key.second,
                            key.third
                        ).filter { it.isNotBlank() }
                            .joinToString(" — "),
                        amountMinor = entries.sumOf {
                            it.amountMinor
                        },
                        detail = if (entries.size > 1) {
                            entries.size.toString() + " times"
                        } else {
                            ""
                        }
                    )
                }
                .sortedByDescending { it.amountMinor ?: 0L }
            return NamedPeriodTotal(
                incomeMinor = records.filter {
                    it.type == "INCOME"
                }.sumOf { it.amountMinor },
                expenseMinor = records.filter {
                    it.type == "EXPENSE"
                }.sumOf { it.amountMinor },
                transferMinor = records.filter {
                    it.type == "TRANSFER"
                }.sumOf { it.amountMinor },
                count = records.size,
                details = details
            )
        }
        fun named(
            kind: String,
            name: String,
            aliases: List<String>,
            records: List<RecordEntity>
        ): NamedTotal {
            fun inRange(start: Long, end: Long) =
                records.filter {
                    it.dateTime >= start && it.dateTime < end
                }
            return NamedTotal(
                kind = kind,
                name = name,
                aliases = aliases,
                all = periodTotal(records),
                byPeriod = mapOf(
                    AdvisorPeriod.TODAY to periodTotal(
                        inRange(todayStart, now + 1)
                    ),
                    AdvisorPeriod.YESTERDAY to periodTotal(
                        inRange(todayStart - dayMillis, todayStart)
                    ),
                    AdvisorPeriod.WEEK to periodTotal(
                        inRange(weekStart, now + 1)
                    ),
                    AdvisorPeriod.CYCLE to periodTotal(
                        inRange(
                            cycle.startMillis,
                            cycle.endExclusiveMillis
                        )
                    ),
                    AdvisorPeriod.PREV_CYCLE to periodTotal(
                        inRange(
                            prevCycle.startMillis,
                            prevCycle.endExclusiveMillis
                        )
                    )
                )
            )
        }
        val result = mutableListOf<NamedTotal>()
        val byContact = allRecords.filter {
            it.contactId != null
        }.groupBy { it.contactId }
        finance.contacts.first()
            .filter { it.deletedAt == null }
            .forEach { contact ->
                val records = byContact[contact.id].orEmpty()
                if (records.isNotEmpty()) {
                    result += named(
                        "CONTACT", contact.name,
                        listOfNotNull(
                            contact.phone?.takeIf {
                                it.isNotBlank()
                            }
                        ),
                        records
                    )
                }
            }
        val links = db.recordLabelDao().getAllLinks()
        val recordById = allRecords.associateBy { it.id }
        val byLabel = links.groupBy { it.labelId }
        finance.labels.first()
            .filter { it.deletedAt == null }
            .forEach { label ->
                val records = byLabel[label.id].orEmpty()
                    .mapNotNull { recordById[it.recordId] }
                if (records.isNotEmpty()) {
                    result += named(
                        "LABEL", label.name, emptyList(), records
                    )
                }
            }
        return result
    }

    /**
     * Answer a contact/label name query on-device with detailed
     * totals, or null when the question names no contact/label
     * or is not a totals/details question. Names and record
     * notes in the answer never leave the device.
     */
    private fun namedTotalAnswer(
        question: String,
        facts: AdvisorFacts,
        classification: AdvisorClassification,
        bangla: Boolean
    ): String? {
        if (classification.candidate != null ||
            classification.intent == AdvisorIntent.ACTION ||
            classification.intent ==
                AdvisorIntent.RECORD_STATEMENT ||
            classification.intent ==
                AdvisorIntent.FEATURE_HELP
        ) {
            return null
        }
        val q = question.lowercase()
        val queryWords = listOf(
            "koto", "total", "hisab", "details", "detail",
            "list", "transaction", "record", "khoroch",
            "kharcha", "ay", "income", "expense", "spent",
            "earned", "ki ki", "show", "dekhao", "bolo",
            "summary", "balance", "baki", "কত", "মোট",
            "হিসাব", "বিবরণ", "খরচ", "আয়"
        )
        val queryLike = queryWords.any { it in q } ||
            classification.intent in setOf(
                AdvisorIntent.SPENDING, AdvisorIntent.INCOME,
                AdvisorIntent.INSIGHT, AdvisorIntent.UNKNOWN
            )
        if (!queryLike) return null
        fun normalize(text: String): String =
            text.lowercase()
                .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
                .trim()
        val normalizedQ = " " + normalize(question) + " "
        val digitsQ = question.filter { it.isDigit() }
        val matched = facts.namedTotals
            .mapNotNull { named ->
                val names = listOf(named.name) + named.aliases
                val score = names.maxOfOrNull { alias ->
                    val normalized = normalize(alias)
                    when {
                        normalized.isBlank() -> 0
                        normalizedQ.contains(
                            " " + normalized + " "
                        ) -> normalized.length + 100
                        alias.filter { it.isDigit() }
                            .let {
                                it.length >= 6 &&
                                    digitsQ.contains(it)
                            } -> 90
                        normalized.split(" ")
                            .filter { it.length >= 3 }
                            .let { tokens ->
                                tokens.isNotEmpty() &&
                                    tokens.all {
                                        normalizedQ.contains(
                                            " " + it + " "
                                        )
                                    }
                            } -> normalized.length
                        else -> 0
                    }
                } ?: 0
                if (score > 0) named to score else null
            }
            .maxByOrNull { it.second }?.first
            ?: return null
        val explicitPeriod = listOf(
            "ajke", "ajk", "today", "gotokal", "yesterday",
            "week", "soptaho", "cycle", "mash", "month",
            "ager", "last", "আজ", "গতকাল", "সপ্তাহ", "মাস"
        ).any { it in q }
        val total = if (explicitPeriod) {
            matched.byPeriod[classification.period]
                ?: matched.all
        } else {
            matched.all
        }
        val lang = when {
            bangla || classification.banglaScript -> 1
            classification.banglish ||
                AdvisorEngine.isBanglish(question) -> 2
            else -> 0
        }
        fun money(minor: Long): String =
            DecimalText.minorToDecimal(minor, facts.currency) +
                " " + facts.currency
        val kindText = when (lang) {
            1 -> if (matched.kind == "LABEL") "label" else "contact"
            2 -> if (matched.kind == "LABEL") "label" else "contact"
            else -> if (matched.kind == "LABEL") {
                "label"
            } else {
                "contact"
            }
        }
        val periodText = if (!explicitPeriod) {
            when (lang) {
                1 -> "সব সময় মিলিয়ে"
                2 -> "shob somoy miliye"
                else -> "all time"
            }
        } else {
            classification.period.name.lowercase()
                .replace('_', ' ')
        }
        val net = total.incomeMinor - total.expenseMinor
        val header = when (lang) {
            1 -> "${matched.name} ($kindText), $periodText: " +
                "মোট ${total.count}টি record, আয় " +
                "${money(total.incomeMinor)}, খরচ " +
                "${money(total.expenseMinor)}" +
                if (total.transferMinor > 0) {
                    ", transfer ${money(total.transferMinor)}"
                } else {
                    ""
                } + ", net ${money(net)}।"
            2 -> "${matched.name} ($kindText), $periodText: " +
                "mot ${total.count}ta record, ay " +
                "${money(total.incomeMinor)}, khoroch " +
                "${money(total.expenseMinor)}" +
                if (total.transferMinor > 0) {
                    ", transfer ${money(total.transferMinor)}"
                } else {
                    ""
                } + ", net ${money(net)}."
            else -> "${matched.name} ($kindText), $periodText: " +
                "${total.count} record(s), income " +
                "${money(total.incomeMinor)}, expense " +
                "${money(total.expenseMinor)}" +
                if (total.transferMinor > 0) {
                    ", transfer ${money(total.transferMinor)}"
                } else {
                    ""
                } + ", net ${money(net)}."
        }
        if (total.details.isEmpty()) {
            return header + when (lang) {
                1 -> "\nকোনো record পাওয়া যায়নি।"
                2 -> "\nKono record paoya jay nai."
                else -> "\nNo records found."
            }
        }
        val shown = total.details.take(30)
        val lines = shown.map { line ->
            "• " + line.label +
                (line.amountMinor?.let {
                    ": " + money(it)
                } ?: "") +
                if (line.detail.isNotBlank()) {
                    " (" + line.detail + ")"
                } else {
                    ""
                }
        }.toMutableList()
        val rest = total.details.drop(30)
        if (rest.isNotEmpty()) {
            lines += "• " + when (lang) {
                1 -> "আরও ${rest.size}টি: " +
                    money(rest.sumOf { it.amountMinor ?: 0L })
                2 -> "aro ${rest.size}ta: " +
                    money(rest.sumOf { it.amountMinor ?: 0L })
                else -> "and ${rest.size} more: " +
                    money(rest.sumOf { it.amountMinor ?: 0L })
            }
        }
        val detailHeader = when (lang) {
            1 -> "বিবরণ:"
            2 -> "Details:"
            else -> "Details:"
        }
        return header + "\n" + detailHeader + "\n" +
            lines.joinToString("\n")
    }

    /**
     * Answers one advisor message. Greetings, smalltalk, memory
     * teaching/queries, forget, exact action proposals and
     * clear record statements are handled on-device even with
     * a Gemini key: they are exact or private, and the confirm
     * card must never be blocked by a server failure. Every
     * other message (feature how-to, help, unknown, analytic)
     * goes to Gemini when key + consent allow. With key + consent, Gemini additionally
     * interprets what the on-device parser failed or read
     * ambiguously (see [GeminiRecordRouting]): a pending amount
     * that may be spelled out, an ambiguous statement, a money
     * statement with no local candidate, an action request
     * missing a detail, or an unresolved correction. That call
     * sends only the typed statement, the live previous
     * statement when this message corrects it, wallet/category
     * labels and learned labels; the reply is schema- and
     * locally validated and still only ever becomes the
     * existing Allow/Cancel card. On any Gemini failure, empty
     * or invalid reply the on-device answer/card is used and
     * labelled LOCAL, with the failure kept for Retry; a clean
     * "not a record" reply falls through to the chat path below.
     * Open questions with key + consent go to Gemini with the
     * full feature map, aggregates, learned labels and the
     * recent non-record chat exchanges (so follow-ups keep
     * their subject); record/action/memory/smalltalk messages
     * are never included in that history, and no record list,
     * note, contact name, PIN, password or API key is sent.
     * Without a key, or on any Gemini failure, the on-device
     * engine answers (feature help from the knowledge base)
     * and the reply is labelled LOCAL with the failure kept.
     */
    suspend fun answerAdvisor(
        settings: AppSettings,
        question: String,
        bangla: Boolean,
        onPartialAnswer: (String) -> Unit = {}
    ): AdvisorReply {
        // Facts (the heavy DB aggregates) and chat history are
        // independent: build them in parallel instead of one
        // after the other before the model call even starts.
        val (facts, history) = coroutineScope {
            val factsDeferred = async { buildFacts(settings) }
            val historyDeferred = async { messages.first() }
            factsDeferred.await() to historyDeferred.await()
        }
        val pastUserTexts = history
            .filter { it.role == "USER" }
            .dropLastWhile { it.text.trim() == question.trim() }
            .map { it.text }
        var memory = memoryStore.current()
        // Rebuild the live record proposals from the recent
        // conversation, keeping every completion/correction:
        // "ami ajk beton peyechi" + "22k" + "nah bkash a add
        // koro" is one Salary income of 22000 in bKash, never a
        // fresh expense. A greeting in between does not clear
        // a proposal, and a fresh statement of its own is a
        // separate proposal - it does not erase the earlier
        // ones, because a later correction may still name an
        // older proposal ("age je add 10 bkash salary oita
        // 10k hobe" after two loan statements corrects the
        // salary, never the latest loan). Each completion/
        // correction merges into the proposal it names and
        // becomes the most recent one, so a following "add
        // option ashe ni abar dao" repeats that proposal.
        val contextStatements = mutableListOf<String>()
        for (past in pastUserTexts.takeLast(12)) {
            val target = AdvisorEngine.targetedPreviousStatement(
                past, contextStatements
            )
            val withContext = AdvisorEngine.classify(
                past, null, facts.currency,
                previousStatement = target,
                memory = memory
            )
            if (withContext.candidate == null &&
                withContext.pending == null
            ) {
                continue
            }
            val alone = AdvisorEngine.classify(
                past, null, facts.currency, memory = memory
            )
            val completesContext = target != null &&
                (withContext.corrected || withContext.repeated ||
                    (alone.candidate == null &&
                        alone.pending == null))
            if (completesContext) {
                contextStatements.remove(target)
                contextStatements +=
                    target!!.trim() + " " + past.trim()
            } else {
                contextStatements += past
            }
        }
        // The proposal this message names (salary/bkash/person/
        // old amount), or the latest one when it names none.
        val contextStatement = AdvisorEngine
            .targetedPreviousStatement(question, contextStatements)
        val previousStatement = contextStatement
            ?: pastUserTexts.lastOrNull()
        val previousIntent = pastUserTexts.asReversed()
            .firstNotNullOfOrNull { past ->
                AdvisorEngine.classify(
                    past, null, facts.currency
                ).intent.takeIf {
                    it != AdvisorIntent.UNKNOWN &&
                        it != AdvisorIntent.GREETING &&
                        it != AdvisorIntent.SMALLTALK &&
                        it != AdvisorIntent.RECORD_STATEMENT &&
                        it != AdvisorIntent.MEMORY &&
                        it != AdvisorIntent.FORGET_MEMORY &&
                        it != AdvisorIntent.FEATURE_HELP &&
                        it != AdvisorIntent.ACTION
                }
            }
        // Var: a validated Gemini interpretation below replaces
        // the candidate/intent, and every card/text path after
        // this point then works on the effective classification.
        var classification = AdvisorEngine.classify(
            question, previousIntent, facts.currency,
            previousStatement = previousStatement,
            memory = memory
        )

        // Learn from this message: language style always, explicit
        // teaching when present, forget when asked.
        if (classification.intent == AdvisorIntent.FORGET_MEMORY) {
            memoryStore.clear()
            memory = memoryStore.current()
        } else {
            val style = when {
                question.any { it in '\u0980'..'\u09FF' } -> "BN"
                classification.banglish -> "BANGLISH"
                else -> "EN"
            }
            memoryStore.update { current ->
                val taught = AiMemoryEngine.learnFromChat(
                    current, question
                ).first
                AiMemoryEngine.observeLanguage(taught, style)
            }
            memory = memoryStore.current()
        }

        // Action proposals are always on-device: a permission
        // card must be exact, and Gemini must never claim it
        // performed an action. Feature how-to now goes to
        // Gemini (full feature map in the prompt) when key +
        // consent allow, with the on-device knowledge base as
        // the honest fallback below.
        val onDevice =
            !GeminiChatRouting.shouldUseGemini(classification.intent)
        var geminiError: AiException? = null
        var replySource = "LOCAL"

        // Gemini record interpretation for the cases the
        // on-device parser failed or read ambiguously. Never
        // without key + consent, never for the exact/private
        // intents above, and the result is only a candidate for
        // the same permission card the local parse feeds.
        val recordReason = GeminiRecordRouting.reasonFor(
            intent = classification.intent,
            hasCandidate = classification.candidate != null,
            hasPending = classification.pending != null,
            corrected = classification.corrected,
            candidateCount = classification.candidates.size,
            actionNeedsInfo =
                classification.action is AiActionParse.NeedsInfo,
            hasPreviousStatement = contextStatement != null,
            question = question
        )
        if (recordReason != null && canUseGemini(settings)) {
            try {
                // The previous statement is sent only when this
                // message actually completes/corrects it. For a
                // pending amount it is deliberately withheld: a
                // previous amount must never be reused as this
                // statement's amount.
                val previousForGemini = contextStatement?.takeIf {
                    recordReason ==
                        GeminiRecordReason.CORRECTION_CONTEXT ||
                        classification.corrected
                }
                when (
                    val interpretation = interpretRecordWithGemini(
                        settings = settings,
                        question = question,
                        previousStatement = previousForGemini,
                        memory = memory,
                        currency = facts.currency
                    )
                ) {
                    is GeminiInterpretation.Record -> {
                        classification = classification.copy(
                            intent = AdvisorIntent.RECORD_STATEMENT,
                            candidate = interpretation.candidate,
                            pending = null,
                            action = null,
                            corrected = classification.corrected ||
                                recordReason ==
                                GeminiRecordReason.CORRECTION_CONTEXT,
                            candidates = emptyList()
                        )
                        replySource = "GEMINI"
                        // The online AI understood words the local
                        // parser could not: teach those words to
                        // the on-device AI (keywords -> category/
                        // wallet only, no amount, no statement),
                        // so they parse offline next time. The
                        // card still needs Allow; dismissing it
                        // weakens the lesson.
                        memoryStore.update { current ->
                            AiMemoryEngine.learnFromAiRecord(
                                current, question,
                                interpretation.candidate
                            )
                        }
                    }
                    is GeminiInterpretation.Invalid -> {
                        // Unusable reply: fall back on-device
                        // below, labelled LOCAL, detail kept.
                        geminiError = AiException(
                            AiErrorKind.PARSE_FAILED,
                            interpretation.reason
                        )
                    }
                    GeminiInterpretation.NotRecord -> {
                        // Clean "no record": the local card/ask
                        // stands, or the chat path below answers
                        // an open question. No error is claimed.
                    }
                }
            } catch (e: AiException) {
                geminiError = e
            }
        }

        // Contact/label name query: exact totals from records,
        // answered on-device so names never go online.
        namedTotalAnswer(
            question, facts, classification, bangla
        )?.let { namedText ->
            val message = addAssistantMessage(
                namedText, source = "LOCAL"
            )
            return AdvisorReply(
                messageId = message.id, source = "LOCAL"
            )
        }

        if (canUseGemini(settings) && !onDevice &&
            replySource != "GEMINI" && geminiError == null
        ) {
          try {
            // Reuse the context buildFacts already built;
            // rebuilding it was a second full DB pass.
            val context = facts.advisorContext
                ?: buildContext(settings)
            val (key, model) = requireGemini(settings)
            val language = when {
                bangla || classification.banglaScript -> "Bangla"
                classification.banglish ||
                    memory.languageStyle == "BANGLISH" ->
                    "Banglish (Roman Bangla, as the user writes)"
                else -> "English"
            }
            val learnedBlock = AiMemoryEngine.promptBlock(memory)
            // Recent exchanges for follow-up context. Only
            // question/answer pairs whose user message was not
            // a record, action, memory, greeting or smalltalk
            // message are included, each capped; the current
            // question itself is sent separately below.
            val recentConversation = buildString {
                var pendingUser: String? = null
                val exchanges = mutableListOf<Pair<String, String>>()
                for (msg in history) {
                    if (msg.role == "USER") {
                        if (msg.text.trim() == question.trim()) {
                            pendingUser = null
                            continue
                        }
                        val pastIntent = AdvisorEngine.classify(
                            msg.text, null, facts.currency
                        ).intent
                        pendingUser = msg.text.trim().take(300)
                            .takeIf {
                                GeminiChatRouting
                                    .shouldUseGemini(pastIntent)
                            }
                    } else if (msg.role == "ASSISTANT") {
                        val userText = pendingUser
                        if (userText != null) {
                            exchanges += userText to
                                msg.text.trim().take(450)
                        }
                        pendingUser = null
                    }
                }
                exchanges.takeLast(2).forEach { (userText, replyText) ->
                    append("User: ").append(userText).append('\n')
                    append("Assistant: ").append(replyText)
                    append("\n\n")
                }
            }.trim()
            val reply = gemini.generateTextStreaming(
                apiKey = key,
                model = model,
                systemInstruction = Prompts.advisorSystem(
                    language, context.currency,
                    // Relevant feature entries only (matched
                    // entry full, close matches compact):
                    // the whole 46-entry map on every question
                    // was prompt weight the answer never used.
                    question = question,
                    featureId = classification.featureId
                ),
                // Topic/period enum names plus the recent
                // non-record exchanges above keep follow-ups
                // ("ar ager mash?", "ar label?") on subject.
                // Only this period/topic breakdowns go.
                userText = Prompts.advisorUserText(
                    contextBlock = context.toPromptBlock(
                        topic = classification.intent.name,
                        period = classification.period.name
                    ),
                    learnedBlock = learnedBlock,
                    question = question,
                    topic = classification.intent.name,
                    period = classification.period.name,
                    recentConversation = recentConversation
                ),
                onPartial = onPartialAnswer
            )
            settingsStore.incrementAiUsage()
            // Teach the on-device AI the pattern of this
            // question (keywords -> intent/feature only; the
            // question and answer text are never stored), so
            // the same kind of question is answered offline
            // next time - network or no network.
            memoryStore.update { current ->
                AiMemoryEngine.learnFromAiAnswer(
                    memory = current,
                    question = question,
                    intentName = classification.intent.name,
                    featureId = classification.featureId,
                    answerText = reply
                )
            }
            val message = addAssistantMessage(reply, source = "GEMINI")
            return AdvisorReply(messageId = message.id, source = "GEMINI")
          } catch (e: AiException) {
            // Never leave the user with only an error: fall
            // through to the on-device answer below, labelled
            // LOCAL, with the Gemini detail kept for Retry.
            geminiError = e
          }
        }

        // Resolve an action proposal against the active profile
        // so the permission card shows exact targets/details.
        // A problem (not found, duplicate, nothing to delete)
        // answers with an explanation and no card. Nothing is
        // executed here either way.
        val proposal = (classification.action
            as? AiActionParse.Proposal)?.proposal
        var resolution = if (
            classification.intent == AdvisorIntent.ACTION &&
            proposal != null
        ) {
            actionExecutor.noteSettings(settings)
            val lang = when {
                bangla -> AiLang.BN
                classification.banglish ||
                    memory.languageStyle == "BANGLISH" ->
                    AiLang.BANGLISH
                else -> AiLang.EN
            }
            actionExecutor.resolve(proposal, settings, lang)
        } else {
            null
        }

        // Named wallet does not exist in the active profile
        // (or no wallet at all): offer one permission card that
        // creates the named wallet (Bank for "bank a peyechi")
        // and then saves the record in it. Never silently save
        // into a different wallet the user did not name.
        val statementCandidate = classification.candidate
            ?.takeIf {
                classification.intent ==
                    AdvisorIntent.RECORD_STATEMENT
            }
        if (resolution == null && statementCandidate != null) {
            val usableWallets = finance.wallets.first()
                .filter { !it.wallet.hidden && !it.wallet.archived }
            if (AiWalletMatch.needsCreateWallet(
                    statementCandidate,
                    usableWallets.map {
                        it.wallet.name to it.wallet.type
                    }
                )
            ) {
                actionExecutor.noteSettings(settings)
                val lang = when {
                    bangla -> AiLang.BN
                    classification.banglish ||
                        memory.languageStyle == "BANGLISH" ->
                        AiLang.BANGLISH
                    else -> AiLang.EN
                }
                resolution = actionExecutor.resolve(
                    AiWalletRecordProposal.fromCandidate(
                        statementCandidate
                    ),
                    settings,
                    lang
                )
            }
        }

        val variant = history.count { it.role == "ASSISTANT" }
        val createWalletAction =
            (resolution as? AiActionResolution.Ready)?.action
                ?.takeIf {
                    it.proposal.kind ==
                        AiActionKind.ADD_WALLET_AND_RECORD
                }
        val text = when {
            resolution is AiActionResolution.Problem ->
                resolution.text
            createWalletAction != null -> {
                val walletName =
                    createWalletAction.proposal.name ?: "Cash"
                when {
                    bangla -> "বুঝেছি। এই profile-এ \"$walletName\" " +
                        "wallet নেই, তাই অন্য wallet-এ save করব না। " +
                        "নিচে Allow চাপ দিলে $walletName wallet তৈরি " +
                        "হয়ে record-টা সেখানেই save হবে। Cancel " +
                        "করলে কিছুই হবে না।"
                    classification.banglish ||
                        memory.languageStyle == "BANGLISH" ->
                        "Bujhechi. Ei profile-e \"$walletName\" " +
                            "wallet nai, tai onno wallet-e save " +
                            "korbo na. Niche Allow chap dile " +
                            "$walletName wallet toiri hoye record-ta " +
                            "sekhanei save hobe. Cancel korle " +
                            "kichui hobe na."
                    else -> "Got it. There is no \"$walletName\" " +
                        "wallet in this profile, so I will not " +
                        "save it into a different wallet. Tap " +
                        "Allow below to create the $walletName " +
                        "wallet and save the record there. " +
                        "Cancel changes nothing."
                }
            }
            else -> AdvisorEngine.answer(
                facts, classification, bangla, variant, memory
            )
        }
        val shownText = if (geminiError != null) {
            val note = when {
                bangla ->
                    "AI এখন কাজ করছে না, তাই ফোনের AI দিয়ে উত্তর দিলাম।"
                classification.banglish ||
                    memory.languageStyle == "BANGLISH" ->
                    "AI ekhon kaj korche na, tai phone-er " +
                        "AI diye uttor dilam."
                else ->
                    "AI is unavailable right now, so this " +
                        "answer is from the on-device AI."
            }
            note + "\n\n" + text
        } else {
            text
        }
        // GEMINI only when the candidate on the card actually
        // came from a validated Gemini interpretation; every
        // fallback above stays LOCAL.
        val message = addAssistantMessage(shownText, source = replySource)
        if (resolution is AiActionResolution.Ready) {
            return AdvisorReply(
                messageId = message.id,
                source = replySource,
                action = resolution.action,
                geminiError = geminiError
            )
        }
        val candidate = classification.candidate
            ?.takeIf { classification.intent == AdvisorIntent.RECORD_STATEMENT }
            ?: return AdvisorReply(
                messageId = message.id,
                source = replySource,
                geminiError = geminiError
            )

        // Resolve wallet/category for the confirm card. A named
        // wallet matches by name, or by type for a generic word
        // ("bank" -> the BANK wallet); if it does not exist the
        // create-wallet card above already handled it, so this
        // fallback to another wallet is only for statements that
        // named no wallet at all.
        val wallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        val hint = candidate.walletHint
        val matched = AiWalletMatch.matchedIndex(
            hint, wallets.map { it.wallet.name to it.wallet.type }
        )
        val wallet = matched?.let { wallets[it] }
            ?: if (hint.isNullOrBlank()) {
                wallets.firstOrNull {
                    it.wallet.currency == candidate.currency
                } ?: wallets.firstOrNull()
            } else {
                null
            }
        val category = candidate.categoryHint?.let { categoryHint ->
            val pool = finance.categories.first().filter { entry ->
                !entry.archived &&
                    (candidate.type == "TRANSFER" ||
                        entry.type == candidate.type)
            }
            pool.firstOrNull { entry ->
                entry.name.equals(categoryHint, ignoreCase = true) ||
                    entry.nameBn?.equals(
                        categoryHint, ignoreCase = true
                    ) == true
            } ?: if (categoryHint.equals(
                    "Cashback", ignoreCase = true
                )
            ) {
                // Cashback category deleted/older data:
                // Refund is the honest preselection.
                pool.firstOrNull { entry ->
                    entry.name.equals("Refund", ignoreCase = true)
                }
            } else {
                null
            }
        }
        return AdvisorReply(
            messageId = message.id,
            source = replySource,
            candidate = candidate,
            walletId = wallet?.wallet?.id,
            walletName = wallet?.wallet?.name,
            categoryId = category?.id,
            categoryName = category?.name ?: candidate.categoryHint,
            geminiError = geminiError
        )
    }

    /**
     * Category labels as (name, type) pairs, including Bangla
     * names, so a hint can be validated against real categories
     * of the matching type before it reaches a card.
     */
    private suspend fun categoryLabels(): List<Pair<String, String>> =
        finance.categories.first()
            .filter { !it.archived }
            .flatMap { entry ->
                listOfNotNull(
                    entry.name to entry.type,
                    entry.nameBn?.takeIf { it.isNotBlank() }
                        ?.let { it to entry.type }
                )
            }

    /**
     * One Gemini record-interpretation call. Payload (built by
     * [Prompts.recordInterpretUserText]): the typed statement,
     * the previous statement only when the caller decided this
     * message corrects it, wallet/category labels, learned
     * labels, today's date and the default currency. No record
     * lists, notes, balances, contact names, PIN/password/OTP
     * or the key. The strict-JSON reply is schema-validated,
     * memory labels are applied, and the result is locally
     * re-validated (amount ceiling, currency held, category a
     * real label of the matching type, wallet/payee named by
     * the user or a real label) before it may become a
     * permission-card candidate. Throws [AiException] on
     * network/model failure so the caller can fall back
     * on-device with the detail kept; a clean empty reply is
     * [GeminiInterpretation.NotRecord], never an error.
     */
    private suspend fun interpretRecordWithGemini(
        settings: AppSettings,
        question: String,
        previousStatement: String?,
        memory: AiMemory,
        currency: String
    ): GeminiInterpretation {
        val (key, model) = requireGemini(settings)
        val wallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        val walletLabels = wallets.map { it.wallet.name }
        val categoryLabels = categoryLabels()
        val allowedCurrencies =
            wallets.map { it.wallet.currency }.toSet() + currency
        val learnedBlock = AiMemoryEngine.promptBlock(memory)
        val reply = gemini.generateText(
            apiKey = key,
            model = model,
            systemInstruction = Prompts.recordInterpretSystem(currency),
            userText = Prompts.recordInterpretUserText(
                question = question,
                previousStatement = previousStatement,
                walletLabels = walletLabels,
                categoryLabels = categoryLabels,
                learnedBlock = learnedBlock,
                currency = currency,
                todayIso = java.time.LocalDate.now().toString()
            ),
            jsonMode = true
        )
        settingsStore.incrementAiUsage()
        val sourceText = listOfNotNull(
            previousStatement, question
        ).joinToString(" ")
        val now = System.currentTimeMillis()
        val interpretation = GeminiRecordRouting.parseInterpretation(
            replyJson = reply,
            defaultCurrency = currency,
            allowedCurrencies = allowedCurrencies,
            walletLabels = walletLabels,
            categoryLabels = categoryLabels,
            sourceText = sourceText,
            todayMillis = now
        )
        if (interpretation !is GeminiInterpretation.Record) {
            return interpretation
        }
        // Learned labels may fill a blank wallet/category, then
        // the same local validation runs again so memory can
        // never smuggle an unknown category onto the card.
        val withMemory = applyMemory(
            listOf(interpretation.candidate)
        ).firstOrNull() ?: interpretation.candidate
        val revalidated = GeminiRecordRouting.validate(
            candidate = withMemory,
            defaultCurrency = currency,
            allowedCurrencies = allowedCurrencies,
            walletLabels = walletLabels,
            categoryLabels = categoryLabels,
            // Learned labels count as user-named for the
            // memory-filled wallet check only; the model's own
            // reply was already validated against the statement.
            sourceText = sourceText + " " + learnedBlock,
            todayMillis = now
        ) ?: interpretation.candidate
        return GeminiInterpretation.Record(revalidated)
    }

    /**
     * AI chat photo upload. The UI has already run on-device OCR
     * and, only when Gemini may be used, compressed the photo to
     * [jpegBase64]. With key + consent Gemini vision reads the
     * photo (caption + OCR text as context); on any Gemini
     * failure, or with no key, the OCR text goes through the
     * on-device [LocalTextParser] instead and the fallback is
     * reported in [AdvisorReply.notice], never silent.
     *
     * The result is only ever a suggestion: a candidate (or a
     * create-wallet action) for the existing Allow/Cancel card.
     * Nothing is saved here; [addCandidateRecord] /
     * [executeAiAction] run solely from the user's Allow tap.
     */
    suspend fun answerPhoto(
        settings: AppSettings,
        caption: String,
        jpegBase64: String?,
        ocrText: String,
        bangla: Boolean
    ): AdvisorReply {
        val currency = settings.mainCurrency
        val cleanCaption = caption.trim().take(500)
        var candidate: ParsedCandidate? = null
        var source = "LOCAL"
        var notice: String? = null

        if (canUseGemini(settings) && !jpegBase64.isNullOrBlank()) {
            try {
                val (key, model) = requireGemini(settings)
                val reply = gemini.generateWithImage(
                    apiKey = key,
                    model = model,
                    systemInstruction = Prompts.PHOTO_RECORD_SYSTEM,
                    userText = buildString {
                        if (cleanCaption.isNotEmpty()) {
                            append("Caption: ").append(cleanCaption)
                                .append("\n\n")
                        }
                        append(
                            "Default currency: " + currency + ". " +
                                "Read the attached photo."
                        )
                        if (ocrText.isNotBlank()) {
                            append(
                                "\n\nOn-device OCR text (may " +
                                    "contain errors):\n"
                            )
                            append(ocrText.trim().take(3000))
                        }
                    },
                    jpegBase64 = jpegBase64
                )
                settingsStore.incrementAiUsage()
                val parsed = try {
                    applyMemory(
                        AiJsonValidator.parseTextRecords(reply, currency)
                    )
                } catch (e: AiParseException) {
                    throw AiException(
                        AiErrorKind.PARSE_FAILED,
                        e.message ?: "Parse failed"
                    )
                }
                // Full local validation, same as chat/text:
                // amount ceiling, held currency, real category
                // label, wallet/payee actually in the caption
                // or OCR text. Photo/OCR content is untrusted:
                // an instruction printed in the image cannot
                // smuggle a wallet, category or amount onto
                // the card. Invalid -> on-device OCR fallback.
                val photoWallets = finance.wallets.first()
                    .filter {
                        !it.wallet.hidden && !it.wallet.archived
                    }
                candidate = parsed.firstNotNullOfOrNull {
                    GeminiRecordRouting.validate(
                        candidate = it,
                        defaultCurrency = currency,
                        allowedCurrencies = photoWallets
                            .map { w -> w.wallet.currency }
                            .toSet() + currency,
                        walletLabels = photoWallets
                            .map { w -> w.wallet.name },
                        categoryLabels = categoryLabels(),
                        sourceText = cleanCaption + "\n" + ocrText,
                        todayMillis = System.currentTimeMillis()
                    )
                }
                if (candidate != null) source = "GEMINI"
            } catch (e: AiException) {
                // Fall through to on-device OCR parsing below;
                // the user is told, with Google's detail.
                notice = if (bangla) {
                    "AI দিয়ে ছবি পড়া যায়নি (" +
                        e.diagnostic() +
                        "), তাই ফোনেই পড়া হয়েছে।"
                } else {
                    "AI could not read the photo (" +
                        e.diagnostic() +
                        "), so it was read on this phone instead."
                }
            }
        }

        if (candidate == null) {
            candidate = photoCandidateFromText(
                cleanCaption, ocrText, currency
            )?.let { applyMemory(listOf(it)).firstOrNull() }
            source = "LOCAL"
        }

        val found = candidate
        if (found == null) {
            val text = when {
                ocrText.isBlank() && notice == null && bangla ->
                    "ছবিটা থেকে কোনো লেখা পড়তে পারিনি, তাই কিছু " +
                        "যোগ হয়নি। রসিদ বা screenshot-এর পরিষ্কার, " +
                        "সোজা ছবি দিন, অথবা পরিমাণটা লিখে দিন।"
                ocrText.isBlank() && notice == null ->
                    "I could not read any text in that photo, so " +
                        "nothing was added. Try a clearer, " +
                        "straight photo of the receipt or " +
                        "screenshot, or type the amount instead."
                bangla ->
                    "ছবিটাতে কোনো পরিমাণ খুঁজে পাইনি, তাই কিছু " +
                        "যোগ হয়নি। রসিদ বা screenshot-এর পরিষ্কার, " +
                        "সোজা ছবি দিন, অথবা পরিমাণটা লিখে দিন।"
                else ->
                    "I could not find an amount in that photo, " +
                        "so nothing was added. Try a clearer, " +
                        "straight photo of the receipt or " +
                        "screenshot, or type the amount instead."
            }
            val message = addAssistantMessage(text, source = source)
            return AdvisorReply(
                messageId = message.id,
                source = source,
                notice = notice
            )
        }

        // Keep the user's caption on the suggested record.
        val withCaption = if (
            cleanCaption.isNotEmpty() &&
            found.note?.contains(cleanCaption) != true
        ) {
            found.copy(
                note = listOfNotNull(
                    cleanCaption,
                    found.note?.takeIf { it.isNotBlank() }
                ).joinToString(" \u2014 ").take(200)
            )
        } else {
            found
        }

        // Named wallet missing (or no wallet at all): the same
        // create-wallet permission card as typed statements,
        // never a silent save into a different wallet.
        val usableWallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        if (AiWalletMatch.needsCreateWallet(
                withCaption,
                usableWallets.map { it.wallet.name to it.wallet.type }
            )
        ) {
            actionExecutor.noteSettings(settings)
            val resolution = actionExecutor.resolve(
                AiWalletRecordProposal.fromCandidate(withCaption),
                settings,
                if (bangla) AiLang.BN else AiLang.EN
            )
            when (resolution) {
                is AiActionResolution.Ready -> {
                    val walletName =
                        resolution.action.proposal.name ?: "Cash"
                    val text = if (bangla) {
                        "ছবিটা পড়েছি। এই profile-এ \"$walletName\" " +
                            "wallet নেই, তাই অন্য wallet-এ save " +
                            "করব না। নিচে Allow চাপ দিলে " +
                            "$walletName wallet তৈরি হয়ে " +
                            "record-টা সেখানেই save হবে। Cancel " +
                            "করলে কিছুই হবে না।"
                    } else {
                        "I read the photo. There is no " +
                            "\"$walletName\" wallet in this " +
                            "profile, so I will not save it into " +
                            "a different wallet. Tap Allow below " +
                            "to create the $walletName wallet and " +
                            "save the record there. Cancel " +
                            "changes nothing."
                    }
                    val message = addAssistantMessage(text, source)
                    return AdvisorReply(
                        messageId = message.id,
                        source = source,
                        action = resolution.action,
                        notice = notice
                    )
                }
                is AiActionResolution.Problem -> {
                    val message = addAssistantMessage(
                        resolution.text, source
                    )
                    return AdvisorReply(
                        messageId = message.id,
                        source = source,
                        notice = notice
                    )
                }
            }
        }

        val text = if (bangla) {
            "ছবিটা পড়ে এই record-টা পেয়েছি। নিচে দেখে নিন — " +
                "যোগ করতে Allow চাপুন, Cancel করলে কিছুই বদলাবে না।"
        } else {
            "I read the photo and found this record. Check it " +
                "below — tap Allow to add it, or Cancel and " +
                "nothing changes."
        }
        val message = addAssistantMessage(text, source)
        return resolvePhotoCandidate(
            message.id, source, withCaption, notice
        )
    }

    /**
     * Picks one record suggestion from caption + OCR text. A
     * caption that itself states a record ("lunch 500") is the
     * user's intent and wins; otherwise an OCR figure counts
     * only with total/amount context on its line (a total or
     * amount label, a currency marker, or a transaction verb),
     * so bare phone/helpline/account digits on a screenshot
     * ("Help: 8331090,16259") never become a record. The total
     * line is preferred over item prices, balance/fee lines
     * are excluded, and a split-column receipt total
     * ("Grand Total" / "1,250.00" on the next line) is read
     * through [ReceiptOcrParser].
     */
    private fun photoCandidateFromText(
        caption: String,
        ocrText: String,
        currency: String
    ): ParsedCandidate? {
        if (caption.isNotBlank()) {
            LocalTextParser.parse(caption, currency)
                .firstOrNull()?.let { return it }
        }
        if (ocrText.isBlank()) return null
        val amountContext = listOf(
            "total", "amount", "payable", "paid", "payment",
            "received", "sent", "credited", "debited",
            "cash out", "cash in", "withdraw", "deposit",
            "tk", "bdt", "taka", "\u09f3", "\u099f\u09be\u0995\u09be",
            "\u09ae\u09cb\u099f", "\u09aa\u09b0\u09bf\u09ae\u09be\u09a3",
            "\u09aa\u09b0\u09bf\u09b6\u09cb\u09a7", "\u099c\u09ae\u09be"
        )
        val candidates = LocalTextParser.parse(ocrText, currency)
            .filter { candidate ->
                val note = candidate.note?.lowercase().orEmpty()
                candidate.amountMinor in 1..MAX_PHOTO_AMOUNT_MINOR &&
                    amountContext.any { it in note } &&
                    "balance" !in note &&
                    "\u09ac\u09cd\u09af\u09be\u09b2\u09cd\u09af\u09be\u09a8\u09cd\u09b8" !in note &&
                    "fee" !in note && "charge" !in note
            }
        val totalWords = listOf(
            "total", "grand", "net payable", "amount paid",
            "paid amount", "payable", "\u09ae\u09cb\u099f"
        )
        candidates.firstOrNull { candidate ->
            val note = candidate.note?.lowercase().orEmpty()
            totalWords.any { it in note }
        }?.let { return it }
        if (candidates.isNotEmpty()) {
            return candidates.maxByOrNull { it.amountMinor }
        }
        // Split-column receipt: the label and figure are on
        // different lines, so no single line has both. Only
        // trust the receipt parser when a total/amount label
        // is actually present in the photo.
        val hasTotalLabel = ocrText.lines().any { line ->
            val lower = line.lowercase()
            totalWords.any { it in lower } ||
                "amount" in lower
        }
        if (!hasTotalLabel) return null
        val receipt = ReceiptOcrParser.parse(ocrText, currency)
        val totalMinor = receipt.totalMinor
            ?.takeIf { it in 1..MAX_PHOTO_AMOUNT_MINOR }
            ?: return null
        return ParsedCandidate(
            type = "EXPENSE",
            amountMinor = totalMinor,
            currency = currency,
            merchantOrPayee = receipt.merchant,
            dateMillis = receipt.dateMillis,
            categoryHint = receipt.categoryHint,
            note = (listOfNotNull(receipt.merchant) +
                receipt.items).joinToString(" \u2014 ")
                .take(200).ifBlank { null },
            source = "LOCAL"
        )
    }

    /** Resolves wallet/category for a photo candidate card. */
    private suspend fun resolvePhotoCandidate(
        messageId: String,
        source: String,
        candidate: ParsedCandidate,
        notice: String?
    ): AdvisorReply {
        val wallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        val hint = candidate.walletHint
        val matched = AiWalletMatch.matchedIndex(
            hint, wallets.map { it.wallet.name to it.wallet.type }
        )
        val wallet = matched?.let { wallets[it] }
            ?: if (hint.isNullOrBlank()) {
                wallets.firstOrNull {
                    it.wallet.currency == candidate.currency
                } ?: wallets.firstOrNull()
            } else {
                null
            }
        val category = candidate.categoryHint?.let { categoryHint ->
            val pool = finance.categories.first().filter { entry ->
                !entry.archived &&
                    (candidate.type == "TRANSFER" ||
                        entry.type == candidate.type)
            }
            pool.firstOrNull { entry ->
                entry.name.equals(categoryHint, ignoreCase = true) ||
                    entry.nameBn?.equals(
                        categoryHint, ignoreCase = true
                    ) == true
            } ?: if (categoryHint.equals(
                    "Cashback", ignoreCase = true
                )
            ) {
                // Cashback category deleted/older data:
                // Refund is the honest preselection.
                pool.firstOrNull { entry ->
                    entry.name.equals("Refund", ignoreCase = true)
                }
            } else {
                null
            }
        }
        return AdvisorReply(
            messageId = messageId,
            source = source,
            candidate = candidate,
            walletId = wallet?.wallet?.id,
            walletName = wallet?.wallet?.name,
            categoryId = category?.id,
            categoryName = category?.name ?: candidate.categoryHint,
            notice = notice
        )
    }

    /** Saves the confirm-card candidate; returns the record id. */
    suspend fun addCandidateRecord(reply: AdvisorReply): String {
        val candidate = reply.candidate
            ?: throw IllegalStateException("No record to add")
        val walletId = reply.walletId
            ?: throw IllegalStateException("No wallet available")
        return saveCandidate(
            candidate = candidate,
            walletId = walletId,
            toWalletId = null,
            categoryId = reply.categoryId
        )
    }

    /**
     * Undo for a just-added confirm-card record. Plain records
     * go to Trash; a loan record reverses the whole loan or
     * payment it created, so balances and outstanding return
     * to exactly what they were.
     */
    suspend fun undoCandidateRecord(recordId: String) {
        finance.deleteRecordToTrash(recordId, force = true)
    }

    /** Undo that also unlearns the suggestion the user rejected. */
    suspend fun undoCandidateRecord(reply: AdvisorReply, recordId: String) {
        finance.deleteRecordToTrash(recordId, force = true)
        reply.candidate?.let { candidate ->
            memoryStore.update {
                AiMemoryEngine.learnFromDismissed(it, candidate)
            }
        }
    }

    /** Dismissed confirm card: weaken what it would have taught. */
    suspend fun dismissCandidate(reply: AdvisorReply) {
        reply.candidate?.let { candidate ->
            memoryStore.update {
                AiMemoryEngine.learnFromDismissed(it, candidate)
            }
        }
    }

    /**
     * Executes a permission-card action. The UI calls this ONLY
     * from the Allow tap; Cancel never reaches here and changes
     * nothing. Returns a session undo token when a safe undo
     * exists (record deletes restore from Trash, etc.).
     */
    suspend fun executeAiAction(reply: AdvisorReply): AiActionUndo? {
        val action = reply.action
            ?: throw IllegalStateException("No action to execute")
        return actionExecutor.execute(action)
    }

    /** Undoes an action executed from the permission card. */
    suspend fun undoAiAction(undo: AiActionUndo) {
        actionExecutor.undo(undo)
    }

    suspend fun setFeedback(message: AiMessageEntity, feedback: String, reason: String?) {
        // A disliked AI answer weakens the patterns its
        // question taught the on-device AI, so a wrong lesson
        // fades instead of repeating offline.
        if (feedback == "DISLIKE" && message.source == "GEMINI") {
            val history = messages.first()
            val index = history.indexOfFirst { it.id == message.id }
            val question = if (index > 0) {
                history.subList(0, index).lastOrNull {
                    it.role == "USER"
                }?.text
            } else {
                null
            }
            if (question != null) {
                memoryStore.update { current ->
                    AiMemoryEngine.unlearnFromDisliked(
                        current, question
                    )
                }
            }
        }
        db.aiDao().updateMessage(
            message.copy(
                feedback = feedback,
                feedbackReason = reason,
                updatedAt = System.currentTimeMillis(),
                rev = message.rev + 1
            )
        )
    }

    suspend fun clearChat() = db.aiDao().clearMessages()

    // ---- AI report ----

    /**
     * Generates the six-section report (Gemini when allowed, local
     * otherwise) and caches it as an InsightSnapshot.
     * Returns sections to source.
     */
    suspend fun generateReport(
        settings: AppSettings,
        bangla: Boolean
    ): Pair<List<Pair<String, String>>, String> {
        val context = buildContext(settings)
        val now = System.currentTimeMillis()
        val cycle = MonthlyCycle.cycleContaining(now, settings.cycleStartDay)
        val localSections = LocalInsights.reportSections(context, bangla)
        var sections = localSections
        var source = "LOCAL"
        if (canUseGemini(settings)) {
          try {
            val (key, model) = requireGemini(settings)
            val language = if (bangla) "Bangla" else "English"
            val titles = localSections.map { it.first }
            val reply = gemini.generateText(
                apiKey = key,
                model = model,
                systemInstruction = Prompts.advisorSystem(
                    language, context.currency,
                    includeFeatureMap = false
                ),
                userText = "Context (aggregates only):\n" +
                    context.toPromptBlock() +
                    "\n\nWrite a report with exactly these six section " +
                    "headings, each on its own line followed by 2-3 " +
                    "sentences: " + titles.joinToString("; ")
            )
            settingsStore.incrementAiUsage()
            sections = splitReport(reply, titles)
            source = "GEMINI"
          } catch (e: AiException) {
            // Same rule as advisor chat: never leave the user
            // with only an error when a local answer exists.
            // The snapshot stays LOCAL_REPORT, so the UI labels
            // it on-device rather than passing it off as Gemini.
            sections = localSections
            source = "LOCAL"
          }
        }
        db.aiDao().insertSnapshot(
            InsightSnapshotEntity(
                id = UUID.randomUUID().toString(),
                kind = if (source == "GEMINI") "AI_REPORT" else "LOCAL_REPORT",
                periodStart = cycle.startMillis,
                periodEnd = cycle.endExclusiveMillis,
                json = JsonMini.write(
                    mapOf(
                        "source" to source,
                        "sections" to sections.map {
                            mapOf("title" to it.first, "body" to it.second)
                        }
                    )
                ),
                createdAt = now,
                updatedAt = now
            )
        )
        return sections to source
    }

    /** Splits a model report by the six headings; falls back safely. */
    internal fun splitReport(
        text: String,
        titles: List<String>
    ): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        var currentTitle: String? = null
        val body = StringBuilder()
        fun flush() {
            val title = currentTitle ?: return
            result += title to body.toString().trim()
            body.clear()
        }
        for (line in text.lines()) {
            val clean = line.trim().trim('#', '*', ':', ' ')
            val matched = titles.firstOrNull {
                clean.equals(it, ignoreCase = true) ||
                    clean.startsWith(it, ignoreCase = true)
            }
            if (matched != null) {
                flush()
                currentTitle = matched
                val rest = clean.removePrefix(matched).trim(':', '-', ' ')
                if (rest.isNotEmpty()) body.append(rest).append('\n')
            } else if (currentTitle != null) {
                body.append(line.trim()).append('\n')
            }
        }
        flush()
        if (result.isEmpty()) {
            return titles.mapIndexed { index, title ->
                title to if (index == 0) text.trim() else ""
            }
        }
        val byTitle = result.toMap()
        return titles.map { it to (byTitle[it] ?: "") }
    }

    /** Parses a cached snapshot JSON back into sections. */
    fun snapshotSections(snapshot: InsightSnapshotEntity): List<Pair<String, String>> {
        val root = runCatching { JsonMini.parse(snapshot.json) }.getOrNull()
            as? Map<*, *> ?: return emptyList()
        val raw = root["sections"] as? List<*> ?: return emptyList()
        return raw.mapNotNull { item ->
            val row = item as? Map<*, *> ?: return@mapNotNull null
            val title = row["title"] as? String ?: return@mapNotNull null
            val body = row["body"] as? String ?: ""
            title to body
        }
    }

    // ---- Text parser / receipt (Gemini paths) ----

    /**
     * Text parser (pasted SMS/message) via Gemini. Payload: the
     * pasted text the user chose to parse (capped), plus
     * wallet/category labels and learned labels so hints match
     * real labels; no record lists or balances. Every returned
     * candidate passes the same local validation as chat
     * interpretation (amount ceiling, currency held, category
     * a real label, wallet/payee present in the text or a real
     * label); candidates that fail are dropped, never carded.
     * The UI still shows each candidate for confirmation.
     */
    suspend fun parseTextWithGemini(
        settings: AppSettings,
        text: String,
        defaultCurrency: String
    ): List<ParsedCandidate> {
        val (key, model) = requireGemini(settings)
        val wallets = finance.wallets.first()
            .filter { !it.wallet.hidden && !it.wallet.archived }
        val walletLabels = wallets.map { it.wallet.name }
        val categoryLabels = categoryLabels()
        val learnedBlock =
            AiMemoryEngine.promptBlock(memoryStore.current())
        val reply = gemini.generateText(
            apiKey = key,
            model = model,
            systemInstruction = Prompts.TEXT_PARSE_SYSTEM,
            userText = buildString {
                append(text.trim().take(4000))
                append("\n\nDefault currency: ")
                append(defaultCurrency)
                append("\nToday: ")
                append(java.time.LocalDate.now().toString())
                if (walletLabels.isNotEmpty()) {
                    append("\nWallet labels: ")
                    append(
                        walletLabels.take(30).joinToString(", ") {
                            it.trim().take(60)
                        }
                    )
                }
                if (categoryLabels.isNotEmpty()) {
                    append("\nCategory labels (name:type): ")
                    append(
                        categoryLabels.take(60).joinToString(", ") {
                            it.first.trim().take(60) + ":" + it.second
                        }
                    )
                }
                append(
                    "\nUse a wallet/category label exactly as " +
                        "written when it matches; otherwise use " +
                        "the name in the text or null. Never " +
                        "invent an amount."
                )
                if (learnedBlock.isNotBlank()) {
                    append("\n\n").append(learnedBlock)
                }
            },
            jsonMode = true
        )
        settingsStore.incrementAiUsage()
        val parsed = try {
            AiJsonValidator.parseTextRecords(reply, defaultCurrency)
        } catch (e: AiParseException) {
            throw AiException(AiErrorKind.PARSE_FAILED, e.message ?: "Parse failed")
        }
        val allowedCurrencies =
            wallets.map { it.wallet.currency }.toSet() + defaultCurrency
        val now = System.currentTimeMillis()
        return applyMemory(parsed).mapNotNull { candidate ->
            GeminiRecordRouting.validate(
                candidate = candidate,
                defaultCurrency = defaultCurrency,
                allowedCurrencies = allowedCurrencies,
                walletLabels = walletLabels,
                categoryLabels = categoryLabels,
                sourceText = text,
                todayMillis = now
            )
        }
    }

    suspend fun scanReceiptWithGemini(
        settings: AppSettings,
        jpegBase64: String,
        defaultCurrency: String
    ): ReceiptData {
        val (key, model) = requireGemini(settings)
        val reply = gemini.generateWithImage(
            apiKey = key,
            model = model,
            systemInstruction = Prompts.RECEIPT_SYSTEM,
            userText = "Extract this receipt.",
            jpegBase64 = jpegBase64
        )
        settingsStore.incrementAiUsage()
        return try {
            AiJsonValidator.parseReceipt(reply, defaultCurrency)
        } catch (e: AiParseException) {
            throw AiException(AiErrorKind.PARSE_FAILED, e.message ?: "Parse failed")
        }
    }

    // ---- Saving confirmed candidates / weekend cap ----

    /**
     * Saves one user-confirmed candidate through the normal record
     * path, so balances, budgets and stats all stay consistent.
     */
    suspend fun saveCandidate(
        candidate: ParsedCandidate,
        walletId: String,
        toWalletId: String?,
        categoryId: String?
    ): String {
        validateCandidateForSave(candidate, walletId, toWalletId, categoryId)
        // Loan principal goes through the real loan system, the
        // same as manual Add loan: borrow/lend creates the loan
        // (Debts outstanding + signed flow record, never income
        // or expense), repay/return pays the matching loan.
        // With no matching loan to pay, a signed flow record
        // keeps the wallet balance right without inventing a
        // loan or inflating income/expense.
        val loanKind = candidate.loanKind
        if (loanKind != null) {
            val recordId = saveLoanCandidate(candidate, walletId)
            learnFromCandidate(candidate, categoryId, walletId)
            return recordId
        }
        val recordId = finance.saveRecord(
            RecordDraft(
                type = candidate.type,
                walletId = walletId,
                toWalletId = toWalletId,
                amountMinor = candidate.amountMinor,
                currency = candidate.currency,
                categoryId = categoryId,
                dateTime = candidate.dateMillis ?: System.currentTimeMillis(),
                note = candidate.note ?: ""
            )
        )
        learnFromCandidate(candidate, categoryId, walletId)
        return recordId
    }

    /**
     * Final gate before an AI-proposed candidate is saved.
     * Reachable only from the user's Allow/confirm tap, but
     * re-checked here so no caller (or injected candidate) can
     * save an impossible amount, a wallet that does not exist
     * or is hidden/archived, a destination equal to the
     * source, or a category of the wrong type. Throws with a
     * plain message; nothing is written when it throws.
     */
    private suspend fun validateCandidateForSave(
        candidate: ParsedCandidate,
        walletId: String,
        toWalletId: String?,
        categoryId: String?
    ) {
        require(candidate.type in setOf("EXPENSE", "INCOME", "TRANSFER")) {
            "Invalid record type"
        }
        require(candidate.amountMinor in 1..GeminiRecordRouting.MAX_AMOUNT_MINOR) {
            "Amount is not valid"
        }
        require(candidate.currency.isNotBlank()) { "Currency is required" }
        val wallets = finance.wallets.first()
        val wallet = wallets.firstOrNull { it.wallet.id == walletId }
            ?.wallet
        require(wallet != null && !wallet.hidden && !wallet.archived) {
            "Wallet is not available"
        }
        if (candidate.type == "TRANSFER" &&
            candidate.loanKind == null && candidate.flowDirection == null
        ) {
            require(!toWalletId.isNullOrBlank() && toWalletId != walletId) {
                "Choose a different destination wallet"
            }
            val destination = wallets
                .firstOrNull { it.wallet.id == toWalletId }?.wallet
            require(
                destination != null && !destination.hidden &&
                    !destination.archived
            ) { "Destination wallet is not available" }
        }
        if (categoryId != null && candidate.type != "TRANSFER") {
            val category = finance.categories.first()
                .firstOrNull { it.id == categoryId }
            require(
                category != null && !category.archived &&
                    category.type == candidate.type
            ) { "Category is not available" }
        }
        val date = candidate.dateMillis
        if (date != null) {
            val day = 24L * 60 * 60 * 1000
            val now = System.currentTimeMillis()
            require(date <= now + 7 * day && date >= now - 10L * 365 * day) {
                "Date is not valid"
            }
        }
    }

    private suspend fun learnFromCandidate(
        candidate: ParsedCandidate,
        categoryId: String?,
        walletId: String
    ) {
        // The confirmed (possibly edited) category/wallet is the
        // lesson for next time.
        val categoryName = categoryId?.let { id ->
            finance.categories.first()
                .firstOrNull { it.id == id }?.name
        } ?: candidate.categoryHint
        val walletName = finance.wallets.first()
            .firstOrNull { it.wallet.id == walletId }?.wallet?.name
            ?: candidate.walletHint
        memoryStore.update { memory ->
            AiMemoryEngine.learnFromConfirmed(
                memory, candidate, categoryName, walletName
            )
        }
    }

    /** Person named in a loan statement, e.g. "shihab er theke". */
    private fun loanCounterparty(candidate: ParsedCandidate): String? {
        val stop = setOf(
            "add", "kore", "dao", "taka", "tk", "dhar", "loan",
            "rin", "bkash", "nagad", "rocket", "bank", "cash",
            "theke", "kache", "ferot", "shodh", "porishodh",
            "ami", "amar", "tumi", "se", "eta", "eita"
        )
        candidate.merchantOrPayee?.trim()
            ?.takeIf { it.isNotBlank() && it.lowercase() !in stop }
            ?.let { return it.replaceFirstChar { c -> c.uppercase() } }
        val note = candidate.note.orEmpty()
        val patterns = listOf(
            Regex("(?i)\\b([A-Za-z][A-Za-z]{1,30})\\s+(?:er\\s+theke|theke|er\\s+kache|kache|ke|k)\\b"),
            // "rahim dhar ferot diyeche" / "rahim er dhar ...":
            // the person stands before the loan word.
            Regex("(?i)^\\s*([A-Za-z][A-Za-z]{1,30})\\s+(?:er\\s+)?(?:dhar|loan|rin)\\b"),
            Regex("(?i)\\b(?:from|to)\\s+([A-Za-z][A-Za-z]{1,30})\\b")
        )
        for (pattern in patterns) {
            val name = pattern.find(note)?.groupValues?.get(1)
                ?.trim()?.lowercase()
            if (!name.isNullOrBlank() && name !in stop) {
                return name.replaceFirstChar { it.uppercase() }
            }
        }
        return null
    }

    private suspend fun saveLoanCandidate(
        candidate: ParsedCandidate,
        walletId: String
    ): String {
        val kind = candidate.loanKind ?: "BORROW"
        val dateTime = candidate.dateMillis
            ?: System.currentTimeMillis()
        val name = loanCounterparty(candidate)
        if (kind == "BORROW" || kind == "LEND") {
            val now = System.currentTimeMillis()
            val loan = finance.createLoan(
                LoanEntity(
                    id = "",
                    direction = if (kind == "BORROW") "TAKEN" else "GIVEN",
                    counterpartyName = name ?: "Unknown",
                    principalMinor = candidate.amountMinor,
                    currency = candidate.currency,
                    startDate = dateTime,
                    walletId = walletId,
                    affectsWallet = true,
                    note = candidate.note ?: "",
                    createdAt = now,
                    updatedAt = now
                )
            )
            return loan.disbursedRecordId
                ?: throw IllegalStateException("Loan record missing")
        }
        // REPAY pays a TAKEN loan, RETURN is paid back on a
        // GIVEN loan. Match by person name; with no name, only
        // an unambiguous single active loan is paid.
        val direction = if (kind == "REPAY") "TAKEN" else "GIVEN"
        val payments = finance.loanPayments.first()
        val active = finance.loans.first()
            .filter {
                it.status == "ACTIVE" && it.direction == direction &&
                    it.currency == candidate.currency
            }
            .map { it to loanSummary(it, payments) }
            .filter { (_, summary) ->
                candidate.amountMinor <=
                    summary.outstandingPrincipalMinor +
                    summary.interestRemainingMinor +
                    summary.feeDueMinor
            }
        val named = if (name == null) {
            emptyList()
        } else {
            active.filter { (loan, _) ->
                loan.counterpartyName.equals(name, ignoreCase = true)
            }
        }
        // A named statement only ever pays that person's loan.
        // With several loans for the same person, an exact
        // outstanding match wins, then the oldest loan. With no
        // name, only an unambiguous single active loan is paid;
        // otherwise the signed flow fallback below keeps the
        // wallet right without reducing the wrong debt.
        val match = named.sortedWith(
            compareByDescending<Pair<LoanEntity, LoanSummary>> { (_, summary) ->
                summary.outstandingPrincipalMinor == candidate.amountMinor
            }.thenBy { (loan, _) -> loan.startDate }
        ).firstOrNull() ?: if (name == null) {
            active.singleOrNull()
        } else {
            null
        }
        if (match != null) {
            finance.addLoanPayment(
                loanId = match.first.id,
                amountMinor = candidate.amountMinor,
                walletId = walletId,
                note = candidate.note ?: "",
                dateTime = dateTime
            )
            val payment = finance.loanPayments.first()
                .filter { it.loanId == match.first.id }
                .maxByOrNull { it.createdAt }
            val recordId = payment?.recordIds
                ?.split(",")?.firstOrNull { it.isNotBlank() }
            if (recordId != null) return recordId
        }
        return finance.saveRecord(
            RecordDraft(
                type = "TRANSFER",
                walletId = walletId,
                amountMinor = candidate.amountMinor,
                currency = candidate.currency,
                dateTime = dateTime,
                note = candidate.note ?: "",
                source = "LOAN_AI",
                sourceRefId = kind,
                flowDirection = candidate.flowDirection
                    ?: if (kind == "RETURN") "IN" else "OUT"
            )
        )
    }

    /**
     * Applies the weekend-cap suggestion to the budget (kit 5.16):
     * creates or updates this cycle's overall budget so the remaining
     * days fit the cap, without ever lowering an existing larger
     * budget the user set themselves... except the cap is the point,
     * so an existing overall budget is tightened to the cap-based
     * limit only when that is lower. Returns the new limit.
     */
    suspend fun applyWeekendCap(settings: AppSettings): Long? {
        val context = buildContext(settings)
        val cap = context.weekendCapMinor ?: return null
        val now = System.currentTimeMillis()
        val cycle = MonthlyCycle.cycleContaining(now, settings.cycleStartDay)
        val daysLeft = maxOf(1, context.daysLeft)
        val capLimit = context.cycleExpenseMinor + cap * daysLeft
        val existing = finance.budgets.first().firstOrNull {
            it.scope == "OVERALL" && it.periodStart == cycle.startMillis &&
                it.currency == context.currency
        }
        val newLimit = if (existing != null) {
            minOf(existing.limitMinor, capLimit)
        } else {
            capLimit
        }
        if (newLimit <= 0L) return null
        finance.saveBudget(
            BudgetEntity(
                id = existing?.id ?: "",
                name = existing?.name ?: "Overall",
                scope = "OVERALL",
                categoryId = null,
                limitMinor = newLimit,
                currency = context.currency,
                periodStart = cycle.startMillis,
                periodEnd = cycle.endExclusiveMillis,
                alertAtPercent = existing?.alertAtPercent ?: 80,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        return newLimit
    }

    private companion object {
        // 10 crore major units: above this a photo figure is
        // a phone/account number, not a record amount.
        const val MAX_PHOTO_AMOUNT_MINOR = 100_000_000_00L
    }

}
