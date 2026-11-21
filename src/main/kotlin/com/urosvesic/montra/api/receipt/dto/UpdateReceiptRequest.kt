package com.urosvesic.montra.api.receipt.dto

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.TransactionType
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.UUID

/**
 * Manual correction of a receipt (full replace of the editable fields). [items] is the full
 * desired list: items with an `id` are updated, items without are added,
 * and existing items missing from the list are removed. Nullable fields are cleared when
 * null; a null [category] makes the receipt uncategorized. Unknown enum values are a 400.
 */
data class UpdateReceiptRequest(
    @field:DecimalMin("0") val totalAmount: BigDecimal,
    /** ISO 4217; null keeps the current currency; validated in ReceiptService */
    val currency: String? = null,
    /** date and time as printed on the receipt, no zone, e.g. 2026-12-01T00:30:00 */
    val purchasedLocal: LocalDateTime,
    val transactionType: TransactionType,
    @field:Valid @field:Size(max = 20) val payments: List<UpdatePayment>,
    val category: ReceiptCategory? = null,
    @field:Size(max = 500) val merchant: String? = null,
    @field:Size(max = 500) val location: String? = null,
    @field:Size(max = 500) val address: String? = null,
    @field:Size(max = 200) val city: String? = null,
    @field:Valid @field:Size(max = 500) val items: List<ReceiptItemInput> = emptyList(),
)

data class UpdatePayment(
    val type: PaymentType,
    @field:DecimalMin("0") val amount: BigDecimal,
)

/**
 * One line of the desired item list. Deserialized by deduction: an object with an `id` key is an [ExistingReceiptItem],
 * without one it falls back to [NewReceiptItem]. An explicit `"id": null` is rejected (400), omit the key instead.
 * unitPrice may be negative (discount lines such as "Popust -300").
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.DEDUCTION, defaultImpl = NewReceiptItem::class)
@JsonSubTypes(JsonSubTypes.Type(NewReceiptItem::class), JsonSubTypes.Type(ExistingReceiptItem::class))
sealed interface ReceiptItemInput {
    @get:NotBlank
    @get:Size(max = 500)
    val name: String

    @get:DecimalMin(value = "0", inclusive = false)
    val quantity: BigDecimal
    val unitPrice: BigDecimal

    /** defaults to quantity * unitPrice */
    val total: BigDecimal?
    val taxLabel: String?
    val taxRate: BigDecimal?
}

/** A new item, appended to the receipt. */
data class NewReceiptItem(
    override val name: String,
    override val quantity: BigDecimal,
    override val unitPrice: BigDecimal,
    override val total: BigDecimal? = null,
    override val taxLabel: String? = null,
    override val taxRate: BigDecimal? = null,
) : ReceiptItemInput

/** An existing item of this receipt, identified by [id]. */
data class ExistingReceiptItem(
    val id: UUID,
    override val name: String,
    override val quantity: BigDecimal,
    override val unitPrice: BigDecimal,
    override val total: BigDecimal? = null,
    override val taxLabel: String? = null,
    override val taxRate: BigDecimal? = null,
) : ReceiptItemInput
