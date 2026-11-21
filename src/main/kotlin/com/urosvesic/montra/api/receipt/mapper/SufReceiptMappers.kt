package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.currency.model.Currency
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.ReceiptHeader
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.suf.client.SufException
import com.urosvesic.montra.api.suf.client.model.SufItem
import com.urosvesic.montra.api.suf.client.model.SufPayment
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import java.time.ZoneId
import java.time.ZoneOffset

/** SUF is the Serbian fiscal system, so its receipts are always Serbian local time. */
private val SERBIA: ZoneId = ZoneId.of("Europe/Belgrade")

/**
 * SUF verification response + /specifications items -> domain receipt.
 * Unknown invoice/transaction codes fail the import (a refund saved as a sale would count as
 * an expense); an unknown payment code falls back to [PaymentType.OTHER].
 */
fun SufReceiptDTO.toFiscalReceipt(
    verificationUrl: String,
    items: List<SufItem>,
): FiscalReceipt =
    FiscalReceipt(
        header =
            ReceiptHeader(
                taxId = invoiceRequest.taxId.trim(),
                businessName = invoiceRequest.businessName.trim(),
                locationName = invoiceRequest.locationName?.trim(),
                address = invoiceRequest.address?.trim(),
                city = invoiceRequest.city?.trim(),
                posTime = invoiceRequest.posTime,
                purchaseLocal =
                    invoiceRequest.posTime?.toLocalDateTime()
                        ?: invoiceResult.sdcTime.atZone(SERBIA).toLocalDateTime(),
                invoiceType = sufCode<InvoiceType>(invoiceRequest.invoiceType),
                transactionType = sufCode<TransactionType>(invoiceRequest.transactionType),
                payments = invoiceRequest.payments.map { it.toPayment() },
                invoiceNumber = invoiceResult.invoiceNumber.trim(),
                totalAmount = invoiceResult.totalAmount,
                // Serbian fiscal receipts are always in dinars
                currency = Currency.RSD,
                sdcTime = invoiceResult.sdcTime.atOffset(ZoneOffset.UTC),
            ),
        items = items.map { it.toReceiptItem() },
        journal = null,
        verificationUrl = verificationUrl,
    )

fun SufItem.toReceiptItem(): ReceiptItem =
    ReceiptItem(
        name = name.trim(),
        gtin = gtin?.trim()?.ifEmpty { null },
        quantity = quantity,
        unitPrice = unitPrice,
        total = total,
        taxLabel = label,
        taxRate = labelRate,
        taxBaseAmount = taxBaseAmount,
        vatAmount = vatAmount,
    )

fun SufPayment.toPayment(): Payment = Payment(PaymentType.entries.getOrNull(paymentType) ?: PaymentType.OTHER, amount)

/** SUF codes are the enum ordinals (see the enums in FiscalReceipt.kt). */
private inline fun <reified E : Enum<E>> sufCode(code: Int): E =
    enumValues<E>().getOrNull(code)
        ?: throw SufException("The tax authority (SUF) returned data we could not read. Please try again later.", rejected = false)
