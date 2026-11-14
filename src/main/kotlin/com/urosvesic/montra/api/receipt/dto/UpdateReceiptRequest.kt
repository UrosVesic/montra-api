package com.urosvesic.montra.api.receipt.dto

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.receipt.model.PaymentType
import com.urosvesic.montra.api.receipt.model.TransactionType
import jakarta.validation.Valid
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Manual correction of a receipt (full replace of the editable fields). [items] is the full
 * desired list: items with an id are updated (only if changed), items without one are added,
 * and existing items missing from the list are removed. Nullable fields are cleared when
 * null; a null [category] makes the receipt uncategorized. Unknown enum values are a 400.
 */
data class UpdateReceiptRequest(
    @field:DecimalMin("0") val totalAmount: BigDecimal,
    val purchasedAt: OffsetDateTime,
    val transactionType: TransactionType,
    @field:Valid @field:Size(max = 20) val payments: List<UpdatePayment>,
    val category: ReceiptCategory? = null,
    @field:Size(max = 500) val merchant: String? = null,
    @field:Size(max = 500) val location: String? = null,
    @field:Size(max = 500) val address: String? = null,
    @field:Size(max = 200) val city: String? = null,
    @field:Valid @field:Size(max = 500) val items: List<UpdateReceiptItem> = emptyList(),
)

data class UpdatePayment(
    val type: PaymentType,
    @field:DecimalMin("0") val amount: BigDecimal,
)

/** unitPrice may be negative (discount lines such as "Popust -300"). */
data class UpdateReceiptItem(
    /** id of an existing item of this receipt; null for a new item */
    val id: UUID? = null,
    @field:NotBlank @field:Size(max = 500) val name: String,
    @field:DecimalMin(value = "0", inclusive = false) val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    /** defaults to quantity * unitPrice */
    val total: BigDecimal? = null,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
)
