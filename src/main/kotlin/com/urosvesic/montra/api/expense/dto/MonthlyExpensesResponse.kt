package com.urosvesic.montra.api.expense.dto

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

/**
 * A month's receipts in slim form; the frontend groups and sums them (by category, merchant, ...).
 * [currency] is the user's profile currency; each [ExpenseResponse.amount] is in it unless that row
 * has [ExpenseResponse.converted] = false, so group by [ExpenseResponse.currency] when summing.
 * [currency] null = the user chose original currencies: amounts are then RSD equivalents, only for
 * proportions (chart slices, sorting); totals are summed per [ExpenseResponse.originalCurrency].
 * [truncated] is true when the month has more receipts than the API returns.
 */
data class MonthlyExpensesResponse(
    val currency: String?,
    val expenses: List<ExpenseResponse>,
    val truncated: Boolean,
)

data class ExpenseResponse(
    val id: UUID,
    /** exact purchase instant (upload time when unknown) */
    val purchasedAt: OffsetDateTime,
    /** date and time as printed on the receipt, no zone; show this one */
    val purchasedLocal: LocalDateTime,
    val merchant: String?,
    /** null = uncategorized */
    val category: String?,
    val categoryLabel: String?,
    /** in [currency], at the purchase-date rate when converted; negative for refunds */
    val amount: BigDecimal,
    /** the currency [amount] is in: the profile currency, or [originalCurrency] when not [converted] */
    val currency: String,
    /** as printed on the receipt; negative for refunds */
    val originalAmount: BigDecimal,
    val originalCurrency: String,
    /** false when no rate was available: [amount] is then the unconverted [originalAmount] */
    val converted: Boolean,
    /** COMPLETE or NEEDS_REVIEW */
    val status: String,
    val hasPhoto: Boolean,
)
