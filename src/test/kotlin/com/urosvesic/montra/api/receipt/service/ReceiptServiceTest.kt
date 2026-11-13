package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.category.service.ReceiptCategorizationService
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptItem
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.ReceiptHeader
import com.urosvesic.montra.api.receipt.model.ReceiptItem
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.StoredReceiptItem
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.web.NotFoundException
import java.util.function.Consumer
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import java.math.BigDecimal
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.transaction.support.TransactionCallback
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper

class ReceiptServiceTest {

    private val repository = mockk<ReceiptRepository>()
    private val categorization = mockk<ReceiptCategorizationService>()
    private val transactions = mockk<TransactionTemplate>().also { tx ->
        every { tx.execute(any<TransactionCallback<Any>>()) } answers { firstArg<TransactionCallback<Any>>().doInTransaction(mockk()) }
    }
    init {
        every { transactions.executeWithoutResult(any()) } answers { firstArg<Consumer<org.springframework.transaction.TransactionStatus>>().accept(mockk()) }
    }

    private val service = ReceiptService(repository, ReceiptValidationService(), categorization, JsonMapper(), transactions, mockk())

    private val receipt = FiscalReceipt(
        header = ReceiptHeader(
            taxId = null, businessName = "Wolt", locationName = null, address = null, city = null, posTime = null,
            invoiceNumber = "INV-1", totalAmount = BigDecimal("100"), sdcTime = null,
        ),
        items = listOf(ReceiptItem(name = "Burger", quantity = BigDecimal.ONE, unitPrice = BigDecimal("100"), total = BigDecimal("100"))),
        journal = null,
        verificationUrl = "https://suf.purs.gov.rs/v/?vl=abc",
    )

    @Test
    fun `already saved invoice is returned without categorizing again`() {
        val existing = UUID.randomUUID()
        every { repository.findIdByInvoiceNumber("u", "INV-1") } returns existing

        val result = service.createFromQr("u", receipt)

        assertEquals(existing, result.receiptId)
        assertFalse(result.created)
        verify(exactly = 0) { categorization.categorize(any()) }
    }

    @Test
    fun `jev failure saves the receipt uncategorized`() {
        val newId = UUID.randomUUID()
        every { repository.findIdByInvoiceNumber("u", "INV-1") } returns null
        every { categorization.categorize(any()) } throws IllegalStateException("jev down")
        every {
            repository.insertIfAbsent(
                match { it.userId == "u" && it.source == ReceiptSource.FRONTEND_QR && it.category == null },
            )
        } returns newId
        every { repository.insertItem(newId, 1, any()) } just runs

        val result = service.createFromQr("u", receipt)

        assertTrue(result.created)
        assertEquals(newId, result.receiptId)
    }

    @Test
    fun `verification url must point to suf`() {
        assertThrows<IllegalArgumentException> {
            service.createFromQr("u", receipt.copy(verificationUrl = "https://evil.example/v/?vl=abc"))
        }
    }

    @Test
    fun `update only touches changed items, adds new ones and deletes removed ones`() {
        val id = UUID.randomUUID()
        val unchanged = StoredReceiptItem(UUID.randomUUID(), 1, "Milk", BigDecimal("2.000"), BigDecimal("500.00"), BigDecimal("1000.00"), null, null)
        val edited = StoredReceiptItem(UUID.randomUUID(), 2, "Bred", BigDecimal.ONE, BigDecimal("100"), BigDecimal("100"), null, null)
        val removed = StoredReceiptItem(UUID.randomUUID(), 3, "Junk", BigDecimal.ONE, BigDecimal("5"), BigDecimal("5"), null, null)
        val inserted = slot<ReceiptItem>()
        every { repository.lockForUser("u", id) } returns true
        every { repository.findItems(listOf(id)) } returns mapOf(id to listOf(unchanged, edited, removed))
        every { repository.updateTotalAndStatus(id, BigDecimal("800"), ReceiptStatus.COMPLETE) } just runs
        every { repository.deleteItems(id, setOf(removed.id)) } just runs
        every { repository.updateItem(edited.id, any()) } just runs
        every { repository.insertItem(id, 4, capture(inserted)) } just runs
        every { repository.findItems(emptyList()) } returns emptyMap()
        every { repository.findByIds("u", listOf(id)) } returns emptyList()

        assertThrows<NotFoundException> { // get() after the update; findByIds is stubbed empty
            service.update("u", id, BigDecimal("800"), listOf(
                UpdateReceiptItem(unchanged.id, "Milk", BigDecimal("2"), BigDecimal("500")),
                UpdateReceiptItem(edited.id, "Bread", BigDecimal.ONE, BigDecimal("100")),
                UpdateReceiptItem(null, "Sale", BigDecimal.ONE, BigDecimal("-300")),
            ))
        }

        verify(exactly = 0) { repository.updateItem(unchanged.id, any()) }
        verify { repository.updateItem(edited.id, match { it.name == "Bread" }) }
        verify { repository.deleteItems(id, setOf(removed.id)) }
        assertEquals("-300.00", inserted.captured.total.toPlainString())
    }

    @Test
    fun `item id from another receipt is rejected`() {
        val id = UUID.randomUUID()
        every { repository.lockForUser("u", id) } returns true
        every { repository.findItems(listOf(id)) } returns emptyMap()

        assertThrows<IllegalArgumentException> {
            service.update("u", id, BigDecimal("10"), listOf(UpdateReceiptItem(UUID.randomUUID(), "X", BigDecimal.ONE, BigDecimal("10"))))
        }
        verify(exactly = 0) { repository.updateTotalAndStatus(any(), any(), any()) }
    }

    @Test
    fun `update of another user's receipt is not found and changes nothing`() {
        val id = UUID.randomUUID()
        every { repository.lockForUser("u", id) } returns false

        assertThrows<NotFoundException> {
            service.update("u", id, BigDecimal("10"), listOf(UpdateReceiptItem(null, "X", BigDecimal.ONE, BigDecimal("10"))))
        }
        verify(exactly = 0) { repository.deleteItems(any(), any()) }
    }
}
