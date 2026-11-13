package com.urosvesic.montra.api.expense.model

import java.math.BigDecimal

/** Net spending of one group in a period (refunds subtract). */
data class ExpenseGroupTotal(
    val group: String,
    val totalAmount: BigDecimal,
    val receiptCount: Int,
)
