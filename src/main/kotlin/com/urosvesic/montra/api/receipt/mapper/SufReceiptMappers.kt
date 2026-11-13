package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.ReceiptHeader
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.suf.client.model.SufPayment
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import java.time.ZoneOffset

/**
 * SUF verification response -> domain receipt. The response has no items (they're only in
 * the printed journal), so [FiscalReceipt.items] is empty.
 * Unknown invoice/transaction codes fail the import (a refund saved as a sale would count as
 * an expense); an unknown payment code falls back to [PaymentType.OTHER].
 */
fun SufReceiptDTO.toFiscalReceipt(verificationUrl: String): FiscalReceipt = FiscalReceipt(
    header = ReceiptHeader(
        taxId = invoiceRequest.taxId.trim(),
        businessName = invoiceRequest.businessName.trim(),
        locationName = invoiceRequest.locationName?.trim(),
        address = invoiceRequest.address?.trim(),
        city = invoiceRequest.city?.trim(),
        posTime = invoiceRequest.posTime,
        invoiceType = sufCode<InvoiceType>(invoiceRequest.invoiceType, "invoiceType"),
        transactionType = sufCode<TransactionType>(invoiceRequest.transactionType, "transactionType"),
        payments = invoiceRequest.payments.map { it.toPayment() },
        invoiceNumber = invoiceResult.invoiceNumber.trim(),
        totalAmount = invoiceResult.totalAmount,
        sdcTime = invoiceResult.sdcTime.atOffset(ZoneOffset.UTC),
    ),
    items = emptyList(),
    journal = null,
    verificationUrl = verificationUrl,
)

fun SufPayment.toPayment(): Payment =
    Payment(PaymentType.entries.getOrNull(paymentType) ?: PaymentType.OTHER, amount)

/** SUF codes are the enum ordinals (see the enums in FiscalReceipt.kt). */
private inline fun <reified E : Enum<E>> sufCode(code: Int, field: String): E =
    enumValues<E>().getOrNull(code) ?: throw IllegalArgumentException("Unknown SUF $field code: $code")
