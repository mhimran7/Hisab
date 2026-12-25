package com.hisabnest.app.ui

import kotlinx.serialization.Serializable

/** Type-safe navigation routes (Navigation Compose 2.8). */
@Serializable
object HomeRoute

@Serializable
object HistoryRoute

@Serializable
object RegularsRoute

@Serializable
object StatsRoute

@Serializable
object SettingsRoute

@Serializable
data class RecordEditRoute(
    val type: String = "EXPENSE",
    val recordId: String? = null,
    val templateId: String? = null
)

@Serializable
data class RecordDetailRoute(val recordId: String)

@Serializable
object WalletsRoute

@Serializable
data class WalletEditRoute(
    val walletId: String? = null,
    val presetName: String? = null,
    val presetType: String? = null
)

@Serializable
data class WalletDetailRoute(val walletId: String)

@Serializable
object CategoriesRoute

@Serializable
object TemplatesRoute

@Serializable
object TrashRoute


@Serializable
object BudgetsRoute

@Serializable
data class BudgetDetailRoute(val budgetId: String)

@Serializable
data class BudgetEditRoute(
    val budgetId: String? = null,
    val categoryId: String? = null,
    val periodStart: Long = 0L
)

@Serializable
object ClosedBudgetsRoute

@Serializable
object SmartBudgetRoute


@Serializable
data class BillEditRoute(val billId: String? = null)

@Serializable
data class BillDetailRoute(val billId: String)

@Serializable
data class PlannedEditRoute(val plannedId: String? = null)

@Serializable
object GoalsRoute

@Serializable
data class GoalEditRoute(
    val goalId: String? = null,
    val presetName: String? = null,
    val presetIcon: String? = null
)

@Serializable
data class GoalDetailRoute(val goalId: String)

@Serializable
object VaultRoute

@Serializable
object DpsListRoute

@Serializable
object DpsCreateRoute

@Serializable
data class DpsDetailRoute(val planId: String)

@Serializable
object NotificationsRoute

@Serializable
object LoansRoute

@Serializable
object LoanWizardRoute

@Serializable
data class LoanDetailRoute(val loanId: String)

@Serializable
data class LoanEditRoute(val loanId: String)

@Serializable
data class LoanPaymentRoute(val loanId: String)

@Serializable
data class ContactLoansRoute(
    val contactId: String? = null,
    val contactName: String
)

@Serializable
object CardsRoute

@Serializable
data class CardDetailRoute(val walletId: String)

@Serializable
data class CardEditRoute(val walletId: String)

@Serializable
object EmiRoute

@Serializable
data class EmiCreateRoute(val sourceRecordId: String? = null)

@Serializable
data class EmiDetailRoute(val planId: String)

@Serializable
object CalculatorsRoute

@Serializable
object ExportRoute

@Serializable
object BackupRoute

@Serializable
object ImportRoute

@Serializable
object AccountRoute

@Serializable
object AiHubRoute

@Serializable
object AiAdvisorRoute

@Serializable
object AiReportRoute

@Serializable
object AiReceiptRoute

@Serializable
object AiTextParserRoute

@Serializable
object AiSettingsRoute

// ---- M10 life features (kit 5.11-5.14) ----
@Serializable
object ConsumablesRoute

@Serializable
object ConsumableSettingsRoute

@Serializable
object InvestmentsRoute

@Serializable
data class InvestmentAccountRoute(val accountId: String)

@Serializable
object ShoppingListsRoute

@Serializable
data class ShoppingListRoute(val listId: String)

@Serializable
object InvoicesRoute

@Serializable
data class InvoiceEditRoute(val invoiceId: String? = null)

@Serializable
data class InvoiceDetailRoute(val invoiceId: String)

@Serializable
data class OrderEditRoute(val orderId: String? = null)

@Serializable
object LoyaltyCardsRoute

@Serializable
object LoyaltyScanRoute

@Serializable
object ReceiptsRoute

@Serializable
object ContactsRoute

@Serializable
object PlacesRoute

@Serializable
object LabelsRoute

@Serializable
object WarrantyRoute

// ---- M11 automation (kit 5.15, 5.17) ----
@Serializable
object AutomationRoute

@Serializable
object PayTrackRoute

@Serializable
object MagicRulesRoute

@Serializable
object BankSyncRoute

@Serializable
object GroupsRoute

@Serializable
data class GroupDetailRoute(val groupId: String)
