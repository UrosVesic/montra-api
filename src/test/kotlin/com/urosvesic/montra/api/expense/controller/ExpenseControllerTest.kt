package com.urosvesic.montra.api.expense.controller

import com.urosvesic.montra.api.expense.dto.GroupedExpensesResponse
import com.urosvesic.montra.api.expense.dto.ReceiptsByGroupResponse
import com.urosvesic.montra.api.expense.model.ExpenseGrouping
import com.urosvesic.montra.api.expense.service.ExpenseService
import com.urosvesic.montra.api.security.SecurityConfig
import com.urosvesic.montra.api.security.asUser
import com.urosvesic.montra.api.web.ApiExceptionHandler
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.math.BigDecimal

@WebMvcTest(ExpenseController::class)
@Import(SecurityConfig::class, ApiExceptionHandler::class, ExpenseControllerTest.Mocks::class)
class ExpenseControllerTest {
    @TestConfiguration
    class Mocks {
        @Bean
        fun expenseService(): ExpenseService = mockk()
    }

    @Autowired
    lateinit var mvc: MockMvc

    @Autowired
    lateinit var expenses: ExpenseService

    @Test
    fun `category totals for the current user`() {
        every { expenses.totalsByGroup(ExpenseGrouping.CATEGORY, "2026-11", null) } returns
            listOf(
                GroupedExpensesResponse("GROCERIES", "Groceries", BigDecimal("300"), BigDecimal("75.00"), 3),
                GroupedExpensesResponse("FUEL_TRANSPORT", "Fuel & transport", BigDecimal("100"), BigDecimal("25.00"), 1),
            )

        mvc
            .perform(get("/expenses/category").param("month", "2026-11").asUser("user-a"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].group").value("GROCERIES"))
            .andExpect(jsonPath("$[0].label").value("Groceries"))
            .andExpect(jsonPath("$[0].percentage").value(75.0))
            .andExpect(jsonPath("$[1].receiptCount").value(1))
    }

    @Test
    fun `invalid month is a bad request`() {
        every { expenses.totalsByGroup(ExpenseGrouping.MERCHANT, "11-2026", null) } throws
            IllegalArgumentException("month must be YYYY-MM")

        mvc
            .perform(get("/expenses/merchant").param("month", "11-2026").asUser("user-a"))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `merchant names with spaces, non-ascii letters and slashes are passed as a query parameter`() {
        val merchant = "VOJIN CUCIC PR KORČAGIN KAFANE R/S BEOGRAD"
        every { expenses.receiptsInGroup(ExpenseGrouping.MERCHANT, merchant, "2026-10", null) } returns
            ReceiptsByGroupResponse(merchant, merchant, BigDecimal.ZERO, emptyList())

        mvc
            .perform(get("/expenses/merchant/receipts").param("month", "2026-10").param("name", merchant).asUser("user-a"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.group").value(merchant))
            .andExpect(jsonPath("$.label").value(merchant))
    }
}
