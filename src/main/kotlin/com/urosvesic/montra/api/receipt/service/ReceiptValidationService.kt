package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.Payment
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import org.springframework.stereotype.Service
import java.math.BigDecimal

/** COMPLETE only when the receipt is internally consistent; otherwise a human should look at it. */
@Service
class ReceiptValidationService {
    fun validate(receipt: FiscalReceipt): ReceiptStatus = validate(receipt.header.totalAmount, receipt.items, receipt.header.payments)

    /**
     * Item totals may be negative (discounts); they still have to add up to [total].
     * Payments are optional, but when given they must add up to [total] as well.
     */
    fun validate(
        total: BigDecimal,
        items: List<ReceiptItem>,
        payments: List<Payment> = emptyList(),
    ): ReceiptStatus {
        val itemsSum = items.fold(BigDecimal.ZERO) { sum, item -> sum + item.total }
        val consistent =
            total.signum() > 0 &&
                items.isNotEmpty() &&
                (itemsSum - total).abs() <= TOLERANCE &&
                paymentsMatch(total, payments)
        return if (consistent) ReceiptStatus.COMPLETE else ReceiptStatus.NEEDS_REVIEW
    }

    private fun paymentsMatch(
        total: BigDecimal,
        payments: List<Payment>,
    ): Boolean {
        val paid = payments.fold(BigDecimal.ZERO) { sum, payment -> sum + payment.amount }
        return payments.isEmpty() || (paid - total).abs() <= TOLERANCE
    }

    private companion object {
        /** Rounding of per-item totals on printed receipts. */
        val TOLERANCE = BigDecimal("0.05")
    }
}
