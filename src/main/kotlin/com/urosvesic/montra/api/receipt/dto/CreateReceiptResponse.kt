package com.urosvesic.montra.api.receipt.dto

import java.util.UUID

/** created = false when the user already had a receipt with this invoice number. */
data class CreateReceiptResponse(
    val receiptId: UUID,
    val created: Boolean,
)
