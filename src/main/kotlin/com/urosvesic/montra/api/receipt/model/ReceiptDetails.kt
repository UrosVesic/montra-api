package com.urosvesic.montra.api.receipt.model

import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow

/** A receipt as shown to the user: the row, its items and whether a photo/scan exists. */
data class ReceiptDetails(
    val receipt: ReceiptRow,
    val items: List<ReceiptItemRow>,
    val hasPhoto: Boolean,
)
