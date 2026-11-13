package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import org.springframework.stereotype.Service
import java.math.BigDecimal

/** COMPLETE only when the receipt is internally consistent; otherwise a human should look at it. */
@Service
class ReceiptValidationService {
    fun validate(receipt: FiscalReceipt): ReceiptStatus = validate(receipt.header.totalAmount, receipt.items)

    /** Item totals may be negative (discounts); they still have to add up to [total]. */
    fun validate(
        total: BigDecimal,
        items: List<ReceiptItem>,
    ): ReceiptStatus {
        val itemsSum = items.fold(BigDecimal.ZERO) { sum, item -> sum + item.total }
        val consistent =
            total.signum() > 0 &&
                items.isNotEmpty() &&
                (itemsSum - total).abs() <= TOLERANCE
        return if (consistent) ReceiptStatus.COMPLETE else ReceiptStatus.NEEDS_REVIEW
    }

    private companion object {
        /** Rounding of per-item totals on printed receipts. */
        val TOLERANCE = BigDecimal("0.05")
    }
}
