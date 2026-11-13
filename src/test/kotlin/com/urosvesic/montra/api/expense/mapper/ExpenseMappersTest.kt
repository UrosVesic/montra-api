package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.expense.model.ExpenseGroupTotal
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.ReceiptDetails
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

class ExpenseMappersTest {
    @Test
    fun `group totals get labels and percentages of the period total`() {
        val responses =
            listOf(
                ExpenseGroupTotal("GROCERIES", BigDecimal("300"), 3),
                ExpenseGroupTotal("FUEL_TRANSPORT", BigDecimal("100"), 1),
            ).toResponses(ExpenseGrouping.CATEGORY)

        assertEquals("Groceries", responses[0].label)
        assertEquals(BigDecimal("75.00"), responses[0].percentage)
        assertEquals(BigDecimal("25.00"), responses[1].percentage)
    }

    @Test
    fun `receipts in a group total with refunds subtracted`() {
        val response =
            listOf(receipt("500", TransactionType.SALE), receipt("200", TransactionType.REFUND))
                .toReceiptsByGroupResponse(ExpenseGrouping.MERCHANT, "UNKNOWN")

        assertEquals("Unknown merchant", response.label)
        assertEquals(0, BigDecimal("300").compareTo(response.totalAmount))
        assertEquals(2, response.receipts.size)
    }

    private fun receipt(
        total: String,
        type: TransactionType,
    ) = ReceiptDetails(
        receipt =
            ReceiptRow(
                id = UUID.randomUUID(),
                userId = "u",
                source = ReceiptSource.OCR_LLM,
                status = ReceiptStatus.COMPLETE,
                category = null,
                taxId = null,
                businessName = null,
                locationName = null,
                address = null,
                city = null,
                posTime = null,
                invoiceType = InvoiceType.NORMAL,
                transactionType = type,
                payments = emptyList(),
                invoiceNumber = "INV",
                totalAmount = BigDecimal(total),
                sdcTime = null,
                journal = null,
                verificationUrl = null,
                createdAt = OffsetDateTime.now(),
            ),
        items = emptyList(),
        hasPhoto = false,
    )
}
