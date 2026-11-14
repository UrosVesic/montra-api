package com.urosvesic.montra.api.receipt.service

import com.urosvesic.montra.api.category.service.ReceiptCategorizationService
import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptItem
import com.urosvesic.montra.api.receipt.dto.UpdateReceiptRequest
import com.urosvesic.montra.api.receipt.model.InvoiceType
import com.urosvesic.montra.api.receipt.model.ReceiptSource
import com.urosvesic.montra.api.receipt.model.ReceiptStatus
import com.urosvesic.montra.api.receipt.model.TransactionType
import com.urosvesic.montra.api.receipt.repository.ReceiptItemRepository
import com.urosvesic.montra.api.receipt.repository.ReceiptRepository
import com.urosvesic.montra.api.receipt.repository.ReceiptWithPhotoRepository
import com.urosvesic.montra.api.receipt.repository.model.ReceiptItemRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptRow
import com.urosvesic.montra.api.receipt.repository.model.ReceiptUpsertResult
import com.urosvesic.montra.api.signInAs
import com.urosvesic.montra.api.suf.client.SufClient
import com.urosvesic.montra.api.suf.client.model.SufInvoiceRequest
import com.urosvesic.montra.api.suf.client.model.SufInvoiceResult
import com.urosvesic.montra.api.suf.client.model.SufReceiptDTO
import com.urosvesic.montra.api.suf.client.model.SufVerificationUrl
import com.urosvesic.montra.api.web.NotFoundException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionCallback
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Optional
import java.util.UUID
import java.util.function.Consumer

class ReceiptServiceTest {
    private val repository = mockk<ReceiptRepository>()
    private val withPhotoRepository = mockk<ReceiptWithPhotoRepository>()
    private val itemRepository = mockk<ReceiptItemRepository>()
    private val categorization = mockk<ReceiptCategorizationService>()
    private val sufClient = mockk<SufClient>()
    private val transactions =
        mockk<TransactionTemplate>().also { tx ->
            every { tx.execute(any<TransactionCallback<Any>>()) } answers { firstArg<TransactionCallback<Any>>().doInTransaction(mockk()) }
            every { tx.executeWithoutResult(any()) } answers { firstArg<Consumer<TransactionStatus>>().accept(mockk()) }
        }

    private val service =
        ReceiptService(
            repository,
            withPhotoRepository,
            itemRepository,
            ReceiptValidationService(),
            categorization,
            transactions,
            sufClient,
        )

    private val url = "https://suf.purs.gov.rs/v/?vl=abc"

    private val sufReceipt =
        SufReceiptDTO(
            invoiceRequest =
                SufInvoiceRequest(
                    posTime = null,
                    taxId = "110976122",
                    businessName = "Wolt",
                    locationName = null,
                    address = null,
                    city = null,
                    administrativeUnit = null,
                    buyer = null,
                    buyerCostCenter = null,
                    cashier = null,
                    requestedBy = null,
                    referentDocumentNumber = null,
                    invoiceType = 0,
                    transactionType = 0,
                ),
            invoiceResult =
                SufInvoiceResult(
                    totalAmount = BigDecimal("100"),
                    transactionTypeCounter = null,
                    totalCounter = null,
                    invoiceCounterExtension = null,
                    invoiceNumber = "INV-1",
                    signedBy = null,
                    sdcTime = Instant.parse("2026-11-05T19:13:30Z"),
                ),
            isValid = true,
        )

    private fun item(
        lineNo: Int,
        name: String,
        quantity: String,
        unitPrice: String,
        total: String,
    ) = ReceiptItemRow(
        id = UUID.randomUUID(),
        receiptId = UUID.randomUUID(),
        lineNo = lineNo,
        name = name,
        gtin = null,
        quantity = BigDecimal(quantity),
        unitPrice = BigDecimal(unitPrice),
        total = BigDecimal(total),
        taxLabel = null,
        taxRate = null,
        taxBaseAmount = null,
        vatAmount = null,
    )

    @BeforeEach
    fun signIn() = signInAs("u")

    @AfterEach
    fun signOut() =
        com.urosvesic.montra.api
            .signOut()

    @Test
    fun `already saved invoice is returned without inserting again`() {
        val existing = UUID.randomUUID()
        every { sufClient.getReceiptDetails(SufVerificationUrl.of(url)) } returns sufReceipt
        every { sufClient.getTokenAndInvoiceNumber(SufVerificationUrl.of(url)) } returns ("token" to "INV-1")
        every { sufClient.getReceiptItems("INV-1", "token") } returns emptyList()
        every { categorization.categorize(any()) } throws IllegalStateException("jev down")
        every { repository.findIdByInvoiceNumber("u", "INV-1") } returns
            Optional.of(storedRow(existing))
        every { itemRepository.findItemsByReceiptIds(listOf(existing)) } returns emptyMap()

        val result = service.createFromQr(ImportReceiptRequest(url))

        assertEquals(existing, result.receipt.id)
        assertFalse(result.created)
        verify(exactly = 0) { repository.upsert(any()) }
    }

    @Test
    fun `jev failure saves the receipt uncategorized`() {
        val newId = UUID.randomUUID()
        every { sufClient.getReceiptDetails(SufVerificationUrl.of(url)) } returns sufReceipt
        every { sufClient.getTokenAndInvoiceNumber(SufVerificationUrl.of(url)) } returns ("token" to "INV-1")
        every { sufClient.getReceiptItems("INV-1", "token") } returns emptyList()
        every { repository.findIdByInvoiceNumber("u", "INV-1") } returns Optional.empty()
        every { categorization.categorize(any()) } throws IllegalStateException("jev down")
        every {
            repository.upsert(
                match { it.userId == "u" && it.source == ReceiptSource.FRONTEND_QR && it.category == null },
            )
        } answers { ReceiptUpsertResult(firstArg<ReceiptRow>().copy(id = newId, createdAt = OffsetDateTime.now()), created = true) }
        every { itemRepository.insertItem(any()) } just runs
        every { itemRepository.findItemsByReceiptIds(listOf(newId)) } returns emptyMap()

        val result = service.createFromQr(ImportReceiptRequest(url))

        assertTrue(result.created)
        assertEquals(newId, result.receipt.id)
    }

    @Test
    fun `verification url must point to suf`() {
        assertThrows<IllegalArgumentException> {
            service.createFromQr(ImportReceiptRequest("https://evil.example/v/?vl=abc"))
        }
        verify(exactly = 0) { sufClient.getReceiptDetails(any()) }
    }

    @Test
    fun `update only touches changed items, adds new ones and deletes removed ones`() {
        val id = UUID.randomUUID()
        val unchanged = item(1, "Milk", "2.000", "500.00", "1000.00")
        val edited = item(2, "Bred", "1", "100", "100")
        val removed = item(3, "Junk", "1", "5", "5")
        val inserted = slot<ReceiptItemRow>()
        every { repository.lockForUser("u", id) } returns true
        every { itemRepository.findItemsByReceiptIds(listOf(id)) } returns mapOf(id to listOf(unchanged, edited, removed))
        every { repository.updateTotalAndStatus(id, BigDecimal("800"), ReceiptStatus.COMPLETE) } just runs
        every { itemRepository.deleteItems(id, setOf(removed.id!!)) } just runs
        every { itemRepository.updateItem(any()) } just runs
        every { itemRepository.insertItem(capture(inserted)) } just runs
        every { withPhotoRepository.findByIds("u", listOf(id)) } returns emptyList()
        every { itemRepository.findItemsByReceiptIds(emptyList()) } returns emptyMap()

        assertThrows<NotFoundException> {
            // get() after the update; findByIds is stubbed empty
            service.update(
                id,
                UpdateReceiptRequest(
                    BigDecimal("800"),
                    listOf(
                        UpdateReceiptItem(unchanged.id, "Milk", BigDecimal("2"), BigDecimal("500")),
                        UpdateReceiptItem(edited.id, "Bread", BigDecimal.ONE, BigDecimal("100")),
                        UpdateReceiptItem(null, "Sale", BigDecimal.ONE, BigDecimal("-300")),
                    ),
                ),
            )
        }

        verify(exactly = 0) { itemRepository.updateItem(match { it.id == unchanged.id }) }
        verify { itemRepository.updateItem(match { it.id == edited.id && it.name == "Bread" && it.lineNo == 2 }) }
        verify { itemRepository.deleteItems(id, setOf(removed.id!!)) }
        assertEquals(4, inserted.captured.lineNo)
        assertEquals("-300.00", inserted.captured.total.toPlainString())
    }

    @Test
    fun `item id from another receipt is rejected`() {
        val id = UUID.randomUUID()
        every { repository.lockForUser("u", id) } returns true
        every { itemRepository.findItemsByReceiptIds(listOf(id)) } returns emptyMap()

        assertThrows<IllegalArgumentException> {
            service.update(
                id,
                UpdateReceiptRequest(BigDecimal("10"), listOf(UpdateReceiptItem(UUID.randomUUID(), "X", BigDecimal.ONE, BigDecimal("10")))),
            )
        }
        verify(exactly = 0) { repository.updateTotalAndStatus(any(), any(), any()) }
    }

    @Test
    fun `update of another user's receipt is not found and changes nothing`() {
        val id = UUID.randomUUID()
        every { repository.lockForUser("u", id) } returns false

        assertThrows<NotFoundException> {
            service.update(
                id,
                UpdateReceiptRequest(BigDecimal("10"), listOf(UpdateReceiptItem(null, "X", BigDecimal.ONE, BigDecimal("10")))),
            )
        }
        verify(exactly = 0) { itemRepository.deleteItems(any(), any()) }
    }

    private fun storedRow(id: UUID) =
        ReceiptRow(
            id = id,
            userId = "u",
            source = ReceiptSource.FRONTEND_QR,
            status = ReceiptStatus.COMPLETE,
            category = null,
            taxId = null,
            businessName = "Wolt",
            locationName = null,
            address = null,
            city = null,
            posTime = OffsetDateTime.now(),
            invoiceType = InvoiceType.NORMAL,
            transactionType = TransactionType.SALE,
            payments = emptyList(),
            invoiceNumber = "INV-1",
            totalAmount = BigDecimal("100"),
            sdcTime = null,
            journal = null,
            verificationUrl = url,
        )
}
