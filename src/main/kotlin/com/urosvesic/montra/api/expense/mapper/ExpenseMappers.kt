package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.expense.dto.GroupedExpensesResponse
import com.urosvesic.montra.api.expense.dto.ReceiptsByGroupResponse
import com.urosvesic.montra.api.expense.model.ExpenseGroupTotal
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.receipt.mapper.toResponse
import com.urosvesic.montra.api.receipt.model.ReceiptDetails
import com.urosvesic.montra.api.receipt.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode

/** Percentages are relative to the sum of all groups (can't be meaningful if that is <= 0). */
fun List<ExpenseGroupTotal>.toResponses(grouping: ExpenseGrouping): List<GroupedExpensesResponse> {
    val total = fold(BigDecimal.ZERO) { sum, g -> sum + g.totalAmount }
    return map {
        val percentage =
            if (total.signum() > 0) {
                it.totalAmount.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP)
            } else {
                BigDecimal.ZERO
            }
        GroupedExpensesResponse(it.group, grouping.label(it.group), it.totalAmount, percentage, it.receiptCount)
    }
}

/** A group's receipts (newest first) with their net total: refunds subtract. */
fun List<ReceiptDetails>.toReceiptsByGroupResponse(
    grouping: ExpenseGrouping,
    group: String,
): ReceiptsByGroupResponse =
    ReceiptsByGroupResponse(
        group = group,
        label = grouping.label(group),
        totalAmount = fold(BigDecimal.ZERO) { sum, r -> sum + r.signedAmount() },
        receipts = map { it.toResponse() },
    )

private fun ReceiptDetails.signedAmount(): BigDecimal =
    if (receipt.transactionType == TransactionType.REFUND) receipt.totalAmount.negate() else receipt.totalAmount

private val HUNDRED = BigDecimal(100)
