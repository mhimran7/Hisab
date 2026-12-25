package com.hisabnest.app.ui.common

import androidx.annotation.StringRes
import com.hisabnest.app.R
import com.hisabnest.app.data.repo.RecordDeleteBlock

/** Specific user message for each blocked record deletion. */
@StringRes
fun recordDeleteBlockMessageRes(block: RecordDeleteBlock): Int =
    when (block) {
        RecordDeleteBlock.NOT_FOUND -> R.string.delete_blocked_not_found
        RecordDeleteBlock.EMI_LINKED_EXPENSE ->
            R.string.delete_blocked_emi_linked
        RecordDeleteBlock.EMI_CONVERSION_PAID ->
            R.string.delete_blocked_emi_conversion_paid
        RecordDeleteBlock.EMI_PLAN_SETTLED ->
            R.string.delete_blocked_emi_settled
        RecordDeleteBlock.DPS_PLAN_CLOSED ->
            R.string.delete_blocked_dps_closed
        RecordDeleteBlock.GOAL_WOULD_GO_NEGATIVE ->
            R.string.delete_blocked_goal_negative
        RecordDeleteBlock.VAULT_WOULD_GO_NEGATIVE ->
            R.string.delete_blocked_vault_negative
        RecordDeleteBlock.LOAN_ADD_MORE_REPAID ->
            R.string.delete_blocked_loan_add_more_repaid
        RecordDeleteBlock.UNKNOWN_SOURCE ->
            R.string.delete_blocked_unknown
    }
