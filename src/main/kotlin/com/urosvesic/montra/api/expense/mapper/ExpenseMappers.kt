package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.expense.dto.GroupedExpensesResponse
import com.urosvesic.montra.api.expense.model.ExpenseGroupTotal
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import java.math.BigDecimal
import java.math.RoundingMode

/** Percentages are relative to the sum of all groups (can't be meaningful if that is <= 0). */
fun List<ExpenseGroupTotal>.toResponses(grouping: ExpenseGrouping): List<GroupedExpensesResponse> {
    val total = fold(BigDecimal.ZERO) { sum, g -> sum + g.totalAmount }
    return map {
        val percentage = if (total.signum() > 0) {
            it.totalAmount.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        GroupedExpensesResponse(it.group, grouping.label(it.group), it.totalAmount, percentage, it.receiptCount)
    }
}

private val HUNDRED = BigDecimal(100)
