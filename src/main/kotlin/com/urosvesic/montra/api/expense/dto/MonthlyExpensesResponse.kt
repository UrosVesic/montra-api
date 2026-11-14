package com.urosvesic.montra.api.expense.dto

import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/**
 * A month's receipts in slim form; the frontend groups and sums them (by category, merchant, ...).
 * [truncated] is true when the month has more receipts than the API returns.
 */
data class MonthlyExpensesResponse(
    val expenses: List<ExpenseResponse>,
    val truncated: Boolean,
)

data class ExpenseResponse(
    val id: UUID,
    val purchasedAt: OffsetDateTime,
    val merchant: String?,
    /** null = uncategorized */
    val category: String?,
    val categoryLabel: String?,
    /** negative for refunds */
    val amount: BigDecimal,
    /** COMPLETE or NEEDS_REVIEW */
    val status: String,
    val hasPhoto: Boolean,
)
