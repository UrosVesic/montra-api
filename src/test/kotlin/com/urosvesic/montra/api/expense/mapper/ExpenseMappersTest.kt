package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

class ExpenseMappersTest {
    @Test
    fun `rows map with category label and keep the signed amount`() {
        val response =
            listOf(row(ReceiptCategory.GROCERIES, "-149.40"), row(null, "10")).toMonthlyResponse(limit = 10)

        assertFalse(response.truncated)
        assertEquals("GROCERIES", response.expenses[0].category)
        assertEquals("Groceries", response.expenses[0].categoryLabel)
        assertEquals(BigDecimal("-149.40"), response.expenses[0].amount)
        assertNull(response.expenses[1].category)
        assertNull(response.expenses[1].categoryLabel)
    }

    @Test
    fun `one row past the limit marks the response truncated and is dropped`() {
        val response = List(3) { row(null, "1") }.toMonthlyResponse(limit = 2)

        assertTrue(response.truncated)
        assertEquals(2, response.expenses.size)
    }

    private fun row(
        category: ReceiptCategory?,
        amount: String,
    ) = ExpenseRow(UUID.randomUUID(), OffsetDateTime.now(), "Shop", category, BigDecimal(amount), ReceiptStatus.COMPLETE, false)
}
