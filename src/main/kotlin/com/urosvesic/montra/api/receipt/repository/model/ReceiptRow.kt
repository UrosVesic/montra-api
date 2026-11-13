package com.urosvesic.montra.api.receipt.repository.model

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import java.math.BigDecimal
import java.time.OffsetDateTime

/**
 * One row of `montra.receipts` as written on insert (id and created_at come from the DB).
 * Plain class, no ORM: [com.urosvesic.montra.api.receipt.repository.ReceiptRepository] binds it by hand.
 */
data class ReceiptRow(
    val userId: String,
    val source: ReceiptSource,
    val status: ReceiptStatus,
    val taxId: String?,
    val businessName: String?,
    val locationName: String?,
    val address: String?,
    val city: String?,
    val posTime: OffsetDateTime?,
    val invoiceType: InvoiceType,
    val transactionType: TransactionType,
    /** JSON array, stored as jsonb. */
    val paymentsJson: String,
    val invoiceNumber: String,
    val totalAmount: BigDecimal,
    val sdcTime: OffsetDateTime?,
    val journal: String?,
    val verificationUrl: String?,
    val category: ReceiptCategory?,
)
