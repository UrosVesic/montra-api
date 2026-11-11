package com.urosvesic.montra.api.expense.dto

import java.math.BigDecimal

data class GroupedExpensesResponse(
    val group: String,
    /** display name of [group] */
    val label: String,
    val totalAmount: BigDecimal,
    /** Share of the period's total, 0-100. */
    val percentage: BigDecimal,
    val receiptCount: Int,
)
