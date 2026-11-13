package com.urosvesic.montra.api.receipt.repository.model

/** The stored receipt for the (user, invoice number), and whether this call inserted it. */
data class ReceiptUpsertResult(
    val row: ReceiptRow,
    val created: Boolean,
)
