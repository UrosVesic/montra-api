package com.urosvesic.montra.api.expense.model

import com.urosvesic.montra.api.receipt.model.StoredReceipt
import java.math.BigDecimal

/** A group's receipts (with items, newest first) and their net total. */
data class ReceiptsInGroup(val receipts: List<StoredReceipt>, val totalAmount: BigDecimal)
