package com.urosvesic.montra.api.expense.repository.model

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/** One receipt as a dashboard line; [amount] is already signed (refunds negative). */
data class ExpenseRow(
    val id: UUID,
    val purchasedAt: OffsetDateTime,
    val merchant: String?,
    val category: ReceiptCategory?,
    val amount: BigDecimal,
    val status: ReceiptStatus,
    val hasPhoto: Boolean,
)
