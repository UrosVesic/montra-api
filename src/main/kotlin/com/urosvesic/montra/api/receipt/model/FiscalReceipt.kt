package com.urosvesic.montra.api.receipt.model

import com.urosvesic.montra.api.currency.model.Currency
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime

/**
 * A receipt in the shape of the Serbian fiscal system (suf.purs.gov.rs).
 * Written by the receipt processor (OCR + LLM) and by this API (QR data sent by the frontend).
 */
data class FiscalReceipt(
    val header: ReceiptHeader,
    val items: List<ReceiptItem>,
    /** OCR text (processor) or the official journal text (QR), if sent. */
    val journal: String?,
    val verificationUrl: String? = null,
)

/** invoiceRequest + invoiceResult */
data class ReceiptHeader(
    val taxId: String?,
    val businessName: String?,
    val locationName: String?,
    val address: String?,
    val city: String?,
    /** exact purchase instant; null when unknown */
    val posTime: OffsetDateTime?,
    /** wall-clock purchase time where it was bought; months and FX dates come from it */
    val purchaseLocal: LocalDateTime,
    val invoiceType: InvoiceType = InvoiceType.NORMAL,
    val transactionType: TransactionType = TransactionType.SALE,
    val payments: List<Payment> = emptyList(),
    val invoiceNumber: String,
    val totalAmount: BigDecimal,
    val currency: String = Currency.DEFAULT,
    val sdcTime: OffsetDateTime?,
)

data class Payment(
    val type: PaymentType,
    val amount: BigDecimal,
)

/** /specifications item */
data class ReceiptItem(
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

// SUF numeric codes -> readable names (ordinal == SUF code)
enum class InvoiceType { NORMAL, PROFORMA, COPY, TRAINING, ADVANCE }

enum class TransactionType { SALE, REFUND }

enum class PaymentType { OTHER, CASH, CARD, CHECK, WIRE_TRANSFER, VOUCHER, MOBILE_MONEY }

/** Where the receipt data came from. */
enum class ReceiptSource { OCR_LLM, FRONTEND_QR }

/** COMPLETE: items add up to the total; NEEDS_REVIEW otherwise. */
enum class ReceiptStatus { COMPLETE, NEEDS_REVIEW }
