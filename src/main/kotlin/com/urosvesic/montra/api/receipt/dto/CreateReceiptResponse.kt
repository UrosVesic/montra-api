package com.urosvesic.montra.api.receipt.dto

/** created = false when the user already had a receipt with this invoice number. */
data class CreateReceiptResponse(
    val receipt: ReceiptResponse,
    val created: Boolean,
)
