package com.urosvesic.montra.api.suf.client.model

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Response of the SUF verification URL (GET with `Accept: application/json`).
 * Non-null: what every fiscalized receipt has (issuer, type, totals, PFR number/time).
 * Nullable: optional per receipt (buyer, refund reference, ...) or not guaranteed to be filled.
 */
data class SufReceiptDTO(
    val invoiceRequest: SufInvoiceRequest,
    val invoiceResult: SufInvoiceResult,
    /** Printed receipt text; the only place that lists the items. */
    val isValid: Boolean?,
)

data class SufInvoiceRequest(
    /** ESIR (POS) time, with the shop's offset. */
    val posTime: OffsetDateTime?,
    val taxId: String,
    val businessName: String,
    val locationName: String?,
    val address: String?,
    val city: String?,
    val administrativeUnit: String?,
    val buyer: String?,
    val buyerCostCenter: String?,
    val cashier: String?,
    val requestedBy: String?,
    /** Set on refunds/copies: the original invoice number. */
    val referentDocumentNumber: String?,
    /** 0 Normal, 1 ProForma, 2 Copy, 3 Training, 4 Advance. */
    val invoiceType: Int,
    /** 0 Sale, 1 Refund. */
    val transactionType: Int,
    val payments: List<SufPayment> = emptyList(),
)

data class SufPayment(
    /** 0 Other, 1 Cash, 2 Card, 3 Check, 4 WireTransfer, 5 Voucher, 6 MobileMoney. */
    val paymentType: Int,
    val amount: BigDecimal,
)

data class SufInvoiceResult(
    val totalAmount: BigDecimal,
    val transactionTypeCounter: Long?,
    val totalCounter: Long?,
    val invoiceCounterExtension: String?,
    val invoiceNumber: String,
    val signedBy: String?,
    /** PFR (tax authority) time, UTC. */
    val sdcTime: Instant,
)
