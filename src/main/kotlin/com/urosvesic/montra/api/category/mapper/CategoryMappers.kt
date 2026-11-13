package com.urosvesic.montra.api.category.mapper

import com.urosvesic.montra.api.receipt.model.FiscalReceipt

/** What Jev reads about a receipt: merchant, location and the purchased items (ordered keys). */
fun FiscalReceipt.toCategorizationState(): Map<String, Any?> =
    linkedMapOf(
        "merchant" to header.businessName,
        "location" to header.locationName,
        "items" to items.map { it.name },
        "total" to header.totalAmount.toPlainString(),
    )
