package com.urosvesic.montra.api.receipt.dto

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

data class ReceiptResponse(
    val id: UUID,
    val source: String,
    val status: String,
    val category: String?,
    val categoryLabel: String?,
    val merchant: String?,
    val location: String?,
    val address: String?,
    val city: String?,
    /** exact purchase instant (upload time when unknown) */
    val purchasedAt: OffsetDateTime,
    /** date and time as printed on the receipt, no zone; show this one */
    val purchasedLocal: LocalDateTime,
    val transactionType: String,
    val payments: List<PaymentResponse>,
    val invoiceNumber: String?,
    val totalAmount: BigDecimal,
    /** ISO 4217 code of all amounts on the receipt (original, not converted) */
    val currency: String,
    val verificationUrl: String?,
    /** an attached photo or the scanned original exists */
    val hasPhoto: Boolean,
    val items: List<ReceiptItemResponse>,
)

data class PaymentResponse(
    val type: String,
    val amount: BigDecimal,
)

data class ReceiptItemResponse(
    val id: UUID,
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    val taxLabel: String?,
    val taxRate: BigDecimal?,
)
