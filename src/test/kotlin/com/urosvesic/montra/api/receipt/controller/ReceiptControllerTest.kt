package com.urosvesic.montra.api.receipt.controller

import com.urosvesic.montra.api.receipt.controller.model.ImportReceiptRequest
import com.urosvesic.montra.api.receipt.dto.CreateReceiptResponse
import com.urosvesic.montra.api.receipt.dto.ReceiptResponse
import com.urosvesic.montra.api.receipt.service.ReceiptService
import com.urosvesic.montra.api.security.SecurityConfig
import com.urosvesic.montra.api.security.asUser
import com.urosvesic.montra.api.web.ApiExceptionHandler
import com.urosvesic.montra.api.web.NotFoundException
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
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
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID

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

    private val body = """{"verificationUrl": "https://suf.purs.gov.rs/v/?vl=abc"}"""

    @Test
    fun `requests without authorizer claims are rejected`() {
        mvc.perform(get("/receipts/${UUID.randomUUID()}")).andExpect(status().isUnauthorized)
    }

    @Test
    fun `another user's receipt is not found`() {
        val id = UUID.randomUUID()
        every { receipts.get(id) } throws NotFoundException("Receipt not found")

        mvc.perform(get("/receipts/$id").asUser("user-b")).andExpect(status().isNotFound)
    }

    @Test
    fun `new qr receipt is created for the signed-in user`() {
        val id = UUID.randomUUID()
        val saved = slot<ImportReceiptRequest>()
        every { receipts.createFromQr(capture(saved)) } returns CreateReceiptResponse(receiptResponse(id), created = true)

        mvc
            .perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.receipt.id").value(id.toString()))

        assertEquals("https://suf.purs.gov.rs/v/?vl=abc", saved.captured.verificationUrl)
    }

    @Test
    fun `duplicate receipt returns 200`() {
        every { receipts.createFromQr(any()) } returns CreateReceiptResponse(receiptResponse(UUID.randomUUID()), created = false)

        mvc
            .perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.created").value(false))
    }

    @Test
    fun `missing verification url is a bad request`() {
        mvc
            .perform(post("/receipts").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `update accepts negative discount lines`() {
        val id = UUID.randomUUID()
        val stored = receiptResponse(id)
        every { receipts.update(id, match { it.totalAmount.compareTo(BigDecimal("700")) == 0 && it.items.size == 2 }) } returns stored
        val update =
            """
            {"totalAmount": 700, $HEADER, "items": [
              {"name": "Milk", "quantity": 1, "unitPrice": 1000},
              {"name": "Sale", "quantity": 1, "unitPrice": -300}
            ]}
            """.trimIndent()

        mvc
            .perform(put("/receipts/$id").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("COMPLETE"))
    }

    @Test
    fun `update rejects zero quantity`() {
        val update = """{"totalAmount": 10, $HEADER, "items": [{"name": "X", "quantity": 0, "unitPrice": 10}]}"""

        mvc
            .perform(put("/receipts/${UUID.randomUUID()}").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("\$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("\$.errors[0].field").value("items[0].quantity"))
    }

    @Test
    fun `update rejects an unknown category`() {
        val update = """{"totalAmount": 10, $HEADER, "category": "NOT_A_CATEGORY"}"""

        mvc
            .perform(put("/receipts/${UUID.randomUUID()}").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("\$.code").value("MALFORMED_REQUEST"))
            .andExpect(jsonPath("\$.errors[0].field").value("category"))
    }

    @Test
    fun `update rejects a missing purchase time`() {
        val update = """{"totalAmount": 10, "transactionType": "SALE", "payments": []}"""

        mvc
            .perform(put("/receipts/${UUID.randomUUID()}").asUser("user-a").contentType(MediaType.APPLICATION_JSON).content(update))
            .andExpect(status().isBadRequest)
    }

    private fun receiptResponse(id: UUID) =
        ReceiptResponse(
            id = id,
            source = "OCR_LLM",
            status = "COMPLETE",
            category = null,
            categoryLabel = null,
            merchant = "Maxi",
            location = null,
            address = null,
            city = null,
            purchasedAt = OffsetDateTime.now(),
            purchasedLocal = LocalDateTime.now(),
            transactionType = "SALE",
            payments = emptyList(),
            invoiceNumber = "INV-2",
            totalAmount = BigDecimal("700"),
            currency = "RSD",
            verificationUrl = null,
            hasPhoto = false,
            items = emptyList(),
        )

    private companion object {
        const val HEADER =
            """"purchasedLocal": "2026-10-01T10:00:00", "transactionType": "SALE", "payments": [{"type": "CARD", "amount": 700}]"""
    }
}
