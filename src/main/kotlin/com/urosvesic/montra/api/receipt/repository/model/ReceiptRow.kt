package com.urosvesic.montra.api.receipt.repository.model

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

/**
 * One row of `montra.receipts`. [id] and [createdAt] are set by the DB: null before insert,
 * always present on rows read back. Plain class, no ORM: the repositories bind it by hand.
 */
data class ReceiptRow(
    val id: UUID? = null,
    val userId: String,
    val source: ReceiptSource,
    val status: ReceiptStatus,
    val category: ReceiptCategory?,
    val taxId: String?,
    val businessName: String?,
    val locationName: String?,
    val address: String?,
    val city: String?,
    val posTime: OffsetDateTime?,
    /** wall-clock purchase time where it was bought (`purchase_local`) */
    val purchaseLocal: LocalDateTime,
    val invoiceType: InvoiceType,
    val transactionType: TransactionType,
    /** Stored as jsonb: [{"type":"CARD","amount":149.40}] */
    val payments: List<Payment>,
    val invoiceNumber: String,
    val totalAmount: BigDecimal,
    /** ISO 4217 code of all amounts on the receipt */
    val currency: String,
    val sdcTime: OffsetDateTime?,
    val journal: String?,
    val verificationUrl: String?,
    val createdAt: OffsetDateTime? = null,
)

/** One row of `montra.receipt_items`. [id] is set by the DB (null before insert). */
data class ReceiptItemRow(
    val id: UUID? = null,
    val receiptId: UUID,
    val lineNo: Int,
    val name: String,
    val gtin: String? = null,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
    val taxBaseAmount: BigDecimal? = null,
    val vatAmount: BigDecimal? = null,
)
