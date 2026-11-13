package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.category.model.categoryLabel
import com.urosvesic.montra.api.receipt.dto.CreatePayment
import com.urosvesic.montra.api.receipt.dto.CreateReceiptItem
import com.urosvesic.montra.api.receipt.dto.CreateReceiptRequest
import com.urosvesic.montra.api.receipt.dto.PaymentResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptItemResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptItem
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.ReceiptHeader
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.StoredReceipt
import com.urosvesic.montra.api.receipt.model.StoredReceiptItem
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import java.math.RoundingMode

fun CreateReceiptRequest.toFiscalReceipt(): FiscalReceipt = FiscalReceipt(
    header = ReceiptHeader(
        taxId = header.taxId?.trim(),
        businessName = header.businessName?.trim(),
        locationName = header.locationName?.trim(),
        address = header.address?.trim(),
        city = header.city?.trim(),
        posTime = header.posTime,
        invoiceType = header.invoiceType,
        transactionType = header.transactionType,
        payments = header.payments.map { it.toPayment() },
        invoiceNumber = header.invoiceNumber.trim(),
        totalAmount = header.totalAmount,
        sdcTime = header.sdcTime,
    ),
    items = items.map { it.toReceiptItem() },
    journal = journal,
    verificationUrl = verificationUrl.trim(),
)

fun CreatePayment.toPayment(): Payment = Payment(type, amount)

fun CreateReceiptItem.toReceiptItem(): ReceiptItem = ReceiptItem(
    name = name.trim(),
    gtin = gtin,
    quantity = quantity,
    unitPrice = unitPrice,
    total = total,
    taxLabel = taxLabel,
    taxRate = taxRate,
    taxBaseAmount = taxBaseAmount,
    vatAmount = vatAmount,
)

fun StoredReceipt.toResponse(): ReceiptResponse = ReceiptResponse(
    id = id,
    source = source,
    status = status,
    category = category,
    categoryLabel = categoryLabel(category),
    merchant = businessName,
    location = locationName,
    address = address,
    city = city,
    purchasedAt = posTime ?: createdAt,
    transactionType = transactionType,
    payments = payments.map { PaymentResponse(it.type.name, it.amount) },
    invoiceNumber = invoiceNumber,
    totalAmount = totalAmount,
    verificationUrl = verificationUrl,
    hasPhoto = hasPhoto,
    items = items.map { it.toResponse() },
)

fun StoredReceiptItem.toResponse(): ReceiptItemResponse =
    ReceiptItemResponse(id, name, quantity, unitPrice, total, taxLabel, taxRate)

fun UpdateReceiptItem.toReceiptItem(): ReceiptItem = ReceiptItem(
    name = name.trim(),
    quantity = quantity,
    unitPrice = unitPrice,
    total = total ?: (quantity * unitPrice).setScale(2, RoundingMode.HALF_UP),
    taxLabel = taxLabel,
    taxRate = taxRate,
)

fun FiscalReceipt.toReceiptRow(
    userId: String,
    source: ReceiptSource,
    status: ReceiptStatus,
    category: ReceiptCategory?,
    paymentsJson: String,
): ReceiptRow = ReceiptRow(
    userId = userId,
    source = source,
    status = status,
    taxId = header.taxId,
    businessName = header.businessName,
    locationName = header.locationName,
    address = header.address,
    city = header.city,
    posTime = header.posTime,
    invoiceType = header.invoiceType,
    transactionType = header.transactionType,
    paymentsJson = paymentsJson,
    invoiceNumber = header.invoiceNumber,
    totalAmount = header.totalAmount,
    sdcTime = header.sdcTime,
    journal = journal,
    verificationUrl = verificationUrl,
    category = category,
)
