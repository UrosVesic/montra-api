package com.urosvesic.montra.api.expense.dto

import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import java.math.BigDecimal

data class ReceiptsByGroupResponse(
    val group: String,
    val label: String,
    val totalAmount: BigDecimal,
    val receipts: List<ReceiptResponse>,
)
