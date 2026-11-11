package com.urosvesic.montra.api.receipt.controller

import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.model.FiscalReceipt
import com.urosvesic.montra.api.receipt.model.StoredReceipt
import java.math.BigDecimal
import java.time.OffsetDateTime
import com.urosvesic.montra.api.receipt.service.ReceiptService
import com.urosvesic.montra.api.security.SecurityConfig
import com.urosvesic.montra.api.security.asUser
import com.urosvesic.montra.api.web.ApiExceptionHandler
import com.urosvesic.montra.api.web.NotFoundException
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(ReceiptController::class)
@Import(SecurityConfig::class, ApiExceptionHandler::class, ReceiptControllerTest.Mocks::class)
class ReceiptControllerTest {

    @TestConfiguration
    class Mocks {
        @Bean
        fun receiptService(): ReceiptService = mockk()
    }

    @Autowired
    lateinit var mvc: MockMvc

    @Autowired
    lateinit var receipts: ReceiptService

    @BeforeEach
    fun reset() = clearMocks(receipts)

    private val body = """
        {
          "verificationUrl": "https://suf.purs.gov.rs/v/?vl=abc",
          "header": {
            "businessName": "Wolt", "invoiceNumber": "INV-1", "totalAmount": 149.40,
            "posTime": "2026-11-09T21:07:00+01:00",
            "payments": [{"type": "CARD", "amount": 149.40}]
          },
          "items": [{"name": "Burger", "quantity": 1, "unitPrice": 149.40, "total": 149.40}]
        }
    """.trimIndent()

    @Test
    fun `requests without authorizer claims are rejected`() {
        mvc.perform(get("/receipts/${UUID.randomUUID()}")).andExpect(status().isUnauthorized)
    }

    @Test
    fun `another user's receipt is not found`() {
        val id = UUID.randomUUID()
        every { receipts.get("user-b", id) } throws NotFoundException("Receipt not found")

        mvc.perform(get("/receipts/$id").asUser("user-b")).andExpect(status().isNotFound)
    }

    @Test
    fun `new qr receipt is created for the signed-in user`() {
        val id = UUID.randomUUID()
        val saved = slot<FiscalReceipt>()
        every { receipts.createFromQr("user-a", capture(saved)) } returns CreateReceiptResponse(id, created = true)

        mvc.perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.receiptId").value(id.toString()))

        assertEquals("INV-1", saved.captured.header.invoiceNumber)
        assertEquals(1, saved.captured.items.size)
    }

    @Test
    fun `duplicate receipt returns 200`() {
        every { receipts.createFromQr("user-a", any()) } returns CreateReceiptResponse(UUID.randomUUID(), created = false)

        mvc.perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.created").value(false))
    }

    @Test
    fun `missing invoice number is a bad request`() {
        val invalid = body.replace("\"invoiceNumber\": \"INV-1\", ", "")

        mvc.perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(invalid))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `update accepts negative discount lines`() {
        val id = UUID.randomUUID()
        val stored = StoredReceipt(
            id = id, source = "OCR_LLM", status = "COMPLETE", category = null, businessName = "Maxi",
            locationName = null, address = null, city = null, posTime = null, transactionType = "SALE",
            payments = emptyList(), invoiceNumber = null, totalAmount = BigDecimal("700"), verificationUrl = null,
            createdAt = OffsetDateTime.now(), hasPhoto = false,
        )
        every { receipts.update("user-a", id, BigDecimal("700"), any()) } returns stored
        val update = """
            {"totalAmount": 700, "items": [
              {"name": "Milk", "quantity": 1, "unitPrice": 1000},
              {"name": "Sale", "quantity": 1, "unitPrice": -300}
            ]}
        """.trimIndent()

        mvc.perform(put("/receipts/$id").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("COMPLETE"))
    }

    @Test
    fun `update rejects zero quantity`() {
        val update = """{"totalAmount": 10, "items": [{"name": "X", "quantity": 0, "unitPrice": 10}]}"""

        mvc.perform(put("/receipts/${UUID.randomUUID()}").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isBadRequest)
    }
}
