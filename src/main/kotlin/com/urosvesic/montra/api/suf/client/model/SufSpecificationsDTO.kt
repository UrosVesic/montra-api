package com.urosvesic.montra.api.suf.client.model

import java.math.BigDecimal

/** Response of `POST /specifications` (form: invoiceNumber + token from the verification page). */
data class SufSpecificationsDTO(
    val success: Boolean,
    val items: List<SufItem> = emptyList(),
)

data class SufItem(
    val gtin: String?,
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    /** Tax label, e.g. "Ђ". */
    val label: String?,
    val labelRate: BigDecimal?,
    val taxBaseAmount: BigDecimal?,
    val vatAmount: BigDecimal?,
)
