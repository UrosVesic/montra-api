package com.urosvesic.montra.api.receipt.mapper

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ExistingReceiptItem
import com.urosvesic.montra.api.receipt.dto.NewReceiptItem
import com.urosvesic.montra.api.receipt.dto.PaymentResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptItemInput
import com.urosvesic.montra.api.receipt.dto.ReceiptItemResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.dto.UpdatePayment
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRowUpdate
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import java.math.RoundingMode
import java.time.Duration
import java.util.UUID

fun ReceiptRow.toResponse(
    items: List<ReceiptItemRow> = emptyList(),
    hasPhoto: Boolean = false,
): ReceiptResponse =
    ReceiptResponse(
        id = checkNotNull(id),
        source = source.name,
        status = status.name,
        category = category?.name,
        categoryLabel = category?.label,
        merchant = businessName,
        location = locationName,
        address = address,
        city = city,
        purchasedAt = posTime ?: checkNotNull(createdAt),
        purchasedLocal = purchaseLocal,
        transactionType = transactionType.name,
        payments = payments.map { it.toResponse() },
        invoiceNumber = invoiceNumber,
        totalAmount = totalAmount,
        currency = currency,
        verificationUrl = verificationUrl,
        hasPhoto = hasPhoto,
        items = items.map { it.toResponse() },
    )

fun Payment.toResponse(): PaymentResponse = PaymentResponse(type.name, amount)

fun ReceiptItemRow.toResponse(): ReceiptItemResponse =
    ReceiptItemResponse(checkNotNull(id), name, quantity, unitPrice, total, taxLabel, taxRate)

/** 201 for a new receipt, 200 when the invoice was already saved. */
fun CreateReceiptResponse.toResponseEntity(): ResponseEntity<CreateReceiptResponse> =
    ResponseEntity.status(if (created) HttpStatus.CREATED else HttpStatus.OK).body(this)

fun ReceiptItemInput.toReceiptItem(): ReceiptItem =
    ReceiptItem(
        name = name.trim(),
        quantity = quantity,
        unitPrice = unitPrice,
        total = total ?: (quantity * unitPrice).setScale(2, RoundingMode.HALF_UP),
        taxLabel = taxLabel,
        taxRate = taxRate,
    )

fun NewReceiptItem.toReceiptItemRow(
    receiptId: UUID,
    lineNo: Int,
): ReceiptItemRow =
    ReceiptItemRow(
        receiptId = receiptId,
        lineNo = lineNo,
        name = name.trim(),
        quantity = quantity,
        unitPrice = unitPrice,
        total = total ?: (quantity * unitPrice).setScale(2, RoundingMode.HALF_UP),
        taxLabel = taxLabel,
        taxRate = taxRate,
    )

fun ExistingReceiptItem.toReceiptItemRowUpdate() =
    ReceiptItemRowUpdate(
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
): ReceiptRow =
    ReceiptRow(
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
        purchaseLocal = header.purchaseLocal,
        invoiceType = header.invoiceType,
        transactionType = header.transactionType,
        payments = header.payments,
        invoiceNumber = header.invoiceNumber,
        totalAmount = header.totalAmount,
        currency = header.currency,
        sdcTime = header.sdcTime,
        journal = journal,
        verificationUrl = verificationUrl,
    )

fun ReceiptItem.toItemRow(
    receiptId: UUID,
    lineNo: Int,
): ReceiptItemRow =
    ReceiptItemRow(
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

/** The stored row with the user's corrections applied; non-editable columns are kept. */
fun ReceiptRow.withUpdate(
    request: UpdateReceiptRequest,
    status: ReceiptStatus,
): ReceiptRow =
    copy(
        status = status,
        category = request.category,
        businessName = request.merchant.trimToNull(),
        locationName = request.location.trimToNull(),
        address = request.address.trimToNull(),
        city = request.city.trimToNull(),
        // the instant moves by as much as the printed time, so it keeps the receipt's own zone
        posTime = posTime?.plus(Duration.between(purchaseLocal, request.purchasedLocal)),
        purchaseLocal = request.purchasedLocal,
        transactionType = request.transactionType,
        payments = request.payments.map { it.toPayment() },
        totalAmount = request.totalAmount,
        currency = request.currency ?: currency,
    )

fun UpdatePayment.toPayment(): Payment = Payment(type, amount)

private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }
