package com.urosvesic.montra.api.receipt.model

import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/** A receipt as read back from the database. */
data class StoredReceipt(
    val id: UUID,
    val source: String,
    val status: String,
    val category: String?,
    val businessName: String?,
    val locationName: String?,
    val address: String?,
    val city: String?,
    val posTime: OffsetDateTime?,
    val transactionType: String,
    val payments: List<Payment>,
    val invoiceNumber: String?,
    val totalAmount: BigDecimal,
    val verificationUrl: String?,
    val createdAt: OffsetDateTime,
    /** an attached photo or the scanned original exists */
    val hasPhoto: Boolean,
    val items: List<StoredReceiptItem> = emptyList(),
)

data class StoredReceiptItem(
    val id: UUID,
    val lineNo: Int,
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    val taxLabel: String?,
    val taxRate: BigDecimal?,
)
