package com.urosvesic.montra.api.receipt.repository.model

import java.math.BigDecimal

data class ReceiptItemRowUpdate(
    val name: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val total: BigDecimal,
    val taxLabel: String? = null,
    val taxRate: BigDecimal? = null,
)
