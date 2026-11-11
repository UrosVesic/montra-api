package com.urosvesic.montra.api.receipt.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.util.UUID

/**
 * Manual correction of a receipt (typically one in NEEDS_REVIEW). [items] is the full desired
 * list: items with an id are updated (only if changed), items without one are added, and
 * existing items missing from the list are removed.
 */
data class UpdateReceiptRequest(
    @field:NotNull @field:DecimalMin("0") val totalAmount: BigDecimal,
    @field:Valid @field:Size(max = 500) val items: List<UpdateReceiptItem> = emptyList(),
)

/** unitPrice may be negative (discount lines such as "Popust -300"). */
data class UpdateReceiptItem(
    /** id of an existing item of this receipt; null for a new item */
    val id: UUID? = null,
    @field:NotBlank @field:Size(max = 500) val name: String,
    @field:NotNull @field:DecimalMin(value = "0", inclusive = false) val quantity: BigDecimal,
    @field:NotNull val unitPrice: BigDecimal,
    /** defaults to quantity * unitPrice */
    val total: BigDecimal? = null,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
)
