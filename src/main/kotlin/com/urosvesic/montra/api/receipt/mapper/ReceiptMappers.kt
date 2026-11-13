package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.dto.CreatePayment
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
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
import com.urosvesic.montra.api.receipt.model.ReceiptDetails
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptWithPhoto
import java.math.RoundingMode
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.util.UUID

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

fun ReceiptDetails.toResponse(): ReceiptResponse = ReceiptResponse(
    id = checkNotNull(receipt.id),
    source = receipt.source.name,
    status = receipt.status.name,
    category = receipt.category?.name,
    categoryLabel = receipt.category?.label,
    merchant = receipt.businessName,
    location = receipt.locationName,
    address = receipt.address,
    city = receipt.city,
    purchasedAt = receipt.posTime ?: checkNotNull(receipt.createdAt),
    transactionType = receipt.transactionType.name,
    payments = receipt.payments.map { it.toResponse() },
    invoiceNumber = receipt.invoiceNumber,
    totalAmount = receipt.totalAmount,
    verificationUrl = receipt.verificationUrl,
    hasPhoto = hasPhoto,
    items = items.map { it.toResponse() },
)

fun Payment.toResponse(): PaymentResponse = PaymentResponse(type.name, amount)

fun ReceiptItemRow.toResponse(): ReceiptItemResponse =
    ReceiptItemResponse(checkNotNull(id), name, quantity, unitPrice, total, taxLabel, taxRate)

fun ReceiptWithPhoto.toDetails(items: List<ReceiptItemRow>): ReceiptDetails =
    ReceiptDetails(receipt, items, hasPhoto)

/** 201 for a new receipt, 200 when the invoice was already saved. */
fun CreateReceiptResponse.toResponseEntity(): ResponseEntity<CreateReceiptResponse> =
    ResponseEntity.status(if (created) HttpStatus.CREATED else HttpStatus.OK).body(this)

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
): ReceiptRow = ReceiptRow(
    userId = userId,
    source = source,
    status = status,
    category = category,
    taxId = header.taxId,
    businessName = header.businessName,
    locationName = header.locationName,
    address = header.address,
    city = header.city,
    posTime = header.posTime,
    invoiceType = header.invoiceType,
    transactionType = header.transactionType,
    payments = header.payments,
    invoiceNumber = header.invoiceNumber,
    totalAmount = header.totalAmount,
    sdcTime = header.sdcTime,
    journal = journal,
    verificationUrl = verificationUrl,
)

fun ReceiptItem.toItemRow(receiptId: UUID, lineNo: Int): ReceiptItemRow = ReceiptItemRow(
    receiptId = receiptId,
    lineNo = lineNo,
    name = name,
    gtin = gtin,
    quantity = quantity,
    unitPrice = unitPrice,
    total = total,
    taxLabel = taxLabel,
    taxRate = taxRate,
    taxBaseAmount = taxBaseAmount,
    vatAmount = vatAmount,
)
