package com.urosvesic.montra.api.expense.mapper

import com.urosvesic.montra.api.category.model.ReceiptCategory
import com.urosvesic.montra.api.currency.model.RateKey
import com.urosvesic.montra.api.currency.service.CurrencyConverter
import com.urosvesic.montra.api.expense.repository.model.ExpenseRow
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

class ExpenseMappersTest {
    private val rsd = CurrencyConverter("RSD", emptyMap())

    @Test
    fun `foreign amounts are converted at the purchase-date rate and keep the original`() {
        val day = LocalDate.parse("2026-11-03")
        val eur =
            CurrencyConverter(
                "EUR",
                mapOf(RateKey("HUF", day) to BigDecimal("0.3"), RateKey("EUR", day) to BigDecimal("117.5")),
            )
        val huf = row(null, "-1000", "HUF").copy(purchasedLocal = LocalDateTime.parse("2026-11-03T12:00"))

        val response = listOf(huf).toMonthlyResponse(limit = 10, eur)

        assertEquals("EUR", response.currency)
        assertEquals(BigDecimal("-2.55"), response.expenses[0].amount)
        assertEquals(BigDecimal("-1000"), response.expenses[0].originalAmount)
        assertEquals("HUF", response.expenses[0].originalCurrency)
        assertTrue(response.expenses[0].converted)
    }

    @Test
    fun `without a display currency the response currency is null and amounts are RSD equivalents`() {
        val response = listOf(row(null, "5000")).toMonthlyResponse(limit = 10, rsd, displayCurrency = null)

        assertNull(response.currency)
        assertEquals(BigDecimal("5000"), response.expenses[0].amount)
        assertEquals("RSD", response.expenses[0].originalCurrency)
    }

    @Test
    fun `a missing rate keeps the original amount and flags it`() {
        val response = listOf(row(null, "5", "USD")).toMonthlyResponse(limit = 10, rsd)

        assertEquals(BigDecimal("5"), response.expenses[0].amount)
        assertFalse(response.expenses[0].converted)
    }

    @Test
    fun `rows map with category label and keep the signed amount`() {
        val response =
            listOf(row(ReceiptCategory.GROCERIES, "-149.40"), row(null, "10")).toMonthlyResponse(limit = 10, rsd)

        assertFalse(response.truncated)
        assertEquals("GROCERIES", response.expenses[0].category)
        assertEquals("Groceries", response.expenses[0].categoryLabel)
        assertEquals(BigDecimal("-149.40"), response.expenses[0].amount)
        assertNull(response.expenses[1].category)
        assertNull(response.expenses[1].categoryLabel)
    }

    @Test
    fun `one row past the limit marks the response truncated and is dropped`() {
        val response = List(3) { row(null, "1") }.toMonthlyResponse(limit = 2, rsd)

        assertTrue(response.truncated)
        assertEquals(2, response.expenses.size)
    }

    private fun row(
        category: ReceiptCategory?,
        amount: String,
        currency: String = "RSD",
    ) = ExpenseRow(
        UUID.randomUUID(),
        OffsetDateTime.now(),
        LocalDateTime.now(),
        "Shop",
        category,
        BigDecimal(amount),
        currency,
        ReceiptStatus.COMPLETE,
        false,
    )
}
