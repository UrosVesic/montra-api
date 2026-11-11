package com.urosvesic.montra.api.receipt.dto

import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.TransactionType
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.OffsetDateTime

/** Receipt data the frontend read from the fiscal QR code / suf.purs.gov.rs. */
data class CreateReceiptRequest(
    @field:NotBlank val verificationUrl: String,
    @field:Valid @field:NotNull val header: CreateReceiptHeader,
    @field:Valid @field:Size(max = 500) val items: List<CreateReceiptItem> = emptyList(),
    @field:Size(max = 20_000) val journal: String? = null,
)

data class CreateReceiptHeader(
    val taxId: String? = null,
    val businessName: String? = null,
    val locationName: String? = null,
    val address: String? = null,
    val city: String? = null,
    val posTime: OffsetDateTime? = null,
    val invoiceType: InvoiceType = InvoiceType.NORMAL,
    val transactionType: TransactionType = TransactionType.SALE,
    @field:Valid val payments: List<CreatePayment> = emptyList(),
    @field:NotBlank val invoiceNumber: String,
    @field:NotNull @field:DecimalMin("0") val totalAmount: BigDecimal,
    val sdcTime: OffsetDateTime? = null,
)

data class CreatePayment(
    @field:NotNull val type: PaymentType,
    @field:NotNull val amount: BigDecimal,
)

data class CreateReceiptItem(
    @field:NotBlank val name: String,
    val gtin: String? = null,
    @field:NotNull val quantity: BigDecimal,
    @field:NotNull val unitPrice: BigDecimal,
    @field:NotNull val total: BigDecimal,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
    val taxBaseAmount: BigDecimal? = null,
    val vatAmount: BigDecimal? = null,
)
