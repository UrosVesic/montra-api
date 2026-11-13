package com.urosvesic.montra.api.receipt.repository.model

/** A receipt row plus whether any file (scan or photo) is attached, read in the same query. */
data class ReceiptWithPhoto(
    val receipt: ReceiptRow,
    val hasPhoto: Boolean,
)
